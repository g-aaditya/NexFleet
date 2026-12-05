# Part 1 — Phases 4 + 5 (merged package): outgoing call with automatic hang-up, then auto-answer (build 4.0-phase45)

**Status: PREPARED FOR YOUR REVIEW. NOT AUTHORISED. NOTHING HERE HAS BEEN RUN ON A PHONE.**
Everything below is THEORETICAL or UNVERIFIED until you test it and report. Phase 4 starts only when you say so. Phase 5 starts only after Phase 4 has your verdict **and** you authorise Phase 5 separately.

Phase 3 is closed as PASS with limitations (2026-10-29). Phase 2 stays PARTIAL. This package changes neither.

> **Honest warning — what "checked" means here.** I have no Android SDK, so this code has not been built. I did two checks: (1) I compiled the new Kotlin files with the Kotlin compiler against the real Android 14 (API 34) framework classes, using small stand-ins for the AndroidX libraries — **0 errors**; (2) I ran the analysis script on invented data. That is **not** a build: it does not test your Gradle setup, your AndroidX versions, the manifest, or API 37. A red error in Android Studio is still possible. If one appears, copy the exact text to me; do not guess a fix.

> **No Git in this package.** Nothing here asks you to run a Git command, switch branch or tag. Where the Phase 3 guide said "commit", this guide says "make a backup copy of three files" instead (step A1).

---

## 1. Objective

**Phase 4 (OQ-1, part of OQ-12).** Prove that Phone A can place a call to Phone B from an exact alarm — with the screen off or locked and the app swiped out of Recents — and end it by itself after a set time; that the allow-list refuses any number except the peer; and which SIM is used on a dual-SIM phone.

**Phase 5 (OQ-2, OQ-3, OQ-13).** Prove that Phone B answers an **expected** call by itself and ignores unexpected ones; whether B can see who is calling; what happens on a busy line and when both phones dial each other at once.

## 2. How the merge keeps "one phase at a time"

| | |
|---|---|
| **One build, two sets of tests** | Building and installing twice would cost a day. The Phase 5 code is in the build but **inert**: with no "expected-call window" open it answers nothing, and every ring on Phone B is logged as `ignore_outside_window`. That log line is itself evidence that auto-answer was off during Phase 4. |
| **Phase 4 tests: Parts A–C** | Run these first. They end with a **STOP**. |
| **Phase 5 tests: Part D** | **Locked.** Do not start until you have sent me a Phase 4 verdict and I have your explicit "Start Phase 5". The Phase 5 buttons also ask you to type `PHASE5` in a box — a speed bump against a slip of the finger, **not** a security lock. |
| **Verdicts** | Phase 4 and Phase 5 each get their own PASS / FAIL / PARTIAL / NEEDS CHANGE line. Every original pass criterion is kept (section 12). |

## 3. What changes

| | |
|---|---|
| **Unchanged** | Every Phase 1–3 file: `ReadinessChecker.kt`, `SettingsLinks.kt`, `LogStore.kt`, `DeviceInfo.kt`, `FleetService.kt`, `AlarmStore.kt`, `AlarmScheduler.kt`, `AlarmReceiver.kt`, `KeepAwakeService.kt`, `WatchdogWorker.kt`. Your `phase3-results.csv` and log stay in the app. |
| **Replaced (3 small edits)** | `MainActivity.kt`: the title, the description line, and one new button **"Open Phase 4+5 call tests"**. Nothing else (a diff is in step A3, so you can make the three edits by hand instead of replacing the file). |
| **New (11 files)** | `CallStore.kt`, `AllowList.kt`, `CallPlacer.kt`, `CallAlarmReceiver.kt`, `CallWatcher.kt`, `CallWatchService.kt`, `CallPlaceService.kt`, `CallActivity.kt`, `AutoAnswer.kt`, `ExpectedCalls.kt`, `CallTestActivity.kt`. |
| **Manifest** | 2 permissions (`USE_FULL_SCREEN_INTENT`, `READ_CALL_LOG`), 1 receiver, 2 services, 2 activities. **Do not touch the exact-alarm line** (build 6 = `USE_EXACT_ALARM` only; Route B stays). |
| **Gradle** | `versionCode = 7`, `versionName = "4.0-phase45"`. No new dependency. |
| **Results file** | `phase45-results.csv` inside the app (one file for both phases, a `test` column tells them apart), exported to Downloads as `fleetpoc-phase45-<MODEL>-<time>.csv`. Phone numbers are written only as `...1234` (last four digits). |

## 4. Things I found while preparing this (before any test)

