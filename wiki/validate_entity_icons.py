#!/usr/bin/env python3
"""Fail closed unless the development client produced a complete set of sprites."""
import argparse
from pathlib import Path
import re

from PIL import Image

from build_catalog import ROOT, JAVA, enum_constants, read

SIZE = 512
MARGIN = 12
FRAME_FILL = 0.84


def validate(directory: Path) -> None:
    source = enum_constants(read(JAVA / "dungeon/RoomMob.java"))
    mobs = re.findall(r"(?m)^\s*([A-Z][A-Z0-9_]+)\s*\(", source)
    if not mobs:
        raise ValueError("No RoomMob variants found")
    expected = {name.lower() for name in mobs} | {"jammed_chest"}
    if int((directory / "complete.txt").read_text().strip()) != len(expected):
        raise ValueError("Client completion count does not match the registry")
    icons = directory / "entity-icons"
    actual = {p.stem for p in icons.glob("*.png")}
    if actual != expected:
        raise ValueError(f"Missing sprites: {sorted(expected - actual)}; unexpected: {sorted(actual - expected)}")
    for name in sorted(expected):
        with Image.open(icons / f"{name}.png") as image:
            image.load()
            if image.format != "PNG" or image.size != (SIZE, SIZE) or image.mode != "RGBA":
                raise ValueError(f"{name}: expected {SIZE}x{SIZE} RGBA PNG")
            alpha = image.getchannel("A")
            bounds = alpha.getbbox()
            if bounds is None or alpha.getextrema()[1] < 128:
                raise ValueError(f"{name}: no visible sprite")
            left, top, right, bottom = bounds
            if left < MARGIN or top < MARGIN or right > SIZE - MARGIN or bottom > SIZE - MARGIN:
                raise ValueError(f"{name}: clipped sprite at {bounds}")
            # Long edge fills the frame; preserve Small Spider at half size.
            target = SIZE * FRAME_FILL / (2 if name == "spider_small" else 1)
            longest = max(right - left, bottom - top)
            if abs(longest - target) > 10:
                raise ValueError(f"{name}: unexpected frame coverage {longest}px, target {target:.1f}px")
            if abs((left + right) / 2 - SIZE / 2) > 5 or abs((top + bottom) / 2 - SIZE / 2) > 5:
                raise ValueError(f"{name}: silhouette is not centered: {bounds}")
            print(f"{name}: {image.size}, content bounds {bounds}")
    # Two variants must not silently collapse into the same visual.
    if {"skeleton_archer", "skeleton_melee"} <= expected:
        with Image.open(icons / "skeleton_archer.png") as archer, Image.open(icons / "skeleton_melee.png") as melee:
            if archer.tobytes() == melee.tobytes():
                raise ValueError("Skeleton variants unexpectedly have identical pixels")
    if {"spider", "spider_small"} <= expected:
        with Image.open(icons / "spider.png") as spider, Image.open(icons / "spider_small.png") as small:
            full = spider.getchannel("A").getbbox()
            reduced = small.getchannel("A").getbbox()
            if (reduced[2] - reduced[0]) >= (full[2] - full[0]) * 0.75:
                raise ValueError("Small Spider does not appear smaller than Spider")
    print(f"Validated {len(expected)} rendered entity sprites.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("directory", type=Path, help="Client wiki-export directory")
    validate(parser.parse_args().directory)
