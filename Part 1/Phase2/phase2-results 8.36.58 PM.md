# Phase 2 results — evidence review

Part 1 – Phase 2: Phone preparation, permissions and readiness checks.
Reviewed: 2026-10-10 against `PHONE_FLEET_AUTOMATION_MASTER_PLAN.md` (Phase 2, items 9–13).
Scope of this file: results and evidence references only. No code changed. Phase 1 baseline untouched. Phase 3 not started.

**VERDICT: PARTIAL — accepted by Aadi on 2026-10-11. Phase 2 is closed as PARTIAL.**
Phone A's original heartbeat timing failure stays documented as FAILED in the original configuration (no wake lock). The wake-lock diagnostic does not retroactively pass it. The failure is carried into Phase 3.

Update 2026-10-11 (flip-back logs received): flip-back is now evidenced for all seven items on both phones (sections B, C, I). It does not change the verdict.

Tags used: **OBSERVED** = read directly from a log/screenshot. **REPORTED** = stated by Aadi, not independently visible in the evidence. **ESTIMATE** = unmeasured. **HYPOTHESIS** = inference, not proven. **NOT EVIDENCED** = nothing in the evidence either way (this is not a "NO").

---

## 0. Evidence inventory and corrections

| Ref | File | What it actually is |
|---|---|---|
| L-B1 | `727fe029…_20261009-173616__Phone_B_.txt` (re-sent as `Phone_B_fleetpoc-log-20261009-173616.txt`) | Phone B, build 2.0-phase2, 16:34:01 → 17:35:44, `charging=false` at start. Includes first-run readiness log. |
| L-B2 | `e69d4826…_20261010-000049__Phone_B_.txt` | Phone B rerun, 2.0-phase2, 23:00:04 → 00:00:14, `charging=true`. Not re-attached in the latest message; reviewed earlier. |
| L-A1 | `e6001609…_20261009-184414__Phone_A_.txt` | Phone A, **2.0-phase2 original test**, 17:43:02 → 18:44:10, `charging=false`. **Re-sent in the latest message labelled `Phone_A_wake-lock_diagnostic_log.txt` — the label is wrong.** It has no wake lock and no diagnostic fields. |
| L-A2 | `f3a1ecf8…_20261009-201056__Phone_A_.txt` | Phone A rerun, 2.0-phase2, 19:10:41 → 20:10:42, `charging=true`. Not re-attached in the latest message; reviewed earlier. |
| L-A3 | `373911a9…_20261010-032327.txt` | Phone A, **2.1-diag, wake lock OFF** (`wakelock=OFF`, `wl=none`), 02:38:39 → 03:23:18, `charging=true`. **Re-sent in the latest message labelled `Phone_A_original_no-wake-lock_log.txt` — the label is wrong.** It is the diagnostic control, not the original Phase 2 test. |
| L-A4 | `3ef45be5…_20261010-022148.txt` | Phone A, **2.1-diag, wake lock ON** (`wakelock=ON`, `wl=held`), 01:18:02 → 02:21:25. **This is the real wake-lock run. It was not re-attached in the latest message.** The file is cumulative: it also contains the earlier L-A2 session, so only the `pid=6979` segment is the wake-lock run. |
| L-FA | `34d69fd7…_Phone_A_flip-back_final.txt` | Phone A, **2.1-diag** build, cumulative app log 2026-10-10 04:05 → 2026-10-11 01:04. The flip-back session is 2026-10-10 23:10 → 2026-10-11 01:04. Ends with `ALL 7 ITEMS GREEN` at 01:04:01.465. |
| L-FB | `85a353e4…_Phone_B_flip-back_final.txt` | Phone B, **2.0-phase2** build, cumulative app log 2026-10-09 22:54 → 2026-10-11 12:17 (includes the L-B2 service run). The flip-back session is 2026-10-11 12:13 → 12:17. Ends with `ALL 7 ITEMS GREEN` at 12:17:42.395. |
| S-1 | `30261ff6-image.jpg` | Readiness (live), 7 of 7 GREEN, "Refresh readiness" visible. No phone identifier in the image. |
| S-2 | `7cc4a211-image.jpg` | Readiness, 7 of 7 GREEN, scrolled. No phone identifier in the image. |
| S-3 | `3db413e8-image.jpg` | Readiness, **Battery unrestricted [RED]**, `isIgnoringBatteryOptimizations=false`, Fix button; other six GREEN. Status bar 3:35, battery 100. No phone identifier, no date in the image. **Attribution: Phone A (REPORTED by Aadi, 2026-10-10 update).** |
| S-A | `Phone A(1).png` (named by Aadi) | Phone A, Samsung Galaxy S24, Android 16, all seven checks GREEN. **REPORTED: Aadi's identification. The file itself has not been received in this session, so its content is unverified by me.** |
| S-B | `Phone B(1).png` (named by Aadi) | Phone B, Samsung Galaxy M13, Android 14, all seven checks GREEN. **REPORTED, same caveat: file not received.** |

