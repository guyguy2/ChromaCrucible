#!/usr/bin/env python3
"""16-bit SNES/Amiga pixel-art sprite, backdrop, and icon generator for Chroma Crucible.

Generates all 5 widescreen 16:9 surreal alchemy backdrops, all 16 #FF00FF sprites
compatible with scripts/process_sprites.py, and 1024x1024 AppIcon-1024.png.
"""

from __future__ import annotations

import math
from pathlib import Path
from PIL import Image, ImageDraw

ART_DIR = Path("/Users/guy/.gemini/antigravity-cli/brain/bb261da3-dbf1-44e9-bbfe-55ed752f9f03")
REPO_ROOT = Path(__file__).resolve().parent.parent
IOS_ICON = REPO_ROOT / "ios" / "data" / "Assets.xcassets" / "AppIcon.appiconset" / "AppIcon-1024.png"

MAGENTA = (255, 0, 255)
OUTLINE = (12, 16, 28)

BAYER_4X4 = (
    (0, 8, 2, 10),
    (12, 4, 14, 6),
    (3, 11, 1, 9),
    (15, 7, 13, 5),
)


def px_canvas(gw: int, gh: int) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    img = Image.new("RGB", (gw, gh), MAGENTA)
    return img, ImageDraw.Draw(img)


def finish_pixel_sprite(img: Image.Image, name: str, scale: int = 6) -> None:
    w, h = img.size
    src = img.load()
    outlined = img.copy()
    dst = outlined.load()
    for y in range(h):
        for x in range(w):
            if src[x, y] != MAGENTA:
                continue
            has_nbr = False
            for dy, dx in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                nx, ny = x + dx, y + dy
                if 0 <= nx < w and 0 <= ny < h and src[nx, ny] != MAGENTA:
                    has_nbr = True
                    break
            if has_nbr:
                dst[x, y] = OUTLINE
    up = outlined.resize((w * scale, h * scale), Image.Resampling.NEAREST)
    ART_DIR.mkdir(parents=True, exist_ok=True)
    up.save(ART_DIR / f"{name}_20261215.png")


def finish_backdrop(img: Image.Image, name: str) -> None:
    up = img.resize((1024, 576), Image.Resampling.NEAREST)
    ART_DIR.mkdir(parents=True, exist_ok=True)
    up.save(ART_DIR / f"{name}_20261215.png")


def dither_fill_gradient(
    img: Image.Image,
    stops: list[tuple[float, tuple[int, int, int]]],
) -> None:
    w, h = img.size
    px = img.load()
    for y in range(h):
        t = y / max(1, h - 1)
        idx = 0
        while idx < len(stops) - 2 and t > stops[idx + 1][0]:
            idx += 1
        t0, c0 = stops[idx]
        t1, c1 = stops[idx + 1]
        local = (t - t0) / max(1e-5, t1 - t0)
        for x in range(w):
            bayer = (BAYER_4X4[y & 3][x & 3] + 0.5) / 16.0
            choose_next = local > bayer
            px[x, y] = c1 if choose_next else c0


def draw_sphere_shaded(
    img: Image.Image,
    cx: float,
    cy: float,
    r: float,
    hi: tuple[int, int, int],
    mid: tuple[int, int, int],
    sh: tuple[int, int, int],
) -> None:
    w, h = img.size
    px = img.load()
    lx, ly = -0.45, -0.45
    for y in range(h):
        for x in range(w):
            dx = (x - cx) / r
            dy = (y - cy) / r
            d2 = dx * dx + dy * dy
            if d2 <= 1.0:
                nz = math.sqrt(max(0.0, 1.0 - d2))
                dot = dx * lx + dy * ly + nz * 0.78
                if dot > 0.72:
                    px[x, y] = hi
                elif dot > 0.28:
                    px[x, y] = mid
                else:
                    px[x, y] = sh


