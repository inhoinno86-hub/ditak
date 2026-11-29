#!/usr/bin/env python3
"""GitHub 소셜 미리보기 이미지(1280×640)를 만든다. 화면 그림은 screenshots/에서 가져온다.
먼저 python3 scripts/make-portrait-trio.py 로 screenshots/를 만든다.
    python3 scripts/make-social-preview.py
만든 뒤 GitHub 저장소 Settings › Social preview에 직접 올린다(API로는 못 바꾼다).
"""
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
FALLBACK_FONT = ROOT / "app/src/main/res/font/ebs_hunminjeongeum_r.ttf"   # 한글 글꼴이 없을 때
NUNITO = ROOT / "app/src/main/res/font/nunito.ttf"
# 한글 글꼴: 있는 것 중 첫 번째(Linux Noto CJK, macOS 애플 산돌고딕). 없으면 앱의 EBS 훈민정음.
TITLE_FONTS = [
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Bold.ttc",
    "/System/Library/Fonts/AppleSDGothicNeo.ttc",
]
BODY_FONTS = [
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Medium.ttc",
    "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
    "/System/Library/Fonts/AppleSDGothicNeo.ttc",
]
ICON = ROOT / "docs/design/ditak-icon/icon-512.png"

W, H = 1280, 640
BG = (14, 14, 18)
bg = Image.new("RGB", (W, H), BG)
d = ImageDraw.Draw(bg)


def ko(paths, size, apple_index):
    for p in paths:
        if Path(p).exists():
            # Noto CJK .ttc 안의 KR 글꼴 번호는 1
            return ImageFont.truetype(p, size, index=1 if "Noto" in p else apple_index)
    return ImageFont.truetype(str(FALLBACK_FONT), size)


def body(size):
    return ko(BODY_FONTS, size, 3)


def shot(path, h=None, w=None, r=20):
    im = Image.open(path).convert("RGB")
    if w:
        h = round(im.height * w / im.width)
    else:
        w = round(im.width * h / im.height)
    im = im.resize((w, h), Image.LANCZOS)
    m = Image.new("L", (w, h), 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, w - 1, h - 1), r, fill=255)
    return im, m


def framed(img, mask, x, y, r):
    d.rounded_rectangle((x - 6, y - 6, x + img.width + 5, y + img.height + 5), r + 6, fill=BG)
    d.rounded_rectangle((x - 3, y - 3, x + img.width + 2, y + img.height + 2), r + 3, fill=(52, 52, 58))
    bg.paste(img, (x, y), mask)


# 오른쪽: 플레이 닷 모노 가로(위)와 한글 글자 시계 가로(아래)를 겹쳐 놓는다.
top, tm = shot(ROOT / "screenshots/fold8_cover_land_clock.png", w=560, r=22)
tx, ty = W - top.width - 40, 40
framed(top, tm, tx, ty, 22)
low, lm = shot(ROOT / "screenshots/hangul_cover_land_clock.png", w=500, r=20)
framed(low, lm, tx - 90, H - low.height - 40, 20)

# 왼쪽: 아이콘, 이름, 설명
icon = Image.open(ICON).convert("RGBA").resize((112, 112), Image.LANCZOS)
bg.paste(icon, (62, 92), icon)
d.text((190, 84), "디탁", font=ko(TITLE_FONTS, 92, 6), fill=(240, 237, 246))
latin = ImageFont.truetype(str(NUNITO), 34)
latin.set_variation_by_axes([800])
d.text((196, 196), "Ditak", font=latin, fill=(169, 165, 180))
yellow = (247, 201, 72)
d.text((66, 284), "갤럭시를 세워 두면", font=body(34), fill=(240, 237, 246))
d.text((66, 330), "켜지는 탁상시계", font=body(34), fill=(240, 237, 246))
d.text((66, 396), "시계 · 날씨 · 음악", font=body(27), fill=yellow)
d.text((66, 436), "폴드 · 플립 · S 시리즈", font=body(24), fill=(169, 165, 180))
d.text((66, 548), "github.com/inhoinno86-hub/ditak", font=body(21), fill=(110, 107, 118))
bg.save(ROOT / "social-preview.png", optimize=True)
print("social-preview.png", bg.size)
