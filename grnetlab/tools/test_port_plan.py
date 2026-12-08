#
# Copyright (c) 2026 GRNET
#
# Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the European
# Commission - subsequent versions of the EUPL (the "Licence"); You may not use this work
# except in compliance with the Licence.
#
# You may obtain a copy of the Licence at:
# https://joinup.ec.europa.eu/software/page/eupl
#
# Unless required by applicable law or agreed to in writing, software distributed under
# the Licence is distributed on an "AS IS" basis, WITHOUT WARRANTIES OR CONDITIONS OF
# ANY KIND, either express or implied. See the Licence for the specific language
# governing permissions and limitations under the Licence.
#
"""Tests for the port routine's pure parts (portlib: plan, proofs, config, model, report),
without git.

Run: python3 -m unittest grnetlab/tools/test_port_plan.py -v
The end-to-end tests, on throwaway repositories, are in test_port.py.
"""

import importlib
import re
import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))
config = importlib.import_module("portlib.config")
plan = importlib.import_module("portlib.plan")
proofs = importlib.import_module("portlib.proofs")
Report = importlib.import_module("portlib.report").Report
_model = importlib.import_module("portlib.model")
Action, Base, Commit, ExitCode, Hook, Kind = (
    _model.Action, _model.Base, _model.Commit, _model.ExitCode, _model.Hook, _model.Kind)
PathsConfig, PortError, Proof, Release, Status, Watch = (
    _model.PathsConfig, _model.PortError, _model.Proof, _model.Release, _model.Status, _model.Watch)


def starts_with_grnetlab(path: str) -> bool:
    return path.startswith("grnetlab/")


CFG = PathsConfig(
    own=("grnetlab/**", "app/src/grnetlab/**", "CLAUDE.md"),
    hooks=(Hook("H1", "settings.gradle.kts", 'rootProject.name = "x"', "in"),),
    edits=(".gitignore",),
    watches=(Watch("core/Api.kt", "our adapter"),),
)


def commit(n: int, *paths: str, patch: str | None = "p", parents: tuple[str, ...] | None = None
           ) -> Commit:
    sha = f"{n:040x}"
    message = f"c{n}\n" + (f"\nPatch: {patch}\n" if patch else "")
    return Commit(sha=sha, parents=parents if parents is not None else (f"{n - 1:040x}",),
                  subject=f"c{n}", message=message, patch_id=patch, paths=frozenset(paths))


def order(tidy) -> list[tuple[str, str]]:
    return [(s.action.value, s.commit.subject) for s in tidy.steps]


class KindTest(unittest.TestCase):
    def test_upstream_files_make_a_hook(self):
        self.assertIs(plan.kind_of(commit(1, "settings.gradle.kts", "grnetlab/x"), CFG), Kind.HOOK)
        self.assertIs(plan.kind_of(commit(1, ".gitignore"), CFG), Kind.HOOK)

    def test_an_upstream_file_not_listed_is_a_hook_too(self):
        # The proofs then fail on it; the tidy does not hide it among our commits.
        self.assertIs(plan.kind_of(commit(1, "core/Foo.kt"), CFG), Kind.HOOK)

    def test_our_folders_give_the_kind(self):
        self.assertIs(plan.kind_of(commit(1, "grnetlab/platform/a-core/A.kt"), CFG), Kind.PLATFORM)
        self.assertIs(plan.kind_of(commit(1, "CLAUDE.md"), CFG), Kind.PLATFORM)
        self.assertIs(plan.kind_of(commit(1, "grnetlab/pilots/we/x"), CFG), Kind.PILOT)
        self.assertIs(plan.kind_of(commit(1, "grnetlab/derived/d/x"), CFG), Kind.DERIVED)
        self.assertIs(plan.kind_of(commit(1, "grnetlab/lab/l/x"), CFG), Kind.LAB)

    def test_a_commit_across_kinds_takes_the_latest(self):
        self.assertIs(plan.kind_of(commit(1, "grnetlab/pilots/x", "grnetlab/lab/y"), CFG), Kind.LAB)
        self.assertIs(plan.kind_of(commit(1, "grnetlab/docs/x", "grnetlab/pilots/y"), CFG), Kind.PILOT)