def make_orb_alembic() -> None:
    img, d = px_canvas(28, 28)
    draw_sphere_shaded(img, 13.5, 13.5, 9.5, (110, 248, 212), (24, 184, 148), (12, 92, 86))
    # Starlight core highlight
    d.rectangle([10, 8, 12, 10], fill=(236, 254, 255))
    d.point((10, 8), fill=(255, 255, 255))
    # Brass equatorial alchemy ring
    d.line([(4, 13), (23, 13)], fill=(245, 180, 44))
    d.line([(5, 14), (22, 14)], fill=(186, 114, 18))
    d.rectangle([12, 12, 15, 15], fill=(34, 211, 238))
    d.rectangle([13, 13, 14, 14], fill=(248, 250, 252))
    finish_pixel_sprite(img, "orb_alembic")


def make_orb_hover_aura() -> None:
    img, d = px_canvas(34, 34)
    cx, cy = 16.5, 16.5
    px = img.load()
    for y in range(34):
        for x in range(34):
            dist = math.hypot(x - cx, y - cy)
            if 12.2 <= dist <= 14.5:
                angle = math.atan2(y - cy, x - cx)
                if math.sin(angle * 4.0) > -0.35:
                    px[x, y] = (34, 211, 238) if dist < 13.4 else (245, 180, 44)
    # 4 cardinal rune pips
    for rx, ry in ((16, 2), (16, 30), (2, 16), (30, 16)):
        d.rectangle([rx, ry, rx + 1, ry + 1], fill=(248, 250, 252))
    finish_pixel_sprite(img, "orb_hover_aura")


def make_familiar_tincta() -> None:
    """Cute mystical astral owl-cat spherical familiar facing RIGHT."""
    img, d = px_canvas(26, 24)
    # Small stubby astral wing on left/back
    d.polygon([(4, 10), (9, 8), (8, 15), (3, 14)], fill=(72, 148, 235))
    d.line([(4, 11), (7, 10)], fill=(165, 232, 255))
    # Round cat-owl head/body
    draw_sphere_shaded(img, 14.0, 12.5, 7.2, (108, 224, 248), (40, 146, 208), (22, 76, 138))
    # Cat-owl ear tufts
    d.polygon([(9, 6), (11, 2), (13, 6)], fill=(40, 146, 208))
    d.polygon([(15, 6), (18, 2), (19, 6)], fill=(108, 224, 248))
    # Brass collar
    d.line([(9, 18), (18, 18)], fill=(245, 178, 36))
    d.point((15, 19), fill=(252, 232, 132))
    # Expressive amber eyes facing right
    d.rectangle([13, 10, 14, 12], fill=(252, 204, 42))
    d.rectangle([17, 10, 18, 12], fill=(252, 204, 42))
    d.point((14, 10), fill=(255, 255, 255))
    d.point((18, 10), fill=(255, 255, 255))
    # Tiny golden beak/nose
    d.point((16, 13), fill=(251, 146, 60))
    finish_pixel_sprite(img, "familiar_tincta")


def make_sphere_pigment() -> None:
    """Neutral silver-white faceted vessel tinted by R/G/B in renderer."""
    img, d = px_canvas(26, 26)
    draw_sphere_shaded(img, 12.5, 12.5, 9.0, (252, 254, 255), (206, 216, 232), (128, 142, 166))
    # Faceted crystal bands
    d.line([(6, 10), (19, 10)], fill=(242, 248, 255))
    d.line([(6, 16), (19, 16)], fill=(158, 172, 196))
    d.line([(12, 4), (12, 21)], fill=(242, 248, 255))
    d.rectangle([9, 7, 11, 9], fill=(255, 255, 255))
    finish_pixel_sprite(img, "sphere_pigment")


def make_droplet_paint() -> None:
    """Neutral glossy silver-white teardrop tinted R/G/B in renderer."""
    img, d = px_canvas(16, 20)
    d.polygon([(8, 2), (12, 10), (12, 14), (9, 17), (6, 17), (3, 14), (3, 10)], fill=(214, 224, 240))
    d.polygon([(8, 3), (10, 9), (9, 15), (5, 14), (5, 9)], fill=(244, 248, 255))
    d.line([(6, 9), (6, 13)], fill=(255, 255, 255))
    finish_pixel_sprite(img, "droplet_paint")


