#!/usr/bin/env python3
"""
Phase 4 + 5 analysis of fleetpoc-phase45-<MODEL>-<stamp>.csv (exported by the app's "Export call CSV" button).

Usage:   python3 analyze_phase45.py A.csv [B.csv] [--out report.md]
         A.csv = Phone A (the caller), B.csv = Phone B (the receiver). B is optional; with both files, each call from A is
         matched to the ring on B (by time) so you can see ringing / answered / connected length from B's side.
Windows: py analyze_phase45.py A.csv B.csv

Reads only the CSV(s). Prints Markdown. Every number is computed from rows; nothing is estimated.
Status: tested ONLY on two synthetic CSVs I wrote myself (test_synthetic_phase45_A.csv / _B.csv, invented data).
It has never seen a real export: UNVERIFIED. If it errors, send me the exact message.

Definitions (also in PHASE45_GUIDE.md):
  call length (outgoing) = seconds from the DIAL REQUEST (row event=dial_request) to the phone going IDLE (row event=call_end).
                           The app cannot see when the other side answers, so this is not "connected time".
  within +-5 s           = |call length - set length| <= 5 s            (plan: "end automatically within +-5 s of the set length")
  placed                 = this phone's watcher saw OFFHOOK after the dial request, OR (with B's file) B rang within 30 s of it
  alarm drift            = actual - planned time of the scheduled call (row event=alarm_fired)
  not yet due            = the file was exported before planned time + 120 s (the call cannot be judged from this file)
"""
import argparse
import csv
import re
import statistics
import sys
from collections import OrderedDict, defaultdict

TOL_S = 5.0
GRACE_S = 120.0
MATCH_BEFORE_S = 3.0
MATCH_AFTER_S = 30.0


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
    with open(path, newline="", encoding="utf-8") as fh:
        for r in csv.DictReader(fh):
            if not r.get("type"):
                continue
            r["_t"] = to_int(r.get("actual_ms"))
            r["_p"] = to_int(r.get("planned_ms"))
            r["_idx"] = to_int(r.get("idx")) or 0
            rows.append(r)
    return rows


def note_value(note, key):
    m = re.search(r"(?:^|[ ;])" + re.escape(key) + r"=([^ ;]+)", note or "")
    return m.group(1) if m else None


def fmt(x, spec="{:.1f}", none="-"):
    return none if x is None else spec.format(x)


def clock(ms):
    if ms is None:
        return "-"
    import datetime
    return datetime.datetime.fromtimestamp(ms / 1000.0).strftime("%H:%M:%S")


# ---------------------------------------------------------------- incoming calls (Phone B)

def incoming_runs(rows):
    """Group rows by incoming run id (I1, I2, ...)."""
    runs = OrderedDict()
    for r in rows:
        run = r.get("run", "")
        if not re.fullmatch(r"I\d+", run or ""):
            continue
        runs.setdefault(run, []).append(r)
    out = []
    for run, rs in runs.items():
        ring = next((r["_t"] for r in rs if r["type"] == "STATE" and r["event"] == "state_change" and r["call_state"] == "RINGING"), None)
        decision = next((r for r in rs if r["type"] in ("ANSWER", "IGNORE")), None)
        connected = next((r for r in rs if r["type"] == "EVENT" and r["event"] == "incoming_connected"), None)
        end = next((r for r in rs if r["type"] == "EVENT" and r["event"] == "call_end"), None)
        safety_plan = next((r for r in rs if r["event"] == "safety_plan"), None)
        safety_fire = next((r for r in rs if r["event"] == "safety_timer"), None)
        safety_cancel = next((r for r in rs if r["event"] == "safety_cancelled_call_ended"), None)
        numbers = [(r.get("number_seen", ""), r.get("number_src", "")) for r in rs
                   if r["type"] == "STATE" and r.get("number_seen")]
        test = next((r["test"] for r in rs if r.get("test")), "")
        out.append({
            "run": run, "test": test, "ring": ring, "decision": decision, "connected": connected, "end": end,
            "safety_plan": safety_plan, "safety_fire": safety_fire, "safety_cancel": safety_cancel,
            "numbers": numbers, "rows": rs,
        })
    return out