class TidyOrderTest(unittest.TestCase):
    def test_kinds_sort_in_the_series_order_keeping_order_within_a_kind(self):
        series = [commit(1, "grnetlab/lab/a", patch="l1"), commit(2, "grnetlab/x", patch="p1"),
                  commit(3, "settings.gradle.kts", patch="h1"), commit(4, "grnetlab/y", patch="p2"),
                  commit(5, ".gitignore", patch="h2"), commit(6, "grnetlab/pilots/a", patch="i1")]
        self.assertEqual(order(plan.tidy(series, CFG)), [
            ("pick", "c3"), ("pick", "c5"), ("pick", "c2"), ("pick", "c4"), ("pick", "c6"),
            ("pick", "c1")])

    def test_a_commit_never_moves_past_one_that_touches_the_same_file(self):
        series = [commit(1, "grnetlab/lab/a", "grnetlab/shared", patch="l1"),
                  commit(2, "grnetlab/shared", patch="p1")]
        tidy = plan.tidy(series, CFG)
        self.assertEqual(order(tidy), [("pick", "c1"), ("pick", "c2")])
        self.assertEqual(len(tidy.notes), 1)
        self.assertIn("stays after a lab commit", tidy.notes[0])
        self.assertIn("grnetlab/shared", tidy.notes[0])

    def test_it_stops_at_the_first_blocker_even_if_an_earlier_one_is_free(self):
        series = [commit(1, "grnetlab/lab/a", patch="l1"),
                  commit(2, "grnetlab/lab/b", "grnetlab/s", patch="l2"),
                  commit(3, "grnetlab/s", patch="p1")]
        self.assertEqual(order(plan.tidy(series, CFG)),
                         [("pick", "c1"), ("pick", "c2"), ("pick", "c3")])

    def test_merge_commits_are_refused(self):
        series = [commit(1, "grnetlab/x"), commit(2, "grnetlab/y", parents=("a" * 40, "b" * 40))]
        with self.assertRaisesRegex(PortError, "straight line"):
            plan.tidy(series, CFG)


class TidyFoldTest(unittest.TestCase):
    def test_a_later_fix_folds_into_the_commit_of_its_patch_id(self):
        series = [commit(1, "grnetlab/a", patch="a"), commit(2, "grnetlab/b", patch="b"),
                  commit(3, "grnetlab/a", patch="a")]
        tidy = plan.tidy(series, CFG)
        self.assertEqual(order(tidy), [("pick", "c1"), ("fixup", "c3"), ("pick", "c2")])
        self.assertEqual(tidy.commits_after, 2)
        self.assertEqual(tidy.notes, ())

    def test_no_fold_across_a_commit_that_touches_the_same_file(self):
        series = [commit(1, "grnetlab/a", patch="a"), commit(2, "grnetlab/a", patch="b"),
                  commit(3, "grnetlab/a", patch="a")]
        tidy = plan.tidy(series, CFG)
        self.assertEqual(order(tidy), [("pick", "c1"), ("pick", "c2"), ("pick", "c3")])
        self.assertIn("stays a separate commit of a", tidy.notes[0])

    def test_no_fold_across_kinds(self):
        series = [commit(1, "settings.gradle.kts", patch="a"), commit(2, "grnetlab/x", patch="a")]
        self.assertEqual(order(plan.tidy(series, CFG)), [("pick", "c1"), ("pick", "c2")])

    def test_a_fold_joins_the_last_group_of_its_id(self):
        series = [commit(1, "grnetlab/a", patch="a"), commit(2, "grnetlab/a", patch="b"),
                  commit(3, "grnetlab/a", patch="a"), commit(4, "grnetlab/c", patch="a")]
        self.assertEqual(order(plan.tidy(series, CFG)),
                         [("pick", "c1"), ("pick", "c2"), ("pick", "c3"), ("fixup", "c4")])


