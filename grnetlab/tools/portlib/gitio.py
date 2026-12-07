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
"""The only module that runs git. Every call has a time limit; a call that runs out of time
raises NoAnswer, never a FAIL. History-changing calls run with fixed settings, so the user's
git configuration cannot change what a port does."""

from __future__ import annotations

import os
import re
import subprocess
from dataclasses import dataclass
from pathlib import Path

from .model import Commit, NoAnswer, PortError

MIN_GIT = (2, 45)  # merge-tree --write-tree --merge-base, rebase --empty=stop

# Settings that silently change a rebase, fixed for every run (whatever the user's config says).
FIXED = (
    "-c", "rebase.autoSquash=false",
    "-c", "rebase.updateRefs=false",   # other branches pointing into the series stay put
    "-c", "rebase.autoStash=false",
    "-c", "merge.conflictStyle=zdiff3",
    "-c", "rerere.enabled=true",       # remember each resolution ...
    "-c", "rerere.autoUpdate=false",   # ... but never stage a replayed one unread
)

PATCH_RE = re.compile(r"^Patch: ([a-z0-9]+(?:-[a-z0-9]+)*)$", re.M)
LOCAL_TIMEOUT = 120
NETWORK_TIMEOUT = 60


@dataclass(frozen=True)
class Entry:
    mode: str
    oid: str


