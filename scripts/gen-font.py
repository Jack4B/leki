#!/usr/bin/env python3
"""Tworzy app/src/main/res/font/inter.ttf: podzbiór czcionki Inter (SIL OFL 1.1, github.com/rsms/inter) do użycia w aplikacji.

Użycie: python3 -I scripts/gen-font.py <InterVariable.ttf>   (wymaga fonttools; plik z wydania Inter 4.x)

Zostaje oś grubości (wght 400-700), znaki łacińskie z polskimi, greka, interpunkcja, strzałki i symbole; pozostałe znaki
Android bierze z czcionki systemowej. Oś optyczna jest ustawiona na tekst (opsz 14).
"""
import sys
from fontTools.subset import Options, Subsetter
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

RANGES = [(0x20, 0x24F), (0x2B0, 0x36F), (0x370, 0x3FF), (0x1E00, 0x1EFF), (0x2000, 0x20BF), (0x2100, 0x22FF), (0x25A0, 0x25FF)]
FEATURES = ["kern", "mark", "mkmk", "ccmp", "locl", "calt", "tnum", "lnum", "pnum", "subs", "sups", "frac", "case"]

font = TTFont(sys.argv[1])
opt = Options()
opt.layout_features = FEATURES
opt.hinting = False
opt.name_IDs = [0, 1, 2, 3, 4, 5, 6, 13, 14, 16, 17, 25]
sub = Subsetter(opt)
sub.populate(unicodes=[c for a, b in RANGES for c in range(a, b + 1)])
sub.subset(font)
font = instantiateVariableFont(font, {"opsz": 14, "wght": (400, 400, 700)})
font.save("app/src/main/res/font/inter.ttf")
