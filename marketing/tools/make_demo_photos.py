# Illustrated "match photos" for the demo board (no real people or brands).
# Drawn at 2x and scaled down for smooth edges.
import math, random, sys, os
from PIL import Image, ImageDraw, ImageFilter

OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
W, H, S = 1280, 960, 2
random.seed(7)


def canvas(color=(0, 0, 0)):
    return Image.new("RGB", (W * S, H * S), color)


def radial(size, inner, outer, center=None, radius=None):
    w, h = size
    cx, cy = center or (w / 2, h / 2)
    radius = radius or max(w, h) * 0.7
    grad = Image.new("L", (256, 256))
    gd = ImageDraw.Draw(grad)
    for r in range(180, 0, -1):
        v = int(255 * min(1, r / 180))
        gd.ellipse((128 - r, 128 - r, 128 + r, 128 + r), fill=v)
    mask = grad.resize((int(radius * 2), int(radius * 2)))
    base = Image.new("RGB", size, outer)
    m = Image.new("L", size, 255)
    m.paste(mask, (int(cx - radius), int(cy - radius)))
    return Image.composite(base, Image.new("RGB", size, inner), m)


def finish(img, name, grain=6):
    img = img.resize((W, H), Image.LANCZOS)
    noise = Image.effect_noise((W, H), grain).convert("RGB")
    img = Image.blend(img, noise, 0.04)
    img.save(os.path.join(OUT, name), "JPEG", quality=88)


def ball(d, cx, cy, r, color, stripe=False, number=None):
    d.ellipse((cx - r + 6, cy - r + 10, cx + r + 6, cy + r + 10), fill=(10, 40, 22))
    if stripe:
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=(245, 240, 228))
        d.rectangle((cx - r, cy - r * 0.45, cx + r, cy + r * 0.45), fill=color)
        # trim stripe corners back to the circle
        mask = Image.new("L", d.im.size, 0)
    else:
        d.ellipse((cx - r, cy - r, cx + r, cy + r), fill=color)
    d.ellipse((cx - r * 0.4, cy - r * 0.4, cx + r * 0.4, cy + r * 0.4), fill=(250, 248, 240))
    d.ellipse((cx - r * 0.75, cy - r * 0.8, cx - r * 0.35, cy - r * 0.45), fill=(255, 255, 255))


def pool():
    img = radial((W * S, H * S), (40, 130, 75), (14, 58, 32), center=(W * S * 0.5, H * S * 0.42))
    d = ImageDraw.Draw(img)
    # rails
    rail = 120
    d.rectangle((0, 0, W * S, rail), fill=(74, 40, 22))
    d.rectangle((0, H * S - rail, W * S, H * S), fill=(66, 35, 19))
    d.rectangle((0, 0, rail, H * S), fill=(70, 38, 21))
    d.rectangle((W * S - rail, 0, W * S, H * S), fill=(70, 38, 21))
    d.rectangle((rail, rail, W * S - rail, rail + 26), fill=(24, 92, 52))
    d.rectangle((rail, H * S - rail - 26, W * S - rail, H * S - rail), fill=(18, 70, 40))
    for x, y in [(rail, rail), (W * S / 2, rail - 10), (W * S - rail, rail), (rail, H * S - rail), (W * S / 2, H * S - rail + 10), (W * S - rail, H * S - rail)]:
        d.ellipse((x - 70, y - 70, x + 70, y + 70), fill=(8, 8, 8))
    for i in range(1, 8):
        x = rail + (W * S - 2 * rail) * i / 8
        d.ellipse((x - 9, rail / 2 - 9, x + 9, rail / 2 + 9), fill=(222, 205, 160))
    colors = [(230, 190, 40), (40, 70, 190), (200, 40, 40), (110, 50, 150), (235, 120, 30), (30, 130, 70), (130, 30, 40)]
    spots = [(1460, 820), (1560, 760), (1530, 900), (1660, 820), (1650, 960), (1380, 1120), (980, 700), (1880, 1240), (700, 1380), (1250, 1000), (2000, 640)]
    for i, (x, y) in enumerate(spots):
        c = (15, 15, 15) if i == 3 else colors[i % len(colors)]
        ball(d, x, y, 46, c, stripe=(i % 3 == 1))
    ball(d, 720, 980, 46, (245, 243, 236))
    d.ellipse((720 - 30, 980 - 30, 720 + 30, 980 + 30), fill=(245, 243, 236))
    # cue
    x1, y1, x2, y2 = 120, 1650, 660, 1010
    d.line((x1, y1, x2, y2), fill=(196, 150, 92), width=30)
    d.line((x1, y1, x1 + (x2 - x1) * 0.35, y1 + (y2 - y1) * 0.35), fill=(40, 24, 14), width=36)
    d.line((x2 - 10, y2 + 12, x2 + 8, y2 - 10), fill=(230, 230, 230), width=30)
    d.line((x2 + 6, y2 - 7, x2 + 14, y2 - 17), fill=(60, 110, 190), width=30)
    # chalk cube
    d.rectangle((2160, 1560, 2240, 1640), fill=(60, 110, 190))
    finish(img.filter(ImageFilter.GaussianBlur(0.6)), "pool-table.jpg")


