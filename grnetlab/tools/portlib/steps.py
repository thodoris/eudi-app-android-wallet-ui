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
"""The port's commands. Each works out where the port stands from git plus the state file, so a
command run twice, or after an interruption, does the right thing or says why it cannot.

The steps (ADR-0001; grnetlab/docs/PORT-ROUTINE.md):
  start     1 checks, the old tip from origin, open work; 2 tidy (proven: same tree);
            3 move onto the new release (may stop at a conflict); then `finish`
  continue  after a conflict is resolved: the rest of the move, then `finish`
  finish    4-6 proofs; 7 reports; 8 the port commit (base file, Ported-From)
  check     the proofs again, up to the port commit (fix commits after it are listed);
            --late: what reached the old branch after the port started, and the port's end
  publish   the proofs, the old tip unchanged on origin, then the steps to publish
  abort     undo this run (local only; origin is never touched)
"""

from __future__ import annotations

import re
import shlex
import shutil
import tempfile
from collections.abc import Callable
from dataclasses import dataclass, field
from pathlib import Path

from . import config, plan, proofs, state
from .gitio import MIN_GIT, Git
from .model import (Action, Base, ExitCode, NoAnswer, PathsConfig, PortError, PortState, Proof,
                    Release, Status, TidyPlan)
from .report import Report, append_summary

REMOTE = "origin"
TOOLS = Path(__file__).resolve().parent.parent  # grnetlab/tools, or a running port's copy of it
GITHUB_RE = re.compile(r"^(?:git@github\.com:|ssh://git@github\.com/|https://github\.com/)"
                       r"([^/]+/[^/]+?)(?:\.git)?/?$")
RELEASE_RE = re.compile(r"^grnetlab/(\d{4})\.(\d{2})\.(\d+)$")
PORT_PATCH = "upstream-base"
MERGE_LIMIT = 100  # the most commits GitHub's "Rebase and merge" takes (its "Repository limits")
ZERO = "0" * 40
COMMIT_TIMEOUT = 600  # the port commit runs the commit hooks, which may set themselves up first


@dataclass
class Options:
    parked: list[str] = field(default_factory=list)
    retired: dict[str, str] = field(default_factory=dict)
    dry_run: bool = False
    from_rev: str | None = None   # dry run: the series tip to move (default: origin's release)
    from_label: str | None = None  # dry run: what from_rev is, for the report
    summary: Path | None = None   # also write the report as Markdown here (CI)


Print = Callable[[str], None]


# --- preconditions -------------------------------------------------------------------------


def require_tools(git: Git) -> None:
    if git.version() < MIN_GIT:
        raise PortError(f"git {'.'.join(map(str, MIN_GIT))} or newer is needed "
                        f"(found {'.'.join(map(str, git.version()))})")


def tools_copy(git: Git) -> Path:
    """Where a running port keeps its own copy of port.py, portlib and guard.py."""
    return state.folder(git.git_dir()) / "tools"


def copy_tools(git: Git) -> None:
    """During a conflict the working tree is the new release plus the commits moved so far: the
    hooks come first, so grnetlab/tools/ is not there yet. A copy in the git folder keeps
    `continue` and `abort` at hand until the port ends."""
    dest = tools_copy(git)
    if dest.resolve() == TOOLS:
        return
    if dest.exists():
        shutil.rmtree(dest)
    (dest / "portlib").mkdir(parents=True)
    for name in ("port.py", "guard.py"):
        shutil.copy2(TOOLS / name, dest / name)
    for module in (TOOLS / "portlib").glob("*.py"):
        shutil.copy2(module, dest / "portlib" / module.name)


def command(git: Git, args: str) -> str:
    """A command of the running port, by its copy (it works whatever is checked out)."""
    return f"python3 {shlex.quote(str(tools_copy(git) / 'port.py'))} {args}"


def require_idle(git: Git) -> None:
    if state.load(git.git_dir()) is not None:
        raise PortError(f"a port is already running here: `{command(git, 'continue')}`, "
                        f"`check` or `abort`")
    if git.rebase_in_progress():
        raise PortError("a rebase is in progress here: finish or abort it first")
    if not git.is_clean():
        raise PortError("the working tree has uncommitted changes: commit or stash them first")


def release_branches(git: Git) -> list[tuple[str, str]]:
    """(grnetlab/<version>, its tip on origin) for every release branch, newest first, from
    the remote-tracking refs."""
    refs = git.out("for-each-ref", "--format=%(refname) %(objectname)",
                   f"refs/remotes/{REMOTE}/grnetlab/").splitlines()
    found = []
    for line in refs:
        name, sha = line.split()
        branch = name.removeprefix(f"refs/remotes/{REMOTE}/")
        m = RELEASE_RE.match(branch)
        if m:
            found.append(((int(m[1]), int(m[2]), int(m[3])), branch, sha))
    return [(branch, sha) for _, branch, sha in sorted(found, reverse=True)]


def newest_release_branch(git: Git) -> tuple[str, str]:
    """(grnetlab/<version>, its tip on origin), from the remote-tracking refs."""
    found = release_branches(git)
    if not found:
        raise PortError(f"no {REMOTE}/grnetlab/<version> branch here; fetch {REMOTE} first")
    return found[0]


