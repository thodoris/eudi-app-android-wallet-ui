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
"""The port routine's data: plain, frozen values. No I/O here."""

from __future__ import annotations

import re
from dataclasses import dataclass, field
from enum import IntEnum, StrEnum


class PortError(Exception):
    """A precondition does not hold, or the input is not what the routine expects (exit 2)."""


class NoAnswer(Exception):
    """A command that needs the network or a long git run did not finish (exit 4)."""


class ExitCode(IntEnum):
    DONE = 0        # every required proof PASS
    FAILED = 1      # a proof FAILed
    CANNOT_RUN = 2  # usage, a precondition, a dirty tree
    CONFLICT = 3    # stopped at a conflict: resolve, then `continue`, or `abort`
    INCOMPLETE = 4  # a required proof is SKIP or NO ANSWER


class Status(StrEnum):
    PASS = "PASS"
    FAIL = "FAIL"
    SKIP = "SKIP"            # did not run; never counts as PASS
    NO_ANSWER = "NO ANSWER"  # started but did not finish (a timeout); never PASS or FAIL


@dataclass(frozen=True)
class Proof:
    name: str
    status: Status
    notes: tuple[str, ...] = ()


class Kind(IntEnum):
    """The order of the series (ADR-0001): changes to upstream files first, experiments last."""

    HOOK = 0      # touches an upstream file (a hook or a listed edit)
    PLATFORM = 1
    PILOT = 2     # grnetlab/pilots/
    DERIVED = 3   # grnetlab/derived/
    LAB = 4       # grnetlab/lab/


@dataclass(frozen=True)
class Commit:
    sha: str
    parents: tuple[str, ...]
    subject: str
    message: str
    patch_id: str | None
    paths: frozenset[str]


@dataclass(frozen=True)
class Hook:
    id: str
    path: str
    anchor: str
    status: str  # planned | in


@dataclass(frozen=True)
class Watch:
    path: str
    ours: str


@dataclass(frozen=True)
class PathsConfig:
    """What grnetlab/upstream-paths.toml says about where our work meets upstream's."""

    own: tuple[str, ...]
    hooks: tuple[Hook, ...]
    edits: tuple[str, ...]
    watches: tuple[Watch, ...]

    @property
    def upstream_paths(self) -> frozenset[str]:
        """The upstream files we may change: hook files and listed edits."""
        return frozenset(h.path for h in self.hooks) | frozenset(self.edits)


TAG_RE = re.compile(r"^Wallet/Demo_Version=(\d{4})\.(\d{2})\.(\d+)-Demo_Build=(\d+)$")


@dataclass(frozen=True)
class Release:
    """An upstream release tag, e.g. Wallet/Demo_Version=2026.12.44-Demo_Build=44."""

    tag: str
    version: str  # 2026.12.44
    build: int    # 44; upstream skipped some numbers, so never assume they are consecutive

    @staticmethod
    def parse(tag: str) -> Release | None:
        m = TAG_RE.match(tag)
        if not m:
            return None
        return Release(tag=tag, version=f"{m[1]}.{m[2]}.{m[3]}", build=int(m[4]))

    @property
    def branch(self) -> str:
        return f"grnetlab/{self.version}"

    @property
    def order(self) -> tuple[int, int, int, int]:
        """Sorts releases: the version's numbers, then the build."""
        year, month, number = (int(x) for x in self.version.split("."))
        return year, month, number, self.build


@dataclass(frozen=True)
class Base:
    """grnetlab/upstream-base.toml: the upstream release under our series."""

    tag: str
    commit: str


class Action(StrEnum):
    PICK = "pick"
    FIXUP = "fixup"  # fold into the commit before it; that commit's message stays


@dataclass(frozen=True)
class Step:
    action: Action
    commit: Commit
    add_patch: str | None = None  # a Patch: line this commit lacks (the one-time table)


@dataclass(frozen=True)
class TidyPlan:
    steps: tuple[Step, ...]
    notes: tuple[str, ...] = ()  # why a commit did not move or fold

    @property
    def commits_after(self) -> int:
        return sum(1 for s in self.steps if s.action is Action.PICK)


@dataclass
class PortState:
    """What a running port remembers between commands (`.git/grnetlab-port/state.json`)."""

    schema: int
    phase: str               # moving | moved | committed
    old_branch: str          # grnetlab/<version>
    old_tip: str
    old_base: str
    target: str
    target_ref: str
    target_tag: str | None
    port_branch: str
    tidy_tip: str
    reduced_tip: str
    return_to: str           # what HEAD was before `start`, for `abort`
    parked: list[str] = field(default_factory=list)
    retired: dict[str, str] = field(default_factory=dict)
    rerere: list[str] = field(default_factory=list)  # files a remembered resolution resolved
    tidy_notes: list[str] = field(default_factory=list)  # why a commit did not move or fold
    path_notes: list[str] = field(default_factory=list)  # listed upstream files gone, unchanged by us
    dry_run: bool = False
