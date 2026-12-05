#!/usr/bin/env python3
"""
Pulls only the power-related sections out of an Android bug report, so you can share those
instead of the whole file (a full bug report contains a lot of personal data).

Usage (Windows):   py extract_bugreport_sections.py  bugreport-XXXX.zip
Usage (Mac/Linux): python3 extract_bugreport_sections.py  bugreport-XXXX.zip

Works on the .zip from the phone or on the big .txt inside it.
Writes:  bugreport-power-sections.txt  next to the input file. READ IT before you send it.

STATUS: UNVERIFIED on a real bug report (written without one). If it finds nothing, it says so.
"""
import re
import sys
import zipfile
from pathlib import Path

WANTED_SERVICES = ("batterystats", "deviceidle", "power", "alarm", "usagestats")
# Lines that start a new top-level block in a bug report
SERVICE_START = re.compile(r"^DUMP OF SERVICE(?: (?:CRITICAL|HIGH))? (\S+?):?\s*$")
BLOCK_END = re.compile(r"^------ .*(?:was the duration of|\) ------$)")
CHECKIN_START = re.compile(r"^------ CHECKIN BATTERYSTATS")
ANY_BLOCK_START = re.compile(r"^------ .* ------$")


def read_text(path: Path) -> list:
    if path.suffix.lower() == ".zip":
        with zipfile.ZipFile(path) as z:
            names = [n for n in z.namelist() if n.lower().endswith(".txt") and "bugreport" in n.lower()]
            if not names:
                names = [n for n in z.namelist() if n.lower().endswith(".txt")]
            if not names:
                sys.exit("No .txt file found inside the zip.")
            # the main report is the biggest bugreport*.txt
            names.sort(key=lambda n: z.getinfo(n).file_size, reverse=True)
            print("Reading", names[0])
            return z.read(names[0]).decode("utf-8", errors="replace").splitlines()
    return path.read_text(encoding="utf-8", errors="replace").splitlines()


def extract(lines: list) -> list:
    out = []
    keep = False
    label = ""
    for line in lines:
        m = SERVICE_START.match(line)
        if m:
            name = m.group(1)
            keep = name in WANTED_SERVICES
            label = name
            if keep:
                out.append("\n##### " + line)
            continue
        if CHECKIN_START.match(line):
            keep = True
            label = "checkin batterystats"
            out.append("\n##### " + line)
            continue
        if keep and (BLOCK_END.match(line) or (ANY_BLOCK_START.match(line) and not CHECKIN_START.match(line))):
            keep = False
            continue
        if keep:
            out.append(line)
    return out


def main() -> None:
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    src = Path(sys.argv[1])
    if not src.exists():
        sys.exit("File not found: " + str(src))
    lines = read_text(src)
    result = extract(lines)
    if not result:
        sys.exit("No batterystats/deviceidle/power sections found. Send me the exact error or the file name.")
    dest = src.with_name("bugreport-power-sections.txt")
    dest.write_text("\n".join(result), encoding="utf-8")
    print("Wrote", dest, "-", len(result), "lines.")
    print("Open it and read it before sharing.")


if __name__ == "__main__":
    main()