def make_token_prism() -> None:
    img, d = px_canvas(18, 20)
    d.polygon([(9, 2), (15, 10), (9, 18), (3, 10)], fill=(34, 211, 153))
    d.polygon([(9, 2), (15, 10), (9, 10)], fill=(167, 243, 208))
    d.polygon([(9, 10), (15, 10), (9, 18)], fill=(16, 142, 108))
    d.line([(5, 10), (13, 10)], fill=(252, 211, 77))
    d.point((8, 6), fill=(255, 255, 255))
    finish_pixel_sprite(img, "token_prism")


def make_anomaly_orb() -> None:
    img, d = px_canvas(20, 20)
    draw_sphere_shaded(img, 9.5, 9.5, 6.8, (255, 255, 255), (210, 220, 236), (136, 150, 176))
    # Starlight core cross
    d.line([(9, 5), (9, 14)], fill=(252, 211, 77))
    d.line([(5, 9), (14, 9)], fill=(252, 211, 77))
    d.rectangle([8, 8, 10, 10], fill=(255, 255, 255))
    finish_pixel_sprite(img, "anomaly_orb")


def make_conduit_gate() -> None:
    img, d = px_canvas(32, 32)
    cx, cy = 15.5, 15.5
    px = img.load()
    for y in range(32):
        for x in range(32):
            dist = math.hypot(x - cx, y - cy)
            if 9.5 <= dist <= 13.0:
                px[x, y] = (232, 168, 38) if dist > 11.2 else (142, 92, 24)
            elif 4.5 <= dist < 9.5:
                ang = math.atan2(y - cy, x - cx)
                swirl = math.sin(ang * 3.0 + dist * 0.7)
                px[x, y] = (103, 232, 249) if swirl > 0 else (22, 142, 188)
            elif dist < 4.5:
                px[x, y] = (224, 248, 255)
    finish_pixel_sprite(img, "conduit_gate")


def make_crucible_vessel() -> None:
    img, d = px_canvas(28, 28)
    # Bubbling potion top
    d.ellipse([6, 4, 21, 10], fill=(34, 211, 238))
    d.rectangle([10, 3, 12, 5], fill=(167, 243, 208))
    d.rectangle([16, 4, 17, 5], fill=(252, 211, 77))
    # Rim
    d.rectangle([5, 8, 22, 11], fill=(245, 180, 44))
    d.line([(6, 9), (21, 9)], fill=(253, 230, 138))
    # Cauldron belly
    d.polygon([(6, 12), (21, 12), (23, 19), (19, 24), (8, 24), (4, 19)], fill=(48, 58, 84))
    d.polygon([(7, 13), (13, 13), (12, 23), (8, 23), (5, 19)], fill=(78, 94, 128))
    # Brass feet & emblem
    d.rectangle([7, 24, 9, 25], fill=(217, 148, 24))
    d.rectangle([18, 24, 20, 25], fill=(217, 148, 24))
    d.rectangle([12, 16, 15, 19], fill=(245, 180, 44))
    finish_pixel_sprite(img, "crucible_vessel")


def make_enemy_mote() -> None:
    """Floating brass-and-slate eye-mote facing LEFT."""
    img, d = px_canvas(22, 22)
    draw_sphere_shaded(img, 11.0, 10.5, 6.8, (148, 163, 184), (86, 98, 122), (44, 52, 70))
    # Brass fins
    d.rectangle([9, 2, 12, 4], fill=(232, 168, 38))
    d.rectangle([9, 17, 12, 19], fill=(232, 168, 38))
    d.rectangle([17, 9, 19, 12], fill=(217, 142, 28))
    # Glowing amber eye facing left
    d.rectangle([5, 8, 9, 12], fill=(245, 158, 11))
    d.rectangle([6, 9, 7, 11], fill=(254, 240, 138))
    finish_pixel_sprite(img, "enemy_mote")


