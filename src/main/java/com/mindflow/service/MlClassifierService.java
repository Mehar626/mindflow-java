package com.mindflow.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindflow.model.FolderKey;
import com.mindflow.model.MLPrediction;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;

@Service
public class MlClassifierService {

    private final ObjectMapper objectMapper;

    private List<FolderKey> classes = new ArrayList<>();
    private double temperature = 1.0;
    private Map<String, Integer> vocabulary = new HashMap<>();
    private Map<Integer, String> invertedVocab = new HashMap<>();
    private double[] idf = new double[0];
    private double[][] coefficients = new double[0][0];
    private double[] intercepts = new double[0];
    private Map<String, Object> metrics = new HashMap<>();

    public MlClassifierService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() throws IOException {
        ClassPathResource resource = new ClassPathResource("model_weights.json");
        try (InputStream is = resource.getInputStream()) {
            JsonNode root = objectMapper.readTree(is);

            this.classes = new ArrayList<>();
            for (JsonNode c : root.get("classes")) {
                this.classes.add(FolderKey.fromKey(c.asText()));
            }

            this.temperature = root.has("temperature") ? root.get("temperature").asDouble(1.0) : 1.0;

            this.vocabulary = new HashMap<>();
            this.invertedVocab = new HashMap<>();
            JsonNode vocabNode = root.get("vocabulary");
            vocabNode.fields().forEachRemaining(entry -> {
                int idx = entry.getValue().asInt();
                this.vocabulary.put(entry.getKey(), idx);
                this.invertedVocab.put(idx, entry.getKey());
            });

            JsonNode idfNode = root.get("idf");
            this.idf = new double[idfNode.size()];
            for (int i = 0; i < idfNode.size(); i++) {
                this.idf[i] = idfNode.get(i).asDouble();
            }

            JsonNode coefNode = root.get("coefficients");
            this.coefficients = new double[coefNode.size()][];
            for (int c = 0; c < coefNode.size(); c++) {
                JsonNode row = coefNode.get(c);
                this.coefficients[c] = new double[row.size()];
                for (int f = 0; f < row.size(); f++) {
                    this.coefficients[c][f] = row.get(f).asDouble();
                }
            }

            JsonNode interceptNode = root.get("intercepts");
            this.intercepts = new double[interceptNode.size()];
            for (int c = 0; c < interceptNode.size(); c++) {
                this.intercepts[c] = interceptNode.get(c).asDouble();
            }

            if (root.has("metrics")) {
                this.metrics = objectMapper.convertValue(root.get("metrics"), Map.class);
            }
        }
    }

    private List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String cleaned = text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ").trim();
        if (cleaned.isEmpty()) {
            return List.of();
        }
        return Arrays.asList(cleaned.split("\\s+"));
    }

    private List<String> extractNGrams(List<String> tokens) {
        List<String> ngrams = new ArrayList<>(tokens.size() * 2);
        ngrams.addAll(tokens);
        for (int i = 0; i < tokens.size() - 1; i++) {
            ngrams.add(tokens.get(i) + " " + tokens.get(i + 1));
        }
        return ngrams;
    }

    public MLPrediction predict(String text) {
        List<String> tokens = tokenize(text);
        List<String> ngrams = extractNGrams(tokens);

        Map<Integer, Integer> tfMap = new HashMap<>();
        for (String gram : ngrams) {
            Integer idx = vocabulary.get(gram);
            if (idx != null) {
                tfMap.merge(idx, 1, Integer::sum);
            }
        }

        if (tfMap.isEmpty()) {
            Map<String, Double> defaultProbs = new LinkedHashMap<>();
            defaultProbs.put("work_study", 0.166);
            defaultProbs.put("family_people", 0.166);
            defaultProbs.put("health_selfcare", 0.166);
            defaultProbs.put("goals_growth", 0.166);
            defaultProbs.put("life_admin", 0.166);
            defaultProbs.put("ideas_journal", 0.170);
            return new MLPrediction(FolderKey.IDEAS_JOURNAL, 0.60, defaultProbs, List.of());
        }

        // Sublinear TF-IDF: (1 + ln(tf)) * idf
        Map<Integer, Double> tfidfVector = new HashMap<>();
        double normSquared = 0.0;
        for (Map.Entry<Integer, Integer> entry : tfMap.entrySet()) {
            int idx = entry.getKey();
            int tf = entry.getValue();
            double val = (1.0 + Math.log(tf)) * idf[idx];
            tfidfVector.put(idx, val);
            normSquared += val * val;
        }

        double l2Norm = Math.sqrt(normSquared);
        if (l2Norm == 0.0) l2Norm = 1.0;
        for (Integer idx : tfidfVector.keySet()) {
            tfidfVector.put(idx, tfidfVector.get(idx) / l2Norm);
        }

        // Logits: W * x + b
        int numClasses = classes.size();
        double[] logits = new double[numClasses];
        double maxLogit = Double.NEGATIVE_INFINITY;
        for (int c = 0; c < numClasses; c++) {
            double logit = intercepts[c];
            for (Map.Entry<Integer, Double> entry : tfidfVector.entrySet()) {
                logit += coefficients[c][entry.getKey()] * entry.getValue();
            }
            logits[c] = logit;
            if (logit > maxLogit) {
                maxLogit = logit;
            }
        }

        // Numerically stable Softmax
        double[] probs = new double[numClasses];
        double sumExp = 0.0;
        for (int c = 0; c < numClasses; c++) {
            probs[c] = Math.exp(logits[c] - maxLogit);
            sumExp += probs[c];
        }
        for (int c = 0; c < numClasses; c++) {
            probs[c] /= sumExp;
        }

        int topIdx = 0;
        double topProb = probs[0];
        for (int c = 1; c < numClasses; c++) {
            if (probs[c] > topProb) {
                topProb = probs[c];
                topIdx = c;
            }
        }

        FolderKey predictedFolder = classes.get(topIdx);
        Map<String, Double> probDict = new LinkedHashMap<>();
        for (int c = 0; c < numClasses; c++) {
            probDict.put(classes.get(c).getKey(), Math.round(probs[c] * 1000.0) / 1000.0);
        }

        final int winnerIdx = topIdx;
        List<MLPrediction.FeatureContribution> topFeatures = tfidfVector.entrySet().stream()
            .map(e -> new MLPrediction.FeatureContribution(
                invertedVocab.getOrDefault(e.getKey(), ""),
                Math.abs(coefficients[winnerIdx][e.getKey()] * e.getValue())
            ))
            .sorted((a, b) -> Double.compare(b.getWeight(), a.getWeight()))
            .limit(3)
            .toList();

        double roundedConfidence = Math.round(topProb * 100.0) / 100.0;
        return new MLPrediction(predictedFolder, roundedConfidence, probDict, topFeatures);
    }

    public Map<String, Object> getModelMetadata() {
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("model_name", "Calibrated Multinomial Logistic & TF-IDF (Java)");
        meta.put("classes", classes);
        meta.put("classesCount", classes.size());
        meta.put("vocab_size", vocabulary.size());
        meta.put("temperature", temperature);
        meta.put("metrics", metrics);
        return meta;
    }
}
