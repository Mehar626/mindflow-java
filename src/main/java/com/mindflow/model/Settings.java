package com.mindflow.model;

public class Settings {
    private String quietHoursStart = "23:00";
    private String quietHoursEnd = "07:00";
    private String wakeTime = "08:00";
    private String sleepTime = "22:00";
    private String slotFamily = "19:00";
    private String slotWork = "11:00";
    private String slotDefault = "18:00";
    private String eveningSlot = "20:00";
    private int defaultSnoozeMin = 10;
    private String weekStart = "sunday";
    private String theme = "light";
    private boolean privacyMode = false;
    private boolean overdueRelax = true;
    private boolean notificationsEnabled = false;

    public Settings() {}

    public static Settings defaultSettings() {
        return new Settings();
    }

    public String getQuietHoursStart() { return quietHoursStart; }
    public void setQuietHoursStart(String quietHoursStart) { this.quietHoursStart = quietHoursStart; }

    public String getQuietHoursEnd() { return quietHoursEnd; }
    public void setQuietHoursEnd(String quietHoursEnd) { this.quietHoursEnd = quietHoursEnd; }

    public String getWakeTime() { return wakeTime; }
    public void setWakeTime(String wakeTime) { this.wakeTime = wakeTime; }

    public String getSleepTime() { return sleepTime; }
    public void setSleepTime(String sleepTime) { this.sleepTime = sleepTime; }

    public String getSlotFamily() { return slotFamily; }
    public void setSlotFamily(String slotFamily) { this.slotFamily = slotFamily; }

    public String getSlotWork() { return slotWork; }
    public void setSlotWork(String slotWork) { this.slotWork = slotWork; }

    public String getSlotDefault() { return slotDefault; }
    public void setSlotDefault(String slotDefault) { this.slotDefault = slotDefault; }

    public String getEveningSlot() { return eveningSlot; }
    public void setEveningSlot(String eveningSlot) { this.eveningSlot = eveningSlot; }

    public int getDefaultSnoozeMin() { return defaultSnoozeMin; }
    public void setDefaultSnoozeMin(int defaultSnoozeMin) { this.defaultSnoozeMin = defaultSnoozeMin; }

    public String getWeekStart() { return weekStart; }
    public void setWeekStart(String weekStart) { this.weekStart = weekStart; }

    public String getTheme() { return theme; }
    public void setTheme(String theme) { this.theme = theme; }

    public boolean isPrivacyMode() { return privacyMode; }
    public void setPrivacyMode(boolean privacyMode) { this.privacyMode = privacyMode; }

    public boolean isOverdueRelax() { return overdueRelax; }
    public void setOverdueRelax(boolean overdueRelax) { this.overdueRelax = overdueRelax; }

    public boolean isNotificationsEnabled() { return notificationsEnabled; }
    public void setNotificationsEnabled(boolean notificationsEnabled) { this.notificationsEnabled = notificationsEnabled; }
}
