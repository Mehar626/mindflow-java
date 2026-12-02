package com.mindflow.model;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.List;

public enum FolderKey {
    WORK_STUDY(
        "work_study",
        "Work & Study",
        "Work",
        "WORK & STUDY",
        "#CCE5FF",
        "#99CCFF",
        "#3B82F6",
        "Assignments, exams, classes, internships, applications, meetings, projects",
        "\"finish assignment by 10 pm\", \"apply for intern by 9 am tomorrow\"",
        "11:00",
        List.of("COST", "CRITICAL THINKING", "ENTREPRENEURSHIP", "INVESTEMENT", "MIS", "PRODUCTION")
    ),
    FAMILY_PEOPLE(
        "family_people",
        "Family & People",
        "Family",
        "FAMILY & PEOPLE",
        "#FCD9E6",
        "#F9B8D0",
        "#EC4899",
        "Family, friends, partner, professors and mentors, birthdays, social plans",
        "\"talk to mom today\", \"call Riya on Sunday\"",
        "19:00",
        List.of("Family", "Friends", "Mentors", "Birthdays")
    ),
    HEALTH_SELFCARE(
        "health_selfcare",
        "Health & Self-care",
        "Health",
        "HEALTH & SELF-CARE",
        "#D9EDCC",
        "#C5E8B5",
        "#22C55E",
        "Hydration, sleep, nutritious meals, exercise, medicines, mood",
        "\"hydrate myself\", \"gym at 6\"",
        "18:00",
        List.of("Hydration", "Fitness", "Medication", "Nutrition")
    ),
    GOALS_GROWTH(
        "goals_growth",
        "Goals & Growth",
        "Goals",
        "GOALS & GROWTH",
        "#FFCC99",
        "#FFB870",
        "#F97316",
        "Long-term goals, habits to build, skills, savings targets, reading lists",
        "\"finish 20 LeetCode problems this month\"",
        "18:00",
        List.of("Coding", "Reading", "Finance", "Career")
    ),
    LIFE_ADMIN(
        "life_admin",
        "Life Admin & Errands",
        "Life Admin",
        "LIFE ADMIN",
        "#FDFBA0",
        "#FDE74C",
        "#EAB308",
        "Food orders, bills, shopping, travel, documents, chores, money",
        "\"order dinner by 8.30\", \"pay hostel fee by Friday\"",
        "18:00",
        List.of("Food & Dining", "Bills", "Chores", "Shopping")
    ),
    IDEAS_JOURNAL(
        "ideas_journal",
        "Ideas & Journal",
        "Ideas",
        "IDEAS & JOURNAL",
        "#DDD6FE",
        "#C4B5FD",
        "#8B5CF6",
        "Loose thoughts, ideas, reflections, quotes, things with no action",
        "\"project idea: mood-based playlists\"",
        "18:00",
        List.of("Project Ideas", "Reflections", "Quotes", "Brainstorm")
    );

    private final String key;
    private final String name;
    private final String shortName;
    private final String pillLabel;
    private final String color;
    private final String tabColor;
    private final String accentColor;
    private final String description;
    private final String exampleThoughts;
    private final String defaultSlot;
    private final List<String> subfolders;

    FolderKey(String key, String name, String shortName, String pillLabel,
              String color, String tabColor, String accentColor,
              String description, String exampleThoughts, String defaultSlot,
              List<String> subfolders) {
        this.key = key;
        this.name = name;
        this.shortName = shortName;
        this.pillLabel = pillLabel;
        this.color = color;
        this.tabColor = tabColor;
        this.accentColor = accentColor;
        this.description = description;
        this.exampleThoughts = exampleThoughts;
        this.defaultSlot = defaultSlot;
        this.subfolders = subfolders;
    }

    @JsonValue
    public String getKey() {
        return key;
    }

    public String getName() { return name; }
    public String getShortName() { return shortName; }
    public String getPillLabel() { return pillLabel; }
    public String getColor() { return color; }
    public String getTabColor() { return tabColor; }
    public String getAccentColor() { return accentColor; }
    public String getDescription() { return description; }
    public String getExampleThoughts() { return exampleThoughts; }
    public String getDefaultSlot() { return defaultSlot; }
    public List<String> getSubfolders() { return subfolders; }

    public static FolderKey fromKey(String key) {
        for (FolderKey fk : values()) {
            if (fk.key.equalsIgnoreCase(key)) {
                return fk;
            }
        }
        return IDEAS_JOURNAL;
    }
}
