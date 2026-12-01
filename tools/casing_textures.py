#!/usr/bin/env python3
"""Generate the nine MIB casing sets and normalize connected borders of existing profiles.
Usage: python tools/casing_textures.py --mi-assets /path/to/MI/assets/modern_industrialization/textures/block
Requires Pillow. Reads MI hull palettes, never edits MI textures.
"""
import argparse
from pathlib import Path
from statistics import median
from PIL import Image

ROOT = Path(__file__).resolve().parents[1] / "src/main/resources/assets/modern_industrialization_beyond/textures/block"
PALETTES = {
    "lv": ("mi", "basic_machine_hull"),
    "mv": ("mi", "advanced_machine_hull"),
    "hv": ("mi", "turbo_machine_hull"),
    "ev": ("mi", "highly_advanced_machine_hull"),
    "iv": ("mib", "iv_machine_hull"),
    "luv": ("mib", "luv_machine_hull"),
    "zpm": ("mib", "zpm_machine_hull"),
    "qt": ("mi", "quantum_machine_hull"),
    "st": ("mib", "st_machine_hull"),
}
TIER_NUMBER = {tier: i for i, tier in enumerate(PALETTES, 1)}
TILES = ("single", "horizontal", "vertical", "center", "inner_corner")


def lighter(rgb, delta):
    return tuple(max(0, min(255, c + delta)) for c in rgb)


def palette(source):
    source = Image.open(source).convert("RGB").resize((16, 16), Image.Resampling.NEAREST)
    samples = [source.getpixel((x, y)) for x in range(1, 15) for y in range(1, 15)]
    base = tuple(int(median([p[c] for p in samples])) for c in range(3))
    # Actual hull identification colors; ignore nearly black bevel pixels.
    accent_samples = [p for p in samples if 155 <= sum(p) <= 690]
    accent = max(accent_samples or samples, key=lambda p: (max(p) - min(p), sum(p)))
    return base, accent


def build_tile(tile, base, accent, tier):
    image = Image.new("RGBA", (16, 16))
    rim_x = tile in ("single", "vertical")
    rim_y = tile in ("single", "horizontal")
    for y in range(16):
        for x in range(16):
            ex, ey = min(x, 15 - x), min(y, 15 - y)
            # A slight brushed finish. The outermost connected pixels are subsequently welded.
            color = lighter(base, ((ex * 7 + ey * 11 + (ex ^ ey) * 5) % 11) - 5)
            if 4 <= ex <= 6 and ey == 4 and x in (4, 5, 6, 9, 10, 11):
                color = lighter(base, -13)  # small ventilation row
            # Four simple indicator slots encode the tier, even for MI's gray LV/MV/HV cases.
            if (x, y) == (6, 9):
                color = lighter(base, -35)
            if y == 6 and 6 <= x <= 9:
                color = lighter(accent, 14) if tier & (1 << (x - 6)) else lighter(base, -35)
            if rim_x and ex == 0 or rim_y and ey == 0:
                color = lighter(base, -30)
            elif rim_x and ex == 1 or rim_y and ey == 1:
                color = lighter(base, 23 if x < 8 and y < 8 else 10)
            if rim_x and rim_y and ex == ey == 2:
                color = lighter(base, -36)
            if tile == "inner_corner" and (ex, ey) in ((1, 2), (2, 1)):
                color = lighter(base, -20)
            image.putpixel((x, y), (*color, 255))
    return image


def weld(images):
    # All connected left/right borders share a column; top/bottom borders share a row.
    # Edge groups come from all tiles that can supply that connection in the 47-state lookup.
    # Source only from center, so this operation is idempotent for older texture sets.
    center = images["center"].copy()
    mean = lambda a, b: tuple((x + y + 1) // 2 for x, y in zip(a, b))
    column = [mean(center.getpixel((0, y)), center.getpixel((15, y))) for y in range(16)]
    row = [mean(center.getpixel((x, 0)), center.getpixel((x, 15))) for x in range(16)]
    corner = mean(mean(column[0], column[15]), mean(row[0], row[15]))
    column[0] = column[-1] = row[0] = row[-1] = corner
    for tile in ("horizontal", "center", "inner_corner"):
        for y, color in enumerate(column):
            images[tile].putpixel((0, y), color)
            images[tile].putpixel((15, y), color)
    for tile in ("vertical", "center", "inner_corner"):
        for x, color in enumerate(row):
            images[tile].putpixel((x, 0), color)
            images[tile].putpixel((x, 15), color)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--mi-assets", type=Path, required=True)
    args = parser.parse_args()
    for directory in sorted((ROOT / "ctm").iterdir()):
        if not directory.is_dir() or any(not (directory / f"{name}.png").is_file() for name in TILES):
            continue
        tier = directory.name.removeprefix("casing_") if directory.name.startswith("casing_") else None
        if tier in PALETTES:
            namespace, hull = PALETTES[tier]
            base, accent = palette((args.mi_assets if namespace == "mi" else ROOT) / f"{hull}.png")
            images = {tile: build_tile(tile, base, accent, TIER_NUMBER[tier]) for tile in TILES}
            print(tier, hull, base, accent)
        else:
            images = {tile: Image.open(directory / f"{tile}.png").convert("RGBA") for tile in TILES}
        before = {tile: img.tobytes() for tile, img in images.items()}
        weld(images)
        for tile, image in images.items():
            if tier in PALETTES or image.tobytes() != before[tile]:
                image.save(directory / f"{tile}.png", optimize=True)


if __name__ == "__main__":
    main()
