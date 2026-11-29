#!/usr/bin/env python3
"""오너가 준 시계판 그림 4장에서 장식(산수·매화·학·연꽃)만 떼어 투명 WebP 로 만든다.

    python3 tools/make-analog-face-layers.py <face1.png ... face4.png 가 있는 폴더> [--preview 폴더]

바늘·숫자·눈금·테두리는 앱이 코드로 그리므로 장식이 있는 영역만 가져온다. 알파는 바탕색(평면으로 맞춤)과의
차이로 정하고, 같은 바탕 위에 올리면 원본과 같아지게 색을 되돌린다. 결과는 테두리 원에 맞춘 정사각형이다.
필요한 것: Pillow.
"""
import math, pathlib, sys
from PIL import Image, ImageDraw, ImageFilter

ROOT = pathlib.Path(__file__).resolve().parent.parent
OUT = ROOT / "app/src/main/res/drawable-nodpi"

# center/radius: 원본의 금색 테두리 원. keep: 장식이 있는 사각형. drop: 그 안의 숫자 자리.
# low/high: 바탕과의 차이가 low 이하면 투명, low+high 이상이면 불투명.
FACES = {
    "face_sansu": dict(src="face1.png", center=(623.5, 599), radius=537, low=3.0, high=22,
        keep=[(150, 622, 510, 712), (630, 330, 942, 402), (210, 620, 1140, 916)], feather=48, drop=[],
        # 안개 위에 얹힌 숫자 8·4 는 네모로 지우면 자국이 남아, 밝은 획만 골라 양옆 안개로 메운다.
        digits=[(226, 772, 290, 848), (976, 770, 1044, 848)]),
    "face_maehwa": dict(src="face2.png", center=(623.5, 600.5), radius=538, low=6, high=12,
        keep=[(748, 542, 970, 990), (258, 690, 830, 990)],
        drop=[(962, 752, 1030, 826), (240, 752, 296, 822), (382, 918, 436, 992), (826, 916, 880, 986), (602, 977, 660, 1050)]),
    "face_hak": dict(src="face3.png", center=(625.5, 603), radius=535, low=5, high=12,
        keep=[(300, 678, 448, 792), (574, 278, 880, 422), (210, 816, 862, 1022)],
        drop=[(380, 928, 440, 996), (600, 984, 660, 1052), (236, 752, 292, 822), (822, 914, 882, 984), (348, 998, 398, 1044)]),
    "face_yeonkkot": dict(src="face4.png", center=(621.5, 598.5), radius=539, low=6, high=12,
        keep=[(296, 662, 1006, 1026), (880, 610, 975, 720)],
        drop=[(996, 766, 1052, 832), (366, 936, 420, 1008), (838, 944, 892, 1014), (600, 1004, 652, 1070)]),
}


def inside(boxes, x, y):
    return any(a <= x < c and b <= y < d for a, b, c, d in boxes)


def solve3(m, v):
    m = [row[:] + [r] for row, r in zip(m, v)]
    for i in range(3):
        for j in range(i + 1, 3):
            f = m[j][i] / m[i][i]
            m[j] = [a - f * b for a, b in zip(m[j], m[i])]
    out = [0.0, 0.0, 0.0]
    for i in (2, 1, 0):
        out[i] = (m[i][3] - sum(m[i][k] * out[k] for k in range(i + 1, 3))) / m[i][i]
    return out


def erase_digits(image, boxes):
    """상자 안의 밝은 숫자 획을 같은 줄의 양옆 색으로 메운다."""
    image = image.copy()
    px = image.load()
    for left, top, right, bottom in boxes:
        mask = Image.new("L", (right - left, bottom - top), 0)
        m = mask.load()
        for y in range(top, bottom):
            for x in range(left, right):
                if px[x, y][0] > 105:
                    m[x - left, y - top] = 255
        grown = mask.filter(ImageFilter.MaxFilter(11)).load()
        for y in range(top, bottom):
            x = left
            while x < right:
                if not grown[x - left, y - top]:
                    x += 1
                    continue
                end = x
                while end < right and grown[end - left, y - top]:
                    end += 1
                a, b = px[x - 2, y], px[end + 1, y]
                for i in range(x, end):
                    t = (i - x + 1) / (end - x + 1)
                    px[i, y] = tuple(round(a[c] * (1 - t) + b[c] * t) for c in range(3))
                x = end
        patch = image.crop((left, top, right, bottom))
        soft = patch.filter(ImageFilter.GaussianBlur(1.6))
        image.paste(soft, (left, top), mask.filter(ImageFilter.MaxFilter(11)))
        px = image.load()
    return image