def make_enemy_skipper() -> None:
    """Winged clockwork bone-skull facing LEFT."""
    img, d = px_canvas(26, 24)
    # Wing behind skull
    d.polygon([(14, 9), (23, 4), (21, 13), (15, 14)], fill=(180, 134, 42))
    d.line([(16, 9), (22, 6)], fill=(252, 211, 77))
    # Ivory cranium
    draw_sphere_shaded(img, 10.5, 10.5, 6.5, (248, 244, 232), (206, 198, 182), (138, 130, 118))
    # Brass jaw
    d.rectangle([6, 15, 14, 18], fill=(194, 142, 38))
    d.line([(7, 16), (7, 18)], fill=(248, 244, 232))
    d.line([(10, 16), (10, 18)], fill=(248, 244, 232))
    # Teal eye sockets facing left
    d.rectangle([5, 9, 7, 11], fill=(34, 211, 238))
    d.rectangle([10, 9, 12, 11], fill=(34, 211, 238))
    finish_pixel_sprite(img, "enemy_skipper")


def make_enemy_spinner() -> None:
    """Bladed arcane brass-and-cyan gyroscope disc."""
    img, d = px_canvas(26, 26)
    cx, cy = 12.5, 12.5
    for k in range(4):
        ang = k * math.pi * 0.5 + 0.35
        x1 = cx + math.cos(ang) * 10.5
        y1 = cy + math.sin(ang) * 10.5
        x2 = cx + math.cos(ang + 0.5) * 6.5
        y2 = cy + math.sin(ang + 0.5) * 6.5
        d.polygon([(cx, cy), (x1, y1), (x2, y2)], fill=(224, 162, 34))
    draw_sphere_shaded(img, cx, cy, 5.8, (103, 232, 249), (28, 132, 178), (18, 62, 98))
    d.rectangle([11, 11, 13, 13], fill=(248, 250, 252))
    finish_pixel_sprite(img, "enemy_spinner")


def make_enemy_turret() -> None:
    """Crystalline tripod arcane emitter turret."""
    img, d = px_canvas(24, 24)
    # Tripod legs
    d.line([(11, 14), (5, 20)], fill=(148, 120, 62))
    d.line([(12, 14), (18, 20)], fill=(148, 120, 62))
    d.line([(12, 14), (12, 21)], fill=(196, 152, 52))
    # Crystalline dome
    d.polygon([(12, 3), (18, 10), (16, 15), (7, 15), (5, 10)], fill=(56, 189, 248))
    d.polygon([(12, 3), (12, 14), (7, 14), (6, 10)], fill=(165, 243, 252))
    d.rectangle([10, 9, 13, 12], fill=(245, 158, 11))
    finish_pixel_sprite(img, "enemy_turret")


def make_enemy_raider() -> None:
    """Sleek obsidian-and-teal darting void craft facing LEFT."""
    img, d = px_canvas(28, 22)
    d.polygon([(3, 11), (13, 4), (24, 6), (20, 11), (24, 16), (13, 18)], fill=(38, 48, 72))
    d.polygon([(4, 11), (13, 6), (20, 9), (14, 11)], fill=(72, 92, 128))
    # Teal wing stripes
    d.line([(9, 7), (21, 7)], fill=(45, 212, 191))
    d.line([(9, 15), (21, 15)], fill=(45, 212, 191))
    # Glowing amber canopy & thruster
    d.rectangle([9, 10, 13, 12], fill=(245, 158, 11))
    d.rectangle([21, 10, 24, 12], fill=(34, 211, 238))
    finish_pixel_sprite(img, "enemy_raider")


