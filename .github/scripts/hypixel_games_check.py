#!/usr/bin/env python3
"""Compares Hypixel's games API with PlaySuggest's bundled snapshot.

The bundled snapshot (playsuggest-games.json) is the response the /play names were written
against, and playsuggest-links.properties links each /play code to the API game, or GAME/MODE,
it belongs to. This script reports what changed in the parts PlaySuggest reads: a game's or
mode's name, a game's retired flag, and games or modes that appeared or disappeared. Other
fields (id, databaseName, legacy, lastUpdated) are ignored.

Exit status: 0 nothing changed, 1 something changed (the report is written), 2 the response or
the bundled files could not be read, or the script failed in any other way.
"""

import argparse
import hashlib
import json
import sys
import traceback
import urllib.error
import urllib.request

ENDPOINT = "https://api.hypixel.net/v2/resources/games"
USER_AGENT = "PlaySuggest daily games check (GitHub Actions; unofficial, not affiliated with Hypixel)"
MAX_BYTES = 1 << 20
RESOURCES = "common/src/main/resources"
DATA = ".github/hypixel"


class InputError(Exception):
    pass


def read_properties(path):
    """Reads the plain key=value files PlaySuggest bundles; escapes are refused, not guessed."""
    entries = {}
    with open(path, encoding="utf-8") as file:
        for number, line in enumerate(file, 1):
            line = line.strip()
            if not line or line[0] in "#!":
                continue
            if "\\" in line:
                raise InputError(f"{path}:{number}: escapes are not supported here")
            key, separator, value = line.partition("=")
            if not separator:
                raise InputError(f"{path}:{number}: no '='")
            entries[key.strip()] = value.strip()
    return entries


def parse_games(text, source):
    try:
        root = json.loads(text)
    except ValueError as error:
        raise InputError(f"{source} is not JSON: {error}") from error
    if not isinstance(root, dict) or root.get("success") is not True:
        raise InputError(f"{source} is not a successful games response")
    games = root.get("games")
    if not isinstance(games, dict) or not games:
        raise InputError(f"{source} has no games object")
    result = {}
    for key, game in games.items():
        if not isinstance(game, dict):
            raise InputError(f"{source}: game {key} is not an object")
        name = game.get("name")
        retired = game.get("retired", False)
        modes = game.get("modeNames", {})
        if not isinstance(name, str) or not name.strip():
            raise InputError(f"{source}: game {key} has no name")
        if not isinstance(retired, bool):
            raise InputError(f"{source}: game {key} has a non-boolean retired flag")
        if not isinstance(modes, dict) or not all(
            isinstance(mode, str) and mode.strip() for mode in modes.values()
        ):
            raise InputError(f"{source}: game {key} has malformed modeNames")
        result[key] = {
            "name": name.strip(),
            "retired": retired,
            "modes": {mode: label.strip() for mode, label in modes.items()},
        }
    return result


def fetch(url):
    request = urllib.request.Request(
        url, headers={"User-Agent": USER_AGENT, "Accept": "application/json"}
    )
    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            body = response.read(MAX_BYTES + 1)
    except (urllib.error.URLError, OSError) as error:
        raise InputError(f"cannot read {url}: {error}") from error
    if len(body) > MAX_BYTES:
        raise InputError(f"{url} answered more than {MAX_BYTES} bytes")
    return body.decode("utf-8")


def link_problems(codes, links, baseline):
    """Codes without a link, links without a code, and links to a game or mode the snapshot lacks."""
    problems = []
    for code in sorted(codes.keys() - links.keys()):
        problems.append(f"`{code}` has no line in playsuggest-links.properties")
    for code in sorted(links.keys() - codes.keys()):
        problems.append(f"`{code}` is linked but is not a bundled code")
    for code, link in sorted(links.items()):
        game_key, _, mode_key = link.partition("/")
        game = baseline.get(game_key)
        if game is None:
            problems.append(f"`{code}` links to {game_key}, which the bundled snapshot lacks")
        elif mode_key and mode_key not in game["modes"]:
            problems.append(f"`{code}` links to {link}, which the bundled snapshot lacks")
    return problems


