#!/usr/bin/env python3
"""PlaySuggest - icon candidates.

Native 32x32 composition on vanilla Minecraft 26.3 client textures, enlarged 16x with
NEAREST to the shipped 512x512 master (owner icon rule of 2026-10-02: square, a power of
two, 512 or 1024 px). The 128 px in-jar copy is the same native grid enlarged 4x, so it
holds no pixel value that is not in the master and needs no resampling.

Construction rules: only integer NEAREST scaling, source-over alpha
compositing and vanilla 16x16 item sprites. Transparent background, no plate, no frame,
no stroke, no text, no antialiasing.

    python3 render.py <minecraft 26.3 client jar>

The textures are read from the jar, because Minecraft's files are not kept in this repo.

Writes pixel/{a,b,c}.png (512 px masters), pixel/{a,b,c}-128.png (in-jar copies),
pixel/{a,b,c}-preview.png (4x of the master), pixel/manifest.json and SHEET.png.

a  "queue board"  - vanilla oak_sign doubled, with the vanilla name_tag at native size in front
                    at its lower right: a board of queues that carry names.
b  "named list"   - vanilla written_book doubled with the vanilla name_tag at native size in front
                    at its lower right: the written list of named queues.
c  "play book"    - vanilla knowledge_book doubled with the vanilla name_tag at native size
                    in front at its lower right: the green book that means "go play", named.
"""
from pathlib import Path
import hashlib
import json
import sys
import zipfile

sys.path.insert(0, str(Path(__file__).resolve().parent))
from iconkit import canvas, load, over, rect, expand, scale, write_png  # noqa: E402

ROOT = Path(__file__).resolve().parent
if len(sys.argv) != 2:
    sys.exit("usage: render.py <minecraft 26.3 client jar>")
JAR_PATH = Path(sys.argv[1])
TEXTURES = ("knowledge_book", "name_tag", "oak_sign", "written_book")
OUT = ROOT / "pixel"
OUT.mkdir(exist_ok=True)
SHIP = 512
JAR = 128
PREVIEW = 4
entries = []


def texture_bytes(name):
    with zipfile.ZipFile(JAR_PATH) as jar:
        return jar.read("assets/minecraft/textures/item/" + name + ".png")


def tex(name):
    return load(texture_bytes(name))


def compose(slug, board, label):
    """32x32 native: `board` doubled to the whole canvas, `label` at native size in front."""
    im = canvas(32)
    over(im, scale(tex(board), 2))
    over(im, scale(tex(label), 1), (17, 15))
    assert im.w == im.h == 32
    master = expand(im, SHIP)
    write_png(OUT / (slug + ".png"), master)
    write_png(OUT / (slug + "-preview.png"), scale(master, PREVIEW))
    write_png(OUT / (slug + "-128.png"), expand(im, JAR))
    entries.append(dict(
        slug=slug,
        native="32x32",
        master="%dx%d" % (master.w, master.h),
        in_jar="%dx%d" % (JAR, JAR),
        enlargement="%dx NEAREST" % (SHIP // im.w),
        sha256=hashlib.sha256((OUT / (slug + ".png")).read_bytes()).hexdigest(),
        bytes=(OUT / (slug + ".png")).stat().st_size,
        in_jar_sha256=hashlib.sha256((OUT / (slug + "-128.png")).read_bytes()).hexdigest(),
        in_jar_bytes=(OUT / (slug + "-128.png")).stat().st_size,
        sprites=[board + ".png doubled 2x at (0,0)", label + ".png at 1x at (17,15)"],
        note=entries_note[slug],
    ))
    return im


entries_note = {
    "a": "oak_sign doubled to 32x32 as the background; name_tag at 16x16 in "
         "front at its lower right, over the sign's post. A queue board whose entries have "
         "names.",
    "b": "written_book doubled to 32x32 as the background; name_tag at 16x16 in front "
         "at its lower right. The written list of named queues.",
    "c": "knowledge_book doubled to 32x32 as the background; name_tag at 16x16 in "
         "front at its lower right. The green 'go play' book, named.",
}

im_a = compose("a", "oak_sign", "name_tag")
im_b = compose("b", "written_book", "name_tag")
im_c = compose("c", "knowledge_book", "name_tag")

# ------------------------------------------------------------------ review sheet
# Three columns (a, b, c), each: 256 px on dark, 128 px on light, 128 px on dark,
# 32 px on light, 32 px on dark.
PAD = 16
COL = 256
LIGHT = (198, 198, 198, 255)
DARK = (48, 48, 48, 255)
tiles = []
for im in (im_a, im_b, im_c):
    column = [
        (expand(im, 256), DARK),
        (expand(im, 128), LIGHT),
        (expand(im, 128), DARK),
        (expand(im, 32), LIGHT),
        (expand(im, 32), DARK),
    ]
    tiles.append(column)
height = PAD + 256 + PAD + 128 + PAD + 128 + PAD + 32 + PAD + 32 + PAD
width = PAD + len(tiles) * (COL + PAD)
sheet = canvas(width, height)
rect(sheet, 0, 0, width, height, (32, 32, 32, 255))
x = PAD
for column in tiles:
    y = PAD
    for image, background in column:
        rect(sheet, x, y, x + image.w, y + image.h, background)
        over(sheet, image, (x, y))
        y += image.h + PAD
    x += COL + PAD
write_png(ROOT / "SHEET.png", sheet)

# checks the brief asks for: in-jar 128 and 32 on light and dark
checks = canvas(PAD + 2 * (128 + PAD) + PAD, PAD + 128 + PAD + 32 + PAD)
rect(checks, 0, 0, checks.w, checks.h, (32, 32, 32, 255))
x = PAD
for background in (LIGHT, DARK):
    rect(checks, x, PAD, x + 128, PAD + 128, background)
    over(checks, expand(im_a, 128), (x, PAD))
    rect(checks, x, PAD * 2 + 128, x + 32, PAD * 2 + 160, background)
    over(checks, expand(im_a, 32), (x, PAD * 2 + 128))
    x += 128 + PAD
write_png(ROOT / "CHECKS-a-128-32.png", checks)

manifest = dict(
    mod="playsuggest",
    created="2026-10-30",
    canvas="32x32 native, 16x NEAREST to the 512 px master, 4x NEAREST to the 128 px in-jar copy",
    backgrounds="transparent",
    source_jar_sha256=hashlib.sha256(JAR_PATH.read_bytes()).hexdigest(),
    source_textures={
        name + ".png": hashlib.sha256(texture_bytes(name)).hexdigest() for name in TEXTURES
    },
    candidates=entries,
)
(OUT / "manifest.json").write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
print(json.dumps(manifest, indent=2))