class PatchIdTest(unittest.TestCase):
    def test_the_one_time_table_names_the_oldest_commits_by_subject(self):
        c = commit(1, "grnetlab/a", patch=None)
        tidy = plan.tidy([c], CFG, table={c.subject: "meta-devbox"})
        self.assertEqual(tidy.steps[0].add_patch, "meta-devbox")

    def test_a_commit_s_own_line_wins_over_the_table(self):
        c = commit(1, "grnetlab/a", patch="x")
        step = plan.tidy([c], CFG, table={c.subject: "y"}).steps[0]
        self.assertIsNone(step.add_patch)
        self.assertEqual(plan.patch_ids([c], {c.subject: "y"}), {c.sha: "x"})

    def test_commits_without_a_patch_line_are_refused(self):
        with self.assertRaisesRegex(PortError, "without a Patch: line"):
            plan.tidy([commit(1, "grnetlab/a", patch=None)], CFG, table={})

    def test_the_real_table_names_commit_subjects_and_valid_patch_ids(self):
        self.assertEqual(len(plan.FIRST_PORT_PATCH_IDS), 6)
        for subject, pid in plan.FIRST_PORT_PATCH_IDS.items():
            self.assertRegex(subject, r"^(meta|ci|docs): \S")
            self.assertRegex(pid, r"^[a-z0-9]+(-[a-z0-9]+)*$")


class RetireTest(unittest.TestCase):
    def setUp(self):
        self.series = [commit(1, "settings.gradle.kts", patch="h1"),
                       commit(2, "grnetlab/x", patch="p1"),
                       commit(3, "grnetlab/lab/a", patch="l1"),
                       commit(4, "grnetlab/lab/b", patch="l1")]
        self.tidy = plan.tidy(self.series, CFG)

    def test_a_retired_hook_or_experiment_leaves_with_its_folds(self):
        self.assertEqual(order(plan.without(self.tidy, {"h1": "upstream took it"}, CFG)),
                         [("pick", "c2"), ("pick", "c3"), ("fixup", "c4")])
        self.assertEqual(order(plan.without(self.tidy, {"l1": "dropped"}, CFG)),
                         [("pick", "c1"), ("pick", "c2")])

    def test_platform_commits_cannot_be_retired(self):
        with self.assertRaisesRegex(PortError, "only hooks and lab commits"):
            plan.without(self.tidy, {"p1": "no"}, CFG)

    def test_an_unknown_id_is_refused(self):
        with self.assertRaisesRegex(PortError, "no such Patch id"):
            plan.without(self.tidy, {"nope": "x"}, CFG)

    def test_nothing_retired_is_the_same_plan(self):
        self.assertIs(plan.without(self.tidy, {}, CFG), self.tidy)


