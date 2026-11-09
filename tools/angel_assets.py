"""One-off asset builder: angel mascot, halo and launcher icon from source paintings.
Usage: python tools/angel_assets.py [DESKTOP_DIR] [PREVIEW_DIR]  (never modifies the sources)."""
import sys, os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

src = sys.argv[1] if len(sys.argv) > 1 else os.path.expanduser("~/Desktop")
prev = sys.argv[2] if len(sys.argv) > 2 else None
res = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "res")
nodpi = os.path.join(res, "drawable-nodpi")
opn = lambda n: Image.open(os.path.join(src, n)).convert("RGB")

# 1. angel: black -> transparent, un-premultiplied
a = np.asarray(opn("angel")).astype(np.float32)
m = a.max(axis=2)
alpha = np.clip((m - 8) * 0.06, 0, 1)            # soft edge; ~25 levels to full opacity
col = np.where(alpha[..., None] > 0, a / np.maximum(alpha[..., None], 1e-3), 0).clip(0, 255)
img = Image.fromarray(np.dstack([col, alpha * 255]).astype(np.uint8), "RGBA")
img = img.crop(img.getchannel("A").point(lambda v: 255 if v > 20 else 0).getbbox())
img = img.resize((round(img.width * 640 / img.height), 640), Image.LANCZOS)
img.save(os.path.join(nodpi, "angel.webp"), quality=90, method=6)
print("angel", img.size)
if prev:
    bg = Image.new("RGBA", img.size, (0x1C, 0x0C, 0x33, 255)); bg.alpha_composite(img)
    bg.convert("RGB").save(os.path.join(prev, "angel_on_purple.png"))

# 2. launcher foreground (only with ICON=1): gold ogive arch + violet glow + angel from mid-thigh up, all inside the 66% safe circle
if os.environ.get("ICON"):
    BG, GOLD = (0x08, 0x05, 0x0E), (0xCD, 0xA3, 0x49)
    S, K = 432, 4                                   # final size, supersampling
    Z = S * K
    W, H, CX, TOP = 160 * K, 232 * K, Z // 2, 92 * K  # arch width/height, centre x, apex y (corners (+-80,+112) from centre fit the 142.5 radius)
    def arch(inset=0.0):                            # ogive polygon: straight sides, pointed top, flat bottom (same as Home.kt archPath)
        w, x0, top, bot = W - 2 * inset, CX - W / 2 + inset, TOP + inset, TOP + H - inset
        sy = top + w * 0.866
        pts = [(x0, bot), (x0, sy)]
        for cx, a0 in ((x0 + w, 180), (x0, 300)):
            pts += [(cx + w * np.cos(np.radians(a0 + t)), sy + w * np.sin(np.radians(a0 + t))) for t in np.linspace(0, 60, 60)]
        return pts + [(x0 + w, bot)]
    mask = Image.new("L", (Z, Z), 0); ImageDraw.Draw(mask).polygon(arch(), fill=255)
    # violet glow, centre ~85% alpha -> dark edges, like the home panel
    yy, xx = np.mgrid[0:Z, 0:Z].astype(np.float32)
    t = np.clip(np.hypot(xx - CX, yy - (TOP + H * 0.34)) / (H * 0.7), 0, 1)[..., None]
    c0, c1 = np.array([0x4B, 0x1C, 0x86], np.float32), np.array([0x12, 0x08, 0x1F], np.float32)
    fg = Image.fromarray(np.dstack([c0 + (c1 - c0) * t, np.full((Z, Z), 255, np.float32)]).astype(np.uint8), "RGBA")
    # angel: mid-thigh up, cut out like step 1, fading into the violet at the bottom
    src_a = np.asarray(opn("angel")).astype(np.float32)
    al = np.clip((src_a.max(axis=2) - 8) * 0.06, 0, 1)
    cut = np.where(al[..., None] > 0, src_a / np.maximum(al[..., None], 1e-3), 0).clip(0, 255)
    y0, y1 = int(1536 * 0.02), int(1536 * 0.56)
    ang = Image.fromarray(np.dstack([cut, al * 255]).astype(np.uint8), "RGBA").crop((0, y0, 1024, y1))
    sc = 0.27 * K
    ang = ang.resize((round(ang.width * sc), round(ang.height * sc)), Image.LANCZOS)
    fade = np.clip((ang.height - np.arange(ang.height)) / (ang.height * 0.14), 0, 1)[:, None]
    ang.putalpha(Image.fromarray((np.asarray(ang.getchannel("A")) * fade).astype(np.uint8)))
    ax, ay = CX - ang.width // 2, TOP + H - ang.height
    hx, hy = ax + 0.505 * 1024 * sc, ay + (0.137 * 1536 - y0) * sc   # head centre
    # nimbus: soft gold disc + rings behind the head
    r = 54 * K
    d = np.hypot(xx - hx, yy - hy)
    na = np.where(d < r, 0.40 + (0.22 - 0.40) * d / r, 0) + np.clip(1 - np.maximum(d - r, 0) / (r * 0.2), 0, 1) * 0.12 * (d >= r)
    nim = np.dstack([np.broadcast_to(GOLD, (Z, Z, 3)), na * 255]).astype(np.uint8)
    fg.alpha_composite(Image.fromarray(nim, "RGBA"))
    rg = ImageDraw.Draw(fg)
    rg.ellipse([hx - r, hy - r, hx + r, hy + r], outline=GOLD + (255,), width=round(1.6 * K))
    rg.ellipse([hx - r * .86, hy - r * .86, hx + r * .86, hy + r * .86], outline=GOLD + (153,), width=round(1 * K))
    fg.alpha_composite(ang, (ax, ay))
    fg.putalpha(Image.fromarray((np.asarray(fg.getchannel("A")).astype(np.float32) * np.asarray(mask) / 255).astype(np.uint8)))  # clip all to the arch
    ln = ImageDraw.Draw(fg)
    ln.line(arch() + [arch()[0]], fill=GOLD + (255,), width=round(S * 0.015 * K), joint="curve")
    inner = Image.new("RGBA", (Z, Z), 0)
    ImageDraw.Draw(inner).line(arch(13 * K) + [arch(13 * K)[0]], fill=GOLD + (140,), width=round(0.8 * S * 0.015 * K), joint="curve")
    fg.alpha_composite(inner)
    out = fg.resize((S, S), Image.LANCZOS)
    out.save(os.path.join(nodpi, "ic_launcher_foreground.png"))
    open(os.path.join(res, "values", "ic_launcher_background.xml"), "w").write(
        '<?xml version="1.0" encoding="utf-8"?>\n<resources>\n    <color name="ic_launcher_background">#08050E</color>\n</resources>\n')
    if prev:
        bg = Image.new("RGBA", (S, S), BG + (255,)); bg.alpha_composite(out)
        dd = round(S * 0.66); m2 = Image.new("L", (S, S), 0); ImageDraw.Draw(m2).ellipse([(S - dd) / 2, (S - dd) / 2, (S + dd) / 2, (S + dd) / 2], fill=255)
        masked = Image.composite(bg.convert("RGB"), Image.new("RGB", (S, S), (40, 40, 40)), m2)
        masked.save(os.path.join(prev, "icon2_masked.png"))
        masked.crop(((S - dd) // 2, (S - dd) // 2, (S + dd) // 2, (S + dd) // 2)).resize((96, 96), Image.LANCZOS).save(os.path.join(prev, "icon2_small.png"))
