# Phase 4 + 5 — answer sheet (build 4.0-phase45)

Fill in as you go. "Not done" and "not tested" are valid answers. Never fill a cell from memory or guess; write what you saw.
Status of this sheet: **EMPTY. Nothing below has been measured.**

## A. Build and install (Phase 4, Part A)

| Item | Phone A (S921E) | Phone B (M135FU) |
|---|---|---|
| Android version (Device information) | | |
| Build shown in Device information (expect `4.0-phase45 (code 7)`) | | |
| Title on main screen | | |
| Readiness (expect Green 7 of 7) | | |
| Installed over the top, no uninstall? (yes/no) | | |
| Build errors (copy exact text, or "none") | | |
| Backup of the 3 files made (A1)? | | |

## B. Setup (Part B)

| Item | Phone A | Phone B |
|---|---|---|
| Status: phone-call permissions | | |
| Status: exact alarms | | |
| Peer saved (toast text, last 4 digits only) | | |
| Call watcher: RUNNING since | | |
| SIM drop-down entries (copy each) | | |
| Preferred calling SIM setting (menu path used) | | |
| Voice balance / plan at start | | |
| Screen lock (PIN) set on A? | | |
| Ringer up / DND off on B? | | |
| Wi-Fi on/off | | |
| Third phone / number available? | | |

## C. Phase 4 results

Fill "Result" with what you saw (placed? ended by itself? time on stopwatch). Do not judge PASS/FAIL per row; the analysis does that.

| Test id | Date / start time | Settings (length, SIM, method) | Result (what you saw) | Touched A or B during run? | Anything odd |
|---|---|---|---|---|---|
| P4-S2 | | | | | |
| P4-S3 (10 calls) | | | Answered on B: __ of 10 | | |
| P4-S4 (10 calls) | | | Answered on B: __ of 10 | | |
| P4-S4 after: call watcher still RUNNING? | | | | | |
| P4-S5 | | length 45 | A's call ended at __ s. B: missed call? voicemail? | | |
| P4-S6 | | | A showed/played: ___ ; B showed: ___ (or NOT TESTED) | | |
| P4-S7 step 1 (own number, Call now) | | | Toast text: | | |
| P4-S7 step 2 (own number, batch) | | | Toast text: | | |
| P4-S7 step 3 (`*#06#`) | | | Toast text: | | |
| P4-S7 step 4 (peer written differently; optional) | | | | | |
| P4-S8-sim1 | | | SIM shown in A's history; number shown on B | | |
| P4-S8-sim2 | | | | | |
| P4-S9 variants (only if S4 < 9 of 10) | | | | | |

Exports: CSV A file name ______ ; CSV B file name ______ ; log A ______ ; log B ______ ; call-history screenshots (file names) ______

Result block (copy into the chat):

```
Phase: Part 1 – Phase 4 (outgoing call + auto hang-up)
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: Phone A (S921E, Android ?) / Phone B (M135FU, Android 14)
What I did:
What happened:
Problems / surprises:
Evidence attached:
```

# STOP — do not go further until Phase 4 has a verdict and you have authorised Phase 5.

## D. Phase 5 results (locked)

Android versions re-checked before Phase 5: A ______ B ______

| Test id | Window (min) / policy | B state | Calls made | Answered and connected | Ignored | Other (what you saw) |
|---|---|---|---|---|---|---|
| P5-T1on | | screen on | 10 | | | |
| P5-T1off | | screen off | 10 | | | |
| P5-T1lock | | locked | 10 | | | |
| P5-T2 | closed | off | 10 | | | |
| P5-T3 | | | 2 (third phone) | | | Number visible on B? Answered the third phone? |
| P5-T3b (optional) | number_required | | 3 + 3 | | | Permission dialog text / "restricted setting"? |
| P5-T4 | | already on a call | 2 | | | |
| P5-T5a | | | 2 | | | B idle after A hung up? |
| P5-T5b | | | 3 | | | Too slow on any run? |
| P5-T6 | | | 5 | | | Time from B answering to B hanging up, each run |
| P5-T7 | | DND on | 5 | | | Did B ring/vibrate? |
| P5-T8 | | | 3 | | | What each phone showed/played |

Question to answer in words (OQ-3): was the caller's number readable on B, and with which permission state (Call-log permission granted / not granted)? ______

Exports: CSV A ______ ; CSV B ______ ; logs ______ ; screenshots ______

Result block:

```
Phase: Part 1 – Phase 5 (auto-answer + ignoring unexpected calls)
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used:
What I did:
What happened:
Problems / surprises:
Evidence attached:
```

# STOP — do not start Phase 6.
