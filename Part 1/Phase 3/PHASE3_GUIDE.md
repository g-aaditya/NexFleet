# Part 1 — Phase 3: Exact alarm reliability + keep-awake test (build 3.0-phase3)

**Status: READY TO RUN, after you give the go. Nothing here has been tested. Everything below is THEORETICAL or UNVERIFIED until you report.**
Phase 2 is closed as PARTIAL (accepted by you, 2026-10-11). Phone A's original heartbeat failure (no wake lock: max gaps 575.8 / 462.0 / 439.6 s) stays on record. This phase carries it forward; it does not waive it.

> **Honest warning — not compiled.** I have no Android SDK in my sandbox, so none of this code has been built. I read every file against the others for name and type mismatches, but a red error in Android Studio is still possible. If one appears, copy the exact text to me; do not guess a fix.

> **About the scope.** Your last message was cut off after "Prepare the complete Phase 3 testing package covering". I built the package for the whole Phase 3 section of the master plan, including the K1 / K2 / K3 keep-awake tests we approved on 2026-10-11. If you meant something narrower or wider, tell me and I will adjust.

## 1. Objective

1. Measure how precisely and reliably exact alarms fire in each phone state (answers OQ-4).
2. Decide the exact-alarm permission route: Variant A (`SCHEDULE_EXACT_ALARM`, user grants) or Variant B (`USE_EXACT_ALARM`).
3. Document force-stop behaviour.
4. Measure the 15-minute watchdog.
5. Decide the keep-awake strategy (alarm-wake only / continuous wake lock / hybrid) for the agent, using Phone A's stall as the problem to solve.

## 2. What changes

| | |
|---|---|
| **Unchanged** | `ReadinessChecker.kt`, `SettingsLinks.kt`, `LogStore.kt`, `DeviceInfo.kt`, `FleetService.kt` (the 2.1-diag service, kept so the control can be re-run if ever needed). |
| **Replaced** | `MainActivity.kt` — same Phase 1/2 screen, plus the Phase 3 section at the top. |
| **New** | `AlarmStore.kt` (results file and phone-state snapshot), `AlarmScheduler.kt`, `AlarmReceiver.kt`, `KeepAwakeService.kt` (K2), `WatchdogWorker.kt`. |
| **Manifest** | `WAKE_LOCK` (if not already there), the `AlarmReceiver`, the `KeepAwakeService`. |
| **Gradle** | One new dependency line (WorkManager, for the watchdog only). |
| **Version** | `3.0-phase3`, code 5. Variant B: `3.0-phase3-varB`, code 6. |
| **Results file** | `phase3-results.csv` inside the app, exported to Downloads as `fleetpoc-phase3-<MODEL>-<time>.csv`. |

## 3. Things you should know (not hidden)