class LineProofTest(unittest.TestCase):
    def test_a_newline_added_after_a_last_line_is_not_a_change(self):
        self.assertEqual(proofs.inserted_lines("a\nb", "x\na\nb\n"), (["x"], []))

    def test_missing_files_read_as_empty(self):
        self.assertEqual(proofs.inserted_lines(None, "a\n"), (["a"], []))
        self.assertEqual(proofs.inserted_lines("a\n", None), ([], ["a"]))

    def test_the_result_is_upstream_plus_exactly_our_lines(self):
        ok = proofs.our_lines_only([("f", ["ours"], "u1\nu2\n", "u1\nours\nu2\n")])
        self.assertIs(ok.status, Status.PASS)

    def test_a_lost_upstream_line_fails(self):
        p = proofs.our_lines_only([("f", ["ours"], "u1\nu2\n", "u1\nours\n")])
        self.assertIs(p.status, Status.FAIL)
        self.assertIn("loses upstream lines", p.notes[0])

    def test_a_resolution_that_keeps_an_old_upstream_line_fails(self):
        # Upstream changed u2 to u2-new; a resolution that keeps u2 adds a line that is not ours.
        p = proofs.our_lines_only([("f", ["ours"], "u1\nu2-new\n", "u1\nours\nu2\n")])
        self.assertIs(p.status, Status.FAIL)

    def test_a_lost_or_extra_line_of_ours_fails(self):
        self.assertIs(proofs.our_lines_only([("f", ["a", "b"], "u\n", "u\na\n")]).status, Status.FAIL)
        self.assertIs(proofs.our_lines_only([("f", ["a"], "u\n", "u\na\nz\n")]).status, Status.FAIL)

    def test_our_lines_in_another_order_fail(self):
        p = proofs.our_lines_only([("f", ["a", "b"], "u\n", "b\na\nu\n")])
        self.assertIs(p.status, Status.FAIL)

    def test_a_file_missing_from_the_result_fails(self):
        p = proofs.our_lines_only([("f", ["a"], "u\n", None)])
        self.assertIs(p.status, Status.FAIL)
        self.assertIn("missing", p.notes[0])

    def test_a_commit_may_move_lines_of_ours_if_it_did_so_before(self):
        before = ("u\nmine\n", "mine\nu\n")      # the commit moves our line to the top
        after = ("u\nnew\nmine\n", "mine\nu\nnew\n")
        self.assertIs(proofs.same_line_changes([("1/1 c", "f", before, after)]).status, Status.PASS)

    def test_a_commit_that_now_adds_other_lines_fails(self):
        p = proofs.same_line_changes([("1/1 c", "f", ("u\n", "u\na\n"), ("u\n", "u\nb\n"))])
        self.assertIs(p.status, Status.FAIL)
        self.assertIn("added before, not now", p.notes[0])


