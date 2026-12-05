# Part 1 — Phase 2 diagnostic: build 2.1-diag

**Status: READY TO RUN. Nothing here has been tested. Everything below is THEORETICAL or UNVERIFIED until you report.**
Phase 2 is still open. This is a diagnostic inside Phase 2, not Phase 3.

> **Honest warning — not compiled.** Same as before: no Android SDK in my sandbox. If Android Studio shows a red error, copy the exact text to me.

## 1. Objective

Find out **why Phone A's 60-second heartbeat stalls** while its process stays alive. Two questions:

1. When it stalls, is the CPU asleep (uptime clock stops), or is the CPU awake but the app not running?
2. If we hold a wake lock, do the stalls disappear?

## 2. What changes (and what does not)

| | |
|---|---|
| **Unchanged** | The heartbeat is still `Handler.postDelayed(60 s)` on the main Looper, `START_NOT_STICKY`, type `specialUse`. This is the thing under test. |
| **Added: instrumentation only** | Each tick line also shows `up=` (uptime delta), `susp=` (gap minus up = estimated seconds the CPU slept), `chg=` charging, `light=` light Doze, `idle=` deep Doze, `ps=` power-saver, `bucket=` app standby bucket, `bgr=` background-restricted, `wl=` wake lock held. |
| **Added: event lines** | `EVENT screen_on / screen_off / power_connected / power_disconnected / doze_deep_changed / doze_light_changed / powersave_changed`. |
| **Added: the one experiment variable** | Two Start buttons: **NO wake lock** and **WITH wake lock** (a partial wake lock that releases itself after 90 minutes at the latest). |
| **Manifest** | One new line: `WAKE_LOCK` (a normal permission, granted automatically, no dialog). |
| **Version** | `2.1-diag`, code 4. |

### Things you should know (not hidden)

| # | Point |
|---|---|
| F1 | `susp` is an **estimate**: it also includes scheduling delay. Reading: `up` near 60 and `susp` large → the CPU slept. |
| F2 | `light=` is read by name (reflection) so a missing method shows `n/a` instead of breaking the build. If it shows `n/a` on a phone, light Doze is not readable there. |
| F3 | `EVENT` lines are logged **when delivered**. If the CPU is asleep, a late delivery looks late. They show *order* well and *exact time* only roughly. |
| F4 | The event receiver is a small extra process activity. Observer effect is expected to be small, but it is not zero. |
| F5 | The `doze_light_changed` broadcast is a guess about the action name (UNVERIFIED). The `light=` value on each tick is the reliable one. |
| F6 | The tick loop is protected: a logging error cannot stop the heartbeat (the next tick is always scheduled). |
| F7 | A wake lock **costs battery**. This is a diagnostic, not a design decision. |

## 3. Prerequisites

- Phone A with all 7 Readiness items green (do not clear data, do not uninstall).
- A **wall charger** for Phone A. Not the laptop's USB port.
- Phase 2 code committed on branch `phase2-readiness` (guide step A7 from before).
- A stopwatch or the laptop clock. A notepad for the times you touch the phone.

## 4. Files

All in `fleetpoc-phase2-diag/` next to this guide.

| File | Action | Where |
|---|---|---|
| `FleetService.kt` | **Replace the whole file** | `app/src/main/java/com/fleetpoc/test/` |
| `MainActivity.kt` | **Replace the whole file** | same folder |
| `AndroidManifest.xml` | **Add one line** (see `AndroidManifest-additions.xml`) | `app/src/main/` |
| `app/build.gradle.kts` | `versionCode = 4`, `versionName = "2.1-diag"` | `app/` |
| `extract_bugreport_sections.py` | Keep on the laptop | anywhere |
| `phase2-diag-results.md` | Your answer sheet | anywhere |

Untouched: `ReadinessChecker.kt`, `SettingsLinks.kt`, `LogStore.kt`, `DeviceInfo.kt`.

---

## 5. Step-by-step

### Part A — Laptop

**A1. Git: mark what produced the four earlier logs, then branch.**

