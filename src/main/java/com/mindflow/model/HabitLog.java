package com.mindflow.model;

public class HabitLog {
    private String id;
    private String itemId;
    private String loggedAt; // YYYY-MM-DD
    private String source;   // "alert_tap" or "manual"

    public HabitLog() {}

    public HabitLog(String id, String itemId, String loggedAt, String source) {
        this.id = id;
        this.itemId = itemId;
        this.loggedAt = loggedAt;
        this.source = source;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getItemId() { return itemId; }
    public void setItemId(String itemId) { this.itemId = itemId; }

    public String getLoggedAt() { return loggedAt; }
    public void setLoggedAt(String loggedAt) { this.loggedAt = loggedAt; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
