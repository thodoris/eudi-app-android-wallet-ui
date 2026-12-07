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
"""The proofs of a port, without git: each takes facts and returns a Proof.

Together they say: the result is exactly the new upstream release plus our work.
- our own files are the same blobs as before, after every commit;
- each commit changes upstream files (hooks, listed edits) as it did before the move, and the
  result has exactly our added lines on top of the new release, with none of upstream's lost;
- every other path is the new release's, untouched;
- every Patch id is still there (or was retired on purpose), one commit for one commit.
"""

from __future__ import annotations

import difflib
from collections.abc import Callable, Mapping, Sequence

from .model import Base, Proof, Status


def _proof(name: str, problems: list[str], ok_note: str | None = None) -> Proof:
    if problems:
        shown = problems[:20] + ([f"... and {len(problems) - 20} more"] if len(problems) > 20 else [])
        return Proof(name, Status.FAIL, tuple(shown))
    return Proof(name, Status.PASS, (ok_note,) if ok_note else ())


def tree_unchanged(name: str, expected_tree: str, actual_tree: str) -> Proof:
    problems = [] if expected_tree == actual_tree else [
        f"tree {actual_tree[:12]}, expected {expected_tree[:12]}"]
    return _proof(name, problems)


def same_count(expected: int, actual: int) -> Proof:
    problems = [] if expected == actual else [
        f"{actual} commits after the move, {expected} before: a commit was dropped or added "
        f"(use --retire for a Patch id that goes on purpose)"]
    return _proof("one commit for one commit", problems, f"{actual} commits")


def patch_ids(expected: set[str], actual: set[str], retired: Mapping[str, str]) -> Proof:
    problems = [f"lost: {p}" for p in sorted(expected - actual - set(retired))]
    problems += [f"new: {p}" for p in sorted(actual - expected)]
    problems += [f"retired but still here: {p}" for p in sorted(set(retired) & actual)]
    note = f"{len(actual)} ids" + (f"; retired: {', '.join(sorted(retired))}" if retired else "")
    return _proof("every Patch id survived", problems, note)


Entries = Mapping[str, tuple[str, str]]  # path -> (mode, blob id)


def own_identical(expected: Sequence[Entries], actual: Sequence[Entries],
                  labels: Sequence[str], is_own: Callable[[str], bool]) -> Proof:
    """Our own paths after each commit: the same mode and blob as before the move."""
    problems = []
    for exp, act, label in zip(expected, actual, labels):
        exp_own = {p: e for p, e in exp.items() if is_own(p)}
        act_own = {p: e for p, e in act.items() if is_own(p)}
        for path in sorted(set(exp_own) | set(act_own)):
            if exp_own.get(path) != act_own.get(path):
                what = ("missing" if path not in act_own else "added" if path not in exp_own
                        else "changed")
                problems.append(f"{label}: {path} {what}")
    return _proof("our own files are byte-identical", problems,
                  f"{len(labels)} commits compared")


def inserted_lines(before: str | None, after: str | None) -> tuple[list[str], list[str]]:
    """(lines added, upstream lines removed or changed) from `before` to `after`.

    Lines are compared without their line ends, so a newline added after a last line that had
    none (as `.gitignore` has upstream) is not a change."""
    a = (before or "").splitlines()
    b = (after or "").splitlines()
    added, removed = [], []
    for op, i1, i2, j1, j2 in difflib.SequenceMatcher(a=a, b=b, autojunk=False).get_opcodes():
        if op in ("insert", "replace"):
            added.extend(b[j1:j2])
        if op in ("delete", "replace"):
            removed.extend(a[i1:i2])
    return added, removed


def same_line_changes(changes: Sequence[tuple[str, str, tuple[str | None, str | None],
                                             tuple[str | None, str | None]]]) -> Proof:
    """For each (label, path, (before, after) of the commit as it was, (before, after) of the
    moved commit): the moved commit adds and removes the same lines of that upstream file. A
    commit may remove lines of ours that an earlier commit added; the result proof below makes
    sure no line of upstream's is lost."""
    problems = []
    for label, path, (old_before, old_after), (new_before, new_after) in changes:
        old_added, old_removed = inserted_lines(old_before, old_after)
        new_added, new_removed = inserted_lines(new_before, new_after)
        if new_added != old_added:
            problems.append(f"{label}: {path} {_compare(old_added, new_added, 'added')}")
        if new_removed != old_removed:
            problems.append(f"{label}: {path} {_compare(old_removed, new_removed, 'removed')}")
    return _proof("each commit changes upstream files as before", problems,
                  f"{len(changes)} file changes compared")