def darts():
    img = radial((W * S, H * S), (58, 46, 40), (16, 12, 10), center=(W * S / 2, H * S / 2))
    d = ImageDraw.Draw(img)
    cx, cy, R = W * S / 2, H * S / 2, 780
    d.ellipse((cx - R - 40, cy - R - 40, cx + R + 40, cy + R + 40), fill=(10, 10, 10))
    ring = [(1.0, None), (0.80, "double"), (0.76, "single"), (0.50, "treble"), (0.46, "single"), (0.12, None)]
    order = [20, 1, 18, 4, 13, 6, 10, 15, 2, 17, 3, 19, 7, 16, 8, 11, 14, 9, 12, 5]

    def wedge(r, i, fill):
        a0 = -90 - 9 + i * 18
        d.pieslice((cx - r, cy - r, cx + r, cy + r), a0, a0 + 18, fill=fill)

    for i in range(20):
        dark = i % 2 == 0
        wedge(R * 0.80, i, (200, 40, 40) if dark else (30, 120, 60))
        wedge(R * 0.76, i, (20, 20, 20) if dark else (236, 222, 190))
        wedge(R * 0.50, i, (200, 40, 40) if dark else (30, 120, 60))
        wedge(R * 0.46, i, (20, 20, 20) if dark else (236, 222, 190))
    d.ellipse((cx - R * 0.09, cy - R * 0.09, cx + R * 0.09, cy + R * 0.09), fill=(30, 120, 60))
    d.ellipse((cx - R * 0.04, cy - R * 0.04, cx + R * 0.04, cy + R * 0.04), fill=(200, 40, 40))
    for i in range(20):
        a = math.radians(-90 + i * 18 + 9)
        d.line((cx + R * 0.12 * math.cos(a), cy + R * 0.12 * math.sin(a), cx + R * 0.80 * math.cos(a), cy + R * 0.80 * math.sin(a)), fill=(180, 180, 170), width=4)
    # three darts in treble 20
    for dx, ang in [(-40, -28), (0, -18), (42, -8)]:
        tx, ty = cx + dx, cy - R * 0.48
        a = math.radians(ang - 60)
        L = 520
        ex, ey = tx + L * math.cos(a) * -1, ty + L * math.sin(a) * -1
        ex, ey = tx + 380 + dx * 2, ty + 300 - dx
        d.line((tx, ty, (tx + ex) / 2, (ty + ey) / 2), fill=(200, 200, 205), width=16)
        d.line(((tx + ex) / 2, (ty + ey) / 2, ex, ey), fill=(60, 60, 70), width=26)
        d.polygon([(ex, ey), (ex + 90, ey - 30), (ex + 120, ey + 40), (ex + 40, ey + 90)], fill=(232, 201, 109))
    finish(img.filter(ImageFilter.GaussianBlur(0.8)), "darts.jpg")