def make_enemy_warden() -> None:
    """Heavy armored bronze rune-sentinel facing LEFT."""
    img, d = px_canvas(32, 32)
    # Shoulder pauldrons
    d.rectangle([7, 5, 24, 26], fill=(132, 86, 36))
    d.rectangle([8, 6, 16, 25], fill=(196, 138, 54))
    # Slate armor plates
    d.rectangle([10, 9, 22, 22], fill=(58, 70, 96))
    d.rectangle([10, 9, 15, 22], fill=(92, 110, 144))
    # Glowing cyan visor facing left
    d.rectangle([6, 12, 12, 15], fill=(34, 211, 238))
    d.rectangle([7, 13, 9, 14], fill=(236, 254, 255))
    # Rune crests
    d.rectangle([16, 12, 19, 19], fill=(245, 180, 44))
    finish_pixel_sprite(img, "enemy_warden")


def make_boss_malakor() -> None:
    """Surreal hooded geometric monochrome-and-silver Archon core facing LEFT."""
    img, d = px_canvas(44, 44)
    # Outer cloak & geometric halo
    d.polygon([(22, 3), (38, 12), (40, 32), (30, 40), (14, 40), (6, 30), (10, 10)], fill=(46, 54, 74))
    d.polygon([(22, 4), (35, 13), (33, 36), (22, 38), (12, 28), (13, 12)], fill=(98, 110, 138))
    # Inner face void + piercing crimson-amber eyes facing left
    d.polygon([(12, 14), (24, 11), (26, 26), (16, 29), (10, 22)], fill=(16, 20, 32))
    d.rectangle([13, 17, 16, 19], fill=(251, 113, 133))
    d.rectangle([19, 17, 22, 19], fill=(251, 113, 133))
    # Orbiting silver rune diamond
    d.polygon([(28, 16), (34, 22), (28, 28), (22, 22)], fill=(212, 222, 240))
    d.rectangle([27, 21, 29, 23], fill=(34, 211, 238))
    finish_pixel_sprite(img, "boss_malakor")