| # | Finding | Tag |
|---|---|---|
| D1 | **Phone A very probably cannot see the moment B answers.** A normal (non-default-dialer) app can read RINGING / OFFHOOK / IDLE. On the *calling* phone OFFHOOK starts when the call is *dialing*, not when it is answered. Seeing "answered" needs the default-dialer role or a privileged permission. **Consequence:** the call length is measured from the **dial request** to IDLE (definition below). B's own log (RINGING → OFFHOOK) is where "answered" comes from. The logs will show whether I am wrong (AudioManager mode is logged at every change as a free clue). | [Likely] |
| D2 | **The plan's "connect timeout 45 s" cannot be implemented as written** without D1's missing information (the app cannot tell "unanswered" from "answered a moment ago"). Step 5 of the plan ("peer does not answer: confirm the 45 s timeout ends the call and logs 'no answer'") is run as: call length 45 s, B left ringing, and "no answer" is read from **B's** log (RINGING → IDLE, never OFFHOOK). Your decision on what to do in Part 2 comes after the evidence. | [Likely] |
| D3 | **Phase 4 step 6 ("peer busy") needs a third phone or any number B can call for a minute**, but the plan lists the third phone only for Phase 5. If you have none ready, step 6 is recorded NOT TESTED; it is not in the Phase 4 pass criterion. | [Certain] (plan text) |
| D4 | **"T1 ≥ 9 of 10" is ambiguous** ("10 times. Screen on, then screen off, then locked"). I run **10 calls in each of the three states** and judge each state ≥ 9 of 10. That is the stricter reading (30 calls). If you want the lighter one (10 calls in total), say so before Phase 5. | Interpretation |
| D5 | **Samsung / Android 16-17 may block a call placed from the background.** I do not know. That is exactly what P4-S4 measures. The three variants of plan step 9 are built in and used only if P4-S4 fails. | [Guessing] |
| D6 | **Phone A is now on Android 17** (changed between Oct 27 00:46 and 13:37). Phase 4 results from A are Android 17 results. Write the Android version on the sheet, and check it again before Phase 5: it can change again. | [Certain] |
| D7 | **Call volume.** About 25 calls in Phase 4 and about 65 in Phase 5, all between your own two SIMs (+ a few from a third phone). OD-9 (carrier terms for automated own-SIM calls) is still open and OQ-11 asks whether carriers flag repeated short calls. Check your minutes before you start (section 5). | [Certain] |
| D8 | **The call watcher holds no standing wake lock** (Phase 3 decision: alarm-wake only). It uses one 10-second lock around Phone B's 3-second answer timer, logged as `decision10s`. Whether the watcher survives "swipe from Recents" on Samsung is not known: if it does not, STATE rows are missing — that is a result, and B's log plus both call histories still show what happened. | [Guessing] |
| D9 | **Hang-up timing rests on exact alarms**, which Phase 3 measured as accurate (worst 2.0 s on build 5, 0.080 s on build 6). The hang-up is an alarm armed *before* the call is placed, so it exists even if the app process dies. | [Likely] |
| D10 | **Side observation, free of charge:** every row also records `plugged` (from the battery broadcast) next to the old `charging` flag. This is the Part 2 fix hypothesis CF-1; the analysis prints how often they agree. It is not a test criterion and proves nothing by itself. | Hypothesis |

## 5. Prerequisites (tick before Part B)

- [ ] Phase 3 PASS with limitations (done 2026-10-29). Nothing from Phase 3 needs repeating.
- [ ] **Both phones: Readiness Green 7 of 7** (do not clear data, do not uninstall).
- [ ] **Do not uninstall** FleetPoC on either phone for this package. (A reinstall can restore old app data — Phase 3 audit 10.6 — and would confuse the logs.)
- [ ] Each SIM has voice minutes/balance for about 25 short calls (Phase 4) and about 65 (Phase 5). Write the balance or plan on the sheet.
- [ ] You know each phone's own number. Phone A's number is also the "wrong number" used in the allow-list test (a call to yourself is harmless).
- [ ] **Phone A: screen lock set (PIN)** for the "locked" tests (a temporary PIN is fine; remove it at the end of Phase 5 if you wish — write down that you did).
- [ ] Wall chargers for both phones. Both phones ≥ 50 % battery at the start of each test.
- [ ] Phone B: **ringer volume up, Do Not Disturb OFF** (DND is tested on purpose in T7), stock Phone app as the default dialer.
- [ ] Dual SIM: set the preferred SIM for calls on both phones (Samsung: Settings → Connections → SIM manager → Calls; menu names differ — write the real path on the sheet).
- [ ] A third phone or number: needed for P4-S6 (a busy B) and, later, for Phase 5 T3/T4. Not mandatory today.
- [ ] A stopwatch (the phone clock is fine).
- [ ] Wi-Fi as you had it in Phase 3 (write on/off). Calls use the cellular network either way.

## 6. Files

All in `fleetpoc-phase45/` next to this guide.

