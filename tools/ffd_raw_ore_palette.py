#!/usr/bin/env python3
"""Recolor FFD's built-in raw-ore textures using a ContentTweaker palette.

Example (Pillow is required):
  python tools/ffd_raw_ore_palette.py --script path/to/rawOre.zs \
      --ffd-jar path/to/farmers-future-delight.jar \
      --output config/ffd-osv-migration/resources

Add --check to verify existing files without modifying them. The output is a
ResourceLoader/loadmyresources directory, not a modified FFD jar.
"""

import argparse
import io
import json
import re
import sys
import zipfile
from pathlib import Path

from PIL import Image


# Only these FFD materials are affected. Aluminium is FFD's spelling of the
# script's Aluminum; the other three are registered by FFD's custom JSON API.
BUILTINS = {
    "Cinnabar": "cinnabar", "Lead": "lead", "Nickel": "nickel",
    "Silver": "silver", "Tin": "tin", "Aluminum": "aluminium",
    "Uranium": "uranium", "Osmium": "osmium", "Thorium": "thorium",
    "Boron": "boron", "Lithium": "lithium", "Magnesium": "magnesium",
    "Iridium": "iridium", "Mithril": "mithril", "Irradium": "irradium",
}
CUSTOM = {
    "AstralStarmetal": "astral_starmetal",
    "Zracohlium": "zracohlium",
    "Gravitonium": "gravitonium",
}
LINE = re.compile(
    r'^\s*(?:rawOreregister|rawregister)\(\s*"([^"]+)"\s*,\s*0x([0-9a-fA-F]{6})\s*\)'
)


def palette_from_script(path):
    result = {}
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        match = LINE.match(line)
        if not match:
            continue
        name, color = match.groups()
        if name in result:
            raise ValueError("Duplicate raw-ore definition: " + name)
        result[name] = int(color, 16)
    expected = set(BUILTINS) | set(CUSTOM)
    if set(result) != expected:
        raise ValueError("rawOre.zs material set changed: missing={}, additional={}".format(
            sorted(expected - set(result)), sorted(set(result) - expected)))
    return result


def verify_custom_colors(palette, config_dir):
    for source_name, material in CUSTOM.items():
        path = config_dir / (material + ".json")
        definition = json.loads(path.read_text(encoding="utf-8-sig"))
        if definition.get("material") != material:
            raise ValueError("Wrong material in " + str(path))
        if definition.get("color", "").lower() != "#{:06x}".format(palette[source_name]):
            raise ValueError("Custom raw-ore color differs from rawOre.zs: " + str(path))


def recolor(image, color):
    image = image.convert("RGBA")
    red, green, blue = (color >> 16) & 255, (color >> 8) & 255, color & 255
    # Preserve FFD's original shape, per-pixel shading and alpha while removing
    # its baked-in hue. Brightness multiplies exactly the requested RGB tint.
    pixels = bytearray()
    source = image.tobytes()
    for offset in range(0, len(source), 4):
        r, g, b, alpha = source[offset:offset + 4]
        shade = max(r, g, b)
        pixels.extend((shade * red // 255, shade * green // 255,
                       shade * blue // 255, alpha))
    return Image.frombytes("RGBA", image.size, bytes(pixels))


def texture_paths(material):
    root = "farmers_future_delight/textures/"
    return (root + "item/raw_" + material + ".png",
            root + "block/raw_" + material + "_block.png")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--script", type=Path, required=True)
    parser.add_argument("--ffd-jar", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--check", action="store_true")
    args = parser.parse_args()

    palette = palette_from_script(args.script)
    project = Path(__file__).resolve().parent.parent
    verify_custom_colors(palette, project / "config/ffd-osv-migration/custom_raw_ores")
    count = 0
    with zipfile.ZipFile(args.ffd_jar) as jar:
        for source_name, material in BUILTINS.items():
            for relative in texture_paths(material):
                source = Image.open(io.BytesIO(jar.read("assets/" + relative)))
                expected = recolor(source, palette[source_name])
                destination = args.output / relative
                if args.check:
                    actual = Image.open(destination).convert("RGBA")
                    if actual.size != expected.size or actual.tobytes() != expected.tobytes():
                        raise ValueError("Texture does not match palette: " + str(destination))
                else:
                    destination.parent.mkdir(parents=True, exist_ok=True)
                    expected.save(destination, format="PNG", optimize=False)
                count += 1
    print("{} {} textures for {} built-in materials; verified {} custom colors.".format(
        "Verified" if args.check else "Generated", count, len(BUILTINS), len(CUSTOM)))


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, KeyError, zipfile.BadZipFile) as error:
        print("FFD raw-ore palette: {}".format(error), file=sys.stderr)
        sys.exit(1)
