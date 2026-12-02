package com.mindflow.model;

import java.util.List;
import java.util.Map;

public class MLPrediction {
    private FolderKey folder;
    private double confidence;
    private Map<String, Double> probabilities;
    private List<FeatureContribution> topFeatures;

    public MLPrediction() {}

    public MLPrediction(FolderKey folder, double confidence,
                        Map<String, Double> probabilities,
                        List<FeatureContribution> topFeatures) {
        this.folder = folder;
        this.confidence = confidence;
        this.probabilities = probabilities;
        this.topFeatures = topFeatures;
    }

    public FolderKey getFolder() { return folder; }
    public void setFolder(FolderKey folder) { this.folder = folder; }

    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }

    public Map<String, Double> getProbabilities() { return probabilities; }
    public void setProbabilities(Map<String, Double> probabilities) { this.probabilities = probabilities; }

    public List<FeatureContribution> getTopFeatures() { return topFeatures; }
    public void setTopFeatures(List<FeatureContribution> topFeatures) { this.topFeatures = topFeatures; }

    public static class FeatureContribution {
        private String token;
        private double weight;

        public FeatureContribution() {}

        public FeatureContribution(String token, double weight) {
            this.token = token;
            this.weight = weight;
        }

        public String getToken() { return token; }
        public void setToken(String token) { this.token = token; }

        public double getWeight() { return weight; }
        public void setWeight(double weight) { this.weight = weight; }
    }
}