Screenshot mapping, status after the 2026-10-10 update:
- The two files Aadi named (`Phone A(1).png`, `Phone B(1).png`) are not among the files I hold. The only readiness-GREEN images I have are S-1 and S-2 (both `.jpg`). I cannot tell from the images which of S-1/S-2 is Phone A and which is Phone B, and they may or may not be the same pictures as S-A/S-B.
- So the Phone A / Phone B identification of the GREEN screens rests on Aadi's statement. It is not independently checked.
- Battery flip-back: RED state = S-3, attributed to Phone A (REPORTED). The restore to GREEN is **REPORTED as observed by Aadi; no dated screenshot of the restored state exists in the evidence I hold** (S-1/S-2 are undated and unattributed by me).

Statements in the review request checked against the logs:
- "PID 13207, 25 ticks, max ≈575.8 s, several gaps >120 s" → **OBSERVED, correct** (L-A1). Six gaps >120 s. Worst gap is actually **≥611 s**: the Stop tap (18:44:10.975) came 611.1 s after the last tick (18:33:59.857) with no tick in between.
- "Phone B ≈61 min, 56 ticks, max 98.2 s, none >120 s" → **OBSERVED, correct** (L-B1: 61.7 min, 56 ticks, 98.2 s). Caveat in section 4.
- "2.1-diag, wake lock disabled, ≈204/219/269/440 s, `wakelock=OFF`/`wl=none`" → **OBSERVED, correct** (L-A3).
- "wake-lock run ≈63.4 min, 64 ticks, ≈60 s gaps" → **OBSERVED, correct** (L-A4: 63.37 min, 64 ticks, gaps 60.0–60.1 s, `susp=0.0` on every tick).
- "On both phones, tapping Fix opened the relevant Android permission prompt or settings screen" → **OBSERVED for Phone B** (first run, six Fix taps, all logged with the page opened). **OBSERVED for Phone A from the flip-back log (L-FA)**: Fix opened the logged page for exact alarms, battery, usage access, overlay and background data, and showed the permission dialog for notifications and phone calls. Two qualifications: on a GREEN phone-call row the button opens no page (F-2), and the first-run Phone A logs alone (L-A1, L-A3) covered only 2 items because 4 were pre-granted.

---

## A. Phone references

| Field | Phone A | Phone B |
|---|---|---|
| Brand / model | samsung SM-S921E (Galaxy S24) | samsung SM-M135FU (Galaxy M13) |
| Android / API | 16 / 36 | 14 / 34 |
| Build display | BP4A.251205.006.S921EXXS3CZI1 | UP1A.231005.007.M135FUXXSEEZE2 |
| Security patch | 2026-09-05 | 2026-05-05 |
| Carrier / SIM | Jio (True5G in L-A1, 4G in L-A3); Default SIM state READY | JIO 4G; Default SIM state READY |
| App version | 2.0-phase2 (code 3); 2.1-diag (code 4) for diagnostics only | 2.0-phase2 (code 3) |
| Installed by (as logged) | "none (adb install or unknown)" | same |
| Phase 1 copy uninstalled first? | NOT EVIDENCED | NOT EVIDENCED |

## B. Readiness items — Phone A

