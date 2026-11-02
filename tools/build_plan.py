# Builds app/src/main/assets/plan.json from the Notion "Weekly Workout Plan" (source of truth for
# names, days, sets, reps) + reviewed Gemini technique text.
import json, sys

draft = {e["id"]: e for e in json.load(open(sys.argv[1], encoding="utf-8"))}

# Review fixes
def fix(id, key, old, new):
    v = draft[id][key]
    if isinstance(v, list):
        i = next(i for i, s in enumerate(v) if s.startswith(old)); v[i] = new
    else:
        assert old in v, (id, key); draft[id][key] = v.replace(old, new)

fix("push-up", "mistakes", "Doing half", "Doing half repetitions - lower until your chest is just above the floor on every rep.")
fix("weighted-plank", "mistakes", "Holding your breath", "Holding your breath - breathe steadily behind a braced core.")
fix("calf-raise", "mistakes", "Bouncing", "Bouncing at the bottom - pause briefly in the stretch so the Achilles tendon doesn't do the work.")
fix("shrugs", "mistakes", "Rolling the shoulders", "Rolling the shoulders - it adds nothing; move straight up and down.")
fix("plate-front-raise", "steps", "Stop when", "Stop when your arms are about parallel to the floor.")
fix("plate-wrist-roll", "summary", "A brutal endurance exercise", "An endurance exercise")
fix("walk", "breathing", "Breathe naturally and rhythmically, ideally in through the nose and out through the mouth.",
    "Breathe naturally; you should be able to speak in full sentences.")

R = 90  # Notion: "Rest 60–90s between sets."
# id, name, equipment, default sets, default reps, rest  (defaults = first occurrence in the plan)
EX = [
    ("floor-press", "Floor Press", "Dumbbells", 4, "8–12"),
    ("push-up", "Push-ups", "Bodyweight", 3, "max"),
    ("floor-fly", "Floor Fly", "Dumbbells", 3, "12"),
    ("overhead-triceps-extension", "Overhead Triceps Extension", "Dumbbell", 3, "10–12"),
    ("plate-neck-flexion", "Plate Neck Flexion", "Weight plate, bench, towel", 3, "15"),
    ("plate-neck-extension", "Plate Neck Extension", "Weight plate, bench, towel", 3, "15"),
    ("bent-over-row", "Bent-over Row", "Dumbbells", 4, "10–12"),
    ("single-arm-row", "Single-arm Row", "Dumbbell, bench", 3, "10/arm"),
    ("reverse-fly", "Reverse Fly", "Dumbbells", 3, "12–15"),
    ("biceps-curl", "Biceps Curl", "Dumbbells", 3, "10–12"),
    ("farmers-hold", "Farmer's Hold", "Dumbbells", 3, "30–60s"),
    ("plate-pinch", "Plate Pinch", "2 smooth weight plates", 3, "20–30s"),
    ("goblet-squat", "Goblet Squat", "Dumbbell", 4, "10–12"),
    ("romanian-deadlift", "Romanian Deadlift", "Dumbbells", 3, "10–12"),
    ("calf-raise", "Calf Raise", "Dumbbells, step", 3, "15–20"),
    ("weighted-plank", "Weighted Plank", "Weight plate", 3, "45s"),
    ("plate-russian-twist", "Plate Russian Twist", "Weight plate", 3, "20"),
    ("overhead-press", "Overhead Press", "Dumbbells", 4, "8–12"),
    ("arnold-press", "Arnold Press", "Dumbbells", 3, "10"),
    ("lateral-raise", "Lateral Raise", "Dumbbells", 3, "12–15"),
    ("plate-front-raise", "Plate Front Raise", "Weight plate", 3, "12"),
    ("shrugs", "Shrugs", "Dumbbells", 3, "12–15"),
    ("plate-halo", "Plate Halo", "Weight plate", 2, "8/direction"),
    ("plate-neck-side-flexion", "Plate Neck Side Flexion", "Weight plate, bench, towel", 2, "15/side"),
    ("hammer-curl", "Hammer Curl", "Dumbbells", 3, "10–12"),
    ("skull-crushers", "Skull Crushers", "Dumbbells", 3, "10–12"),
    ("reverse-curl", "Reverse Curl", "Dumbbells", 3, "12"),
    ("wrist-curl", "Wrist Curl", "Dumbbells", 3, "15–20"),
    ("reverse-wrist-curl", "Reverse Wrist Curl", "Dumbbells", 3, "15–20"),
    ("finger-curls", "Finger Curls", "Dumbbells", 3, "15"),
    ("plate-wrist-roll", "Plate Wrist Roll", "Wrist roller (handle + rope), weight plate", 3, "10/direction"),
    ("plate-flips", "Plate Flips", "Weight plate", 2, "10/hand"),
    ("plate-rim-hold", "Plate Rim Hold", "Weight plate", 2, "20s/hand"),
    ("finger-extensions", "Finger Extensions", "Rubber band", 3, "15"),
    ("stretching", "Stretching", "None", 1, "10 min"),
    ("walk", "Walk", "None", 1, "20–30 min"),
]
NO_REST = {"stretching", "walk"}

