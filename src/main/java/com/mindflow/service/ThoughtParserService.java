package com.mindflow.service;

import com.mindflow.model.*;
import org.springframework.stereotype.Service;

import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ThoughtParserService {

    private final MlClassifierService mlClassifierService;
    private final ReminderPlannerService reminderPlannerService;

    public record SegmentationResult(String span, String cleanText) {}
    public record FolderClassification(FolderKey folder, double confidence) {}
    public record TimeResolution(String dueAt, String startAt, boolean allDay, double timeConfidence) {}

    private static final Pattern LIST_PREFIX = Pattern.compile("(?:^|\\s+)(?:\\d+[.)]|[-*•])\\s+");
    private static final Pattern SENTENCE_SPLIT = Pattern.compile("(?<!\\d)\\.(?!\\d)(?:\\s+|$)");
    private static final Pattern CONNECTOR_SPLIT = Pattern.compile(
        "(?:,\\s*(?:and\\s+)?|\\band\\s+oh\\b|\\band\\s+also\\b|\\band\\s+then\\b|\\boh\\s+also\\b|\\bafter\\s+that\\b|\\bplus\\b|\\bthen\\b|\\balso\\b|\\band\\b)",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern FILLER_PREFIX = Pattern.compile(
        "^(?:hey\\s+)?(?:i\\s+need\\s+to\\s+|i\\s+have\\s+to\\s+|i\\s+must\\s+|i\\s+wanna\\s+|i\\s+want\\s+to\\s+|remember\\s+to\\s+|please\\s+|and\\s+|oh\\s+|also\\s+)",
        Pattern.CASE_INSENSITIVE
    );
    private static final Pattern TIME_PATTERN = Pattern.compile(
        "(?:by|at)\\s+(\\d{1,2})(?:[:.](\\d{2}))?\\s*(am|pm)?",
        Pattern.CASE_INSENSITIVE
    );

    public ThoughtParserService(MlClassifierService mlClassifierService,
                                ReminderPlannerService reminderPlannerService) {
        this.mlClassifierService = mlClassifierService;
        this.reminderPlannerService = reminderPlannerService;
    }

    public List<SegmentationResult> segmentThoughts(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }

        String normalized = LIST_PREFIX.matcher(text.trim()).replaceAll("\n");
        List<SegmentationResult> results = new ArrayList<>();
        String[] lines = normalized.split("[\\r\\n;]+");

        for (String line : lines) {
            if (line.isBlank()) continue;
            String[] sentences = SENTENCE_SPLIT.split(line);
            for (String sent : sentences) {
                if (sent.isBlank()) continue;
                String[] subs = CONNECTOR_SPLIT.split(sent);
                for (String sub : subs) {
                    String trimmed = sub.trim();
                    String clean = FILLER_PREFIX.matcher(trimmed).replaceFirst("").trim();
                    if (clean.length() > 1) {
                        results.add(new SegmentationResult(trimmed, clean));
                    }
                }
            }
        }

        if (results.isEmpty() && !text.trim().isEmpty()) {
            String trimmed = text.trim();
            String clean = trimmed.replaceFirst("(?i)^(?:hey\\s+)?(?:i\\s+need\\s+to\\s+|i\\s+have\\s+to\\s+)", "").trim();
            results.add(new SegmentationResult(trimmed, clean));
        }

        return results;
    }

    public FolderClassification classifyFolder(String text) {
        MLPrediction mlPred = mlClassifierService.predict(text);
        if (mlPred.getConfidence() >= 0.75) {
            return new FolderClassification(mlPred.getFolder(), mlPred.getConfidence());
        }

        String lower = " " + text.toLowerCase().replaceAll("[^a-z0-9\\s]", " ") + " ";
        Map<FolderKey, Integer> scores = new EnumMap<>(FolderKey.class);
        for (FolderKey fk : FolderKey.values()) {
            scores.put(fk, 0);
        }

        // Work & Study
        if (matches(lower, "\\b(?:assignment|assignments|homework|hw|exam|exams|quiz|quizzes|midterm|midterms|finals|test|tests|essay|essays|paper|papers|thesis|dissertation|project|projects|report|reports|presentation|slides|deck|pitch|lab|experiment|syllabus|lecture|lectures|class|classes|course|courses|curriculum|module|professor|prof|teacher|ta|tutor|submission|submit|turn in|due|deadline|attendance|grade|grades|gpa|cgpa|degree|diploma|college|school|university|campus|semester|term|math|maths|mathematics|calculus|algebra|physics|chemistry|biology|history|geography|economics|accounting|finance course|statistics|stats|psychology|sociology|philosophy|literature|cost|mis|production|computer science|data structures|algorithms)\\b")) {
            scores.merge(FolderKey.WORK_STUDY, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:intern|internship|job|jobs|hiring|career|apply|application|resume|cv|cover letter|portfolio|interview|linkedin|referral|offer letter|placement|placements)\\b")) {
            scores.merge(FolderKey.WORK_STUDY, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:office|work|client|clients|meeting|sync|standup|sprint|agile|colleague|colleagues|coworker|coworkers|manager|boss|code|coding|dev|pr|pull request|commit|repo|repository|github|git|bug|fix bug|deploy|production issue)\\b")) {
            scores.merge(FolderKey.WORK_STUDY, 4, Integer::sum);
        }
        if (matches(lower, "\\b(?:study|studying|revise|revision|prep|prepare for|read chapter|study group)\\b")) {
            scores.merge(FolderKey.WORK_STUDY, 5, Integer::sum);
        }

        // Family & People
        if (matches(lower, "\\b(?:mom|dad|mother|father|mama|papa|parents|mummy|mum|sister|brother|sis|bro|sibling|siblings|grandma|grandmother|grandpa|grandfather|grandparents|cousin|cousins|uncle|aunt|family|son|daughter|kid|kids|child|children|nephew|niece)\\b")) {
            scores.merge(FolderKey.FAMILY_PEOPLE, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:friend|friends|bestie|buddy|mate|roommate|roommates|flatmate|flatmates|partner|girlfriend|boyfriend|gf|bf|wife|husband|spouse|fiance|fiancee|date|dates)\\b")) {
            scores.merge(FolderKey.FAMILY_PEOPLE, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:call|phone|talk to|speak with|speak to|catch up with|catch up|visit|check in on|facetime|whatsapp|text|message|chat with|hang out|meet up with|meet with|see|congratulate)\\b")) {
            scores.merge(FolderKey.FAMILY_PEOPLE, 4, Integer::sum);
        }
        if (matches(lower, "\\b(?:birthday|bday|anniversary|wedding|reunion|party|baby shower|housewarming|social|dinner with|lunch with|drinks with|coffee with)\\b")) {
            scores.merge(FolderKey.FAMILY_PEOPLE, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:riya|rahul|rohit|priya|arjun|ananya|aadhya|neha|pooja|vikram|aditi|karan|alex|sarah|john|emma|david)\\b")) {
            scores.merge(FolderKey.FAMILY_PEOPLE, 5, Integer::sum);
        }

        // Health & Self-care
        if (matches(lower, "\\b(?:hydrate|hydration|water|drink water|water bottle|drink more water|electrolytes|fluids)\\b")) {
            scores.merge(FolderKey.HEALTH_SELFCARE, 8, Integer::sum);
        }
        if (matches(lower, "\\b(?:gym|workout|working out|exercise|exercising|fitness|run|running|jog|jogging|walk|walking|10k steps|steps|yoga|pilates|stretch|stretching|swimming|swim|cycling|cycle|bike ride|cardio|weights|weightlifting|lift|squats|pushups)\\b")) {
            scores.merge(FolderKey.HEALTH_SELFCARE, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:medicine|meds|medication|pill|pills|tablet|tablets|prescription|vitamins|vitamin|supplements|supplement|omega 3|zinc|protein shake)\\b")) {
            scores.merge(FolderKey.HEALTH_SELFCARE, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:doctor|dentist|dental|therapy|therapist|psychologist|psychiatrist|counselor|checkup|blood test|clinic|hospital|optometrist|eye exam)\\b")) {
            scores.merge(FolderKey.HEALTH_SELFCARE, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:sleep|sleep early|nap|rest|resting|relax|relaxing|meditate|meditation|mindfulness|breathwork|mental health|self care|skincare|sunscreen|brush teeth|floss|healthy meal|diet|nutrition)\\b")) {
            scores.merge(FolderKey.HEALTH_SELFCARE, 6, Integer::sum);
        }

        // Goals & Growth
        if (matches(lower, "\\b(?:leetcode|hackerrank|codeforces|codechef|algoexpert|solve \\d+|problem solving|dsa|neetcode)\\b")) {
            scores.merge(FolderKey.GOALS_GROWTH, 8, Integer::sum);
        }
        if (matches(lower, "\\b(?:goal|goals|target|targets|resolution|resolutions|milestone|milestones|habit|habits|routine|daily habit|build habit)\\b")) {
            scores.merge(FolderKey.GOALS_GROWTH, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:read \\d+|read book|reading book|finish book|read pages|novel|nonfiction|audiobook|kindle)\\b")) {
            scores.merge(FolderKey.GOALS_GROWTH, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:duolingo|learn spanish|learn french|learn german|learn japanese|learn language|guitar|piano|violin|draw|drawing|sketch|sketching|paint|painting|pottery|practice singing)\\b")) {
            scores.merge(FolderKey.GOALS_GROWTH, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:save money|savings|save \\$|save rs|save inr|emergency fund|budget|budgeting|invest|investing|stocks|etf|mutual funds|crypto|net worth|financial goal|personal growth|self improvement)\\b")) {
            scores.merge(FolderKey.GOALS_GROWTH, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:coursera|udemy|edx|skillshare|certification|certificate|tutorial|learn to|learn how to)\\b")) {
            scores.merge(FolderKey.GOALS_GROWTH, 5, Integer::sum);
        }

        // Life Admin & Errands
        if (matches(lower, "\\b(?:buy|purchase|get|pick up|drop off|shop|shopping|groceries|grocery|supermarket|mart|store|costco|walmart|target store|trader joe|amazon|order from amazon|package|parcel|delivery|courier|mail|post office)\\b")) {
            scores.merge(FolderKey.LIFE_ADMIN, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:milk|bread|eggs|butter|cheese|vegetables|veggies|fruits|apples|bananas|chicken|meat|rice|pasta|cereal|coffee beans|tea|snacks|toiletries|toothpaste|soap|shampoo|detergent)\\b")) {
            scores.merge(FolderKey.LIFE_ADMIN, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:dinner|lunch|breakfast|food|meal|takeout|order food|order dinner|order lunch|swiggy|zomato|doordash|ubereats|grubhub|restaurant|cafe|cook|cooking|meal prep)\\b")) {
            scores.merge(FolderKey.LIFE_ADMIN, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:bill|bills|pay|payment|rent|hostel fee|tuition fee|fee|fees|electricity|power bill|water bill|gas bill|wifi|internet|broadband|recharge|mobile recharge|phone bill|subscription|subscriptions|netflix|spotify|credit card|emi|loan|bank|atm|transfer money|tax|taxes|insurance)\\b")) {
            scores.merge(FolderKey.LIFE_ADMIN, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:clean|cleaning|clean room|clean house|clean kitchen|laundry|wash clothes|dry clean|dry cleaning|fold clothes|dishes|wash dishes|dishwasher|trash|take out trash|garbage|vacuum|mop|tidy|organize closet)\\b")) {
            scores.merge(FolderKey.LIFE_ADMIN, 7, Integer::sum);
        }
        if (matches(lower, "\\b(?:errand|errands|chore|chores|car wash|oil change|service car|gas station|petrol|mechanic|plumber|electrician|fix|repair|renew license|dmv|passport|visa|book flight|flight ticket|train ticket|bus ticket|cab|uber|ola)\\b")) {
            scores.merge(FolderKey.LIFE_ADMIN, 6, Integer::sum);
        }

        // Ideas & Journal
        if (matches(lower, "\\b(?:idea|ideas|project idea|startup idea|app idea|business idea|game idea|product idea|feature idea)\\b")) {
            scores.merge(FolderKey.IDEAS_JOURNAL, 8, Integer::sum);
        }
        if (matches(lower, "\\b(?:concept|brainstorm|inspiration|creative|creative thought|random thought|what if|maybe we could|what would happen if)\\b")) {
            scores.merge(FolderKey.IDEAS_JOURNAL, 6, Integer::sum);
        }
        if (matches(lower, "\\b(?:journal|journaling|diary|entry|reflection|reflections|reflect on|quote|quotes|lyric|lyrics|poem|poetry|feeling|feelings|mood|note to self|personal note|thoughts on)\\b")) {
            scores.merge(FolderKey.IDEAS_JOURNAL, 7, Integer::sum);
        }

        // Disambiguation
        if (matches(lower, "\\b(?:professor|prof|teacher|ta|boss|manager|client)\\b")) {
            scores.merge(FolderKey.WORK_STUDY, 5, Integer::sum);
            scores.put(FolderKey.FAMILY_PEOPLE, Math.max(0, scores.get(FolderKey.FAMILY_PEOPLE) - 3));
        }
        if (matches(lower, "\\b(?:chapter|syllabus|lecture|paper|paperwork)\\b")) {
            scores.merge(FolderKey.WORK_STUDY, 4, Integer::sum);
        }
        if (matches(lower, "\\b(?:with\\s+(?:mom|dad|family|friends|partner|riya|rahul|sarah))\\b")) {
            scores.merge(FolderKey.FAMILY_PEOPLE, 5, Integer::sum);
        }

        FolderKey maxFolder = FolderKey.IDEAS_JOURNAL;
        int maxScore = 0;
        for (Map.Entry<FolderKey, Integer> entry : scores.entrySet()) {
            if (entry.getValue() > maxScore) {
                maxScore = entry.getValue();
                maxFolder = entry.getKey();
            }
        }

        if (maxScore == 0) {
            if (matches(lower, "\\b(?:read|write|draw|play)\\b")) {
                maxFolder = FolderKey.GOALS_GROWTH;
            } else if (matches(lower, "\\b(?:see|meet|ask|tell)\\b")) {
                maxFolder = FolderKey.FAMILY_PEOPLE;
            } else if (matches(lower, "\\b(?:go to|head to|buy|get)\\b")) {
                maxFolder = FolderKey.LIFE_ADMIN;
            } else {
                maxFolder = FolderKey.IDEAS_JOURNAL;
            }
            return new FolderClassification(maxFolder, 0.65);
        }

        return new FolderClassification(maxFolder, maxScore >= 5 ? 0.94 : 0.82);
    }

    private boolean matches(String text, String regex) {
        return Pattern.compile(regex).matcher(text).find();
    }

    public ItemType detectItemType(String text, FolderKey folder) {
        String lower = text.toLowerCase();

        if (matches(lower, "hydrate|drink\\s+water|take\\s+meds|vitamins|stretch|every\\s+\\d+|daily|hourly")) {
            return ItemType.HABIT;
        }
        if (matches(lower, "talk\\s+to|call|catch\\s+up|check\\s+with|meet\\s+with") && !matches(lower, "by\\s+\\d+")) {
            return ItemType.FOLLOW_UP;
        }
        if (matches(lower, "by\\s+\\d|due|deadline|submit|finish|turn\\s+in")) {
            return ItemType.DEADLINE;
        }
        if (matches(lower, "meeting\\s+at|appointment|webinar|call\\s+at\\s+\\d|party")) {
            return ItemType.EVENT;
        }
        if (folder == FolderKey.GOALS_GROWTH || matches(lower, "finish\\s+\\d+\\s+problems|read\\s+\\d+\\s+books")) {
            return ItemType.GOAL;
        }
        if (folder == FolderKey.IDEAS_JOURNAL || matches(lower, "idea|quote|note|thought")) {
            return ItemType.NOTE;
        }
        if (matches(lower, "\\b(?:at|by)\\s+\\d+(?::\\d+)?(?:\\s*(?:am|pm))?")) {
            return ItemType.DEADLINE;
        }
        return ItemType.NOTE;
    }

    public TimeResolution resolveTimePhrase(String text, FolderKey folder, ItemType type, ZonedDateTime now) {
        String lower = text.toLowerCase();
        ZonedDateTime baseDate = now;

        if (lower.contains("tomorrow")) {
            baseDate = baseDate.plusDays(1);
        }

        Matcher match = TIME_PATTERN.matcher(lower);
        if (match.find()) {
            int hour = Integer.parseInt(match.group(1));
            int minute = match.group(2) != null ? Integer.parseInt(match.group(2)) : 0;
            String meridian = match.group(3) != null ? match.group(3).toLowerCase() : null;

            if ("pm".equals(meridian) && hour < 12) {
                hour += 12;
            } else if ("am".equals(meridian) && hour == 12) {
                hour = 0;
            } else if (meridian == null) {
                if (lower.contains("dinner") || lower.contains("evening") || lower.contains("tonight")) {
                    if (hour < 12) hour += 12;
                } else if (lower.contains("morning") || lower.contains("breakfast")) {
                    if (hour == 12) hour = 0;
                } else if (hour < 12) {
                    ZonedDateTime testDate = baseDate.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
                    if (testDate.isBefore(now)) {
                        hour += 12;
                    }
                }
            }

            baseDate = baseDate.withHour(hour).withMinute(minute).withSecond(0).withNano(0);
            String dueIso = baseDate.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME);
            return new TimeResolution(dueIso, type == ItemType.EVENT ? dueIso : null, false, 0.95);
        }

        if (type == ItemType.FOLLOW_UP || lower.contains("today")) {
            int slotHour = folder == FolderKey.FAMILY_PEOPLE ? 19 : (folder == FolderKey.WORK_STUDY ? 11 : 18);
            baseDate = baseDate.withHour(slotHour).withMinute(0).withSecond(0).withNano(0);
            return new TimeResolution(baseDate.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), null, false, 0.90);
        }

        if (type == ItemType.HABIT) {
            int habitHour = Math.max(now.getHour() + 1, 8);
            if (habitHour > 23) habitHour = 23;
            ZonedDateTime firstHabit = now.withHour(habitHour).withMinute(0).withSecond(0).withNano(0);
            return new TimeResolution(firstHabit.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME), null, false, 0.95);
        }

        return new TimeResolution(null, null, true, 0.70);
    }

    public String deriveTitle(String cleanText, ItemType type) {
        if (cleanText.toLowerCase().startsWith("hydrate")) {
            return "Hydrate";
        }
        String title = cleanText
            .replaceAll("(?i)(?:by|at)\\s+\\d{1,2}(?:[:.]\\d{2})?\\s*(?:am|pm)?", "")
            .replaceAll("(?i)\\b(?:today|tomorrow|tonight|myself)\\b", "")
            .replaceAll("[,.;]+$", "")
            .trim();

        if (!title.isEmpty()) {
            return Character.toUpperCase(title.charAt(0)) + title.substring(1);
        }
        return cleanText;
    }

    public List<ParsedDraftItem> parseBrainDump(String rawText, ZonedDateTime now, Settings settings) {
        List<SegmentationResult> segments = segmentThoughts(rawText);
        List<ParsedDraftItem> draftItems = new ArrayList<>();
        long ts = System.currentTimeMillis();

        for (int i = 0; i < segments.size(); i++) {
            SegmentationResult seg = segments.get(i);
            FolderClassification fc = classifyFolder(seg.cleanText());
            ItemType type = detectItemType(seg.cleanText(), fc.folder());
            TimeResolution timeInfo = resolveTimePhrase(seg.cleanText(), fc.folder(), type, now);
            String title = deriveTitle(seg.cleanText(), type);
            String id = "draft-" + ts + "-" + i;

            String userOverrides = seg.cleanText().toLowerCase().contains("don't remind") ? "don't remind me" : null;

            ReminderPlannerService.PlannedSchedule schedule = reminderPlannerService.planReminders(
                id, type, fc.folder(), timeInfo.dueAt(), timeInfo.startAt(),
                null, false, userOverrides, now, settings
            );

            double overallConfidence = Math.min(fc.confidence(), timeInfo.timeConfidence());
            boolean needsReview = overallConfidence < 0.75;

            ParsedDraftItem item = new ParsedDraftItem();
            item.setId(id);
            item.setTitle(title);
            item.setFolder(fc.folder());
            item.setFolderConfidence(fc.confidence());
            item.setType(type);
            item.setDueAt(timeInfo.dueAt());
            item.setStartAt(timeInfo.startAt());
            item.setAllDay(timeInfo.allDay());
            item.setRecurrence(type == ItemType.HABIT ? "hourly" : null);
            item.setUserReminderOverrides(userOverrides);
            item.setSourceSpan(seg.span());
            item.setNeedsReview(needsReview);
            item.setSticky(schedule.isSticky());
            item.setWakeMe(false);
            item.setPriority((fc.folder() == FolderKey.WORK_STUDY && type == ItemType.DEADLINE) ? Priority.HIGH : Priority.MEDIUM);
            item.setReminders(schedule.getReminders());
            draftItems.add(item);
        }

        draftItems.sort(Comparator.comparing(
            d -> d.getDueAt() != null ? ZonedDateTime.parse(d.getDueAt()).toInstant().toEpochMilli() : Long.MAX_VALUE
        ));
        return draftItems;
    }
}