Sources: first run L-A1 (17:41–17:42) and L-A3 (02:38); flip-back L-FA (2026-10-10 23:10 → 2026-10-11 01:04). All times are from the log.
"Live" = the app was open and logged `GREEN -> RED`. "Restart" = Android restarted the app process after the setting was switched off, so the RED state was logged as `first-seen -> RED` on the next open (see finding F-1 below).

| # | Item | Initial | Fix worked | Page the app opened (logged) | Flip to RED (OBSERVED) | Back to GREEN (OBSERVED) | Final |
|---|---|---|---|---|---|---|---|
| 1 | Phone-call permissions | RED | YES (dialog, 1.2 s) | none: runtime dialog | **YES, restart:** `first-seen -> RED` 00:10:02.025 | `RED -> GREEN` 00:10:05.980 after Fix | GREEN |
| 2 | Notifications | RED | YES (dialog, 0.8 s) | "App notification settings" 00:07:39.741 | **YES, restart:** `first-seen -> RED` 00:07:42.477 | `RED -> GREEN` 00:07:49.598 after Fix | GREEN |
| 3 | Exact alarms | GREEN (pre-granted) | YES in flip-back | "Alarms & reminders (this app)" 01:03:33.470 | **YES, restart:** `first-seen -> RED` 01:03:45.675 | `RED -> GREEN` 01:03:59.056 after Fix | GREEN |
| 4 | Battery unrestricted | GREEN (pre-granted) | YES in flip-back | "Battery optimization dialog (this app)" | **YES, live, twice:** 23:14:50.062 and 01:03:22.817 | `RED -> GREEN` 23:19:07.526 and 01:04:01.461 | GREEN |
| 5 | Background data | GREEN (never RED at first open) | YES in flip-back | "Unrestricted data usage (this app)" 23:47:20.051 | **YES, live:** 23:50:06.175 `restrictBackgroundStatus=3` ("background data BLOCKED") | `RED -> GREEN` 23:50:25.506 (`status=1`) | GREEN |
| 6 | Usage access | GREEN (pre-granted) | YES in flip-back | "Usage access (this app)" | **YES, live:** 23:33:05.451 `appOpMode=1` | `RED -> GREEN` 23:33:37.111 | GREEN |
| 7 | Display over other apps | GREEN (pre-granted) | YES in flip-back | "Display over other apps (this app)" | **YES, live:** 23:45:17.630 `canDrawOverlays=false` | `RED -> GREEN` 23:45:25.349 | GREEN |

- **All seven items: flip-back OBSERVED on Phone A**, and the session ends with `ALL 7 ITEMS GREEN` at 2026-10-11 01:04:01.465.
- Master-plan break test (Battery → Optimized → RED?): **YES, now in the log** (`GREEN -> RED` 23:14:50.062, then `RED -> GREEN` 23:19:07.526; repeated 01:03:22.817 → 01:04:01.461). This closes the earlier gap that no log line existed. S-3 (RED screenshot, attributed to Phone A) is consistent with it.
- "Allow restricted settings" needed? NOT EVIDENCED either way.
- Why 4 of 7 were pre-granted on every Phone A run: HYPOTHESIS — special grants (exact alarm, usage access, overlay, battery whitelist) survive "Clear data"; runtime permissions do not. The 2026-10-10 04:05 log (phone and notifications RED again, the other five GREEN) fits this. Not otherwise verified.
- The on-screen **menu paths** (Settings → …) you said you provided: **not received with the message** (see section K).

## C. Readiness items — Phone B

Sources: first run L-B1 (2026-10-09 16:29–16:30) for the initial grant; flip-back L-FB (2026-10-11 12:13 → 12:17).

