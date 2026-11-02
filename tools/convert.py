# Bundles free-exercise-db (Unlicense) into the app: trimmed JSON + all images as 720px WebP.
import json, os, shutil, subprocess, sys
from concurrent.futures import ThreadPoolExecutor

src, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)
data = json.load(open(os.path.join(src, "dist", "exercises.json"), encoding="utf-8"))

jobs = []
for e in data:
    webps = []
    for rel in e["images"]:
        dst = os.path.join(out, "images", rel[:-4] + ".webp")
        webps.append(rel[:-4] + ".webp")
        if not os.path.exists(dst):
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            jobs.append((os.path.join(src, "exercises", rel), dst))
    e["images"] = webps

def conv(j):
    subprocess.run(["ffmpeg", "-v", "error", "-y", "-i", j[0], "-vf", "scale=720:-2", "-c:v", "libwebp", "-quality", "72", j[1]], check=True)

with ThreadPoolExecutor(8) as ex:
    list(ex.map(conv, jobs))

keep = ["id", "name", "level", "equipment", "category", "force", "mechanic", "primaryMuscles", "secondaryMuscles", "instructions", "images"]
json.dump([{k: e.get(k) for k in keep} for e in data], open(os.path.join(out, "exercises.json"), "w", encoding="utf-8"),
          ensure_ascii=False, separators=(",", ":"))
shutil.copy(os.path.join(src, "LICENSE.md"), os.path.join(out, "LICENSE.md"))
print(len(data), "exercises,", len(jobs), "images converted")
