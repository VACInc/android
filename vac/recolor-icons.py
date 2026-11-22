"""One-shot: shift the legacy launcher PNGs from HA blue to the VAC HA purple (hue rotate, keeps white)."""
import colorsys
import pathlib
import sys

from PIL import Image

SHIFT = (280 - 195) / 360  # HA blue hue ~195 deg -> purple ~280 deg

for path in sys.argv[1:]:
    img = Image.open(path).convert("RGBA")
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            r, g, b, a = px[x, y]
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s > 0.15:
                h = (h + SHIFT) % 1.0
                r, g, b = (round(c * 255) for c in colorsys.hsv_to_rgb(h, s, v))
            px[x, y] = (r, g, b, a)
    img.save(path)
    print("recolored", pathlib.Path(path).as_posix())