def fetch_origin(git: Git) -> None:
    """Release and feat/ branches; --prune, so a branch deleted on origin is not open work."""
    git.fetch(REMOTE, f"+refs/heads/grnetlab/*:refs/remotes/{REMOTE}/grnetlab/*",
              f"+refs/heads/feat/*:refs/remotes/{REMOTE}/feat/*", prune=True)


def check_local_branch(git: Git, branch: str, tip: str) -> None:
    """A local release branch behind origin's is fine (the port uses origin's); one with
    commits origin does not have is refused, so they are not left out unnoticed."""
    local = git.resolve(f"refs/heads/{branch}")
    if local and local != tip and not git.is_ancestor(local, tip):
        count = git.out("rev-list", "--count", f"{tip}..{local}")
        raise PortError(
            f"the local branch {branch} has {count} commit(s) that {REMOTE}'s does not "
            f"(`git log {REMOTE}/{branch}..{branch}`); the port uses {REMOTE}'s only. Bring them "
            f"in by pull request first; or, if they are not needed, drop them: "
            f"`git checkout --detach` then `git branch -f {branch} {REMOTE}/{branch}`")


def open_work(git: Git, old_tip: str, parked: list[str]) -> list[str]:
    """feat/ branches on origin with a commit that no release branch on origin has.

    A commit counts as merged when a release branch has it or an equal change (`git cherry`,
    by content). Every release branch counts, not only the newest: a port folds fixes into
    their commits, so work merged into an older release no longer matches the newest one by
    content, and old release branches stay on origin. Not by Patch id: an unmerged fix carries
    the Patch id of the commit it fixes, which the release already has."""
    branches = git.out("for-each-ref", "--format=%(refname)",
                       f"refs/remotes/{REMOTE}/feat/").split()
    others = [sha for _, sha in release_branches(git) if sha != old_tip]
    open_ = []
    for ref in branches:
        name = ref.removeprefix(f"refs/remotes/{REMOTE}/")
        if name in parked:
            continue
        missing = _unmerged(git, old_tip, ref)
        for release_tip in others:
            if not missing:
                break
            missing &= _unmerged(git, release_tip, ref)
        if missing:
            open_.append(f"{name}: {len(missing)} commit(s) not in any release")
    return open_


def _unmerged(git: Git, release_tip: str, ref: str) -> set[str]:
    """The commits of ref that release_tip has neither by history nor by content."""
    return {line[2:] for line in git.out("cherry", release_tip, ref).splitlines()
            if line.startswith("+ ")}


# PORT-ROUTINE.md's sections for a release that does not fit the series.
SECTION_RENAMED = "A hook file upstream renamed"
SECTION_OWN_ADDED = "A file upstream adds in our own paths"


def check_target_paths(git: Git, cfg: PathsConfig, old_base: str, series_tip: str,
                       target: str) -> list[str]:
    """Refuses a release that lacks an upstream file the series changes, or has a file in our
    own paths. Returns notes on listed upstream files that are gone but that the series does
    not change (a planned hook, a retired one): upstream-paths.toml follows after the port."""
    entries = git.ls_tree(target)
    changed = set(git.names_changed(old_base, series_tip))
    gone_changed, notes = [], []
    for path in sorted(cfg.upstream_paths - set(entries)):
        moved = git.rename_of(old_base, target, path)
        gone = f"{path}: gone from the new release" + (f" (renamed to {moved})" if moved else "")
        if path in changed:
            gone_changed.append(f"{gone}; the series changes it")
        else:
            notes.append(f"{gone}; the series does not change it: update upstream-paths.toml")
    ours = [f"{p}: the new release has a file in our own paths"
            for p in sorted(p for p in entries if config.matches(p, cfg.own))]
    sections = ([SECTION_RENAMED] if gone_changed else []) + ([SECTION_OWN_ADDED] if ours else [])
    if sections:
        raise PortError("the new release does not fit the series (PORT-ROUTINE.md, "
                        + " and ".join(f"'{s}'" for s in sections) + "):\n  "
                        + "\n  ".join(gone_changed + ours))
    return notes


# --- the tidy, by plumbing (no working tree, no conflicts by construction) ------------------


def apply_plan(git: Git, base: str, tidy: TidyPlan,
               why: str = "a bug in the plan; nothing was changed") -> str:
    tip = base
    for step in tidy.steps:
        c = step.commit
        if step.action is Action.PICK and c.parents == (tip,) and not step.add_patch:
            tip = c.sha  # already in place: keep the commit as it is
            continue
        tree = git.merge_tree(c.parents[0], tip, c.sha)
        if tree is None:
            raise PortError(f"tidy: {c.sha[:12]} {c.subject[:50]} does not apply where the plan "
                            f"puts it ({why})")
        if step.action is Action.PICK:
            message = git.add_trailer(c.message, "Patch", step.add_patch) if step.add_patch else c.message
            tip = git.commit_tree(tree, tip, message, like=c.sha)
        else:
            head_parent = git.must(f"{tip}^")
            tip = git.commit_tree(tree, head_parent, git.message_of(tip), like=tip)
    return tip


