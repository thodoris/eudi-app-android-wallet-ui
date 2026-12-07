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
"""Plans the tidy of the series, without git: data in, plan out.

The tidy puts the series in the order of ADR-0001 (changes to upstream files, platform, pilots,
derived, lab) and folds the commits of one Patch id into one. A commit moves only past commits
that touch none of its files. Two commits on disjoint files give the same tree in either order,
so the tidy cannot conflict and cannot change the result; the tree proof checks it anyway.
A commit that cannot move stays where it is, and the plan says which file holds it.
"""

from __future__ import annotations

from dataclasses import dataclass, field

from .config import matches
from .model import Action, Commit, Kind, PathsConfig, PortError, Step, TidyPlan

# The six oldest commits of the series predate Patch: lines. The first port's tidy adds them,
# found by subject (only among commits without a Patch: line); that port rewrites these
# commits, so its pull request deletes the table.
FIRST_PORT_PATCH_IDS: dict[str, str] = {
    "meta: devbox project files and fork README (.github/README.md, CLAUDE.md, grnetlab/docs, "
    "pre-commit, .devbox, .gitignore lines)": "meta-devbox",
    "ci: grnetlab workflow (build and unit tests on GitHub Actions)": "ci-workflow",
    "docs: STATUS, Phase 0 done (first CI run green)": "meta-devbox",
    "docs: working notes moved out of the fork (CLAUDE.md is a stub; STATUS and DECISIONS "
    "removed)": "meta-devbox",
    "ci: keep the debug APK (arm64-v8a) of green grnetlab/* runs for 14 days, signed with the "
    "PC build's debug key (secret DEBUG_KEYSTORE_B64)": "ci-keep-apk",
    "ci: also keep the APK of green feat/* runs (14 days), to try a change on the phone before "
    "merging": "ci-keep-apk",
}

RETIRABLE = (Kind.HOOK, Kind.LAB)  # the two ends of the series: dropping them moves nothing else


def kind_of(commit: Commit, cfg: PathsConfig) -> Kind:
    if commit.paths & cfg.upstream_paths:
        return Kind.HOOK
    if any(not matches(p, cfg.own) for p in commit.paths):
        return Kind.HOOK  # an upstream file the config does not list: the proofs will say so
    kinds = [Kind.PLATFORM]
    for path in commit.paths:
        for prefix, kind in (("grnetlab/pilots/", Kind.PILOT), ("grnetlab/derived/", Kind.DERIVED),
                             ("grnetlab/lab/", Kind.LAB)):
            if path.startswith(prefix):
                kinds.append(kind)
    return max(kinds)


def patch_ids(commits: list[Commit], table: dict[str, str]) -> dict[str, str]:
    """Each commit's Patch id: its own line, or for one without, the one-time table's."""
    ids, missing = {}, []
    for c in commits:
        pid = c.patch_id or table.get(c.subject)
        if pid:
            ids[c.sha] = pid
        else:
            missing.append(f"{c.sha[:12]} {c.subject}")
    if missing:
        raise PortError("commits without a Patch: line (fix the series, or for the first port "
                        "add them to FIRST_PORT_PATCH_IDS):\n  " + "\n  ".join(missing))
    return ids


def check_shape(commits: list[Commit]) -> None:
    merges = [f"{c.sha[:12]} {c.subject}" for c in commits if len(c.parents) != 1]
    if merges:
        raise PortError("the series must be a straight line; merge commits:\n  " + "\n  ".join(merges))


@dataclass
class _Group:
    head: Commit
    kind: Kind
    patch: str
    fixups: list[Commit] = field(default_factory=list)
    paths: set[str] = field(default_factory=set)


def _short(c: Commit) -> str:
    return f"{c.sha[:12]} {c.subject[:60]}"


def tidy(commits: list[Commit], cfg: PathsConfig,
         table: dict[str, str] = FIRST_PORT_PATCH_IDS) -> TidyPlan:
    check_shape(commits)
    ids = patch_ids(commits, table)
    kinds = {c.sha: kind_of(c, cfg) for c in commits}
    notes: list[str] = []

    # 1. Stable sort by kind: a commit moves left past later kinds only over disjoint files.
    ordered: list[Commit] = []
    for c in commits:
        pos = len(ordered)
        while pos > 0 and kinds[ordered[pos - 1].sha] > kinds[c.sha] \
                and not (ordered[pos - 1].paths & c.paths):
            pos -= 1
        if pos > 0 and kinds[ordered[pos - 1].sha] > kinds[c.sha]:
            blocker = ordered[pos - 1]
            shared = sorted(blocker.paths & c.paths)[0]
            notes.append(f"stays after a {kinds[blocker.sha].name.lower()} commit: {_short(c)} "
                         f"(both change {shared}: {_short(blocker)})")
        ordered.insert(pos, c)

    # 2. Fold by Patch id: a commit joins the last group of its id and kind, when every group
    #    after that one touches none of its files.
    groups: list[_Group] = []
    for c in ordered:
        pid, kind = ids[c.sha], kinds[c.sha]
        target = next((i for i in range(len(groups) - 1, -1, -1)
                       if groups[i].patch == pid and groups[i].kind == kind), None)
        if target is not None:
            blockers = [g for g in groups[target + 1:] if g.paths & c.paths]
            if not blockers:
                groups[target].fixups.append(c)
                groups[target].paths |= c.paths
                continue
            shared = sorted(blockers[0].paths & c.paths)[0]
            notes.append(f"stays a separate commit of {pid}: {_short(c)} "
                         f"({_short(blockers[0].head)} changes {shared} in between)")
        groups.append(_Group(head=c, kind=kind, patch=pid, paths=set(c.paths)))

    steps: list[Step] = []
    for g in groups:
        steps.append(Step(Action.PICK, g.head, add_patch=None if g.head.patch_id else g.patch))
        steps.extend(Step(Action.FIXUP, f) for f in g.fixups)
    return TidyPlan(steps=tuple(steps), notes=tuple(notes))


def without(plan: TidyPlan, retired: dict[str, str], cfg: PathsConfig,
            table: dict[str, str] = FIRST_PORT_PATCH_IDS) -> TidyPlan:
    """The plan minus the commits of retired Patch ids (a hook upstream took, a dropped
    experiment). Only hooks and lab commits, the two ends of the series, may be retired."""
    if not retired:
        return plan
    ids = patch_ids([s.commit for s in plan.steps], table)
    known = set(ids.values())
    unknown = sorted(set(retired) - known)
    if unknown:
        raise PortError(f"--retire: no such Patch id in the series: {', '.join(unknown)}")
    kept: list[Step] = []
    last_pick: str | None = None
    for step in plan.steps:
        pid = ids[step.commit.sha]
        if pid in retired:
            kind = kind_of(step.commit, cfg)
            if kind not in RETIRABLE:
                raise PortError(f"--retire {pid}: {_short(step.commit)} is a {kind.name.lower()} "
                                f"commit; only hooks and lab commits can be retired")
            continue
        if step.action is Action.FIXUP and last_pick != pid:
            raise PortError(f"--retire would leave a fold of {pid} without its commit")
        if step.action is Action.PICK:
            last_pick = pid
        kept.append(step)
    return TidyPlan(steps=tuple(kept), notes=plan.notes)
