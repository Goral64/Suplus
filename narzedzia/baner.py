#!/usr/bin/env python3
"""Wstawia aktualny ekran panelu (docs/ekran-glowny.png) do tabletu na banerze: grafiki/baner-wzor.png -> grafiki/baner.png.
Uzycie: python3 narzedzia/baner.py   (wymaga: pip install pillow)"""
import os
from PIL import Image, ImageDraw, ImageFilter

os.chdir(os.path.join(os.path.dirname(os.path.abspath(__file__)), ".."))
S = 4                                       # ksztalty rysowane w powiekszeniu, dla gladkich krawedzi
baner = Image.open("grafiki/baner-wzor.png").convert("RGB")
ekran = Image.open("docs/ekran-glowny.png").convert("RGB")
W, H = baner.size
TLO = baner.getpixel((5, 5))
X0, X1, RAMKA = 740, 1548, 20               # tablet: od lewej do prawej, grubosc obudowy
sw = X1 - X0 - 2 * RAMKA
sh = round(sw * ekran.height / ekran.width)
Y0 = (H - sh) // 2 - RAMKA
Y1 = Y0 + sh + 2 * RAMKA


def maska(x0, y0, x1, y1, r):
    m = Image.new("L", (W * S, H * S))
    ImageDraw.Draw(m).rounded_rectangle((x0 * S, y0 * S, x1 * S - 1, y1 * S - 1), r * S, fill=255)
    return m.resize((W, H), Image.LANCZOS)


baner.paste(TLO, (665, 0, W, H))            # usuwa tablet ze wzoru
cien = maska(X0, Y0 + 14, X1, Y1 + 14, 40).filter(ImageFilter.GaussianBlur(30)).point(lambda v: v * 45 // 100)
cien.paste(0, (0, 0, 665, H))
baner.paste((0, 0, 0), mask=cien)
baner.paste((58, 70, 65), mask=maska(X0, Y0, X1, Y1, 40))
baner.paste((31, 39, 36), mask=maska(X0 + 1, Y0 + 1, X1 - 1, Y1 - 1, 39))
warstwa = Image.new("RGB", (W, H))
warstwa.paste(ekran.resize((sw, sh), Image.LANCZOS), (X0 + RAMKA, Y0 + RAMKA))
baner.paste(warstwa, mask=maska(X0 + RAMKA, Y0 + RAMKA, X1 - RAMKA, Y1 - RAMKA, 22))
baner.save("grafiki/baner.png")