class OtherProofsTest(unittest.TestCase):
    def test_counts(self):
        self.assertIs(proofs.same_count(3, 3).status, Status.PASS)
        self.assertIs(proofs.same_count(3, 2).status, Status.FAIL)

    def test_patch_ids(self):
        self.assertIs(proofs.patch_ids({"a", "b"}, {"a", "b"}, {}).status, Status.PASS)
        lost = proofs.patch_ids({"a", "b"}, {"a"}, {})
        self.assertEqual((lost.status, lost.notes), (Status.FAIL, ("lost: b",)))
        self.assertIs(proofs.patch_ids({"a", "b"}, {"a"}, {"b": "upstream took it"}).status,
                      Status.PASS)
        self.assertIs(proofs.patch_ids({"a"}, {"a", "c"}, {}).status, Status.FAIL)
        self.assertIs(proofs.patch_ids({"a", "b"}, {"a", "b"}, {"b": "x"}).status, Status.FAIL)

    def test_own_files_compared_after_every_commit(self):
        is_own = starts_with_grnetlab
        same = [{"grnetlab/a": ("100644", "1"), "up": ("100644", "u1")}]
        moved = [{"grnetlab/a": ("100644", "1"), "up": ("100644", "u2")}]
        self.assertIs(proofs.own_identical(same, moved, ["1/1"], is_own).status, Status.PASS)
        for act, word in (({}, "missing"), ({"grnetlab/a": ("100755", "1")}, "changed"),
                          ({"grnetlab/a": ("100644", "1"), "grnetlab/b": ("100644", "2")}, "added")):
            p = proofs.own_identical(same, [act], ["1/1"], is_own)
            self.assertIs(p.status, Status.FAIL)
            self.assertIn(word, p.notes[0])

    def test_the_port_commit_changes_only_the_base_file(self):
        new = Base("T45", "4" * 40)
        ok = dict(changed=["b.toml"], parents=1, base_file="b.toml", base=new, expected=new,
                  ported_from=["0" * 40], old_tip="0" * 40)
        self.assertIs(proofs.port_commit(**ok).status, Status.PASS)
        for change, word in (({"changed": ["b.toml", "x"]}, "x: changed by the port commit"),
                             ({"changed": []}, "is not changed"),
                             ({"parents": 2}, "2 parents"),
                             ({"base": None}, "nothing readable"),
                             ({"base": Base("T44", "4" * 40)}, "names T44"),
                             ({"ported_from": []}, "Ported-From: missing"),
                             ({"ported_from": ["0" * 40, "1" * 40]}, "Ported-From:")):
            with self.subTest(change):
                p = proofs.port_commit(**{**ok, **change})
                self.assertIs(p.status, Status.FAIL)
                self.assertTrue(any(word in n for n in p.notes), p.notes)

    def test_every_other_path_is_the_release_s(self):
        is_own = starts_with_grnetlab
        ok = proofs.others_untouched(["grnetlab/a", ".gitignore"], is_own, frozenset({".gitignore"}))
        self.assertIs(ok.status, Status.PASS)
        self.assertIs(proofs.others_untouched(["core/Foo.kt"], is_own, frozenset()).status,
                      Status.FAIL)

    def test_the_old_tip_on_origin(self):
        self.assertIs(proofs.old_tip_unchanged("a", "a", True).status, Status.PASS)
        self.assertIs(proofs.old_tip_unchanged("a", "b", True).status, Status.FAIL)
        self.assertIs(proofs.old_tip_unchanged("a", None, True).status, Status.FAIL)
        self.assertIs(proofs.old_tip_unchanged("a", None, False).status, Status.NO_ANSWER)

    def test_the_worst_status_wins_and_only_pass_is_done(self):
        def report(*statuses):
            return Report("t", [Proof(str(i), s) for i, s in enumerate(statuses)])
        self.assertEqual(report(Status.PASS, Status.PASS).exit_code, ExitCode.DONE)
        self.assertEqual(report(Status.PASS, Status.SKIP).exit_code, ExitCode.INCOMPLETE)
        self.assertEqual(report(Status.SKIP, Status.NO_ANSWER).status, Status.NO_ANSWER)
        self.assertEqual(report(Status.NO_ANSWER, Status.FAIL).exit_code, ExitCode.FAILED)
        self.assertEqual(report().exit_code, ExitCode.INCOMPLETE)  # no proof ran: not done

    def test_the_markdown_says_skip_is_not_a_pass_and_escapes_pipes(self):
        md = Report("t", [Proof("p", Status.SKIP, ("a|b",))]).markdown()
        self.assertIn("| p | SKIP | a\\|b |", md)
        self.assertIn("neither is a PASS", md)


