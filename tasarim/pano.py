# -*- coding: utf-8 -*-
"""ekran/*.png → ekran/pano_N.png (her panoda 4 ekran yan yana, küçültülmüş) — hızlı göz kontrolü için"""
import glob
import os
import sys
from PIL import Image, ImageDraw

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
dosyalar = sorted(f for f in glob.glob(os.path.join(KOK, "ekran", "*.png")) if "pano" not in os.path.basename(f))
if len(sys.argv) > 1:
    dosyalar = [f for f in dosyalar if any(a in os.path.basename(f) for a in sys.argv[1:])]
G, Y = 412, 915
for n in range(0, len(dosyalar), 4):
    grup = dosyalar[n:n + 4]
    pano = Image.new("RGB", (G * len(grup) + 10 * (len(grup) - 1), Y + 30), "white")
    d = ImageDraw.Draw(pano)
    for i, f in enumerate(grup):
        im = Image.open(f).convert("RGB").resize((G, Y), Image.LANCZOS)
        pano.paste(im, (i * (G + 10), 30))
        d.text((i * (G + 10) + 5, 8), os.path.basename(f), fill="black")
    yol = os.path.join(KOK, "ekran", f"pano_{n // 4 + 1}.png")
    pano.save(yol)
    print(yol)
