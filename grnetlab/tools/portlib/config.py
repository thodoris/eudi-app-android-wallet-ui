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
"""Reads grnetlab/upstream-paths.toml and grnetlab/upstream-base.toml (from text, so callers
choose the commit), and rewrites the base file for a port. Path globs follow the guard's rules:
the same function decides what is ours for both."""

from __future__ import annotations

import importlib.util
import re
import sys
import tomllib
from functools import cache
from pathlib import Path

from .model import Base, Hook, PathsConfig, PortError, Watch

PATHS_FILE = "grnetlab/upstream-paths.toml"
BASE_FILE = "grnetlab/upstream-base.toml"


@cache
def _guard():
    """The guard module, loaded from its file as the session hooks load it."""
    path = Path(__file__).resolve().parent.parent / "guard.py"
    loaded = sys.modules.get("guard")
    if loaded is not None and Path(getattr(loaded, "__file__", "")).resolve() == path:
        return loaded
    spec = importlib.util.spec_from_file_location("guard", path)
    module = importlib.util.module_from_spec(spec)
    sys.modules["guard"] = module  # its dataclasses look their module up while it loads
    spec.loader.exec_module(module)
    return module


def matches(path: str, patterns) -> bool:
    return _guard().matches(path, patterns)


def parse_paths(text: str) -> PathsConfig:
    try:
        data = tomllib.loads(text)
    except tomllib.TOMLDecodeError as e:
        raise PortError(f"{PATHS_FILE}: {e}") from e
    try:
        return PathsConfig(
            own=tuple(data["own"]["paths"]),
            hooks=tuple(Hook(id=h["id"], path=h["path"], anchor=h.get("anchor", ""),
                             status=h.get("status", "planned")) for h in data.get("hook", [])),
            edits=tuple(e["path"] for e in data.get("edit", [])),
            watches=tuple(Watch(path=w["path"], ours=w.get("ours", "")) for w in data.get("watch", [])),
        )
    except (KeyError, TypeError) as e:
        raise PortError(f"{PATHS_FILE}: missing or malformed entry ({e})") from e


def parse_base(text: str) -> Base:
    try:
        data = tomllib.loads(text)
        base = Base(tag=data["base_tag"], commit=data["base_commit_id"])
    except (tomllib.TOMLDecodeError, KeyError) as e:
        raise PortError(f"{BASE_FILE}: needs base_tag and base_commit_id ({e})") from e
    if not re.fullmatch(r"[0-9a-f]{40}", base.commit):
        raise PortError(f"{BASE_FILE}: base_commit_id is not a full commit id")
    return base


def rewrite_base(text: str, new: Base) -> str:
    """The base file with its two values replaced; everything else (comments) kept."""
    out, done = [], set()
    for line in text.splitlines(keepends=True):
        key = line.split("=", 1)[0].strip() if "=" in line and not line.lstrip().startswith("#") else None
        if key == "base_tag":
            out.append(f'base_tag = "{new.tag}"\n')
            done.add(key)
        elif key == "base_commit_id":
            out.append(f'base_commit_id = "{new.commit}"\n')
            done.add(key)
        else:
            out.append(line)
    result = "".join(out)
    if done != {"base_tag", "base_commit_id"} or parse_base(result) != new:
        raise PortError(f"{BASE_FILE}: could not rewrite the base safely")
    return result