| # | Point |
|---|---|
| F1 | Two kinds of test. **Batch** = N independent alarms scheduled up front (grid rows, overnight, close spacing, force stop). One lost alarm does not stop the others, and every planned alarm is written to the CSV first, so a missing alarm is visible as a PLAN row with no FIRE row. **Chain** (K1/K3) = one alarm at a time; each fired alarm schedules the next, like a real agent. If one link is lost, the chain stops (that is the point of K1). |
| F2 | **K1 and K3 hold no wake lock between alarms.** The CPU is expected to sleep between alarms, so `gap_elapsed_s − gap_uptime_s` is large there. That is normal. Only `drift_ms` (actual − planned) matters for K1/K3. |
| F3 | **K2** is a new service, not the 2.1-diag one. Ticks are anchored (slot k = start + k × 60 s), so lateness does not accumulate. The lock has a 10-minute timeout and is renewed every 8 minutes; each renewal is logged. The service keeps ticking past slot 60 until you press Stop K2. |
| F4 | A log line saying "lock released" is **not proof** the lock is gone. Step K2 includes a `dumpsys power` check with a positive control (lock visible while running, gone after Stop). It is the first time this check is used: UNVERIFIED. |
| F5 | **Battery cost of K2 cannot be read from a plugged-in run.** The plan runs K tests on the charger (same conditions as the failed Phase 2 runs). An optional unplugged K2 run (Part E, "K2-U") gives a rough cost. Without it, the wake-lock cost is not measured, and I will say so in the verdict. |
| F6 | Batteries are read from the system as whole percent. Differences of 1–2 points are noise. |
| F7 | Rows d, e and f are run **plugged in** (the plan does not say; this is my assumption so that rows b, d, e, f differ by one variable each). Row c is the unplugged one. |
| F8 | If the app process is killed while alarms are pending (force stop, swipe on some brands), alarms may be lost. That is a result, not an error. If the phone reboots, pending alarms are lost (Phase 7 tests this); note any reboot. |
| F9 | The `alarm_clock` API choice on the screen is **not part of the plan**. Leave it on `exact_idle` unless I tell you otherwise after the results. |
| F10 | Special-app grants (Exact alarms, Usage access, Display over apps) **survive** "Clear data" but are **reset by uninstall**. Variant B must be tested right after an uninstall, and you must read the Exact alarms row *before* tapping anything. |
| F11 | The watchdog is Android's periodic-work scheduler (WorkManager). Android only promises "about every 15 minutes, can be late". That is what we measure. |
| F12 | Both phones can run the same step at the same time. Only **one test at a time per phone**. Before every new test, tap **Cancel all pending alarms**. |

## 4. Prerequisites

- Both phones show **Readiness Green: 7 of 7** (do not clear data, do not uninstall, except where this guide says so).
- A **wall charger** for each phone. Not the laptop port.
- Phase 2 code committed (your git state: `git status` must be clean before A1).
- Phone B: Developer options are OFF. You only need adb on **Phone A** (step K2 release check). A stopwatch.
- A PIN set on each phone for row f (if none is set, set a temporary PIN now and remove it at the end of the phase; write that down).
- Both phones need at least 80 % battery before the unplugged overnight run.

## 5. Files

All in `fleetpoc-phase3/` next to this guide.

| File | Action | Where |
|---|---|---|
| `MainActivity.kt` | **Replace the whole file** | `app/src/main/java/com/fleetpoc/test/` |
| `AlarmStore.kt`, `AlarmScheduler.kt`, `AlarmReceiver.kt`, `KeepAwakeService.kt`, `WatchdogWorker.kt` | **New files** | same folder |
| `AndroidManifest.xml` | Add blocks 1 and 2 (see `AndroidManifest-additions.xml`) | `app/src/main/` |
| `app/build.gradle.kts` | Add one dependency line; `versionCode = 5`, `versionName = "3.0-phase3"` | `app/` |
| `analyze_phase3.py` | Keep on the laptop | anywhere |
| `test_synthetic_phase3.csv` | **Invented data** used only to test the script. Never send it as a result. | anywhere |
| `phase3-results.md` | Your answer sheet | anywhere |

---

## 6. Step-by-step

### Part A — Laptop

**A1. Git.**
1. Android Studio → **Terminal**. `git status` must say `nothing to commit, working tree clean`. If not, paste the output to me and stop.
2. ```
   git branch --show-current
   ```
   Write the branch name in `phase3-results.md` (section A).
3. ```
   git tag phase2-closed-partial
   git push origin phase2-closed-partial
   git switch -c phase3-alarms
   ```
   (`git checkout -b phase3-alarms` if `switch` is not recognised.) Tag `phase1-verified` stays untouched. Do not merge anything.

**A2. Source files.** In `app/src/main/java/com/fleetpoc/test/`:
1. Create the five new files (right-click the folder → New → Kotlin Class/File → name without `.kt`) and paste my contents: `AlarmStore`, `AlarmScheduler`, `AlarmReceiver`, `KeepAwakeService`, `WatchdogWorker`.
2. Open `MainActivity.kt`, select all, delete, paste my `MainActivity.kt`.
3. Each file starts with `package com.fleetpoc.test`. Make sure the package line appears only once per file.

