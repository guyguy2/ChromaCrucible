#!/usr/bin/env python3
"""High-craft seamless multi-layer 16-bit backdrop generator for Chroma Crucible.

Generates 512x288 seamlessly horizontally tileable far-sky (RGB) and midground (RGBA)
parallax layers for all 4 biome themes plus the Title Sanctum, along with a QA contact
sheet previewing both full-color and simulated 0% monochrome shader appearances.
"""

from __future__ import annotations

import math
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw

REPO_ROOT = Path(__file__).resolve().parent.parent
OUT_DIR = REPO_ROOT / "app" / "src" / "main" / "assets" / "sprites"

W, H = 512, 288


def _hash2(ix: np.ndarray, iy: np.ndarray, seed: int) -> np.ndarray:
    n = (ix * 374761393 + iy * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n = n ^ (n >> 16)
    return (n & 0xFFFFFF).astype(np.float32) / float(0x1000000)


def periodic_noise(w: int, h: int, freq_x: int, freq_y: int, seed: int) -> np.ndarray:
    """2D value noise that wraps seamlessly in X (period = freq_x)."""
    xs = np.linspace(0.0, float(freq_x), w, endpoint=False, dtype=np.float32)
    ys = np.linspace(0.0, float(freq_y), h, endpoint=False, dtype=np.float32)
    x0 = np.floor(xs).astype(np.int64)
    y0 = np.floor(ys).astype(np.int64)
    fx = xs - x0
    fy = ys - y0
    sx = fx * fx * (3.0 - 2.0 * fx)
    sy = fy * fy * (3.0 - 2.0 * fy)

    x1 = (x0 + 1) % freq_x
    y1 = y0 + 1

    xx0, yy0 = np.meshgrid(x0, y0)
    xx1, yy1 = np.meshgrid(x1, y1)
    sxx, syy = np.meshgrid(sx, sy)

    v00 = _hash2(xx0, yy0, seed)
    v10 = _hash2(xx1, yy0, seed)
    v01 = _hash2(xx0, yy1, seed)
    v11 = _hash2(xx1, yy1, seed)

    top = v00 * (1.0 - sxx) + v10 * sxx
    bot = v01 * (1.0 - sxx) + v11 * sxx
    return top * (1.0 - syy) + bot * syy


def periodic_fbm(w: int, h: int, base_fx: int, base_fy: int, octaves: int, seed: int) -> np.ndarray:
    acc = np.zeros((h, w), dtype=np.float32)
    amp = 0.5
    norm = 0.0
    for o in range(octaves):
        scale = 1 << o
        acc += amp * periodic_noise(w, h, base_fx * scale, base_fy * scale, seed + o * 97)
        norm += amp
        amp *= 0.5
    return acc / max(1e-5, norm)


def vertical_gradient(stops: list[tuple[float, tuple[int, int, int]]]) -> np.ndarray:
    """Smooth vertical RGB gradient array of shape (H, W, 3) float32 [0..255]."""
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)
    grad = np.zeros((H, 3), dtype=np.float32)
    for i in range(len(stops) - 1):
        t0, c0 = stops[i]
        t1, c1 = stops[i + 1]
        mask = (ys >= t0) & (ys <= t1 if i == len(stops) - 2 else ys < t1)
        local = np.clip((ys[mask] - t0) / max(1e-5, t1 - t0), 0.0, 1.0)[:, None]
        grad[mask] = np.array(c0, dtype=np.float32) * (1.0 - local) + np.array(c1, dtype=np.float32) * local
    return np.repeat(grad[:, None, :], W, axis=1)


def add_stars(
    arr: np.ndarray,
    count: int,
    seed: int,
    y_max: int,
    palette: list[tuple[int, int, int]],
    twinkle_cross_every: int = 9,
) -> None:
    rng = np.random.default_rng(seed)
    for i in range(count):
        x = int(rng.integers(0, W))
        y = int(rng.integers(4, y_max))
        col = np.array(palette[i % len(palette)], dtype=np.float32)
        strength = float(rng.uniform(0.45, 1.0))
        arr[y, x] = np.clip(arr[y, x] * (1.0 - strength) + col * strength, 0, 255)
        if i % twinkle_cross_every == 0 and 2 <= y < H - 2:
            for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx = (x + dx) % W
                ny = y + dy
                arr[ny, nx] = np.clip(arr[ny, nx] * 0.55 + col * 0.45 * strength, 0, 255)


def periodic_ridge(seed: int, base_y: float, amp: float, harmonics: list[tuple[int, float]]) -> np.ndarray:
    xs = np.linspace(0.0, 2.0 * math.pi, W, endpoint=False, dtype=np.float32)
    rng = np.random.default_rng(seed)
    y = np.full(W, base_y, dtype=np.float32)
    for freq, weight in harmonics:
        phase = float(rng.uniform(0.0, 2.0 * math.pi))
        y += np.sin(xs * freq + phase) * (amp * weight)
    return y


def fill_ridge_bottom(
    arr: np.ndarray,
    ridge_y: np.ndarray,
    top_col: tuple[int, int, int],
    bot_col: tuple[int, int, int],
    rim_col: tuple[int, int, int] | None = None,
    rim_px: int = 2,
    alpha: float = 1.0,
) -> None:
    yy = np.arange(H, dtype=np.float32)[:, None]
    ry = ridge_y[None, :]
    mask = yy >= ry
    depth = np.clip((yy - ry) / np.maximum(1.0, H - ry), 0.0, 1.0)
    tc = np.array(top_col, dtype=np.float32)
    bc = np.array(bot_col, dtype=np.float32)
    fill = tc * (1.0 - depth[..., None]) + bc * depth[..., None]
    arr[mask] = arr[mask] * (1.0 - alpha) + fill[mask] * alpha
    if rim_col is not None:
        rim_mask = (yy >= ry) & (yy < ry + rim_px)
        rc = np.array(rim_col, dtype=np.float32)
        arr[rim_mask] = arr[rim_mask] * 0.40 + rc * 0.60


