#!/usr/bin/env python3
"""
Phase 3 analysis of fleetpoc-phase3-<MODEL>-<stamp>.csv (exported by the app).

Usage:   python3 analyze_phase3.py file1.csv [file2.csv ...] [--out report.md]
Windows: py analyze_phase3.py file1.csv

Reads only the CSV. Prints a Markdown report: one block per batch (alarm batch, K1, K2, K3), the watchdog, and the
conditions the phone was actually in. Every number is computed from the rows; nothing is estimated here.

Status: tested ONLY on a synthetic CSV I wrote myself (see test_synthetic_phase3.csv). Not yet run on a real export.

Definitions (same as the on-phone summary):
  within   = |actual - planned| <= 30 s
  late     = fired, but more than 30 s away from planned
  missing  = planned time + 120 s is before the last row of the file, no FIRE/KTICK row, and not cancelled
  pending  = planned time + 120 s is after the last row of the file (the file ends too early to judge)
  cancelled= planned after the user pressed Cancel all
"""
import csv
import statistics
import sys
from collections import OrderedDict, defaultdict

WINDOW_MS = 30_000
GRACE_MS = 120_000
TARGET = 0.95
K_GAP_LIMIT_S = 120.0


def to_int(x):
    try:
        return int(x)
    except (ValueError, TypeError):
        return None


def to_float(x):
    try:
        return float(x)
    except (ValueError, TypeError):
        return None


def load(path):
    rows = []
    with open(path, newline="", encoding="utf-8") as f:
        reader = csv.DictReader(f)
        for r in reader:
            if r.get("type"):
                rows.append(r)
    return rows


def pct(n, d):
    return "n/a" if d == 0 else f"{100.0 * n / d:.1f}%"


def secs(ms):
    return f"{ms / 1000.0:+.1f}"


class Batch:
    def __init__(self, bid):
        self.id = bid
        self.condition = ""
        self.api = ""
        self.planned = OrderedDict()   # idx -> planned_ms
        self.fired = {}                # idx -> row
        self.events = []
        self.cancel_ms = 0
        self.total = 0


def analyze(rows):
    batches = OrderedDict()
    watchdog = []
    last_ms = 0
    for r in rows:
        a = to_int(r.get("actual_ms"))
        p = to_int(r.get("planned_ms"))
        for v in (a, p):
            if v and v > last_ms:
                last_ms = v
    for r in rows:
        t = r["type"]
        if t == "WATCHDOG":
            watchdog.append(r)
            continue
        b = batches.setdefault(r["batch"], Batch(r["batch"]))
        if r.get("condition"):
            b.condition = b.condition or r["condition"]
        if r.get("api"):
            b.api = b.api or r["api"]
        total = to_int(r.get("total"))
        if total:
            b.total = max(b.total, total)
        idx = to_int(r.get("idx"))
        if t == "PLAN" and idx is not None:
            b.planned[idx] = to_int(r["planned_ms"])
        elif t in ("FIRE", "KTICK") and idx is not None:
            b.fired[idx] = r
        elif t == "CANCEL":
            b.cancel_ms = to_int(r.get("actual_ms")) or 0
        elif t == "EVENT":
            b.events.append(r)
    return batches, watchdog, last_ms


