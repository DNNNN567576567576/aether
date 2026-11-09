"""Converts assets/media/*.gif to animated WebP (same frames, per-frame timing, loop), then deletes the GIFs.
usage: python tools/gif_to_webp.py <assets/media dir> [quality=75]"""
import sys
from pathlib import Path
from PIL import Image, ImageSequence

def convert(src: Path, q: int) -> Path:
    im = Image.open(src)
    frames, durs = [], []
    for f in ImageSequence.Iterator(im):
        frames.append(f.convert("RGB"))
        durs.append(f.info.get("duration", 100))
    out = src.with_suffix(".webp")
    frames[0].save(out, save_all=True, append_images=frames[1:], format="WEBP", quality=q, method=6,
                   loop=im.info.get("loop", 0), duration=durs)
    return out

if __name__ == "__main__":
    q = int(sys.argv[2]) if len(sys.argv) > 2 else 75
    for g in sorted(Path(sys.argv[1]).glob("*.gif")):
        o = convert(g, q)
        print(f"{g.name}: {g.stat().st_size//1024} KB -> {o.stat().st_size//1024} KB")
        g.unlink()