# --- the proofs -------------------------------------------------------------------------------


def series_proofs(git: Git, st: PortState, result_tip: str) -> list[Proof]:
    """Proofs 4-6: result_tip (the moved series, without the port commit) against the reduced
    series (the tidied series minus retired ids) on the old base."""
    cfg = config.parse_paths(git.show(st.reduced_tip, config.PATHS_FILE) or "")

    def is_own(path: str) -> bool:
        return config.matches(path, cfg.own)

    before = git.commits(st.old_base, st.reduced_tip)
    after = git.commits(st.target, result_tip)
    out = [proofs.same_count(len(before), len(after))]

    tidied = git.commits(st.old_base, st.tidy_tip)
    out.append(proofs.patch_ids({c.patch_id for c in tidied if c.patch_id},
                                {c.patch_id for c in after if c.patch_id}, st.retired))
    if len(before) != len(after):
        out.append(Proof("our own files are byte-identical", Status.SKIP, ("counts differ",)))
        out.append(Proof("each commit changes upstream files as before", Status.SKIP,
                         ("counts differ",)))
    else:
        labels = [f"{i + 1}/{len(after)} {c.subject[:50]}" for i, c in enumerate(after)]
        exp = [_entries(git, c.sha) for c in before]
        act = [_entries(git, c.sha) for c in after]
        out.append(proofs.own_identical(exp, act, labels, is_own))
        per_commit = []
        prev_b, prev_a = st.old_base, st.target
        for b, a, label in zip(before, after, labels):
            for path in sorted(p for p in b.paths | a.paths if not is_own(p)):
                per_commit.append((label, path, (git.show(prev_b, path), git.show(b.sha, path)),
                                   (git.show(prev_a, path), git.show(a.sha, path))))
            prev_b, prev_a = b.sha, a.sha
        out.append(proofs.same_line_changes(per_commit))
    result = []
    for path in sorted(cfg.upstream_paths):  # the whole result against the new release
        expected, _ = proofs.inserted_lines(git.show(st.old_base, path),
                                            git.show(st.reduced_tip, path))
        upstream_text, result_text = git.show(st.target, path), git.show(result_tip, path)
        if expected or upstream_text != result_text:
            result.append((path, expected, upstream_text, result_text))
    out.append(proofs.our_lines_only(result))
    out.append(proofs.others_untouched(git.names_changed(st.target, result_tip), is_own,
                                       cfg.upstream_paths))
    return out


def _entries(git: Git, rev: str) -> dict[str, tuple[str, str]]:
    return {p: (e.mode, e.oid) for p, e in git.ls_tree(rev).items()}


# --- reports (not a gate) ---------------------------------------------------------------------


def add_reports(git: Git, st: PortState, result_tip: str, report: Report) -> None:
    cfg = config.parse_paths(git.show(st.reduced_tip, config.PATHS_FILE) or "")
    report.section("Tidy", st.tidy_notes)
    report.section("Listed upstream files the new release no longer has", st.path_notes)
    watched = []
    for w in cfg.watches:
        a = git.resolve_path(st.old_base, w.path)
        b = git.resolve_path(st.target, w.path)
        if a == b:
            continue
        if b is None:
            moved = git.rename_of(st.old_base, st.target, w.path)
            watched.append(f"{w.path}: gone" + (f" (renamed to {moved})" if moved else "")
                           + f" - ours: {w.ours}")
        else:
            watched.append(f"{w.path}: changed - ours: {w.ours}")
    report.section("Watched upstream paths that changed", watched)
    anchors = []
    for h in cfg.hooks:
        text = git.show(result_tip if h.status == "in" else st.target, h.path) or ""
        count = sum(1 for line in text.splitlines() if line.strip() == h.anchor.strip())
        if h.anchor and count != 1:
            anchors.append(f"{h.id} ({h.status}): anchor on {count} lines in {h.path}: {h.anchor}")
    report.section("Hook anchors that are not on exactly one line", anchors)
    report.section("Files a remembered resolution (rerere) resolved: read them", st.rerere)
    report.details.append(("range-diff (for reading)", git.range_diff(
        f"{st.old_base}..{st.reduced_tip}", f"{st.target}..{result_tip}")))


# --- the commands -----------------------------------------------------------------------------


