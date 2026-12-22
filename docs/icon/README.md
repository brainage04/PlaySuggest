# PlaySuggest icon

A red written book with a name tag in front of it. The book represents the list of queues and the name tag represents the names the mod adds.

## Files

| File | Size | Mode | Bytes | sha256 |
|---|---|---|---|---|
| `icon.png` (master) | 512x512 | 8-bit RGBA, non-interlaced | 5102 | `998c62f5cd00f1e42a54d17382652810407e2cdef884fae7630194274eec4e44` |
| `icon-128.png` (in-jar) | 128x128 | 8-bit RGBA, non-interlaced | 722 | `ec64f1d27a923ae85e15803002872cd2547f9f2e12ea18076a7f2c9e304e5026` |

The in-jar copy is the same native grid enlarged 4x with NEAREST, so it introduces no pixel
value that is not in the master and needs no resampling.

## How it was made

Pixel art on a 32x32 grid, enlarged 16x without smoothing to the 512 px master and 4x to the 128 px copy. The book is Minecraft's `item/written_book` texture doubled in size, and the tag is `item/name_tag` at its own size at (17,15), clipped by the canvas.

Mojang owns those textures. Their files are not in this repo, so the script reads them from a Minecraft 26.3 client JAR.

## How to regenerate

```sh
cd docs/icon/provenance
python3 render.py <path to the client JAR>
```

`pixel/b.png` is the master and `pixel/b-128.png` the in-jar copy. Both must match the hashes above. Copy the first over `icon.png` and the second over `icon-128.png` and the three resource copies.

## Where it is declared

- `fabric/src/main/resources/fabric.mod.json`: `"icon": "assets/playsuggest/icon.png"`
- `fabric/src/gametest/resources/fabric.mod.json`: the same entry for the test mod
- `neoforge/src/main/resources/META-INF/neoforge.mods.toml`: `iconFile="assets/playsuggest/icon.png"`
- `legacy/src/main/resources/mcmod.info`: `"logoFile": "assets/playsuggest/icon.png"`