def batch_report(b, last_ms):
    out = []
    kind = "alarm batch"
    if b.id.startswith("K1-"):
        kind = "K1 alarm chain"
    elif b.id.startswith("K3-"):
        kind = "K3 hybrid chain"
    elif b.id.startswith("K2-"):
        kind = "K2 service + wake lock"
    is_k = kind != "alarm batch"

    fired = within = late = missing = pending = cancelled = 0
    drifts = []
    late_list = []
    missing_list = []
    for idx, planned in b.planned.items():
        r = b.fired.get(idx)
        if r is not None:
            d = to_int(r["drift_ms"])
            if d is None:
                continue
            fired += 1
            drifts.append(d)
            if abs(d) <= WINDOW_MS:
                within += 1
            else:
                late += 1
                late_list.append((idx, d))
        elif b.cancel_ms and planned > b.cancel_ms:
            cancelled += 1
        elif planned + GRACE_MS > last_ms:
            pending += 1
        else:
            missing += 1
            missing_list.append(idx)

    planned_n = len(b.planned)
    judged = planned_n - cancelled - pending   # planned alarms whose outcome can be judged
    out.append(f"### {b.id} - {kind} - condition `{b.condition}` - api `{b.api}`")
    out.append("")
    out.append(f"| planned | fired | within 30 s | later than 30 s | MISSING | cancelled | pending (file ends too early) |")
    out.append(f"|---|---|---|---|---|---|---|")
    out.append(f"| {planned_n} | {fired} | {within} | {late} | {missing} | {cancelled} | {pending} |")
    out.append("")
    if drifts:
        ad = sorted(abs(d) for d in drifts)
        p95 = ad[min(len(ad) - 1, int(round(0.95 * (len(ad) - 1))))]
        out.append(
            f"Drift (actual - planned, seconds): median {secs(statistics.median(drifts))}, "
            f"worst {secs(max(drifts, key=abs))}, 95th percentile of |drift| {p95 / 1000.0:.1f}."
        )
    else:
        out.append("Drift: no fired rows.")
    if late_list:
        out.append("Late alarms (idx: drift s): " + ", ".join(f"#{i}: {d / 1000.0:+.1f}" for i, d in late_list[:20]) +
                   (" ..." if len(late_list) > 20 else ""))
    if missing_list:
        out.append("Missing alarm numbers: " + ", ".join(f"#{i}" for i in missing_list[:40]) +
                   (" ..." if len(missing_list) > 40 else ""))

    # Share of planned alarms that were on time (missing counts against; pending and cancelled are left out).
    rate = (within / judged) if judged > 0 else None
    verdict = "n/a"
    if rate is not None:
        verdict = "YES" if rate >= TARGET else "NO"
    out.append(f"On time = within 30 s of {judged} judged planned alarms: **{pct(within, judged)}** -> meets the 95 % target: **{verdict}**"
               + (" (file ends before all alarms were due; judge again after a later export)" if pending else ""))

    # Conditions the phone was really in (so a "screen off, plugged in" row can be checked).
    seen = defaultdict(set)
    for r in b.fired.values():
        for col in ("screen", "locked", "charging", "power_save", "doze"):
            if r.get(col) != "":
                seen[col].add(r[col])
    if seen:
        out.append("State seen on fired rows: " + "; ".join(f"{k}={'/'.join(sorted(v))}" for k, v in seen.items()))

    # Battery at start and end.
    bats = []
    for e in b.events:
        if e.get("battery_pct"):
            bats.append((to_int(e["actual_ms"]) or 0, to_int(e["battery_pct"]), e.get("charging")))
    for r in b.fired.values():
        if r.get("battery_pct"):
            bats.append((to_int(r["actual_ms"]) or 0, to_int(r["battery_pct"]), r.get("charging")))
    bats = [x for x in bats if x[0] and x[1] is not None]
    if bats:
        bats.sort()
        first, last = bats[0], bats[-1]
        out.append(f"Battery: {first[1]}% at first row (charging={first[2]}) -> {last[1]}% at last row (charging={last[2]}); change {last[1] - first[1]:+d} points.")

    # PID changes (process restarted?)
    pids = []
    for idx in sorted(b.fired):
        pid = b.fired[idx].get("pid")
        if pid and (not pids or pids[-1] != pid):
            pids.append(pid)
    if len(pids) > 1:
        out.append(f"Process id changed {len(pids) - 1} time(s) during this batch: {' -> '.join(pids)} (the app process was restarted).")

    # Skipped slots / errors / reboot hints.
    notes = [e.get("note", "") for e in b.events]
    skipped = [n for n in notes if n.startswith("slot_skipped")]
    errors = [n for n in notes if "error" in n]
    if skipped:
        out.append(f"Chain slots skipped because their time had already passed: {len(skipped)}.")
    if errors:
        out.append("Errors in EVENT rows: " + " | ".join(errors[:5]))

    if is_k:
        gaps = []
        prev = None
        for idx in sorted(b.fired):
            r = b.fired[idx]
            a = to_int(r["actual_ms"])
            if prev is not None and a is not None:
                gaps.append((idx, (a - prev) / 1000.0))
            prev = a
        if gaps:
            worst = max(gaps, key=lambda g: g[1])
            over = [g for g in gaps if g[1] > K_GAP_LIMIT_S]
            out.append(f"K-test gaps between consecutive fired slots: largest {worst[1]:.1f} s (at #{worst[0]}); gaps above {K_GAP_LIMIT_S:.0f} s: **{len(over)}**.")
            if over:
                out.append("Gaps above limit: " + ", ".join(f"#{i}: {g:.0f} s" for i, g in over[:15]))
        # susp estimate for K2 (gap_elapsed - gap_uptime)
        susp = 0.0
        n_susp = 0
        for r in b.fired.values():
            ge, gu = to_float(r.get("gap_elapsed_s")), to_float(r.get("gap_uptime_s"))
            if ge is not None and gu is not None and ge >= 0 and gu >= 0:
                susp += max(0.0, ge - gu)
                n_susp += 1
        if n_susp:
            note = ("EXPECTED to be large for K1/K3 (no lock between alarms; only drift matters)"
                    if kind in ("K1 alarm chain", "K3 hybrid chain") else "for K2 this should be near 0 if the lock holds the CPU awake")
            out.append(f"Sum of (gap_elapsed - gap_uptime) over {n_susp} rows: {susp:.1f} s - {note}.")
        if kind == "K2 service + wake lock":
            lost = [e for e in b.fired.values() if "NOT_held" in (e.get("note") or "")]
            renew = [e for e in b.fired.values() if (e.get("note") or "").startswith("lock_renew")]
            stop = [e.get("note", "") for e in b.events if e.get("note", "").startswith("service_stop")]
            out.append(f"K2 lock: renewals logged {len(renew)}; ticks where the lock was found NOT held: **{len(lost)}**; stop row: {stop[0] if stop else 'NONE (service not stopped, or file exported before stop)'}")
            out.append("Release check with `dumpsys power` is a separate manual step (not in the CSV).")
    out.append("")
    return out


