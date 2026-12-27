"""Render Play Store art from the launcher icon's vector paths: the 512px icon, the 1024x500 feature graphic,
the developer page header and the cover of the YouTube trailer.

    python tools/render_store_art.py

Fills with the non-zero winding rule, as Android draws vector paths, supersampled for smooth edges.
"""
import os
import re

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..')
MAIN = os.path.join(ROOT, 'app', 'src', 'main')
OUT = os.path.join(ROOT, 'store')

GROUND = (0x1A, 0x6F, 0xA3)
INK = (0xFF, 0xFD, 0xF7)
SS = 4  # supersampling factor
ICON_FILL = 0.84  # of the icon's width the name takes; the rest is the margin Play's rounded corners need


def contours(path_data):
    """Flatten SVG path data (M L H V Q C Z, absolute) into point lists."""
    toks = re.findall(r'[MLHVQCZ]|-?\d*\.?\d+(?:e-?\d+)?', path_data)
    out, cur, cmd, i = [], None, None, 0

    def num():
        nonlocal i
        v = float(toks[i]); i += 1
        return v

    while i < len(toks):
        t = toks[i]
        if t in 'MLHVQCZ':
            cmd = t; i += 1
            if cmd == 'Z':
                cur = None
            continue
        if cmd == 'M':
            cur = [(num(), num())]; out.append(cur); cmd = 'L'
        elif cmd == 'L':
            cur.append((num(), num()))
        elif cmd == 'H':
            cur.append((num(), cur[-1][1]))
        elif cmd == 'V':
            cur.append((cur[-1][0], num()))
        elif cmd == 'Q':
            ax, ay, bx, by = num(), num(), num(), num()
            x0, y0 = cur[-1]
            for k in range(1, 13):
                u = k / 12; m = 1 - u
                cur.append((m * m * x0 + 2 * m * u * ax + u * u * bx, m * m * y0 + 2 * m * u * ay + u * u * by))
        elif cmd == 'C':
            ax, ay, bx, by, cx, cy = (num() for _ in range(6))
            x0, y0 = cur[-1]
            for k in range(1, 17):
                u = k / 16; m = 1 - u
                cur.append((m**3 * x0 + 3 * m * m * u * ax + 3 * m * u * u * bx + u**3 * cx,
                            m**3 * y0 + 3 * m * m * u * ay + 3 * m * u * u * by + u**3 * cy))
    return [c for c in out if len(c) >= 3]


def coverage(polys, width, height):
    """Anti-aliased coverage mask (0..1) of polygons in pixel space, non-zero winding."""
    W, H = width * SS, height * SS
    edges = []
    for poly in polys:
        pts = [(x * SS, y * SS) for x, y in poly]
        for (x0, y0), (x1, y1) in zip(pts, pts[1:] + pts[:1]):
            if y0 != y1:
                edges.append((x0, y0, x1, y1))
    e = np.array(edges, dtype=np.float64)
    x0, y0, x1, y1 = e.T
    ymin, ymax = np.minimum(y0, y1), np.maximum(y0, y1)
    wind = np.where(y1 > y0, 1, -1)
    mask = np.zeros((H, W), dtype=np.uint8)
    for row in range(H):
        y = row + 0.5
        hit = (ymin <= y) & (ymax > y)
        if not hit.any():
            continue
        xs = x0[hit] + (y - y0[hit]) * (x1[hit] - x0[hit]) / (y1[hit] - y0[hit])
        order = np.argsort(xs)
        xs, ws = xs[order], wind[hit][order]
        total = np.cumsum(ws)
        for k in range(len(xs) - 1):
            if total[k] != 0:
                a, b = int(np.ceil(xs[k] - 0.5)), int(np.ceil(xs[k + 1] - 0.5))
                if b > a:
                    mask[row, max(a, 0):min(b, W)] = 1
    return mask.reshape(height, SS, width, SS).mean(axis=(1, 3))


def glyph_paths():
    src = open(os.path.join(MAIN, 'res', 'drawable', 'ic_launcher_foreground.xml'), encoding='utf-8').read()
    return [c for d in re.findall(r'android:pathData="([^"]+)"', src) for c in contours(d)]


def paint(width, height, polys):
    alpha = coverage(polys, width, height)[..., None]
    ground = np.array(GROUND, dtype=np.float64)
    ink = np.array(INK, dtype=np.float64)
    img = ground * (1 - alpha) + ink * alpha
    return Image.fromarray(img.round().astype(np.uint8), 'RGB')


def transformed(polys, scale, dx, dy):
    return [[(x * scale + dx, y * scale + dy) for x, y in p] for p in polys]


def bounds(polys):
    xs = [x for p in polys for x, _ in p]
    ys = [y for p in polys for _, y in p]
    return min(xs), max(xs), min(ys), max(ys)


