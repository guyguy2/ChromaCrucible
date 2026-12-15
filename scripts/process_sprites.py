#!/usr/bin/env python3
"""Alpha-cut, interior cutout, despill, backdrop processor, and contact-sheet QA for Chroma Crucible."""

import glob
import math
import os
from collections import deque
from pathlib import Path
import numpy as np
from PIL import Image, ImageDraw, ImageEnhance

ART_DIR = "/Users/guy/.gemini/antigravity-cli/brain/bb261da3-dbf1-44e9-bbfe-55ed752f9f03"
ROOT_DIR = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "sprites"
CONTACT_PATH = Path(ART_DIR) / "scratch" / "sprite_contact_sheet.png"

BACKDROPS = [
    "bg_title_sanctum",
    "bg_realm_spire",
    "bg_realm_fen",
    "bg_realm_cavern",
    "bg_realm_clockwork",
]

SPRITES = {
    "orb_alembic": 64,
    "orb_hover_aura": 76,
    "familiar_tincta": 52,
    "sphere_pigment": 56,
    "droplet_paint": 28,
    "token_prism": 34,
    "anomaly_orb": 36,
    "enemy_mote": 48,
    "enemy_skipper": 52,
    "enemy_spinner": 56,
    "enemy_turret": 54,
    "enemy_raider": 58,
    "enemy_warden": 72,
    "boss_malakor": 128,
    "conduit_gate": 72,
    "crucible_vessel": 56,
}


def find_latest(name: str) -> str:
    matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}_*.jpg")))
    if not matches:
        matches = sorted(glob.glob(os.path.join(ART_DIR, f"{name}*.png")))
    if not matches:
        raise FileNotFoundError(f"Missing generated image for {name} in {ART_DIR}")
    return matches[-1]


def process_backdrop(name: str) -> Image.Image:
    img = Image.open(find_latest(name)).convert("RGB")
    img = img.resize((1024, 576), Image.Resampling.LANCZOS)
    img = ImageEnhance.Brightness(img).enhance(0.74)
    arr = np.array(img, dtype=np.float32)
    h, w, _ = arr.shape
    yy, xx = np.mgrid[0:h, 0:w]
    nx = (xx / w - 0.5) * 2.0
    ny = (yy / h - 0.5) * 2.0
    vig = np.clip(1.0 - 0.28 * (nx * nx * 0.55 + ny * ny * 0.45), 0.56, 1.0)[..., None]
    out = Image.fromarray(np.clip(arr * vig, 0, 255).astype(np.uint8), mode="RGB")
    out.save(OUT_DIR / f"{name}.png", optimize=True)
    return out


def is_magenta_bg(r: int, g: int, b: int, ref_r: float, ref_g: float, ref_b: float) -> bool:
    dist = math.sqrt((r - ref_r) ** 2 + (g - ref_g) ** 2 + (b - ref_b) ** 2)
    if dist <= 78.0:
        return True
    return r > 150 and b > 150 and g < min(r, b) * 0.65 and abs(r - b) < 90


