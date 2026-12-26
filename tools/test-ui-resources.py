#!/usr/bin/env python3
"""Guard against the old red disabled cards and inconsistent custom menu icons."""
from pathlib import Path
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1] / "ZalithLauncher/src/main/res"
A = "{http://schemas.android.com/apk/res/android}"

def rgb(value):
    assert value.startswith("#") and len(value) in (7, 9), value
    hexpart = value[-6:]
    return tuple(int(hexpart[i:i+2], 16) for i in (0, 2, 4))

for rel in ("values/colors.xml", "values-night/colors_night.xml"):
    colors = ET.parse(ROOT / rel).getroot()
    for item in colors.findall("color"):
        name = item.get("name", "")
        if name.startswith(("background_", "button_background", "edit_box_fill")) or name in ("menu_overlay", "menu_bar", "dialog_background"):
            red, green, blue = rgb(item.text.strip())
            assert not (red > green + 16 and red > blue + 16), (rel, name, item.text)

for rel in ("background_item.xml", "background_item_2.xml"):
    selector = ET.parse(ROOT / "drawable" / rel).getroot()
    first = selector.find("item")
    assert first.get(A + "state_enabled") == "false"
    assert first.get(A + "drawable") == "@drawable/background_item_disabled"

disabled = ET.parse(ROOT / "drawable/background_item_disabled.xml").getroot()
assert disabled.find("solid").get(A + "color") == "@color/background_item_disabled"

icons = sorted((ROOT / "drawable").glob("z3_ic_*.xml"))
assert len(icons) >= 16
for path in icons:
    icon = ET.parse(path).getroot()
    assert icon.get(A + "tint") == "@color/black_or_white", path
    assert icon.get(A + "viewportWidth") == icon.get(A + "viewportHeight") == "24", path
    for glyph in icon.findall("path"):
        assert glyph.get(A + "fillColor") == "#000000" and glyph.get(A + "strokeColor") is None, path

for glyph in ET.parse(ROOT / "layout/fragment_version_manager.xml").getroot().iter("ImageView"):
    assert glyph.get(A + "scaleType") == "fitCenter", glyph.get(A + "id")
    assert glyph.get(A + "padding") == "@dimen/_4sdp", glyph.get(A + "id")

print(f"PASS neutral menu colors, disabled state precedence and {len(icons)} consistent menu icons")