def watchdog_report(wd):
    out = ["### Watchdog (15-minute periodic work)", ""]
    if not wd:
        out.append("No WATCHDOG rows in this file.")
        out.append("")
        return out
    out.append("| run | actual | drift vs previous run + 15 min (s) | screen | charging | battery % | note |")
    out.append("|---|---|---|---|---|---|---|")
    drifts = []
    gaps = []
    prev = None
    for r in wd:
        d = to_int(r.get("drift_ms"))
        a = to_int(r.get("actual_ms"))
        if prev and a:
            gaps.append((a - prev) / 60000.0)
        prev = a
        if d is not None:
            drifts.append(d)
        out.append(f"| {r['idx']} | {r['actual_local']} | {'' if d is None else f'{d / 1000.0:+.1f}'} | {r['screen']} | {r['charging']} | {r['battery_pct']} | {r['note']} |")
    out.append("")
    out.append(f"Runs: {len(wd)}. Minutes between runs: " + (", ".join(f"{g:.1f}" for g in gaps) if gaps else "n/a") + ".")
    if drifts:
        out.append(f"Drift vs previous run + 15 min: median {secs(statistics.median(drifts))} s, worst {secs(max(drifts, key=abs))} s.")
    out.append("The watchdog has no pass number in the plan; the question is only 'how late can it be' (record, then decide).")
    out.append("")
    return out


def main(argv):
    out_path = None
    files = []
    i = 0
    while i < len(argv):
        if argv[i] == "--out" and i + 1 < len(argv):
            out_path = argv[i + 1]
            i += 2
        else:
            files.append(argv[i])
            i += 1
    if not files:
        print(__doc__)
        return 1
    lines = ["# Phase 3 analysis (computed from the CSV)", ""]
    for path in files:
        rows = load(path)
        lines.append(f"## File: {path}  ({len(rows)} rows)")
        lines.append("")
        batches, wd, last_ms = analyze(rows)
        if not batches and not wd:
            lines.append("No usable rows. Check this is the Phase 3 CSV (header starts with `type,batch,condition`).")
            lines.append("")
            continue
        for b in batches.values():
            if not b.planned and not b.fired:
                continue
            lines.extend(batch_report(b, last_ms))
        lines.extend(watchdog_report(wd))
    text = "\n".join(lines)
    print(text)
    if out_path:
        with open(out_path, "w", encoding="utf-8") as f:
            f.write(text + "\n")
        print(f"\n(written to {out_path})")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
