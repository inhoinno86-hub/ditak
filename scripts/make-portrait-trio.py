#!/usr/bin/env python3
"""screenshots/를 디탁 화면 스냅숏 기준 그림(app/screenshots)에서 다시 만든다.
  1. 대표 화면을 같은 이름으로 screenshots/에 복사한다(가로·세로, 플레이 닷 모노·한글 글자 시계).
  2. 세로 예시 3장(폴드 커버 세로 · 한글 글자 시계 세로 · 폴드 내부 반쯤 접기)을 portrait-trio.png 한 장으로 합친다.
기준 그림을 다시 만들었으면(./gradlew recordRoborazziDebug) 이것과 make-social-preview.py도 다시 돌린다.
    python3 scripts/make-portrait-trio.py
"""
import shutil
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "app/screenshots"
OUT = ROOT / "screenshots"
SHOTS = [
    "fold8_cover_land_clock",    # J · 플레이 닷 모노, 폴드 커버 가로
    "fold8_cover_land_night",    # 야간
    "fold8_cover_land_weather",  # 날씨 화면
    "fold8_cover_port_clock",    # 폴드 커버 세로
    "flip8_tabletop_clock",      # 플립 반쯤 접기
    "hangul_cover_land_clock",   # K · 한글 글자 시계, 가로(아날로그 + 글자판)
    "hangul_cover_port_bulb",    # K 세로
    "hangul_inner_land_clock",   # K 폴드 내부 가로
    "fold8_inner_tabletop",      # 폴드 내부 반쯤 접기
]
TRIO = ["fold8_cover_port_clock", "hangul_cover_port_bulb", "fold8_inner_tabletop"]
HEIGHT, GAP = 560, 24

OUT.mkdir(exist_ok=True)
for old in OUT.glob("*.png"):
    old.unlink()
for n in SHOTS:
    shutil.copyfile(SRC / f"{n}.png", OUT / f"{n}.png")
    print(f"screenshots/{n}.png")

ims = [Image.open(SRC / f"{n}.png").convert("RGBA") for n in TRIO]
ims = [im.resize((round(im.width * HEIGHT / im.height), HEIGHT), Image.LANCZOS) for im in ims]
out = Image.new("RGBA", (sum(i.width for i in ims) + GAP * (len(ims) - 1), HEIGHT), (0, 0, 0, 0))
x = 0
for im in ims:
    out.paste(im, (x, 0))
    x += im.width + GAP
out.save(OUT / "portrait-trio.png", optimize=True)
print("screenshots/portrait-trio.png", out.size)