| # | Item | Initial (first run) | Fix worked (first run) | Page the app opened (logged) | Flip to RED (OBSERVED) | Back to GREEN (OBSERVED) | Final |
|---|---|---|---|---|---|---|---|
| 1 | Phone-call permissions | RED | YES (dialog, 1.6 s) | none: runtime dialog | **YES, restart:** `first-seen -> RED` 12:14:43.772 | `RED -> GREEN` 12:15:07.210, **no Fix tap and no dialog logged**: re-granted in system settings, app noticed on return | GREEN |
| 2 | Notifications | RED | YES (dialog, 1.0 s) | "App notification settings" 12:15:12.031 | **YES, restart:** `first-seen -> RED` 12:15:24.129 | `RED -> GREEN` 12:15:31.300 after Fix | GREEN |
| 3 | Exact alarms | RED | YES (3.0 s) | "Alarms & reminders (this app)" | **YES, restart:** `first-seen -> RED` 12:16:04.506 | `RED -> GREEN` 12:16:14.414 after Fix | GREEN |
| 4 | Battery unrestricted | RED | YES (1.2 s) | "Battery optimization dialog (this app)" | **YES, live:** 12:15:57.757, then `first-seen -> RED` 12:16:04.528 after the restart | `RED -> GREEN` 12:16:17.206 | GREEN |
| 5 | Background data | GREEN (never RED at first open) | n/a | "Unrestricted data usage (this app)" | **YES, live:** 12:17:00.657 `restrictBackgroundStatus=3` | `RED -> GREEN` 12:17:14.426 (`status=1`) | GREEN |
| 6 | Usage access | RED | YES (2.3 s) | "Usage access (this app)" | **YES, live:** 12:17:22.344 `appOpMode=1` | `RED -> GREEN` 12:17:27.485 | GREEN |
| 7 | Display over other apps | RED | YES (4.6 s) | "Display over other apps (this app)" | **YES, live:** 12:17:36.185 `canDrawOverlays=false` | `RED -> GREEN` 12:17:42.389 | GREEN |

- **All seven items: flip-back OBSERVED on Phone B**, and the session ends with `ALL 7 ITEMS GREEN` at 2026-10-11 12:17:42.395. The whole flip-back session took about 4 minutes (12:13:39 → 12:17:42).
- Master-plan break test on Phone B (Battery → Optimized → RED?): **YES** (live `GREEN -> RED` 12:15:57.757, `RED -> GREEN` 12:16:17.206).
- "Allow restricted settings" needed? NOT EVIDENCED either way.
- Menu paths: the log records the Android page the app opened, **not** the on-screen Settings path. The paths you said you provided were **not received** (section K).
- Header difference: this export shows `Developer options OFF` and `USB debugging OFF` on Phone B. The 2026-10-09 export (L-B1) showed both ON. Cause unknown (OBSERVED difference only). It matters for Phase 3 only if `adb` is needed on Phone B.

## D. Setup time

| Field | Phone A | Phone B |
|---|---|---|
| Stopwatch (first Fix tap → 7 of 7) | **NOT MEASURED** | **NOT MEASURED** |
| Log-derived: first Fix tap → `ALL 7 ITEMS GREEN` | 17:41:57.691 → 17:42:00.271 = **2.6 s** (L-A1); 02:38:30.334 → 02:38:33.264 = 2.9 s (L-A3). **Not valid as a setup time: only 2 of 7 items needed action.** | 16:29:41.621 → 16:30:01.209 = **19.6 s** (OBSERVED, L-B1; all six non-trivial items acted on) |
| Log-derived: app opened → all GREEN | 6.3 s (L-A1) | 47.8 s (16:29:13.440 → 16:30:01.209); includes ≈28 s before the first Fix tap |
| Items that could not be granted | none | none |
| Manual brand steps (autostart, Never-auto-sleeping apps, lock in Recents, Allow restricted settings) | NOT PERFORMED / NOT RECORDED | NOT PERFORMED / NOT RECORDED |

- REPORTED estimate: 10–20 s per phone, unmeasured. **Phone B's log-derived Fix-to-green time (19.6 s) is consistent with the top of that estimate.** (An earlier comparison of the estimate with the 47.8 s open-to-green figure used the wrong start point; the plan's step 3 starts the clock at the Fix taps.)
- What the number covers: the seven auto-detectable items on Phone B only. It excludes brand-specific manual steps (none attempted) and any time spent before the first tap.
- Phone A has no valid setup time. The 10-minute ESTIMATE in the Decision Log is not replaced for Phone A.

## E. Foreground service, 1 hour, screen off, on charger

