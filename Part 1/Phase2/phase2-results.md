# Phase 2 results — fill this in and send it back

Part 1 – Phase 2: Phone preparation, permissions and readiness checks.
Fill one column per phone. Write exact words from the screen where asked. "n/a" is allowed; blank is not.

## A. Phone references

| Field | Phone A | Phone B |
|---|---|---|
| Brand / model | | |
| Android version / API level | | |
| Build display (skin / OS version) | | |
| Carrier, SIM state (READY?) | | |
| App version shown on screen (expect `2.0-phase2 (code 3)`) | | |
| How the Phase 2 build was installed (sideload APK / cable) | | |
| "Installed by" value shown | | |
| Phase 1 copy uninstalled first? (YES / NO) | | |

## B. Readiness items — Phone A

"Initial" = state when the app first opened. "Path used" = the real menu path you took. "Surprise" = extra warning, hidden toggle, blocked option, wrong page opened by Fix.

| # | Item | Initial (RED/GREEN) | Fix button worked? (YES/NO) | Exact path used on this phone | Surprise | Final (RED/GREEN) | Flip-back: turned RED when switched off? (YES/NO) | Back to GREEN after restore? (YES/NO) |
|---|---|---|---|---|---|---|---|---|
| 1 | Phone-call permissions | | | | | | | |
| 2 | Notifications | | | | | | | |
| 3 | Exact alarms | | | | | | | |
| 4 | Battery unrestricted | | | | | | | |
| 5 | Background data | | | | | | | |
| 6 | Usage access | | | | | | | |
| 7 | Display over other apps (fallback) | | | | | | | |

Master-plan break test (Battery set back to Optimized → row turned RED?): YES / NO
Was "Allow restricted settings" needed? (YES / NO) If YES: for which item, and the path:

## C. Readiness items — Phone B

| # | Item | Initial (RED/GREEN) | Fix button worked? (YES/NO) | Exact path used on this phone | Surprise | Final (RED/GREEN) | Flip-back: turned RED when switched off? (YES/NO) | Back to GREEN after restore? (YES/NO) |
|---|---|---|---|---|---|---|---|---|
| 1 | Phone-call permissions | | | | | | | |
| 2 | Notifications | | | | | | | |
| 3 | Exact alarms | | | | | | | |
| 4 | Battery unrestricted | | | | | | | |
| 5 | Background data | | | | | | | |
| 6 | Usage access | | | | | | | |
| 7 | Display over other apps (fallback) | | | | | | | |

Master-plan break test (Battery set back to Optimized → row turned RED?): YES / NO
Was "Allow restricted settings" needed? (YES / NO) If YES: for which item, and the path:

## D. Setup time

| Field | Phone A | Phone B |
|---|---|---|
| Stopwatch time from first Fix tap to "Green: 7 of 7" (min:sec) | | |
| Timestamp of `Readiness: ALL 7 ITEMS GREEN` in the log (cross-check) | | |
| Items that could NOT be granted (name + why), or "none" | | |
| Extra manual brand steps used (Part D of the guide), and their minutes, or "none" | | |

## E. Foreground service, 1 hour, screen off, on charger

| Field | Phone A | Phone B |
|---|---|---|
| Service started at (clock time) | | |
| Log said `charging=true` at start? (YES / NO) | | |
| Notification visible after Start? (YES / NO) | | |
| Notification still visible after the hour? (YES / NO) | | |
| Status line after the hour (RUNNING / NOT RUNNING) | | |
| Number of `SERVICE tick` lines | | |
| Largest `gap=` value (seconds) | | |
| Any gap above 120 s? (YES / NO) If YES: tick number, gap, same `pid`? | | |
| Same `pid` on every line? (YES / NO) | | |
| Killed within the hour? (YES / NO) | | |
| Exported log file name | | |
| If a retry was needed: which extra setting was applied before the retry | | |

## F. Brand-specific restrictions seen

(Extra protection screens, hidden toggles, items the app cannot see, anything a different brand might do differently. One line each.)

- Phone A:
-
- Phone B:
-

## G. Problems and surprises

(Copy error text exactly.)

-

## H. Evidence checklist (master plan)

- [ ] Screenshot of the green Readiness screen, Phone A
- [ ] Screenshot of the green Readiness screen, Phone B
- [ ] Exported log with service lines, Phone A
- [ ] Exported log with service lines, Phone B
- [ ] Setup time for each phone (section D)
- [ ] Exact menu paths and surprises for each phone (sections B, C, F)

## I. Result

```
Phase: Part 1 – Phase 2
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: (brand, model, Android version for each)
What I did: (short)
What happened: (short, include numbers: setup time, ticks, largest gap)
Problems / surprises:
Evidence attached: (screenshots, exported log file names)
```