def describe_decision(d):
    if d is None:
        return "no decision row (watcher or auto-answer not active?)"
    if d["type"] == "ANSWER":
        return "ANSWER " + (note_value(d["note"], "result") or "?")
    return d["event"]


def report_incoming(rows, lines):
    inc = incoming_runs(rows)
    lines.append("### Incoming calls on this phone (Phase 5 evidence)\n")
    if not inc:
        lines.append("No incoming calls were logged on this phone.\n")
        return
    lines.append("| Run | Test | Rang at | Number seen (source) | Decision | Ring -> accept s | Connected? (ring -> offhook s) | Call end note | Safety timer |")
    lines.append("|---|---|---|---|---|---|---|---|---|")
    for c in inc:
        nums = ", ".join(sorted({"%s(%s)" % (n, s) for n, s in c["numbers"]})) or "none"
        d = c["decision"]
        ring_to_accept = note_value(d["note"], "ring_to_accept_s") if d and d["type"] == "ANSWER" else None
        conn = c["connected"]
        conn_txt = "no"
        if conn:
            conn_txt = "yes (%s)" % (note_value(conn["note"], "ring_to_offhook_s") or "?")
        end_txt = c["end"]["note"] if c["end"] else "no call_end row"
        if c["safety_fire"] and c["safety_plan"] and c["safety_fire"]["_t"] and c["safety_plan"]["_p"]:
            drift = (c["safety_fire"]["_t"] - c["safety_plan"]["_p"]) / 1000.0
            safety = "FIRED, %+.1f s vs planned" % drift
        elif c["safety_cancel"]:
            safety = "cancelled (call ended first)"
        elif c["safety_plan"]:
            safety = "armed, no fire/cancel row"
        else:
            safety = "-"
        lines.append("| %s | %s | %s | %s | %s | %s | %s | %s | %s |" % (
            c["run"], c["test"] or "-", clock(c["ring"]), nums, describe_decision(d),
            ring_to_accept or "-", conn_txt, end_txt, safety))
    lines.append("")

    by_test = defaultdict(list)
    for c in inc:
        by_test[c["test"] or "(no test id)"].append(c)
    lines.append("**Per test id (incoming):**\n")
    lines.append("| Test id | Calls rang | Answered and connected | ACCEPT issued but not connected | Ignored | Ignore reasons | Safety timer fired |")
    lines.append("|---|---:|---:|---:|---:|---|---:|")
    for test, cs in by_test.items():
        answered = sum(1 for c in cs if c["decision"] and c["decision"]["type"] == "ANSWER" and c["connected"])
        issued_not = sum(1 for c in cs if c["decision"] and c["decision"]["type"] == "ANSWER" and not c["connected"])
        ign = [c["decision"]["event"] for c in cs if c["decision"] and c["decision"]["type"] == "IGNORE"]
        reasons = ", ".join("%s x%d" % (k, ign.count(k)) for k in sorted(set(ign))) or "-"
        fired = sum(1 for c in cs if c["safety_fire"])
        lines.append("| %s | %d | %d | %d | %d | %s | %d |" % (test, len(cs), answered, issued_not, len(ign), reasons, fired))
    lines.append("")
    lines.append("Reading guide: T1 needs answered-and-connected >= 9 of 10 per screen state; T2 needs Ignored = 10 of 10 (reason ignore_outside_window); "
                 "T6 needs 'Safety timer fired' on every run. 'Connected' = the phone really went RINGING -> OFFHOOK; "
                 "'ACCEPT issued but not connected' means the app called acceptRingingCall() and the call did NOT connect.\n")

    rings = [r for r in rows if r["type"] == "STATE" and r["event"] in ("state_change", "state_dup") and r["call_state"] == "RINGING"]
    with_num = defaultdict(int)
    without = defaultdict(int)
    for r in rings:
        src = "cb" if "src=cb" in r["note"] else "bc"
        if r.get("number_seen"):
            with_num[src] += 1
        else:
            without[src] += 1
    lines.append("**Caller number visibility (OQ-3), RINGING rows:** callback (cb) with number %d / without %d; broadcast (bc) with number %d / without %d. "
                 "(The callback never carries a number by design; only the broadcast can.)\n" % (with_num["cb"], without["cb"], with_num["bc"], without["bc"]))


