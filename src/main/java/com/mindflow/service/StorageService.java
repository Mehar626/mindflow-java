package com.mindflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mindflow.model.*;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

@Service
public class StorageService {

    private final ObjectMapper objectMapper;
    private final ReminderPlannerService reminderPlannerService;
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    @Value("${mindflow.storage.file:data/mindflow-db.json}")
    private String storageFilePath;

    private DatabaseState state = new DatabaseState();

    public static class DatabaseState {
        private List<Item> items = new ArrayList<>();
        private List<HabitLog> habits = new ArrayList<>();
        private Settings settings = Settings.defaultSettings();

        public List<Item> getItems() { return items; }
        public void setItems(List<Item> items) { this.items = items; }
        public List<HabitLog> getHabits() { return habits; }
        public void setHabits(List<HabitLog> habits) { this.habits = habits; }
        public Settings getSettings() { return settings; }
        public void setSettings(Settings settings) { this.settings = settings; }
    }

    public StorageService(ObjectMapper objectMapper, ReminderPlannerService reminderPlannerService) {
        this.objectMapper = objectMapper;
        this.reminderPlannerService = reminderPlannerService;
    }

    @PostConstruct
    public void init() {
        loadFromDisk();
    }

    private void loadFromDisk() {
        lock.writeLock().lock();
        try {
            File file = new File(storageFilePath);
            if (file.exists()) {
                this.state = objectMapper.readValue(file, DatabaseState.class);
                if (this.state.getSettings() == null) {
                    this.state.setSettings(Settings.defaultSettings());
                }
            } else {
                this.state = new DatabaseState();
                this.state.setItems(createSeedItems());
                this.state.setSettings(Settings.defaultSettings());
                saveToDisk();
            }
        } catch (IOException e) {
            this.state = new DatabaseState();
            this.state.setItems(createSeedItems());
        } finally {
            lock.writeLock().unlock();
        }
    }

