"""Checks that AGC's setting defaults agree in the three places they are written.

1. The fallbacks in Settings.kt, used when a value can't be read.
2. Settings.editme, used without LunaLib.
3. data/config/LunaSettings.csv, used with LunaLib, for settings Settings.kt reads from LunaLib.

Run from the repository root:  python tools/check_setting_defaults.py
Exits with 1 and lists the differences if any default disagrees or a setting is missing from a file it should be in.
"""
import csv
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SETTINGS_KT = ROOT / "src/main/kotlin/com/dp/advancedgunnerycontrol/settings/Settings.kt"
EDITME = ROOT / "Settings.editme"
LUNA_CSV = ROOT / "data/config/LunaSettings.csv"
LUNA_PREFIX = "agc_"
# LWJGL key codes for the Keyboard.KEY_ constants Settings.kt uses. The editme names hotkeys by their letter instead.
KEY_CODES = {"KEY_J": 36, "KEY_K": 37}
LETTER_CODES = {name[len("KEY_"):].lower(): code for name, code in KEY_CODES.items()}


def kotlin_value(literal):
    literal = literal.strip()
    if literal in ("true", "false"):
        return literal == "true"
    if literal.startswith('"'):
        return literal.strip('"')
    if literal.startswith("listOf"):
        return None  # tag lists live only in the editme
    if literal.startswith("Keyboard."):
        return KEY_CODES[literal.split(".")[1]]
    number = literal.rstrip("fF")
    return float(number) if "." in number or literal[-1] in "fF" else int(number)


def read_kotlin():
    """key -> (default, read from LunaLib)"""
    text = SETTINGS_KT.read_text(encoding="utf-8")
    found = {}
    pattern = re.compile(
        r'add(Hotkey)?Setting(?:<[^>(]*(?:<[^>]*>)?>)?\(\s*"(\w+)"\s*,\s*([^,()]+(?:\(\))?)\s*(?:,\s*(?:tryLunar\s*=\s*)?(true|false))?\s*\)'
    )
    for hotkey, key, default, try_luna in pattern.findall(text):
        found[key] = (kotlin_value(default), hotkey == "Hotkey" or try_luna != "false")
    # Settings stored in the campaign rather than the editme, which can still come from LunaLib.
    for key, default, try_luna in re.findall(r'CampaignSettingDelegate\(\s*"(\w+)"\s*,\s*([^,()]+?)\s*(?:,\s*(true|false))?\s*\)', text):
        found[key] = (kotlin_value(default), try_luna != "false")
    return found


def strip_comments(text):
    out, in_string, i = [], False, 0
    while i < len(text):
        c = text[i]
        if c == '"' and (i == 0 or text[i - 1] != "\\"):
            in_string = not in_string
        if c == "#" and not in_string:
            while i < len(text) and text[i] != "\n":
                i += 1
            continue
        out.append(c)
        i += 1
    return re.sub(r",(\s*[}\]])", r"\1", "".join(out))


def read_editme():
    return json.loads(strip_comments(EDITME.read_text(encoding="utf-8")))


def luna_value(row):
    kind, value = row["fieldType"], row["defaultValue"].strip()
    if kind == "Boolean":
        return value.lower() == "true"
    if kind in ("Int", "Keycode"):
        return int(value)
    if kind == "Double":
        return float(value)
    return value.strip('"')


def read_luna():
    with LUNA_CSV.open(encoding="utf-8", newline="") as f:
        rows = [r for r in csv.DictReader(f) if r["fieldID"].startswith(LUNA_PREFIX)]
    return {
        r["fieldID"][len(LUNA_PREFIX):]: luna_value(r)
        for r in rows
        if r["fieldType"] not in ("Header", "Text", "Description")
    }


def same(a, b):
    if isinstance(a, bool) or isinstance(b, bool):
        return a is b
    if isinstance(a, (int, float)) and isinstance(b, (int, float)):
        return abs(a - b) < 1e-9
    return a == b


def main():
    kotlin, editme, luna = read_kotlin(), read_editme(), read_luna()
    problems = []
    for key, (default, from_luna) in sorted(kotlin.items()):
        if default is None:
            continue
        in_editme = editme.get(key)
        if isinstance(in_editme, str) and in_editme.lower() in LETTER_CODES and isinstance(default, int):
            in_editme = LETTER_CODES[in_editme.lower()]
        if key in editme and not same(in_editme, default):
            problems.append(f"{key}: Settings.kt {default!r}, Settings.editme {editme[key]!r}")
        if from_luna:
            if key not in luna:
                problems.append(f"{key}: read from LunaLib but missing from LunaSettings.csv")
            elif not same(luna[key], default):
                problems.append(f"{key}: Settings.kt {default!r}, LunaSettings.csv {luna[key]!r}")
    for key in sorted(set(luna) - set(kotlin)):
        problems.append(f"{key}: in LunaSettings.csv but Settings.kt doesn't declare it")
    for key in sorted(k for k in editme if k not in kotlin):
        problems.append(f"{key}: in Settings.editme but Settings.kt doesn't declare it")

    print(f"Checked {len(kotlin)} settings from Settings.kt, {len(editme)} from Settings.editme, {len(luna)} from LunaSettings.csv.")
    for p in problems:
        print("  " + p)
    if problems:
        print(f"{len(problems)} difference(s).")
        return 1
    print("All defaults agree.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
