"""Check both clients' language configuration without creating an APK."""
from pathlib import Path
import re
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[1]
res = root / "res"
android = "{http://schemas.android.com/apk/res/android}"
tags = [e.attrib[android+"name"] for e in ET.parse(res/"xml/locales_config.xml").getroot()]
assert len(tags) == len(set(tags)) == 15
for path in ("AndroidManifest.xml", "wear/AndroidManifest.xml"):
    app = ET.parse(root/path).find("application")
    assert app.get(android+"localeConfig") == "@xml/locales_config", path
    assert app.get(android+"supportsRtl") == "true", path

src = root/"src/android/kotlin/com/tapremote/android"
picker = (src/"Languages.kt").read_text().split("private val choices=linkedMapOf(",1)[1].split(")",1)[0]
assert re.findall(r'"([a-zA-Z-]+)" to "',picker) == tags

def entries(folder):
    file = res/folder/"strings.xml"
    strings = {}
    for item in ET.parse(file).getroot():
        if item.get("translatable") == "false":
            continue
        key = item.get("name")
        assert key not in strings and (item.text or "").strip(), (folder,key)
        strings[key] = item.text
    return strings

base = entries("values")
def formats(value):
    return sorted(re.findall(r"%\d+\$[sd]",value))

for tag in tags:
    qualifier = {"zh-Hans":"zh","zh-Hant":"b+zh+Hant","id":"in"}.get(tag,tag)
    strings = entries("values-"+qualifier)
    assert strings.keys()==base.keys(), (tag,strings.keys()^base.keys())
    for key,value in strings.items():
        assert formats(value)==formats(base[key]), (tag,key)
        if tag not in ("zh-Hans","zh-Hant","ja"):
            assert not re.search(r"[\u4e00-\u9fff]",value), (tag,key)
    if tag=="en":
        assert strings==base
code = "\n".join(p.read_text() for p in src.glob("*.kt"))
used = set(re.findall(r"\bR\.string\.(\w+)",code))
assert used-{"tile_label"} == base.keys(), (used-{"tile_label"})^base.keys()
print(f"PASS {len(tags)} locales, {len(base)} keys each, format arguments, language picker and both manifests")