def start(git: Git, target_ref: str, opts: Options, say: Print) -> ExitCode:
    require_tools(git)
    require_idle(git)
    if opts.dry_run:
        old_branch, old_tip = (newest_release_branch(git) if not opts.from_rev
                               else (opts.from_label or opts.from_rev, git.must(opts.from_rev)))
    else:
        fetch_origin(git)
        old_branch, old_tip = newest_release_branch(git)
        check_local_branch(git, old_branch, old_tip)
    base = config.parse_base(git.show(old_tip, config.BASE_FILE) or "")
    old_base = git.must(base.commit)
    if not git.is_ancestor(old_base, old_tip):
        raise PortError(f"{config.BASE_FILE}: base {old_base[:12]} is not under {old_branch}")

    release = Release.parse(target_ref.removeprefix("refs/tags/"))
    target = git.resolve(target_ref)
    if target is None:
        raise PortError(f"{target_ref}: no such commit here" + (
            f"; fetch the tag first: git fetch --no-tags upstream tag '{release.tag}'"
            if release else ""))
    if not opts.dry_run:
        if release is None:
            raise PortError(f"{target_ref}: not an upstream release tag "
                            f"(Wallet/Demo_Version=<version>-Demo_Build=<n>)")
        if target == old_base or not git.is_ancestor(old_base, target):
            raise PortError(f"{release.tag} does not come after the current base {base.tag}")
        busy = open_work(git, old_tip, opts.parked)
        if busy:
            raise PortError("open work on origin; merge it or name it with --parked <branch>:\n  "
                            + "\n  ".join(busy))

    cfg = config.parse_paths(git.show(old_tip, config.PATHS_FILE) or "")
    series = git.commits(old_base, old_tip)
    tidy = plan.tidy(series, cfg)
    tidy_tip = apply_plan(git, old_base, tidy)
    if git.tree(tidy_tip) != git.tree(old_tip):
        raise PortError("tidy: the tidied series does not give the same tree (nothing was changed)")
    reduced = plan.without(tidy, opts.retired, cfg)
    reduced_tip = apply_plan(
        git, old_base, reduced, why="it changes what a retired commit changed: retire its Patch "
        "id too, or keep the retired one and change it after the port; nothing was changed",
    ) if opts.retired else tidy_tip
    path_notes = check_target_paths(git, cfg, old_base, reduced_tip, target)
    say(f"tidy: {len(series)} commits -> {tidy.commits_after}; same tree (proven)"
        + (f"; {len(tidy.notes)} note(s) in the report" if tidy.notes else ""))

    port_branch = "port/dry-run" if opts.dry_run else f"port/{release.version}"
    if git.resolve(f"refs/heads/{port_branch}"):
        raise PortError(f"the branch {port_branch} exists already: delete it first")
    copy_tools(git)
    git.update_ref(f"refs/heads/{port_branch}", reduced_tip, ZERO)
    st = PortState(
        schema=state.SCHEMA, phase="moving", old_branch=old_branch, old_tip=old_tip,
        old_base=old_base, target=target, target_ref=target_ref,
        target_tag=release.tag if release else None, port_branch=port_branch,
        tidy_tip=tidy_tip, reduced_tip=reduced_tip,
        return_to=git.current_branch() or git.head(), parked=list(opts.parked),
        retired=dict(opts.retired), tidy_notes=list(tidy.notes), path_notes=path_notes,
        dry_run=opts.dry_run)
    state.save(git.git_dir(), st)
    say(f"move: {port_branch} onto {target_ref} ({target[:12]})")
    if not opts.dry_run:  # a kept dry run prints its own; an unkept one is deleted
        say(f"this run's commands, whatever is checked out: {command(git, '<command>')}")
    finished, output = git.rebase_onto(target, old_base, port_branch)
    return _after_move(git, st, finished, output, say, opts)


def resume(git: Git, opts: Options, say: Print) -> ExitCode:
    st = _running(git)
    if git.rebase_in_progress():
        unresolved = git.conflicted_files()
        if unresolved:
            say(f"still in conflict (resolve, `git add` each file, then "
                f"`{command(git, 'continue')}`):")
            for f in unresolved:
                say(f"  {f}")
            return ExitCode.CONFLICT
        finished, output = git.rebase_continue()
        return _after_move(git, st, finished, output, say, opts)
    if st.phase == "moving":
        return finish(git, st, say, opts)
    say(f"nothing to continue (phase: {st.phase}); `{command(git, 'check')}` or `publish`")
    return ExitCode.DONE


def _after_move(git: Git, st: PortState, finished: bool, output: str, say: Print,
                opts: Options) -> ExitCode:
    resolved = re.findall(r"Resolved '([^']+)' using previous resolution", output)
    if resolved:
        st.rerere = sorted(set(st.rerere) | set(resolved))
        state.save(git.git_dir(), st)
    if not finished and not git.rebase_in_progress():
        # git refused before the move began (an untracked file where the release adds one,
        # for example): nothing moved and nothing is in conflict.
        say("the move did not begin; git said:")
        say("  " + "\n  ".join(output.strip().splitlines()))
        say(f"nothing moved. `{command(git, 'abort')}`, remove the cause, then start again")
        _write_summary(opts, "Port: the move did not begin (git refused); see the log.\n")
        return ExitCode.CANNOT_RUN
    if not finished:
        stopped = git.out("log", "-1", "--format=%h %s", "REBASE_HEAD", check=False)
        conflicts = git.conflicted_files()
        say(f"stopped at: {stopped or 'a commit that became empty'}")
        if conflicts:
            say("conflicts (resolve each, read any a remembered resolution filled in, `git add` it):")
            for f in conflicts:
                say(f"  {f}" + (f"   (rerere filled it in: read it; if it is wrong, "
                                f"`git rerere forget {f}` first, or git keeps the wrong one)"
                                if f in resolved else ""))
        else:
            say("no file is in conflict: the commit became empty (upstream may already have "
                "this change), or git stopped for another reason; git said:")
            say("  " + "\n  ".join(output.strip().splitlines()))
            say(f"Do not skip a commit that became empty: `{command(git, 'abort')}`, then start "
                f"again with --retire <patch-id>=<reason> if upstream took it")
        say(f"then: {command(git, 'continue')}   (or: {command(git, 'abort')})")
        _write_summary(opts, f"Port stopped at: {stopped or 'a commit that became empty'}\n\n"
                       + "\n".join(f"- {f}" for f in conflicts) + "\n")
        return ExitCode.CONFLICT
    return finish(git, st, say, opts)


