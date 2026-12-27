#!/usr/bin/env python3
"""Generate Ruq'ah launcher icons from the approved original artwork.

Source of truth: docs/ruqah_app_icon.png — the emerald rounded square with
the gold knight + queen exactly as in the owner's reference images
(extracted from his sent artwork, not redrawn). Re-run after replacing it.
"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
SRC = os.path.join(ROOT, "docs", "ruqah_app_icon.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")

master = Image.open(SRC).convert("RGBA")  # rounded-square logo, transparent corners
S = master.width

# Full-bleed square for legacy launcher: fill corners with the emerald edge colour.
square = Image.new("RGBA", (S, S), master.getpixel((S // 2, 4)))
square.alpha_composite(master)

# Round variant.
round_img = Image.new("RGBA", (S, S), (0, 0, 0, 0))
mask = Image.new("L", (S, S), 0)
ImageDraw.Draw(mask).ellipse([0, 0, S, S], fill=255)
round_img.paste(square, (0, 0), mask)

# Adaptive foreground: the whole approved icon inside the safe zone
# (background colour #146C54 comes from values/colors.xml).
fg = Image.new("RGBA", (S, S), (0, 0, 0, 0))
inner = int(S * 0.78)
fg.alpha_composite(master.resize((inner, inner), Image.LANCZOS), ((S - inner) // 2, (S - inner) // 2))

densities = {"mdpi": (48, 108), "hdpi": (72, 162), "xhdpi": (96, 216),
             "xxhdpi": (144, 324), "xxxhdpi": (192, 432)}
for name, (launcher, foreground) in densities.items():
    folder = os.path.join(RES, f"mipmap-{name}")
    os.makedirs(folder, exist_ok=True)
    square.resize((launcher, launcher), Image.LANCZOS).save(os.path.join(folder, "ic_launcher.png"))
    round_img.resize((launcher, launcher), Image.LANCZOS).save(os.path.join(folder, "ic_launcher_round.png"))
    fg.resize((foreground, foreground), Image.LANCZOS).save(os.path.join(folder, "ic_launcher_foreground.png"))

os.makedirs(os.path.join(RES, "drawable-nodpi"), exist_ok=True)
master.resize((512, 512), Image.LANCZOS).save(os.path.join(RES, "drawable-nodpi", "ic_ruqah_logo.png"))
print("icons regenerated from docs/ruqah_app_icon.png")
