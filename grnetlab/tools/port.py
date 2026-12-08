#!/usr/bin/env python3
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
"""The port routine: moves our series onto a new upstream release and proves nothing of ours
was lost (grnetlab/docs/PORT-ROUTINE.md; ADR-0001). git only: it never runs Gradle."""

from __future__ import annotations

import argparse
import importlib
import sys
import traceback
from pathlib import Path

# portlib sits next to this file; loaded by name, so it is found however port.py is started.
sys.path.insert(0, str(Path(__file__).resolve().parent))
steps = importlib.import_module("portlib.steps")
Git = importlib.import_module("portlib.gitio").Git
append_summary = importlib.import_module("portlib.report").append_summary
_model = importlib.import_module("portlib.model")
ExitCode, NoAnswer, PortError = _model.ExitCode, _model.NoAnswer, _model.PortError

EPILOG = """\
A port, step by step (grnetlab/docs/PORT-ROUTINE.md), in a terminal or a Claude Code session:
while the move is stopped the session hooks' script is usually not in the working tree, and the
hooks print "grnetlab hooks: SKIP ..." instead of helping. After continue or abort, start a new
session in this repository, so that its hooks are loaded again.
  port.py start 'Wallet/Demo_Version=2027.01.45-Demo_Build=45'
      tidies the series (proven: same tree), moves it onto the release in port/<version>,
      proves the result, and makes the port commit
  ... on a conflict it stops (exit 3): resolve each file, `git add` it, then `continue`
  From `start` on, run the commands by the run's own copy of the tools, whatever is checked
  out (at a conflict grnetlab/tools/ is usually not there):
  python3 .git/grnetlab-port/tools/port.py continue
  port.py publish        the proofs again, the old branch unchanged on origin, the next steps
  port.py check --late   after the merge and the default-branch switch: work merged into the
                         old branch since the port started; when none and the merge is there,
                         the port is finished (state and copy removed)

When something goes wrong:
  port.py abort          undoes this run: the rebase, the local port/ branch, the state file
                         and the copy. origin is never touched. Then `start` again.
  port.py check          the proofs again, at any time after the move
  A proof FAILs: no port commit; `abort`, then `start` again. A wrong resolution git fills in
  from its memory: `git rerere forget <file>`, correct it, then `git add`; without the forget,
  git keeps the wrong one (PORT-ROUTINE.md, 'A proof fails').
  The old tip is in the state file (.git/grnetlab-port/state.json) and, once committed, in the
  port commit's `Ported-From:` line.

Without touching anything (a throwaway clone):
  port.py dry-run --onto upstream/main                  a rehearsal onto upstream's main;
                                                        "Port due" when a newer release tag
                                                        is here
  port.py dry-run --onto <tag> --keep /tmp/x            keeps the clone: resolve there, then
                                                        the `continue` command it prints

Exit codes: 0 done (every proof PASS); 1 a proof FAILed; 2 cannot run (usage, a
precondition); 3 stopped at a conflict; 4 incomplete (a proof is SKIP or NO ANSWER, never a
PASS). Tests: grnetlab/tools/test_port_plan.py, grnetlab/tools/test_port.py.
"""


def parse_retire(values: list[str]) -> dict[str, str]:
    retired = {}
    for value in values:
        pid, sep, reason = value.partition("=")
        if not sep or not pid or not reason.strip():
            raise PortError(f"--retire {value}: give <patch-id>=<reason>")
        retired[pid.strip()] = reason.strip()
    return retired


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(
        prog="port.py", description=__doc__, epilog=EPILOG,
        formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = parser.add_subparsers(dest="command", required=True)
    report = argparse.ArgumentParser(add_help=False)
    report.add_argument("--summary", type=Path,
                        help="also append the report as Markdown here (CI: $GITHUB_STEP_SUMMARY)")

    p = sub.add_parser("start", parents=[report], help="tidy, move onto a release, prove, commit")
    p.add_argument("tag", help="the upstream release tag, e.g. Wallet/Demo_Version=...-Demo_Build=45")
    p.add_argument("--parked", action="append", default=[], metavar="BRANCH",
                   help="a feat/ branch on origin left out of this port on purpose (repeatable)")
    p.add_argument("--retire", action="append", default=[], metavar="ID=REASON",
                   help="drop a Patch id on purpose: a hook upstream took, a dropped experiment")
    sub.add_parser("continue", parents=[report],
                   help="after resolving a conflict: finish the move and prove it")
    p = sub.add_parser("check", parents=[report], help="the proofs again")
    p.add_argument("--late", action="store_true",
                   help="after the default-branch switch: work merged into the old branch since")
    sub.add_parser("publish", parents=[report],
                   help="the proofs, the old branch unchanged on origin, the next steps")
    sub.add_parser("abort", help="undo this run (local only)")
    p = sub.add_parser("dry-run", parents=[report], help="the whole port in a throwaway clone")
    p.add_argument("--onto", required=True, help="a release tag, or any commit (upstream/main)")
    p.add_argument("--from", dest="from_rev", help="the series tip (default: origin's newest release)")
    p.add_argument("--keep", type=Path, help="keep the clone in this (empty) folder")
    p.add_argument("--retire", action="append", default=[], metavar="ID=REASON",
                   help="as for start: leave out this Patch id (a hook upstream took)")
    args = parser.parse_args(argv)

    try:
        git = Git(Path.cwd())
        git = Git(git.toplevel())
        opts = steps.Options(summary=getattr(args, "summary", None))
        if args.command == "start":
            opts.parked, opts.retired = args.parked, parse_retire(args.retire)
            return steps.start(git, f"refs/tags/{args.tag.removeprefix('refs/tags/')}", opts, print)
        if args.command == "continue":
            return steps.resume(git, opts, print)
        if args.command == "check":
            return steps.check(git, opts, print, late=args.late)
        if args.command == "publish":
            return steps.publish(git, opts, print)
        if args.command == "abort":
            return steps.abort(git, print)
        opts.retired, opts.from_rev = parse_retire(args.retire), args.from_rev
        return steps.dry_run(git, args.onto, opts, args.keep, print)
    except PortError as e:
        print(f"port: {e}", file=sys.stderr)
        _summary_line(args, "port: cannot run (exit 2)", str(e))
        return ExitCode.CANNOT_RUN
    except NoAnswer as e:
        print(f"port: NO ANSWER: {e}", file=sys.stderr)
        _summary_line(args, "port: NO ANSWER (exit 4)", str(e))
        return ExitCode.INCOMPLETE
    except Exception:  # a bug: say so, and never let it read as a FAIL (exit 1)
        traceback.print_exc()
        print("port: stopped on an unexpected error (a bug in port.py); nothing was proven. "
              "`port.py check` shows where the port stands.", file=sys.stderr)
        _summary_line(args, "port: stopped on an unexpected error (exit 4)",
                      "a bug in port.py; nothing was proven. The run's log shows it.")
        return ExitCode.INCOMPLETE


def _summary_line(args: argparse.Namespace, title: str, detail: str) -> None:
    """Why the run stopped, also in the --summary file (CI: the run's summary), so a refused
    drift run does not leave an empty or misleading summary."""
    append_summary(getattr(args, "summary", None), f"\n**{title}**\n\n```\n{detail}\n```\n")


if __name__ == "__main__":
    sys.exit(main())