    private void saveToDisk() {
        try {
            File file = new File(storageFilePath);
            if (file.getParentFile() != null && !file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(file, state);
        } catch (IOException e) {
            throw new RuntimeException("Failed to persist Mindflow database", e);
        }
    }

    public List<Item> getItems() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(state.getItems());
        } finally {
            lock.readLock().unlock();
        }
    }

    public Item addItem(Item item) {
        lock.writeLock().lock();
        try {
            if (item.getId() == null || item.getId().isBlank()) {
                item.setId("item-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4));
            }
            String nowIso = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            if (item.getCreatedAt() == null) item.setCreatedAt(nowIso);
            item.setUpdatedAt(nowIso);
            if (item.getStatus() == null) item.setStatus(ItemStatus.OPEN);
            if (item.getReminders() == null || item.getReminders().isEmpty()) {
                var planned = reminderPlannerService.planReminders(
                    item.getId(), item.getType(), item.getFolder(),
                    item.getDueAt(), item.getStartAt(), item.isSticky(),
                    item.isWakeMe(), null, ZonedDateTime.now(), state.getSettings()
                );
                item.setReminders(planned.getReminders());
            }
            state.getItems().add(0, item);
            saveToDisk();
            return item;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<Item> addItemsBatch(List<ParsedDraftItem> drafts) {
        lock.writeLock().lock();
        try {
            List<Item> created = new ArrayList<>();
            String nowIso = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            for (ParsedDraftItem d : drafts) {
                Item item = new Item();
                String id = "item-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4);
                item.setId(id);
                item.setTitle(d.getTitle());
                item.setFolder(d.getFolder());
                item.setType(d.getType());
                item.setDueAt(d.getDueAt());
                item.setStartAt(d.getStartAt());
                item.setAllDay(d.isAllDay());
                item.setTimezone(TimeZone.getDefault().getID());
                item.setRecurrence(d.getRecurrence());
                item.setStatus(ItemStatus.OPEN);
                item.setSticky(d.isSticky());
                item.setWakeMe(d.isWakeMe());
                item.setPriority(d.getPriority() != null ? d.getPriority() : Priority.MEDIUM);
                item.setFolderConfidence(d.getFolderConfidence());
                item.setNeedsReview(d.isNeedsReview());
                item.setSourceSpan(d.getSourceSpan());
                item.setCreatedAt(nowIso);
                item.setUpdatedAt(nowIso);
                if (d.getReminders() != null) {
                    for (Reminder r : d.getReminders()) {
                        r.setItemId(id);
                    }
                    item.setReminders(d.getReminders());
                }
                state.getItems().add(0, item);
                created.add(item);
            }
            saveToDisk();
            return created;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<Item> updateItem(String id, Item updated) {
        lock.writeLock().lock();
        try {
            for (int i = 0; i < state.getItems().size(); i++) {
                if (state.getItems().get(i).getId().equals(id)) {
                    updated.setId(id);
                    updated.setUpdatedAt(ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                    state.getItems().set(i, updated);
                    saveToDisk();
                    return Optional.of(updated);
                }
            }
            return Optional.empty();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean deleteItem(String id) {
        lock.writeLock().lock();
        try {
            boolean removed = state.getItems().removeIf(it -> it.getId().equals(id));
            if (removed) saveToDisk();
            return removed;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<Item> completeItem(String id) {
        lock.writeLock().lock();
        try {
            for (Item item : state.getItems()) {
                if (item.getId().equals(id)) {
                    String nowIso = ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
                    item.setStatus(ItemStatus.DONE);
                    item.setCompletedAt(nowIso);
                    item.setUpdatedAt(nowIso);
                    saveToDisk();
                    return Optional.of(item);
                }
            }
            return Optional.empty();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<Item> reopenItem(String id) {
        lock.writeLock().lock();
        try {
            for (Item item : state.getItems()) {
                if (item.getId().equals(id)) {
                    item.setStatus(ItemStatus.OPEN);
                    item.setCompletedAt(null);
                    item.setUpdatedAt(ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                    saveToDisk();
                    return Optional.of(item);
                }
            }
            return Optional.empty();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Optional<Item> snoozeItem(String id, int minutes) {
        lock.writeLock().lock();
        try {
            for (Item item : state.getItems()) {
                if (item.getId().equals(id)) {
                    ZonedDateTime newDue = ZonedDateTime.now().plusMinutes(minutes);
                    item.setDueAt(newDue.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                    item.setStatus(ItemStatus.OPEN);
                    item.setUpdatedAt(ZonedDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
                    saveToDisk();
                    return Optional.of(item);
                }
            }
            return Optional.empty();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<HabitLog> getHabits() {
        lock.readLock().lock();
        try {
            return new ArrayList<>(state.getHabits());
        } finally {
            lock.readLock().unlock();
        }
    }

    public List<HabitLog> toggleHabit(String itemId, String dateStr) {
        lock.writeLock().lock();
        try {
            String targetDate = (dateStr == null || dateStr.isBlank()) ? LocalDate.now().toString() : dateStr;
            boolean exists = state.getHabits().stream()
                .anyMatch(h -> h.getItemId().equals(itemId) && h.getLoggedAt().equals(targetDate));
            if (exists) {
                state.getHabits().removeIf(h -> h.getItemId().equals(itemId) && h.getLoggedAt().equals(targetDate));
            } else {
                state.getHabits().add(new HabitLog("habit-" + System.currentTimeMillis(), itemId, targetDate, "manual"));
            }
            saveToDisk();
            return new ArrayList<>(state.getHabits());
        } finally {
            lock.writeLock().unlock();
        }
    }

    public Settings getSettings() {
        lock.readLock().lock();
        try {
            return state.getSettings();
        } finally {
            lock.readLock().unlock();
        }
    }

    public Settings updateSettings(Settings newSettings) {
        lock.writeLock().lock();
        try {
            state.setSettings(newSettings);
            saveToDisk();
            return state.getSettings();
        } finally {
            lock.writeLock().unlock();
        }
    }

    public void resetToSeed() {
        lock.writeLock().lock();
        try {
            state.setItems(createSeedItems());
            state.setHabits(new ArrayList<>());
            state.setSettings(Settings.defaultSettings());
            saveToDisk();
        } finally {
            lock.writeLock().unlock();
        }
    }

    private List<Item> createSeedItems() {
        ZonedDateTime now = ZonedDateTime.now();
        String nowIso = now.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
        Settings def = Settings.defaultSettings();

        List<Item> seeds = new ArrayList<>();
        seeds.add(buildSeed("seed-1", "Hydrate myself", FolderKey.HEALTH_SELFCARE, "Hydration",
            ItemType.HABIT, now.plusHours(1), false, Priority.MEDIUM, "Drink at least 8 glasses of water today. Refill bottle.", 0.96, "hourly", now, def, nowIso));
        seeds.add(buildSeed("seed-2", "Talk to mom", FolderKey.FAMILY_PEOPLE, "Family",
            ItemType.FOLLOW_UP, now.withHour(19).withMinute(0).withSecond(0).withNano(0), true, Priority.HIGH, "Ask about weekend dinner plans.", 0.94, null, now, def, nowIso));
        seeds.add(buildSeed("seed-3", "Order dinner", FolderKey.LIFE_ADMIN, "Food & Dining",
            ItemType.DEADLINE, now.withHour(20).withMinute(30).withSecond(0).withNano(0), true, Priority.MEDIUM, "Order healthy bowl before kitchen closes.", 0.92, null, now, def, nowIso));
        seeds.add(buildSeed("seed-4", "Finish assignment", FolderKey.WORK_STUDY, "MIS",
            ItemType.DEADLINE, now.withHour(22).withMinute(0).withSecond(0).withNano(0), true, Priority.HIGH, "Submit MIS case study PDF on portal.", 0.97, null, now, def, nowIso));
        seeds.add(buildSeed("seed-5", "Apply for intern", FolderKey.WORK_STUDY, "ENTREPRENEURSHIP",
            ItemType.DEADLINE, now.plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0), true, Priority.HIGH, "Attach updated resume and portfolio link.", 0.95, null, now, def, nowIso));
        seeds.add(buildSeed("seed-6", "Finish 20 LeetCode problems", FolderKey.GOALS_GROWTH, "Coding",
            ItemType.GOAL, null, false, Priority.MEDIUM, "Focus on graphs and dynamic programming.", 0.93, null, now, def, nowIso));
        seeds.add(buildSeed("seed-7", "Project idea: mood-based playlists", FolderKey.IDEAS_JOURNAL, "Project Ideas",
            ItemType.NOTE, null, false, Priority.LOW, "Use Spotify audio features + valence/energy clustering.", 0.91, null, now, def, nowIso));

        return seeds;
    }

    private Item buildSeed(String id, String title, FolderKey folder, String subfolder,
                           ItemType type, ZonedDateTime due, boolean sticky, Priority priority,
                           String notes, double conf, String recurrence,
                           ZonedDateTime now, Settings settings, String nowIso) {
        Item item = new Item();
        item.setId(id);
        item.setTitle(title);
        item.setFolder(folder);
        item.setSubfolderName(subfolder);
        item.setType(type);
        item.setDueAt(due != null ? due.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME) : null);
        item.setAllDay(due == null);
        item.setTimezone(TimeZone.getDefault().getID());
        item.setRecurrence(recurrence);
        item.setStatus(ItemStatus.OPEN);
        item.setSticky(sticky);
        item.setWakeMe(false);
        item.setPriority(priority);
        item.setNotes(notes);
        item.setFolderConfidence(conf);
        item.setNeedsReview(false);
        item.setSourceSpan(title.toLowerCase());
        item.setCreatedAt(nowIso);
        item.setUpdatedAt(nowIso);

        var planned = reminderPlannerService.planReminders(
            id, type, folder, item.getDueAt(), null, sticky, false, null, now, settings
        );
        item.setReminders(planned.getReminders());
        return item;
    }
}