**A3. Manifest.** Add **BLOCK 1** (`WAKE_LOCK`, only if the line is not already there) above `<application`, and **BLOCK 2** (receiver + service) below the `FleetService` entry. Do not add BLOCK 3 yet.

**A4. Gradle.** In `app/build.gradle.kts`:
- inside `dependencies { ... }` add:
  ```
  implementation("androidx.work:work-runtime:2.9.1")
  ```
- `versionCode = 5`, `versionName = "3.0-phase3"`.
- Click **Sync Now**.

**A5. Build.** **Build → Generate App Bundles or APKs → Generate APKs**. Any red error: copy the exact text to me.

**A6. Install over the top, Phone A then Phone B** (same method as before, **do not uninstall**). Open the app. Check on each phone:
- Title says `FleetPoC - Phase 3 (3.0-phase3)`.
- Device information shows `3.0-phase3 (code 5)`.
- Readiness shows **Green: 7 of 7**.
- "Exact alarms: ALLOWED" under the Phase 3 heading.
- The condition list and the three number fields are filled in.

**A7. Commit.**
```
git add .
git commit -m "Phase 3 build 3.0-phase3 (alarms, K1/K2/K3, watchdog; built, not yet tested)"
```
Check first that the branch shown is `phase3-alarms`.

---

### Part B — How to run a batch (used by every row)

1. Condition list → pick the row. The three fields fill in; leave them unless the row says otherwise.
2. Set the phone into the row's state (screen, charger, lock) **before** tapping Schedule where possible. Otherwise tap Schedule and do it within 10 seconds.
3. Tap **Schedule batch**. A message confirms "Batch Bn ... N alarms".
4. Do not touch the phone until the last alarm time has passed + 2 minutes. Write down any touch.
5. Wake the phone, open FleetPoC. The **summary** under the buttons shows fired / within 30 s / MISSING for the batch.
6. Tap **Cancel all pending alarms** (clears anything left) and go to the next row.
7. **Export results CSV** at the end of each session and copy it to the laptop. The CSV keeps growing across rows; you can export once per day.

### Part C — The grid (both phones, same day)

Each row = 10 alarms: first after 60–90 s, then every 90 s (about 14–16 minutes).

| Row | Phone state | How |
|---|---|---|
| a | Screen on, app open | Set Settings → Display → Screen timeout to 10 minutes first. Schedule, keep the app in the foreground. Do not touch. |
| b | Screen off, plugged in | Plug in the wall charger, schedule, power button within 10 s. |
| c | Screen off, **unplugged** | Schedule, unplug, power button within 10 s. Battery % at start and end is recorded in the CSV; also write it down. |
| d | App swiped from Recents, plugged in | Plug in, schedule, open Recents, swipe FleetPoC away, power button. |
| e | Battery saver on, plugged in | Settings → Battery → Power saving ON. Schedule, power button. Switch it OFF again after the row. The CSV column `power_save` must read `true`. |
| f | Locked with PIN, screen off, plugged in | Plug in, schedule, power button. Do not unlock until 2 minutes after the last alarm. The CSV column `locked` must read `true`. |

If a row's state did not match (for example `charging` is `true` in row c), mark the row **invalid and repeat it**. The analysis script prints the states it saw, so I will check this too.

### Part D — Close spacing, force stop, overnight

**D1. Close spacing** (both phones): preset *Close spacing (15 x 2 min)*. Unplugged, screen off, **untouched for 30 minutes**. Question: do alarms 2 minutes apart slip? The `doze` column tells us whether deep Doze was reached (I expect it will not be in 30 minutes: ESTIMATE).

**D2. Force stop** (both phones): preset *Force-stop test (5 x 2 min)*.
1. Schedule. Within 60 seconds: Settings → Apps → FleetPoC → **Force stop** → confirm. Do **not** open FleetPoC again.
2. Wait 12 minutes (all five planned times pass). Screen off or on, plugged or not: write it down.
3. Note whether anything fired: a FleetPoC notification, anything on screen, or an app start. (The CSV can only show alarms if the app process restarted.)
4. Now open FleetPoC. Summary should show the batch with MISSING alarms if none fired. Write what brought the app back (you opening it; anything else you saw).
5. Tap **Cancel all pending alarms**.