1. Android Studio → **Terminal** tab.
2. ```
   git status
   ```
   Must say `nothing to commit, working tree clean`, on branch `phase2-readiness`. If not, paste the output to me and stop.
3. ```
   git tag phase2-v2.0-tested
   git push origin phase2-v2.0-tested
   git switch -c phase2-diag
   ```
   (`git checkout -b phase2-diag` if `switch` is not recognised.) The tag keeps the exact code behind the earlier logs. The Phase 1 tag `phase1-verified` stays untouched. Do not merge anything.

**A2. Replace the two Kotlin files.**

1. Project panel (view = **Project**) → `app/src/main/java/com/fleetpoc/test/`.
2. Open `FleetService.kt`, select all, delete, paste my `FleetService.kt`.
3. Open `MainActivity.kt`, select all, delete, paste my `MainActivity.kt`.
4. Check: right-click the file tab → **Git → Show Diff**. `MainActivity.kt` should show only 5 small changes (title, two Start buttons instead of one, the status line, and `startService`). If more is marked, tell me.

**A3. Manifest.** Open `app/src/main/AndroidManifest.xml`. Add the `WAKE_LOCK` line from `AndroidManifest-additions.xml` next to the other `<uses-permission>` lines, above `<application`.

**A4. Version.** In `app/build.gradle.kts`: `versionCode = 4`, `versionName = "2.1-diag"`. Click **Sync Now**.

**A5. Build.** **Build → Generate App Bundles or APKs → Generate APKs**. Any red error: copy the exact text to me.

**A6. Install over the top on Phone A only** (same method as before, **do not uninstall**). Open the app. Check:
- Title says `FleetPoC - Phase 2 (2.1-diag)`.
- Device information shows `2.1-diag (code 4)`.
- Readiness shows **Green: 7 of 7**. If not, use Fix first.
- Two Start buttons exist.

**A7. Commit.**
```
git add .
git commit -m "Phase 2 diagnostic build 2.1-diag (instrumentation + wake lock switch, built, not yet tested)"
```
Check first that the branch shown is `phase2-diag`.

### Part B — Run 1 on Phone A: NO wake lock

Conditions identical for both runs. Write down: Wi-Fi on or off, battery %, room (same place), time.

1. Plug Phone A into the **wall charger**. Wait until the charging indicator shows.
2. Open FleetPoC. Tap **Start service - NO wake lock**.
3. Status line must say `RUNNING ... wake lock: OFF`. Notification visible.
4. **Press the power button within 10 seconds** (screen off). Write down the clock time.
5. Leave it for **45 minutes**. Do not touch it. No cable to the laptop. Note the clock time of any touch, however short.
6. After 45 minutes: wake, unlock, open FleetPoC, tap **Stop service**, then **Export log (to Downloads folder)**. Copy the file to the laptop.
7. **Immediately take a bug report on the phone:** Settings → Developer options → **Take bug report** → **Full report** → confirm. Wait for the "Bug report captured" notification, tap it, and share the file to yourself (email, Drive or Quick Share).
8. Do not send the whole bug report yet. On the laptop run the extraction script (section 6). Read the output file. Send me that file only.
9. Wait until the bug report is finished and the phone is quiet for about 10 minutes before Run 2.

### Part C — Run 2 on Phone A: WITH wake lock

Repeat Part B steps 1–6 with one difference: tap **Start service - WITH wake lock**. The status line must say `wake lock: ON`. Skip the bug report. Same location, same Wi-Fi setting, same charger.

---

## 6. Extract the power sections from the bug report

1. Install Python 3 on the laptop if you do not have it.
2. Put `extract_bugreport_sections.py` next to the bug report `.zip`.
3. In a terminal opened in that folder:
   - Windows: `py extract_bugreport_sections.py bugreport-XXXX.zip`
   - Mac/Linux: `python3 extract_bugreport_sections.py bugreport-XXXX.zip`
