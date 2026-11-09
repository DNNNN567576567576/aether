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

## Look

Calm and reverent: a deep royal violet palette with gold highlights, a drifting-light backdrop behind the angel, rounded
cards and buttons, Material icons, and [Cinzel](https://github.com/NDISCOVER/Cinzel) (SIL OFL, `assets/licenses/cinzel-OFL.txt`)
for headings and buttons, and [EB Garamond](https://github.com/octaviopardo/EBGaramond12) (SIL OFL, `assets/licenses/ebgaramond-OFL.txt`) for body text.

## Data safety

- Your routines, exercises and history live in Room. The exercise database is read-only data in assets and is never
  written into Room, so updating it can't touch your data. Adding a database exercise creates your own editable copy
  linked by `refId`.
- Schema changes: bump `@Database(version)` and add an `AutoMigration` (or a manual `Migration`). Schemas are exported to
  `app/schemas/`; v1 → v2 only added nullable/defaulted columns.
- `plan.json` (7-day dumbbell programme, 60 s rests) is re-imported when its `version` rises: exercises are upserted by id, routines
  matched by name and rebuilt, and exercises/routines no longer in the plan are deleted. `build_plan.py` is stale; edit plan.json directly.
- Every set, the current exercise, the rest end time, the stopwatch start and pause state are written immediately, so
  closing the app or restarting the phone resumes on the same exercise and set.

## Exercise data, images and attribution

- Demo clips are `assets/media/<exerciseId>.webp`, matched by file name. Newer ones are 2-photo loops built with
  `tools/make_gifs.py` + `tools/gif_to_webp.py` from [free-exercise-db](https://github.com/yuhonas/free-exercise-db)
  (Unlicense / public domain, derived from [wrkout/exercises.json](https://github.com/wrkout/exercises.json)).
- **Some legacy clips carry third-party watermarks; replace them before publishing.**
- Exercises without a clip (wall-pad neck presses, Pilates ring moves, finger work and others) show a "No GIF" card with a
  "Find a demo" button.
- Own media: bundle `assets/media/<exerciseId>.webp|gif|png|jpg`.

## Build

Requires JDK 17 and the Android SDK (platform 35, build-tools 35); `local.properties` points at the SDK.

```bash
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # -> app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`install -r` keeps the app's data. Never uninstall first unless you want to wipe your history.

## Updating

- **Plan changes**: edit `app/src/main/assets/plan.json` directly (reps are fixed numbers; timed holds use `"45 s"` or `"30 s/hand"`),
  bump `version`, rebuild, `adb install -r`. Unit test `PlanFileTest` checks the plan.
- **Database refresh**: `git clone --depth 1 https://github.com/yuhonas/free-exercise-db`, then
  `python tools/convert.py <clone> app/src/main/assets/exercisedb` (needs ffmpeg). Unit tests fail if a plan link
  points at a missing entry or image.