def finish(git: Git, st: PortState, say: Print, opts: Options) -> ExitCode:
    report = _check_report(git, st)
    if report.status is Status.PASS and st.target_tag and st.target != st.old_base:
        commit_port(git, st)
        st.phase = "committed"
        report.proofs.append(port_commit_proof(git, st, git.head()))
        report.section("Port commit", [f"{git.out('log', '-1', '--format=%h %s')}"])
    elif report.status is Status.PASS:
        st.phase = "moved"
        report.section("Port commit", [
            "none: the target is the current base" if st.target == st.old_base else
            "none: the target is not a release tag (a dry run onto a branch); the base file stays"])
    state.save(git.git_dir(), st)
    say(report.text())
    _write_summary(opts, report.markdown())
    if st.dry_run:
        return report.exit_code
    if report.status is Status.PASS:
        say(f"next: {command(git, 'publish')}")
    elif report.status is Status.FAIL:
        say(f"no port commit. next: `{command(git, 'abort')}`, then `start` again; a resolution "
            "git remembered comes back marked (rerere filled it in): `git rerere forget <file>`, "
            "correct it, then `git add` (PORT-ROUTINE.md, 'A proof fails')")
    return report.exit_code


def _check_report(git: Git, st: PortState) -> Report:
    """The proofs of the port branch. Once committed: the series up to the port commit, the
    port commit itself, and the commits after it listed (fixes; CI tests them)."""
    title = (f"port {'dry run ' if st.dry_run else ''}{st.old_branch} -> "
             f"{st.target_tag or st.target_ref} ({st.target[:12]})")
    report = Report(title)
    report.proofs.append(proofs.tree_unchanged(
        "tidy changed nothing (same tree as the old tip)", git.tree(st.old_tip), git.tree(st.tidy_tip)))
    tip = git.must(f"refs/heads/{st.port_branch}")
    port_commit, after = find_port_commit(git, st, tip) if st.phase == "committed" else (None, [])
    result_tip = git.must(f"{port_commit}^") if port_commit else tip
    report.proofs.extend(series_proofs(git, st, result_tip))
    if st.phase == "committed":
        report.proofs.append(port_commit_proof(git, st, port_commit))
    add_reports(git, st, result_tip, report)
    report.section("Commits after the port commit (fixes: CI builds and tests them, the proofs "
                   "do not)", after)
    return report


def find_port_commit(git: Git, st: PortState, tip: str) -> tuple[str | None, list[str]]:
    """(the port commit, the commits after it), found by its `Ported-From: <old tip>` line, so
    that fix commits may follow it. None when there is not exactly one such commit."""
    found = git.out("rev-list", f"--grep=^Ported-From: {st.old_tip}$", f"{st.target}..{tip}")
    shas = found.split()
    if len(shas) != 1:
        return None, []
    after = git.out("log", "--reverse", "--format=%h %s", f"{shas[0]}..{tip}").splitlines()
    return shas[0], after


def commit_port(git: Git, st: PortState) -> None:
    """The port commit: only the base file, on the port branch, which the proofs just read."""
    on = git.current_branch()
    if on != st.port_branch:
        raise PortError(f"the port commit goes on {st.port_branch}, but "
                        f"{on or 'a detached HEAD'} is checked out: "
                        f"`git checkout {st.port_branch}`, then `{command(git, 'continue')}`")
    locks = _index_locks(git)
    if locks:
        raise PortError(f"git's index is locked ({', '.join(str(p) for p in locks)}), as a commit "
                        f"stopped at its time limit leaves it; a git command or a commit hook may "
                        f"still be running. When none is, remove the lock files, then "
                        f"`{command(git, 'continue')}`")
    if not git.is_clean():
        raise PortError("there are uncommitted changes (staged or not); the port commit holds "
                        f"only {config.BASE_FILE}: `git stash` them, then "
                        f"`{command(git, 'continue')}`")
    path = git.repo / config.BASE_FILE
    text = path.read_text(encoding="utf-8")
    new_text = config.rewrite_base(text, Base(tag=st.target_tag, commit=st.target))
    message = f"port: the series onto {st.target_tag}\n\n"
    message = git.add_trailer(message, "Ported-From", st.old_tip)
    for branch in st.parked:
        message = git.add_trailer(message, "Parked", branch)
    for pid, reason in sorted(st.retired.items()):
        message = git.add_trailer(message, "Retired", f"{pid} ({reason})")
    message = git.add_trailer(message, "Patch", PORT_PATCH)
    path.write_text(new_text, encoding="utf-8")
    try:  # a normal commit (the hooks run, so it may take a while), of the base file only
        git.run("commit", "-q", "--only", "-F", "-", "--", config.BASE_FILE, stdin=message,
                timeout=COMMIT_TIMEOUT)
    except PortError:  # refused (by a commit hook, for example): put the file back
        path.write_text(text, encoding="utf-8")
        raise
    except NoAnswer as e:  # git was stopped at the time limit; its hook may still be running
        path.write_text(text, encoding="utf-8")
        raise NoAnswer(f"the port commit did not finish within {COMMIT_TIMEOUT} s, and a commit "
                       f"hook may still be running; the base file is back as it was. When no hook "
                       f"runs any more, remove the lock files git left "
                       f"({', '.join(str(p) for p in _index_locks(git)) or 'none'}), then "
                       f"`{command(git, 'continue')}`") from e


