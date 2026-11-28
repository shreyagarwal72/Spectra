#!/usr/bin/env python3
import os
import re
import sys
import xml.etree.ElementTree as ET

ANDROID_NS = "{http://schemas.android.com/apk/res/android}"
KOTLIN_ROOT = "app/src/main/kotlin"
MANIFEST_PATH = "app/src/main/AndroidManifest.xml"
NAV_PATH = "app/src/main/kotlin/com/coolappstore/spectra/ui/navigation/Navigation.kt"

errors = []

# 1. Collect all Kotlin classes and their base classes
all_classes = set()
component_classes = set()
comp_re = re.compile(
    r"^\s*class\s+([A-Za-z0-9_]+)\s*:\s*(Service|LifecycleService|BroadcastReceiver|DreamService|TileService|AccessibilityService|NotificationListenerService|ConnectionService|ComponentActivity|AppCompatActivity|Activity)\b",
    re.MULTILINE,
)

for root, _, files in os.walk(KOTLIN_ROOT):
    for fn in files:
        if not fn.endswith(".kt"):
            continue
        p = os.path.join(root, fn)
        with open(p, encoding="utf-8") as f:
            txt = f.read()
        pkg_m = re.search(r"^\s*package\s+([A-Za-z0-9_.]+)", txt, re.MULTILINE)
        pkg = pkg_m.group(1) if pkg_m else ""
        for m in re.finditer(r"^\s*(?:data\s+|sealed\s+|open\s+)?class\s+([A-Za-z0-9_]+)", txt, re.MULTILINE):
            all_classes.add(f"{pkg}.{m.group(1)}" if pkg else m.group(1))
        for m in comp_re.finditer(txt):
            component_classes.add(f"{pkg}.{m.group(1)}" if pkg else m.group(1))

# 2. Parse AndroidManifest.xml
tree = ET.parse(MANIFEST_PATH)
root_el = tree.getroot()
manifest_pkg = root_el.attrib.get("package", "com.coolappstore.spectra")
app_el = root_el.find("application")

declared_components = set()
for tag in ("activity", "service", "receiver"):
    for el in app_el.findall(tag):
        name = el.attrib.get(f"{ANDROID_NS}name", "")
        if not name:
            continue
        fqn = f"{manifest_pkg}{name}" if name.startswith(".") else name
        declared_components.add(fqn)
        if fqn.startswith("com.coolappstore.spectra.") or fqn.startswith("com.aistra.hail."):
            if fqn not in all_classes:
                errors.append(f"Manifest <{tag}> class not found: {fqn}")

for cls in sorted(component_classes):
    if cls not in declared_components:
        errors.append(f"Component class missing from AndroidManifest.xml: {cls}")

# 3. Check Navigation.kt Screen routes vs composables & reachability
with open(NAV_PATH, encoding="utf-8") as f:
    nav_txt = f.read()

screen_objects = re.findall(r"object\s+([A-Za-z0-9_]+)\s*:\s*Screen\(", nav_txt)
composables = set(re.findall(r"composable\(Screen\.([A-Za-z0-9_]+)\.route\)", nav_txt))

for s in screen_objects:
    if s not in composables:
        errors.append(f"Screen.{s} has no composable() in Navigation.kt")

all_non_nav_code = ""
for root, _, files in os.walk(KOTLIN_ROOT):
    for fn in files:
        if not fn.endswith(".kt"):
            continue
        p = os.path.join(root, fn)
        if os.path.abspath(p) == os.path.abspath(NAV_PATH):
            continue
        with open(p, encoding="utf-8") as f:
            all_non_nav_code += f.read() + "\n"

for s in sorted(composables):
    if s == "Home":
        continue
    if not re.search(rf"\bScreen\.{re.escape(s)}\b", all_non_nav_code):
        errors.append(f"Screen.{s} is not reachable from any screen or activity")

if errors:
    print("WIRING CHECK FAILED:")
    for e in errors:
        print("  -", e)
    sys.exit(1)

print(f"Wiring check PASSED ({len(declared_components)} manifest components, {len(screen_objects)} Screen routes).")
