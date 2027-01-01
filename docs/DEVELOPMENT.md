# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

PlaySuggest has two Gradle builds:

| Build | Directory | Targets |
|---|---|---|
| multiloader | repository root | Fabric 26.3 and NeoForge 26.3 (`common`, `fabric`, `neoforge`) |
| Forge legacy | `legacy/` | Forge 1.8.9, Java 8 |

The two builds are separate because Essential Loom (Forge 1.8.9) and Architectury Loom (26.3) cannot share one Gradle plugin classpath, and the game needs different Java toolchains. `legacy/` is not included by the root `settings.gradle`, so the root build never enters it.

## 26.3 multiloader

- `:fabric:runProductionClientGameTest` runs the packaged mod in a real client with an offline local dedicated server: `/play bri` shows `duels_bridge_duel`, its name is the tooltip, the server's own suggestion is kept, the command tree is unchanged, and the server receives exactly `play bri`
- `:neoforge:build` compiles the NeoForge module and its mixin metadata
- `:fabric:pitest` mutates `PlaySuggestSettings` (the server allowlist and the config file) against `PlaySuggestSettingsTest` and writes a report to `fabric/build/reports/pitest/`. It is not part of `check` and fails nothing

A recorded client GameTest films `PlaySuggestShowcase` (in `fabric/src/recording`) and skips the checks. A plain run does the opposite. The film's local server stands in for Hypixel: it accepts every `/play` code and suggests none. It is a copy of Hypixel's Bed Wars lobby, as in the store pictures. The map belongs to Hypixel and is not in this repo, so `GALLERY_LOBBY` has to name a folder with its `region`, `entities` and `poi` files and `lobby.json`, which lists the NPCs and texts.

### NeoForge client checks

NeoForge 26.3 has no client GameTest framework, so a development-only subscriber in the gametest source set (never part of a release jar, inert unless `playsuggest.clientChecks` is set, which only `:neoforge:runClientChecks` does) drives the NeoForge client instead. It checks mod loading through FML and that the configuration is written to the FML config directory, adds a `play.` entry to it, asserts that the mixin is present in `CommandSuggestions` (which also proves `neoforge.mods.toml` declared it), and then drives the real completion path: it creates an integrated world with a registered `/play` command, opens a `ChatScreen`, sets the connection's server address to `mc.hypixel.net` for the allowlist gate, calls `CommandSuggestions#updateCommandInfo` and requires the merged suggestions to contain a catalogue code, the server's own suggestion and the added entry, which only a reload at login can bring in. A missing mixin config, a disabled hook or a missing login listener therefore fails the run. The catalogue size and the default allowlist are unit tests (`PlayCatalogueTest`, `ServerAllowlistTest`).

```sh
env -u WAYLAND_DISPLAY SDL_VIDEO_DRIVER=x11 xvfb-run -a ./gradlew :neoforge:runClientChecks
```

The task stops the client after the checks and fails unless `neoforge/build/run/clientChecks/result.txt` starts with `PASS`. It times out after ten minutes, because the check creates a world. A plain `xvfb-run -a` is enough. No `-screen` argument is needed. Xvfb offers no alpha-capable GLX visual, so the client logs "Failed to create window for OpenGL context: Couldn't find matching GLX visual" and falls back to its Vulkan backend (llvmpipe, or the NVIDIA driver where there is one), which is what runs the checks. That message is expected and not a failure. Unset `WAYLAND_DISPLAY` so SDL uses X11. A real desktop display also works: export `DISPLAY` and `XAUTHORITY` from your session. If that display cannot create a GLX context (`X_GLXCreateContext BadValue`), use `xvfb-run` instead. The run opens one client window for a few seconds. The task also disables DevAuth (it would otherwise wait for a browser login) and the early loading window.

## Forge 1.8.9

Run these from `legacy/`. Java 8 is supplied by the toolchain (Gradle downloads it if the host has none), so the build JDK can be the host's current one. The build uses Gradle 9.3.1, Essential Loom 1.15.50, MCP stable `22-1.8.9` and Forge `1.8.9-11.15.1.2318-1.8.9`.