def _index_locks(git: Git) -> list[Path]:
    """Lock files a git commit leaves when it is killed (`--only` makes a second index)."""
    folder = git.git_dir()
    return sorted(p for p in (folder / "index.lock", *folder.glob("next-index-*.lock"))
                  if p.exists())


def port_commit_proof(git: Git, st: PortState, sha: str | None) -> Proof:
    if sha is None:
        return Proof("the port commit changes only the base file", Status.FAIL, (
            f"not exactly one commit with `Ported-From: {st.old_tip[:12]}...` on "
            f"{st.port_branch}",))
    try:
        base = config.parse_base(git.show(sha, config.BASE_FILE) or "")
    except PortError:
        base = None
    ported_from = re.findall(r"^Ported-From: (\S+)$", git.message_of(sha), re.M)
    return proofs.port_commit(
        changed=git.names_changed(f"{sha}^", sha),
        parents=len(git.out("log", "-1", "--format=%P", sha).split()),
        base_file=config.BASE_FILE, base=base, expected=Base(tag=st.target_tag, commit=st.target),
        ported_from=ported_from, old_tip=st.old_tip)


def check(git: Git, opts: Options, say: Print, late: bool = False) -> ExitCode:
    st = _running(git)
    if git.rebase_in_progress():
        raise PortError(f"the move is not finished: `{command(git, 'continue')}` first")
    if late:
        return check_late(git, st, say)
    report = _check_report(git, st)
    say(report.text())
    _write_summary(opts, report.markdown())
    return report.exit_code


def check_late(git: Git, st: PortState, say: Print) -> ExitCode:
    """After the merge and the default-branch switch: anything merged into the old branch
    after the port started is not in the port, and must move as a feat/ branch onto the new
    release. When nothing did and the new release branch has the port commit, the port is
    finished: its state is removed."""
    if st.dry_run or st.phase != "committed" or not st.target_tag:
        raise PortError("`check --late` is for a committed port, after its merge")
    new_branch = Release.parse(st.target_tag).branch
    try:
        git.fetch(REMOTE, f"+refs/heads/{st.old_branch}:refs/remotes/{REMOTE}/{st.old_branch}")
        merged = git.remote_tip(REMOTE, f"refs/heads/{new_branch}") is not None
        if merged:
            git.fetch(REMOTE, f"+refs/heads/{new_branch}:refs/remotes/{REMOTE}/{new_branch}")
    except NoAnswer:
        say(f"NO ANSWER  {REMOTE} did not answer; run `check --late` again")
        return ExitCode.INCOMPLETE
    now = git.must(f"refs/remotes/{REMOTE}/{st.old_branch}")
    late = git.out("log", "--reverse", "--format=%H %s", f"{st.old_tip}..{now}").splitlines()
    if late and merged:  # a late commit already moved onto the new release (by content) is done
        missing = {line[2:] for line in git.out(
            "cherry", f"refs/remotes/{REMOTE}/{new_branch}", now, st.old_tip).splitlines()
            if line.startswith("+ ")}
        late = [line for line in late if line.split()[0] in missing]
    if late:
        say(f"FAIL       {len(late)} commit(s) reached {st.old_branch} after the port started and "
            f"are not on {new_branch}; move each onto the new release as a feat/ branch "
            f"(git cherry-pick):")
        for line in late:
            sha, _, subject = line.partition(" ")
            say(f"  {sha[:12]} {subject}")
        return ExitCode.FAILED
    say(f"PASS       nothing that reached {st.old_branch} after the port started "
        f"({st.old_tip[:12]}) is missing")
    if merged:
        merged = bool(git.out("rev-list", "-1", f"--grep=^Ported-From: {st.old_tip}$",
                              f"refs/remotes/{REMOTE}/{new_branch}"))
    if not merged:
        say(f"SKIP       the port is not merged: {new_branch} on {REMOTE} has no commit with "
            f"`Ported-From: {st.old_tip[:12]}...`. After the merge and the default-branch "
            f"switch, run `check --late` again")
        return ExitCode.INCOMPLETE
    state.clear(git.git_dir())
    say(f"PASS       {new_branch} on {REMOTE} has the port commit: the port is finished, and "
        f"its state (.git/grnetlab-port/) is removed")
    return ExitCode.DONE


