#!/usr/bin/env python3
"""디탁 런처 아이콘(색 시안 7번)을 만든다: 적응형 벡터(전경·단색)와 밀도별 mipmap PNG.

원본은 docs/design/ditak-icon/ (icon.svg, icon-512.png). 좌표는 108 단위 적응형 아이콘 캔버스이며
보이는 영역은 가운데 72(18..90)다. 모양을 바꾸면 여기 좌표를 고치고 다시 실행한다. Pillow가 필요하다.
"""
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "app/src/main/res"
SOURCE = ROOT / "docs/design/ditak-icon/icon-512.png"
INK, SCREEN, YELLOW = "#F4F4F2", "#101012", "#FFCF55"


def rounded(x, y, w, h, r):
    return (f"M{x + r},{y} H{x + w - r} A{r},{r} 0 0 1 {x + w},{y + r} V{y + h - r} A{r},{r} 0 0 1 {x + w - r},{y + h} "
            f"H{x + r} A{r},{r} 0 0 1 {x},{y + h - r} V{y + r} A{r},{r} 0 0 1 {x + r},{y} Z").replace(".0 ", " ").replace(".0,", ",")


BODY, GLASS = rounded(24, 33, 60, 43, 12), rounded(28.5, 37.5, 51, 34, 8.5)
LEGS = [rounded(33, 71, 8, 10, 3), rounded(67, 71, 8, 10, 3)]
DIGEUT = "M45.5,44.5 H35 V64.5 H45.5"
TIEUT = "M73,44.5 H62.5 V64.5 H73 M62.5,54.5 H72"
COLON = [f"M54,{y} m-3.3,0 a3.3,3.3 0 1,0 6.6,0 a3.3,3.3 0 1,0 -6.6,0" for y in (49.5, 59.5)]


def fill(data, color, extra=""):
    return f'    <path android:fillColor="{color}" android:pathData="{data}"{extra} />\n'


def stroke(data, color):
    return (f'    <path android:pathData="{data}" android:strokeColor="{color}" android:strokeWidth="5.5"\n'
            f'        android:strokeLineCap="round" android:strokeLineJoin="round" android:fillColor="#00000000" />\n')


def vector(comment, body):
    return ('<?xml version="1.0" encoding="utf-8"?>\n'
            f'<!-- {comment} scripts/make-launcher-icons.py 가 만든다. -->\n'
            '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            '    android:width="108dp"\n    android:height="108dp"\n'
            '    android:viewportWidth="108"\n    android:viewportHeight="108">\n' + body + "</vector>\n")


def write_vectors():
    foreground = ("".join(fill(leg, INK) for leg in LEGS) + fill(BODY, INK) + fill(GLASS, SCREEN)
                  + stroke(DIGEUT, INK) + stroke(TIEUT, INK) + "".join(fill(dot, YELLOW) for dot in COLON))
    (RES / "drawable/ic_launcher_foreground.xml").write_text(vector("탁상시계 안의 ㄷ:ㅌ.", foreground))
    # 테마 아이콘은 시스템이 한 색으로 칠하므로 화면 자리는 뚫는다.
    # 다리는 몸체 아래 테두리 안에서 시작해 뚫린 화면 자리로 비어져 나오지 않게 한다.
    mono = ("".join(fill(rounded(x, 73, 8, 8, 3), "#FFFFFF") for x in (33, 67))
            + fill(f"{BODY} {GLASS}", "#FFFFFF", ' android:fillType="evenOdd"')
            + stroke(DIGEUT, "#FFFFFF") + stroke(TIEUT, "#FFFFFF") + "".join(fill(dot, "#FFFFFF") for dot in COLON))
    (RES / "drawable/ic_launcher_monochrome.xml").write_text(vector("테마(단색) 아이콘.", mono))
    adaptive = ('<?xml version="1.0" encoding="utf-8"?>\n'
                '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                '    <background android:drawable="@color/ic_background" />\n'
                '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n'
                '</adaptive-icon>\n')
    (RES / "mipmap-anydpi-v26").mkdir(exist_ok=True)
    for name in ("ic_launcher", "ic_launcher_round"):
        (RES / f"mipmap-anydpi-v26/{name}.xml").write_text(adaptive)


def write_mipmaps():
    art = Image.open(SOURCE).convert("RGBA")
    for density, size in (("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)):
        folder = RES / f"mipmap-{density}"
        folder.mkdir(exist_ok=True)
        for name, circle in (("ic_launcher", False), ("ic_launcher_round", True)):
            big = size * 4
            mask = Image.new("L", (big, big), 0)
            draw = ImageDraw.Draw(mask)
            if circle:
                draw.ellipse((0, 0, big - 1, big - 1), fill=255)
            else:
                draw.rounded_rectangle((0, 0, big - 1, big - 1), radius=big * 0.22, fill=255)
            icon = art.resize((size, size), Image.LANCZOS)
            icon.putalpha(mask.resize((size, size), Image.LANCZOS))
            icon.save(folder / f"{name}.png", optimize=True)


if __name__ == "__main__":
    write_vectors()
    write_mipmaps()