def process_sprite(name: str, target_h: int) -> Image.Image:
    arr = np.array(Image.open(find_latest(name)).convert("RGBA"), dtype=np.uint8)
    h, w, _ = arr.shape

    corners = [arr[2, 2, :3], arr[2, w - 3, :3], arr[h - 3, 2, :3], arr[h - 3, w - 3, :3]]
    ref_r, ref_g, ref_b = [float(np.median([c[i] for c in corners])) for i in range(3)]

    bg_mask = np.zeros((h, w), dtype=bool)
    visited = np.zeros((h, w), dtype=bool)
    q = deque()

    for x in range(w):
        for y in (0, h - 1):
            r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
            if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                visited[y, x] = True
                q.append((y, x))
    for y in range(h):
        for x in (0, w - 1):
            if not visited[y, x]:
                r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    visited[y, x] = True
                    q.append((y, x))

    while q:
        cy, cx = q.popleft()
        bg_mask[cy, cx] = True
        for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            ny, nx = cy + dy, cx + dx
            if 0 <= ny < h and 0 <= nx < w and not visited[ny, nx]:
                visited[ny, nx] = True
                r, g, b = int(arr[ny, nx, 0]), int(arr[ny, nx, 1]), int(arr[ny, nx, 2])
                if is_magenta_bg(r, g, b, ref_r, ref_g, ref_b):
                    q.append((ny, nx))

    r_ch, g_ch, b_ch = arr[:, :, 0].astype(np.int16), arr[:, :, 1].astype(np.int16), arr[:, :, 2].astype(np.int16)
    min_rb = np.minimum(r_ch, b_ch)
    bg_mask |= (r_ch > 180) & (b_ch > 180) & (g_ch < min_rb * 0.55) & (np.abs(r_ch - b_ch) < 85)

    nbr_bg = (
        np.roll(bg_mask, -1, axis=0) | np.roll(bg_mask, 1, axis=0)
        | np.roll(bg_mask, -1, axis=1) | np.roll(bg_mask, 1, axis=1)
    )
    bg_mask |= nbr_bg & (r_ch > 165) & (b_ch > 165) & (g_ch < min_rb * 0.68) & (np.abs(r_ch - b_ch) < 95)
    arr[bg_mask, 3] = 0

    dilated = bg_mask.copy()
    for _ in range(2):
        dilated = (
            dilated | np.roll(dilated, -1, axis=0) | np.roll(dilated, 1, axis=0)
            | np.roll(dilated, -1, axis=1) | np.roll(dilated, 1, axis=1)
        )
    ys, xs = np.where(dilated & (~bg_mask))
    for y, x in zip(ys, xs):
        r, g, b = int(arr[y, x, 0]), int(arr[y, x, 1]), int(arr[y, x, 2])
        if r > g + 28 and b > g + 28:
            lum = int(0.3 * r + 0.59 * g + 0.11 * b)
            arr[y, x, 0] = min(r, max(g, lum))
            arr[y, x, 2] = min(b, max(g, lum))
            if g < min(r, b) * 0.78 and (r + b) > 260:
                arr[y, x, 3] = 64

    out = Image.fromarray(arr, mode="RGBA")
    bbox = out.getbbox()
    if bbox:
        out = out.crop((max(0, bbox[0] - 2), max(0, bbox[1] - 2), min(w, bbox[2] + 2), min(h, bbox[3] + 2)))
    if out.height > 0:
        nw = max(1, int(round(out.width * (target_h / float(out.height)))))
        out = out.resize((nw, target_h), Image.Resampling.LANCZOS)
    out.save(OUT_DIR / f"{name}.png", optimize=True)
    return out


def build_contact_sheet(bgs: list[tuple[str, Image.Image]], sprites: list[tuple[str, Image.Image]]) -> None:
    CONTACT_PATH.parent.mkdir(parents=True, exist_ok=True)
    sheet_w, sheet_h = 1280, 900
    sheet = Image.new("RGBA", (sheet_w, sheet_h), (28, 20, 18, 255))
    draw = ImageDraw.Draw(sheet)

    tile = 16
    for y in range(0, sheet_h, tile):
        for x in range(0, sheet_w, tile):
            if ((x // tile) + (y // tile)) % 2 == 1:
                draw.rectangle([x, y, x + tile - 1, y + tile - 1], fill=(44, 32, 28, 255))

    # Row 1: 5 backdrop thumbnails
    x_off = 16
    for name, bg in bgs:
        thumb = bg.resize((240, 135), Image.Resampling.LANCZOS)
        sheet.paste(thumb, (x_off, 16))
        draw.text((x_off, 156), name, fill=(248, 250, 252, 255))
        x_off += 252

    # Grid of sprites
    cols = 4
    cell_w, cell_h = 300, 160
    start_y = 190
    for idx, (name, sp) in enumerate(sprites):
        col = idx % cols
        row = idx // cols
        cx = 20 + col * cell_w
        cy = start_y + row * cell_h
        scale = min(1.8, 120.0 / max(1, sp.height))
        disp = sp.resize((max(1, int(sp.width * scale)), max(1, int(sp.height * scale))), Image.Resampling.NEAREST)
        sheet.paste(disp, (cx + 10, cy + 10), disp)
        draw.text((cx + 10, cy + 136), f"{name} ({sp.width}x{sp.height})", fill=(248, 250, 252, 255))

    sheet.save(CONTACT_PATH, optimize=True)
    print(f"Saved contact sheet: {CONTACT_PATH}")


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    bgs = [(n, process_backdrop(n)) for n in BACKDROPS]
    sprites = [(n, process_sprite(n, th)) for n, th in SPRITES.items()]
    build_contact_sheet(bgs, sprites)
    print(f"Processed {len(bgs)} backdrops and {len(sprites)} sprites into {OUT_DIR}")


if __name__ == "__main__":
    main()