| Field | A: L-A1 (orig.) | A: L-A2 (rerun) | B: L-B1 (orig.) | B: L-B2 (rerun) |
|---|---|---|---|---|
| Started | 17:43:02 | 19:10:41 | 16:34:01 | 23:00:04 |
| `charging=true` at start? | **NO** | YES | **NO** | YES |
| Duration (start→Stop) | 61.1 min | 60.0 min | 61.7 min | 60.2 min |
| `SERVICE tick` lines | **25** | **21** | 56 | 59 |
| Largest `gap=` | **575.8 s** (≥611 s counting unticked tail) | **462.0 s** | 98.2 s | 86.0 s |
| Gaps >120 s | **6** (193.3, 209.7, 255.3, 575.8, 397.3, 345.5) | **9** (124.3–462.0) | 0 | 0 |
| Same `pid` on every line | YES (13207) | YES (17712) | YES (20524) | YES (12163) |
| Killed within the hour | NO | NO | NO | NO |
| Screen-on ticks (protocol: screen off) | 1, 10, 11, 20 | 1, 14 | 1, 22, 23 | 1, 2 |
| Notification visible after Start / after the hour | NOT EVIDENCED | NOT EVIDENCED | NOT EVIDENCED | NOT EVIDENCED |
| Status line after the hour | NOT EVIDENCED | NOT EVIDENCED | NOT EVIDENCED | NOT EVIDENCED |

Phone A diagnostics (not the original test):

| Field | L-A3: 2.1-diag, no wake lock | L-A4: 2.1-diag, wake lock ON |
|---|---|---|
| Duration | 44.7 min | 63.4 min |
| Ticks | 30 | 64 |
| Gaps >120 s | **4** (204.2, 219.3, 268.5, 439.6) | 0 (all 60.0–60.1 s) |
| `up=` on the stalled ticks | **60.0 s on all four** | 60.0–60.1 s every tick |
| `susp=` total | **891.6 s ≈ 33 % of the run** | 0.0 s |
| `wl=` | none | held on 64/64 ticks |
| Doze events / `idle` / `light` / `ps` / `bgr` | none / false / false / false / false | same |
| `bucket` | EXEMPTED | EXEMPTED |
| `chg` | true on every tick | **false through tick 16, true from tick 17, with no `power_connected` event logged** |
| Stop line | "wakelock was not held" | "wakelock was held" |

## F. Brand-specific restrictions seen

- Phone A: no brand-specific screen was recorded. The app's own battery row states "brand-specific layers are NOT visible here". Samsung "Never auto sleeping apps" / "Put unused apps to sleep" state: NOT EVIDENCED.
- Phone B: same. NOT EVIDENCED.

## G. Problems and surprises (OBSERVED)

1. Phone A: the 60-s Handler heartbeat stalls repeatedly without the wake lock, while the process stays alive (same PID in every run). Reproduced in three separate no-wake-lock runs (L-A1, L-A2, L-A3), two of them on the charger.
2. Phone A: in the three stalled runs, the 2.1-diag fields show `up` frozen at 60.0 s while `gap` was 204–440 s (L-A3).
3. Phone B: ticks run late by 1–38 s for stretches (L-B1 ticks 5–28; L-B2 ten ticks of 65–86 s). Inside the 120 s limit, but not the clean 60 s that Phone B's later ticks show.
4. L-A4 (wake-lock run): `chg=false` at start, becoming `true` at tick 17 with no power event. Protocol said on charger. Cause unknown (HYPOTHESIS: a Samsung charging-pause or a late cable connect; unverified).
5. Protocol deviations: L-A1 and L-B1 started with `charging=false`; several runs have screen-on ticks.
6. Evidence-handling: two Phone A files were mislabelled in the latest submission (section 0). Screenshot identification was supplied afterwards by Aadi; the named PNG files were not received.