| File | Action | Where |
|---|---|---|
| `MainActivity.kt` | **Replace the whole file** (3 small edits; diff in A3) | `app/src/main/java/com/fleetpoc/test/` |
| `CallStore.kt`, `AllowList.kt`, `CallPlacer.kt`, `CallAlarmReceiver.kt`, `CallWatcher.kt`, `CallWatchService.kt`, `CallPlaceService.kt`, `CallActivity.kt`, `AutoAnswer.kt`, `ExpectedCalls.kt`, `CallTestActivity.kt` | **New files** | same folder |
| `AndroidManifest-additions.xml` | Add BLOCK 1 and BLOCK 2 | `app/src/main/AndroidManifest.xml` |
| `app/build.gradle.kts` | `versionCode = 7`, `versionName = "4.0-phase45"` | `app/` |
| `analyze_phase45.py` | Keep on the laptop | anywhere |
| `test_synthetic_phase45_A.csv`, `_B.csv` | **Invented data** used only to test the script. Never send them as results. | anywhere |
| `phase45-results.md` | Your answer sheet | anywhere |

---

# PHASE 4

## Part A — Laptop

**A1. Backup (instead of Git).** Copy these three files somewhere safe, with today's date in the folder name: `MainActivity.kt`, `AndroidManifest.xml`, `app/build.gradle.kts`. If anything goes wrong, you can put them back.

**A2. New files.** In `app/src/main/java/com/fleetpoc/test/`: create the 11 new files (right-click the folder → New → Kotlin Class/File → the name without `.kt`) and paste my contents. Each file starts with `package com.fleetpoc.test` — make sure that line appears once per file.

**A3. MainActivity.** Select all in `MainActivity.kt`, delete, paste my `MainActivity.kt`. *(If you changed `MainActivity.kt` yourself since Phase 3, tell me first. The whole difference is these four spots, and you can edit them by hand instead:)*
1. add `import android.content.Intent` anywhere in the import block;
2. title text `FleetPoC - Phase 3 (3.0-phase3)` → `FleetPoC - Phase 4+5 (4.0-phase45)`;
3. the line under it (`Test app: exact alarms, keep-awake tests ...`) → any text you like;
4. directly below that `TextView`, add: `root.addView(button("Open Phase 4+5 call tests") { startActivity(Intent(this, CallTestActivity::class.java)) })`