```sh
./gradlew build
ALSOFT_DRIVERS=null xvfb-run -a ./gradlew build runClientChecks
```

- `build` compiles the mod, runs the JUnit tests for the Java 8 logic and produces the remapped jar in `legacy/build/libs`. `MixinRefmapTest` reads the generated refmap and fails unless the mixins' two method selectors and the chat input accessor map to their production (srg) names, because the development client resolves MCP names without a refmap and so cannot notice a broken one
- `runClientChecks` loads a separate test-only Forge mod in a real 1.8.9 client (through `--mods`. It is never part of the release jar) and checks the real mixin: a GuiChat, and a subclass of it as chat mods use, with a stubbed server address and a stubbed tab-completion answer gain `duels_bridge_duel`, keep the server's entry, print the added name in the candidate list, leave singleplayer and unrelated commands untouched, and the added names are never appended to a later unrelated chat line. The configuration file is found too. Results are written to `build/client-checks/result.txt`. A missing or failing result fails the task, which times out after five minutes
- Headless runs need `Xvfb` and the `xrandr` command (`x11-xserver-utils` on Ubuntu). Use the outer `xvfb-run`. Essential Loom's own Xvfb wrapper is turned off because it drops the Java classpath
- The build compiles `PlayCatalogue`, `PlayCode` and `PlaySuggestSettings` from `common/src/main/java` and copies `playsuggest-codes.properties` from `common/src/main/resources`, so all editions share one queue list, search and config file. Those three classes stay Java 8 code
- Essential Loom 1.15.50 passes the Mixin annotation processor no mappings for Forge 1.8.9, so member selectors cannot be remapped and no refmap is written. The build inverts the `mappings-srg-named.srg` that Loom generates into `build/playsuggest/mcp-to-srg.srg`, passes it as `-AreobfSrgFile` together with `-AoutRefMapFile`, and the processor then writes the production refmap that Loom remaps for development runs. The mixin therefore uses MCP selectors and reads the chat input field through the accessor `GuiChatAccessor`, because `@Shadow` fields are not remapped by this processor

## Bundled codes and the games snapshot

`common/src/main/resources/playsuggest-codes.properties` (code and name) is shared by all editions. The 1.8.9 build copies it. `.github/hypixel/` holds what the daily check compares against and the mod never reads: `playsuggest-links.properties` (code to the API game, or `GAME/MODE`, it belongs to) and `playsuggest-games.json` (the `/v2/resources/games` response the names were written against, from 24 Dec 2026). When you add a code, add its link line. The check's offline step fails for a missing or dangling link. When the `hypixel-games` issue reports a change, fix the affected names, then replace the JSON with the new response.

## CI

- `.github/workflows/build.yml` calls the conventions' reusable build and client GameTest workflows, pinned to the conventions release the build uses. The client GameTest workflow runs `:fabric:runProductionClientGameTest`
- `.github/workflows/legacy-189.yml` builds `legacy/` and runs its client checks on Ubuntu with Java 21 and `x11-xserver-utils`, the same setup ToggleSprint uses
- `.github/workflows/hypixel-games.yml` runs `.github/scripts/hypixel_games_check.py` once a day (21:17 UTC) and on demand. It compares the live `/v2/resources/games` response with `.github/hypixel/playsuggest-games.json` in the fields PlaySuggest's names depend on (game and mode names, retired flags, games and modes that appear or disappear) and opens one issue labelled `hypixel-games`, or comments on the open one, naming the bundled codes each change touches. A change the open issue already reports is not reported again. A response it cannot read, or a failure of the script itself, is tried three times, a minute apart, then fails the run. So does an exit 1 without a written report. On a push or PR that touches the script or the bundled data it runs the script's tests and checks that every code links to a game and mode of the snapshot. Locally: `python3 -m unittest discover -s .github/scripts -p 'test_*.py'` and `python3 .github/scripts/hypixel_games_check.py` (exit 0 unchanged, 1 changed, 2 unreadable or failed)