Flip-back findings (2026-10-11, OBSERVED unless marked):
- **F-1: switching off a runtime permission or exact alarms restarts the app.** Each such toggle is followed within seconds by a new `App opened` line, so the RED state appears as `first-seen -> RED`, not as a live `GREEN -> RED`. Phone A: 00:07:42 (notifications), 00:10:02 (phone calls), 01:03:45 (exact alarms). Phone B: 12:14:43, 12:15:24, 12:16:04. That Android kills the app on such a revocation is the standard behaviour [Likely], not proven by these logs. Part 2 consequence: a running agent dies when one of these is revoked, so readiness must be re-checked on every start (the Phase 2 code does this).
- **F-2: the "Open settings page" button on a GREEN phone-call row opens no settings page.** In the Phase 2 code (`onFix`) it launches the permission request, which returns "granted" at once. Phone A: 18 such taps between 00:08:46 and 00:08:55, each logged as `phone permission dialog result: ...true` within about 10 ms. Phone B: 12:13:45.107 → 12:13:45.174 (67 ms). The revoke therefore had to be done in system settings by hand. Part 2: a GREEN phone row should link to the App info page. Not fixed in Phase 2 (no code changes).
- **F-3: bursts of rapid Fix taps** on Phone A (battery: bursts of 7, 10, 7 and 4 taps at 23:10:13–23:11:46; phone calls: 12 and 5 taps at 00:08:51–00:08:55), each 0.2 s apart. Cause unknown; likely repeated taps on a button that gave no visible response (HYPOTHESIS, [Guessing]). No crash or wrong state resulted.
- **F-4: background-data RED = `restrictBackgroundStatus=3` on both phones**, produced by turning off the app's "Unrestricted data usage" page. Status 2 (Data Saver on, app allowed) was never observed, so the code's mapping of status 2 to GREEN is untested.
- **F-5: builds differ between the phones.** Phone A flip-back ran on 2.1-diag, Phone B on 2.0-phase2. The readiness code is identical: the only differences between the two `MainActivity.kt` files are the title and the service buttons (diffed in this session).

## H. Evidence checklist (master plan)

- [x] Screenshot of the green Readiness screen, Phone A — identified by Aadi as `Phone A(1).png` (REPORTED; file not received by me). The end state is independently shown in the log: `ALL 7 ITEMS GREEN` at 2026-10-11 01:04:01.465 (L-FA). The screenshot is not needed for the verdict.
- [x] Screenshot of the green Readiness screen, Phone B — identified by Aadi as `Phone B(1).png` (REPORTED; file not received by me). End state in the log: `ALL 7 ITEMS GREEN` at 2026-10-11 12:17:42.395 (L-FB).
- [x] Exported log with service lines, Phone A (L-A1, L-A2, L-A3, L-A4)
- [x] Exported log with service lines, Phone B (L-B1, L-B2)
- [~] Setup time for each phone — Phone B log-derived only (19.6 s); Phone A not valid; no stopwatch on either
- [~] Exact menu paths and surprises for each phone — surprises recorded (section G); logged settings-page names recorded (sections B, C); **the on-screen menu paths you said you provided did not arrive with the message**

## I. Criterion-by-criterion result

| # | Original Phase 2 criterion | Result | Basis |
|---|---|---|---|
| 1 | All required items can be granted on both phones | **MET (end state)** | 7 of 7 GREEN logged on both phones (L-B1 16:30:01; L-A1 17:42:00; L-A3 02:38:33). Updated 2026-10-11: on Phone A the four items that were pre-granted on the first run (exact alarms, battery, usage access, overlay) were switched off and granted again through Fix during flip-back (L-FA), so grantability on Android 16 is now evidenced for all seven. |
| 2 | Each state is detected correctly (flip it back and the app notices) | **MET (updated 2026-10-11, was PARTIAL)** | All 7 items on both phones were switched off and the app showed RED, then switched on again and showed GREEN (L-FA, L-FB; per-item timestamps in sections B and C). Caveat: for phone calls, notifications and exact alarms the RED was seen after Android restarted the app (finding F-1), not as a live transition. Status 2 of background data (Data Saver on, app allowed) was not exercised (F-4). |
| 3 | Service lines have no gap larger than 2 minutes | **Phone B: MET. Phone A: NOT MET.** | B: max 98.2 s and 86.0 s. A without wake lock: 575.8 s, 462.0 s, 439.6 s in three runs. A with wake lock: met, but that is a different configuration and does not retroactively pass the original test. |
| 4 | Setup time is recorded | **PARTIAL** | Phone B 19.6 s log-derived. Phone A no valid measurement. No stopwatch value for either. |

