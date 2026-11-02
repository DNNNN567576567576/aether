# Aether

Personal offline workout player and tracker. Kotlin, Jetpack Compose, Material 3, Room. No account, no network, no ads,
no permissions.

## Layout

```
app/src/main/java/com/mushka/aether/
  App.kt                 Room setup, plan.json seeding, exercise-database loader, start/finish workout, settings
  MainActivity.kt        navigation, bottom bar, resume unfinished workout on launch
  data/Data.kt           entities + DAO (schema v2, AutoMigration from v1)
  data/Logic.kt          pure logic (records, e1RM, units, plan + database parsing), unit-tested
  media/ExerciseMedia.kt demonstration lookup + native video/GIF/WebP/still-photo display
  ui/Home.kt             home: routine picker + START WORKOUT, resume card, week, recent
  ui/Workout.kt          exercise-by-exercise player (sets, DONE, rest timer, stopwatch, pause)
  ui/                    Library (mine + database), Routines, History (+ summary, progress), Settings & licenses
app/src/main/assets/
  plan.json              your plan from Notion (seed data; never overwrites in-app edits)
  exercisedb/            free-exercise-db: exercises.json, LICENSE.md, images/<id>/<n>.webp
  media/                 optional licensed clips + credits.json
tools/                   scripts that generate plan.json and exercisedb/ (see "Updating")
```

## Data safety

- Your routines, exercises and history live in Room. The exercise database is read-only data in assets and is never
  written into Room, so updating it can't touch your data. Adding a database exercise creates your own editable copy
  linked by `refId`.
- Schema changes: bump `@Database(version)` and add an `AutoMigration` (or a manual `Migration`). Schemas are exported to
  `app/schemas/`; v1 → v2 only added nullable/defaulted columns.
- `plan.json` is imported once per `version`. A new version only inserts missing exercises/routines and fills a
  demonstration link where none is set.
- Every set, the current exercise, the rest end time, the stopwatch start and pause state are written immediately, so
  closing the app or restarting the phone resumes on the same exercise and set.

## Exercise data, images and attribution

- [free-exercise-db](https://github.com/yuhonas/free-exercise-db) (commit `f00c92c`, 876 exercises, 1,746 photos),
  derived from [wrkout/exercises.json](https://github.com/wrkout/exercises.json). Both are released into the public
  domain under the **Unlicense** (`assets/exercisedb/LICENSE.md`). Photos were resized to 720 px and converted to WebP.
- The database has **only still photos** (usually 2 per exercise), no GIFs or videos. The app shows them as labelled
  stills, never as an animation.
- 30 of the 36 plan exercises are linked to a database entry by matching the movement (instructions read, not just
  names); `tools/build_plan.py` lists each match and notes where the photos differ (e.g. bench vs floor fly).
  No suitable media: Plate Halo, Plate Neck Side Flexion, Plate Flips, Finger Extensions, Stretching, Walk. These are
  flagged in the app (Exercises → "No demonstration", and Settings).
- Technique text for the plan's exercises (overview, positions, breathing, mistakes) was drafted with Gemini and
  reviewed; database instructions are shown separately and labelled.
- Own media: "Attach your own video/GIF" on an exercise (system Photo Picker, no permission), or bundle
  `assets/media/<exerciseId>.mp4|webp|gif` with a `credits.json` entry
  (`{ "<id>": { "source": "…", "author": "…", "license": "…" } }`).

## Build

Requires JDK 17 and the Android SDK (platform 35, build-tools 35); `local.properties` points at the SDK.

```bash
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # -> app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`install -r` keeps the app's data. Never uninstall first unless you want to wipe your history.

## Updating

- **Plan changes**: edit `tools/build_plan.py` (exercises, routines, `REF` links), bump the version at the bottom, run
  `python tools/build_plan.py tools/exercise_text_draft.json app/src/main/assets/plan.json`, rebuild, `adb install -r`.
- **Database refresh**: `git clone --depth 1 https://github.com/yuhonas/free-exercise-db`, then
  `python tools/convert.py <clone> app/src/main/assets/exercisedb` (needs ffmpeg). Unit tests fail if a plan link
  points at a missing entry or image.
