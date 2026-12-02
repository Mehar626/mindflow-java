package com.mindflow.service;

import com.mindflow.model.*;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class ReminderPlannerService {

    public static class PlannedSchedule {
        private final List<Reminder> reminders;
        private final boolean sticky;

        public PlannedSchedule(List<Reminder> reminders, boolean sticky) {
            this.reminders = reminders;
            this.sticky = sticky;
        }

        public List<Reminder> getReminders() { return reminders; }
        public boolean isSticky() { return sticky; }
    }

    private record Candidate(ZonedDateTime time, ReminderKind kind, boolean isT6h, String label) {}

    public boolean isInsideQuietHours(ZonedDateTime date, Settings settings) {
        String[] startParts = settings.getQuietHoursStart().split(":");
        String[] endParts = settings.getQuietHoursEnd().split(":");
        int startVal = Integer.parseInt(startParts[0]) * 60 + Integer.parseInt(startParts[1]);
        int endVal = Integer.parseInt(endParts[0]) * 60 + Integer.parseInt(endParts[1]);

        int timeVal = date.getHour() * 60 + date.getMinute();
        if (startVal > endVal) {
            return timeVal >= startVal || timeVal < endVal;
        } else {
            return timeVal >= startVal && timeVal < endVal;
        }
    }

    public ZonedDateTime adjustForQuietHours(ZonedDateTime date, boolean isT6h, ZonedDateTime dueDate, Settings settings) {
        if (!isInsideQuietHours(date, settings)) {
            return date;
        }

        String[] endParts = settings.getQuietHoursEnd().split(":");
        int endHour = Integer.parseInt(endParts[0]);
        int endMin = Integer.parseInt(endParts[1]);

        String[] eveningParts = settings.getEveningSlot().split(":");
        int eveningHour = Integer.parseInt(eveningParts[0]);
        int eveningMin = Integer.parseInt(eveningParts[1]);

        if (isT6h) {
            return date.minusDays(1)
                .withHour(eveningHour)
                .withMinute(eveningMin)
                .withSecond(0)
                .withNano(0);
        }

        ZonedDateTime adjusted = date.withHour(endHour).withMinute(endMin).withSecond(0).withNano(0);
        if (dueDate != null && !adjusted.isBefore(dueDate)) {
            return dueDate.minusMinutes(15);
        }
        return adjusted;
    }

    public PlannedSchedule planReminders(
        String itemId,
        ItemType type,
        FolderKey folder,
        String dueAtIso,
        String startAtIso,
        Boolean stickyOverride,
        boolean wakeMe,
        String userReminderOverrides,
        ZonedDateTime now,
        Settings settings
    ) {
        if (userReminderOverrides != null && userReminderOverrides.toLowerCase().contains("don't remind")) {
            return new PlannedSchedule(List.of(), false);
        }

        List<Reminder> reminders = new ArrayList<>();
        String targetStr = dueAtIso != null ? dueAtIso : startAtIso;
        ZonedDateTime targetDate = targetStr != null ? ZonedDateTime.parse(targetStr) : null;
        boolean isSticky = stickyOverride != null && stickyOverride;

        if (type == ItemType.DEADLINE && targetDate != null) {
            isSticky = true;
            double diffHours = Duration.between(now, targetDate).toMinutes() / 60.0;
            List<Candidate> candidates = new ArrayList<>();

            if (diffHours <= 3.5 || folder == FolderKey.LIFE_ADMIN) {
                candidates.add(new Candidate(targetDate.minusMinutes(30), ReminderKind.PRE, false, "30 min before"));
                candidates.add(new Candidate(targetDate.minusMinutes(10), ReminderKind.HEADS_UP, false, "10 min before"));
                candidates.add(new Candidate(targetDate, ReminderKind.DUE, false, "Due time"));
            } else {
                if (diffHours >= 6) {
                    candidates.add(new Candidate(targetDate.minusHours(6), ReminderKind.PRE, true, "6h before (quiet hours adjusted)"));
                }
                if (diffHours >= 3) {
                    candidates.add(new Candidate(targetDate.minusHours(3), ReminderKind.PRE, false, "3h before"));
                }
                candidates.add(new Candidate(targetDate.minusHours(1), ReminderKind.PRE, false, "1h before"));
                candidates.add(new Candidate(targetDate.minusMinutes(15), ReminderKind.HEADS_UP, false, "15 min heads-up"));
                candidates.add(new Candidate(targetDate, ReminderKind.DUE, false, "Due time"));
            }

            for (int i = 0; i < candidates.size(); i++) {
                Candidate c = candidates.get(i);
                ZonedDateTime fireDate = c.time();
                if (isInsideQuietHours(fireDate, settings)) {
                    if (!(c.kind() == ReminderKind.DUE && wakeMe)) {
                        fireDate = adjustForQuietHours(fireDate, c.isT6h(), targetDate, settings);
                    }
                }
                boolean remSticky = isSticky && (c.kind() == ReminderKind.HEADS_UP || c.kind() == ReminderKind.DUE || i >= candidates.size() - 2);
                reminders.add(new Reminder(
                    "rem-" + itemId + "-" + i + "-" + fireDate.toInstant().toEpochMilli(),
                    itemId,
                    fireDate.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    c.kind(),
                    remSticky,
                    10,
                    ReminderState.SCHEDULED,
                    "default",
                    c.label()
                ));
            }
        } else if (type == ItemType.EVENT && targetDate != null) {
            double diffHours = Duration.between(now, targetDate).toMinutes() / 60.0;
            if (diffHours >= 24) {
                ZonedDateTime dayBefore = targetDate.minusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
                reminders.add(new Reminder(
                    "rem-" + itemId + "-1d",
                    itemId,
                    dayBefore.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    ReminderKind.PRE,
                    false,
                    null,
                    ReminderState.SCHEDULED,
                    "default",
                    "1 day before (9 AM)"
                ));
            }
            reminders.add(new Reminder(
                "rem-" + itemId + "-1h",
                itemId,
                targetDate.minusHours(1).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                ReminderKind.PRE,
                false,
                null,
                ReminderState.SCHEDULED,
                "default",
                "1h before"
            ));
            reminders.add(new Reminder(
                "rem-" + itemId + "-15m",
                itemId,
                targetDate.minusMinutes(15).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                ReminderKind.HEADS_UP,
                false,
                null,
                ReminderState.SCHEDULED,
                "default",
                "15 min before"
            ));
        } else if (type == ItemType.FOLLOW_UP) {
            isSticky = true;
            String slotTime = settings.getSlotDefault();
            if (folder == FolderKey.FAMILY_PEOPLE) {
                slotTime = settings.getSlotFamily();
            } else if (folder == FolderKey.WORK_STUDY) {
                slotTime = settings.getSlotWork();
            }
            String[] slotParts = slotTime.split(":");
            int slotH = Integer.parseInt(slotParts[0]);
            int slotM = Integer.parseInt(slotParts[1]);

            ZonedDateTime fireDate = now;
            if (targetDate != null && !targetDate.toLocalDate().equals(now.toLocalDate())) {
                fireDate = fireDate.withYear(targetDate.getYear())
                    .withMonth(targetDate.getMonthValue())
                    .withDayOfMonth(targetDate.getDayOfMonth());
            }
            fireDate = fireDate.withHour(slotH).withMinute(slotM).withSecond(0).withNano(0);

            if (fireDate.isBefore(now) && (targetDate == null || targetDate.toLocalDate().equals(now.toLocalDate()))) {
                fireDate = now.plusMinutes(15);
            }

            reminders.add(new Reminder(
                "rem-" + itemId + "-slot",
                itemId,
                fireDate.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                ReminderKind.SLOT,
                true,
                10,
                ReminderState.SCHEDULED,
                "default",
                "Evening slot (" + slotTime + ")"
            ));
        } else if (type == ItemType.HABIT) {
            isSticky = false;
            int wakeH = Integer.parseInt(settings.getWakeTime().split(":")[0]);
            int sleepH = Integer.parseInt(settings.getSleepTime().split(":")[0]);
            int startHour = Math.max(wakeH, now.getHour() + 1);

            for (int h = startHour; h <= sleepH; h++) {
                ZonedDateTime habitTime = now.withHour(h).withMinute(0).withSecond(0).withNano(0);
                String labelHour = h > 12 ? (h - 12) + " PM" : (h == 12 ? "12 PM" : h + " AM");
                reminders.add(new Reminder(
                    "rem-" + itemId + "-h" + h,
                    itemId,
                    habitTime.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    ReminderKind.RECURRING,
                    false,
                    60,
                    ReminderState.SCHEDULED,
                    "default",
                    "Habit reminder at " + labelHour
                ));
            }
        }

        reminders.sort(Comparator.comparing(r -> ZonedDateTime.parse(r.getFireAt())));
        return new PlannedSchedule(reminders, isSticky);
    }
}
