# SPDX-License-Identifier: LicenseRef-MITNC-1.0
"""Replay physical taps on the unfolded layout. Use only a fresh offline
QingyanFold API 34 AVD, 2160x1916 at 420 dpi, default 26-key layout and height.
"""
import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

serial=os.environ.get("ANDROID_SERIAL","")
if not re.fullmatch(r"emulator-\d+",serial):
    raise SystemExit("Select the disposable QingyanFold AVD")

def adb(*args):
    return subprocess.check_output(["adb","-s",serial,*args],timeout=35)

def shell(command):
    return adb("shell",command).decode().strip()

package="org.qingyan.ink"
if (shell("getprop ro.boot.qemu.avd_name")!="QingyanFold"
        or shell("settings get global airplane_mode_on")!="1"
        or shell("settings get global wifi_on")=="1"
        or not shell("wm size").endswith("2160x1916")
        or not shell("wm density").endswith("420")
        or shell("settings get secure default_input_method")!=package+"/.QingyanService"):
    raise SystemExit("Expected offline QingyanFold with Qingyan selected")
folder=Path(__file__).resolve().parents[1]/"build/fold-lab"
folder.mkdir(exist_ok=True,parents=True)

def check(name,expected):
    time.sleep(.65)
    (folder/(name+".png")).write_bytes(adb("exec-out","screencap","-p"))
    xml=adb("exec-out","uiautomator","dump","/dev/tty").split(b"</hierarchy>")[0]
    edits=[n.get("text","") for n in ET.fromstring(xml+b"</hierarchy>").iter("node")
           if n.get("package")==package and n.get("class")=="android.widget.EditText"]
    assert len(edits)==1 and edits[0].lower()==expected,(name,edits)
    print(name,expected,"OK",flush=True)

# Fixed targets independent of the production layout calculation. Test both
# thumbs, both copies of G/V, the centre seam, deletion and punctuation.
def taps(*points):
    shell("; ".join(f"input tap {x} {y}" for x,y in points))

shell(f"am start -W -f 0x10008000 -n {package}/.MainActivity; sleep 1")
for _ in range(3):
    taps((740,534))
    time.sleep(1)
    if "mInputShown=true" in shell("dumpsys input_method"):
        break
else:
    raise AssertionError("Trial keyboard did not open")
top,mid,low,base=1195,1356,1519,1680
(folder/"layout.png").write_bytes(adb("exec-out","screencap","-p"))
taps((1664,low),(1751,top),(1512,mid),(172,mid),(1908,top),(721,base))
check("left-space","你好")
taps((329,mid),(1515,mid),(1751,top),(1672,mid),(1751,top),(408,top),(1434,base),(1666,base))
check("right-space","你好世界。")
taps((2026,low),(1828,base))
time.sleep(.4)
taps(*[(1080,y) for y in (top,mid,low,base)])
for y,xs in [(top,[94,251,408,565,722,1437,1594,1751,1908,2065]),
             (mid,[172,329,486,643,800,1358,1515,1672,1829,1986]),
             (low,[329,486,643,800,1358,1515,1672,1829])]:
    taps(*[(x,y) for x in xs])
check("all-keys","你好世界 qwertyuiopasdfgghjklzxcvvbnm")