def fill_ridge_top(
    arr: np.ndarray,
    ridge_y: np.ndarray,
    top_col: tuple[int, int, int],
    bot_col: tuple[int, int, int],
    rim_col: tuple[int, int, int] | None = None,
    rim_px: int = 2,
    alpha: float = 1.0,
) -> None:
    yy = np.arange(H, dtype=np.float32)[:, None]
    ry = ridge_y[None, :]
    mask = yy <= ry
    depth = np.clip(yy / np.maximum(1.0, ry), 0.0, 1.0)
    tc = np.array(top_col, dtype=np.float32)
    bc = np.array(bot_col, dtype=np.float32)
    fill = tc * (1.0 - depth[..., None]) + bc * depth[..., None]
    arr[mask] = arr[mask] * (1.0 - alpha) + fill[mask] * alpha
    if rim_col is not None:
        rim_mask = (yy <= ry) & (yy > ry - rim_px)
        rc = np.array(rim_col, dtype=np.float32)
        arr[rim_mask] = arr[rim_mask] * 0.45 + rc * 0.55


def draw_wrapped(draw: ImageDraw.ImageDraw, fn) -> None:
    """Invoke drawing callback at -W, 0, +W so every shape wraps seamlessly."""
    for ox in (-W, 0, W):
        fn(draw, ox)


def add_soft_glow(
    arr: np.ndarray,
    cx: float,
    cy: float,
    rx: float,
    ry: float,
    color: tuple[int, int, int],
    strength: float,
) -> None:
    """Seamless horizontal wrapped radial glow added onto RGB float array."""
    xs = np.arange(W, dtype=np.float32)
    dx = np.abs(xs - cx)
    dx = np.minimum(dx, W - dx)
    ys = np.arange(H, dtype=np.float32)
    dy = ys - cy
    d2 = (dx[None, :] / rx) ** 2 + (dy[:, None] / ry) ** 2
    falloff = np.exp(-d2 * 2.2) * strength
    col = np.array(color, dtype=np.float32)
    arr += falloff[..., None] * col


def draw_sculpted_pillar(
    draw: ImageDraw.ImageDraw,
    ox: int,
    x: int,
    pw: int,
    body: tuple[int, int, int, int],
    hi: tuple[int, int, int, int],
    sh: tuple[int, int, int, int],
    accent_col: tuple[int, int, int, int] | None = None,
    buttress: bool = True,
) -> None:
    """Sculpted architectural column with flared capital/base and calm mid-corridor silhouette."""
    px = x + ox
    # Main shaft (slightly lower alpha in center corridor to preserve bullet/enemy clarity)
    draw.rectangle([px, 0, px + pw, H], fill=body)
    draw.rectangle([px, 0, px + 2, H], fill=hi)
    draw.rectangle([px + pw - 2, 0, px + pw, H], fill=sh)

    # Flared top capital & corbel brackets
    draw.polygon([(px - 7, 0), (px + pw + 7, 0), (px + pw + 3, 24), (px - 3, 24)], fill=body)
    draw.line([(px - 7, 0), (px - 3, 24)], fill=hi, width=2)
    draw.rectangle([px - 5, 22, px + pw + 5, 26], fill=hi)
    draw.rectangle([px - 4, 26, px + pw + 4, 29], fill=sh)

    # Flared plinth base
    draw.polygon([(px - 3, H - 28), (px + pw + 3, H - 28), (px + pw + 8, H), (px - 8, H)], fill=body)
    draw.line([(px - 3, H - 28), (px - 8, H)], fill=hi, width=2)
    draw.rectangle([px - 5, H - 31, px + pw + 5, H - 27], fill=hi)

    if buttress:
        # Subtle curved flying buttress ribs near ceiling
        draw.polygon([(px + pw, 16), (px + pw + 22, 0), (px + pw + 12, 0), (px + pw, 8)], fill=body)
        draw.polygon([(px, 16), (px - 22, 0), (px - 12, 0), (px, 8)], fill=body)

    # Restrained glowing rune lancets only near upper/lower thirds (leaves action band clean)
    if accent_col is not None and pw >= 12:
        wx = px + pw // 2
        for wy in (42, 68, H - 68, H - 46):
            draw.rectangle([wx - 2, wy, wx + 2, wy + 8], fill=accent_col)
            draw.polygon([(wx - 2, wy), (wx, wy - 3), (wx + 2, wy)], fill=accent_col)