def publish(git: Git, opts: Options, say: Print) -> ExitCode:
    st = _running(git)
    if st.dry_run or st.phase != "committed":
        raise PortError("nothing to publish: the port is not finished (or is a dry run)")
    report = _check_report(git, st)
    try:
        current, answered = git.remote_tip(REMOTE, f"refs/heads/{st.old_branch}"), True
    except NoAnswer:
        current, answered = None, False
    report.proofs.append(proofs.old_tip_unchanged(st.old_tip, current, answered))
    say(report.text())
    _write_summary(opts, report.markdown())
    if report.status is not Status.PASS:
        return report.exit_code
    release = Release.parse(st.target_tag)
    say("\n".join([
        "Publish (grnetlab/docs/PORT-ROUTINE.md, 'Publish'). Steps 1 and 2 leave nothing permanent on GitHub:",
        f"  1. the reviewer agent, then: git push -u {REMOTE} {st.port_branch}",
        "     CI builds it, runs the guard on the whole series and keeps the APK",
        "     (the whole run must be green: a red one is not for the phone)",
        "  2. 'Before the phone check' in PORT-ROUTINE: can the new version read what the phone has?",
        "     Then the maintainer's phone check with that APK. What follows is permanent on GitHub:",
        f"  3. the maintainer: git push {REMOTE} 'refs/tags/{release.tag}'",
        f"  4. the maintainer, the new release branch at the tag: "
        f"git push {REMOTE} {st.target}:refs/heads/{release.branch}",
        "     until step 5 is done and its build is green, a build of the release branch is not for the phone",
        *_merge_steps(git, st, release),
        *_last_steps(git, st, release),
    ]))
    return ExitCode.DONE


def _merge_steps(git: Git, st: PortState, release: Release) -> list[str]:
    """Step 5 of `publish`: one pull request, or two halves when GitHub would refuse one."""
    def link(head: str) -> str:
        return (compare_link(git.out("remote", "get-url", REMOTE), release.branch, head)
                or f"{REMOTE} is not on GitHub: open it there")

    series = git.out("rev-list", "--reverse", f"{st.target}..{st.port_branch}").splitlines()
    if len(series) <= MERGE_LIMIT:
        return [f"  5. the maintainer, the pull request from {st.port_branch} into {release.branch}, "
                f"with the bypass: {link(st.port_branch)}"]
    middle = len(series) // 2
    first, second = f"{st.port_branch}-1", f"{st.port_branch}-2"
    return [
        f"  5. {len(series)} commits, and GitHub merges at most {MERGE_LIMIT} in one pull request: two, one "
        f"after the other, each with a short review and the bypass ('More than {MERGE_LIMIT} commits')",
        f"     git branch {first} {series[middle - 1]}",
        f"     git push -u {REMOTE} {first}",
        f"     the maintainer: {link(first)}",
        f"     after that merge: git fetch {REMOTE} && git switch -c {second} {st.port_branch} && "
        f"git rebase --onto {REMOTE}/{release.branch} {first}",
        f"     git push -u {REMOTE} {second}",
        f"     the maintainer: {link(second)}",
        f"     after both: git fetch {REMOTE} && git diff {st.port_branch} {REMOTE}/{release.branch} "
        "shows nothing",
    ]


def _last_steps(git: Git, st: PortState, release: Release) -> list[str]:
    """Steps 6 and 7 of `publish`: the result's tag, the two settings, and the end of the port."""
    m = GITHUB_RE.match(git.out("remote", "get-url", REMOTE).strip())
    settings = f"https://github.com/{m[1]}/settings" if m else "the repository's settings"
    tag = f"{release.branch}-r1"
    return [
        f"  6. the maintainer: git fetch {REMOTE} && git tag -a {tag} -m {tag} "
        f"{REMOTE}/{release.branch} && git push {REMOTE} refs/tags/{tag}",
        f"     the default branch, from {st.old_branch} to {release.branch}: {settings}",
        f"     the same change in the branch rule of the environment grnetlab-pr: {settings}/environments",
        f"  7. {command(git, 'check --late')}",
    ]


