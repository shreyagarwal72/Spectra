#!/usr/bin/env python3
"""Release helpers shared by CI (see AGENTS.md for the version rules).

  git tag | python3 scripts/release_tags.py prev-tag <version>   -> tag to start the commit list from
  git tag | python3 scripts/release_tags.py betas <version>      -> beta versions to fold into a stable release's notes

Versions: from 2.0 onward `X.Y` is stable and `X.Y.Z` is beta; releases before 2.0 are always stable.
"""
import pathlib
import re
import sys

RELEASE_NOTES_DIR = "release-notes"


def parse(version):
    m = re.match(r"^v?(\d+)\.(\d+)(?:\.(\d+))?$", version.strip())
    if not m:
        return None
    return int(m.group(1)), int(m.group(2)), int(m.group(3) or 0), 3 if m.group(3) is not None else 2


def key(version):
    p = parse(version)
    return p[:3] if p else None


def is_beta(version):
    p = parse(version)
    return bool(p) and p[3] == 3 and p[0] >= 2


def previous_tag(current, tags, stable_only):
    """Highest tag strictly below `current`. The current version's own (moved) tag and anything newer are ignored."""
    cur = key(current)
    best = None
    for t in tags:
        k = key(t)
        if k is None or k >= cur or (stable_only and is_beta(t)):
            continue
        if best is None or k > key(best):
            best = t
    return best


def betas_between(current, tags, note_versions):
    """Betas above the previous stable release and below `current`, oldest first. Empty unless `current` is stable."""
    if is_beta(current):
        return []
    prev = previous_tag(current, tags, stable_only=True)
    low = key(prev) if prev else (0, 0, 0)
    cur = key(current)
    found = {v.lstrip("v") for v in note_versions if is_beta(v) and low < key(v) < cur}
    return sorted(found, key=key)


def _note_versions():
    return [p.stem.lstrip("v") for p in pathlib.Path(RELEASE_NOTES_DIR).glob("v*.md")]


if __name__ == "__main__":
    if len(sys.argv) != 3 or sys.argv[1] not in ("prev-tag", "betas"):
        sys.exit(__doc__)
    cmd, version = sys.argv[1], sys.argv[2]
    tags = [t.strip() for t in sys.stdin.read().split() if t.strip()]
    if cmd == "prev-tag":
        print(previous_tag(version, tags, stable_only=not is_beta(version)) or "")
    else:
        print("\n".join(betas_between(version, tags, _note_versions())))
