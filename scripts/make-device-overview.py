#!/usr/bin/env python3
"""지원 기기별 화면 모음 그림: app/screenshots/의 기준 그림(앱이 직접 그린 화면)을 기기별로 한 장에 모은다.

모든 화면을 같은 dp 배율로 줄여 놓으므로 기기끼리 실제 화면 비율과 상대 크기가 보인다.
접히는 기기는 접힘선 자리를 점선으로 표시한다.
    python3 scripts/make-device-overview.py [출력.png]   # 기본: build/device-overview.png
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SHOTS = ROOT / "app" / "screenshots"
OUT = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "build" / "device-overview.png"

PX_PER_DP_OUT = 0.5  # 그림에서 1dp가 차지하는 픽셀
BG = (246, 244, 240)
INK = (28, 28, 30)
SUB = (110, 108, 104)
ACCENT = (232, 170, 40)
BEZEL = (40, 40, 44)
FONT_DIR = Path("/usr/share/fonts/opentype/noto")


def font(weight, size):
    # Noto Sans CJK .ttc에서 KR은 1번째 글꼴이다.
    return ImageFont.truetype(str(FONT_DIR / f"NotoSansCJK-{weight}.ttc"), size, index=1)


F_TITLE, F_NAME, F_SPEC, F_GROUP, F_TILE = font("Bold", 64), font("Bold", 34), font("Regular", 22), font("Medium", 22), font("Regular", 18)


def dpi(name):
    if name.startswith("s26plus_"):
        return 560
    if name.startswith(("s26_", "s21_")):
        return 480
    if name.startswith(("fold5_", "flip5_")):
        return 420
    return 450


# 기기 한 줄: (이름, 사양 설명, 새로 더함?, [(묶음 이름, [(그림, 디자인, 접힘선)])])
# 접힘선: None, "v"(세로 가운데), "h"(가로 가운데)
I, J, K = "I 플레이 닷 모노", "J 플레이 닷 날씨", "K 한글 글자 시계"
ROWS = [
    ("갤럭시 Z 폴드8", "커버 1972×1248 · 701×444dp  /  안쪽 2448×1848 · 870×657dp", False, [
        ("커버 · 가로", [("fold8s_cover_land_i_clock", I, None), ("fold8s_cover_land_j_clock", J, None), ("fold8s_cover_land_k_clock", K, None)]),
        ("커버 · 세로", [("fold8s_cover_port_k_clock", K, None)]),
        ("안쪽 · 가로", [("fold8s_inner_land_i_clock", I, "v"), ("fold8s_inner_land_j_clock", J, "v"), ("fold8s_inner_land_k_clock", K, "v")]),
        ("안쪽 · 반쯤 접기", [("fold8s_tabletop_k_clock", K, "h")]),
    ]),
    ("갤럭시 Z 폴드8 울트라", "커버 2520×1080 · 896×384dp  /  안쪽 2504×2256 · 890×802dp", False, [
        ("커버 · 가로", [("fold8ultra_cover_land_i_clock", I, None), ("fold8ultra_cover_land_j_clock", J, None), ("fold8ultra_cover_land_k_clock", K, None)]),
        ("안쪽 · 가로", [("fold8ultra_inner_land_i_clock", I, "h"), ("fold8ultra_inner_land_j_clock", J, "h"), ("fold8ultra_inner_land_k_clock", K, "h")]),
        ("안쪽 · 반쯤 접기", [("fold8ultra_tabletop_k_clock", K, "h")]),
    ]),
    ("갤럭시 Z 폴드5", "커버 904×2316 · 344×882dp  /  안쪽 1812×2176 · 690×829dp", True, [
        ("커버 · 가로", [("fold5_cover_land_i_clock", I, None), ("fold5_cover_land_j_clock", J, None), ("fold5_cover_land_k_clock", K, None)]),
        ("커버 · 세로", [("fold5_cover_port_k_clock", K, None)]),
        ("안쪽 · 가로", [("fold5_inner_land_i_clock", I, "h"), ("fold5_inner_land_j_clock", J, "h"), ("fold5_inner_land_k_clock", K, "h")]),
        ("안쪽 · 반쯤 접기", [("fold5_tabletop_k_clock", K, "h")]),
    ]),
    ("갤럭시 Z 플립8 · 플립7", "메인 2520×1080 · 896×384dp  /  커버 948×1048 · 337×373dp", "I · J · K 화면 테스트 보강", [
        ("메인 · 가로", [("flip8_land_i_clock", I, "v"), ("flip8_land_j_clock", J, "v"), ("flip8_land_k_clock", K, "v")]),
        ("메인 · 반쯤 접기", [("flip8_tabletop_j_clock", J, "h"), ("flip8_tabletop_k_clock", K, "h")]),
        ("커버", [("flip8_cover_i_clock", I, None), ("flip8_cover_j_clock", J, None), ("flip8_cover_k_clock", K, None)]),
    ]),
    ("갤럭시 Z 플립5", "메인 1080×2640 · 412×1005dp  /  커버 720×748 · 274×285dp", True, [
        ("메인 · 가로", [("flip5_land_i_clock", I, "v"), ("flip5_land_j_clock", J, "v"), ("flip5_land_k_clock", K, "v")]),
        ("메인 · 반쯤 접기", [("flip5_tabletop_j_clock", J, "h"), ("flip5_tabletop_k_clock", K, "h")]),
        ("커버", [("flip5_cover_i_clock", I, None), ("flip5_cover_j_clock", J, None), ("flip5_cover_k_clock", K, None)]),
    ]),
    ("갤럭시 S26 · S25 · S24", "1080×2340 · 360×780dp", None, [
        ("가로", [("s26_land_i_clock", I, None), ("s26_land_j_clock", J, None), ("s26_land_k_clock", K, None)]),
        ("세로", [("s26_port_j_clock", J, None), ("s26_port_k_clock", K, None)]),
    ]),
    ("갤럭시 S26+ · S26 울트라 · S25+ · S25 울트라 · S25 Edge · S24 울트라", "1440×3120 · 412×891dp", None, [
        ("가로", [("s26plus_land_i_clock", I, None), ("s26plus_land_j_clock", J, None), ("s26plus_land_k_clock", K, None)]),
        ("세로", [("s26plus_port_j_clock", J, None), ("s26plus_port_k_clock", K, None)]),
    ]),
    ("갤럭시 S24+ · S24 FE · S25 FE", "기본 FHD+ 1080×2340 · 384×832dp", True, [
        ("가로", [("s24plus_land_i_clock", I, None), ("s24plus_land_j_clock", J, None), ("s24plus_land_k_clock", K, None)]),
        ("세로", [("s24plus_port_j_clock", J, None), ("s24plus_port_k_clock", K, None)]),
    ]),
    ("갤럭시 S21", "1080×2400 · 360×800dp", False, [
        ("가로", [("s21_land_i_clock", I, None), ("s21_land_j_clock", J, None), ("s21_land_k_clock", K, None)]),
        ("세로", [("s21_port_j_clock", J, None), ("s21_port_k_clock", K, None)]),
    ]),
    ("갤럭시 S21+ · S21 울트라", "384×854dp", False, [
        ("가로", [("s21plus_land_k_clock", K, None)]),
        ("세로", [("s21plus_port_k_clock", K, None)]),
    ]),
]

NEW_NOTE = {True: "이번에 추가", None: "일부 모델 이번에 추가"}

LABEL_W = 560
PAD = 60
TILE_GAP = 18
GROUP_GAP = 56
BEZEL_W = 7


def load(name):
    img = Image.open(SHOTS / f"{name}.png").convert("RGB")
    k = PX_PER_DP_OUT * 160 / dpi(name)
    return img.resize((round(img.width * k), round(img.height * k)), Image.LANCZOS)


def dashed(d, a, b, color, dash=10, width=3):
    (x0, y0), (x1, y1) = a, b
    length = max(abs(x1 - x0), abs(y1 - y0))
    for s in range(0, length, dash * 2):
        e = min(s + dash, length)
        if x0 == x1:
            d.line([(x0, y0 + s), (x0, y0 + e)], fill=color, width=width)
        else:
            d.line([(x0 + s, y0), (x0 + e, y0)], fill=color, width=width)


def main():
    rows = []
    for name, spec, new, groups in ROWS:
        g = [(title, [(load(f), design, fold, f) for f, design, fold in tiles]) for title, tiles in groups]
        tiles_h = max(t[0].height for _, ts in g for t in ts)
        width = LABEL_W + sum(sum(t[0].width + 2 * BEZEL_W for t in ts) + TILE_GAP * (len(ts) - 1) for _, ts in g) + GROUP_GAP * (len(g) - 1)
        rows.append((name, spec, new, g, tiles_h, width))

    head_h = 200
    row_h = [36 + 2 * BEZEL_W + r[4] + 40 for r in rows]
    W = max(r[5] for r in rows) + 2 * PAD
    H = head_h + sum(row_h) + 40 * len(rows) + PAD
    canvas = Image.new("RGB", (W, H), BG)
    d = ImageDraw.Draw(canvas)
    d.text((PAD, PAD - 10), "디탁 · 지원 기기별 화면", font=F_TITLE, fill=INK)
    d.text((PAD, PAD + 80), "앱이 직접 그린 화면(app/screenshots/ 기준 그림, 9:41 고정). 모든 화면을 같은 dp 배율(1dp = 0.5px)로 놓아 기기끼리 비율과 크기를 비교할 수 있어요. 점선은 접힘선.  "
           "I 플레이 닷 모노 · J 플레이 닷 날씨 · K 한글 글자 시계", font=F_SPEC, fill=SUB)

    y = head_h
    for (name, spec, new, groups, tiles_h, _), rh in zip(rows, row_h):
        d.line([(PAD, y - 20), (W - PAD, y - 20)], fill=(220, 216, 208), width=2)
        # 왼쪽 이름표: 긴 이름은 「 · 」에서 줄바꿈
        ly = y + 10
        line = ""
        for part in name.split(" · "):
            cand = part if not line else f"{line} · {part}"
            if d.textlength(cand, font=F_NAME) > LABEL_W - 40 and line:
                d.text((PAD, ly), line + " ·", font=F_NAME, fill=INK)
                ly += 46
                line = part
            else:
                line = cand
        d.text((PAD, ly), line, font=F_NAME, fill=INK)
        ly += 52
        for s in spec.split("  /  "):
            d.text((PAD, ly), s, font=F_SPEC, fill=SUB)
            ly += 32
        label = new if isinstance(new, str) else NEW_NOTE.get(new)
        if label:
            tw = d.textlength(label, font=F_GROUP)
            d.rounded_rectangle([PAD, ly + 8, PAD + tw + 28, ly + 46], radius=19, fill=ACCENT)
            d.text((PAD + 14, ly + 12), label, font=F_GROUP, fill=INK)

        x = PAD + LABEL_W
        for title, tiles in groups:
            d.text((x, y), title, font=F_GROUP, fill=INK)
            for img, design, fold, _ in tiles:
                ty = y + 36 + (tiles_h - img.height)  # 아래 맞춤
                d.rounded_rectangle([x, ty, x + img.width + 2 * BEZEL_W, ty + img.height + 2 * BEZEL_W], radius=18, fill=BEZEL)
                canvas.paste(img, (x + BEZEL_W, ty + BEZEL_W))
                if fold == "v":
                    cx = x + BEZEL_W + img.width // 2
                    dashed(d, (cx, ty + BEZEL_W), (cx, ty + BEZEL_W + img.height), (255, 255, 255))
                elif fold == "h":
                    cy = ty + BEZEL_W + img.height // 2
                    dashed(d, (x + BEZEL_W, cy), (x + BEZEL_W + img.width, cy), (255, 255, 255))
                d.text((x + 4, ty + img.height + 2 * BEZEL_W + 6), design, font=F_TILE, fill=SUB)
                x += img.width + 2 * BEZEL_W + TILE_GAP
            x += GROUP_GAP - TILE_GAP
        y += rh + 40

    OUT.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(OUT, optimize=True)
    print(OUT, canvas.size)


if __name__ == "__main__":
    main()
