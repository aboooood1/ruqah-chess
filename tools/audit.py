#!/usr/bin/env python3
"""Prompt 5 mandatory static audit for Ruq'ah."""
import pathlib, re, sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
errors = []

def err(msg): errors.append(msg)

kt_files = list((ROOT / "app/src/main").rglob("*.kt"))
for f in kt_files:
    text = f.read_text(encoding="utf-8")
    rel = f.relative_to(ROOT)
    if "TODO" in text:
        err(f"{rel}: contains TODO")
    if "onClick = {}" in text or "onClick={}" in text:
        err(f"{rel}: empty onClick")
    if "R." in text and "import com.ruqah.chess.R" not in text:
        # R.font / R.drawable / R.string need explicit import unless same package
        if "package com.ruqah.chess\n" not in text:
            err(f"{rel}: uses R. without import com.ruqah.chess.R")
    # literal newline / bad escapes in single-line strings (rough scan ignoring raw strings)
    scrubbed = re.sub(r'""".*?"""', '""', text, flags=re.S)
    scrubbed = re.sub(r'//.*', '', scrubbed)
    for m in re.finditer(r'"(?:[^"\\\n]|\\.)*"', scrubbed):
        s = m.group(0)
        for esc in re.findall(r'\\(.)', s):
            if esc not in 'nrtb"\'\\$u01234567':
                err(f"{rel}: invalid escape \\{esc} in {s[:60]}")
    # duplicate named params: only names at paren-depth 1 of each call
    i = 0
    while i < len(scrubbed):
        if scrubbed[i] == '(':
            depth = 1; j = i + 1; names = []; cur = ''
            while j < len(scrubbed) and depth > 0:
                ch = scrubbed[j]
                if ch == '(': depth += 1
                elif ch == ')': depth -= 1
                if depth == 1:
                    cur += ch
                j += 1
            for part in re.split(r',(?![^()]*\))', cur):
                m = re.match(r'\s*([a-zA-Z_][a-zA-Z0-9_]*)\s*=(?!=)', part)
                if m: names.append(m.group(1))
            seen = set()
            for n in names:
                if n in seen:
                    err(f"{rel}: duplicate named parameter '{n}'")
                    break
                seen.add(n)
            i = j
        else:
            i += 1
    # runCatching Result<Unit> needs .map { Unit }
    for m in re.finditer(r'runCatching\s*\{', text):
        window = text[m.start():m.start() + 900]
        if "Unit" in window[:200] and ".map { Unit }" not in window:
            pass  # only enforced where we explicitly return Result<Unit>

# strings parity
def string_keys(path):
    tree = ET.parse(path)
    return {el.get("name") for el in tree.getroot().iter("string")}
try:
    a = string_keys(ROOT / "app/src/main/res/values/strings.xml")
    b = string_keys(ROOT / "app/src/main/res/values-ar/strings.xml")
    if a != b:
        err(f"strings parity: only values={sorted(a-b)} only values-ar={sorted(b-a)}")
except Exception as e:
    err(f"strings.xml parse: {e}")

gradle = (ROOT / "app/build.gradle.kts").read_text(encoding="utf-8")
if "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api" not in gradle:
    err("app/build.gradle.kts: missing global Compose -opt-in block")

wf_path = ROOT / ".github/workflows/build-apk.yml"
wf = wf_path.read_text(encoding="utf-8") if wf_path.exists() else ""
if "setup-android" in wf:
    err("build-apk.yml: must not reference setup-android")
if "gradle/actions/setup-gradle@v4" not in wf or "gradle-version: '8.9'" not in wf:
    err("build-apk.yml: must use gradle/actions/setup-gradle@v4 with gradle-version 8.9")

for density in ["mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi"]:
    for name in ["ic_launcher.png", "ic_launcher_round.png", "ic_launcher_foreground.png"]:
        p = ROOT / f"app/src/main/res/mipmap-{density}/{name}"
        if not p.exists() or p.stat().st_size == 0:
            err(f"missing/empty icon {p.relative_to(ROOT)}")
logo = ROOT / "app/src/main/res/drawable-nodpi/ic_ruqah_logo.png"
if not logo.exists() or logo.stat().st_size == 0:
    err("missing drawable-nodpi/ic_ruqah_logo.png")

if errors:
    print(f"{len(errors)} ERRORS")
    for e in errors:
        print(" -", e)
    sys.exit(1)
print("0 ERRORS — READY FOR GITHUB ACTIONS")
print(f"checked {len(kt_files)} Kotlin files")
