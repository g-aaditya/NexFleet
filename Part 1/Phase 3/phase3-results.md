# Phase 3 — results sheet (build 3.0-phase3)

Fill one sheet for both phones. "n/a" is allowed; blank is not. Numbers that the CSV already holds (fired / within 30 s / drift) I will compute myself from the CSV, so you only write what the CSV cannot know: what you did, what you touched, what you saw.

## A. Build check

| Check | Phone A | Phone B |
|---|---|---|
| Build compiled without errors? (YES / NO; if NO paste the exact text) | | |
| Device information shows `3.0-phase3 (code 5)`? | | |
| Readiness Green: 7 of 7 before the first test? | | |
| "Exact alarms: ALLOWED" shown? | | |
| Git branch before A1 / branch used for the work | | |
| Wi-Fi on or off during the tests | | |

## B. Grid (10 alarms per row; batch number from the summary line)

| Row | Phone | Batch id | Start time | State matched the row? (screen / charger / lock / battery saver) | Touches (time) | Summary line from the phone (fired / within 30 s / MISSING) | Valid? |
|---|---|---|---|---|---|---|---|
| a screen on, app open | A | | | | | | |
| a | B | | | | | | |
| b screen off, plugged | A | | | | | | |
| b | B | | | | | | |
| c screen off, unplugged (battery % start → end) | A | | | | | | |
| c | B | | | | | | |
| d swiped from Recents, plugged | A | | | | | | |
| d | B | | | | | | |
| e battery saver, plugged | A | | | | | | |
| e | B | | | | | | |
| f PIN-locked, screen off, plugged | A | | | | | | |
| f | B | | | | | | |

Temporary PIN set for row f? (YES / NO / already had one) — and removed afterwards? ____

## C. Close spacing, force stop, overnight

| Test | Phone | Batch id | Start / end time | Battery % start → end | Touches | Reboot or phone died? | Summary line |
|---|---|---|---|---|---|---|---|
| Close spacing (15 × 2 min), unplugged | A | | | | | | |
| | B | | | | | | |
| Overnight plugged in (48 × 10 min) | A | | | | | | |
| | B | | | | | | |
| Overnight unplugged (48 × 10 min) | A | | | | | | |
| | B | | | | | | |

### Force stop (write what you SAW, not what you expected)

| | Phone A | Phone B |
|---|---|---|
| Time of Force stop | | |
| Did anything fire / appear in the 12 minutes after? (notification, app start, anything) | | |
| Summary line after opening the app | | |
| What brought the app back? | | |
| Anything else (e.g. app showed as "stopped", other brands' behaviour) | | |

## D. Keep-awake tests (Phone A)

| | K1 | K2 | K3 (only if K1 failed) | K2-U (optional, unplugged) |
|---|---|---|---|---|
| Batch id | | | | |
| Date and clock time of Start tap | | | | |
| Clock time screen was switched off | | | | |
| Battery % at start / at end | | | | |
| Wall charger used? Charging indicator seen? | | | | (unplugged) |
| Wi-Fi on or off | | | | |
| Clock times of ANY touch during the 60 min | | | | |
| Anything else that happened | | | | |
| Summary line (fired / within 30 s / MISSING) | | | | |

### K2 release check (`adb shell dumpsys power | findstr FleetPoC` or `| grep FleetPoC`)

| | Output (paste the relevant lines, or "no line") |
|---|---|
| While K2 was still running — expected: a line with `FleetPoC:k2` | |
| After Stop K2 + 5 s — expected: no such line | |
| Not checked? (reason) | |

If the first output has no `FleetPoC:k2` line, the check cannot see the lock and the second output proves nothing — write that here.

## E. Watchdog

| | Phone A | Phone B |
|---|---|---|
| Start time | | |
| Screen off / unplugged as required? | | |
| Touches | | |
| Stop time | | |
| Runs seen in the log (count) | | |

## F. Variant B (`USE_EXACT_ALARM`)

| | Phone A | Phone B |
|---|---|---|
| Log and CSV of Variant A exported and on the laptop BEFORE uninstall? | | |
| Exact alarms row text right after the fresh install, BEFORE any tap (label and detail line, GREEN/RED) | | |
| Did you tap anything before reading that row? | | |
| Setup time, first Fix tap → `ALL 7 ITEMS GREEN` (stopwatch) — note this is on the Variant B install | | |
| Row a batch id / summary line | | |
| Row b batch id / summary line | | |

## G. Carry-over from Phase 2 (still missing)

The on-screen settings paths for the seven readiness checks were not received. I need them as text for the phone guide in Part 2. For each item and each phone, write the menu path you actually tapped (e.g. `Settings > Apps > FleetPoC > Permissions > Phone`). Do this from memory or while re-opening the settings page; it does not need a new test.

| Readiness item | Phone A path | Phone B path |
|---|---|---|
| Phone calls | | |
| Notifications | | |
| Exact alarms | | |
| Battery unrestricted | | |
| Background data | | |
| Usage access | | |
| Display over other apps | | |

## H. Problems and surprises

(Copy error text exactly.)

-

## I. Evidence checklist

- [ ] CSV exports, Phone A
- [ ] CSV exports, Phone B
- [ ] Log exports, Phone A and B
- [ ] `dumpsys power` outputs (before and after Stop K2) or "not checked"
- [ ] This sheet, sections A–H filled
- [ ] Settings paths (section G), if you can

## J. Result

```
Phase: Part 1 – Phase 3 (exact alarms + keep-awake)
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: Phone A (S921E, Android 16) / Phone B (M135FU, Android 14)
What I did: (short)
What happened: (short; invalid rows; reboots; touches)
Problems / surprises:
Evidence attached: (file names)
```
