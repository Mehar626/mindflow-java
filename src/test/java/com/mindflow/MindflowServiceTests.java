package com.mindflow;

import com.mindflow.model.*;
import com.mindflow.service.MlClassifierService;
import com.mindflow.service.ReminderPlannerService;
import com.mindflow.service.ThoughtParserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class MindflowServiceTests {

    @Autowired
    private MlClassifierService mlClassifierService;

    @Autowired
    private ThoughtParserService thoughtParserService;

    @Autowired
    private ReminderPlannerService reminderPlannerService;

    @Test
    void mlModelLoadsAndClassifiesThoughts() {
        MLPrediction pred = mlClassifierService.predict("finish assignment by 10 pm");
        assertEquals(FolderKey.WORK_STUDY, pred.getFolder());
        assertTrue(pred.getConfidence() > 0.5);
    }

    @Test
    void masterBrainDumpTestCase() {
        String input = "Hey I need to hydrate myself, talk to mom today, order dinner by 8.30, finish assignment by 10 pm, and apply for intern by 9 am tomorrow";
        ZonedDateTime now = ZonedDateTime.of(2026, 11, 28, 14, 0, 0, 0, ZoneId.of("Asia/Kolkata"));
        List<ParsedDraftItem> items = thoughtParserService.parseBrainDump(input, now, Settings.defaultSettings());

        assertEquals(5, items.size());
        assertTrue(items.stream().anyMatch(i -> i.getFolder() == FolderKey.HEALTH_SELFCARE && i.getType() == ItemType.HABIT));
        assertTrue(items.stream().anyMatch(i -> i.getFolder() == FolderKey.FAMILY_PEOPLE && i.getType() == ItemType.FOLLOW_UP));
        assertTrue(items.stream().anyMatch(i -> i.getFolder() == FolderKey.LIFE_ADMIN && i.getType() == ItemType.DEADLINE));
        assertTrue(items.stream().anyMatch(i -> i.getFolder() == FolderKey.WORK_STUDY && i.getType() == ItemType.DEADLINE));
    }

    @Test
    void quietHoursAdjustsT6hToPreviousEvening() {
        ZonedDateTime due = ZonedDateTime.of(2026, 11, 29, 9, 0, 0, 0, ZoneId.of("Asia/Kolkata"));
        ZonedDateTime rawT6h = due.minusHours(6); // 3:00 AM (inside 23:00-07:00 quiet hours)
        Settings settings = Settings.defaultSettings();

        assertTrue(reminderPlannerService.isInsideQuietHours(rawT6h, settings));
        ZonedDateTime adjusted = reminderPlannerService.adjustForQuietHours(rawT6h, true, due, settings);
        assertEquals(20, adjusted.getHour());
        assertEquals(28, adjusted.getDayOfMonth());
    }
}