**A4. Manifest.** Open `AndroidManifest-additions.xml`. Add **BLOCK 1** above `<application`. Add **BLOCK 2** below the `KeepAwakeService` entry, inside `<application>`. Check that the Phase 2 permissions (`CALL_PHONE`, `ANSWER_PHONE_CALLS`, `READ_PHONE_STATE`, `POST_NOTIFICATIONS`, `SYSTEM_ALERT_WINDOW`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`) are still there. **Do not touch the `USE_EXACT_ALARM` line.**

**A5. Gradle.** `versionCode = 7`, `versionName = "4.0-phase45"`. Sync Now. No new dependency line.

**A6. Build.** Build → Generate App Bundles or APKs → Generate APKs. Any red error: copy the exact text to me.

**A7. Install over the top** on Phone A, then Phone B (same method as before). **Do not uninstall.** Open the app on each phone and check:
- the title says `FleetPoC - Phase 4+5 (4.0-phase45)`; Device information shows `4.0-phase45 (code 7)`;
- Readiness **Green: 7 of 7**;
- the new button **Open Phase 4+5 call tests** is at the top.
Write the Android version of each phone (Device information) on the sheet.

## Part B — Setup on both phones (about 15 minutes)

On each phone: **Open Phase 4+5 call tests**.
1. **Status block** (top): `Phone-call permissions: GREEN`, `Exact alarms: ALLOWED`. If not, go back and use Fix on the main screen.
2. **Peer number.** Phone A: type Phone B's number → **Save peer number**. Phone B: type Phone A's number → **Save peer number**. Toast: `Peer saved: ...1234`. (Only the last four digits are ever shown or logged.)
3. **Call watcher.** Tap **Start call watcher** on **both** phones. Status shows `Call watcher: RUNNING since hh:mm:ss`, and a notification "FleetPoC call watcher running" appears. If it says `not running (last error ...)`, copy that text to me.
4. **SIM list.** Open the SIM drop-down on each phone and copy the entries to the sheet (for example `0: default SIM`, `1: phone account "..."`). One entry only = one call-capable account.
5. **Test id.** Before every test, type its id in the **Test id** box and tap **Set test id**. The id is written on every CSV row, on both phones. Use the ids in section 8.
6. Leave the phones as they are. If the app is closed, the watcher keeps running (it is a foreground service); the status line tells you.

## Part C — Phase 4 tests

Order: S2 → S3 → S4 → S5 → S6 → S7 → S8 → (S9 only if S4 failed) → S10. One test at a time. Between tests tap **Cancel all pending call alarms** on Phone A and check Phone B is idle (not on a call).

Test ids are `P4-S<plan step>`.

### P4-S2 — Call now, ends by itself (plan step 2) — about 10 minutes
1. Phone A: test id `P4-S2`. Fields: Number to call **empty** (= peer), SIM `0`, Method `direct_telecom`, Call length `30`.
2. Phone B: idle, screen on, a person ready to answer.
3. Phone A: tap **Call now**. Start the stopwatch at the tap.
4. B rings. **Answer on B.** Do not touch A.
5. Expect: the call ends by itself about 30 s after the tap. Write the stopwatch time at which A's call ended.
6. Screenshots of both phones' call history (Phone app → Recents).

### P4-S3 — Alarm → call, screen on, app open, 10 times (plan step 3) — about 22 minutes
1. Phone A: plugged in, screen timeout 10 minutes (Settings → Display), app open on the call test screen. Test id `P4-S3`.
2. Fields: Number of calls `10`, First call in `60`, Seconds between calls `120`, Call length `30`, clock time **empty**, Method `direct_telecom`, SIM `0`.
3. Tap **Schedule call batch**. Toast: `Call batch Cn [P4-S3]: 10 calls ...`. Keep the app in the foreground; do not touch A.
4. Phone B: answer calls **when you can**. A call nobody answers still counts for the criterion (A ends it by itself); write how many you answered.
5. When the last call has ended + 2 minutes: open the call test screen on A and read the **Results** box (counts). Tap **Cancel all pending call alarms**.

### P4-S4 — Alarm → call, screen off and locked, app swiped from Recents, 10 times (plan step 4) — **the pass-criterion test** — about 24 minutes
1. Phone A: plugged in, screen lock (PIN) set. Test id `P4-S4`. **Call watcher RUNNING** (status line).
2. Same fields as S3. Tap **Schedule call batch** (toast as before).
3. Press Home → open Recents → **swipe FleetPoC away** → press the power button (screen off, phone locked). Write the time.
4. **Do not touch A** until the last call + 2 minutes (about 23 minutes). Write any touch.
5. Phone B: answer when you can (same rule as S3).
6. Wake A, open FleetPoC → Open Phase 4+5 call tests. Read the status: is the call watcher still RUNNING? (Write it down: it tells us whether swiping out of Recents stops the watcher.) Read the **Results** box. **Export call CSV** and **Export log**. Tap **Cancel all pending call alarms**.

### P4-S5 — Peer does not answer (plan step 5, see finding D2) — about 5 minutes
1. Phone A: test id `P4-S5`. Call length **45**. B: ringer on, **nobody answers**.
2. Phone A: **Call now**. Stopwatch at the tap.
3. Expect: B rings; A's call ends by itself at about 45 s. Write the time. B shows a missed call (and maybe a voicemail notification — write it down; a voicemail pick-up looks like "answered" to A).

### P4-S6 — Peer busy (plan step 6, finding D3) — about 10 minutes
1. Third phone (or B) makes B busy: the third phone calls B and **you answer on B by hand**. The call stays up.
2. Phone A: test id `P4-S6`, length 30, **Call now**.
3. Write exactly what each phone showed/played: A (busy tone? ringing? ended by itself?), B (call-waiting banner?). Then end the third-party call.
4. No third phone or number: write NOT TESTED on the sheet.

### P4-S7 — Allow-list (plan step 7) — about 10 minutes
Use **only** harmless numbers. **Never** test with an emergency number.
1. Phone A: test id `P4-S7`. In **Number to call** type **Phone A's own number** (not the peer) → **Call now**. Expect toast `REFUSED: number is not the peer number` and **no call**.
2. Same number → **Schedule call batch** (any count). Expect `REFUSED: ... Nothing was scheduled.`
3. Number to call `*#06#` → **Call now**. Expect `REFUSED: number contains characters that are not allowed`. (`*#06#` only shows a phone's serial number even if something went wrong.)
4. Clear **Number to call**. Optional false-refusal check: type the peer's number **written differently** (for example with `+91` and spaces, if your peer was saved as 10 digits) → **Call now**, length 20. Expect a normal call to B (let it ring; A ends it).
5. Export later with the other data. Expect REFUSED rows in the CSV for steps 1–3.

### P4-S8 — Dual SIM (plan step 8) — about 15 minutes
1. Single entry in the SIM drop-down: write "single call-capable account" and skip the rest.
2. Otherwise: for each SIM entry `1`, `2`: test id `P4-S8-sim1` / `P4-S8-sim2`, SIM = that entry, length 20, **Call now**.
3. Write which SIM A's call history shows for each call, and which number B shows as the caller. Write the preferred-SIM setting path you used (section 5).

### P4-S9 — Variants (plan step 9) — **only if P4-S4 had fewer than 9 of 10**
Repeat P4-S4 exactly, changing only **Method**, in this order, and stop at the first variant that reaches 9 of 10: `via_fgs` (test id `P4-S9-fgs`) → `via_fullscreen` (`P4-S9-full`) → `via_overlay` (`P4-S9-overlay`).
- `via_fullscreen` needs full-screen intents allowed (the status line shows `full-screen intent allowed: true`; if `false`, Settings → Apps → FleetPoC → "Use full screen intents"). It is only meaningful with the screen off/locked.
- `via_overlay` needs **Display over other apps** GREEN (Readiness row 7).
- If none reaches 9 of 10: stop and report. Do not try other things.

### P4-S10 — Export (plan step 10)
Both phones: **Export call CSV** and **Export log** (Downloads). Copy to the laptop. Screenshots of **both** phones' call history covering the tests. Fill `phase45-results.md` sections A–C.

## Analyse (laptop)

```
py analyze_phase45.py fleetpoc-phase45-SM-S921E-<time>.csv fleetpoc-phase45-SM-M135FU-<time>.csv --out report.md    (Windows)
python3 analyze_phase45.py A.csv B.csv --out report.md                                                          (Mac/Linux)
```
First file = Phone A, second = Phone B. It prints, per call: alarm drift, dial result, when OFFHOOK started, call length (dial → IDLE) against the set length, the hang-up timer's lateness, the phone's state 3 s after, and what B did at the same moment. **Send me the CSV files themselves; the script output is for you.** The script has only ever seen invented data (UNVERIFIED); if it errors, send me the message.

**Definitions used (also in the script):**
- **Call length** = seconds from the app's dial request to the phone going IDLE. Not "connected time" (finding D1).
- **Within ±5 s** = |call length − set length| ≤ 5 s.
- **Placed** = this phone saw OFFHOOK after the dial request, or B rang within 30 s of it.

## Phase 4 — pass and failure criteria (unchanged from the master plan)

- **Pass:** ≥ 9 of 10 background calls (screen off/locked, P4-S4) are placed **and** end automatically within ±5 s of the set length (ESTIMATE). The allow-list refusal works (P4-S7).
- **Failure:** background/locked calls fail on a phone and no variant fixes it.
- **Run invalid** (repeat it): the app was not build 4.0-phase45, the watcher was not running when it should have been, the phone was touched or rebooted during the batch, or B was on another call (except S6).
- Decision after the result (plan item 16): PASS → continue; FAIL on a brand → record it as unsupported or choose the working variant; if no variant works on any phone, **stop and redesign**. **Outgoing call method decided and recorded** (item 17).

## Phase 4 — evidence to send back

1. CSV and log exports from both phones.
2. Call-history screenshots from both phones.
3. `phase45-results.md` sections A–C (build check, setup, per-test notes, SIM list, Android versions, balances, anything you touched).
4. The result block, in the usual form:

```
Phase: Part 1 – Phase 4 (outgoing call + auto hang-up)
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: Phone A (S921E, Android ?) / Phone B (M135FU, Android 14)
What I did: (short)
What happened: (short; numbers; invalid runs; touches)
Problems / surprises:
Evidence attached: (file names)
```

# STOP — end of Phase 4

Do not start Part D. Send the evidence and the result block. I will answer with a recommendation and numbers; **you** give the verdict and, separately, the "Start Phase 5".

---

# PHASE 5 (locked until you authorise it)

Phase 5 prerequisites: Phase 4 **PASS** (master plan) and your explicit "Start Phase 5". Re-check each phone's Android version and the Readiness screen first.

## Part D — Phase 5 tests (Phone B auto-answers; Phone A calls)

**Common setup for every T-test (Phone B):**
1. Test id → **Set test id**.
2. Type `PHASE5` in the box. Window (minutes): see each test. Expected call length `30`. Policy `window_only` (until T3b says otherwise).
3. Tap **Open expected-call window**. Status shows `Auto-answer window: OPEN hh:mm:ss-hh:mm:ss, length 30s, policy window_only`. (If the watcher was not running it starts it; tap Open window again after 3 seconds.)
4. Window length for a batch from A = (first call in + (calls − 1) × interval + length) ÷ 60, rounded up, **+ 3 minutes**. For 10 calls at 120 s, first in 60, length 30: **25 minutes**. (The plan says "the next 5 minutes"; for batches the window must cover the batch or later calls are rightly ignored.)
5. **Open the window on B first, then start the batch on A.**

**What B does (design, UNVERIFIED):** a call rings → if B was **idle**, the window is **open**, and it is **still ringing after 3 s**, and the number rule passes → `acceptRingingCall()`. Every decision, answer or not, is a row (ANSWER or IGNORE) with the reason. When B answered, a safety alarm hangs up at **answer + expected length + 30 s**. A call you answered by hand is never touched.

### T1 — Inside the window, 10 calls in each state (plan step 2) — about 25 minutes per state
Phone A: Call length 30, count 10, first 60, interval 120, method that passed in Phase 4, test id as below, then **Schedule call batch**. Phone B plugged in, untouched, window 25 min.

| Test id | Phone B state during the batch |
|---|---|
| `P5-T1on` | Screen **on**, call test screen open |
| `P5-T1off` | Screen **off**, no PIN (turn the PIN off for this test, or set "lock after" to 5 minutes; write what you did) |
| `P5-T1lock` | Screen **off and locked** (PIN set; B's CSV `locked` column must say `true`) |

Pass: ≥ 9 of 10 answered **and connected** in each state.

### T2 — Outside the window (plan step 3) — about 25 minutes
Phone B: tap **Close window** (status: `no window set` or `window ... is over`). Screen off. Phone A: same batch, test id `P5-T2`. **Do not answer B by hand**, do not touch it. Pass: **10 of 10 ignored** (`ignore_outside_window`), and no call connected.

### T3 — Third phone, inside the window (plan step 4) — about 10 minutes
Phone B: window **10 minutes**, policy `window_only`, test id `P5-T3`. The **third phone** calls B by hand, **twice**, 3 minutes apart; end each call from the third phone about 35 s after B answers (or let B's safety timer end it at about 63 s — write which). Record: did B see a number (the `number_seen` and `number_src` columns)? Did it answer a caller that was not the peer? **If B answers the third phone, then "the window alone" does not protect against a wrong caller — that is the answer to OQ-3/OQ-5, not an error.**

### T3b — Optional: can the number be read with the Call-log permission? — about 15 minutes
Only if T3 showed the number was unreadable. Phone B: **Ask for Call-log permission** → Allow. If Android shows a "restricted setting" message or no dialog, **write down exactly what you see** (that is a finding). Then **Stop call watcher → Start call watcher**, policy `number_required`, window 10 minutes, test id `P5-T3b`. Phone A calls B **3 times** (expect: answered), the third phone calls B **3 times** (expect: ignored, `ignore_number_mismatch`). Afterwards you may leave the permission granted or revoke it in App info; write which.

### T4 — B already on a call (plan step 5) — about 10 minutes
Test id `P5-T4`, **two runs**. Window closed. The third phone calls B and **you answer on B by hand**; keep that call up. Now open the window on B (10 min). Phone A: **Call now**, length 30. Expect: B does **not** auto-answer (`ignore_busy_call_waiting`); write what B and A showed (call-waiting?). End the third-party call afterwards.

### T5 — A hangs up early (plan step 6) — about 15 minutes
Window 10 minutes on B, test id as below. Phone A: Call length **0** (no automatic hang-up).
- `P5-T5a` (**2 runs**): A **Call now**; B answers after about 3 s; about 10 s later tap **End current call now** on A. Expect: B goes to idle at once; its safety timer is cancelled (`safety_cancelled_call_ended`).
- `P5-T5b` (**3 runs**): A **Call now** and tap **End current call now** within about 1.5 s, before B's 3-second decision. Expect: B logs `ignore_no_longer_ringing` and answers nothing afterwards. (Timing is fiddly; a run where you were too slow is a T5a run, not a failure — note it.)

### T6 — A never hangs up (plan step 7) — about 20 minutes
Window 10 minutes, expected length 30 (so the safety timer is at 60 s after the answer), test id `P5-T6`. Phone A: Call length **0**. **5 runs** (B screen off three times, locked twice). A: **Call now**, then do not touch A. Expect: B answers after about 3 s and **hangs up by itself about 60 s later**; A's call then ends. **If B has not hung up 90 s after answering, end the call on A yourself and mark that run FAIL.** Pass: the safety timer works **every time**.

### T7 — Do Not Disturb on (plan step 8) — about 10 minutes
Phone B: Do Not Disturb ON (no exceptions). Window 10 minutes, screen off, test id `P5-T7`. Phone A: batch of **5** calls, interval 90 s, length 30. Write: did B answer? did it ring/vibrate? Turn DND off afterwards.

### T8 — Both dial each other at the same moment (plan step 9) — about 15 minutes
Test id `P5-T8`, **3 runs**. Both phones: Number of calls `1`, Call length `30`, **First call at clock time** = the same `HH:mm:ss` about 2 minutes ahead (use a time you both read from a network-synced clock). Phone B: window open 10 minutes. Schedule on both. Write what each phone showed and played, and who ended what. Whatever happens is the result.

### Export (plan step 10)
Both phones: **Export call CSV** and **Export log**. Call-history screenshots. Fill `phase45-results.md` section D.

## Phase 5 — pass and failure criteria (unchanged from the master plan)

- **Pass:** T1 ≥ 9 of 10 (each state, see D4); T2 ignored 10 of 10; T6 works every time; the caller-number question is answered either way (OQ-3 resolved).
- **Failure:** auto-answer does not work on a brand; unexpected calls are answered and no rule can prevent it.
- **Decision (plan item 16):** if the number is unreadable, decide *window-only auto-answer (accept the small risk)* or *add a permission or alternative method*. I will list the options with evidence; **you** decide and it goes in the Decision Log. (An alternative method I know of but have **not** built: a call-screening role, which can show the number without the Call-log permission. It needs its own phase of work.)
- **Run invalid:** build not 4.0-phase45, watcher not running, the window not covering the batch, or B touched.
- Item 17: **Auto-answer rules decided.**

## Phase 5 — evidence to send back

CSV and log from both phones, call-history screenshots, section D of the sheet (T1–T8 table; the statement on whether the caller number was readable, with what permission), and the result block with `Phase: Part 1 – Phase 5 (auto-answer + ignoring unexpected calls)`.

# STOP — end of Phase 5

Do not start Phase 6.

---

## 7. Call budget (so the plan's numbers meet your minutes)

| Test | Calls | Typical length | | Test | Calls | Typical length |
|---|---:|---|---|---|---:|---|
| P4-S2 | 1 | 30 s | | P5-T1 (3 states) | 30 | 30 s |
| P4-S3 | 10 | 30 s | | P5-T2 | 10 | 30 s (unanswered) |
| P4-S4 | 10 | 30 s | | P5-T3 / T3b | 2 + 6 | 35–63 s |
| P4-S5 | 1 | 45 s | | P5-T4 | 2 (+2 from third phone) | 30 s |
| P4-S6 | 1 (+1 third phone) | 30 s | | P5-T5 | 5 | 10 s or 1 s |
| P4-S7 | 0–1 | 20 s | | P5-T6 | 5 | about 63 s |
| P4-S8 | 0–2 | 20 s | | P5-T7 | 5 | 30 s |
| | | | | P5-T8 | 3 × 2 | 30 s |
| **Phase 4 total** | **about 25–28** | **about 12 min** | | **Phase 5 total** | **about 70** | **about 40 min** |

All of it between your own two SIMs (and a third phone). The repeat counts for T3 to T8 are my choices (the plan gives none except "10", "10 of 10" and "every time"): see section 9.

## 8. Test ids at a glance

Phase 4: `P4-S2`, `P4-S3`, `P4-S4`, `P4-S5`, `P4-S6`, `P4-S7`, `P4-S8-sim1`, `P4-S8-sim2`, `P4-S9-fgs`, `P4-S9-full`, `P4-S9-overlay`.
Phase 5: `P5-T1on`, `P5-T1off`, `P5-T1lock`, `P5-T2`, `P5-T3`, `P5-T3b`, `P5-T4`, `P5-T5a`, `P5-T5b`, `P5-T6`, `P5-T7`, `P5-T8`.

## 9. What I had to interpret (please confirm or correct at review)

None of these changes a pass number. Each one is a place where the plan was silent or ambiguous. If you approve the package as written, these defaults stand.

| # | The plan says | What I did | Alternative | Impact of the alternative |
|---|---|---|---|---|
| I1 | "ends within ±5 s of the set length" | Length is measured from the dial request (finding D1) | From the answer | Impossible on Phone A without default-dialer role or privileged permission; B's log gives the connected time for information |
| I2 | "45 s connect timeout" | P4-S5 uses call length 45; "no answer" read from B's log (D2) | Build a real timeout | Needs answer detection (D1); decision belongs to Part 2 after the evidence |
| I3 | "T1: 10 times. Screen on, then off, then locked" | 10 calls in each of 3 states, each ≥ 9 of 10 (D4) | 10 calls in total | 10 calls instead of 30; weaker evidence for the locked state |
| I4 | T3, T4, T5, T7, T8 have no counts; T6 "every time" | T3: 2, T4: 2, T5a: 2, T5b: 3, T6: 5, T7: 5, T8: 3 | More / fewer | More calls and time / thinner evidence |
| I5 | "expect a call in the next 5 minutes" | 25-minute window for a 10-call batch, 5–10 for single calls | Re-open the window every 5 minutes | Needs someone at B during the batch |
| I6 | Files `phase4-results.csv` and `phase5-results.csv` | One file `phase45-results.csv` with a `test` column | Two files | The script would need changing; one file makes joining A and B simpler |
| I7 | Numbers in logs | Only `...1234` (last four digits) is written | Full numbers | Logs and screenshots would contain real numbers |
| I8 | Allow-list = "the peer" | Match on the last 10 digits; extra refusals: fewer than 8 digits, any `*` or `#` | Exact string match | More false refusals; Part 2 needs proper E.164 handling anyway |
| I9 | "locked" / "screen off" | Locked = keyguard locked (PIN set; CSV `locked=true`); off = screen off with no lock | Treat both as one | Fewer calls; the locked state is the risky one |
| I10 | Third phone listed only for Phase 5 | P4-S6 also needs a third phone or number (D3) | Skip S6 | Busy-line behaviour then rests on Phase 5 T4 alone |
| I11 | Phase 4 and 5 in separate builds | One build, Phase 5 code inert until a window is opened (section 2) | Two builds | One more install round (about a day) |

## 10. Proposed changes to acceptance criteria

**None applied.** I am proposing none now. After the evidence I may propose: (a) replacing the "connect timeout 45 s" parameter (it is not implementable without answer detection); (b) setting the Part 2 call length to desired talk time plus expected ring time. Both would be put to you with the evidence and their impact, and would change the master plan only after your decision.

## 11. Phase 3 limitations that touch these phases

Per your instruction, no Phase 3 test is repeated. A test is recommended only where a limitation blocks a later phase or is a material safety or reliability concern.

| Limitation | Touches Phase 4/5? | Recommendation |
|---|---|---|
| Force stop: cause not witnessed; alarms not re-armed | The scheduled-call batches are lost if the app is force-stopped. P4-S4 swipes from Recents, which is **not** a force stop | None. Do not force-stop during a batch (it would invalidate the run) |
| `charging` flag unreliable | Rows also record `plugged` | None (free side-observation, D10) |
| WorkManager watchdog late / not validated | **Not used** here. Hang-up uses exact alarms | None |
| Phone A Android 16 → 17 | Phase 4 results from A are Android 17 (D6) | Record the version on every sheet; no extra test |
| `USE_EXACT_ALARM` untested on API 31–32 | Both phones are API 34 / 37 | None |
| K1 n = 1, K2-U not run | Not touched | None |
| Restored app data after reinstall | A reinstall could mix old logs into this phase | Do not uninstall (section 5) |
| Phase 2 carry-overs (settings paths, Phone A stopwatch time) | Not touched. The settings paths for the preferred SIM and full-screen intents may be recorded as a by-product | None |
| Deep-Doze behaviour of alarms | Calls are 2 minutes apart, screen off, plugged in; Phase 3 saw on-time alarms in that situation | None. A call that fires late would show in the alarm-drift column |
| Git branch unchecked | No Git used here | None |

**Material concern (not a Phase 3 test):** D7/OD-9, the call volume against your plan's minutes and carrier terms. That one is yours to confirm.

## 12. Expected results (written **before** any run so I cannot bend them afterwards)

| Test | Expectation (THEORETICAL / ESTIMATE) | What would change my mind |
|---|---|---|
| P4-S2 | A places the call, B rings, A ends it about 30 s after the tap. [Likely] | No call placed → permission or default-dialer problem |
| P4-S3 | 10 of 10 placed and ended within ±5 s. [Likely] | Any failure with the screen on and app open would be a bug of mine |
| P4-S4 | ≥ 9 of 10 placed and ended within ±5 s. [Guessing] — Android restricts starting screens from the background; Samsung adds its own limits | Calls not placed → use the variants (S9) |
| Hang-up accuracy | Within ±2 s of the set length (Phase 3 alarm accuracy). [Likely] | `endCall` returning false or the call surviving |
| Seeing the answer on A | Not visible on A (finding D1). [Likely] | AudioManager mode or OFFHOOK timing that changes when B answers |
| P4-S5 | A's call ends at about 45 s; B's log shows RINGING → IDLE with no OFFHOOK. [Likely] | Voicemail pick-up making B's log silent |
| P4-S7 | All three refusals; no call placed. [Certain it is coded; UNVERIFIED on the phone] | Any dial after a REFUSED row |
| P4-S8 | The default (index 0) uses the preferred calling SIM; choosing an index uses that SIM. [Likely] | A call on the other SIM |
| Number readable without Call-log permission | No (Android 10+). [Likely] | A number in the `bc` rows |
| T1 | ≥ 9 of 10 per state on this Samsung. [Guessing] — locked-screen behaviour of `acceptRingingCall` on One UI is unknown | Answered but not connected, or only some states |
| T2 | 10 of 10 ignored. [Certain it is coded] | Any answer outside the window |
| T3 (window_only) | B answers the third phone. [Likely] — this is the risk the test exposes | B ignoring it without a number |
| T3b | Number readable with the permission and checked against the peer. [Likely], unless the sideloaded app is blocked from granting it [Guessing] | "Restricted setting" message |
| T4 | B ignores the second call (busy). [Likely] | B answering over a call |
| T6 | Safety hang-up at about 60 s after the answer, every time. [Likely] | A call lasting beyond 90 s |
| T8 | Unknown. [Guessing] | — |

## 13. Troubleshooting

| Problem | Try |
|---|---|
| Red error on build | Copy the exact text to me. Do not guess. |
| `Unresolved reference: CallTestActivity` in MainActivity | The new file is missing or in the wrong folder/package. |
| "NOT SCHEDULED: exact alarms are not allowed" | Readiness item 3 is RED. Tap Fix, enable Allow. |
| `Call watcher: not running (last error: READ_PHONE_STATE ...)` | Readiness item 1 is RED. Fix it on the main screen. |
| "CALL NOT PLACED: SecurityException" | `CALL_PHONE` is not granted. Readiness item 1. |
| Call screen shows but nothing dials | Write it down: this is a result for the variants (S9). |
| Batch says "seconds between calls must be at least the call length + 20" | Raise the interval or lower the length. |
| Window did not open: "save the peer number first" | Save the peer number on Phone B. |
| STATE rows missing for a batch | The watcher was not running (swiped away or killed). Note it; B's log and call histories still show what happened. |
| Phone rebooted during a run | Mark the run invalid and repeat it. |
| Export fails | Check storage; try again; report the log line. |
| Android updated itself | Write the new version on the sheet. Do not repeat earlier tests. |

## 14. Time (ESTIMATE, nothing measured)

Phase 4: install and setup about 1 hour; tests about 2.5 hours of hands-on time (S3 and S4 are about 22 minutes each, mostly waiting); reporting 30 minutes. Phase 5: about 4 hours across two sessions. This matches the schedule's 4 days for both phases **if** nothing needs a second round (the same assumption that failed in Phase 3).