| Original failure criterion | Triggered? |
|---|---|
| A required permission cannot be granted on a phone | NO |
| The app cannot detect a setting's state | NO (all seven states detected in both directions on both phones; brand-specific layers such as autostart and "Never auto sleeping apps" remain undetectable by design, and were not tested) |
| The service is killed within the hour | NO (same PID in every run). The service was alive but late/stalled on Phone A, which is a pass-criterion miss, not this failure criterion. |

## J. Heartbeat: observation vs hypothesis

OBSERVED
- Phone A, no wake lock: the service process survives, the timer does not fire on time. Gaps up to 575.8 s. 3 of 3 runs.
- Phone A, 2.1-diag: during the four stalled ticks the uptime clock advanced 60.0 s while the wall clock advanced 204–440 s.
- Phone A, wake lock held: 64 of 64 ticks on time, `susp=0`.
- Phone B, no wake lock: no gap over 98.2 s in two runs.

HYPOTHESIS (not proven)
- [Likely] The stalls on Phone A are whole-device CPU suspend while no wake lock is held. Supported by the frozen `up` clock; a frozen-process explanation with an awake CPU would not freeze `up`.
- [Likely] The wake lock prevents the stalls. Supported by one run (L-A4). One run each, different time of night, so not a controlled repeat.
- [Guessing] Why Phone B rarely suspends for long (other background wake-ups).
- Not known: what puts Phone A to sleep 5–17 minutes after screen-off, what wakes it, whether the wake lock releases correctly on Stop (the "was held" log line is not proof of release), and what the lock costs in battery.
- The 2.0 runs (L-A1, L-A2) have no `up`/`susp` fields. That they stalled for the same reason is inferred from L-A3, not measured.

## K. Missing evidence that is genuinely necessary

Closed by the 2026-10-11 logs: screenshot attribution (end states are now in the logs), the missing `GREEN -> RED` log lines, and flip-back coverage for the six other items on both phones.

Still missing, exactly:
1. **The on-screen settings paths (Settings → … ) for the seven items on each phone.** You said you provided them; no path text or file arrived with the 2026-10-11 message. 14 short lines (item × phone) are all that is needed; the plan wants them recorded and Part 2's setup guide will use them.
2. **A stopwatch setup time for Phone A**, if a Phone A number is wanted. It is not needed to close Phase 2; "Phone A: not measured" is an acceptable record. It would need the special grants removed first (otherwise four items are pre-granted again).

Neither blocks Phase 3, and neither changes the verdict.

Not needed: more heartbeat diagnostics, the PNG files, or repeating any flip-back test.

## L. Result block

```
Phase: Part 1 – Phase 2
Result: PARTIAL
Phones used: Samsung SM-S921E (Android 16 / API 36); Samsung SM-M135FU (Android 14 / API 34)
What I did: readiness screens on both phones; 1-hour foreground-service runs (2.0-phase2) on both phones, repeated with charging on; 2.1-diag runs on Phone A with and without a wake lock; flip-back of all seven readiness items on both phones.
What happened: 7/7 GREEN on both, and all seven states detected in both directions on both phones. Phone B max gap 98.2 s / 86.0 s (pass). Phone A max gap 575.8 s / 462.0 s / 439.6 s without wake lock (fail), same PID throughout. With wake lock 64 ticks, 60.0-60.1 s. Setup time: B 19.6 s log-derived (first Fix tap to green); A not valid; no stopwatch.
Problems / surprises: Phone A heartbeat stalls with process alive; up clock frozen during stalls; revoking runtime permissions or exact alarms restarts the app (F-1); GREEN phone-call row's button opens no page (F-2); on-screen settings paths not received.
Evidence attached: L-A1..L-A4, L-B1, L-B2, L-FA, L-FB, S-1..S-3 (section 0); S-A / S-B identified by Aadi as Phone A(1).png / Phone B(1).png (files not received, not needed).
Verdict accepted by Aadi 2026-10-11: PARTIAL. Phase 2 closed. Phone A heartbeat failure carried into Phase 3.
```
