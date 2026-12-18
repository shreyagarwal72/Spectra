"""Generate Spectra's Material 3 pill badges (same style as Petal's README badges).
Text is converted to vector paths with Google Sans Flex, so the SVGs need no fonts.
The Android, Kotlin and licence badges are copied from the m3-Markdown-Badges set
(GPL-3.0, https://github.com/ziadOUA/m3-Markdown-Badges) via Petal; only the Android
badge is re-lettered ("Android 12+").
Usage: pip install fonttools && python docs/readme/src/make-badges.py [path/to/petal/docs/readme/m3-badges]
"""
import re, shutil, sys
from pathlib import Path
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen

root = Path(__file__).resolve().parents[3]
out = root / "docs/readme/m3-badges"
src = Path(sys.argv[1]) if len(sys.argv) > 1 else out / "upstream"
font = instantiateVariableFont(
    TTFont(root / "app/src/main/res/font/google_sans_flex_variable.ttf"),
    {"wght": 700, "wdth": 100, "opsz": 18, "GRAD": 0, "ROND": 0, "slnt": 0})
gs, cmap, upm = font.getGlyphSet(), font.getBestCmap(), font["head"].unitsPerEm
SIZE = 19.5

def text_path(s, x, baseline=21.6):
    sc, cx, d = SIZE / upm, x, []
    for ch in s:
        g = cmap[ord(ch)]
        pen = SVGPathPen(gs)
        gs[g].draw(TransformPen(pen, (sc, 0, 0, -sc, cx, baseline)))
        d.append(pen.getCommands())
        cx += gs[g].width * sc
    return " ".join(d), cx - x

ICONS = {  # 24x24 viewBox; C = foreground, P = background
 "sparkle": '<path fill="C" d="M12 2c.6 5.4 4.6 9.4 10 10-5.4.6-9.4 4.6-10 10-.6-5.4-4.6-9.4-10-10 5.400-.6 9.400-4.600 10-10z"/>',
 "shizuku": '<path fill="C" d="M13.5 1 4 13.5h6.2L9 23l10-13h-6.5z"/>',
 "terminal": '<rect x="2.5" y="3.5" width="19" height="17" rx="4" fill="none" stroke="C" stroke-width="2.2"/><path d="M7 9.5l3 2.5-3 2.5M12.5 15h4.5" fill="none" stroke="C" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/>',
 "store": '<path fill="C" d="M4 3h16l1.5 5.5c0 1.7-1.3 3-3 3-1.1 0-2-.5-2.5-1.3-.5.8-1.4 1.3-2.5 1.3h-1c-1.1 0-2-.5-2.5-1.3-.5.8-1.4 1.3-2.5 1.3-1.7 0-3-1.3-3-3L4 3z"/><path fill="C" d="M5 13.4V20c0 .6.4 1 1 1h12c.6 0 1-.4 1-1v-6.6c-.3.1-.6.1-.9.1-1 0-1.9-.4-2.600-1-.7.600-1.600 1-2.600 1h-1c-1 0-1.900-.4-2.600-1-.7.600-1.600 1-2.600 1-.3 0-.6 0-.9-.1z"/>',
 "send": '<path fill="C" d="M21.6 3.2 2.800 10.500c-.9.4-.9 1.200 0 1.500l4.700 1.500 1.800 5.600c.2.600.9.800 1.400.4l2.600-2.200 4.800 3.500c.7.5 1.500.1 1.700-.8l3-15.600c.2-1-.5-1.600-1.200-1.200zM8.600 13l9.700-6.100-7.700 7.200-.3 3.400L8.600 13z"/>',
 "pr": '<g fill="none" stroke="C" stroke-width="2.2" stroke-linecap="round"><circle cx="6" cy="5.5" r="2.5"/><circle cx="6" cy="18.5" r="2.5"/><circle cx="18" cy="18.5" r="2.5"/><path d="M6 8v8M18 16V9.5a3 3 0 0 0-3-3h-3M14.5 3.5l-3 3 3 3"/></g>',
 "bug": '<g fill="none" stroke="C" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><rect x="7" y="8" width="10" height="13" rx="5"/><path d="M9 8a3 3 0 0 1 6 0M3 13h4M17 13h4M4 19l3-2M20 19l-3-2M4 7l3 2M20 7l-3 2M12 12v5"/></g>',
}
# name: (label, icon, background, foreground)  -- Petal's M3 tonal palette
BADGES = {
 "m3e": ("Material 3 Expressive", "sparkle", "#D7CCFF", "#2A1A78"),
 "shizuku": ("Shizuku ready", "shizuku", "#FFD9A3", "#4A2800"),
 "root": ("Root supported", "terminal", "#BDC7DA", "#27313F"),
 "orion": ("Orion Store", "store", "#A9E2FF", "#00334D"),
 "telegram": ("Telegram", "send", "#A9E2FF", "#00334D"),
 "issues": ("Report a bug", "bug", "#FFD9A3", "#4A2800"),
 "prs": ("PRs welcome", "pr", "#FFB3CC", "#5C0A2D"),
}
PAD, ICO, GAP = 14, 18, 8

def pill(label, icon_markup, bg, fg):
    d, w = text_path(label, PAD + ICO + GAP)
    total = round(PAD + ICO + GAP + w + PAD + 2, 1)
    ic = icon_markup.replace('"C"', f'"{fg}"').replace('"P"', f'"{bg}"')
    return total, (f'<svg width="{total}" height="30" viewBox="0 0 {total} 30" fill="none" xmlns="http://www.w3.org/2000/svg">\n'
                   f'<rect width="{total}" height="30" rx="15" fill="{bg}"/>\n'
                   f'<g transform="translate({PAD} 6) scale({ICO/24})">{ic}</g>\n'
                   f'<path d="{d}" fill="{fg}"/>\n</svg>\n')

for name, (label, icon, bg, fg) in BADGES.items():
    total, svg = pill(label, ICONS[icon], bg, fg)
    (out / f"{name}.svg").write_text(svg)
    print(name, total)

# Kotlin and licence: unchanged from the upstream set
for n in ("kotlin", "licencegplv3"):
    shutil.copy(src / f"{n}.svg", out / f"{n}.svg")

# Android: keep upstream pill + robot, re-letter to "Android 12+"
a = (src / "android.svg").read_text()
paths = re.findall(r'<path d="([^"]+)" fill="([^"]+)"/>', a)
(pill_d, bg), (_, fg), (robot_d, _) = paths[0], paths[1], paths[2]
d, w = text_path("Android 12+", 52)
total = round(52 + w + 16.6, 1)
r = total - 0.6
pill_d = f"M0 15C0 6.71573 6.71573 0 15 0H{r-15:.1f}C{r-6.7:.1f} 0 {r:.1f} 6.71573 {r:.1f} 15V15C{r:.1f} 23.2843 {r-6.7:.1f} 30 {r-15:.1f} 30H15C6.71574 30 0 23.2843 0 15V15Z"
(out / "android.svg").write_text(
    f'<svg width="{total}" height="30" viewBox="0 0 {total} 30" fill="none" xmlns="http://www.w3.org/2000/svg">\n'
    f'<path d="{pill_d}" fill="{bg}"/>\n<path d="{d}" fill="{fg}"/>\n<path d="{robot_d}" fill="{fg}"/>\n</svg>\n')
print("android", total)
