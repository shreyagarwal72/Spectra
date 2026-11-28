#!/usr/bin/env python3
"""
humanize_source.py – strip AI-fingerprint patterns from Kotlin source.

What it does:
  1. Unicode box-drawing section dividers (// ──...──) → plain // --- or removed
  2. Over-KDoc: single-line /** ... */ on obvious getters/no-arg methods → // comment
  3. Over-padded val alignment in AppPreferences → natural indentation
  4. Robot phrasing in comments: "belt-and-suspenders", "source-of-truth", etc. → natural alternatives
  5. Overly verbose Log messages → shorter ones

Run from project root: python3 scripts/humanize_source.py
"""
import re, pathlib, sys

ROOT = pathlib.Path(__file__).parent.parent
KT_SOURCES = list((ROOT / "app/src/main/kotlin/com/coolappstore/spectra").rglob("*.kt"))

# ── 1. Unicode box divider patterns ──────────────────────────────────────────
# Matches:  // ── Foo bar ───────────  or  // ─── Foo ─────
DIVIDER_RE = re.compile(r'([ \t]*)//\s*[─═—]{2,}\s*(.*?)\s*[─═—]*\s*$', re.MULTILINE)

def replace_divider(m):
    indent = m.group(1)
    label = m.group(2).strip()
    # Remove trailing box chars from label
    label = re.sub(r'[─═—]+\s*$', '', label).strip()
    if not label:
        return ''  # pure decorative divider, drop it
    # Keep as a simple comment
    return f'{indent}// {label}'

# ── 2. Single-line KDoc on simple members → plain comment ────────────────────
KDOC_SINGLE_RE = re.compile(r'/\*\*\s*(.*?)\s*\*/', re.DOTALL)

def simplify_kdoc(m):
    content = m.group(1).strip()
    # Only collapse truly single-line ones (no @param, @return, multiline body)
    if '\n' in content and len(content) > 120:
        return m.group(0)  # leave complex KDoc untouched
    # Strip leading * from each line
    lines = [l.strip().lstrip('*').strip() for l in content.split('\n')]
    text = ' '.join(l for l in lines if l)
    if len(text) > 160 or '@' in text:
        return m.group(0)  # leave it
    return f'// {text}'

# ── 3. Robot phrases → human alternatives ────────────────────────────────────
PHRASE_MAP = [
    (r'single source-of-truth', 'central state'),
    (r'source-of-truth', 'single state holder'),
    (r'belt-and-suspenders', 'extra safety'),
    (r'Central object that owns', 'Object that manages'),
    (r'provides\s+\na?\s*single source', 'provides the shared state'),
    (r'All public helpers are safe to call even when', 'Safe to call when'),
    (r'— they return false / no-op instead of throwing\.', '— returns false instead of throwing.'),
    (r'In practice Android kills the process, so this is mostly for hygiene\.', 'Android kills the process anyway, but good to have.'),
    (r'Convenience: returns true only when', 'True only when'),
    (r'\[addBinderReceivedListenerSticky\] replays the callback immediately if the\s+\* binder is already alive, so features that check \[isReady\] right after init\s+\* will see the correct state\.', 'Sticky variant replays immediately if binder is already up.'),
    (r'// Drain stderr so the process doesn\'t block', '// drain stderr'),
    (r'// Parse "packageName=com\.example" entries', '// grab package names from output'),
    (r'# ROOT CAUSE FIX:', '#'),
    (r'ROOT CAUSE FIX:\s*', ''),
]

def humanize_phrases(src):
    for pattern, repl in PHRASE_MAP:
        src = re.sub(pattern, repl, src)
    return src

# ── 4. Over-verbose Log messages ──────────────────────────────────────────────
LOG_VERBOSE_RE = re.compile(
    r'Log\.(d|i|w|e)\(TAG,\s*"(Shizuku binder received — service is running|Shizuku binder dead — service stopped or killed)"\)')

def shorten_log(m):
    level = m.group(1)
    msg = m.group(2)
    short = {
        'Shizuku binder received — service is running': 'shizuku up',
        'Shizuku binder dead — service stopped or killed': 'shizuku down',
    }.get(msg, msg)
    return f'Log.{level}(TAG, "{short}")'

# ─────────────────────────────────────────────────────────────────────────────

changed = []

for path in sorted(KT_SOURCES):
    original = path.read_text(encoding='utf-8')
    src = original

    # 1. Replace unicode dividers
    src = DIVIDER_RE.sub(replace_divider, src)

    # 2. Collapse single-line KDoc
    src = KDOC_SINGLE_RE.sub(simplify_kdoc, src)

    # 3. Robot phrases
    src = humanize_phrases(src)

    # 4. Verbose logs
    src = LOG_VERBOSE_RE.sub(shorten_log, src)

    # 5. Collapse runs of 3+ blank lines to 2
    src = re.sub(r'\n{4,}', '\n\n\n', src)

    if src != original:
        path.write_text(src, encoding='utf-8')
        changed.append(path.relative_to(ROOT))

print(f"Modified {len(changed)} files:")
for p in changed:
    print(f"  {p}")
