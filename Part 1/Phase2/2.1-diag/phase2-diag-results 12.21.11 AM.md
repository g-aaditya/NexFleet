# Phase 2 diagnostic (2.1-diag) — results sheet

Phone A only. Same place, same charger, same Wi-Fi setting for both runs. "n/a" is allowed; blank is not.

## A. Build check

| Check | Answer |
|---|---|
| Build compiled without errors? (YES / NO; if NO paste the exact text) | |
| Device information shows `2.1-diag (code 4)`? | |
| Readiness showed Green: 7 of 7 before Run 1? | |
| Branch name used for the work | |

## B. Conditions

| | Run 1 (NO wake lock) | Run 2 (WITH wake lock) |
|---|---|---|
| Date and clock time of Start tap | | |
| Clock time screen was switched off | | |
| Battery % at start / at end | | |
| Wall charger used? Charging indicator seen? | | |
| Wi-Fi on or off | | |
| Status line wording after Start (`wake lock: OFF/ON`) | | |
| Clock times of ANY touch or screen wake during the 45 min (write "none" if none) | | |
| Anything else that happened (call, message, notification, update) | | |
| Run length actually (min) | | |

## C. Results you can read from the log (I will also measure these)

| | Run 1 | Run 2 |
|---|---|---|
| Number of `SERVICE tick` lines | | |
| Largest `gap=` (s) | | |
| Number of gaps over 120 s | | |
| During a stall, was `up=` near 60 s? (YES / NO / no stall) | | |
| Any `EVENT doze_light_changed` or `light=true`? | | |
| `bucket=` values seen | | |
| `bgr=` values seen | | |
| `wl=` value on the ticks | | |

## D. Bug report (after Run 1)

| | |
|---|---|
| Took the bug report right after Run 1? (YES / NO) | |
| Script ran OK? (YES / NO; if NO paste the message) | |
| File sent: `bugreport-power-sections.txt` | |
| Anything in that file you did not want to share | |

## E. Problems and surprises

(Copy error text exactly.)

-

## F. Result

```
Phase: Part 1 – Phase 2 diagnostic (2.1-diag)
Result: COMPLETED / INVALID RUN / BUILD PROBLEM
Phone used: Phone A (S921E, Android 16)
What I did: (short)
What happened: (short; times of any touch; Wi-Fi on/off; battery % start/end)
Problems / surprises:
Evidence attached: (log file names, bugreport-power-sections.txt)
```
