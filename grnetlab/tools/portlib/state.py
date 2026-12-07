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
"""What a running port remembers between commands: one JSON file inside the git folder
(`.git/grnetlab-port/state.json`), never committed, written atomically. The same folder holds
the run's copy of the tools (`tools/`); both go when the port ends or is aborted."""

from __future__ import annotations

import dataclasses
import json
import os
import shutil
from pathlib import Path

from .model import PortError, PortState

SCHEMA = 1


def folder(git_dir: Path) -> Path:
    return git_dir / "grnetlab-port"


def path(git_dir: Path) -> Path:
    return folder(git_dir) / "state.json"


def load(git_dir: Path) -> PortState | None:
    p = path(git_dir)
    if not p.exists():
        return None
    try:
        data = json.loads(p.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as e:
        raise PortError(f"{p}: unreadable ({e}); `port.py abort` cleans up") from e
    if data.get("schema") != SCHEMA:
        raise PortError(f"{p}: written by another version of port.py (schema {data.get('schema')})")
    try:
        return PortState(**data)
    except TypeError as e:
        raise PortError(f"{p}: unexpected content ({e})") from e


def save(git_dir: Path, state: PortState) -> None:
    p = path(git_dir)
    p.parent.mkdir(parents=True, exist_ok=True)
    tmp = p.with_suffix(".tmp")
    tmp.write_text(json.dumps(dataclasses.asdict(state), indent=2) + "\n", encoding="utf-8")
    os.replace(tmp, p)


def clear(git_dir: Path) -> None:
    p = path(git_dir)
    if p.exists():
        p.unlink()
    shutil.rmtree(folder(git_dir) / "tools", ignore_errors=True)
    if p.parent.exists() and not any(p.parent.iterdir()):
        p.parent.rmdir()