def background(px, spec):
    """바탕색을 평면 a + b·x + c·y 로 맞춘다(채널별)."""
    cx, cy = spec["center"]
    samples = []
    for y in range(int(cy - 400), int(cy + 400), 9):
        for x in range(int(cx - 400), int(cx + 400), 9):
            if math.hypot(x - cx, y - cy) < 400 and not inside(spec["keep"], x, y):
                samples.append((x, y, px[x, y]))
    med = [sorted(s[2][c] for s in samples)[len(samples) // 2] for c in range(3)]
    samples = [s for s in samples if max(abs(s[2][c] - med[c]) for c in range(3)) <= 6]
    planes = []
    for c in range(3):
        m = [[0.0] * 3 for _ in range(3)]
        v = [0.0] * 3
        for x, y, p in samples:
            row = (1.0, (x - cx) / 500, (y - cy) / 500)
            for i in range(3):
                v[i] += row[i] * p[c]
                for j in range(3):
                    m[i][j] += row[i] * row[j]
        planes.append(solve3(m, v))
    return lambda x, y: [p[0] + p[1] * (x - cx) / 500 + p[2] * (y - cy) / 500 for p in planes], med


def build(name, spec, folder):
    image = Image.open(folder / spec["src"]).convert("RGB")
    image = erase_digits(image, spec.get("digits", []))
    px = image.load()
    base, median = background(px, spec)
    cx, cy = spec["center"]
    r = spec["radius"]
    x0, y0, size = round(cx - r), round(cy - r), 2 * r
    layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    out = layer.load()
    for y in range(y0, y0 + size):
        for x in range(x0, x0 + size):
            if not inside(spec["keep"], x, y) or inside(spec["drop"], x, y):
                continue
            radius = math.hypot(x - cx, y - cy) / r
            # 가운데 캡과 그림자는 코드로 그린다.
            if math.hypot(x - cx, y - cy) < 56:
                continue
            if radius > 0.95 or not (0 <= x < image.width and 0 <= y < image.height):
                continue
            p, b = px[x, y], base(x, y)
            difference = max(abs(p[c] - b[c]) for c in range(3))
            alpha = min(1.0, max(0.0, (difference - spec["low"]) / spec["high"]))
            # 잘라낸 사각형과 테두리 가까이는 부드럽게 사라지게 한다.
            edge = max(min(x - a, c - 1 - x, y - top, d - 1 - y) for a, top, c, d in spec["keep"] if a <= x < c and top <= y < d)
            alpha *= min(1.0, (edge + 1) / spec.get("feather", 10)) * min(1.0, (0.95 - radius) / 0.04)
            if alpha <= 0.02:
                continue
            solid = max(0.0, min(1.0, (difference - spec["low"]) / spec["high"]))
            colour = tuple(max(0, min(255, round(b[c] + (p[c] - b[c]) / solid))) for c in range(3))
            out[x - x0, y - y0] = colour + (round(alpha * 255),)
    OUT.mkdir(parents=True, exist_ok=True)
    path = OUT / f"{name}.webp"
    layer.save(path, "WEBP", quality=90, method=6, alpha_quality=100)
    print(f"{name}: 바탕 {tuple(median)}  {size}px  {path.stat().st_size / 1024:.0f} KB")
    return layer, median


if __name__ == "__main__":
    folder = pathlib.Path(sys.argv[1])
    preview = pathlib.Path(sys.argv[sys.argv.index("--preview") + 1]) if "--preview" in sys.argv else None
    for name, spec in FACES.items():
        layer, median = build(name, spec, folder)
        if preview:
            for tag, colour in (("own", tuple(median)), ("magenta", (200, 0, 200))):
                canvas = Image.new("RGB", layer.size, colour)
                canvas.paste(layer, (0, 0), layer)
                canvas.save(preview / f"{name}-{tag}.png")