def word_lines(polys):
    """The icon stacks the two words; marks overlap the lines, so split at the widest gap between contour centres."""
    def centre(p):
        return sum(y for _, y in p) / len(p)
    cs = sorted(centre(p) for p in polys)
    gap, cut = max((b - a, (a + b) / 2) for a, b in zip(cs, cs[1:]))
    return [p for p in polys if centre(p) < cut], [p for p in polys if centre(p) >= cut]


def side_by_side(first, second, width, height, max_w, max_h, gap_ratio=0.35):
    """Right to left: the first word on the right, the second on its left, centred together."""
    b1, b2 = bounds(first), bounds(second)
    h = max(b1[3] - b1[2], b2[3] - b2[2])
    w1, w2 = b1[1] - b1[0], b2[1] - b2[0]
    gap = h * gap_ratio
    scale = min(max_h / h, max_w / (w1 + w2 + gap))
    total = (w1 + w2 + gap) * scale
    left = (width - total) / 2
    cy = height / 2
    placed = transformed(second, scale, left - b2[0] * scale, cy - (b2[2] + b2[3]) / 2 * scale)
    right = left + (w2 + gap) * scale
    placed += transformed(first, scale, right - b1[0] * scale, cy - (b1[2] + b1[3]) / 2 * scale)
    return placed


def trailer_cover(polys):
    """Play lays the trailer's cover behind the app's name, fading its sides and lower half: the words sit high in the middle."""
    W, H, middle = 1280, 720, 300
    minx, maxx, miny, maxy = bounds(polys)
    scale = 500 / (maxy - miny)
    alpha = coverage(transformed(polys, scale, W / 2 - (minx + maxx) / 2 * scale, middle - (miny + maxy) / 2 * scale), W, H)
    glow = np.asarray(Image.fromarray((alpha * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(26)), dtype=np.float64)[..., None] / 255
    y, x = np.mgrid[0:H, 0:W]
    far = np.clip(np.hypot((x - W / 2) / 820, (y - middle) / 560), 0, 1)
    ground = np.stack([np.interp(far, (0, 0.5, 1), stops) for stops in zip((0x2F, 0x9B, 0xD8), GROUND, (0x0B, 0x2C, 0x43))], axis=-1)
    ground += (255 - ground) * glow * 0.35
    alpha = alpha[..., None]
    return Image.fromarray((ground * (1 - alpha) + np.array(INK) * alpha).round().astype(np.uint8), 'RGB')


def main():
    os.makedirs(OUT, exist_ok=True)
    polys = glyph_paths()
    xs = [x for p in polys for x, _ in p]
    ys = [y for p in polys for _, y in p]
    minx, maxx, miny, maxy = min(xs), max(xs), min(ys), max(ys)

    # Icon: the name fills the square, since Play draws the whole picture rather than cropping to a launcher's mask
    box = 512 * ICON_FILL
    scale = box / max(maxx - minx, maxy - miny)
    dx = (512 - (maxx - minx) * scale) / 2 - minx * scale
    dy = (512 - (maxy - miny) * scale) / 2 - miny * scale
    paint(512, 512, transformed(polys, scale, dx, dy)).save(os.path.join(OUT, 'icon-512.png'))

    # Feature graphic: the words large on the left, the English name on the right
    scale = 380 / (maxy - miny)
    words_w = (maxx - minx) * scale
    left = 90
    art = paint(1024, 500, transformed(polys, scale, left - minx * scale, 250 - (miny + maxy) / 2 * scale))
    draw = ImageDraw.Draw(art)
    font = ImageFont.truetype(os.path.join(MAIN, 'res', 'font', 'cairo.ttf'), 64)
    small = ImageFont.truetype(os.path.join(MAIN, 'res', 'font', 'cairo.ttf'), 30)
    x = left + words_w + 70
    draw.text((x, 170), 'The Great Quran', font=font, fill=INK)
    draw.text((x, 262), 'Madinah Mushaf · recitation', font=small, fill=(0xD6, 0xE6, 0xF1))
    art.save(os.path.join(OUT, 'feature-graphic-1024x500.png'))

    # Developer page header: desktop shows only a thin middle strip and phones crop the sides,
    # so the two words sit on one line inside the area both keep
    W, H = 4096, 2304
    first, second = word_lines(polys)
    header = paint(W, H, side_by_side(first, second, W, H, max_w=2000, max_h=520))
    header.save(os.path.join(OUT, 'developer-header-4096x2304.png'), optimize=True)
    trailer_cover(polys).save(os.path.join(OUT, 'trailer-cover-1280x720.png'))
    print('wrote', os.listdir(OUT))


if __name__ == '__main__':
    main()