def compare(baseline, live, links, codes):
    """Returns (changes that touch a bundled code, other changes), each a list of Markdown lines."""
    linked_codes = {}
    for code, link in links.items():
        linked_codes.setdefault(link, []).append(code)

    def affected(game_key, mode_key=None):
        keys = [f"{game_key}/{mode_key}"] if mode_key else [
            link for link in linked_codes if link == game_key or link.startswith(game_key + "/")
        ]
        found = sorted(code for key in keys for code in linked_codes.get(key, []))
        return ", ".join(f"`{code}` ({codes.get(code, '?')})" for code in found)

    touching, other = [], []

    def report(line, game_key, mode_key=None):
        codes_hit = affected(game_key, mode_key)
        if codes_hit:
            touching.append(f"- {line}. Codes: {codes_hit}")
        else:
            other.append(f"- {line}")

    for key in sorted(baseline.keys() | live.keys()):
        before, after = baseline.get(key), live.get(key)
        if after is None:
            report(f"Game {key} ({before['name']}) is no longer in the API", key)
            continue
        if before is None:
            other.append(f"- New game {key}: \"{after['name']}\"")
            continue
        if before["name"] != after["name"]:
            report(f"Game {key} renamed \"{before['name']}\" -> \"{after['name']}\"", key)
        if before["retired"] != after["retired"]:
            state = "retired" if after["retired"] else "no longer retired"
            report(f"Game {key} ({after['name']}) is now {state}", key)
        for mode in sorted(before["modes"].keys() | after["modes"].keys()):
            old, new = before["modes"].get(mode), after["modes"].get(mode)
            if old == new:
                continue
            if new is None:
                report(f"Mode {key}/{mode} (\"{old}\") is no longer in the API", key, mode)
            elif old is None:
                other.append(f"- New mode {key}/{mode}: \"{new}\"")
            else:
                report(f"Mode {key}/{mode} renamed \"{old}\" -> \"{new}\"", key, mode)
    return touching, other


def render(touching, other, problems):
    sections = []
    if touching:
        sections.append(
            "### Changes that touch a bundled /play code\n\n"
            "Players see none of these until the bundled names change: update "
            "playsuggest-codes.properties, the links and the snapshot for the next release.\n\n"
            + "\n".join(touching)
        )
    if other:
        sections.append(
            "### Other changes\n\n"
            "No bundled code is linked to these. A new game or mode may have a /play code worth "
            "adding by hand (the API does not list /play codes).\n\n"
            + "\n".join(other)
        )
    if problems:
        sections.append("### Bundled data problems\n\n" + "\n".join(f"- {line}" for line in problems))
    body = "\n\n".join(sections)
    fingerprint = hashlib.sha256(body.encode("utf-8")).hexdigest()[:16]
    return (
        "Hypixel's games API (`/v2/resources/games`) differs from PlaySuggest's bundled "
        f"snapshot (`{DATA}/playsuggest-games.json`).\n\n{body}\n\n"
        f"<!-- hypixel-games-fingerprint: {fingerprint} -->\n"
    ), fingerprint


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--live", help="read the live response from this file instead of the API")
    parser.add_argument("--offline", action="store_true", help="check only the bundled files")
    parser.add_argument("--url", default=ENDPOINT)
    parser.add_argument("--games", default=f"{DATA}/playsuggest-games.json")
    parser.add_argument("--links", default=f"{DATA}/playsuggest-links.properties")
    parser.add_argument("--codes", default=f"{RESOURCES}/playsuggest-codes.properties")
    parser.add_argument("--report", help="write the Markdown report here when something changed")
    parser.add_argument("--github-output", help="append changed=... and fingerprint=... here")
    args = parser.parse_args(argv)
    # Python exits with 1 on an uncaught exception, which the workflow would read as "changed".
    try:
        return run(args)
    except (InputError, OSError) as error:
        print(f"error: {error}", file=sys.stderr)
        return 2
    except Exception:
        print("error: the check failed unexpectedly", file=sys.stderr)
        traceback.print_exc()
        return 2


def run(args):
    with open(args.games, encoding="utf-8") as file:
        baseline = parse_games(file.read(), args.games)
    links = read_properties(args.links)
    codes = read_properties(args.codes)
    problems = link_problems(codes, links, baseline)
    if args.offline:
        for line in problems:
            print(line, file=sys.stderr)
        return 2 if problems else 0
    if args.live:
        with open(args.live, encoding="utf-8") as file:
            text = file.read()
    else:
        text = fetch(args.url)
    live = parse_games(text, args.live or args.url)

    touching, other = compare(baseline, live, links, codes)
    changed = bool(touching or other or problems)
    fingerprint = ""
    if changed:
        report, fingerprint = render(touching, other, problems)
        if args.report:
            with open(args.report, "w", encoding="utf-8") as file:
                file.write(report)
        print(report)
    else:
        print("No change in the games, modes, names or retired flags PlaySuggest reads.")
    if args.github_output:
        with open(args.github_output, "a", encoding="utf-8") as file:
            file.write(f"changed={'true' if changed else 'false'}\nfingerprint={fingerprint}\n")
    return 1 if changed else 0


if __name__ == "__main__":
    sys.exit(main())
