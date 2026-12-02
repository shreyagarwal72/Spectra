#!/usr/bin/env python3
"""
update_changelog_js.py — called by CI after generating /tmp/release_notes.md.

Usage:
    python3 scripts/update_changelog_js.py <version> <date YYYY-MM-DD>

What it does:
  1. Reads the generated markdown from /tmp/release_notes.md
  2. Finds the EMBEDDED array in spectra-site/changelog.js
  3. Prepends a new entry for the given version (skips if already present)
  4. Writes the updated file back in-place

The site's changelog page fetches live from GitHub Releases at runtime;
this only updates the offline fallback shown when GitHub is unreachable.
"""

import sys, re, pathlib, json

def md_to_js_string(md: str) -> str:
    """Escape a markdown string for embedding as a JS string literal."""
    return md.replace("\\", "\\\\").replace('"', '\\"').replace("\n", "\\n")

def build_entry(version: str, date: str, md_body: str, repo: str) -> str:
    url = f'https://github.com/" + REPO + "/releases/tag/v{version}'
    body_js = md_to_js_string(md_body.strip())
    return (
        f'  {{\n'
        f'    version: "{version}", date: "{date}", url: "{url}",\n'
        f'    body: "{body_js}"\n'
        f'  }}'
    )

def main():
    if len(sys.argv) < 3:
        print("Usage: update_changelog_js.py <version> <date YYYY-MM-DD>")
        sys.exit(1)

    version = sys.argv[1].lstrip("v")
    date    = sys.argv[2]
    notes_path = pathlib.Path("/tmp/release_notes.md")
    js_path    = pathlib.Path("spectra-site/changelog.js")

    if not notes_path.exists():
        print("ERROR: /tmp/release_notes.md not found — run changelog generation first")
        sys.exit(1)

    md_body = notes_path.read_text()
    js      = js_path.read_text()

    # Extract the REPO constant from the file
    repo_m = re.search(r'var REPO\s*=\s*"([^"]+)"', js)
    repo   = repo_m.group(1) if repo_m else "shreyagarwal72/Spectra"

    # Bail out if this version is already embedded
    if f'version: "{version}"' in js:
        print(f"v{version} is already in EMBEDDED — skipping update")
        return

    new_entry = build_entry(version, date, md_body, repo)

    # Inject the new entry at the top of the EMBEDDED array
    # Pattern: `var EMBEDDED = [{`  →  insert new entry before the first existing one
    pattern = r'(// EMBEDDED[^\n]*\n\s*var EMBEDDED\s*=\s*\[)'
    # Use a function so backslashes in the entry (\\n, \\") are inserted literally, not expanded by re.sub.
    updated, n = re.subn(pattern, lambda m: m.group(1) + new_entry + ',\n', js, count=1)

    if n == 0:
        # Fallback: match plain `var EMBEDDED = [{`
        pattern2 = r'(var EMBEDDED\s*=\s*\[)\{'
        updated, n = re.subn(pattern2, lambda m: m.group(1) + new_entry + ',\n  {', js, count=1)

    if n == 0:
        print("ERROR: Could not locate EMBEDDED array in changelog.js — no changes made")
        sys.exit(1)

    js_path.write_text(updated)
    print(f"✅ Prepended v{version} entry to spectra-site/changelog.js EMBEDDED fallback")

if __name__ == "__main__":
    main()
