# Aether

Personal offline workout player and tracker. Kotlin, Jetpack Compose, Material 3, Room. No account, no network, no ads,
no permissions.

## Layout

```
app/src/main/java/com/mushka/aether/
  App.kt                 Room setup, plan.json seeding (`seed()`), start/finish workout
  MainActivity.kt        navigation (home, workout, warm-up, exercises), resume unfinished workout on launch
  data/Data.kt           entities + DAO (schema v3, AutoMigrations 1 → 2 → 3)
  data/Logic.kt          pure logic (rep/target parsing, `parsePlan`), unit-tested
  media/FigureAnimation.kt  code-drawn figure engine (gold statue-like figure, halo, muscle glow)
  media/FigurePoses*.kt  exercise demos, registry `ExerciseAnimations` keyed by exercise id
  media/ExerciseMedia.kt shows an exercise's figure demo
  ui/Home.kt             home: routine picker + START WORKOUT, resume card
  ui/Workout.kt          exercise-by-exercise player (sets, DONE, rest timer, stopwatch, pause)
  ui/Warmup.kt           3-move bodyweight warm-up for the day's muscles
  ui/Exercises.kt        exercise list grouped by day; tap one to see its demo
  ui/WorkoutScenes.kt    rest and workout-complete screens
  ui/                    shared theme, components, backdrop and mascot (Common, Components, Shared, Backdrop, Mascot)
app/src/main/assets/
  plan.json              your plan from Notion (seed data; never overwrites in-app edits)
tools/                   helper scripts (make_sounds.py, angel_assets.py)
```

## Look

Calm and reverent: a deep royal violet palette with gold highlights, a drifting-light backdrop behind the angel, rounded
cards and buttons, Material icons, and [Cinzel](https://github.com/NDISCOVER/Cinzel) (SIL OFL, `assets/licenses/cinzel-OFL.txt`)
for headings and buttons, and [EB Garamond](https://github.com/octaviopardo/EBGaramond12) (SIL OFL, `assets/licenses/ebgaramond-OFL.txt`) for body text.

## Data safety

- The app stores only the plan and the in-progress workout; finished workouts are deleted. Your routines and exercises live in Room. `plan.json` seeds it; exercises show animated figure demos only (no written instructions).
- Schema changes: bump `@Database(version)` and add an `AutoMigration` (or a manual `Migration`). Schemas are exported to
  `app/schemas/`; v1 → v2 only added nullable/defaulted columns.
- `plan.json` (7-day dumbbell programme: Push A/Pull A/Legs A, Push B/Pull B/Legs B, Full Body; 60 s rests; plank, stomach vacuum, neck presses, chin tuck and tongue hold appended daily) is re-imported when its `version` rises: exercises are upserted by id, routines
  matched by name and rebuilt (target weights kept), and exercises/routines no longer in the plan are deleted. Edit plan.json directly.
- Every set, the current exercise, the rest end time, the stopwatch start and pause state are written immediately, so
  closing the app or restarting the phone resumes on the same exercise and set.

## Exercise demos

- Demos are animated figures drawn in code, not media files. The engine is `media/FigureAnimation.kt`; the demos live in
  `media/FigurePoses.kt` (+ `FigurePosesUpper/Lower/Floor/Warmup/Cabinet/Boxing.kt`) and are registered in `ExerciseAnimations` by exercise id.
  The comment at the top of `FigurePoses.kt` explains how to write a new demo.
- Every exercise id in `plan.json` must have a figure (`PlanFileTest` enforces it).
- Preview without a phone: `.\gradlew.bat testDebugUnitTest --tests "*FigurePreviewTest*"` writes PNG strips to `app\build\figure-previews\`.
- Preview on a phone (debug build):
  `adb shell am force-stop com.mushka.aether`, then `adb shell am start -n com.mushka.aether/.MainActivity --es demo <id>`.

## Warm-up

A short guided warm-up (`ui/Warmup.kt`: 3 bodyweight moves picked by the day — push, pull, legs or full body — each with a fixed rep count and a Next button) is shown when you press Begin on a workout, not on
Resume. It can be skipped and is not logged.

## Sounds

Sound effects are synthesized bell tones written to `res/raw/` by `python tools/make_sounds.py` (needs numpy).

## Build

Requires JDK 17 and the Android SDK (platform 35, build-tools 35); `local.properties` points at the SDK.

```bash
./gradlew testDebugUnitTest      # unit tests
./gradlew assembleDebug          # -> app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

`install -r` keeps the app's data. Never uninstall first unless you want to wipe your plan.

## Updating

- **Plan changes**: edit `app/src/main/assets/plan.json` directly (reps are fixed numbers; timed holds use `"45 s"` or `"30 s/hand"`),
  bump `version` (App.seed() only re-imports when it rises), rebuild, `adb install -r`. Unit test `PlanFileTest` checks the plan.
