# Copyright 2026, mochi-compose contributors
# SPDX-License-Identifier: Apache-2.0

"""Fail when a public API from the latest release is removed or changed.

`apiCheck` only compares the code with the committed .api files, so running `apiDump` hides a break.
This script compares those files with the latest release tag. An approved break goes in
.github/api-breaks.txt. See docs/guide/api-stability.md.

Usage: python3 .github/scripts/check_api_compat.py [base tag] [new revision]
"""

import re
import subprocess
import sys
from pathlib import Path

APPROVED = Path(".github/api-breaks.txt")


def git(*args):
    return subprocess.check_output(["git", *args]).decode("utf-8")


def latest_release():
    tags = [t for t in git("tag", "--merged", "HEAD", "--list", "v*").split() if re.fullmatch(r"v\d+\.\d+\.\d+", t)]
    # A tag on HEAD is the release being published, so compare it with the one before.
    tags = [t for t in tags if t not in git("tag", "--points-at", "HEAD").split()]
    if not tags:
        raise SystemExit("No release tag found. Fetch tags first: git fetch --tags")
    return max(tags, key=lambda t: tuple(map(int, t[1:].split("."))))


def api_name(member):
    """Name without parameters or the suffix added for value classes."""
    return re.split(r"-| \(|\(", member.split(" fun ")[-1])[0]


def parse(source, module, hidden, visible):
    """Map each public class to its header and members."""
    classes = {}
    current = None
    for line in source.splitlines():
        if line.startswith("\t") and current:
            # A hidden compatibility overload is compiled as synthetic. Callers built earlier still find it.
            member = line.strip()
            if " synthetic " in member and "$default " not in member and "DefaultConstructorMarker" not in member:
                member = member.replace(" synthetic ", " ")
                hidden.add((current, member))
            else:
                visible.add((current, api_name(member)))
                member = member.replace(" synthetic ", " ")
            # Compiler-made lambda holders and internal names are not callable API.
            if not re.search(r"\$mochi_\w+ ", member):
                classes[current][1].add(member)
        elif line.startswith("public") or line.startswith("protected"):
            header = line.rstrip(" {")
            name = re.search(r"(?:class|interface) (\S+)", header)[1]
            current = None if "ComposableSingletons$" in name else f"{module}: {name}"
            if current:
                classes[current] = (header, set())
    return classes


def snapshot(revision):
    """Read the Android API of every published module. revision None reads the working tree."""
    names = git("ls-files", "*.api") if revision is None else git("ls-tree", "-r", "--name-only", revision)
    result, hidden, visible = {}, set(), set()
    for name in names.splitlines():
        # The desktop target is Alpha, so only the Android snapshots are binding.
        if not name.endswith(".api") or "/desktop/" in name:
            continue
        source = Path(name).read_text(encoding="utf-8") if revision is None else git("show", f"{revision}:{name}")
        result.update(parse(source, name.split("/")[0], hidden, visible))
    # Hiding an API without a callable one of the same name breaks source code.
    orphans = {(owner, member) for owner, member in hidden if (owner, api_name(member)) not in visible}
    return result, orphans


def breaks(old, new):
    for name, (header, members) in sorted(old.items()):
        if name not in new:
            yield f"{name} | removed"
            continue
        new_header, new_members = new[name]
        if header != new_header:
            yield f"{name} | {header} -> {new_header}"
        for member in sorted(members - new_members):
            yield f"{name} | {member}"
        # Classes outside the library that implement this type would no longer compile.
        if " abstract " in header:
            for member in sorted(new_members - members):
                if " abstract " in member:
                    yield f"{name} | new abstract member: {member}"


base = sys.argv[1] if len(sys.argv) > 1 else latest_release()
revision = sys.argv[2] if len(sys.argv) > 2 else None
approved = set()
if APPROVED.exists():
    approved = {s for s in APPROVED.read_text(encoding="utf-8").splitlines() if s and not s.startswith("#")}

old, old_orphans = snapshot(base)
new, new_orphans = snapshot(revision)
found = list(breaks(old, new))
found += [f"{owner} | hidden without a replacement: {member}" for owner, member in sorted(new_orphans - old_orphans)]
rejected = [item for item in found if item not in approved]
if rejected:
    print(f"{len(rejected)} public API entries from {base} were removed or changed:\n")
    print("\n".join(rejected))
    raise SystemExit("\nKeep the old signature (see docs/guide/api-stability.md), or ask the maintainer to approve the break.")
print(f"Public API is compatible with {base}. Approved breaks: {len(found)}.")