4. It writes `bugreport-power-sections.txt`. Open it and read it. It should contain only power/battery sections, but a battery history lists app names, so check you are happy to share it.
5. The script is UNVERIFIED on a real bug report. If it prints "No ... sections found", send me the exact message. As a fallback you can send the whole zip if you accept that it contains device and usage details.

---

## 7. Expected results (written **before** the runs so I cannot bend them afterwards)

### Run 1 (no wake lock)

| What the log shows | Meaning |
|---|---|
| Stalls like before (gaps of minutes) **and** `up` stays near 60 s while `gap` is large (`susp` large) | The CPU was suspended. Handler uses the uptime clock, which stops. (My leading hypothesis, LIKELY.) |
| Stalls **and** `up` grows with `gap` (`susp` near 0) | The CPU was awake but the app/Looper was not running: process freeze or blocked thread. Different cause, different fix. |
| No stall in 45 min | Not reproduced. Tell me what was different. Do not conclude anything. |
| `EVENT doze_light_changed light=true` or `light=true` on tick lines just before the stalls | Light Doze is involved in removing wake-ups. |
| `bucket=RESTRICTED` or `bgr=true` | Samsung/Android has restricted the app. Different cause. |

### Run 2 (wake lock ON)

| What the log shows | Meaning |
|---|---|
| All gaps near 60 s, `wl=held` on every tick | The wake lock cures it. Combined with Run 1 `susp` large → CPU suspension confirmed as the mechanism. |
| Still stalls with `wl=held` | The wake lock does not help on this phone. Suspension is not the whole story (Samsung freezing or killing wake locks). |
| `wl=none` while expecting ON | The lock was lost or failed. Read the `SERVICE started ... wakelock=` line. |

### What this does **not** decide

Whether the final app should use a wake lock, an alarm, or anything else. That is decided after the data, and it needs the master plan's Phase 3 test for alarms anyway.

---

## 8. Pass / failure of this diagnostic

- **Done** = both runs completed under the stated conditions, both exported logs and the extracted bug report sections delivered, and the clock times of any touch noted.
- **Run invalid** (repeat it) = the phone was unplugged, touched, or restarted; or the build was not 2.1-diag.
- This diagnostic does not itself produce PASS or FAIL for Phase 2. The Phase 2 verdict stays with you.

## 9. Troubleshooting

| Problem | Try |
|---|---|
| Red error on build | Copy the exact text to me. Do not guess. |
| `Unresolved reference` mentioning `ContextCompat.RECEIVER_NOT_EXPORTED` | `androidx.core` is older than 1.9. Tell me; do not change versions yourself. |
| Status says `wake lock: FAILED (...)` | Check the manifest has the `WAKE_LOCK` line, then rebuild. |
| App crashes on Start | Reconnect the cable, View → Tool Windows → **Logcat**, reproduce, copy red lines with `FleetPoC` or `AndroidRuntime`. |
| `light=n/a` on every tick | Light Doze not readable by name on this build. Note it; the bug report will carry the Doze history. |
| Start button says "already running" | Tap **Stop service** first. |
| Bug report option missing | Developer options must be on (it is). On Samsung it is under Developer options → **Take bug report**. |

## 10. Evidence to send back

1. Exported log, Run 1 (no wake lock).
2. Exported log, Run 2 (wake lock).
3. `bugreport-power-sections.txt` from right after Run 1.
4. Filled `phase2-diag-results.md` (times of touches, Wi-Fi state, battery %).

## 11. Must be completed before anything else

Both runs and the evidence above. I will not suggest a design change or move to Phase 3 until I have analysed them and you have given your Phase 2 verdict.

---

# STOP

Reply with this block plus the evidence:

```
Phase: Part 1 – Phase 2 diagnostic (2.1-diag)
Result: COMPLETED / INVALID RUN / BUILD PROBLEM
Phone used: Phone A (S921E, Android 16)
What I did: (short)
What happened: (short; times of any touch; Wi-Fi on/off; battery % start/end)
Problems / surprises:
Evidence attached: (log file names, bugreport-power-sections.txt)
```
