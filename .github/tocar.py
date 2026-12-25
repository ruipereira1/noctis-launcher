"""Toca num elemento pelo texto visível, ou confirma que ele existe (--ver) ou não (--sem)."""
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.run(["adb", *args], capture_output=True, text=True).stdout


def find(text):
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    try:
        root = ET.fromstring(adb("shell", "cat", "/sdcard/ui.xml"))
    except ET.ParseError:
        return None, []
    nodes = [n for n in root.iter("node")]
    names = [n.get("text") or n.get("content-desc") for n in nodes]
    for node, name in zip(nodes, names):
        if name == text or (text.endswith("*") and (name or "").startswith(text[:-1])):
            return [int(v) for v in re.findall(r"\d+", node.get("bounds"))], names
    return None, names


mode = sys.argv[1] if sys.argv[1].startswith("--") else "--tocar"
text = sys.argv[-1]
if mode == "--sem":
    box, _ = find(text)
    sys.exit(f"ERRO: '{text}' não devia aparecer" if box else 0)
for _ in range(12):
    box, names = find(text)
    if box:
        if mode == "--tocar":
            adb("shell", "input", "tap", str((box[0] + box[2]) // 2), str((box[1] + box[3]) // 2))
            time.sleep(1)
        print("OK", mode[2:], text)
        sys.exit(0)
    time.sleep(1)
sys.exit(f"ERRO: não encontrei '{text}'. No ecrã: {[n for n in names if n]}")