**D3. Overnight** — two nights, both phones the same night.
- **Night 1, plugged in**: preset *Overnight, plugged in (48 x 10 min)*. Plug in, screen off, go to sleep. Battery ≥ 50 %.
- **Night 2, unplugged**: preset *Overnight, unplugged (48 x 10 min)*. Battery ≥ 80 % at start. Unplug, screen off.
- Morning: wake the phone **after the last alarm (8 hours after the start) + 5 minutes**. Open FleetPoC, read the summary, export the CSV. Write down battery % (start and end), and whether the phone rebooted or died.

### Part E — Keep-awake tests, Phone A only (60 minutes each)

Conditions are the same as the failed Phase 2 runs: wall charger, screen off within 10 seconds of Start, no cable to the laptop, hands off, Wi-Fi as it was in Phase 2 (write on/off). Write down every touch.

**K1 — alarm chain.**
1. Cancel all pending first. Plug in. Alarm API = `exact_idle`.
2. Tap **Start K1**. Message "Chain K1-n started ...". Screen off.
3. Wait **62 minutes** (60 slots + margin). Wake, open FleetPoC. Summary shows the K1 line: fired / within 30 s / MISSING.
4. Export CSV.

**K2 — foreground service with renewed wake lock.**
1. Plug in. Tap **Start K2**. Status line says `K2 service: RUNNING`. Screen off within 10 seconds.
2. Wait **61 minutes**. Do not touch.
3. **Release check (needs the laptop; Phone A only; USB debugging is ON on Phone A).**
   - Plug the USB cable into the laptop. If a "Allow USB debugging?" box appears, tap Allow. In a terminal:
     - Windows: `adb shell dumpsys power | findstr FleetPoC`
     - Mac/Linux: `adb shell dumpsys power | grep FleetPoC`
   - **While K2 is still running**: expect a line containing `FleetPoC:k2` (this proves the check can see the lock). Save the output.
   - Tap **Stop K2** on the phone. Wait 5 seconds. Run the same command again. Expect **no** `FleetPoC:k2` line. Save the output.
   - If `adb` is "not recognised": it lives in the Android SDK `platform-tools` folder (Android Studio → Settings → Android SDK shows the path). If you cannot get it working in 10 minutes, skip it and write "not checked". I will not mark the release as confirmed.
4. Export CSV.

**K2-U — optional, unplugged battery cost.** Same as K2 but **unplugged**, battery ≥ 80 % at start, no release check needed this time. The CSV records battery % at the start and end rows. One run on one phone gives a rough number only (F6). Skip it if the day is running late; the verdict will then say "wake-lock battery cost not measured".

**K3 — hybrid. Run only if K1 failed** (analysis shows fewer than 95 % within ±30 s, or any gap above 2 minutes). Tap **Start K3** instead; everything else as K1. Slots 5, 10, 15 ... also hold a 20-second work lock.

**Order:** K1 first, then K2, then K3 if needed. Leave 10 minutes quiet between tests. Tap **Cancel all pending** and check the K2 status line says "not running" before each start.

### Part F — Watchdog (both phones, run alone)

1. Nothing else running (Cancel all pending; K2 not running).
2. Unplugged, screen off. Tap **Start watchdog**. Note the clock time.
3. Leave it **2 hours**. Do not touch it.
4. Wake the phone, open FleetPoC, tap **Stop watchdog**. Export CSV.
5. Expected: about 8–9 WATCHDOG rows. Each row shows how late it was against "previous run + 15 minutes".

### Part G — Variant B (`USE_EXACT_ALARM`), last, both phones

Do this only after every other test above has finished and been exported. **The uninstall deletes the app's log and results file.**