# ---------------------------------------------------------------- outgoing calls (Phone A)

def outgoing_calls(rows, export_ms):
    dials = [r for r in rows if r["type"] == "DIAL" and r["event"] == "dial_request"]
    dials.sort(key=lambda r: r["_t"] or 0)
    calls = []
    for n, d in enumerate(dials):
        t0 = d["_t"]
        nxt = dials[n + 1]["_t"] if n + 1 < len(dials) else t0 + 15 * 60_000
        run, idx = d["run"], d["_idx"]
        win = [r for r in rows if r["_t"] and t0 - 1 <= r["_t"] < nxt]
        alarm = next((r for r in rows if r["type"] == "DIAL" and r["event"] == "alarm_fired" and r["run"] == run and r["_idx"] == idx), None)
        result = next((r for r in rows if r["type"] == "DIAL" and r["event"] == "dial_result" and r["run"] == run and r["_idx"] == idx), None)
        plan_hang = next((r for r in rows if r["type"] == "HANGUP" and r["event"] == "hangup_plan" and r["run"] == run and r["_idx"] == idx), None)
        mine = lambda r: r.get("run") in (run, "O-unlinked", "")  # noqa: E731
        offhook = next((r for r in win if r["type"] == "STATE" and r["event"] == "state_change" and r["call_state"] == "OFFHOOK" and mine(r)), None)
        end = next((r for r in win if r["type"] == "EVENT" and r["event"] == "call_end" and mine(r) and offhook and r["_t"] >= offhook["_t"]), None)
        hang = next((r for r in win if r["type"] == "HANGUP" and r["event"] in ("hangup_timer", "button") and r["_t"] >= t0), None)
        post = next((r for r in win if r["type"] == "HANGUP" and r["event"].startswith("post_")), None)
        set_len = (plan_hang["_p"] - t0) / 1000.0 if plan_hang and plan_hang["_p"] else None
        length = (end["_t"] - t0) / 1000.0 if end else None
        modes = [r.get("audio_mode") for r in win if r["type"] == "STATE" and r["event"] == "state_change" and r["call_state"] == "OFFHOOK"]
        calls.append({
            "run": run, "idx": idx, "test": d.get("test", ""), "t0": t0, "method": d.get("method", ""), "sim": d.get("sim", ""),
            "planned": d["_p"], "alarm": alarm, "result": result,
            "drift": ((alarm["_t"] - alarm["_p"]) / 1000.0 if alarm and alarm["_p"] else None),
            "offhook_s": ((offhook["_t"] - t0) / 1000.0 if offhook else None),
            "length": length, "set_len": set_len, "hang": hang, "post": post, "audio_at_offhook": ",".join(m for m in modes if m) or "-",
            "not_due": bool(export_ms and t0 and (t0 + (set_len or 0) * 1000 + GRACE_S * 1000) > export_ms and not end),
        })
    return calls


