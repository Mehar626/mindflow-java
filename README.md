# Mindflow (Java / Spring Boot Edition)

Full Java port of **Mindflow — Thought Organizer & Autonomous Execution Engine**, built with **Java 17** and **Spring Boot 3.2.5** (Maven).

## Features Ported to Java
- **TF-IDF + Calibrated Logistic Regression ML Engine** (`MlClassifierService.java`): Loads `src/main/resources/model_weights.json`, extracts unigrams & bigrams, computes sublinear TF-IDF with L2 normalization, and runs Softmax inference in Java.
- **Linguistic NLP Segmentation & Parser** (`ThoughtParserService.java`): Splits compound brain-dumps on numbered lists, sentences, and connectors (`and`, `also`, `then`, `,`), resolves relative times (`by 8.30`, `tomorrow 9 am`), detects item types (`deadline`, `event`, `follow_up`, `habit`, `goal`, `note`), and applies rule-based fallback + disambiguation when ML confidence < 0.75.
- **Deterministic Reminder Ladder & Quiet Hours Engine** (`ReminderPlannerService.java`): Generates `T-6h`, `T-3h`, `T-1h`, `T-15m`, `T` ladders, hourly habit schedules, and shifts quiet-hours alerts (`23:00–07:00`) cleanly.
- **JSON Persistence & REST API** (`StorageService.java`, `MindflowController.java`): Persists items, habit logs, and settings to `data/mindflow-db.json`.
- **Full Web UI** (`src/main/resources/static/`): Home Folders, Folder Detail, Daily Planner, Weekly Planner, Calendar Tray, Reminders Hub, Habits Tracker, Archival Desk, Brain-Dump Modal (with Web Speech API voice input), Settings Modal (Light / Chalkboard themes), and 5-second Sticky Alert Overlay.

## Prerequisites
- **JDK 17+** (e.g., `brew install openjdk@17` or Temurin 17)
- **Maven 3.8+** (e.g., `brew install maven`, or open `mindflow-java/pom.xml` in IntelliJ IDEA / Eclipse / VS Code)

## Run Locally
```bash
cd mindflow-java
mvn spring-boot:run
```
Then open **http://localhost:8080** in your browser.

## Run Tests
```bash
cd mindflow-java
mvn test
```

## REST API Endpoints
- `GET /api/health` — Health & model status
- `GET /api/model/info` — ML vocabulary size, classes, and metrics
- `POST /api/classify` — Classify a single utterance (`{"text": "..."}`)
- `POST /api/parse` — Segment & parse a multi-thought brain-dump (`{"text": "..."}`)
- `GET /api/folders` — 6 color-coded folder definitions
- `GET / POST / PUT / DELETE /api/items` — Item CRUD + `/complete`, `/reopen`, `/snooze`, `/batch`
- `GET /api/habits`, `POST /api/habits/toggle` — Habit check-ins
- `GET / PUT /api/settings`, `POST /api/reset` — Settings & seed data reset

## Teammate Guide (Where to Make Changes)
- **Add/Edit Folders or Subfolders:** `src/main/java/com/mindflow/model/FolderKey.java`
- **Modify NLP Splitting / Time Parsing / Rule Fallbacks:** `src/main/java/com/mindflow/service/ThoughtParserService.java`
- **Modify Reminder Ladders or Quiet Hours:** `src/main/java/com/mindflow/service/ReminderPlannerService.java`
- **Update ML Weights:** Replace `src/main/resources/model_weights.json` (loaded by `MlClassifierService.java` on startup)
- **Add/Modify REST Endpoints:** `src/main/java/com/mindflow/controller/MindflowController.java`
- **Modify Frontend UI / Views / Modals:** `src/main/resources/static/` (`index.html`, `styles.css`, `app.js`)
- **Local Database:** Auto-created at `data/mindflow-db.json` on first run (ignored by Git via `.gitignore`). Use `POST /api/reset` or Settings → **Reset Seed Data** to restore sample items.