def our_lines_only(changes: Sequence[tuple[str, list[str], str | None, str | None]]) -> Proof:
    """For each (path, our added lines on the old release, the new release's text, the result's
    text): the result is the new release's text plus exactly our lines, in the same order, with
    no line of upstream's lost."""
    problems = []
    for path, expected, upstream_text, result_text in changes:
        if result_text is None and upstream_text is not None:
            problems.append(f"{path} is missing")
            continue
        added, removed = inserted_lines(upstream_text, result_text)
        if removed:
            problems.append(f"{path} loses upstream lines: {_lines(removed)}")
        if added != expected:
            problems.append(f"{path} {_compare(expected, added, 'added')}")
    return _proof("upstream files carry exactly our lines", problems,
                  f"{len(changes)} files compared")


def _compare(expected: list[str], actual: list[str], what: str) -> str:
    lost = [line for line in expected if line not in actual]
    extra = [line for line in actual if line not in expected]
    return "; ".join(x for x in (
        f"{what} before, not now: {_lines(lost)}" if lost else "",
        f"{what} now, not before: {_lines(extra)}" if extra else "",
        f"{what}: the same lines in another order or number" if not lost and not extra else "",
    ) if x)


def _lines(lines: list[str]) -> str:
    shown = [repr(line.strip())[:70] for line in lines[:3]]
    return ", ".join(shown) + (f" (+{len(lines) - 3})" if len(lines) > 3 else "")


def others_untouched(changed_vs_target: Sequence[str], is_own: Callable[[str], bool],
                     upstream_paths: frozenset[str]) -> Proof:
    """Every path that is neither ours nor a listed upstream change is the new release's."""
    problems = [f"{p}: differs from the new release, but is not ours and not a listed hook or edit"
                for p in changed_vs_target if not is_own(p) and p not in upstream_paths]
    return _proof("every other path is the new release's", problems)


def port_commit(changed: Sequence[str], parents: int, base_file: str, base: Base | None,
                expected: Base, ported_from: Sequence[str], old_tip: str) -> Proof:
    """The port commit: one parent, only the base file changed, the base file naming the new
    release, and the old tip in its Ported-From line. The series proofs read the commit before
    it, so this is what proves the port commit itself."""
    problems = [f"{p}: changed by the port commit, which may change only {base_file}"
                for p in changed if p != base_file]
    if base_file not in changed:
        problems.append(f"{base_file} is not changed")
    if parents != 1:
        problems.append(f"{parents} parents, not one")
    if base != expected:
        named = f"{base.tag} {base.commit[:12]}" if base else "nothing readable"
        problems.append(f"{base_file} names {named}, not {expected.tag} {expected.commit[:12]}")
    if list(ported_from) != [old_tip]:
        problems.append(f"Ported-From: {', '.join(ported_from) or 'missing'}, not {old_tip[:12]}")
    return _proof("the port commit changes only the base file", problems)


def old_tip_unchanged(recorded: str, current: str | None, answered: bool) -> Proof:
    name = "the old release branch did not move"
    if not answered:
        return Proof(name, Status.NO_ANSWER, ("origin did not answer; run `publish` again",))
    if current is None:
        return Proof(name, Status.FAIL, ("the old release branch is gone from origin",))
    if current != recorded:
        return Proof(name, Status.FAIL, (
            f"origin has {current[:12]}, the port started from {recorded[:12]}: "
            f"`port.py abort`, then start again",))
    return Proof(name, Status.PASS, (f"{recorded[:12]}",))


def worst(proofs: Sequence[Proof]) -> Status:
    statuses = {p.status for p in proofs}
    for s in (Status.FAIL, Status.NO_ANSWER, Status.SKIP):
        if s in statuses:
            return s
    return Status.PASS
