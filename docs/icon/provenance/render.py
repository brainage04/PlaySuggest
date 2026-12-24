#!/usr/bin/env python3
"""PlaySuggest icon: Minecraft's name tag, as big as the written book, centred on top of it.

A native 32x32 grid of two 26.3 item textures, both doubled, enlarged with NEAREST.

    python3 render.py <minecraft 26.3 client jar>

Writes docs/icon/icon.png (512x512) and docs/icon/icon-128.png (128x128). The textures are read from the jar,
because Minecraft's files are not kept in this repo.
"""

from pathlib import Path
import sys
import zipfile

from iconkit import canvas, expand, load, over, write_png

GRID = 32
MASTER = 512
IN_JAR = 128
OUTLINE = (43, 17, 8, 255)


def texture(jar, name):
    return expand(load(jar.read(f"assets/minecraft/textures/item/{name}.png")), GRID)


def drawn(img):
    """Left, top, right and bottom of the pixels that are not transparent."""
    points = [(x, y) for y in range(img.h) for x in range(img.w) if img.get(x, y)[3]]
    return (
        min(x for x, _ in points),
        min(y for _, y in points),
        max(x for x, _ in points) + 1,
        max(y for _, y in points) + 1,
    )


def centred(img, on):
    a, b = drawn(img), drawn(on)
    return round((b[0] + b[2] - a[0] - a[2]) / 2), round((b[1] + b[3] - a[1] - a[3]) / 2)


def outline(icon, img, left, top):
    """One dark grid pixel around img, so the tag stands out from the book."""
    for y in range(img.h):
        for x in range(img.w):
            if not img.get(x, y)[3]:
                continue
            for dy in (-1, 0, 1):
                for dx in (-1, 0, 1):
                    column, row = left + x + dx, top + y + dy
                    if 0 <= column < GRID and 0 <= row < GRID:
                        icon.set(column, row, OUTLINE)


if len(sys.argv) != 2:
    sys.exit("usage: render.py <minecraft 26.3 client jar>")
with zipfile.ZipFile(sys.argv[1]) as client_jar:
    book = texture(client_jar, "written_book")
    tag = texture(client_jar, "name_tag")
icon = canvas(GRID)
over(icon, book)
position = centred(tag, book)
outline(icon, tag, *position)
over(icon, tag, position)
output = Path(__file__).resolve().parent.parent
write_png(output / "icon.png", expand(icon, MASTER))
write_png(output / "icon-128.png", expand(icon, IN_JAR))
