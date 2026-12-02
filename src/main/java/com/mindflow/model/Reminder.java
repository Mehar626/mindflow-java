package com.mindflow.model;

public class Reminder {
    private String id;
    private String itemId;
    private String fireAt;
    private ReminderKind kind;
    private boolean sticky;
    private Integer repeatIntervalMin;
    private ReminderState state;
    private String origin; // "default" or "user_override"
    private String label;

    public Reminder() {}

    public Reminder(String id, String itemId, String fireAt, ReminderKind kind,
                    boolean sticky, Integer repeatIntervalMin, ReminderState state,
                    String origin, String label) {
        this.id = id;
        this.itemId = itemId;
        this.fireAt = fireAt;
        this.kind = kind;
        this.sticky = sticky;
        this.repeatIntervalMin = repeatIntervalMin;
        this.state = state;
        this.origin = origin;
        this.label = label;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }

    public String getFireAt() { return fireAt; }
    public void setFireAt(String fireAt) { this.fireAt = fireAt; }

    public ReminderKind getKind() { return kind; }
    public void setKind(ReminderKind kind) { this.kind = kind; }

    public boolean isSticky() { return sticky; }
    public void setSticky(boolean sticky) { this.sticky = sticky; }

    public Integer getRepeatIntervalMin() { return repeatIntervalMin; }
    public void setRepeatIntervalMin(Integer repeatIntervalMin) { this.repeatIntervalMin = repeatIntervalMin; }

    public ReminderState getState() { return state; }
    public void setState(ReminderState state) { this.state = state; }

    public String getOrigin() { return origin; }
    public void setOrigin(String origin) { this.origin = origin; }

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }
}
