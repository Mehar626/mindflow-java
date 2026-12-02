package com.mindflow.model;

import java.util.ArrayList;
import java.util.List;

public class ParsedDraftItem {
    private String id;
    private String title;
    private FolderKey folder;
    private double folderConfidence;
    private ItemType type;
    private String dueAt;
    private String startAt;
    private boolean allDay;
    private String recurrence;
    private String userReminderOverrides;
    private String sourceSpan;
    private boolean needsReview;
    private boolean sticky;
    private boolean wakeMe;
    private Priority priority;
    private List<Reminder> reminders = new ArrayList<>();

    public ParsedDraftItem() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public FolderKey getFolder() { return folder; }
    public void setFolder(FolderKey folder) { this.folder = folder; }

    public double getFolderConfidence() { return folderConfidence; }
    public void setFolderConfidence(double folderConfidence) { this.folderConfidence = folderConfidence; }

    public ItemType getType() { return type; }
    public void setType(ItemType type) { this.type = type; }

    public String getDueAt() { return dueAt; }
    public void setDueAt(String dueAt) { this.dueAt = dueAt; }

    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }

    public boolean isAllDay() { return allDay; }
    public void setAllDay(boolean allDay) { this.allDay = allDay; }

    public String getRecurrence() { return recurrence; }
    public void setRecurrence(String recurrence) { this.recurrence = recurrence; }

    public String getUserReminderOverrides() { return userReminderOverrides; }
    public void setUserReminderOverrides(String userReminderOverrides) { this.userReminderOverrides = userReminderOverrides; }

    public String getSourceSpan() { return sourceSpan; }
    public void setSourceSpan(String sourceSpan) { this.sourceSpan = sourceSpan; }

    public boolean isNeedsReview() { return needsReview; }
    public void setNeedsReview(boolean needsReview) { this.needsReview = needsReview; }

    public boolean isSticky() { return sticky; }
    public void setSticky(boolean sticky) { this.sticky = sticky; }

    public boolean isWakeMe() { return wakeMe; }
    public void setWakeMe(boolean wakeMe) { this.wakeMe = wakeMe; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public List<Reminder> getReminders() { return reminders; }
    public void setReminders(List<Reminder> reminders) { this.reminders = reminders; }
}