def report_outgoing(rows, lines, b_incoming, export_ms):
    calls = outgoing_calls(rows, export_ms)
    lines.append("### Outgoing calls from this phone (Phase 4 evidence)\n")
    if not calls:
        lines.append("No dial requests were logged on this phone.\n")
        return
    used = set()
    lines.append("| Run.idx | Test | Method / SIM | Alarm drift s | Dial result | OFFHOOK +s | Set len s | Call length s (dial -> IDLE) | Within +-5 s | Hang-up timer (vs planned) | Phone state 3 s after | B side: rang +s / connected / B offhook->idle s | Verdict |")
    lines.append("|---|---|---|---:|---|---:|---:|---:|---|---|---|---|---|")
    stats = defaultdict(lambda: {"n": 0, "placed": 0, "ok": 0, "not_due": 0})
    for c in calls:
        brow = None
        if b_incoming:
            best = None
            for k, bc in enumerate(b_incoming):
                if k in used or bc["ring"] is None:
                    continue
                dt = (bc["ring"] - c["t0"]) / 1000.0
                if -MATCH_BEFORE_S <= dt <= MATCH_AFTER_S and (best is None or abs(dt) < abs(best[1])):
                    best = (k, dt)
            if best:
                used.add(best[0])
                bc = b_incoming[best[0]]
                conn = "yes" if bc["connected"] else "no (rang only)"
                b_len = note_value(bc["end"]["note"], "offhook_to_idle_s") if bc["end"] else None
                brow = "rang +%.1f / %s / %s" % (best[1], conn, b_len or "-")
                c["b_rang"] = True
            else:
                brow = "B did NOT ring in the match window"
                c["b_rang"] = False
        placed = c["offhook_s"] is not None or c.get("b_rang") is True
        ok_len = c["length"] is not None and c["set_len"] is not None and abs(c["length"] - c["set_len"]) <= TOL_S
        if c["not_due"]:
            verdict = "not yet due"
        elif placed and ok_len:
            verdict = "OK"
        elif not placed:
            verdict = "NOT PLACED"
        elif c["set_len"] is None:
            verdict = "no hang-up armed (manual)"
        elif c["length"] is None:
            verdict = "placed, END NOT SEEN"
        else:
            verdict = "placed, length OFF by %+.1f s" % (c["length"] - c["set_len"])
        s = stats[c["test"] or "(no test id)"]
        s["n"] += 1
        if verdict == "not yet due":
            s["not_due"] += 1
        else:
            s["placed"] += 1 if placed else 0
            s["ok"] += 1 if verdict == "OK" else 0
        res = c["result"]["note"] if c["result"] else "no dial_result row"
        res = res.replace("placeCall_returned_without_error", "returned")
        hang_txt = "-"
        if c["hang"] and c["hang"]["_p"] and c["hang"]["_t"]:
            hang_txt = "%+.1f s (%s)" % ((c["hang"]["_t"] - c["hang"]["_p"]) / 1000.0, note_value(c["hang"]["note"], "state_before") or "?")
        post_txt = c["post"]["call_state"] if c["post"] else "-"
        lines.append("| %s.%d | %s | %s / %s | %s | %s | %s | %s | %s | %s | %s | %s | %s | **%s** |" % (
            c["run"], c["idx"], c["test"] or "-", c["method"] or "-", c["sim"] or "-", fmt(c["drift"], "{:+.1f}"), res,
            fmt(c["offhook_s"]), fmt(c["set_len"], "{:.0f}"), fmt(c["length"]), "yes" if ok_len else "no", hang_txt, post_txt,
            brow or "(no B file)", verdict))
    lines.append("")
    lines.append("**Per test id (outgoing):**\n")
    lines.append("| Test id | Calls | Judged | Placed | OK (placed AND length within +-5 s) | Not yet due |")
    lines.append("|---|---:|---:|---:|---:|---:|")
    for test, s in stats.items():
        judged = s["n"] - s["not_due"]
        lines.append("| %s | %d | %d | %d | %d | %d |" % (test, s["n"], judged, s["placed"], s["ok"], s["not_due"]))
    lines.append("")
    lines.append("Plan criterion (Phase 4, item 12): >= 9 of 10 background calls (screen off / locked) placed AND ended within +-5 s of the set length. "
                 "Read the row for the screen-off / locked test id, not the screen-on one. 'Placed' is only as good as the call-state log: "
                 "if the watcher was not running, 'NOT PLACED' may just mean 'not logged' - check the B side column and the phones' call histories.\n")
    modes = sorted({c["audio_at_offhook"] for c in calls})
    lines.append("*Diagnostic (not a test criterion):* AudioManager mode at OFFHOOK on this phone: %s.\n" % ", ".join(modes))
    late = [c for c in calls if c["drift"] is not None]
    if late:
        drifts = [abs(c["drift"]) for c in late]
        lines.append("*Alarm drift of the scheduled calls:* n=%d, median %.2f s, worst %.2f s.\n" % (len(drifts), statistics.median(drifts), max(drifts)))


