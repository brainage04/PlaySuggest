# PlaySuggest icon

A red written book with a name tag of the same size lying on top of it. The book represents the list of queues and the name tag represents the names the mod adds.

## Files

| File | Size | Mode | Bytes | sha256 |
|---|---|---|---|---|
| `icon.png` (master) | 512x512 | 8-bit RGBA, non-interlaced | 5564 | `02baef3edfb3b1fa5bfa7182601be67025e278133c2169a13f46bc7f2d363a2f` |
| `icon-128.png` (in-jar) | 128x128 | 8-bit RGBA, non-interlaced | 767 | `66f78fe271fdfcd50bf39e37dce1e48f5454736c622ef4c56b1af2a741a0f280` |

The in-jar copy is the same native grid enlarged 4x with NEAREST, so it introduces no pixel
value that is not in the master and needs no resampling.

## How it was made

Pixel art on a 32x32 grid, enlarged 16x without smoothing to the 512 px master and 4x to the 128 px copy. The book is Minecraft's `item/written_book` texture and the tag its `item/name_tag`, both doubled in size. The tag is centred on the book with a dark outline of one grid pixel.

Mojang owns those textures. Their files are not in this repo, so the script reads them from a Minecraft 26.3 client JAR:

| File | sha256 |
|---|---|
| The client JAR | `4508d006323f24fa02876310c192d739af56516eb259000ac50f0909a68c9a2d` |
| `item/written_book.png` | `8de9612f80a0a0727a6167453087f66d4bec700b0e4c03d6b6b1817034c935ba` |
| `item/name_tag.png` | `27d4af791458a11eb1777e2f77273659769fc3c26c200790f437e0424afee2b7` |

## How to regenerate

```sh
cd docs/icon/provenance
python3 render.py <path to the client JAR>
```

This writes both files, which must match the hashes above. Copy `icon-128.png` over the three resource copies.

## Where it is declared

- `fabric/src/main/resources/fabric.mod.json`: `"icon": "assets/playsuggest/icon.png"`
- `fabric/src/gametest/resources/fabric.mod.json`: the same entry for the test mod
- `neoforge/src/main/resources/META-INF/neoforge.mods.toml`: `iconFile="assets/playsuggest/icon.png"`
- `legacy/src/main/resources/mcmod.info`: `"logoFile": "assets/playsuggest/icon.png"`
