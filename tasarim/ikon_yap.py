# -*- coding: utf-8 -*-
"""PDF Oku simgesi: kırmızı-mercan zemin + köşesi kıvrık beyaz belge ("PDF" bandı, satırlar, fotoğraf) + yeşil tik rozeti.
Çıktı: tasarim/ikon-1024.png, iOS AppIcon, Android mipmap'leri, Play 512 simgesi, uygulama içi logo."""
import os
from PIL import Image, ImageDraw, ImageFilter, ImageFont

KOK = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
S = 4096


def gecis(boy, renkler):
    k = 256
    im = Image.new("RGB", (k, k))
    p = im.load()
    n = len(renkler) - 1
    for y in range(k):
        for x in range(k):
            t = (x + y) / (2 * (k - 1))
            i = min(int(t * n), n - 1)
            f = t * n - i
            a, b = renkler[i], renkler[i + 1]
            p[x, y] = tuple(int(a[j] + (b[j] - a[j]) * f) for j in range(3))
    return im.resize((boy, boy), Image.BICUBIC)


def font(boy):
    for ad in ("arialbd.ttf", "segoeuib.ttf", "seguisb.ttf"):
        try:
            return ImageFont.truetype(os.path.join(os.environ.get("WINDIR", "C:\\Windows"), "Fonts", ad), boy)
        except OSError:
            pass
    return ImageFont.load_default()


def ciz():
    im = gecis(S, [(255, 122, 89), (240, 62, 62), (190, 18, 60)]).convert("RGBA")
    u = S / 1024
    x0, y0, x1, y1 = 230 * u, 150 * u, 720 * u, 840 * u
    kivrim = 130 * u
    golge = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    ImageDraw.Draw(golge).rounded_rectangle((x0 + 18 * u, y0 + 28 * u, x1 + 18 * u, y1 + 28 * u), 40 * u, fill=(80, 0, 20, 110))
    im.alpha_composite(golge.filter(ImageFilter.GaussianBlur(24 * u)))
    d = ImageDraw.Draw(im)
    # belge gövdesi (sağ üst köşe kıvrık)
    d.polygon([(x0 + 40 * u, y0), (x1 - kivrim, y0), (x1, y0 + kivrim), (x1, y1 - 40 * u), (x1 - 40 * u, y1), (x0 + 40 * u, y1), (x0, y1 - 40 * u), (x0, y0 + 40 * u)], fill=(255, 255, 255, 255))
    d.pieslice((x0, y0, x0 + 80 * u, y0 + 80 * u), 180, 270, fill=(255, 255, 255, 255))
    d.pieslice((x0, y1 - 80 * u, x0 + 80 * u, y1), 90, 180, fill=(255, 255, 255, 255))
    d.pieslice((x1 - 80 * u, y1 - 80 * u, x1, y1), 0, 90, fill=(255, 255, 255, 255))
    d.polygon([(x1 - kivrim, y0), (x1, y0 + kivrim), (x1 - kivrim, y0 + kivrim)], fill=(255, 205, 205, 255))
    # PDF bandı
    d.rounded_rectangle((x0 - 40 * u, y0 + 200 * u, x0 + 300 * u, y0 + 330 * u), 26 * u, fill=(225, 29, 72, 255))
    f = font(int(100 * u))
    d.text((x0 + 130 * u, y0 + 265 * u), "PDF", font=f, fill=(255, 255, 255, 255), anchor="mm")
    # satırlar
    for i, w in enumerate((340, 300, 340, 220)):
        yy = y0 + 400 * u + i * 62 * u
        d.rounded_rectangle((x0 + 60 * u, yy, x0 + (60 + w) * u, yy + 26 * u), 13 * u, fill=(226, 222, 232, 255))
    # tik rozeti
    cx, cy, R = 715 * u, 715 * u, 165 * u
    d.ellipse((cx - R, cy - R, cx + R, cy + R), fill=(255, 255, 255, 255))
    R2 = 135 * u
    d.ellipse((cx - R2, cy - R2, cx + R2, cy + R2), fill=(27, 178, 108, 255))
    w = int(40 * u)
    tik = [(cx - 70 * u, cy + 2 * u), (cx - 18 * u, cy + 52 * u), (cx + 75 * u, cy - 52 * u)]
    d.line(tik, fill=(255, 255, 255, 255), width=w, joint="curve")
    for px, py in (tik[0], tik[2]):
        d.ellipse((px - w / 2, py - w / 2, px + w / 2, py + w / 2), fill=(255, 255, 255, 255))
    return im


def yaz(im, boy, yol):
    os.makedirs(os.path.dirname(yol), exist_ok=True)
    im.resize((boy, boy), Image.LANCZOS).convert("RGB").save(yol, optimize=True)
    print(yol)


if __name__ == "__main__":
    im = ciz()
    yaz(im, 1024, os.path.join(KOK, "tasarim", "ikon-1024.png"))
    yaz(im, 1024, os.path.join(KOK, "iosApp", "Sources", "Assets.xcassets", "AppIcon.appiconset", "ikon-1024.png"))
    yaz(im, 512, os.path.join(KOK, "magaza", "play", "simge_512.png"))
    yaz(im, 384, os.path.join(KOK, "composeApp", "src", "commonMain", "composeResources", "drawable", "logo.png"))
    res = os.path.join(KOK, "composeApp", "src", "androidMain", "res")
    for ad, boy in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        yaz(im, boy, os.path.join(res, "mipmap-" + ad, "ic_launcher.png"))