class ConfigTest(unittest.TestCase):
    BASE = ('# the base\nbase_tag = "Wallet/Demo_Version=2026.12.44-Demo_Build=44"\n'
            'base_commit_id = "' + "a" * 40 + '"\n')

    def test_the_base_file(self):
        self.assertEqual(config.parse_base(self.BASE),
                         Base("Wallet/Demo_Version=2026.12.44-Demo_Build=44", "a" * 40))
        for bad in ("", 'base_tag = "x"\n', 'base_tag = "x"\nbase_commit_id = "abc"\n'):
            with self.assertRaises(PortError):
                config.parse_base(bad)

    def test_rewrite_keeps_comments_and_changes_only_the_two_values(self):
        new = Base("Wallet/Demo_Version=2027.01.45-Demo_Build=45", "b" * 40)
        text = config.rewrite_base(self.BASE, new)
        self.assertTrue(text.startswith("# the base\n"))
        self.assertEqual(config.parse_base(text), new)

    def test_rewrite_refuses_a_file_without_both_values(self):
        with self.assertRaises(PortError):
            config.rewrite_base('base_tag = "x"\n', Base("y", "b" * 40))

    def test_the_repository_s_own_files_parse(self):
        root = HERE.parent.parent
        cfg = config.parse_paths((root / config.PATHS_FILE).read_text(encoding="utf-8"))
        self.assertIn(".gitignore", cfg.upstream_paths)
        self.assertTrue(cfg.hooks and cfg.watches)
        base = config.parse_base((root / config.BASE_FILE).read_text(encoding="utf-8"))
        self.assertIsNotNone(Release.parse(base.tag))

    def test_the_sections_the_messages_and_help_name_are_in_port_routine(self):
        steps = importlib.import_module("portlib.steps")
        doc = (HERE.parent / "docs" / "PORT-ROUTINE.md").read_text(encoding="utf-8")
        named = {steps.SECTION_RENAMED, steps.SECTION_OWN_ADDED}
        for source in [HERE / "port.py", *sorted((HERE / "portlib").glob("*.py"))]:
            named |= set(re.findall(r"PORT-ROUTINE\.md, '([^']+)'", source.read_text()))
        self.assertIn("A proof fails", named)  # the help and the FAIL line name it
        for section in sorted(named):
            self.assertIn(f"\n## {section}\n", doc, section)

    def test_paths_match_as_the_guard_matches_them(self):
        self.assertTrue(config.matches("grnetlab/a/b.kt", ("grnetlab/**",)))
        self.assertFalse(config.matches("app/build.gradle.kts", ("grnetlab/**",)))

    def test_a_malformed_paths_file_is_refused(self):
        for bad in ("[own\n", "[[hook]]\nid = 'H1'\n"):
            with self.assertRaises(PortError):
                config.parse_paths(bad)


class ReleaseTest(unittest.TestCase):
    def test_upstream_tags(self):
        r = Release.parse("Wallet/Demo_Version=2026.12.44-Demo_Build=44")
        self.assertEqual((r.version, r.build, r.branch), ("2026.12.44", 44, "grnetlab/2026.12.44"))
        for bad in ("v1.0", "Wallet/Demo_Version=2026.12.44",
                    "refs/tags/Wallet/Demo_Version=2026.12.44-Demo_Build=44"):
            self.assertIsNone(Release.parse(bad))

    def test_the_pull_request_link_fixes_the_base_in_origin_s_repository(self):
        steps = importlib.import_module("portlib.steps")
        page = "https://github.com/o/r/compare/grnetlab/1.2.3...port/1.2.3?expand=1"
        for url in ("git@github.com:o/r.git", "https://github.com/o/r", "https://github.com/o/r.git",
                    "ssh://git@github.com/o/r.git"):
            with self.subTest(url):
                self.assertEqual(steps.compare_link(url, "grnetlab/1.2.3", "port/1.2.3"), page)
        for url in ("/tmp/origin.git", "git@gitlab.com:o/r.git", "https://github.com/o"):
            with self.subTest(url):
                self.assertIsNone(steps.compare_link(url, "grnetlab/1.2.3", "port/1.2.3"))

    def test_printed_commands_quote_the_copy_s_path(self):
        steps = importlib.import_module("portlib.steps")

        class InAFolderWithASpace:
            def git_dir(self) -> Path:
                return Path("/tmp/my clone/.git")

        self.assertEqual(steps.command(InAFolderWithASpace(), "continue"),
                         "python3 '/tmp/my clone/.git/grnetlab-port/tools/port.py' continue")

    def test_releases_sort_by_version_then_build(self):
        tags = ["Wallet/Demo_Version=2026.12.44-Demo_Build=44",
                "Wallet/Demo_Version=2027.01.9-Demo_Build=45",
                "Wallet/Demo_Version=2026.12.100-Demo_Build=46",
                "Wallet/Demo_Version=2026.12.44-Demo_Build=47"]
        newest_first = sorted((Release.parse(t) for t in tags), key=lambda r: r.order, reverse=True)
        self.assertEqual([r.build for r in newest_first], [45, 46, 47, 44])

    def test_plan_steps_say_what_they_do(self):
        self.assertEqual([a.value for a in Action], ["pick", "fixup"])


if __name__ == "__main__":
    unittest.main()
