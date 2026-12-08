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
"""The port's report: proofs (the gate) and sections for reading (not a gate), as terminal text
and as Markdown for a CI run's summary."""

from __future__ import annotations

import sys
from dataclasses import dataclass, field
from pathlib import Path

from .model import ExitCode, Proof, Status
from .proofs import worst


@dataclass
class Report:
    title: str
    proofs: list[Proof] = field(default_factory=list)
    sections: list[tuple[str, list[str]]] = field(default_factory=list)  # (heading, lines)
    details: list[tuple[str, str]] = field(default_factory=list)          # (heading, long text)

    def section(self, heading: str, lines: list[str]) -> None:
        if lines:
            self.sections.append((heading, lines))

    @property
    def status(self) -> Status:
        return worst(self.proofs) if self.proofs else Status.SKIP

    @property
    def exit_code(self) -> ExitCode:
        return {Status.PASS: ExitCode.DONE, Status.FAIL: ExitCode.FAILED}.get(
            self.status, ExitCode.INCOMPLETE)

    def text(self) -> str:
        out = [self.title]
        for p in self.proofs:
            out.append(f"{p.status.value:9}  {p.name}")
            out.extend(f"           - {n}" for n in p.notes)
        for heading, lines in self.sections:
            out.append(f"\n{heading} (report, not a gate):")
            out.extend(f"  {line}" for line in lines)
        for heading, text in self.details:
            out.append(f"\n{heading}:")
            out.extend(f"  {line}" for line in text.splitlines())
        return "\n".join(out) + "\n"

    def markdown(self) -> str:
        out = [f"### {self.title}", "", "| Proof | Result | Notes |", "| --- | --- | --- |"]
        for p in self.proofs:
            notes = "<br>".join(n.replace("|", "\\|") for n in p.notes)
            out.append(f"| {p.name} | {p.status.value} | {notes} |")
        out.append("\nSKIP did not run and NO ANSWER did not finish: neither is a PASS.")
        for heading, lines in self.sections:
            out.append(f"\n**{heading}** (report, not a gate)\n")
            out.extend(f"- {line}" for line in lines)
        for heading, text in self.details:
            out.append(f"\n<details><summary>{heading}</summary>\n\n```\n{text}\n```\n</details>")
        return "\n".join(out) + "\n"


def append_summary(path: Path | None, markdown: str) -> None:
    """Appends to the --summary file (CI: the run's summary). A file that cannot be written
    gets a warning, never an exception: the report is already on the screen, and a second
    error must not change the run's exit code."""
    if path is None:
        return
    try:
        with Path(path).open("a", encoding="utf-8") as f:
            f.write(markdown)
    except OSError as e:
        print(f"port: --summary {path}: cannot write ({e}); the report is above", file=sys.stderr)
