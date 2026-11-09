"""Builds a looping 2-frame GIF (run tools/gif_to_webp.py afterwards) per plan exercise from the free-exercise-db photos (Unlicense / public domain).

usage: python tools/make_gifs.py <exercisedb images dir> <plan.json> <assets/media dir>
Writes <media>/<exerciseId>.gif and merges credits into <media>/credits.json.
Exercises without a refId, or whose photos are missing, are skipped and listed.
"""
import json
import sys
from pathlib import Path

from PIL import Image

WIDTH = 480
FRAME_MS = 1700

CREDIT = {
    "source": "2-photo loop",
    "author": "free-exercise-db",
    "license": "Public domain",
}


def main(images: Path, plan_file: Path, media: Path) -> None:
    plan = json.loads(plan_file.read_text(encoding="utf-8"))
    exercises = plan["exercises"] if isinstance(plan, dict) else plan
    media.mkdir(parents=True, exist_ok=True)

    made, skipped = [], []
    for ex in exercises:
        ref, eid = ex.get("refId"), ex["id"]
        out = media / f"{eid}.gif"
        if out.exists() and "--force" not in sys.argv:  # keep real clips converted from video; pass --force to rebuild
            skipped.append(f"{eid} (already has a GIF)")
            continue
        frames = [images / ref / f"{n}.webp" for n in (0, 1)] if ref else []
        if not ref or not all(f.exists() for f in frames):
            skipped.append(f"{eid} ({ref or 'no refId'})")
            continue
        imgs = [Image.open(f).convert("RGB") for f in frames]
        h = round(imgs[0].height * WIDTH / imgs[0].width)
        imgs = [im.resize((WIDTH, h), Image.LANCZOS) for im in imgs]
        pal = [im.quantize(colors=256, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE) for im in imgs]
        pal[0].save(out, save_all=True, append_images=pal[1:], duration=FRAME_MS, loop=0, optimize=True)
        made.append(f"{eid}: {out.stat().st_size // 1024} KB")

    print(f"made {len(made)}")
    print("\n".join(made))
    print(f"skipped {len(skipped)}: " + ", ".join(skipped))


if __name__ == "__main__":
    main(Path(sys.argv[1]), Path(sys.argv[2]), Path(sys.argv[3]))