def report_refusals(rows, lines):
    ref = [r for r in rows if r["type"] == "REFUSED"]
    lines.append("### Allow-list refusals\n")
    if not ref:
        lines.append("No REFUSED rows in this file.\n")
        return
    lines.append("| Time | Test | Event | Number | Reason |")
    lines.append("|---|---|---|---|---|")
    for r in ref:
        lines.append("| %s | %s | %s | %s | %s |" % (clock(r["_t"]), r.get("test") or "-", r["event"], r.get("number_seen") or "-", r["note"]))
    lines.append("")
    dial_after = [r for r in rows if r["type"] == "DIAL" and r["event"] == "dial_request" and any(x["run"] == r["run"] and x["_t"] and r["_t"] and x["_t"] <= r["_t"] for x in ref if x["run"])]
    lines.append("Check: a REFUSED request must never be followed by a dial_request with the same run id: %s.\n" %
                 ("VIOLATED (%d)" % len(dial_after) if dial_after else "not violated"))


def report_states(rows, lines):
    st = [r for r in rows if r["type"] == "STATE"]
    lines.append("### Call-state sources and charger side-check\n")
    cb = sum(1 for r in st if "src=cb" in r["note"])
    bc = sum(1 for r in st if "src=bc" in r["note"])
    dup = sum(1 for r in st if r["event"] == "state_dup")
    lines.append("STATE rows: %d (callback %d, broadcast %d, duplicates %d). If one source is far lower than the other on this phone, tell me which." % (len(st), cb, bc, dup))
    both = [r for r in rows if r.get("plugged") and r.get("charging")]
    if both:
        agree = sum(1 for r in both if (r["charging"] == "true") == (r["plugged"] not in ("none", "unknown", "err")))
        lines.append("\nSide-observation for the Part 2 charging-flag fix (CF-1, not a test criterion): in %d rows `charging` agreed with `plugged` %d times and disagreed %d times. "
                     "Compare with the battery column and your own notes of when the charger was connected before drawing any conclusion." % (len(both), agree, len(both) - agree))
    lines.append("")


def analyse(path, b_rows=None):
    rows = load(path)
    lines = ["## %s\n" % path]
    export_rows = [r for r in rows if r["event"] == "csv_exported"]
    export_ms = export_rows[-1]["_t"] if export_rows else None
    tests = sorted({r["test"] for r in rows if r.get("test")})
    lines.append("Rows: %d | first %s | last %s | exported at %s | test ids: %s\n" % (
        len(rows), clock(rows[0]["_t"]) if rows else "-", clock(rows[-1]["_t"]) if rows else "-",
        clock(export_ms) if export_ms else "NO export marker row (file from an older build?)", ", ".join(tests) or "none"))
    b_inc = incoming_runs(b_rows) if b_rows is not None else None
    report_outgoing(rows, lines, b_inc, export_ms)
    report_incoming(rows, lines)
    report_refusals(rows, lines)
    report_states(rows, lines)
    return "\n".join(lines)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("files", nargs="+", help="A.csv [B.csv]")
    ap.add_argument("--out", help="save the report to this file")
    a = ap.parse_args()
    parts = ["# Phase 4+5 analysis\n"]
    b_rows = load(a.files[1]) if len(a.files) > 1 else None
    parts.append(analyse(a.files[0], b_rows))
    if len(a.files) > 1:
        parts.append(analyse(a.files[1], None))
    for extra in a.files[2:]:
        parts.append(analyse(extra, None))
    text = "\n".join(parts)
    print(text)
    if a.out:
        with open(a.out, "w", encoding="utf-8") as fh:
            fh.write(text)


if __name__ == "__main__":
    main()