def draw_cog_rgba(
    draw: ImageDraw.ImageDraw,
    ox: int,
    cx: int,
    cy: int,
    outer_r: int,
    inner_r: int,
    teeth: int,
    body: tuple[int, int, int, int],
    hi: tuple[int, int, int, int],
    sh: tuple[int, int, int, int],
    cutout: tuple[int, int, int, int] = (0, 0, 0, 0),
) -> None:
    x0 = cx + ox
    for t in range(teeth):
        a = (2.0 * math.pi * t) / teeth
        tx = x0 + math.cos(a) * (outer_r + 3)
        ty = cy + math.sin(a) * (outer_r + 3)
        nx = -math.sin(a) * 3.0
        ny = math.cos(a) * 3.0
        bx = x0 + math.cos(a) * (outer_r - 3)
        by = cy + math.sin(a) * (outer_r - 3)
        poly = [
            (bx - nx, by - ny),
            (bx + nx, by + ny),
            (tx + nx * 0.72, ty + ny * 0.72),
            (tx - nx * 0.72, ty - ny * 0.72),
        ]
        draw.polygon(poly, fill=hi if math.sin(a) < 0 else sh)
    draw.ellipse([x0 - outer_r, cy - outer_r, x0 + outer_r, cy + outer_r], fill=body, outline=hi, width=2)
    hole_r = max(4, inner_r)
    draw.ellipse([x0 - hole_r, cy - hole_r, x0 + hole_r, cy + hole_r], fill=cutout, outline=sh, width=2)
    for s in range(4):
        a = s * math.pi * 0.5 + 0.35
        sx1 = x0 + math.cos(a) * (hole_r + 1)
        sy1 = cy + math.sin(a) * (hole_r + 1)
        sx2 = x0 - math.cos(a) * (hole_r + 1)
        sy2 = cy - math.sin(a) * (hole_r + 1)
        draw.line([(sx1, sy1), (sx2, sy2)], fill=body, width=4)
    hub_r = max(4, outer_r // 4)
    draw.ellipse([x0 - hub_r, cy - hub_r, x0 + hub_r, cy + hub_r], fill=hi, outline=sh, width=1)


# ---------------------------------------------------------------------------
# 1. TITLE SANCTUM (Far Cosmos + Mid Craggy Floating Observatory Islets)
# ---------------------------------------------------------------------------
def build_title_sanctum() -> tuple[Image.Image, Image.Image]:
    arr = vertical_gradient([
        (0.00, (9, 13, 32)),
        (0.32, (15, 22, 52)),
        (0.66, (23, 30, 68)),
        (1.00, (11, 16, 36)),
    ])
    n1 = periodic_fbm(W, H, 4, 3, 4, seed=101)
    n2 = periodic_fbm(W, H, 6, 4, 3, seed=202)
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    xs = np.linspace(0.0, 2.0 * math.pi, W, endpoint=False, dtype=np.float32)[None, :]
    ribbon = np.exp(-((ys - (0.40 + 0.12 * np.sin(xs * 2.0 + 0.6))) / 0.19) ** 2)
    nebula_cyan = np.clip((n1 - 0.38) * 1.9, 0.0, 1.0) * ribbon
    nebula_violet = np.clip((n2 - 0.42) * 1.8, 0.0, 1.0) * np.exp(-((ys - 0.54) / 0.25) ** 2)
    arr += nebula_cyan[..., None] * np.array([28, 102, 134], dtype=np.float32)
    arr += nebula_violet[..., None] * np.array([86, 44, 132], dtype=np.float32)

    add_soft_glow(arr, 256, 246, 165, 58, (34, 118, 150), 0.34)
    add_soft_glow(arr, 96, 78, 70, 52, (114, 74, 170), 0.22)
    add_soft_glow(arr, 412, 84, 70, 52, (42, 136, 172), 0.22)

    add_stars(arr, 145, seed=77, y_max=224, palette=[
        (238, 246, 255),
        (140, 232, 252),
        (248, 214, 132),
        (196, 168, 255),
    ])

    # Distant double-layered mountain horizon
    r_far2 = periodic_ridge(10, base_y=216, amp=22, harmonics=[(2, 0.5), (5, 0.35), (8, 0.15)])
    fill_ridge_bottom(arr, r_far2, (26, 36, 74), (16, 22, 48), rim_col=None, alpha=0.65)
    r_far = periodic_ridge(11, base_y=236, amp=24, harmonics=[(2, 0.45), (5, 0.35), (9, 0.2)])
    fill_ridge_bottom(arr, r_far, (19, 27, 56), (11, 16, 34), rim_col=(62, 112, 162), rim_px=2)

    far_img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB")
    fd = ImageDraw.Draw(far_img)
    for sx, sh, sw in ((44, 72, 16), (174, 58, 14), (324, 80, 18), (452, 64, 14)):
        def _spire(d, ox, sx=sx, sh=sh, sw=sw):
            bx = sx + ox
            top = H - sh
            d.polygon([(bx - sw // 2, H), (bx - sw // 4, top + 20), (bx, top), (bx + sw // 4, top + 20), (bx + sw // 2, H)], fill=(16, 23, 48))
            d.line([(bx, top), (bx - sw // 4, top + 20), (bx - sw // 2, H)], fill=(72, 134, 178), width=1)
            d.rectangle([bx - 1, top + 18, bx + 1, top + 26], fill=(108, 228, 248))
        draw_wrapped(fd, _spire)

    # Midground transparent parallax layer: craggy floating sanctuary islets + ruined arch + horizon mist
    mid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mid)
    islets = [
        (56, 194, 34, 24, True),
        (206, 226, 40, 22, False),
        (352, 200, 36, 24, True),
        (466, 222, 30, 20, False),
    ]
    for ix, iy, iw, ih, has_arch in islets:
        def _islet(d, ox, ix=ix, iy=iy, iw=iw, ih=ih, has_arch=has_arch):
            x = ix + ox
            # Craggy multi-faceted floating rock island
            poly = [
                (x - iw, iy + 2),
                (x - int(iw * 0.5), iy - 3),
                (x + int(iw * 0.45), iy - 2),
                (x + iw, iy + 3),
                (x + int(iw * 0.65), iy + int(ih * 0.55)),
                (x + int(iw * 0.28), iy + ih),
                (x, iy + ih + 14),
                (x - int(iw * 0.35), iy + int(ih * 0.85)),
                (x - int(iw * 0.72), iy + int(ih * 0.45)),
            ]
            d.polygon(poly, fill=(18, 26, 52, 226))
            # Lighter upper-left rock facet
            d.polygon([
                (x - iw, iy + 2),
                (x - int(iw * 0.5), iy - 3),
                (x + int(iw * 0.45), iy - 2),
                (x, iy + int(ih * 0.55)),
                (x - int(iw * 0.72), iy + int(ih * 0.45)),
            ], fill=(28, 42, 78, 226))
            d.line([(x - iw, iy + 2), (x - int(iw * 0.5), iy - 3), (x + int(iw * 0.45), iy - 2), (x + iw, iy + 3)], fill=(96, 182, 222, 220), width=2)
            # Hanging glowing crystal shard under rock
            d.polygon([(x - 2, iy + ih + 10), (x + 2, iy + ih + 10), (x, iy + ih + 22)], fill=(96, 224, 246, 215))

            if has_arch:
                # Tiny ruined observatory arch & glowing prism spire
                d.rectangle([x - 14, iy - 22, x - 9, iy - 1], fill=(24, 36, 68, 232))
                d.rectangle([x + 9, iy - 22, x + 14, iy - 1], fill=(24, 36, 68, 232))
                d.arc([x - 14, iy - 34, x + 14, iy - 10], 180, 360, fill=(104, 198, 236, 225), width=3)
                d.polygon([(x, iy - 38), (x + 3, iy - 33), (x, iy - 28), (x - 3, iy - 33)], fill=(248, 198, 76, 240))
            else:
                d.polygon([(x - 5, iy - 2), (x, iy - 26), (x + 5, iy - 2)], fill=(26, 38, 72, 230))
                d.line([(x - 5, iy - 2), (x, iy - 26)], fill=(122, 218, 242, 225), width=1)
                d.polygon([(x, iy - 35), (x + 3, iy - 30), (x, iy - 25), (x - 3, iy - 30)], fill=(116, 236, 250, 235))
        draw_wrapped(md, _islet)

    mid_arr = np.array(mid, dtype=np.uint8)
    r_mid = periodic_ridge(23, base_y=266, amp=12, harmonics=[(3, 0.55), (6, 0.3), (11, 0.15)])
    yy = np.arange(H, dtype=np.float32)[:, None]
    mask = yy >= r_mid[None, :]
    mid_arr[mask] = np.array([13, 19, 40, 230], dtype=np.uint8)
    rim = (yy >= r_mid[None, :]) & (yy < r_mid[None, :] + 2)
    mid_arr[rim] = np.array([62, 122, 170, 215], dtype=np.uint8)
    mid_img = Image.fromarray(mid_arr, mode="RGBA")
    return far_img, mid_img


# ---------------------------------------------------------------------------
# 2. BIOME 1: ASHEN SPIRE / CINDER BASILICA (Crimson-Indigo Floating Monoliths)
# ---------------------------------------------------------------------------
def build_realm_spire() -> tuple[Image.Image, Image.Image]:
    arr = vertical_gradient([
        (0.00, (22, 15, 48)),
        (0.30, (52, 23, 66)),
        (0.62, (106, 36, 62)),
        (0.84, (132, 54, 64)),
        (1.00, (40, 18, 44)),
    ])
    n = periodic_fbm(W, H, 4, 3, 4, seed=311)
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    cloud_band = np.clip((n - 0.42) * 2.1, 0.0, 1.0) * np.exp(-((ys - 0.48) / 0.26) ** 2)
    arr += cloud_band[..., None] * np.array([96, 42, 58], dtype=np.float32)

    # Eclipsed Alchemical Sun placed cleanly in upper left-mid sky
    add_soft_glow(arr, 152, 74, 58, 58, (238, 118, 86), 0.44)
    add_soft_glow(arr, 392, 166, 95, 42, (196, 68, 92), 0.24)
    add_stars(arr, 80, seed=312, y_max=146, palette=[(255, 224, 198), (242, 162, 168), (226, 214, 255)])

    # Two-tier distant mountain haze + sharper near-horizon ridge
    r_far2 = periodic_ridge(310, base_y=186, amp=26, harmonics=[(2, 0.5), (5, 0.3), (9, 0.2)])
    fill_ridge_bottom(arr, r_far2, (82, 34, 66), (48, 22, 52), rim_col=None, alpha=0.60)
    r_far = periodic_ridge(313, base_y=214, amp=30, harmonics=[(2, 0.45), (4, 0.32), (8, 0.15), (13, 0.08)])
    fill_ridge_bottom(arr, r_far, (58, 24, 54), (30, 14, 38), rim_col=(184, 78, 92), rim_px=2)

    far_img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB")
    fd = ImageDraw.Draw(far_img)
    def _moon(d, ox):
        cx, cy, r = 152 + ox, 74, 19
        d.ellipse([cx - r, cy - r, cx + r, cy + r], fill=(246, 178, 128))
        d.ellipse([cx - r + 5, cy - r + 3, cx + r + 3, cy + r - 3], fill=(46, 21, 60))
        d.arc([cx - 27, cy - 27, cx + 27, cy + 27], 20, 160, fill=(224, 126, 102), width=1)
        d.arc([cx - 27, cy - 27, cx + 27, cy + 27], 200, 340, fill=(224, 126, 102), width=1)
    draw_wrapped(fd, _moon)

    spires = [(46, 136, 18), (118, 154, 14), (244, 124, 22), (318, 146, 16), (434, 130, 20)]
    for sx, sy, sw in spires:
        def _sp(d, ox, sx=sx, sy=sy, sw=sw):
            x = sx + ox
            d.polygon([(x - sw // 2, 260), (x - sw // 3, sy + 26), (x, sy), (x + sw // 3, sy + 26), (x + sw // 2, 260)], fill=(48, 20, 48))
            d.line([(x, sy), (x - sw // 3, sy + 26), (x - sw // 2, 260)], fill=(198, 94, 106), width=1)
            d.rectangle([x - 2, sy + 32, x + 2, sy + 44], fill=(248, 178, 112))
            d.rectangle([x - 2, sy + 52, x + 2, sy + 64], fill=(242, 118, 126))
        draw_wrapped(fd, _sp)

    # MIDGROUND RGBA: Ruined Gothic arches, suspended monolith fragments (offset clear of moon!), sculpted pillars
    mid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mid)

    for ax in (0, 128, 256, 384):
        def _vault(d, ox, ax=ax):
            x = ax + ox
            d.rectangle([x, 0, x + 128, 14], fill=(38, 18, 44, 232))
            d.arc([x + 6, -34, x + 122, 50], 0, 180, fill=(154, 64, 84, 210), width=4)
            d.arc([x + 10, -30, x + 118, 46], 0, 180, fill=(48, 22, 52, 220), width=5)
        draw_wrapped(md, _vault)

    for px, pw in ((26, 16), (282, 16)):
        draw_wrapped(md, lambda d, ox, px=px, pw=pw: draw_sculpted_pillar(
            d, ox, px, pw,
            body=(42, 19, 46, 205),
            hi=(176, 78, 96, 210),
            sh=(22, 11, 30, 215),
            accent_col=(248, 174, 108, 205),
            buttress=True,
        ))

    # Hanging chained monoliths spaced clear of moon (x=96 and x=364)
    for fx, fy, fw, fh in ((96, 36, 18, 26), (364, 38, 20, 28)):
        def _mono(d, ox, fx=fx, fy=fy, fw=fw, fh=fh):
            x = fx + ox
            for cy in range(0, fy, 6):
                d.rectangle([x - 1, cy, x + 1, cy + 3], fill=(154, 76, 90, 195))
            d.polygon([
                (x, fy),
                (x + fw // 2, fy + fh // 3),
                (x + fw // 3, fy + fh),
                (x - fw // 3, fy + fh),
                (x - fw // 2, fy + fh // 3),
            ], fill=(52, 23, 54, 225))
            d.line([(x, fy), (x - fw // 2, fy + fh // 3), (x - fw // 3, fy + fh)], fill=(216, 110, 116, 225), width=2)
            d.line([(x, fy + 6), (x + 2, fy + fh - 6)], fill=(252, 186, 118, 228), width=2)
        draw_wrapped(md, _mono)

    mid_arr = np.array(mid, dtype=np.uint8)
    r_mid = periodic_ridge(319, base_y=252, amp=16, harmonics=[(3, 0.5), (7, 0.3), (12, 0.2)])
    yy = np.arange(H, dtype=np.float32)[:, None]
    mask = yy >= r_mid[None, :]
    mid_arr[mask] = np.array([36, 17, 42, 230], dtype=np.uint8)
    rim = (yy >= r_mid[None, :]) & (yy < r_mid[None, :] + 2)
    mid_arr[rim] = np.array([188, 86, 98, 225], dtype=np.uint8)
    mid_img = Image.fromarray(mid_arr, mode="RGBA")
    return far_img, mid_img


# ---------------------------------------------------------------------------
# 3. BIOME 2: PALE FEN / MIST OBSERVATORY (Emerald-Teal Bioluminescent Marsh)
# ---------------------------------------------------------------------------
def build_realm_fen() -> tuple[Image.Image, Image.Image]:
    arr = vertical_gradient([
        (0.00, (10, 30, 40)),
        (0.32, (16, 54, 60)),
        (0.65, (22, 84, 74)),
        (0.86, (28, 100, 82)),
        (1.00, (12, 40, 40)),
    ])
    n = periodic_fbm(W, H, 5, 2, 4, seed=411)
    xs = np.linspace(0.0, 2.0 * math.pi, W, endpoint=False, dtype=np.float32)[None, :]
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    curtain = np.exp(-((ys - (0.30 + 0.08 * np.sin(xs * 3.0 + 1.1))) / 0.16) ** 2)
    aurora = np.clip((n - 0.35) * 2.0, 0.0, 1.0) * curtain
    arr += aurora[..., None] * np.array([36, 134, 112], dtype=np.float32)

    add_soft_glow(arr, 110, 224, 90, 42, (56, 206, 152), 0.30)
    add_soft_glow(arr, 340, 218, 110, 44, (44, 186, 168), 0.28)
    add_stars(arr, 68, seed=412, y_max=136, palette=[(212, 255, 238), (124, 242, 224), (244, 246, 192)])

    r_far = periodic_ridge(413, base_y=210, amp=24, harmonics=[(2, 0.5), (5, 0.3), (10, 0.2)])
    fill_ridge_bottom(arr, r_far, (18, 64, 60), (10, 36, 38), rim_col=(72, 188, 148), rim_px=2)

    far_img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB")
    fd = ImageDraw.Draw(far_img)
    for ax in range(0, W, 64):
        def _aq(d, ox, ax=ax):
            x = ax + ox
            d.rectangle([x, 194, x + 64, 202], fill=(20, 62, 60))
            d.line([(x, 194), (x + 64, 194)], fill=(76, 178, 148), width=1)
            d.rectangle([x, 202, x + 10, 260], fill=(16, 52, 52))
            d.arc([x + 10, 198, x + 64, 240], 180, 360, fill=(24, 78, 72), width=3)
        draw_wrapped(fd, _aq)

    # MIDGROUND RGBA: Gnarled petrified willows with flared roots/branches + hanging glowing vines + reeds
    mid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mid)

    for bx, bw, drop in ((36, 48, 44), (174, 56, 52), (318, 50, 42), (446, 52, 50)):
        def _bough(d, ox, bx=bx, bw=bw, drop=drop):
            x = bx + ox
            d.ellipse([x - bw, -18, x + bw, 28], fill=(14, 48, 46, 228))
            d.arc([x - bw, -16, x + bw, 28], 10, 170, fill=(72, 182, 144, 210), width=2)
            for vx_off, vlen in ((-18, drop - 10), (4, drop), (22, drop - 14)):
                vx = x + vx_off
                d.line([(vx, 18), (vx, 18 + vlen)], fill=(42, 126, 102, 200), width=1)
                by = 18 + vlen
                d.ellipse([vx - 4, by - 4, vx + 4, by + 4], fill=(64, 224, 168, 150))
                d.ellipse([vx - 2, by - 2, vx + 2, by + 2], fill=(214, 255, 224, 238))
        draw_wrapped(md, _bough)

    # Organic gnarled marsh willow trunks with flared roots and bough forks
    for tx in (92, 362):
        def _trunk(d, ox, tx=tx):
            x = tx + ox
            # Organic curved trunk + buttress root flare
            d.polygon([
                (x - 16, 288),
                (x - 8, 246),
                (x - 5, 162),
                (x - 8, 62),
                (x - 14, 0),
                (x + 12, 0),
                (x + 7, 56),
                (x + 5, 158),
                (x + 9, 244),
                (x + 18, 288),
            ], fill=(14, 44, 44, 206))
            # Sweeping upper limb branches
            d.polygon([(x - 6, 38), (x - 38, 12), (x - 32, 6), (x - 4, 24)], fill=(16, 50, 48, 206))
            d.polygon([(x + 6, 44), (x + 36, 16), (x + 30, 10), (x + 4, 28)], fill=(16, 50, 48, 206))
            d.line([(x - 14, 0), (x - 8, 62), (x - 5, 162), (x - 8, 246), (x - 16, 288)], fill=(78, 196, 156, 195), width=2)
            for my in (64, 228):
                d.ellipse([x - 3, my - 2, x + 3, my + 2], fill=(118, 246, 196, 210))
        draw_wrapped(md, _trunk)

    # Marsh reed clusters along lower horizon
    for rx in (24, 148, 218, 294, 424, 486):
        def _reeds(d, ox, rx=rx):
            x = rx + ox
            for dx, rh in ((-6, 28), (-2, 36), (3, 32), (7, 24)):
                d.line([(x + dx, 272), (x + dx + (dx // 3), 272 - rh)], fill=(38, 128, 102, 210), width=1)
                d.ellipse([x + dx + (dx // 3) - 1, 272 - rh - 2, x + dx + (dx // 3) + 1, 272 - rh + 2], fill=(112, 238, 186, 220))
        draw_wrapped(md, _reeds)

    mid_arr = np.array(mid, dtype=np.uint8)
    r_mid = periodic_ridge(419, base_y=254, amp=14, harmonics=[(3, 0.55), (6, 0.25), (12, 0.2)])
    yy = np.arange(H, dtype=np.float32)[:, None]
    mask = yy >= r_mid[None, :]
    mid_arr[mask] = np.array([12, 40, 40, 232], dtype=np.uint8)
    rim = (yy >= r_mid[None, :]) & (yy < r_mid[None, :] + 2)
    mid_arr[rim] = np.array([76, 214, 158, 220], dtype=np.uint8)
    mid_img = Image.fromarray(mid_arr, mode="RGBA")
    return far_img, mid_img


# ---------------------------------------------------------------------------
# 4. BIOME 3: CHALK CAVERN / RUST FOUNDRY (Sapphire & Cyan Crystal Subterrane)
# ---------------------------------------------------------------------------
def build_realm_cavern() -> tuple[Image.Image, Image.Image]:
    arr = vertical_gradient([
        (0.00, (10, 18, 48)),
        (0.32, (20, 44, 96)),
        (0.55, (28, 76, 138)),
        (0.80, (20, 50, 104)),
        (1.00, (10, 18, 48)),
    ])
    n = periodic_fbm(W, H, 5, 3, 4, seed=511)
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    mist = np.clip((n - 0.36) * 2.0, 0.0, 1.0) * np.exp(-((ys - 0.50) / 0.24) ** 2)
    arr += mist[..., None] * np.array([38, 108, 168], dtype=np.float32)

    add_soft_glow(arr, 88, 146, 74, 62, (56, 186, 248), 0.34)
    add_soft_glow(arr, 268, 132, 86, 58, (112, 134, 246), 0.30)
    add_soft_glow(arr, 434, 158, 74, 58, (48, 206, 236), 0.32)

    # Distinctly darker obsidian-sapphire cavern roof and floor enclosing the glowing grotto
    r_top = periodic_ridge(512, base_y=52, amp=22, harmonics=[(3, 0.45), (7, 0.3), (13, 0.25)])
    r_bot = periodic_ridge(513, base_y=228, amp=24, harmonics=[(2, 0.4), (6, 0.35), (12, 0.25)])
    fill_ridge_top(arr, r_top, (8, 15, 38), (16, 32, 72), rim_col=(82, 186, 244), rim_px=2)
    fill_ridge_bottom(arr, r_bot, (16, 34, 74), (8, 15, 38), rim_col=(82, 186, 244), rim_px=2)

    add_stars(arr, 88, seed=514, y_max=250, palette=[(186, 242, 255), (114, 212, 255), (196, 182, 255)])

    far_img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB")
    fd = ImageDraw.Draw(far_img)
    for px in (66, 214, 362):
        def _c_pil(d, ox, px=px):
            x = px + ox
            # Tapered subterranean rune column with flared top/bottom
            d.polygon([(x - 13, 28), (x + 13, 28), (x + 8, 56), (x + 8, 232), (x + 13, 260), (x - 13, 260), (x - 8, 232), (x - 8, 56)], fill=(13, 28, 64))
            d.line([(x - 13, 28), (x - 8, 56), (x - 8, 232), (x - 13, 260)], fill=(76, 174, 236), width=1)
            for ry in (74, 210):
                d.polygon([(x, ry - 6), (x + 4, ry), (x, ry + 6), (x - 4, ry)], fill=(116, 228, 255))
        draw_wrapped(fd, _c_pil)

    # MIDGROUND RGBA: Faceted crystal spire clusters + sculpted rune ribs
    mid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mid)

    def draw_crystal_cluster(d, ox, cx, base_y, pointing_down: bool, scale: float):
        x = cx + ox
        sign = 1 if pointing_down else -1
        shards = [(-14, 30, 9), (0, 48, 12), (14, 34, 9)]
        for dx, length, half_w in shards:
            sx = x + int(dx * scale)
            ln = int(length * scale)
            hw = int(half_w * scale)
            tip_y = base_y + sign * ln
            mid_y = base_y + sign * int(ln * 0.68)
            d.polygon([(sx, base_y), (sx + hw, base_y), (sx + int(hw * 0.65), mid_y), (sx, tip_y)], fill=(26, 98, 176, 228))
            d.polygon([(sx - hw, base_y), (sx, base_y), (sx, tip_y), (sx - int(hw * 0.65), mid_y)], fill=(66, 178, 242, 232))
            d.line([(sx, base_y), (sx, tip_y)], fill=(198, 244, 255, 240), width=1)

    for cx, sc in ((42, 1.05), (168, 0.88), (298, 1.12), (432, 0.92)):
        draw_wrapped(md, lambda d, ox, cx=cx, sc=sc: draw_crystal_cluster(d, ox, cx, 0, True, sc))
    for cx, sc in ((96, 1.0), (234, 1.15), (366, 0.92), (484, 1.02)):
        draw_wrapped(md, lambda d, ox, cx=cx, sc=sc: draw_crystal_cluster(d, ox, cx, H, False, sc))

    for rx in (132, 388):
        draw_wrapped(md, lambda d, ox, rx=rx: draw_sculpted_pillar(
            d, ox, rx, 14,
            body=(15, 34, 74, 200),
            hi=(88, 198, 248, 210),
            sh=(9, 20, 48, 212),
            accent_col=(142, 234, 255, 215),
            buttress=True,
        ))

    return far_img, mid


# ---------------------------------------------------------------------------
# 5. BIOME 4: SOOT CLOCKWORK / MALAKOR'S ZENITH (Obsidian-Plum Brass Gearworks)
# ---------------------------------------------------------------------------
def build_realm_clockwork() -> tuple[Image.Image, Image.Image]:
    arr = vertical_gradient([
        (0.00, (18, 16, 44)),
        (0.32, (38, 26, 68)),
        (0.62, (62, 38, 76)),
        (0.84, (86, 50, 62)),
        (1.00, (28, 18, 40)),
    ])
    n = periodic_fbm(W, H, 4, 3, 4, seed=611)
    ys = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    steam = np.clip((n - 0.40) * 1.9, 0.0, 1.0) * np.exp(-((ys - 0.62) / 0.25) ** 2)
    arr += steam[..., None] * np.array([112, 74, 42], dtype=np.float32)

    add_soft_glow(arr, 128, 220, 90, 48, (238, 154, 46), 0.34)
    add_soft_glow(arr, 384, 224, 96, 48, (224, 134, 52), 0.32)
    add_soft_glow(arr, 256, 86, 84, 56, (132, 92, 212), 0.24)
    add_stars(arr, 52, seed=612, y_max=136, palette=[(254, 224, 146), (222, 198, 255), (146, 226, 252)])

    far_img = Image.fromarray(np.clip(arr, 0, 255).astype(np.uint8), mode="RGB")
    fd = ImageDraw.Draw(far_img)
    for gx, gy, gr in ((84, 96, 44), (256, 126, 52), (428, 92, 42)):
        def _far_ring(d, ox, gx=gx, gy=gy, gr=gr):
            x = gx + ox
            d.ellipse([x - gr, gy - gr, x + gr, gy + gr], outline=(126, 88, 42), width=2)
            d.ellipse([x - gr + 10, gy - gr + 10, x + gr - 10, gy + gr - 10], outline=(84, 58, 92), width=2)
            for k in range(12):
                a = k * math.pi / 6.0
                x1 = x + math.cos(a) * (gr - 10)
                y1 = gy + math.sin(a) * (gr - 10)
                x2 = x + math.cos(a) * gr
                y2 = gy + math.sin(a) * gr
                d.line([(x1, y1), (x2, y2)], fill=(158, 114, 52), width=1)
        draw_wrapped(fd, _far_ring)

    # Cathedral-steampunk foundry skyline with sloped domes, smokestacks, and pipe bridges
    def _pipe_bridge(d, ox):
        d.rectangle([ox, 232, ox + W, 238], fill=(38, 26, 52))
        d.line([(ox, 232), (ox + W, 232)], fill=(156, 112, 52), width=1)
    draw_wrapped(fd, _pipe_bridge)

    foundries = [
        (20, 52, 66, True),
        (146, 62, 82, False),
        (292, 54, 72, True),
        (414, 66, 86, False),
    ]
    for bx, bw, bh, domed in foundries:
        def _fac(d, ox, bx=bx, bw=bw, bh=bh, domed=domed):
            x = bx + ox
            y0 = H - bh
            # Main boiler hall
            d.rectangle([x, y0, x + bw, H], fill=(30, 20, 46))
            # Tall smokestack on side
            d.rectangle([x + bw - 10, y0 - 22, x + bw - 2, y0 + 2], fill=(26, 18, 40))
            d.rectangle([x + bw - 12, y0 - 24, x + bw, y0 - 20], fill=(168, 120, 50))
            if domed:
                # Brass cupola dome
                d.pieslice([x + 6, y0 - 20, x + bw - 14, y0 + 20], 180, 360, fill=(44, 30, 58), outline=(182, 130, 54))
                d.line([(x + (bw - 8) // 2, y0 - 28), (x + (bw - 8) // 2, y0 - 18)], fill=(214, 158, 62), width=2)
            else:
                # Steep gothic gable roof + glowing oculus clock window
                mid_x = x + (bw - 10) // 2
                d.polygon([(x - 2, y0), (mid_x, y0 - 22), (x + bw - 8, y0)], fill=(38, 26, 54))
                d.line([(x - 2, y0), (mid_x, y0 - 22)], fill=(192, 138, 56), width=2)
                d.ellipse([mid_x - 6, y0 - 11, mid_x + 6, y0 + 1], fill=(248, 188, 72), outline=(168, 114, 42))
            d.line([(x, y0), (x + bw, y0)], fill=(178, 126, 52), width=1)
            for wx in range(x + 8, x + bw - 12, 16):
                d.rectangle([wx, y0 + 14, wx + 6, y0 + 28], fill=(246, 174, 64))
                d.ellipse([wx, y0 + 11, wx + 6, y0 + 17], fill=(254, 216, 116))
        draw_wrapped(fd, _fac)

    # MIDGROUND RGBA: Ornate iron trusses, brass gear housings, sculpted columns
    mid = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mid)

    for gx in range(0, W, 64):
        def _truss(d, ox, gx=gx):
            x = gx + ox
            d.rectangle([x, 0, x + 64, 16], fill=(32, 24, 48, 232))
            d.line([(x, 16), (x + 64, 16)], fill=(208, 152, 54, 225), width=2)
            d.line([(x, 2), (x + 32, 16)], fill=(128, 88, 38, 210), width=2)
            d.line([(x + 32, 16), (x + 64, 2)], fill=(128, 88, 38, 210), width=2)
            d.rectangle([x, H - 18, x + 64, H], fill=(32, 24, 48, 232))
            d.line([(x, H - 18), (x + 64, H - 18)], fill=(208, 152, 54, 225), width=2)
        draw_wrapped(md, _truss)

    for cx, cy, r_out, r_in, teeth in ((56, 26, 26, 14, 10), (312, 22, 24, 12, 10), (186, 264, 28, 15, 12), (444, 266, 24, 13, 10)):
        draw_wrapped(md, lambda d, ox, cx=cx, cy=cy, ro=r_out, ri=r_in, te=teeth: draw_cog_rgba(
            d, ox, cx, cy, ro, ri, te,
            body=(118, 82, 36, 225),
            hi=(228, 174, 68, 235),
            sh=(64, 42, 22, 230),
        ))

    for px in (122, 378):
        draw_wrapped(md, lambda d, ox, px=px: draw_sculpted_pillar(
            d, ox, px, 14,
            body=(42, 30, 56, 204),
            hi=(212, 156, 58, 215),
            sh=(22, 15, 34, 215),
            accent_col=(250, 194, 80, 215),
            buttress=True,
        ))

    return far_img, mid


def simulate_monochrome_composite(far: Image.Image, mid: Image.Image) -> Image.Image:
    """Preview exactly how ChromaRevealShader renders 0% monochrome reveal."""
    comp = far.convert("RGBA")
    comp.alpha_composite(mid)
    arr = np.array(comp.convert("RGB"), dtype=np.float32) / 255.0
    luma = arr[..., 0] * 0.299 + arr[..., 1] * 0.587 + arr[..., 2] * 0.114
    slate_dark = np.array([0.118, 0.141, 0.200], dtype=np.float32)
    slate_mid = np.array([0.360, 0.410, 0.500], dtype=np.float32)
    slate_lit = np.array([0.722, 0.769, 0.851], dtype=np.float32)
    t_lo = np.clip(luma / 0.42, 0.0, 1.0)[..., None]
    t_hi = np.clip((luma - 0.42) / 0.58, 0.0, 1.0)[..., None]
    lo = slate_dark * (1.0 - t_lo) + slate_mid * t_lo
    hi = slate_mid * (1.0 - t_hi) + slate_lit * t_hi
    mono = np.where((luma < 0.42)[..., None], lo, hi)
    return Image.fromarray(np.clip(mono * 255.0, 0, 255).astype(np.uint8), mode="RGB")


def save_contact_sheet(pairs: list[tuple[str, Image.Image, Image.Image]], out_path: Path) -> None:
    tw, th = 320, 180
    pad = 12
    cols = 3
    rows = len(pairs)
    sheet = Image.new("RGB", (cols * (tw + pad) + pad, rows * (th + pad + 18) + pad), (12, 16, 28))
    d = ImageDraw.Draw(sheet)
    for r, (name, far, mid) in enumerate(pairs):
        y = pad + r * (th + pad + 18)
        comp = far.convert("RGBA")
        comp.alpha_composite(mid)
        mono = simulate_monochrome_composite(far, mid)
        tiles = [
            (f"{name} - Far", far),
            (f"{name} - Composite (100% Color)", comp.convert("RGB")),
            (f"{name} - 0% Monochrome Shader", mono),
        ]
        for c, (label, img) in enumerate(tiles):
            x = pad + c * (tw + pad)
            sheet.paste(img.resize((tw, th), Image.Resampling.NEAREST), (x, y))
            d.text((x + 4, y + th + 2), label, fill=(232, 240, 252))
    out_path.parent.mkdir(parents=True, exist_ok=True)
    sheet.save(out_path, optimize=True)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    specs = [
        ("bg_title_sanctum", "bg_title_mid", build_title_sanctum),
        ("bg_realm_spire", "bg_mid_spire", build_realm_spire),
        ("bg_realm_fen", "bg_mid_fen", build_realm_fen),
        ("bg_realm_cavern", "bg_mid_cavern", build_realm_cavern),
        ("bg_realm_clockwork", "bg_mid_clockwork", build_realm_clockwork),
    ]
    pairs = []
    for far_name, mid_name, fn in specs:
        far, mid = fn()
        far.save(OUT_DIR / f"{far_name}.png", optimize=True)
        mid.save(OUT_DIR / f"{mid_name}.png", optimize=True)
        pairs.append((far_name, far, mid))
        print(f"Saved {far_name}.png ({far.size}) and {mid_name}.png ({mid.size})")

    qa_path = Path("/Users/guy/.gemini/antigravity-cli/brain/f409e006-cd06-403e-9941-b7962d57bf09/scratch/backdrop_qa_sheet.png")
    save_contact_sheet(pairs, qa_path)
    print(f"Saved QA contact sheet: {qa_path}")


if __name__ == "__main__":
    main()