1. Export the log **and** the CSV. Confirm both files are on the laptop.
2. Manifest: **remove** the `SCHEDULE_EXACT_ALARM` line, **add** `USE_EXACT_ALARM` (BLOCK 3 in `AndroidManifest-additions.xml`). Gradle: `versionCode = 6`, `versionName = "3.0-phase3-varB"`. Sync, build.
3. **Uninstall FleetPoC from the phone** (long-press the icon → Uninstall, or Settings → Apps → FleetPoC → Uninstall). Install the Variant B APK.
4. **Start the stopwatch at your first tap** on any Fix button (same rule as Phase 2), after you have first done the following **without tapping anything else**: open the app and read the **Exact alarms** row. Write the exact text of its label and detail line (GREEN or RED) in the sheet. Do not tap Fix on that row until you have written it down. This answers "is `USE_EXACT_ALARM` granted automatically for a sideloaded app?" (THEORETICAL).
5. Bring the other readiness items to green as in Phase 2. Stop the stopwatch at **ALL 7 ITEMS GREEN** in the log. Record the time. (On Phone A this is the setup time I am missing; note it is with Variant B's manifest.)
6. Run grid rows **a** and **b** (Part B/C). Export log and CSV.
7. Decision after the results: I tell you which variant to keep for later phases. Until then, leave Variant B installed.

---

## 7. Analyse on the laptop

```
py analyze_phase3.py fleetpoc-phase3-SM-S921E-<time>.csv     (Windows)
python3 analyze_phase3.py fleetpoc-phase3-SM-S921E-<time>.csv  (Mac/Linux)
```
It prints one Markdown block per batch: fired / within 30 s / late / MISSING, median and worst drift, whether the 95 % target is met, the states the phone was really in, battery start/end, process-id changes, K-test gaps above 2 minutes, K2 lock lines, and the watchdog table. Add `--out report.md` to save it. You can run both phones' files in one call. **Send me the CSV files themselves; the script output is for you.**

The script was tested only on a synthetic CSV I made up. It has never seen a real export: UNVERIFIED. If it errors, send me the exact message.

---

## 8. Expected results (written **before** the runs so I cannot bend them afterwards)

| Test | Expectation (all THEORETICAL / ESTIMATE) | What would change my mind |
|---|---|---|
| Rows a, b, d, f | Almost all alarms within a few seconds of planned. | Any row below 95 % within ±30 s. |
| Row c (unplugged) | Same as above for a 15-minute test. [Likely] | Late or missing alarms: Doze/standby is delaying them. |
| Row e (battery saver) | May be delayed. [Guessing] | If on time, battery saver is not a problem. |
| Close spacing | Alarms 2 minutes apart fire on time; deep Doze not reached in 30 minutes. [Likely] | Slips mean a minimum-spacing rule is needed. |
| Force stop | Pending alarms do **not** fire after a force stop; only you opening the app brings it back. [Likely] | Any alarm firing after force stop. |
| Overnight | Mostly on time; unplugged may show slips in deep Doze (alarms with allow-while-idle can still be rate-limited: roughly one per few minutes in Doze, not verified for these phones). [Guessing] | Many missing alarms or a reboot. |
| K1 on Phone A | Possible pass: alarms are designed to wake the device. [Guessing] The Phase 2 stall was the Handler, not alarms. | Slots late by minutes, or chain stops (MISSING from some slot on). |
| K2 on Phone A | Pass: ≥ 95 % within ±30 s, no gap above 2 min (matches the 64/64 diagnostic). [Likely] | Gaps above 2 min with the lock held would mean the lock is not enough on this phone. |
| K2 release | `FleetPoC:k2` visible while running, gone after Stop. | Still listed after Stop → release is broken. |
| Variant B | Auto-granted for a sideloaded app. [Guessing] — I have no evidence either way. | The Exact alarms row reads RED after a fresh install → Variant B needs a manual toggle too. |
| Watchdog | About every 15 minutes, up to several minutes late when unplugged and screen off. [Guessing] | Runs stop after some time → periodic work is killed on that phone. |

### Reading the keep-awake result (decision rule from the master plan)

| Outcome | Decision |
|---|---|
| K1 passes | Alarm-wake only (no standing wake lock). |
| K1 fails, K2 passes | Continuous wake lock with renewal becomes a Part 2 requirement; its battery cost is recorded (or marked "not measured"). |
| K1 and K2 fail, K3 passes | Hybrid. |
| All fail | NEEDS CHANGE. |

## 9. Pass / failure of this phase

- **Pass criterion (master plan, item 12):** in the settings we will actually use (plugged in, battery unrestricted, lock policy chosen), ≥ 95 % of alarms within ±30 s on both phones. Force-stop behaviour and recovery documented. The chosen keep-awake strategy keeps ≥ 95 % of 60-second ticks within ±30 s over 60 minutes on Phone A with no gap above 2 minutes, and the lock (if used) is confirmed released after Stop.
- **Failure criterion:** alarms regularly missed or late by minutes in the planned configuration, no way to make them reliable; or K1, K2 and K3 all fail on Phone A.
- **Run invalid** (repeat it) = the phone state did not match the row, the phone was touched, rebooted or the build was not 3.0-phase3.
- The verdict is yours. I will give a recommendation with the numbers, then you decide.

## 10. Three-day plan (matches the 30-day schedule; ESTIMATE of time)

| Day | Phone A | Phone B |
|---|---|---|
| **Day 1 (Mon Oct 12)** daytime | Install; rows a–f (≈ 1.5 h); close spacing (30 min); force stop (15 min) | Same |
| Day 1 night | Overnight, **plugged in** | Overnight, **plugged in** |
| **Day 2 (Tue Oct 13)** daytime | K1 (62 min) → K2 (61 min + release check) → K3 only if K1 failed. Optional: K2 unplugged 60 min for battery cost | Watchdog 2 h, then export |
| Day 2 night | Overnight, **unplugged** | Overnight, **unplugged** |
| **Day 3 (Wed Oct 14)** | Watchdog 2 h; then Variant B rows a, b | Variant B rows a, b |
| Day 4 (Thu Oct 15) | You send results; I give the recommendation | |

If a day slips, tell me; the schedule has one spare day before Checkpoint 3.

## 11. Troubleshooting

| Problem | Try |
|---|---|
| Red error on build | Copy the exact text to me. Do not guess. |
| `Unresolved reference: work` or `WorkManager` | The Gradle line is missing or Sync did not run. Add it, Sync Now. |
| "NOT SCHEDULED: exact alarms are not allowed" | Readiness item 3 (Exact alarms) is RED. Tap Fix, enable "Allow", return to the app. |
| Summary says `not yet due` after the time passed | Wait 2 more minutes (grace window); alarms can be a little late. |
| Phone rebooted during a run | Note the time. Mark the run invalid and repeat it. |
| Status line says K2 `RUNNING` but you did not start it | Tap **Stop K2**. |
| `adb` not recognised | See step K2.3. Skip and write "not checked" if it takes more than 10 minutes. |
| Export CSV fails | Check storage space; try again; report the log line. |
| App was restarted by Android between rows | Normal after permission changes. Readiness lines in the log will show `first-seen`. |

## 12. Evidence to send back

1. The CSV exports from both phones (one per session is fine; not one per row).
2. The log exports (Phase 1 style) from both phones.
3. The `adb shell dumpsys power` outputs (before and after Stop K2) from Phone A, or "not checked".
4. Filled `phase3-results.md` (conditions, touches, battery %, Variant B Exact alarms row text, setup time).
5. Photos/screenshots are optional. Do not re-send Phase 2 logs.

## 13. Must be completed before Phase 4

Results sheet filled for both phones, verdict from you (PASS / FAIL / PARTIAL / NEEDS CHANGE), keep-awake strategy and permission variant chosen.

---

# STOP

Do **not** start Phase 4. When you have results, reply with:

```
Phase: Part 1 – Phase 3 (exact alarms + keep-awake)
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: Phone A (S921E, Android 16) / Phone B (M135FU, Android 14)
What I did: (short)
What happened: (short; invalid rows; reboots; touches)
Problems / surprises:
Evidence attached: (file names)
```