def trophy():
    img = radial((W * S, H * S), (60, 48, 22), (10, 10, 10), center=(W * S / 2, H * S * 0.45))
    d = ImageDraw.Draw(img)
    cx = W * S / 2
    for _ in range(140):
        x, y = random.uniform(0, W * S), random.uniform(0, H * S)
        c = random.choice([(232, 201, 109), (242, 137, 107), (76, 199, 182), (185, 160, 247), (240, 237, 230)])
        a = random.uniform(0, math.pi)
        l = random.uniform(14, 30)
        d.line((x, y, x + l * math.cos(a), y + l * math.sin(a)), fill=c, width=10)
    gold, light, dark = (226, 186, 80), (250, 224, 140), (160, 120, 40)
    # handles
    d.ellipse((cx - 470, 520, cx - 170, 900), outline=gold, width=46)
    d.ellipse((cx + 170, 520, cx + 470, 900), outline=gold, width=46)
    # cup
    d.pieslice((cx - 360, 140, cx + 360, 1180), 0, 180, fill=gold)
    d.rectangle((cx - 360, 440, cx + 360, 660), fill=gold)
    d.ellipse((cx - 360, 400, cx + 360, 500), fill=light)
    d.ellipse((cx - 320, 418, cx + 320, 482), fill=dark)
    d.polygon([(cx - 200, 560), (cx - 120, 560), (cx - 170, 1000), (cx - 230, 980)], fill=light)
    # stem and base
    d.rectangle((cx - 60, 1150, cx + 60, 1380), fill=dark)
    d.rectangle((cx - 180, 1360, cx + 180, 1440), fill=gold)
    d.rectangle((cx - 280, 1440, cx + 280, 1640), fill=(40, 30, 24))
    d.rectangle((cx - 180, 1500, cx + 180, 1580), fill=gold)
    finish(img.filter(ImageFilter.GaussianBlur(0.7)), "trophy.jpg")


def table_tennis():
    img = radial((W * S, H * S), (70, 74, 84), (24, 26, 32), center=(W * S / 2, H * S * 0.3))
    d = ImageDraw.Draw(img)
    # table in perspective
    top = [(700, 620), (1860, 620), (2420, 1700), (140, 1700)]
    d.polygon([(p[0], p[1] + 40) for p in top], fill=(14, 30, 60))
    d.polygon(top, fill=(28, 72, 140))
    d.line((top[0], top[1]), fill=(240, 240, 240), width=10)
    d.line((top[1], top[2]), fill=(240, 240, 240), width=14)
    d.line((top[2], top[3]), fill=(240, 240, 240), width=18)
    d.line((top[3], top[0]), fill=(240, 240, 240), width=14)
    d.line((1280, 620, 1280, 1700), fill=(240, 240, 240), width=8)
    # net
    ny = 1040
    d.rectangle((470, ny - 120, 2090, ny), fill=(30, 30, 30))
    for x in range(480, 2090, 26):
        d.line((x, ny - 120, x, ny), fill=(90, 90, 90), width=2)
    d.rectangle((470, ny - 132, 2090, ny - 116), fill=(240, 240, 240))
    # paddle and ball
    d.ellipse((1700, 1340, 2060, 1660), fill=(190, 30, 36))
    d.line((1880, 1640, 2020, 1880), fill=(140, 96, 52), width=70)
    d.ellipse((900, 520, 960, 580), fill=(255, 150, 40))
    d.ellipse((912, 532, 932, 552), fill=(255, 220, 170))
    finish(img.filter(ImageFilter.GaussianBlur(0.7)), "table-tennis.jpg")


pool()
darts()
trophy()
table_tennis()
print("ok")