# free-exercise-db matches, chosen by reading each entry's instructions (same movement, not just a similar name).
# Notes explain where the database photos differ from how this plan does the exercise.
REF = {
    "floor-press": ("Dumbbell_Floor_Press", None),
    "push-up": ("Pushups", None),
    "floor-fly": ("Dumbbell_Flyes", "Photos show the flat-bench version. On the floor, stop when your upper arms touch the floor."),
    "overhead-triceps-extension": ("Standing_Dumbbell_Triceps_Extension", None),
    "plate-neck-flexion": ("Lying_Face_Up_Plate_Neck_Resistance", None),
    "plate-neck-extension": ("Lying_Face_Down_Plate_Neck_Resistance", None),
    "bent-over-row": ("Bent_Over_Two-Dumbbell_Row", None),
    "single-arm-row": ("One-Arm_Dumbbell_Row", None),
    "reverse-fly": ("Bent_Over_Dumbbell_Rear_Delt_Raise_With_Head_On_Bench", "Photos show the forehead resting on a bench; the arm movement is the same without support."),
    "biceps-curl": ("Dumbbell_Bicep_Curl", None),
    "farmers-hold": ("Farmers_Walk", "Photos show the farmer's walk. For the hold, use the same grip and posture but stand still."),
    "plate-pinch": ("Plate_Pinch", None),
    "goblet-squat": ("Goblet_Squat", "Photos show a kettlebell; hold one dumbbell vertically at your chest the same way."),
    "romanian-deadlift": ("Stiff-Legged_Dumbbell_Deadlift", "The database calls this a stiff-legged dumbbell deadlift: the same hip hinge with slightly bent knees."),
    "calf-raise": ("Standing_Dumbbell_Calf_Raise", None),
    "weighted-plank": ("Plank", "Photos show an unweighted plank; the position is the same with a plate on your upper back."),
    "plate-russian-twist": ("Plate_Twist", None),
    "overhead-press": ("Standing_Dumbbell_Press", None),
    "arnold-press": ("Arnold_Dumbbell_Press", None),
    "lateral-raise": ("Side_Lateral_Raise", None),
    "plate-front-raise": ("Front_Plate_Raise", None),
    "shrugs": ("Dumbbell_Shrug", None),
    "hammer-curl": ("Hammer_Curls", None),
    "skull-crushers": ("Lying_Dumbbell_Tricep_Extension", None),
    "reverse-curl": ("Standing_Dumbbell_Reverse_Curl", None),
    "wrist-curl": ("Seated_Dumbbell_Palms-Up_Wrist_Curl", None),
    "reverse-wrist-curl": ("Seated_Dumbbell_Palms-Down_Wrist_Curl", None),
    "finger-curls": ("Finger_Curls", "Photos show a barbell; the finger roll is the same with dumbbells."),
    "plate-wrist-roll": ("Wrist_Roller", None),
    "plate-rim-hold": ("Standing_Olympic_Plate_Hand_Squeeze", "Photos come from a plate hand-squeeze exercise; for the static hold, keep the grip shown in the holding position."),
    # No suitable match in the database (flagged in the app): plate-halo (only kettlebell halos, without images),
    # plate-neck-side-flexion, plate-flips, finger-extensions, stretching, walk.
}

exercises = []
for id, name, equip, sets, reps in EX:
    d = draft[id]
    exercises.append(dict(id=id, name=name, muscles=d["muscles"], equipment=equip, difficulty=d["difficulty"],
                          sets=sets, reps=reps, restSec=0 if id in NO_REST else R, summary=d["summary"],
                          startPosition=d["startPosition"], endPosition=d["endPosition"], steps=d["steps"],
                          breathing=d["breathing"], mistakes=d["mistakes"]))
    if id in REF:
        exercises[-1]["refId"], note = REF[id]
        if note: exercises[-1]["refNote"] = note
assert set(draft) == {e["id"] for e in exercises}

def item(id, sets=None, reps=None):
    o = {"id": id}
    if sets: o["sets"] = sets
    if reps: o["reps"] = reps
    return o

routines = [
    {"name": "Chest & Triceps + Neck", "days": ["MON"], "exercises": [
        item("floor-press"), item("push-up"), item("floor-fly"), item("overhead-triceps-extension"),
        item("plate-neck-flexion"), item("plate-neck-extension")]},
    {"name": "Back & Biceps + Grip", "days": ["TUE"], "exercises": [
        item("bent-over-row"), item("single-arm-row"), item("reverse-fly"), item("biceps-curl"),
        item("farmers-hold"), item("plate-pinch")]},
    {"name": "Legs & Core", "days": ["WED"], "exercises": [
        item("goblet-squat"), item("romanian-deadlift"), item("calf-raise"), item("weighted-plank"),
        item("plate-russian-twist")]},
    {"name": "Shoulders + Neck", "days": ["THU"], "exercises": [
        item("overhead-press"), item("arnold-press"), item("lateral-raise"), item("plate-front-raise"),
        item("shrugs"), item("plate-halo"), item("plate-neck-side-flexion")]},
    {"name": "Arms & Forearms", "days": ["FRI"], "exercises": [
        item("hammer-curl"), item("skull-crushers"), item("reverse-curl"), item("wrist-curl"),
        item("reverse-wrist-curl"), item("finger-curls")]},
    # "Plate neck flexion + extension 2×15 each" is split into its two exercises.
    {"name": "Upper Mix + Neck & Wrists", "days": ["SAT"], "exercises": [
        item("push-up"), item("bent-over-row", 3, "12"), item("lateral-raise", 3, "15"),
        item("plate-neck-flexion", 2, "15"), item("plate-neck-extension", 2, "15"),
        item("plate-wrist-roll"), item("plate-flips")]},
    {"name": "Light Recovery", "days": ["SUN"], "exercises": [
        item("farmers-hold", 2, "45s"), item("plate-rim-hold"), item("finger-extensions"),
        item("stretching"), item("walk")]},
]

json.dump({"version": 2, "exercises": exercises, "routines": routines}, open(sys.argv[2], "w", encoding="utf-8"),
          ensure_ascii=False, indent=2)
print(len(exercises), "exercises,", sum(len(r["exercises"]) for r in routines), "routine items")