def make_backdrops() -> None:
    # 1. bg_title_sanctum
    img = Image.new("RGB", (256, 144))
    dither_fill_gradient(img, [(0.0, (12, 18, 42)), (0.55, (28, 36, 78)), (1.0, (14, 22, 44))])
    d = ImageDraw.Draw(img)
    # Cosmic nebula arc & stars
    for i in range(42):
        sx = (i * 53 + 17) % 256
        sy = (i * 31 + 11) % 108
        c = (210, 232, 255) if i % 3 else (103, 232, 249)
        d.point((sx, sy), fill=c)
    # Outer brass observatory arches framing clear center
    d.arc([-18, 12, 74, 152], 270, 90, fill=(186, 128, 38), width=4)
    d.arc([182, 12, 274, 152], 90, 270, fill=(186, 128, 38), width=4)
    d.polygon([(0, 124), (48, 108), (82, 144), (0, 144)], fill=(28, 38, 68))
    d.polygon([(256, 124), (208, 108), (174, 144), (256, 144)], fill=(28, 38, 68))
    finish_backdrop(img, "bg_title_sanctum")

    # 2. bg_realm_spire (vibrant crimson/amber/indigo monolith sky)
    img = Image.new("RGB", (256, 144))
    dither_fill_gradient(img, [(0.0, (36, 22, 68)), (0.52, (92, 34, 62)), (1.0, (28, 22, 52))])
    d = ImageDraw.Draw(img)
    for mx, mw, mh, col in ((22, 18, 48, (142, 44, 62)), (88, 14, 34, (176, 62, 78)), (164, 20, 52, (124, 42, 64)), (218, 16, 42, (162, 54, 72))):
        d.polygon([(mx, 144), (mx + mw // 2, 144 - mh), (mx + mw, 144)], fill=col)
        d.rectangle([mx + mw // 3, 10, mx + 2 * mw // 3, 26], fill=(224, 112, 94))
    finish_backdrop(img, "bg_realm_spire")

    # 3. bg_realm_fen (emerald-teal bioluminescent marsh)
    img = Image.new("RGB", (256, 144))
    dither_fill_gradient(img, [(0.0, (14, 48, 52)), (0.55, (22, 86, 74)), (1.0, (12, 38, 42))])
    d = ImageDraw.Draw(img)
    for tx in (18, 64, 134, 198, 236):
        d.rectangle([tx, 0, tx + 6, 36], fill=(16, 54, 48))
        d.rectangle([tx - 4, 118, tx + 10, 144], fill=(18, 64, 54))
        d.ellipse([tx + 1, 28, tx + 5, 32], fill=(52, 211, 153))
    finish_backdrop(img, "bg_realm_fen")

    # 4. bg_realm_cavern (cobalt & sapphire crystal vaults)
    img = Image.new("RGB", (256, 144))
    dither_fill_gradient(img, [(0.0, (16, 32, 78)), (0.52, (24, 64, 132)), (1.0, (14, 28, 68))])
    d = ImageDraw.Draw(img)
    for cx in (14, 52, 102, 148, 196, 238):
        d.polygon([(cx - 8, 0), (cx + 8, 0), (cx, 28)], fill=(56, 189, 248))
        d.polygon([(cx - 10, 144), (cx + 10, 144), (cx, 114)], fill=(34, 132, 218))
    finish_backdrop(img, "bg_realm_cavern")

    # 5. bg_realm_clockwork (esoteric brass gears & golden furnaces)
    img = Image.new("RGB", (256, 144))
    dither_fill_gradient(img, [(0.0, (24, 22, 54)), (0.52, (62, 46, 78)), (1.0, (32, 24, 44))])
    d = ImageDraw.Draw(img)
    for gx, gy, gr in ((32, 22, 22), (118, 18, 18), (210, 24, 24), (48, 126, 22), (186, 126, 20)):
        d.ellipse([gx - gr, gy - gr, gx + gr, gy + gr], outline=(217, 154, 42), width=3)
        d.ellipse([gx - gr // 2, gy - gr // 2, gx + gr // 2, gy + gr // 2], outline=(245, 196, 82), width=2)
    finish_backdrop(img, "bg_realm_clockwork")


def make_app_icon() -> None:
    """Create crisp 1024x1024 AppIcon for iOS & store assets."""
    size = 1024
    img = Image.new("RGB", (size, size), (11, 16, 32))
    d = ImageDraw.Draw(img)
    # Radial glow rings
    d.ellipse([112, 112, 912, 912], fill=(22, 34, 68))
    d.ellipse([160, 160, 864, 864], outline=(34, 211, 238), width=24)
    # Alembic central emerald-gold orb
    d.ellipse([262, 262, 762, 762], fill=(16, 162, 132))
    d.ellipse([292, 282, 680, 670], fill=(52, 224, 182))
    d.ellipse([340, 330, 470, 460], fill=(220, 255, 246))
    # Brass equatorial alchemy ring
    d.rectangle([210, 482, 814, 542], fill=(245, 180, 44))
    d.ellipse([442, 442, 582, 582], fill=(34, 211, 238), outline=(248, 250, 252), width=14)
    # Tincta orbiting jewel at top-right
    d.ellipse([690, 210, 820, 340], fill=(56, 189, 248), outline=(245, 180, 44), width=12)
    IOS_ICON.parent.mkdir(parents=True, exist_ok=True)
    img.save(IOS_ICON, optimize=True)
    print(f"Saved iOS AppIcon: {IOS_ICON}")


def main() -> None:
    make_backdrops()
    make_orb_alembic()
    make_orb_hover_aura()
    make_familiar_tincta()
    make_sphere_pigment()
    make_droplet_paint()
    make_token_prism()
    make_anomaly_orb()
    make_conduit_gate()
    make_crucible_vessel()
    make_enemy_mote()
    make_enemy_skipper()
    make_enemy_spinner()
    make_enemy_turret()
    make_enemy_raider()
    make_enemy_warden()
    make_boss_malakor()
    make_app_icon()
    print("Generated all 5 backdrops, 16 sprites, and AppIcon-1024.png.")


if __name__ == "__main__":
    main()
