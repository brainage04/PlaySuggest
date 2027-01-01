"""Tests for hypixel_games_check.py against the bundled data. Run from the repository root:
python3 -m unittest discover -s .github/scripts -p 'test_*.py'
"""

import contextlib
import io
import json
import os
import tempfile
import unittest
from unittest import mock

import hypixel_games_check as check

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
GAMES = os.path.join(ROOT, check.DATA, "playsuggest-games.json")
LINKS = os.path.join(ROOT, check.DATA, "playsuggest-links.properties")
CODES = os.path.join(ROOT, check.RESOURCES, "playsuggest-codes.properties")


def bundled():
    with open(GAMES, encoding="utf-8") as file:
        return json.load(file)


class GamesCheckTest(unittest.TestCase):
    def setUp(self):
        self.directory = tempfile.TemporaryDirectory()
        self.addCleanup(self.directory.cleanup)

    def path(self, name):
        return os.path.join(self.directory.name, name)

    def run_check(self, live, *extra):
        live_path = self.path("live.json")
        with open(live_path, "w", encoding="utf-8") as file:
            file.write(live if isinstance(live, str) else json.dumps(live))
        output = self.path("github_output")
        stdout, stderr = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(stdout), contextlib.redirect_stderr(stderr):
            status = check.main(
                ["--live", live_path, "--games", GAMES, "--links", LINKS, "--codes", CODES,
                 "--report", self.path("report.md"), "--github-output", output, *extra]
            )
        outputs = {}
        if os.path.exists(output):
            with open(output, encoding="utf-8") as file:
                outputs = dict(line.split("=", 1) for line in file.read().splitlines())
            os.remove(output)
        report = ""
        if os.path.exists(self.path("report.md")):
            with open(self.path("report.md"), encoding="utf-8") as file:
                report = file.read()
            os.remove(self.path("report.md"))
        return status, outputs, report, stderr.getvalue()

    def test_bundled_snapshot_matches_itself(self):
        status, outputs, report, _ = self.run_check(bundled())
        self.assertEqual(0, status)
        self.assertEqual("false", outputs["changed"])
        self.assertEqual("", report)

    def test_fields_playsuggest_does_not_read_are_ignored(self):
        live = bundled()
        live["lastUpdated"] += 86_400_000
        live["games"]["PIT"]["id"] = 999
        live["games"]["PIT"]["databaseName"] = "Something"
        status, _, report, _ = self.run_check(live)
        self.assertEqual(0, status)
        self.assertEqual("", report)

    def test_renamed_linked_mode_names_the_codes_it_touches(self):
        live = bundled()
        live["games"]["BEDWARS"]["modeNames"]["BEDWARS_EIGHT_TWO"] = "Duos"
        status, outputs, report, _ = self.run_check(live)
        self.assertEqual(1, status)
        self.assertEqual("true", outputs["changed"])
        touching = report.split("### Changes that touch a bundled /play code")[1].split("###")[0]
        self.assertIn("Mode BEDWARS/BEDWARS_EIGHT_TWO renamed", touching)
        self.assertIn("`bedwars_eight_two`", touching)
        self.assertNotIn("`bedwars_eight_one`", touching)
        self.assertNotIn("### Other changes", report)

    def test_retired_game_lists_every_code_linked_to_it(self):
        live = bundled()
        live["games"]["BEDWARS"]["retired"] = True
        status, _, report, _ = self.run_check(live)
        self.assertEqual(1, status)
        line = next(line for line in report.splitlines() if "is now retired" in line)
        links = check.read_properties(LINKS)
        bedwars = sorted(code for code, link in links.items() if link.split("/")[0] == "BEDWARS")
        self.assertTrue(bedwars)
        for code in bedwars:
            self.assertIn(f"`{code}`", line)
        self.assertNotIn("`solo_normal`", line)

    def test_removed_and_renamed_games_touch_their_codes(self):
        live = bundled()
        del live["games"]["MCGO"]
        live["games"]["PIT"]["name"] = "The Pit"
        status, _, report, _ = self.run_check(live)
        self.assertEqual(1, status)
        touching = report.split("### Changes that touch a bundled /play code")[1]
        self.assertIn("Game MCGO", touching)
        self.assertIn("is no longer in the API", touching)
        self.assertIn("Game PIT renamed", touching)
        self.assertIn("`pit`", touching)

    def test_new_games_and_modes_are_reported_apart(self):
        live = bundled()
        live["games"]["NEW_GAME"] = {"id": 999, "name": "New Game"}
        live["games"]["BEDWARS"]["modeNames"]["BEDWARS_BRAND_NEW"] = "Brand New"
        status, _, report, _ = self.run_check(live)
        self.assertEqual(1, status)
        self.assertNotIn("### Changes that touch a bundled /play code", report)
        other = report.split("### Other changes")[1]
        self.assertIn("New game NEW_GAME", other)
        self.assertIn("New mode BEDWARS/BEDWARS_BRAND_NEW", other)

    def test_fingerprint_follows_the_change_and_not_the_day(self):
        first = bundled()
        first["games"]["PIT"]["name"] = "The Pit"
        second = json.loads(json.dumps(first))
        second["lastUpdated"] += 86_400_000
        third = json.loads(json.dumps(first))
        third["games"]["PIT"]["name"] = "Pit 2"
        prints = [self.run_check(live)[1]["fingerprint"] for live in (first, second, third)]
        self.assertEqual(prints[0], prints[1])
        self.assertNotEqual(prints[0], prints[2])
        self.assertTrue(prints[0])

    def test_unreadable_responses_fail_without_a_report(self):
        broken_retired = bundled()
        broken_retired["games"]["PIT"]["retired"] = "yes"
        no_name = bundled()
        del no_name["games"]["PIT"]["name"]
        failed = bundled()
        failed["success"] = False
        for live in ("not json", "[]", {"success": True}, broken_retired, no_name, failed):
            with self.subTest(live=str(live)[:40]):
                status, _, report, stderr = self.run_check(live)
                self.assertEqual(2, status)
                self.assertEqual("", report)
                self.assertIn("error:", stderr)

    def test_a_crash_fails_like_an_unreadable_response_and_not_like_a_change(self):
        live_path = self.path("live.json")
        with open(live_path, "wb") as file:
            file.write(b"\xff\xfe{}")
        output = self.path("github_output")
        stderr = io.StringIO()
        with contextlib.redirect_stdout(io.StringIO()), contextlib.redirect_stderr(stderr):
            status = check.main(
                ["--live", live_path, "--games", GAMES, "--links", LINKS, "--codes", CODES,
                 "--report", self.path("report.md"), "--github-output", output]
            )
        self.assertEqual(2, status)
        self.assertFalse(os.path.exists(self.path("report.md")))
        self.assertFalse(os.path.exists(output))
        self.assertIn("UnicodeDecodeError", stderr.getvalue())

        changed = bundled()
        changed["games"]["PIT"]["retired"] = True
        with mock.patch.object(check, "render", side_effect=RuntimeError("render bug")):
            status, outputs, report, stderr = self.run_check(changed)
        self.assertEqual(2, status)
        self.assertEqual({}, outputs)
        self.assertEqual("", report)
        self.assertIn("render bug", stderr)

    def test_offline_check_passes_for_the_bundled_files(self):
        with contextlib.redirect_stderr(io.StringIO()):
            status = check.main(["--offline", "--games", GAMES, "--links", LINKS, "--codes", CODES])
        self.assertEqual(0, status)

    def test_offline_check_finds_a_code_without_a_link_and_a_dangling_link(self):
        codes = self.path("codes.properties")
        links = self.path("links.properties")
        with open(CODES, encoding="utf-8") as source, open(codes, "w", encoding="utf-8") as target:
            target.write(source.read() + "brand_new_queue=Brand New Queue\n")
        with open(LINKS, encoding="utf-8") as source, open(links, "w", encoding="utf-8") as target:
            target.write(source.read() + "pit_two=PIT/NO_SUCH_MODE\n")
        stderr = io.StringIO()
        with contextlib.redirect_stderr(stderr):
            status = check.main(["--offline", "--games", GAMES, "--links", links, "--codes", codes])
        self.assertEqual(2, status)
        self.assertIn("`brand_new_queue` has no line", stderr.getvalue())
        self.assertIn("`pit_two` is linked but is not a bundled code", stderr.getvalue())
        self.assertIn("PIT/NO_SUCH_MODE, which the bundled snapshot lacks", stderr.getvalue())


if __name__ == "__main__":
    unittest.main()
