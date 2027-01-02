# PlaySuggest

PlaySuggest is a client-only Fabric and NeoForge mod for Minecraft 26.4.1, with a separate Forge edition for Minecraft 1.8.9, that adds `/play` queue suggestions on allowed servers. On an allowed server, type `/play ` in chat and press Tab to see queue codes, and on 26.4.1 each added suggestion has its human-readable game name as the vanilla suggestion tooltip, for example `bedwars_eight_one` is Bed Wars Solo and `/play bri` finds `duels_bridge_duel` (The Bridge Duel). Nothing is needed on the server for any edition, and the 1.8.9 chat completion list has no tooltips, so the candidate list printed in chat shows the name beside each code it adds.

## Features

- **Queue codes**: suggests 178 bundled `/play` codes, with human names as tooltips on 26.4.1, after `/play ` on an allowed server
- **Flexible matching**: matches case-insensitively on both prefixes and substrings of the code or the human name
- **Chat only**: only augments chat completion results, registers only its own config command, never edits the server's command tree or outgoing commands and leaves other commands' suggestions alone
- **Server suggestions kept**: keeps the server's suggestions and their tooltips, including when the server already suggests a bundled code, does not duplicate existing suggestions and waits for the server's async completions before showing the merged result
- **Allowlist**: single-player and every server address that is not on the `servers` allowlist stay unaffected
- **Own codes and names**: `queues` in the config adds codes or overrides bundled names without replacing the rest of the list
- **Forge 1.8.9 edition**: adds its codes to the server's tab-complete answer before vanilla shows or cycles it, so the server's answer is still required as in vanilla

## Requirements

- Minecraft 26.4.1
- Java 25+
- [Fabric Loader](https://fabricmc.net/use/) 0.20.0+ with [Fabric API](https://modrinth.com/mod/fabric-api) ([download the latest release](https://modrinth.com/mod/fabric-api/versions)), or [NeoForge](https://neoforged.net/) 26.4.0.0-beta+

## Commands

- `Tab` - shows queue suggestions after `/play ` on an allowed server, and Tab or a click on a suggestion uses Minecraft's normal completion behavior
- `/playsuggest config [status]` - shows every setting, and `servers` and `queues` also take `status`
- `/playsuggest config servers add | remove <host>` - changes the servers with suggestions
- `/playsuggest config queues set <code> <name>` - adds a queue or renames a bundled one
- `/playsuggest config queues remove <code>` - removes your queue or name
- `/playsuggest config reload` - reads the config file again

## Config

Settings are stored in `config/playsuggest.json`, which is created on first start on every edition and read again when you join a server. The commands work on Minecraft 26.4.1. On 1.8.9, edit the file.

- `servers` - the servers with suggestions, `hypixel.net` and `*.hypixel.net` by default, where `*.` matches subdomains only, ports are ignored and an empty list turns the mod off
- `queues` - your own codes and names, such as `{"custom_queue": "My Custom Queue"}`, where a code uses lowercase letters, digits and underscores, a bundled code gets your name, and an invalid entry is skipped
- A file that cannot be read or has an unknown key stays untouched, and the current settings stay, or the defaults at startup

## Compatibility

- The Forge 1.8.9 edition needs Forge 1.8.9-11.15.1.2318 and Java 8, and its jar is `playsuggest-1.8.9-1.0.0.jar`
- Seasonal, rotating or retired modes may be unavailable, so a suggestion is not a promise that a queue currently works
- The code list and names are bundled, the mod makes no network requests, and a queue Hypixel renames or retires changes in the suggestions only with a new version of the mod
- PlaySuggest is an unofficial mod and is not affiliated with or endorsed by Hypixel
- `/lobby ` and `/l ` additions are omitted because the supplied source documents only `/l housing`, and server-provided lobby suggestions stay untouched
- Only the first argument after the literal `/play ` in the chat screen is augmented, and completing text before the cursor preserves the text after it

## Documentation

- [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md)
- [Releases](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/RELEASE.md)
- [Modrinth publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/MODRINTH.md)
- [CurseForge publishing](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/CURSEFORGE.md)
- [Bundled codes](docs/CODES.md) - where the 178 codes and their names come from
- [Development](docs/DEVELOPMENT.md) - the Forge 1.8.9 build, NeoForge client checks and the daily Hypixel games check
- [Icon](docs/icon/README.md) - the mod icon and how to regenerate it
