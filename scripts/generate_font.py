#!/usr/bin/env python3
"""Offline Pillow BMFont generator for Chroma Crucible (`arcade_ui.fnt` + `arcade_ui.png`).

Generates a crisp 512x512 RGBA white glyph sheet covering ASCII 32..126 with
uniform tabular digit advances ('0'..'9') so HUD numbers never jitter.
"""

from __future__ import annotations

from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

ROOT_DIR = Path(__file__).resolve().parent.parent
OUT_DIR = ROOT_DIR / "app" / "src" / "main" / "assets" / "fonts"
INTER_FONT = Path("/Users/guy/dev/android/android-hub/templates/ui-kit/fonts/inter_variable.ttf")
ATLAS_SIZE = 512
FONT_SIZE = 34
LINE_HEIGHT = 44
BASE_LINE = 34
PAD = 4


def load_bold_font() -> ImageFont.FreeTypeFont:
    if INTER_FONT.exists():
        font = ImageFont.truetype(str(INTER_FONT), size=FONT_SIZE)
        try:
            axes = font.get_variation_axes()
            coords = []
            for ax in axes:
                name = ax.get("name", b"")
                if isinstance(name, bytes):
                    name = name.decode("utf-8", errors="ignore")
                if "weight" in name.lower() or "wght" in name.lower():
                    coords.append(750)
                elif "optical" in name.lower() or "opsz" in name.lower():
                    coords.append(min(max(FONT_SIZE, ax["minimum"]), ax["maximum"]))
                else:
                    coords.append(ax["default"])
            if coords:
                font.set_variation_by_axes(coords)
        except Exception:
            pass
        return font
    return ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", size=FONT_SIZE)


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    font = load_bold_font()
    atlas = Image.new("RGBA", (ATLAS_SIZE, ATLAS_SIZE), (255, 255, 255, 0))
    draw = ImageDraw.Draw(atlas)

    digit_adv = max(int(round(font.getlength(str(d)))) + 2 for d in range(10))

    entries = []
    cx = PAD
    cy = PAD
    cell_h = LINE_HEIGHT

    for code in range(32, 127):
        ch = chr(code)
        is_digit = 48 <= code <= 57
        raw_adv = digit_adv if is_digit else max(8, int(round(font.getlength(ch))) + 1)
        glyph_w = raw_adv + 4
        if cx + glyph_w + PAD > ATLAS_SIZE:
            cx = PAD
            cy += cell_h + PAD
        if cy + cell_h + PAD > ATLAS_SIZE:
            raise RuntimeError("Font atlas overflowed 512x512")

        if ch != " ":
            if is_digit:
                ch_w = font.getlength(ch)
                dx = cx + 2 + (digit_adv - ch_w) * 0.5
            else:
                dx = cx + 2
            draw.text((dx, cy), ch, font=font, fill=(255, 255, 255, 255))

        entries.append((code, cx, cy, glyph_w, cell_h, -2, 0, raw_adv))
        cx += glyph_w + PAD

    png_path = OUT_DIR / "arcade_ui.png"
    fnt_path = OUT_DIR / "arcade_ui.fnt"
    atlas.save(png_path, optimize=True)

    lines = [
        f'info face="Inter" size={FONT_SIZE} bold=1 italic=0 charset="" unicode=1 stretchH=100 smooth=1 aa=1 padding=0,0,0,0 spacing=4,4 outline=1',
        f'common lineHeight={LINE_HEIGHT} base={BASE_LINE} scaleW={ATLAS_SIZE} scaleH={ATLAS_SIZE} pages=1 packed=0 alphaChnl=0 redChnl=4 greenChnl=4 blueChnl=4',
        'page id=0 file="arcade_ui.png"',
        f"chars count={len(entries)}",
    ]
    for code, x, y, w, h, xo, yo, xa in entries:
        lines.append(
            f"char id={code} x={x} y={y} width={w} height={h} xoffset={xo} yoffset={yo} xadvance={xa} page=0 chnl=15"
        )
    fnt_path.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Generated {fnt_path} and {png_path} ({len(entries)} chars)")


if __name__ == "__main__":
    main()