class Git:
    def __init__(self, repo: Path, env: dict[str, str] | None = None):
        self.repo = repo
        self.env = {**os.environ, **(env or {}), "GIT_TERMINAL_PROMPT": "0", "LC_ALL": "C"}

    # --- running -----------------------------------------------------------------------------

    def run(self, *args: str, check: bool = True, timeout: float = LOCAL_TIMEOUT,
            stdin: str | None = None, env: dict[str, str] | None = None,
            fixed: bool = False) -> subprocess.CompletedProcess[str]:
        cmd = ["git", *(FIXED if fixed else ()), *args]
        stdin_kw = {"input": stdin} if stdin is not None else {"stdin": subprocess.DEVNULL}
        try:
            result = subprocess.run(cmd, cwd=self.repo, capture_output=True, text=True,
                                    timeout=timeout, env={**self.env, **(env or {})}, **stdin_kw)
        except subprocess.TimeoutExpired as e:
            raise NoAnswer(f"git {' '.join(args[:3])}: no answer within {timeout:g} s") from e
        if check and result.returncode != 0:
            raise PortError(f"git {' '.join(args)}: "
                            f"{result.stderr.strip() or result.stdout.strip()}")
        return result

    def out(self, *args: str, **kw) -> str:
        return self.run(*args, **kw).stdout.strip()

    # --- facts -------------------------------------------------------------------------------

    def version(self) -> tuple[int, int]:
        m = re.search(r"(\d+)\.(\d+)", self.out("version"))
        return (int(m[1]), int(m[2])) if m else (0, 0)

    def toplevel(self) -> Path:
        return Path(self.out("rev-parse", "--show-toplevel"))

    def git_dir(self) -> Path:
        return Path(self.out("rev-parse", "--absolute-git-dir"))

    def resolve(self, rev: str) -> str | None:
        r = self.run("rev-parse", "-q", "--verify", f"{rev}^{{commit}}", check=False)
        return r.stdout.strip() if r.returncode == 0 else None

    def must(self, rev: str) -> str:
        sha = self.resolve(rev)
        if not sha:
            raise PortError(f"{rev}: no such commit here")
        return sha

    def tree(self, rev: str) -> str:
        return self.out("rev-parse", f"{rev}^{{tree}}")

    def is_ancestor(self, a: str, b: str) -> bool:
        return self.run("merge-base", "--is-ancestor", a, b, check=False).returncode == 0

    def tags_pointing_at(self, sha: str) -> list[str]:
        return self.out("tag", "--points-at", sha).split()

    def current_branch(self) -> str | None:
        r = self.run("symbolic-ref", "-q", "--short", "HEAD", check=False)
        return r.stdout.strip() or None

    def head(self) -> str:
        return self.must("HEAD")

    def is_clean(self) -> bool:
        return self.out("status", "--porcelain", "--untracked-files=no") == ""

    def rebase_in_progress(self) -> bool:
        d = self.git_dir()
        return (d / "rebase-merge").exists() or (d / "rebase-apply").exists()

    def conflicted_files(self) -> list[str]:
        return self.out("diff", "--name-only", "--diff-filter=U").splitlines()

    def commits(self, base: str, tip: str) -> list[Commit]:
        """The commits in base..tip, oldest first, with their paths."""
        out = self.run("log", "--reverse", "--format=%H%x00%P%x00%B%x01", f"{base}..{tip}").stdout
        commits = []
        for record in out.split("\x01"):
            record = record.lstrip("\n")
            if not record:
                continue
            sha, parents, message = record.split("\x00", 2)
            message = message.rstrip("\n") + "\n"
            ids = PATCH_RE.findall(message)
            commits.append(Commit(
                sha=sha, parents=tuple(parents.split()), subject=message.splitlines()[0],
                message=message, patch_id=ids[-1] if ids else None, paths=self.paths(sha)))
        return commits

    def paths(self, sha: str) -> frozenset[str]:
        out = self.out("diff-tree", "--no-commit-id", "--no-renames", "--name-only", "-r",
                       "--root", sha)
        return frozenset(out.splitlines())

    def ls_tree(self, rev: str) -> dict[str, Entry]:
        entries = {}
        for line in self.run("ls-tree", "-r", "--full-tree", "-z", rev).stdout.split("\0"):
            if not line:
                continue
            meta, path = line.split("\t", 1)
            mode, _type, oid = meta.split()
            entries[path] = Entry(mode, oid)
        return entries

    def resolve_path(self, rev: str, path: str) -> str | None:
        """The object id of a file or folder at rev, or None when it is not there."""
        r = self.run("rev-parse", "-q", "--verify", f"{rev}:{path}", check=False)
        return r.stdout.strip() if r.returncode == 0 else None

    def show(self, rev: str, path: str) -> str | None:
        r = self.run("show", f"{rev}:{path}", check=False)
        return r.stdout if r.returncode == 0 else None

    def names_changed(self, a: str, b: str) -> list[str]:
        return self.out("diff", "--no-renames", "--name-only", a, b).splitlines()

    def rename_of(self, a: str, b: str, path: str) -> str | None:
        """Where `path` went between a and b, if git sees a rename."""
        for line in self.out("diff", "-M", "--name-status", a, b).splitlines():
            parts = line.split("\t")
            if parts[0].startswith("R") and parts[1] == path:
                return parts[2]
        return None

    def range_diff(self, old: str, new: str) -> str:
        return self.out("range-diff", "--no-color", old, new, check=False)

    def message_of(self, sha: str) -> str:
        return self.out("log", "-1", "--format=%B", sha) + "\n"

    # --- making commits without touching the working tree ---------------------------------

    def merge_tree(self, base: str, ours: str, theirs: str) -> str | None:
        """The tree of `theirs`'s change applied on `ours`, or None on a conflict."""
        r = self.run("merge-tree", "--write-tree", "--no-messages", f"--merge-base={base}",
                     ours, theirs, check=False)
        if r.returncode == 0:
            return r.stdout.split()[0]
        if r.returncode == 1:
            return None
        raise PortError(f"git merge-tree: {r.stderr.strip()}")

    def commit_tree(self, tree: str, parent: str, message: str, like: str) -> str:
        """A new commit with `like`'s author and message `message`."""
        author = self.out("log", "-1", "--format=%an%x00%ae%x00%aI", like).split("\x00")
        return self.out("commit-tree", tree, "-p", parent, stdin=message, env={
            "GIT_AUTHOR_NAME": author[0], "GIT_AUTHOR_EMAIL": author[1],
            "GIT_AUTHOR_DATE": author[2]})

    def add_trailer(self, message: str, key: str, value: str) -> str:
        return self.out("interpret-trailers", "--trailer", f"{key}: {value}", stdin=message) + "\n"

    def update_ref(self, ref: str, new: str, old: str | None = None) -> None:
        args = ["update-ref", "-m", "grnetlab port", ref, new]
        if old is not None:
            args.append(old)
        self.run(*args)

    def delete_branch(self, name: str) -> None:
        self.run("branch", "-D", name)

    def checkout(self, ref: str) -> None:
        self.run("checkout", "-q", ref)

    # --- the move (the only step that needs the working tree) -----------------------------

    def rebase_onto(self, target: str, old_base: str, branch: str) -> tuple[bool, str]:
        """(finished, git's output). Not finished: stopped at a conflict or an empty commit."""
        # --empty=stop: a commit upstream already has stops the move instead of vanishing.
        # (--reapply-cherry-picks: with <old_base> as upstream git finds no such commit to drop
        # anyway; kept, so nothing depends on how git looks for them.)
        r = self.run("rebase", "--empty=stop", "--reapply-cherry-picks", "--no-autosquash",
                     "--onto", target, old_base, branch, fixed=True, check=False, timeout=600)
        return r.returncode == 0 and not self.rebase_in_progress(), r.stdout + r.stderr

    def rebase_continue(self) -> tuple[bool, str]:
        r = self.run("rebase", "--continue", fixed=True, check=False, timeout=600,
                     env={"GIT_EDITOR": "true"})
        return r.returncode == 0 and not self.rebase_in_progress(), r.stdout + r.stderr

    def rebase_abort(self) -> None:
        self.run("rebase", "--abort", fixed=True)

    # --- remotes ----------------------------------------------------------------------------

    def fetch(self, remote: str, *refspecs: str, prune: bool = False) -> None:
        self.run("fetch", "-q", "--no-tags", *(("--prune",) if prune else ()), remote, *refspecs,
                 timeout=NETWORK_TIMEOUT)

    def remote_tip(self, remote: str, ref: str) -> str | None:
        out = self.out("ls-remote", remote, ref, timeout=NETWORK_TIMEOUT)
        return out.split()[0] if out else None