def abort(git: Git, say: Print) -> ExitCode:
    try:
        st = state.load(git.git_dir())
    except PortError as e:  # an unreadable state file: undo what can be undone without it
        say(f"{e}")
        if git.rebase_in_progress():
            git.rebase_abort()
        state.clear(git.git_dir())
        say("aborted the rebase (if any) and removed the state file")
        left = git.out("for-each-ref", "--format=%(refname:short)", "refs/heads/port/").split()
        if left:
            first = ""
            if git.current_branch() in left:
                try:
                    first = f"`git switch {newest_release_branch(git)[0]}`, then "
                except PortError:
                    first = "check out another branch, then "
            say(f"the local branch(es) {', '.join(left)} stay: {first}"
                f"`git branch -D {' '.join(left)}` before the next `start`")
        return ExitCode.DONE
    if st is None:
        raise PortError("no port is running here")
    if git.rebase_in_progress():
        git.rebase_abort()
    if git.current_branch() == st.port_branch:
        git.checkout(st.return_to)
    tip = git.resolve(f"refs/heads/{st.port_branch}")
    unpushed = _commits_only_here(git, st, tip) if tip and st.phase == "committed" else []
    if unpushed:
        say(f"kept the local branch {st.port_branch}: it has {len(unpushed)} commit(s) after the "
            f"port commit that {REMOTE} does not have:")
        for line in unpushed:
            say(f"  {line}")
        say(f"push them or keep them elsewhere; then `git branch -D {st.port_branch}` before "
            f"the next `start`")
    elif tip:
        git.delete_branch(st.port_branch)
        say(f"deleted the local branch {st.port_branch} (a copy pushed to {REMOTE} stays there)")
    state.clear(git.git_dir())
    say("aborted; the old release branch was never touched")
    return ExitCode.DONE


def dry_run(git: Git, onto: str, opts: Options, keep: Path | None, say: Print) -> ExitCode:
    """The port in a throwaway clone: its rerere memory, refs and state are thrown away (unless
    --keep), so a rehearsal never teaches a real port a resolution."""
    require_tools(git)
    target = git.must(onto)
    label, from_sha = ((opts.from_rev, git.must(opts.from_rev)) if opts.from_rev
                       else newest_release_branch(git))
    tags = [t for t in git.tags_pointing_at(target) if Release.parse(t)]
    due = port_due(git, from_sha)
    if due:
        say(due)
        _write_summary(opts, f"**{due}**\n\n")
    keep = keep.resolve() if keep else None  # git clone runs in the repository's root
    work = keep or Path(tempfile.mkdtemp(prefix="grnetlab-port-dry-"))
    if keep and keep.exists() and any(keep.iterdir()):
        raise PortError(f"--keep {keep}: the folder is not empty")
    try:
        git.run("clone", "-q", "--shared", "--no-checkout", str(git.toplevel()), str(work))
        clone = Git(work, env=git.env)
        target_ref = target
        if tags:
            clone.run("tag", "-f", tags[0], target)
            target_ref = f"refs/tags/{tags[0]}"
        clone.run("checkout", "-q", "--detach", from_sha)
        # The clone's local branches are copies of the source's; a source that is itself a kept
        # dry run has port/dry-run, which `start` would refuse. The clone is thrown away.
        for branch in clone.out("for-each-ref", "--format=%(refname:short)", "refs/heads/").split():
            clone.run("branch", "-q", "-D", branch)
        sub = Options(retired=opts.retired, dry_run=True, from_rev=from_sha, from_label=label,
                      summary=opts.summary)
        code = start(clone, target_ref, sub, say)
        if keep:
            say(f"kept: {work} (" + (f"stopped: resolve there, then {command(clone, 'continue')}"
                                     if code == ExitCode.CONFLICT
                                     else "the result is checked out there") + ")")
        return code
    finally:
        if not keep:
            shutil.rmtree(work, ignore_errors=True)


def compare_link(remote_url: str, base: str, head: str) -> str | None:
    """GitHub's page that opens a pull request with its base fixed in this repository (never
    `pull/new/`, which for a fork sets the base to the original repository)."""
    m = GITHUB_RE.match(remote_url.strip())
    return f"https://github.com/{m[1]}/compare/{base}...{head}?expand=1" if m else None


def port_due(git: Git, series_tip: str) -> str | None:
    """A line when this repository has an upstream release tag newer than the series' base."""
    try:
        base = Release.parse(config.parse_base(git.show(series_tip, config.BASE_FILE) or "").tag)
    except PortError:
        return None  # `start` says what is wrong with the base file
    releases = [r for r in map(Release.parse, git.out("tag", "-l", "Wallet/*").split()) if r]
    newest = max(releases, key=lambda r: r.order, default=None)
    if base and newest and newest.order > base.order:
        return f"Port due: upstream released {newest.tag} (our base: {base.tag})"
    return None


def _commits_only_here(git: Git, st: PortState, tip: str) -> list[str]:
    """The commits after the port commit (someone's fixes) that origin's copy of the port branch
    does not have; nothing when there are none or origin has them all. When the port commit
    cannot be found (rewritten), every commit of the branch counts as someone's."""
    port_commit, after = find_port_commit(git, st, tip)
    pushed = git.resolve(f"refs/remotes/{REMOTE}/{st.port_branch}")
    if pushed and git.is_ancestor(tip, pushed):
        return []
    if port_commit is None:
        return git.out("log", "--reverse", "--format=%h %s", f"{st.target}..{tip}").splitlines()
    return after


def _running(git: Git) -> PortState:
    st = state.load(git.git_dir())
    if st is None:
        raise PortError("no port is running here (`port.py start <tag>` begins one)")
    return st


def _write_summary(opts: Options, markdown: str) -> None:
    append_summary(opts.summary, markdown)
