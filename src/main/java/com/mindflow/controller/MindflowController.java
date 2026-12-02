package com.mindflow.controller;

import com.mindflow.model.*;
import com.mindflow.service.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.ZonedDateTime;
import java.util.*;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class MindflowController {

    private final MlClassifierService mlClassifierService;
    private final ThoughtParserService thoughtParserService;
    private final StorageService storageService;

    public MindflowController(MlClassifierService mlClassifierService,
                              ThoughtParserService thoughtParserService,
                              StorageService storageService) {
        this.mlClassifierService = mlClassifierService;
        this.thoughtParserService = thoughtParserService;
        this.storageService = storageService;
    }

    public record ClassifyRequest(String text) {}
    public record ParseRequest(String text, String now) {}
    public record SnoozeRequest(Integer minutes) {}
    public record HabitToggleRequest(String itemId, String date) {}

    @GetMapping("/health")
    public Map<String, Object> health() {
        Map<String, Object> meta = mlClassifierService.getModelMetadata();
        return Map.of(
            "status", "healthy",
            "service", "mindflow-java-engine",
            "model_classes", meta.get("classesCount"),
            "vocab_size", meta.get("vocab_size")
        );
    }

    @GetMapping("/model/info")
    public Map<String, Object> modelInfo() {
        return mlClassifierService.getModelMetadata();
    }

    @PostMapping("/classify")
    public MLPrediction classify(@RequestBody ClassifyRequest req) {
        return mlClassifierService.predict(req.text());
    }

    @PostMapping("/parse")
    public List<ParsedDraftItem> parse(@RequestBody ParseRequest req) {
        ZonedDateTime now = (req.now() != null && !req.now().isBlank())
            ? ZonedDateTime.parse(req.now())
            : ZonedDateTime.now();
        return thoughtParserService.parseBrainDump(req.text(), now, storageService.getSettings());
    }

    @GetMapping("/folders")
    public List<Map<String, Object>> getFolders() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (FolderKey fk : FolderKey.values()) {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("key", fk.getKey());
            map.put("name", fk.getName());
            map.put("shortName", fk.getShortName());
            map.put("pillLabel", fk.getPillLabel());
            map.put("color", fk.getColor());
            map.put("tabColor", fk.getTabColor());
            map.put("accentColor", fk.getAccentColor());
            map.put("description", fk.getDescription());
            map.put("exampleThoughts", fk.getExampleThoughts());
            map.put("defaultSlot", fk.getDefaultSlot());
            map.put("subfolders", fk.getSubfolders());
            list.add(map);
        }
        return list;
    }

    @GetMapping("/items")
    public List<Item> getItems() {
        return storageService.getItems();
    }

    @PostMapping("/items")
    public Item createItem(@RequestBody Item item) {
        return storageService.addItem(item);
    }

    @PostMapping("/items/batch")
    public List<Item> createItemsBatch(@RequestBody List<ParsedDraftItem> drafts) {
        return storageService.addItemsBatch(drafts);
    }

    @PutMapping("/items/{id}")
    public ResponseEntity<Item> updateItem(@PathVariable String id, @RequestBody Item item) {
        return storageService.updateItem(id, item)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @DeleteMapping("/items/{id}")
    public ResponseEntity<Void> deleteItem(@PathVariable String id) {
        return storageService.deleteItem(id)
            ? ResponseEntity.noContent().build()
            : ResponseEntity.notFound().build();
    }

    @PostMapping("/items/{id}/complete")
    public ResponseEntity<Item> completeItem(@PathVariable String id) {
        return storageService.completeItem(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/items/{id}/reopen")
    public ResponseEntity<Item> reopenItem(@PathVariable String id) {
        return storageService.reopenItem(id)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/items/{id}/snooze")
    public ResponseEntity<Item> snoozeItem(@PathVariable String id, @RequestBody(required = false) SnoozeRequest req) {
        int mins = (req != null && req.minutes() != null)
            ? req.minutes()
            : storageService.getSettings().getDefaultSnoozeMin();
        return storageService.snoozeItem(id, mins)
            .map(ResponseEntity::ok)
            .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/habits")
    public List<HabitLog> getHabits() {
        return storageService.getHabits();
    }

    @PostMapping("/habits/toggle")
    public List<HabitLog> toggleHabit(@RequestBody HabitToggleRequest req) {
        return storageService.toggleHabit(req.itemId(), req.date());
    }

    @GetMapping("/settings")
    public Settings getSettings() {
        return storageService.getSettings();
    }

    @PutMapping("/settings")
    public Settings updateSettings(@RequestBody Settings settings) {
        return storageService.updateSettings(settings);
    }

    @PostMapping("/reset")
    public Map<String, String> reset() {
        storageService.resetToSeed();
        return Map.of("status", "reset_complete");
    }
}
