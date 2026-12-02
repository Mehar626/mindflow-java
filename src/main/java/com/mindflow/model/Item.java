package com.mindflow.model;

import java.util.ArrayList;
import java.util.List;

public class Item {
    private String id;
    private String captureId;
    private String title;
    private FolderKey folder;
    private String subfolderId;
    private String subfolderName;
    private ItemType type;
    private String startAt;
    private String dueAt;
    private boolean allDay;
    private String timezone;
    private String recurrence;
    private ItemStatus status;
    private boolean sticky;
    private boolean wakeMe;
    private Priority priority;
    private String notes;
    private double folderConfidence;
    private boolean needsReview;
    private String sourceSpan;
    private String completedAt;
    private String createdAt;
    private String updatedAt;
    private List<Reminder> reminders = new ArrayList<>();

    public Item() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCaptureId() { return captureId; }
    public void setCaptureId(String captureId) { this.captureId = captureId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public FolderKey getFolder() { return folder; }
    public void setFolder(FolderKey folder) { this.folder = folder; }

    public String getSubfolderId() { return subfolderId; }
    public void setSubfolderId(String subfolderId) { this.subfolderId = subfolderId; }

    public String getSubfolderName() { return subfolderName; }
    public void setSubfolderName(String subfolderName) { this.subfolderName = subfolderName; }

    public ItemType getType() { return type; }
    public void setType(ItemType type) { this.type = type; }

    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }

    public String getDueAt() { return dueAt; }
    public void setDueAt(String dueAt) { this.dueAt = dueAt; }

    public boolean isAllDay() { return allDay; }
    public void setAllDay(boolean allDay) { this.allDay = allDay; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String timezone) { this.timezone = timezone; }

    public String getRecurrence() { return recurrence; }
    public void setRecurrence(String recurrence) { this.recurrence = recurrence; }

    public ItemStatus getStatus() { return status; }
    public void setStatus(ItemStatus status) { this.status = status; }

    public boolean isSticky() { return sticky; }
    public void setSticky(boolean sticky) { this.sticky = sticky; }

    public boolean isWakeMe() { return wakeMe; }
    public void setWakeMe(boolean wakeMe) { this.wakeMe = wakeMe; }

    public Priority getPriority() { return priority; }
    public void setPriority(Priority priority) { this.priority = priority; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public double getFolderConfidence() { return folderConfidence; }
    public void setFolderConfidence(double folderConfidence) { this.folderConfidence = folderConfidence; }

    public boolean isNeedsReview() { return needsReview; }
    public void setNeedsReview(boolean needsReview) { this.needsReview = needsReview; }

    public String getSourceSpan() { return sourceSpan; }
    public void setSourceSpan(String sourceSpan) { this.sourceSpan = sourceSpan; }

    public String getCompletedAt() { return completedAt; }
    public void setCompletedAt(String completedAt) { this.completedAt = completedAt; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    public List<Reminder> getReminders() { return reminders; }
    public void setReminders(List<Reminder> reminders) { this.reminders = reminders; }
}
