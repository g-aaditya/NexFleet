# Phone Fleet Automation — Master Development Plan

| | |
|---|---|
| Version | 1.0 (master plan) |
| Date | Wednesday, October 7, 2026 |
| Based on | `Phone_Fleet_Automation_Final_Plan.pdf` v1.0 (October 6, 2026) |
| Status | Part 1 Phase 1 = PASS (2026-10-08). Part 1 Phase 2 = **PARTIAL, closed and accepted by the user (2026-10-11); stays PARTIAL**. Part 1 Phase 3 = **PASS with limitations, declared by the user 2026-10-29** (see the Phase 3 result block). Day 30 re-baselined to about Nov 25 (R1, ESTIMATE, 2026-10-29). Phase 4+5 package prepared for review; **Phase 4 not started, not authorised.** |
| Next action | **Your review of `fleetpoc-phase45/PHASE45_GUIDE.md`.** Phase 4 starts only when you explicitly authorise it. Schedule: `PHONE_FLEET_30_DAY_SCHEDULE.md` (section 10). |

---

## Project Overview

**What we are building.** A system that lets an operator schedule calls between a fleet of Android phones and have each phone download test files to reach a daily mobile-data goal, with live status and daily reports on a laptop dashboard. Phones are rotated in batches of about two weeks.

**What this document changes.** The PDF describes the finished system. This plan splits the project in two so that the risky technical assumptions are proven on real phones **before** the full system is built:

| Part | Purpose | Output |
|---|---|---|
| **Part 1 — Testing / Proof of Concept** | Prove on real phones that scheduled calls, auto-answer, reboot survival and the data engine actually work. Smallest possible throwaway app. No dashboard, no accounts, no backend. | Evidence, a brand compatibility matrix, a Go / No-Go decision |
| **Part 2 — Final Application** | Build the production system from the PDF, adjusted by what Part 1 proved. | Android agent, Firebase backend, dashboard, reports, rollout |

### Working agreement (how we move)

1. **One phase at a time.** After every phase I **stop** and wait for you.
2. You test it yourself and reply with one of: **PASS / FAIL / PARTIAL / NEEDS CHANGE**, plus the evidence listed in that phase.
3. I never assume a phase passed. I do not start the next phase until you explicitly confirm.
4. Anything not tested on our own phones is marked **UNVERIFIED**. Android documentation saying something works is **theory**, not proof.
5. If a test fails or the architecture must change, I say so, explain why, and update this plan and the Decision Log. Failures are not hidden.
6. Every number from the PDF is labeled **ESTIMATE** until measured.
7. Execution order: Part 1 Phase 1 first. I do not touch Part 2 until Part 1 ends in a **GO**.

### Status words used everywhere

| Word | Meaning |
|---|---|
| **THEORETICAL** | Android docs or reasoning say it should work. Not tested by us. |
| **VERIFIED** | Passed on our own phone(s), with evidence recorded. State which phones. |
| **UNVERIFIED** | Not yet tested. Default for everything. |
| **ESTIMATE** | A number I proposed. Replace with a measured value. |

### How to report a phase result back to me

Copy this block, fill it in, and send it with the evidence listed in the phase:

```
Phase: Part 1 – Phase N
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: (brand, model, Android version for each)
What I did: (short)
What happened: (short, include numbers)
Problems / surprises:
Evidence attached: (screenshots, exported log file names)
```

### Safety and control rules (apply to both parts)

- Only phones that we own or are authorized to operate.
- **Calls only between fleet phones.** The app refuses to dial any number that is not an enrolled fleet phone. In Part 1 this is "the one peer number you typed in".
- Downloads come only from our own controlled files.
- **No faked activity, no fabricated reports.** Every call, download and usage figure is real and honestly logged as scheduled test activity.
- Carrier terms must be checked by the owner before large-scale use.

---

## Source of Truth

### Summary of the PDF (Final Plan v1.0)

The PDF describes an **automation** system (not screen mirroring or remote control):

- **Phone agent (Kotlin):** exact alarms start scheduled calls; auto-answers expected calls from fleet phones only; downloads random-byte test files in 50 MB chunks to reach a daily data goal; reports status every 5 minutes.
- **Firebase:** Auth, Firestore (schedules, status, logs), Cloud Functions (enrollment, offline checker, daily report, close batch, purge logs), FCM (nudges).
- **Cloudflare R2:** stores the large test files.
- **Dashboard (React on Firebase Hosting):** live status, per-phone schedule editor, fleet directory, batches, reports, alerts, audit log.
- **Batches:** a set of phones is enrolled, run for about two weeks, closed (final report, revoke, wipe), then replaced.
- **Rules:** one call at a time per phone; calls only to the fleet directory; daily data goal with hard cap; kill switch.

### Parameters from the PDF (all ESTIMATE until validated)

| Parameter | PDF value | Status | Validated in |
|---|---|---|---|
| Calls start within | 30 s of schedule | **ESTIMATE, PROVISIONAL acceptance parameter** (kept unchanged 2026-10-29; no call evidence exists yet; judged by the Phase 4, 6 and 7 call tests) | P1-3, P1-6, P1-7 |
| Call success target | ≥ 95 % | ESTIMATE | P1-6, P1-7 |
| Connect timeout | 45 s | ESTIMATE | P1-4 |
| Retries | up to 2, 2 min apart | ESTIMATE | P1-4 |
| Max call length (safety) | 30 min | ESTIMATE | P1-5 |
| Auto-answer delay | about 3 s | ESTIMATE | P1-5 |
| Auto-answer window | ±2 min of an expected call | ESTIMATE | P1-5 |
| Receiver hang-up safety | expected length + 30 s | ESTIMATE | P1-5 |
| Heartbeat | every 5 min | ESTIMATE | Part 2 |
| Offline threshold | 12 min without heartbeat | ESTIMATE | Part 2 |
| Watchdog | every 15 min | **ESTIMATE, NOT VALIDATED** (Phase 3, 2026-10-29: the WorkManager periodic job ran late, up to about 13 min on Phone A and about 30 min on Phone B beyond the 15-min interval, and its overdue-detection path was never exercised; the 15-min interval is not proven performance). Part 2 needs a more reliable missed-alarm detection and recovery design (see Part 2 carry-forward) | P1-3 |
| Download chunk | 50 MB | ESTIMATE | P1-8 |
| Daily goal / hard cap | 1,900 MB / 1,950 MB | ESTIMATE | P1-9, P1-10 |
| "2 GB" plan | = 2,048 MB | **Doubtful** (carrier may count 2,000 MB) | P1-9, P1-10 |
| Download window | 09:00–20:00 | ESTIMATE | P1-10 |
| Counter agreement | within 10 % | ESTIMATE | P1-9 |
| Clock drift alert | 60 s | ESTIMATE | P1-11 |
| Setup per phone | about 10 min | ESTIMATE | P1-2, P1-12 |
| Batch size / length | 10–30 phones, about 2 weeks | Owner input | Part 2 |
| Firebase cost, R2 free outgoing traffic | "a few dollars", "free" | ESTIMATE | Part 2 |

### Important assumptions

- All phones run a recent Android version with an active SIM (voice + mobile data). Exact versions are recorded in Phase 1.
- Each phone's own number is known and entered by a person.
- Phones are kept on chargers.
- Shop phones will **not** have Developer mode on. Test phones in Part 1 may (it makes debugging easier), but every key test is repeated with the sideload-only setup.

### Known uncertainties (open technical questions)

| ID | Open question | Resolved in |
|---|---|---|
| OQ-1 | Can a sideloaded background app place a call from an exact alarm with the screen off/locked, on each brand? | P1-4 |
| OQ-2 | Can it auto-answer (`acceptRingingCall`) reliably on each brand's dialer, including when locked? | P1-5 |
| OQ-3 | Can the caller's number be read without extra permissions? If not, is the time-window rule alone safe enough? | P1-5 |
| OQ-4 | How are exact alarms permitted for a sideloaded app on the latest Android (manual toggle vs auto-granted)? How do they behave in Doze, battery saver, force-stop? | P1-3, P1-7 |
| OQ-5 | After a reboot, do alarms and the service return without a manual step? Does a PIN/pattern lock block this? | P1-7 |
| OQ-6 | Do "restricted settings" or brand security layers block any permission we need? | P1-2 |
| OQ-7 | Can the app read the phone's own mobile-data counter (per SIM) without privileged access? | P1-9 |
| OQ-8 | How closely do app payload bytes, app wire bytes, device counter and carrier figure agree? Is the carrier's GB 1,000 or 1,024 MB? | P1-9 |
| OQ-9 | Are 1.9 / 1.95 GB safe margins? Where does the carrier's day start? What happens after the limit? | P1-10 |
| OQ-10 | Does the R2 public URL throttle? Is outgoing traffic really free at 40–60 GB/day? | P1-8, Part 2 |
| OQ-11 | Do carriers limit or flag repeated short own-SIM calls or heavy daily downloads? | P1-6, P1-10 |
| OQ-12 | Dual-SIM: which SIM places calls, receives calls, carries data? | P1-4, P1-12 |
| OQ-13 | What happens when a phone is busy (call waiting) or both phones dial each other at once? | P1-5, P1-6 |
| OQ-14 | Which foreground-service type can host an 11-hour download job on the latest Android without being time-limited? (Some types are limited per day on recent versions: LIKELY, verify.) | P1-10 |
| OQ-15 | Do downloads stay on cellular if Wi-Fi turns on? | P1-11 |
| OQ-16 | Real setup time per phone and per brand. | P1-2, P1-12 |

---

# PART 1 — TESTING / PROOF OF CONCEPT

## Testing Goals

Prove, on real phones and with evidence, each of these. Anything not proven stays UNVERIFIED.

1. We can build, install, update and remove a test app on our phones (both by cable and by sideloading an APK file).
2. We know exactly which permissions and settings are needed and how each is set on each brand.
3. Exact alarms fire reliably (screen off, locked, background, charging and not).
4. One phone can place a call by itself, and end it by itself.
5. Another phone can answer an **expected** call by itself and **ignore** an unexpected one.
6. Scheduled call cycles work end to end between two phones, in both directions.
7. All of it survives screen-off, lock, app swipe-away, battery saver and reboot, or we know precisely what breaks.
8. The data engine works: controlled files, 50 MB chunks, resume, integrity checks, over mobile data.
9. The counters are understood: payload, app wire bytes, Android's counter, carrier figure.
10. The 1.9 GB goal and 1.95 GB cap behave correctly, including with other apps using data.
11. We know what happens without data, without signal, and when Wi-Fi turns on.
12. We know how brands differ and which settings are mandatory.

**Hard scope limit.** The Part 1 app is one throwaway test app, **FleetPoC**. It has no accounts, no Firebase, no dashboard, no reports. State is stored on the phone. If a feature is not needed to prove one of the goals above, it is not built.

## Required Hardware

| Item | Minimum | Notes |
|---|---|---|
| Laptop (Windows or macOS) | 1 | Admin rights, 15 GB free disk |
| Android test phones | **2 (Phone A, Phone B)** | Each with its own **active SIM with voice + mobile data**. Same or different brands. Latest Android. |
| Third phone you own | 1 (temporary) | Only to prove unexpected calls are ignored (Phase 5). |
| USB **data** cable | 1 per phone type | Many cables are charge-only. |
| Chargers | 2+ | For charging-state tests. |
| Carrier balance/data pack | Enough for the tests | Check how to see usage (app, USSD code or SMS). |
| Wi-Fi at the laptop | 1 | Phones use **mobile data**, not Wi-Fi, for data tests. |
| More brands | Later (Phase 12) | Samsung, Xiaomi/Redmi/Poco, Oppo/Realme/OnePlus, Vivo/iQOO, Motorola, Pixel as available. |

Do **not** start with 20–30 phones.

## Required Software

| Software | Used for | Phase |
|---|---|---|
| Android Studio (latest stable, includes JDK, SDK, platform-tools/ADB) | Build and install FleetPoC | 1 |
| Android SDK Platform for the latest stable API | Build target | 1 |
| Git | Keep work in version control | 1 |
| Python 3 | Generate test files and manifest | 8 |
| Cloudflare account (R2) | Host test files (as in the PDF) | 8 |
| Spreadsheet app | Results tables | all |
| Windows only: OEM USB driver if the phone is not detected | Cable installs | 1 |

## Test APK lifecycle (reference for every phase)

**Build.** Android Studio → open project `fleetpoc` → menu Build → Build Bundle(s)/APK(s) → Build APK(s). Output: `app/build/outputs/apk/debug/app-debug.apk`.

**Install, method A (cable, for development).**
1. Phone: enable Developer options and USB debugging (see Settings Reference).
2. Connect by USB; set USB mode to File transfer; tap Allow on the "Allow USB debugging?" prompt.
3. Android Studio: pick the phone in the device list, press Run.

**Install, method B (sideload, what shop phones will use).**
1. Copy `app-debug.apk` to the phone (USB file transfer, or a private download link).
2. Open it from the Files app. If asked, allow "Install unknown apps" for that app.
3. If Google Play Protect warns, tap More details → Install anyway.

**Permissions and configuration.** Open FleetPoC → Readiness screen (Phase 2) → follow each item. Enter the peer phone's number in the settings box.

**Test.** Follow the current phase. Everything the app does is written to its on-screen log and a log file that you can Export and send.

**Update.** Raise `versionCode`, build, install again over the old one (method A or B). It keeps its settings **only if built on the same laptop with the same signing key**. Otherwise uninstall first.

**Remove / reset.** Reset: Settings → Apps → FleetPoC → Storage → Clear data. Remove: Settings → Apps → FleetPoC → Uninstall. Also revoke special permissions you granted (see Settings Reference) so each test starts clean.

## Android Settings Reference (verify on each model)

Menu names change between versions. These are typical paths, not guarantees. Record the real path for each phone in your results.

| Setting | Stock (Pixel, Motorola) | Samsung | Xiaomi / Redmi / Poco | Oppo / Realme / OnePlus | Vivo / iQOO |
|---|---|---|---|---|---|
| Developer options | About phone → tap Build number 7× | About phone → Software information → Build number 7× | About phone → tap OS/MIUI version 7× | About device → Version → Build number 7× | About phone → Software information → tap version 7× |
| USB debugging | Developer options → USB debugging | same | same (also "Install via USB" if present) | same | same |
| Install unknown apps | Settings → Apps → Special app access → Install unknown apps → the app you open the APK from | same; **turn off Auto Blocker** (Security and privacy) if it blocks installs/USB | Prompt appears per install; allow | Prompt; may ask to verify | Prompt; may ask to verify |
| Screen lock = None/Swipe | Security → Screen lock | Lock screen / Security → Screen lock type | Lock screen → Screen lock | Security → Lock screen | Fingerprints/Face and password → Screen lock |
| Notifications | App info → Notifications | same | same | same | same |
| Alarms & reminders (exact alarms) | Settings → Apps → Special app access → Alarms & reminders → allow | same | same | same | same |
| Battery: unrestricted | App info → App battery usage → Unrestricted | App info → Battery → Unrestricted, **and** Battery → Background usage limits → Never auto sleeping apps → add app | App info → Battery saver → No restrictions | App info → Battery usage → Allow background activity | Settings → Battery → Background power consumption → Allow high |
| Autostart / auto launch | none | none (use Never auto sleeping) | Apps → Permissions → Autostart → on | App info → Auto launch → on | Apps → Autostart → on |
| Lock app in Recents | n/a | Recents → tap app icon → Keep open | Recents → long-press card → lock | Recents → ⋮ → Lock | Recents → lock icon |
| Pop-ups from background | n/a | n/a | App info → Other permissions → Display pop-up windows while running in the background; Show on lock screen | Allow foreground activity | Display pop-up while in background |
| Usage access | Special app access → Usage access | Special access → Usage data access | Special permissions → Usage access | Special app access → Usage access | Special app access → Usage access |
| Background data / Data Saver | Network → Data Saver off; App info → Mobile data → Background data + Unrestricted data | Connections → Data usage → Data saver off; app Mobile data → allow background | Connection & sharing → Data usage → Data saver off; app → data restrictions off | Data saver off; app → allow background data | Data saver off; app → allow background data |
| Restricted settings (Android 13+) | App info → ⋮ → Allow restricted settings (only appears after a block) | same | same | same | same |
| Preferred SIM for calls (dual SIM) | Settings → Network → SIMs → Calls | Connections → SIM manager → Calls | SIM cards & mobile networks | SIM & network | SIM → Calls |

---

## Data Engine Explained (read before Phase 8)

- **What the test files are.** Files of random bytes, made by us, 100 MB each (plus a few small ones). They contain no real content.
- **How they are generated.** A small Python script writes random bytes and creates a `manifest.json` listing each file's name, size and SHA-256 hash, and the SHA-256 of each 50 MB chunk.
- **Where they are stored.** In a Cloudflare R2 bucket reachable over HTTPS (as the PDF proposes).
- **How the phone downloads them.** The app asks for a 50 MB piece with an HTTP `Range` request and receives status 206 (Partial Content). It checks the piece's SHA-256 against the manifest.
- **Why random-byte files.** Random data does not compress, so what crosses the network is about the size of the file (no hidden saving from compression or caches). We make the files, so nothing unsafe, copyrighted or changing is downloaded. We can verify every byte.
- **How 50 MB chunks work.** Each file is split into 50 MB pieces. The app downloads one piece at a time and counts it. A failure costs at most one piece.
- **How resume works.** The app remembers the last fully verified byte offset. After an interruption it asks for the range starting from there.
- **How usage is counted.** Four layers, compared in Phase 9:
  - **A. Payload bytes:** bytes our app reads from the response.
  - **B. App wire bytes:** Android's counter for our app (includes TLS/TCP overhead).
  - **C. Device mobile counter:** all apps together, read through Android's usage-statistics API (needs Usage access).
  - **D. Android Settings screen** figures (manual reading).
  - **E. Carrier figure** (the number that matters for billing and throttling).
- **How the goal and cap work.** The goal (ESTIMATE 1,900 MB) is the amount we try to reach and then stop. The hard cap (ESTIMATE 1,950 MB) is the point the app must never cross. **Which counter decides** (B or C) is an open decision, because other apps also use the plan.
- **If the network fails.** The chunk is abandoned or resumed, retries use growing waits, and nothing is counted twice.
- **If another app uses data.** Layer C rises but A and B do not. Only C shows the true total.
- **How we verify carrier usage.** Read the carrier app, USSD or SMS balance before and after each test, allowing for update delay. Note the carrier's unit (1,000 or 1,024 MB per GB) and its day boundary.

---

## Part 1 — Phase 1: Environment, test APK and install

> Status: **PASS — VERIFIED by you on 2026-10-08** (build → install → device detection → logging → export → second-device test). The Phase 1 FleetPoC code on GitHub is the baseline; it is tagged/kept unchanged. (History: package delivered 2026-10-07; code had not been compiled by me.)
> Correction: `AndroidManifest.xml` needs **no change** in Phase 1 (no permissions yet). Code files are `MainActivity.kt`, `LogStore.kt`, `DeviceInfo.kt`. Export goes to the phone's Download folder.

**1. Phase objective.** Prove we can build FleetPoC on the laptop, install it on both phones (by cable and by sideloading), see it run, read its log, update it, and remove it. Record every phone's details.

**2. What we are building/testing.** A "hello" version of FleetPoC with one screen: device information (brand, model, Android version, API level, security patch, SIM count), a log viewer with timestamps, buttons "Write test log line" and "Export log".

**3. Why this phase is necessary.** Every later test depends on a repeatable build → install → observe loop. It also records which brands and Android versions we are testing.

**4. Exact prerequisites.** Admin access to the laptop. 15 GB free disk. Phones charged. You know each phone's unlock code. SIMs inserted (not needed yet but useful).

**5. Required hardware.** Laptop, Phone A, Phone B, USB data cable.

**6. Required software.** Android Studio (latest stable), Android SDK Platform (latest stable), Git. Windows: OEM USB driver if needed.

**7. Android settings/permissions.** Developer options + USB debugging (test phones only). Install unknown apps. Samsung: Auto Blocker off. Google Play Protect prompt: Install anyway. No app permissions yet.

**8. Files/code that need to be created.** Project `fleetpoc` (package `com.fleetpoc.test`, minimum Android 12 / API 31): `AndroidManifest.xml`, `MainActivity.kt`, `LogStore.kt` (append-only log file), `DeviceInfo.kt`. Results sheet `phase1-results.md`.

**9. Exact step-by-step instructions.**
1. Install Android Studio and open it once so it downloads the SDK.
2. Create a new project: Empty Views Activity, Kotlin, name FleetPoC, package `com.fleetpoc.test`, minimum SDK API 31.
3. I give you the code for the four files; paste them in.
4. Build the APK (see Test APK lifecycle).
5. Method A on Phone A: enable Developer options and USB debugging, connect, allow the prompt, press Run.
6. Method B on Phone B: copy the APK to the phone, install it from the Files app.
7. Repeat both methods on the other phone (so each phone is installed both ways at least once).
8. Open the app on each phone, tap "Write test log line" three times, tap "Export log", open the exported file.
9. Update test: change the version number, build, install over the old one. Confirm the log is still there.
10. Reset test: Clear data. Remove test: Uninstall. Install again.
11. Fill the inventory table: brand, model, Android version, API level, security patch, SIM count, carrier, which install method worked, any brand-specific obstacle.

**10. Expected result.** FleetPoC installs both ways, shows device information, writes and exports log lines, updates in place, and can be wiped and removed.

**11. How I can verify the result.** App screen shows device info; the exported file contains three timestamped lines; version number changed after the update.

**12. Pass criteria.** Installed on both phones; both install methods worked on at least one phone each; log export works; update and uninstall work; inventory complete.

**13. Failure criteria.** Cannot install by any method; app crashes at launch; log lines missing; phone cannot be detected after the troubleshooting steps.

**14. Common problems and troubleshooting.**
- *"App not installed":* uninstall the old copy first (different signing key), free storage, or the APK is older than the installed version.
- *Phone not listed in Android Studio:* use a data cable, set USB mode to File transfer, re-allow the USB prompt, install the OEM driver (Windows).
- *Samsung blocks the install or the USB commands:* turn off Auto Blocker.
- *Xiaomi blocks:* enable "Install via USB" in Developer options and allow the install prompt.
- *Play Protect warning:* More details → Install anyway.
- *Oppo/Vivo ask for a verification:* follow the prompt; note it in the inventory.

**15. Evidence to report.** Inventory table. Screenshot of the app on each phone. The exported log file. Any error text.

**16. Decision based on the result.** PASS → continue. A brand that cannot sideload even after settings → record as a limitation (it may be excluded later). No method works → we diagnose before anything else.

**17. Must be completed before the next phase.** Both phones installed and inventory filled. Project saved in Git.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 2.**

---

## Part 1 — Phase 2: Phone preparation, permissions and readiness checks

> Status: **CLOSED — PARTIAL (verdict accepted by the user 2026-10-11).** Readiness 7/7 GREEN and flip-back of all seven items verified on both phones; Phone B met the 2-minute heartbeat criterion; **Phone A FAILED it in the original configuration (no wake lock) in 3 of 3 runs and that failure stays documented**; setup time recorded for Phone B only (19.6 s log-derived, first Fix tap to all-green). Results: `phase2-results.md`. Still missing (does not block Phase 3): the on-screen settings paths per phone.
> Earlier status (history): package delivered 2026-10-08 (code written but **not compiled**: no Android SDK available to me).
> Package notes (open points, not hidden): foreground service type `specialUse` chosen for the test only (OQ-14 stays open until Phase 10); no `WAKE_LOCK` added (not in the permission list above; service log records pid and real gap so "killed" can be told from "late"); service uses `START_NOT_STICKY`; "Display over other apps" classed as fallback; flip-back detection tested for all seven items, not only Battery; autostart / Never-auto-sleeping / lock-in-Recents / restricted-settings state cannot be detected by the app and are recorded manually. Work is done on Git branch `phase2-readiness`, baseline tagged `phase1-verified`. The exact numbered 16-step list from the request was lost in a context compaction; the sequence follows steps 1–9 below.

**1. Phase objective.** Find out exactly which permissions and settings the final agent needs, how each is granted on each phone, whether the app can detect each one's state, and how long preparing a phone takes.

**2. What we are building/testing.** A Readiness screen with live pass/fail for: Phone-call permissions, Notifications, Exact alarms, Battery unrestricted, Background data, Usage access, Display over other apps, and a **foreground service** that stays alive for 1 hour. Each item has a "Fix" button that opens the right Android settings page.

**3. Why this phase is necessary.** This answers OQ-6 and OQ-16 and tells us the real manual setup cost per phone. Wrong or missing settings cause most later failures.

**4. Exact prerequisites.** Phase 1 PASS. SIMs inserted and active.

**5. Required hardware.** Phone A, Phone B, laptop.

**6. Required software.** Same as Phase 1, plus a stopwatch.

**7. Android settings/permissions.** Everything in the Settings Reference except Developer options (those stay as in Phase 1). Declared in the manifest: `CALL_PHONE`, `ANSWER_PHONE_CALLS`, `READ_PHONE_STATE`, `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `PACKAGE_USAGE_STATS` (granted via settings), `SYSTEM_ALERT_WINDOW` (fallback), foreground service permissions.

**8. Files/code that need to be created.** `ReadinessChecker.kt`, `ReadinessScreen` in `MainActivity.kt`, `SettingsLinks.kt` (opens settings pages), `FleetService.kt` (foreground service with a notification), manifest additions, `phase2-results.md`.

**9. Exact step-by-step instructions.**
1. Build and install the Phase 2 version on Phone A.
2. Open Readiness. Note which items are red.
3. Start the stopwatch. For each red item, tap Fix, grant it, return, confirm it turns green. Write down the exact menu path you used on this phone and any surprise (an extra warning, a hidden toggle, a blocked option).
4. If a toggle is greyed out with a "restricted setting" message, use App info → ⋮ → Allow restricted settings, then retry.
5. Stop the stopwatch when everything is green. Record the time.
6. Start the foreground service (button). Confirm the notification appears.
7. Switch the screen off and leave it for 1 hour (phone on the charger). Then check the in-app log: the service writes a line every minute.
8. Repeat steps 1–7 on Phone B.
9. Try to **break** it: turn Battery back to Optimized, then re-open Readiness and see if it turns red.

**10. Expected result.** Every item can be turned green by hand, the app detects each state correctly, and the foreground service survives an hour with the screen off.

**11. How I can verify the result.** Readiness screen all green; log shows about 60 lines at one-minute intervals with no gaps; the notification is still visible.

**12. Pass criteria.** All required items can be granted on both phones; each state is detected correctly (flip it back and the app notices); service lines have no gap larger than 2 minutes; the setup time is recorded.

**13. Failure criteria.** A required permission cannot be granted on a phone; the app cannot detect a setting's state; the service is killed within the hour.

**14. Common problems and troubleshooting.**
- *Exact alarms toggle missing:* look under Special app access → Alarms & reminders.
- *Service killed:* set Battery to Unrestricted, enable Autostart/Never auto sleeping apps, lock the app in Recents.
- *Notification permission denied:* App info → Notifications.
- *Brand adds its own "protection" screen:* record it as a brand-specific step.

**15. Evidence to report.** Screenshot of the green Readiness screen per phone. The exported log (service lines). Setup time per phone. A list of exact menu paths and surprises per phone.

**16. Decision based on the result.** If a needed permission is impossible on a brand, that brand is flagged (excluded or workaround required). The measured setup time replaces the 10-minute ESTIMATE and is recorded in the Decision Log.

**17. Must be completed before the next phase.** Both phones fully green. Menu paths recorded.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 3.**

---

## Part 1 — Phase 3: Exact alarm reliability

> Status: **CLOSED 2026-10-29: PASS with limitations (declared by the user).** Package delivered 2026-10-11 and built by the user; evidence rounds 2026-10-12 to 2026-10-29 on Phone A (SM-S921E, Android 16 then 17) and Phone B (SM-M135FU, Android 14). Evidence: `fleetpoc-phase3/PHASE3_AUDIT.md` (sections 1-11), `PHASE3_FINAL_RESULTS.md` (revision 2), `PHASE3_EVIDENCE_INDEX.md` (revision 2). Test plan amended 2026-10-11 (K1/K2/K3), approved by user as a plan change only. Result and limitations: see the block after item 17.
> Amendment source: Phase 2 finding on Phone A (SM-S921E, Android 16): with a foreground service and no wake lock, a 60-s Handler tick stalled for up to 575.8 s while the process stayed alive; the `up` clock froze during stalls (OBSERVED, 2.1-diag no-lock run); with a partial wake lock held, 64/64 ticks were on time. Mechanism = CPU suspend is a HYPOTHESIS (LIKELY), not proven. Added items are marked **[ADDED 2026-10-11]**.

**1. Phase objective.** Measure how precisely and how reliably exact alarms fire under different phone states. Answers OQ-4. **[ADDED 2026-10-11]** Also decide the keep-awake strategy for the final agent: alarm-wake only, continuous wake lock, or alarm-wake plus a wake lock held only during active work.

**2. What we are building/testing.** A schedule box in FleetPoC: "fire an alarm in N seconds/minutes". Each alarm writes **planned time**, **actual time** and **drift** to the log. A 15-minute watchdog alarm is also tested.

**3. Why this phase is necessary.** Every scheduled call starts from an alarm. If alarms are late or lost, nothing else matters.

**4. Exact prerequisites.** Phase 2 PASS, **or Phase 2 closed as PARTIAL with the user's explicit acceptance** [AMENDED 2026-10-11]. Phase 2's original heartbeat criterion stays recorded as FAILED on Phone A in the original configuration; it is carried into this phase, not waived. Phase 2 flip-back results were received and the verdict closed as PARTIAL on 2026-10-11 (see Phase 2 status).

**5. Required hardware.** Phone A (then B), charger.

**6. Required software.** Phase 2 build + `AlarmScheduler.kt`. Delivered package also has `AlarmStore.kt` (CSV + phone state), `KeepAwakeService.kt` (K2) and the WorkManager dependency `androidx.work:work-runtime:2.9.1` (watchdog only). Version `3.0-phase3` (code 5); Variant B code 6.

**7. Android settings/permissions.** Exact alarms allowed, Battery unrestricted, notifications on. Variant B build declares `USE_EXACT_ALARM` instead (tests whether it is auto-granted for a sideloaded app: THEORETICAL). **[ADDED 2026-10-11]** `WAKE_LOCK` added to the declared permission list for the keep-awake tests (normal permission, no user prompt: LIKELY).

**8. Files/code that need to be created.** `AlarmScheduler.kt` (exact alarm, allow-while-idle), `AlarmReceiver.kt`, `WatchdogWorker.kt`, UI fields, `phase3-results.csv`.

**9. Exact step-by-step instructions.**
1. Build and install on Phone A.
2. Test grid, **10 alarms per row** (use 1–2 minute delays): (a) screen on, app open; (b) screen off, plugged in; (c) screen off, unplugged; (d) app swiped away from Recents; (e) battery saver on; (f) locked with PIN, screen off.
3. Overnight test: schedule an alarm every 10 minutes for 8 hours, once plugged in and once unplugged, screen off.
4. Close-spacing test: alarms 2 minutes apart for 30 minutes while unplugged and idle (checks whether Doze delays closely spaced alarms: LIKELY).
5. Force-stop test: Settings → Apps → FleetPoC → Force stop. Note whether pending alarms still fire (THEORETICAL: they do not). Note what brings it back.
6. Variant B (`USE_EXACT_ALARM`): repeat rows (a) and (b).
7. Export logs, repeat on Phone B.
8. **[ADDED 2026-10-11] Keep-awake test on Phone A**, screen off, on charger, hands off, 60 minutes per variant, same conditions as the failed Phase 2 runs. Log per tick: planned time, actual time, drift, `elapsedRealtime` delta, `uptimeMillis` delta, screen, charging, wake-lock state. The three Phase 2 no-wake-lock Handler runs (2.0 ×2 and 2.1-diag ×1) are the control; the control is not repeated.
   - **K1: alarm chain.** `setExactAndAllowWhileIdle`, one alarm per 60 s, each receiver does a short job and schedules the next. No wake lock held between alarms.
   - **K2: continuous wake lock.** Handler tick with a partial wake lock, re-acquired before its timeout expires (renewal logged). Known good in Phase 2 diagnostics; here the point is battery cost and clean release.
   - **K3: hybrid** (run only if K1 fails the ±30 s criterion): alarm chain plus a wake lock held only for a simulated 20-s work window every 5 minutes.
   - Record battery % at start and end of every unplugged run in this phase, including rows (c) and the overnight run, so the wake-lock cost can be compared with K1.
   - After K2 is stopped, run `adb shell dumpsys power` and record whether the test lock is still listed (release check; not yet observed).
   - K1 and K2 on Phone B only if Phone A results differ from the plan's expectation; Phone B did not stall in Phase 2.

**10. Expected result.** Most alarms fire within a few seconds. Some conditions (unplugged idle, battery saver, force stop) may delay or lose alarms, and we learn which.

**11. How I can verify the result.** Log CSV with planned/actual/drift per alarm; a count of fired versus expected for each row.

**12. Pass criteria.** In the settings we will actually use (plugged in, unrestricted battery, lock policy chosen): ≥ 95 % of alarms within ±30 s (ESTIMATE target) on both phones. Force-stop behavior and its recovery are documented. **[ADDED 2026-10-11]** Keep-awake test: the chosen strategy (K1, K2 or K3) keeps ≥ 95 % of 60-s ticks within ±30 s over 60 minutes on Phone A, with no gap above 2 minutes, and the wake lock (if used) is confirmed released after Stop.

**13. Failure criteria.** Alarms regularly missed or late by minutes in the planned configuration; no way to make them reliable. **[ADDED 2026-10-11]** K1, K2 and K3 all fail on Phone A (no keep-awake strategy works there).

**14. Common problems and troubleshooting.** Alarms late on one brand → recheck autostart and "never sleeping" lists. No exact-alarm permission → use the Special app access page. Phone rebooted overnight → note it.

**15. Evidence to report.** The CSV, the grid of results (rows a–f), overnight result, force-stop observation, which variant (A or B) worked without a manual toggle.

**16. Decision based on the result.** Pick the exact-alarm permission route (A or B). Decide if a watchdog is enough to catch misses. If closely spaced alarms slip, set a minimum spacing rule for schedules. **[ADDED 2026-10-11]** Pick the keep-awake strategy: K1 passes → alarm-wake only (no standing wake lock); K1 fails and K2 passes → continuous wake lock with renewal becomes a Part 2 requirement and its battery cost is recorded; only K3 passes → hybrid; all fail → NEEDS CHANGE.

**17. Must be completed before the next phase.** Results sheet filled for both phones. **Done 2026-10-29** (`PHASE3_FINAL_RESULTS.md`, revision 2).

**Result and limitations (2026-10-29).** Declared by the user: *Phase: Part 1 - Phase 3 (exact alarms + keep-awake). Result: PASS with limitations. Phones used: Phone A (SM-S921E, Android 16 then 17) and Phone B (SM-M135FU, Android 14).*

*What was measured (OBSERVED).*
- Exact alarms: 100 % within +-30 s in every batch on both phones; worst drift 2.0 s (build 5, `3.0-phase3`) and 0.080 s (build 6, `3.0-phase3-varB`). Overnight 48/48 x4; close spacing 15/15 on both phones; on-time delivery also in deep Doze (40/48 fires on Phone A, 21/48 on Phone B) while the app was on the battery allowlist.
- Keep-awake (Phone A, Android 16, plugged): K1 60/60, largest gap 61.4 s, no gap over 2 min; K2 lock released after Stop. Decision (item 16): alarm-wake only, no standing wake lock.
- Force stop: four runs labelled `force_stop` (Phone A x2, Phone B x2), 0 of 5 alarms fired each time; the app came back only when reopened; a new batch then ran normally (recovery batch **B2**, Phone A, 10/10, worst drift 41 ms).
- Watchdog (WorkManager, 15 min): runs up to about 13 min late (A) and about 30 min late (B); the overdue-detection path was never exercised.

*C-10, Variant B (`USE_EXACT_ALARM`): the evidence supports Route B for the tested configuration.* The build 6 APK declares `USE_EXACT_ALARM` and not `SCHEDULE_EXACT_ALARM` (`aapt`). Phone B's `dumpsys package` shows build 6, the permission granted, and `firstInstallTime = lastUpdateTime = 2026-10-29 00:03:50`. The first session the log records after that install is **2026-10-29 00:46:57** (43 min 7 s later; the app is not claimed to have been launched immediately after installing). In that session `exact_alarms` was GREEN (`canScheduleExactAlarms=true`) while phone calls, notifications, battery unrestricted, usage access and display-over-apps were RED, and no Exact alarms Fix tap was recorded; the five Fix taps that did occur reached `ALL 7 ITEMS GREEN` in 17.4 s (log-derived, no stopwatch). On the same phone, Phase 2's Variant A fresh install showed Exact alarms RED and needed a tap. **Not tested: Android 12 and 12L (API 31-32), where `USE_EXACT_ALARM` does not exist. The result is not generalised to other Android versions.** Phone A cannot discriminate the variants (its Exact alarms row was GREEN under Variant A as well). Build 5's manifest is unknown (APK not recoverable); build 5 timing is recorded as build 5 and not attributed to Variant B.

*Restored app data (facts apart from the inferred cause).* Observed: the Phone B log exported after the reinstall contains the Oct 27 session and no Oct 28 lines, although the Oct 28 force-stop session happened before the reinstall. Inferred (likely, not confirmed): an Android Auto Backup restore. The older entries do not by themselves invalidate the first-seen readiness observation, which reads system state.

*C-11, force stop.* Four runs of 0/5, then recovery after reopening the app and a successful new batch. The result is consistent with the reported force-stop action; it is not independently witnessed: the Force stop action itself was not captured (no screenshot, timestamp or event row), and the raw `dumpsys alarm` output was not supplied. The user's remark that Phone B's `dumpsys alarm` "still showed five new pending alarm entries" is unverified.

*Recovery evidence.* B2 is the valid recovery batch (10/10). The accidental K1-3 batch (started 00:30:33 during B2, exported mid-run, 17 of 17 due slots fired) is not part of B2 and is not a valid K1 result.

*Limitations (all remain open and travel with the verdict).*
1. Force stop: cause not witnessed; raw `dumpsys alarm` not supplied.
2. Build 5 manifest unknown.
3. The app's `charging` flag is unreliable (seven cases); plugged-in states rest on battery trend.
4. Phone A changed from Android 16 to Android 17 between runs. Android 17 evidence is the force-stop, B2 and partial K1-3 runs only; Phone A's alarm, Doze and keep-awake results are Android 16.
5. K1 ran plugged in, once; K2-U (unplugged) was not run, so wake-lock battery cost is unmeasured.
6. Watchdog: the WorkManager periodic job ran late (delay beyond the 15-min interval: +32 s to +784 s on Phone A, up to about 13 min; +106 s to +1,778 s on Phone B, up to about 30 min) and its overdue-detection path was never exercised (`overdue_alarms=0` in every run because no alarm was pending). It is **not validated as a timely missed-alarm detector**, and the 15-min interval is not proven performance.
7. `USE_EXACT_ALARM` untested on API 31-32.
8. First logged session on the fresh install was 43 min after the install timestamp; the reinstall restored older app data.
9. Phase 2 carry-overs remain open: the 14 readiness settings-path lines, the Phone A stopwatch setup time, Phone A fresh-install behaviour. **Phase 2 stays PARTIAL**; its Phone A no-wake-lock heartbeat failure is documented and not retroactively passed.
10. Git branch not checked (by instruction); IDE screenshots show `phase2-readiness`, not `phase3-alarms`.

*Carry-forward to Part 2, with confirmed defects kept apart from untested hypotheses.*
- **Confirmed (observed in evidence):** (a) `isCharging` reports false while the battery rises; read `EXTRA_PLUGGED` and `EXTRA_STATUS` and log all three. (b) After a force stop alarms are not re-armed and nothing runs until the app is opened: the agent must detect missing alarms on launch and re-schedule (a requirement). (c) The WorkManager watchdog ran up to about 13 min (A) and about 30 min (B) late beyond its 15-min interval, and its detection path was never exercised: it is not validated as a timely missed-alarm detector. (d) The Force-stop preset label ("5 x 2 min") does not match the values run (5 / 60 s / 90 s). (e) No export-time EVENT row; the analyzer misreads a chain exported mid-run. (f) The OS can change on a test phone between runs.
- **Hypotheses, not yet tested:** (g) Auto Backup caused the restored data, and `allowBackup=false` would prevent it. (h) On API 31-32 Variant B gives no exact alarms; declaring `SCHEDULE_EXACT_ALARM` with `maxSdkVersion="32"` alongside `USE_EXACT_ALARM` would fix it. (i) A second exact alarm can serve as the missed-alarm self-check (design proposal, untested; WorkManager would stay only as a backstop). (j) The battery allowlist is what keeps alarms on time in deep Doze. (k) Independent alarms plus a self-check are more robust than one chain (K1 was n = 1). (l) The force stop caused the 0/5 results (consistent, not witnessed).

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 4.** *(Verdict received 2026-10-29: PASS with limitations. Phase 4 has not started; it begins only on your word.)*

---

## Part 1 — Phase 4: Outgoing call and automatic hang-up

> Status: NOT STARTED. **Package prepared 2026-10-29 for your review (`fleetpoc-phase45/`): written only, not compiled, not tested, not authorised.** Testing begins only when you explicitly authorise it.

**1. Phase objective.** Prove Phone A can place a call to Phone B from an alarm, with the screen off/locked and the app in the background, and end it after a set time. Answers OQ-1 and part of OQ-12.

**2. What we are building/testing.** In FleetPoC: a "Peer number" setting, a "Call now" button, an "alarm → call" test, call-state logging, automatic hang-up after N seconds, a connect timeout, and an **allow-list** that refuses any number other than the peer. Phone B is answered **by a person** this phase (auto-answer comes next).

**3. Why this phase is necessary.** If Android or a brand blocks background calls, the whole plan changes. This is the highest-risk assumption.

**4. Exact prerequisites.** Phase 3 PASS. Both SIMs have call balance. Each phone's number is known.

**5. Required hardware.** Phone A, Phone B (SIMs with voice), charger.

**6. Required software.** Phase 3 build + `CallPlacer.kt`, `CallWatcher.kt`.

**7. Android settings/permissions.** `CALL_PHONE`, `ANSWER_PHONE_CALLS`, `READ_PHONE_STATE` granted; battery unrestricted; stock phone app as default dialer. Dual SIM: set the preferred SIM for calls.

**8. Files/code that need to be created.** `CallPlacer.kt`, `CallWatcher.kt` (call-state listener), `AllowList.kt`, UI changes, `phase4-results.csv`.

**9. Exact step-by-step instructions.**
1. Enter Phone B's number in Phone A's "Peer number" field.
2. Test "Call now": call placed, ends after 30 s automatically. Person answers on B.
3. Test alarm → call, **screen on**, app open. 10 times.
4. Test alarm → call, **screen off, locked**, app swiped from Recents. 10 times.
5. Test "peer does not answer": let B ring. Confirm the 45 s timeout ends the call and logs "no answer".
6. Test "peer busy": B is on a call with a third phone. Log the result.
7. Safety test: try to schedule a call to a number that is not the peer. The app must refuse and log it.
8. Dual-SIM phones: note which SIM was used; test choosing each SIM.
9. If calls fail from the background, try these variants in order and report which works: placing from the foreground service; a full-screen notification; the "Display over other apps" permission.
10. Export logs from A; screenshot B's call history.

**10. Expected result.** A places the call, B rings, the call ends by itself after the set time, and the log shows the full state sequence.

**11. How I can verify the result.** A's log (alarm time, call start, connected, end) and both phones' call history match.

**12. Pass criteria.** ≥ 9 of 10 background calls (screen off/locked) are placed and end automatically within ±5 s of the set length (ESTIMATE). The allow-list refusal works.

**13. Failure criteria.** Background/locked calls fail on a phone and no variant fixes it.

**14. Common problems and troubleshooting.** Call screen appears but dialing never starts → try the variants in step 9. Call goes to the wrong SIM → set the preferred SIM. Carrier says "number not reachable" → check the SIM, balance, network. Xiaomi: enable "Display pop-up windows while running in the background".

**15. Evidence to report.** CSV log, both phones' call history screenshots, which variant worked, which SIM was used, note on any carrier message.

**16. Decision based on the result.** PASS → continue. FAIL on a brand → record the brand as unsupported or choose the working variant. If no variant works on any phone, **stop and redesign** (see No-Go options).

**17. Must be completed before the next phase.** Outgoing call method decided and recorded.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 5.**

---

## Part 1 — Phase 5: Auto-answer and ignoring unexpected calls

> Status: NOT STARTED. **Package prepared 2026-10-29 (merged with Phase 4 in `fleetpoc-phase45/`): written only. Phase 5 tests do not begin until Phase 4 has your verdict and you authorise Phase 5 explicitly.**

**1. Phase objective.** Prove Phone B answers an **expected** call by itself and ignores unexpected ones, and learn whether it can identify the caller. Answers OQ-2, OQ-3, OQ-13.

**2. What we are building/testing.** An "expect a call" setting on B: *peer number X, window start/end*. A ring listener that answers after about 3 s only when idle and inside a window. A safety timer that hangs up if the call exceeds the expected length + 30 s (ESTIMATE).

**3. Why this phase is necessary.** Auto-answering anything would be unsafe. We need to know exactly how selective it can be on real dialers.

**4. Exact prerequisites.** Phase 4 PASS. A third phone you own that can call Phone B.

**5. Required hardware.** Phones A and B, third phone.

**6. Required software.** Phase 4 build + `AutoAnswer.kt`.

**7. Android settings/permissions.** `ANSWER_PHONE_CALLS`, `READ_PHONE_STATE`. Optional test with `READ_CALL_LOG` to see if it is needed to read the caller's number (THEORETICAL).

**8. Files/code that need to be created.** `AutoAnswer.kt`, `ExpectedCalls.kt`, UI fields, `phase5-results.csv`.

**9. Exact step-by-step instructions.**
1. On B set "expect call from A in the next 5 minutes, length 30 s".
2. Test T1: A calls B inside the window, 10 times. Screen on, then screen off, then locked.
3. Test T2: A calls B **outside** the window. B must not answer.
4. Test T3: the third phone calls B **inside** the window. Record whether B can see the number and whether it answers. (If the number is unreadable, B may answer the wrong caller. This tells us whether the time window alone is enough.)
5. Test T4: B is already on a call when A calls (call waiting). Record behavior.
6. Test T5: A hangs up early. B must return to idle.
7. Test T6: A never hangs up. B must hang up at expected length + 30 s.
8. Test T7: Do Not Disturb on; test again.
9. Test T8: both phones dial each other at the same moment. Record the outcome.
10. Export both logs.

**10. Expected result.** Expected calls are answered after about 3 s, unexpected ones are not, and the safety timer ends runaway calls. We learn whether caller identification works.

**11. How I can verify the result.** B's log shows "ringing → answered" only for expected calls; call history agrees.

**12. Pass criteria.** T1 ≥ 9 of 10; T2 ignored 10 of 10; T6 works every time; the caller-number question is answered either way (OQ-3 resolved).

**13. Failure criteria.** Auto-answer does not work on a brand; unexpected calls are answered and no rule can prevent it.

**14. Common problems and troubleshooting.** No answer when locked → check `ANSWER_PHONE_CALLS`, battery, brand "answer" restrictions. Answers too early/late → tune delay. Caller number empty → expected; record it.

**15. Evidence to report.** Both logs, results table for T1–T8, a statement of whether the caller number was readable and with what permission.

**16. Decision based on the result.** If the number is unreadable, decide: window-only auto-answer (accept the small risk) or add a permission or alternative method. Record in the Decision Log.

**17. Must be completed before the next phase.** Auto-answer rules decided.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 6.**

---

## Part 1 — Phase 6: Scheduled call cycles between two phones

> Status: NOT STARTED

**1. Phase objective.** Prove the full loop: a local schedule on A triggers an alarm, A calls B, B auto-answers, A hangs up, both log the result. Then the reverse direction.

**2. What we are building/testing.** A tiny local schedule (stored on the phone): list of *target, time, length*. A and B each hold their half of the plan (A: calls to make, B: calls to expect).

**3. Why this phase is necessary.** It combines Phases 3–5. Failures that only appear in combination show up here.

**4. Exact prerequisites.** Phases 3, 4, 5 PASS.

**5. Required hardware.** Phones A and B, chargers.

**6. Required software.** Combined build + `LocalSchedule.kt`.

**7. Android settings/permissions.** All Phase 2 items green on both phones. Screen lock policy as chosen (None recommended; also test PIN).

**8. Files/code that need to be created.** `LocalSchedule.kt`, schedule editor box, `phase6-results.csv`.

**9. Exact step-by-step instructions.**
1. Create 10 A→B calls, 3 minutes apart, 30 s each. Matching windows on B.
2. Start on both phones, screens off, chargers connected. Watch only the logs afterwards.
3. After the run, repeat B→A.
4. Run a mixed run: A→B, B→A alternating, 10 calls.
5. Conflict test: schedule A→B and B→A for the same minute. Record the outcome (OQ-13).
6. Export both logs, load them into a spreadsheet, compute success rate and the delay from alarm to connected.

**10. Expected result.** At least 9 of 10 cycles complete in each direction; both logs agree.

**11. How I can verify the result.** Matching call entries on both phones and in each phone's call history.

**12. Pass criteria.** ≥ 9 of 10 per direction; no unexpected answer; timestamps on the two phones agree within 5 s (ESTIMATE).

**13. Failure criteria.** Frequent missed or stuck calls, or answers without a matching window.

**14. Common problems and troubleshooting.** Overlap warnings → increase spacing. One phone consistently late → re-check battery/autostart. Carrier drops short calls → note it as OQ-11 evidence.

**15. Evidence to report.** Both logs, the spreadsheet, success rates, average connect delay, the conflict-test result.

**16. Decision based on the result.** Confirm retry rules, minimum spacing between calls, and the conflict rule (one call per phone at a time).

**17. Must be completed before the next phase.** The numbers recorded in the parameter table.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 7.**

---

## Part 1 — Phase 7: Reliability — screen, lock, background, reboot, soak

> Status: NOT STARTED

**1. Phase objective.** Prove the automation survives real conditions: locked screen, app swiped away, battery saver, overnight, and reboot. Answers OQ-5.

**2. What we are building/testing.** A boot receiver that re-arms alarms and restarts the service after reboot, plus a 24-hour soak schedule (hourly calls, 5-minute log heartbeat).

**3. Why this phase is necessary.** The final system must run unattended for two weeks.

**4. Exact prerequisites.** Phase 6 PASS.

**5. Required hardware.** Phones A and B, chargers.

**6. Required software.** Phase 6 build + `BootReceiver.kt`.

**7. Android settings/permissions.** As Phase 2. Screen lock tested both as **None** and as **PIN**.

**8. Files/code that need to be created.** `BootReceiver.kt`, soak schedule file, `phase7-results.csv`.

**9. Exact step-by-step instructions.**
1. Reboot test with lock = None: schedule a call 5 minutes ahead, reboot Phone A, do not touch it. Record whether the call still happens and how long the service took to return. Repeat 3 times.
2. Reboot test with lock = PIN: reboot and **do not unlock**. Record whether alarms/service run before the first unlock (THEORETICAL: they do not). Then unlock and record.
3. Force-stop recovery: what does it take to get the schedule running again?
4. Swipe-away test and battery-saver test with real call cycles (not only alarms).
5. 24-hour soak: hourly A↔B calls plus a log line every 5 minutes, chargers connected, screens off, no touching.
6. Repeat the soak once unplugged if the phones will ever run unplugged.
7. Export logs; compute % of events on time and total gaps.

**10. Expected result.** With lock = None, reboot recovers by itself within minutes. The soak shows ≥ 95 % on-time events. Failures are explained.

**11. How I can verify the result.** Logs show boot time, service restart time, and every event with planned versus actual time.

**12. Pass criteria.** Reboot (lock None) resumes within 5 minutes without touching the phone, 3 of 3 times (ESTIMATE). Soak ≥ 95 % of events within ±30 s on both phones.

**13. Failure criteria.** Schedule does not resume after reboot, or soak shows repeated long gaps with no fix.

**14. Common problems and troubleshooting.** After reboot nothing runs → Autostart/lock-policy. Gaps at night → battery optimization or "sleeping apps" lists. PIN lock blocks recovery → this is a real limit: lock must be None.

**15. Evidence to report.** Boot logs, soak CSV, summary of events on time, reboot timings, PIN-lock behavior.

**16. Decision based on the result.** Decide the mandatory screen-lock policy, mandatory brand settings, and whether a human step after reboot is unavoidable on any brand.

**17. Must be completed before the next phase.** Reliability numbers recorded.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 8.**

---

## Part 1 — Phase 8: Test files and chunked downloads over mobile data

> Status: NOT STARTED

**1. Phase objective.** Prove we can generate, host and download controlled random-byte files in 50 MB chunks over mobile data, verify them, and resume after interruption.

**2. What we are building/testing.** `gen_testfiles.py`; an R2 bucket; a downloader in FleetPoC that uses `Range` requests, verifies each chunk's SHA-256 against the manifest, and resumes.

**3. Why this phase is necessary.** The data engine depends on this. It also reveals whether R2's public URL throttles (OQ-10).

**4. Exact prerequisites.** Phase 7 PASS (or at least Phase 2). A Cloudflare account. Python 3 installed.

**5. Required hardware.** One phone with mobile data (Wi-Fi off), laptop.

**6. Required software.** Python 3, Cloudflare account, hashing tool (`certutil -hashfile` on Windows, `shasum -a 256` on macOS).

**7. Android settings/permissions.** Wi-Fi **off**, mobile data **on**, Data Saver off, background data allowed, `INTERNET` permission.

**8. Files/code that need to be created.** `gen_testfiles.py`, `manifest.json`, `DataDownloader.kt`, `phase8-results.csv`.

**9. Exact step-by-step instructions.**
1. Run `gen_testfiles.py`: creates 20 files of 100 MB, plus a 5 MB and a 50 MB file, and `manifest.json`.
2. Create an R2 bucket `fleet-testfiles`. Enable the public development URL for testing (note: for development only; may be rate-limited).
3. Upload the files and `manifest.json` (dashboard upload, or a command-line tool for large files).
4. On the laptop, download the 5 MB file in a browser and compare its SHA-256 to the manifest.
5. On the phone (Wi-Fi off) tap "Download one chunk" 20 times. The log records URL, byte range, bytes received, milliseconds, throughput, HTTP status, hash OK/FAIL.
6. Interruption test: start a chunk, turn Airplane mode on at about half-way for 20 seconds, then off. The app should resume from the saved byte offset.
7. Check server behavior: status must be **206 Partial Content**. If it is 200 (whole file), report it.
8. Test 10 chunks in a row from different files.
9. Export log. Screenshot the R2 dashboard request metrics.

**10. Expected result.** 20 of 20 chunks verified. Resume works with no corrupt data. Throughput is recorded.

**11. How I can verify the result.** Log shows hash OK for each chunk; R2 metrics show matching request counts.

**12. Pass criteria.** 20/20 chunks hash OK; resume produces correct data; no throttling responses (429) during the test.

**13. Failure criteria.** Hash mismatches; server ignores `Range`; repeated throttling.

**14. Common problems and troubleshooting.** TLS errors → phone clock wrong. 429 or slow → public URL limits (record it). DNS/APN trouble → check mobile data works in a browser. Cleartext errors → use https only.

**15. Evidence to report.** Log, hash results, throughput figures, R2 dashboard screenshot, status codes, interruption test result.

**16. Decision based on the result.** If the public URL throttles, decide: custom domain, signed URLs, or another host. Record cost implications.

**17. Must be completed before the next phase.** Files hosted, downloader proven.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 9.**

---

## Part 1 — Phase 9: Data counting accuracy

> Status: NOT STARTED

**1. Phase objective.** Learn how the five counters (A–E) compare, how much overhead the network adds, and which counter the final agent should trust. Answers OQ-7, OQ-8.

**2. What we are building/testing.** A counters panel showing: A payload bytes, B app wire bytes, C device mobile counter. You read D (Settings) and E (carrier) by hand.

**3. Why this phase is necessary.** The goal and cap are meaningless if we cannot count correctly. The PDF's 5 % safety margin may be too small.

**4. Exact prerequisites.** Phase 8 PASS.

**5. Required hardware.** One phone at a time, laptop, access to the carrier's usage display.

**6. Required software.** Phase 8 build + `ByteCounters.kt`; a results spreadsheet.

**7. Android settings/permissions.** **Usage access** granted. Wi-Fi off. Close other apps.

**8. Files/code that need to be created.** `ByteCounters.kt`, UI panel, `phase9-results.csv`.

**9. Exact step-by-step instructions.**
1. Record **before** values: Settings data usage (D, app and total), the app's panel (A, B, C), carrier figure (E) with screenshot.
2. Download 100 MB (2 chunks). Record **after** values. Compute differences.
3. Repeat at 500 MB, then 1 GB.
4. Reboot and re-read B and C (the app counter may reset on reboot: THEORETICAL).
5. Interference test: with FleetPoC idle, load a web page or a video for 5 minutes in another app. Check which counters move (only C and D should).
6. Unit test: find out whether the carrier's "1 GB" is 1,000 or 1,024 MB by comparing its figure to ours across the 1 GB test.
7. Dual SIM: record whether C returns data for both SIMs combined or only one.
8. Carrier update delay: re-read E after 15 minutes, 1 hour and the next morning.
9. Fill the comparison table (A, B, C, D, E and percentage differences).

**10. Expected result.** B is slightly larger than A (protocol overhead). B, C and D agree within a few percent for our own downloads. E agrees within the carrier's rounding and delay.

**11. How I can verify the result.** The filled comparison table and screenshots.

**12. Pass criteria.** B within 10 % of D/C for app-only usage (ESTIMATE); C readable on the test phones; carrier unit identified; interference behavior documented.

**13. Failure criteria.** C unreadable and no substitute; counters differ by more than 10 % with no explanation.

**14. Common problems and troubleshooting.** C returns zero → Usage access missing. Carrier figure lags → compare later. Numbers drift because other apps sync in the background → keep other apps closed.

**15. Evidence to report.** The table and screenshots; carrier unit; overhead percentage; dual-SIM behavior.

**16. Decision based on the result.** **Which counter governs the cap** (B or C) and **what safety margin** is needed. Update the goal/cap numbers if 1,900/1,950 are too tight.

**17. Must be completed before the next phase.** Counter rules decided and logged.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 10.**

---

## Part 1 — Phase 10: Goal, hard cap and daily-limit behavior

> Status: NOT STARTED

**1. Phase objective.** Prove the goal stops the downloads and the cap is never crossed — first with small scaled numbers, then with the real day. Also learn the long-running service type and the day boundary. Answers OQ-9, OQ-14.

**2. What we are building/testing.** Configurable goal, cap, window and day boundary. A scaled dry-run mode (for example goal 190 MB, cap 195 MB). The download job runs inside the chosen foreground service type.

**3. Why this phase is necessary.** This is the rule that protects the SIM plans.

**4. Exact prerequisites.** Phase 9 PASS.

**5. Required hardware.** One phone, charger, access to carrier usage.

**6. Required software.** Phase 9 build + `DataPlanner.kt`.

**7. Android settings/permissions.** As Phase 8–9, plus the foreground-service type permission for the job.

**8. Files/code that need to be created.** `DataPlanner.kt` (goal, cap, window), service-type changes, `phase10-results.csv`.

**9. Exact step-by-step instructions.**
1. Scaled run: goal 190 MB, cap 195 MB. Start; confirm it stops at the goal. Repeat 3 times.
2. Interference run: while the scaled run is in progress, use another app for data. Confirm the cap is respected using the counter decided in Phase 9.
3. Window run: set a 30-minute window; confirm it downloads only inside it, sleeps outside.
4. Service type test: run a download job longer than 6 hours on the latest Android and confirm the service is not stopped by the system (LIKELY that some service types are time-limited). Try another type if it is.
5. Full-day run: real goal 1,900 MB, cap 1,950 MB (or the numbers decided in Phase 9) on one phone through a real window. Record all counters at the end.
6. Day boundary: find out when the carrier's day resets (carrier app or a day-over-day test) and whether it matches the device counter's day.
7. **Optional, only with the owner's explicit approval and a plan without overage charges:** one controlled run past the limit to observe throttling. Skip if there is any risk of charges.
8. Next day: read carrier usage and compare with the log.

**10. Expected result.** Downloads stop at the goal, never cross the cap, respect the window, and the service survives the full window.

**11. How I can verify the result.** Log shows stop reason ("goal reached"), final counters; carrier figure for the day.

**12. Pass criteria.** Goal reached within ±5 % and stopped; cap never exceeded in 3 scaled runs and 1 full-day run, including interference; service not killed during the window; day boundary known.

**13. Failure criteria.** Cap crossed; the job is killed by the system partway through the window; counters disagree so the cap cannot be trusted.

**14. Common problems and troubleshooting.** Service stopped after N hours → change service type or restart policy. Counter jumps at midnight → day boundary mismatch. Carrier day differs → use the carrier's boundary.

**15. Evidence to report.** Scaled-run logs, full-day log, carrier screenshots, service-type finding, day-boundary finding.

**16. Decision based on the result.** Final goal and cap numbers; which counter; service type; whether downloads may span the whole window.

**17. Must be completed before the next phase.** Data rules recorded in the parameter table.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 11.**

---

## Part 1 — Phase 11: Failure, offline and network switching

> Status: NOT STARTED

**1. Phase objective.** Learn how the automation behaves when things go wrong. Answers OQ-15 and the "what happens if" questions.

**2. What we are building/testing.** Failure scenarios using the existing build, plus a setting that forces downloads onto **cellular** even when Wi-Fi is on.

**3. Why this phase is necessary.** Real phones lose signal, run low on battery and get Wi-Fi by accident.

**4. Exact prerequisites.** Phase 10 PASS.

**5. Required hardware.** Phones A and B, chargers.

**6. Required software.** Current build + `NetworkBinder.kt`.

**7. Android settings/permissions.** As earlier; Wi-Fi tested both ways.

**8. Files/code that need to be created.** `NetworkBinder.kt` (bind downloads to cellular), failure-log fields, `phase11-results.csv`.

**9. Exact step-by-step instructions.**
1. Mobile data off during a download → app waits and retries with growing waits; nothing double-counted; resumes.
2. Airplane mode for 10 minutes during a scheduled call window → call fails with a clear reason; calls after the outage still happen.
3. Weak/no signal (a basement or Faraday-like spot): call attempts log "no signal"; retries ≤ 2.
4. Phone offline (no data) but schedule intact → calls still happen; logs queue locally and stay intact (no upload yet in Part 1: confirm the log file keeps them).
5. Wi-Fi turned on mid-download: does the download stay on cellular (with the binder) or move to Wi-Fi (without it)? Record counters.
6. Clock changes: set the phone time 2 minutes wrong, then automatic. Record effect on alarms/logs.
7. Low battery (≤ 15 %, unplugged) and battery saver on: do calls and downloads still run?
8. Phone call arrives from a person (not expected) during a download: nothing breaks.

**10. Expected result.** Failures are logged with clear reasons; the schedule keeps working; downloads recover and stay on cellular with the binder.

**11. How I can verify the result.** Logs plus counters for each scenario.

**12. Pass criteria.** No crash, no double counting, no wrong-network download with the binder, all failures explained.

**13. Failure criteria.** Silent failures, lost schedule, counted bytes from Wi-Fi mistaken as mobile.

**14. Common problems and troubleshooting.** Binder not working on a brand → note it. Alarms drift after clock change → require automatic time.

**15. Evidence to report.** Result for each of the eight scenarios with log extracts and counters.

**16. Decision based on the result.** Retry rules, cellular-binding requirement, clock-sync alert, operating rules for the operator.

**17. Must be completed before the next phase.** Failure behavior documented.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 12.**

---

## Part 1 — Phase 12: Multi-brand testing

> Status: NOT STARTED

**1. Phase objective.** Repeat the essential tests on every available brand and model and build a compatibility matrix.

**2. What we are building/testing.** The same FleetPoC build and a fixed **Brand Quick Suite**: Readiness (time it), 10 alarms with screen off, 10 call+answer cycles, 3 reboots, a 200 MB counted download, one offline test.

**3. Why this phase is necessary.** The owner's batches will contain mixed brands. A brand that fails changes the rules.

**4. Exact prerequisites.** Phases 1–11 PASS on the first two phones.

**5. Required hardware.** Each additional brand/model; pair them with a known-good phone to test cross-brand calls (for example Samsung calling Xiaomi).

**6. Required software.** Same build; the matrix spreadsheet.

**7. Android settings/permissions.** Per brand, from the Settings Reference. Record any missing step.

**8. Files/code that need to be created.** `brand-matrix.md` (table: brand, model, Android, each test → PASS/FAIL/PARTIAL, mandatory settings, notes).

**9. Exact step-by-step instructions.**
1. For each new phone: install (method B), complete Readiness, time it.
2. Run the Brand Quick Suite as caller and as receiver against the known-good phone.
3. Test dual-SIM behavior if present (OQ-12).
4. Write the exact settings that were mandatory.
5. Update the matrix.

**10. Expected result.** A matrix showing which brands pass and what each needs.

**11. How I can verify the result.** Completed matrix with evidence per row.

**12. Pass criteria.** Every brand intended for use passes the Quick Suite, or has a documented workaround, or is explicitly excluded.

**13. Failure criteria.** A major brand fails with no workaround and the owner needs it.

**14. Common problems and troubleshooting.** Check autostart, "sleeping apps" lists, pop-up permissions, default dialer, SIM selection.

**15. Evidence to report.** The matrix, setup times, exact menu paths, logs for failures.

**16. Decision based on the result.** Supported brands list, mandatory settings per brand (feeds Part 2 setup wizard), excluded brands, realistic setup time.

**17. Must be completed before the next phase.** Matrix complete for all phones we plan to use. If only one brand was available, that is recorded as a coverage limitation.

**STOP. Wait for your PASS / FAIL / PARTIAL / NEEDS CHANGE before Phase 13.**

---

## Part 1 — Phase 13: Part 1 report and Go / No-Go decision

> Status: NOT STARTED

**1. Phase objective.** Gather all evidence, mark each capability VERIFIED or not, update the plan, and decide whether to build Part 2.

**2. What we are building/testing.** No new code. A written report `part1-report.md`.

**3. Why this phase is necessary.** It turns test results into decisions and updates the PDF's assumptions.

**4. Exact prerequisites.** Phases 1–12 each confirmed by you.

**5. Required hardware.** None.

**6. Required software.** This document, the results sheets.

**7. Android settings/permissions.** None.

**8. Files/code that need to be created.** `part1-report.md`, updated parameter table, updated Decision Log, updated Part 2 plan.

**9. Exact step-by-step instructions.**
1. Fill the Testing Checklist (every row PASS/FAIL/PARTIAL/NOT TESTED).
2. List every parameter with its measured value replacing the ESTIMATE.
3. List architecture changes (PDF said → problem → recommendation → trade-off).
4. List mandatory settings and supported/excluded brands.
5. Decide GO / GO WITH CHANGES / NO-GO using the Go / No-Go table.
6. Update Part 2 phases accordingly.

**10. Expected result.** A clear, evidence-based decision.

**11. How I can verify the result.** Every claim in the report links to evidence from a phase.

**12. Pass criteria.** Report complete; decision recorded; you agree.

**13. Failure criteria.** Unresolved critical capabilities with no decision.

**14. Common problems and troubleshooting.** Missing evidence → re-run that test.

**15. Evidence to report.** Your approval or requested changes.

**16. Decision based on the result.** GO, GO WITH CHANGES, or NO-GO.

**17. Must be completed before the next phase.** Your explicit written go-ahead for Part 2.

**STOP. Wait for your explicit decision before Part 2.**

---

## Part 1 Completion Criteria

Part 1 is complete only when **all** of these are true, each with evidence:

- [ ] FleetPoC installs by cable and by sideload on every test phone; update and removal work.
- [ ] Every required permission/setting is known per brand and its state is detectable.
- [ ] Exact alarms meet the reliability target in the chosen configuration.
- [ ] Background/locked call placement works; calls end automatically.
- [ ] Auto-answer works for expected calls and ignores unexpected ones (and caller-ID question resolved).
- [ ] Scheduled A↔B cycles meet the success target in both directions.
- [ ] Survives screen-off, swipe-away, battery saver, overnight and reboot (with the stated lock policy).
- [ ] Chunked downloads work over mobile data with integrity checks and resume.
- [ ] Counters are understood and the governing counter is chosen.
- [ ] Goal and cap behave correctly, including with interference; service type survives the window.
- [ ] Failure and offline behavior documented; downloads stay on cellular.
- [ ] Brand matrix complete; excluded brands decided.
- [ ] Carrier/network limitations discovered are written down.

## Go / No-Go Decision

| Outcome | Condition | What happens |
|---|---|---|
| **GO** | All completion criteria met on the phones we intend to use | Start Part 2 Phase 1 |
| **GO WITH CHANGES** | Core works but some brands need workarounds, some parameters change, or the architecture needs adjustments | Update this plan and PDF assumptions, log decisions, then start Part 2 |
| **NO-GO** | Background calls or auto-answer cannot be made reliable on the needed phones, or the data cap cannot be controlled | Stop. Choose a fallback: (a) a different phone set or brand list; (b) automation apps such as Tasker/MacroDroid for a narrower use; (c) device-owner provisioning (factory reset, silent permissions); (d) the earlier screen-mirror/remote-control design |

---

# PART 2 — FINAL APPLICATION

> **Do not start Part 2 until Part 1 ends in GO or GO WITH CHANGES.**
> The phases below are the plan **before** Part 1. After Phase 13, I will revise any phase that Part 1 evidence changes and tell you exactly what changed.

### Carry-forward requirements from Part 1 (added 2026-10-29, from Phase 3)

Status words: **CONFIRMED** = observed in our own evidence. **REQUIREMENT** = something Part 2 must do because of a confirmed finding. **HYPOTHESIS** = a proposed fix or cause that has **not** been tested; it must be tested before it is relied on. Nothing below is VERIFIED unless it says so.

| ID | Item | Status | Source |
|---|---|---|---|
| CF-1 | The `charging` flag (`BatteryManager.isCharging`) was false while the battery rose, in seven cases. Part 2 must read `EXTRA_PLUGGED` and `EXTRA_STATUS` and log all three. The fix itself is a HYPOTHESIS until tested (Phase 4+5 logs `plugged` beside `charging` as a free side-observation) | Defect CONFIRMED; fix HYPOTHESIS | Phase 3 audit F-3 |
| CF-2 | After a force stop, pending alarms did not fire (4 runs, 0 of 5) and nothing ran until the app was opened. The agent must detect missing or stale alarms on every launch and re-arm them (REQUIREMENT). The force stop itself was not witnessed | Behaviour CONFIRMED (cause consistent with force stop, not witnessed); requirement follows | Phase 3, C-11 |
| CF-3 | **Missed-alarm detection and recovery.** The Phase 3 WorkManager watchdog ran late (up to about 13 min on Phone A, about 30 min on Phone B beyond its 15-min interval) and its overdue-detection path was never exercised. It is not validated as a timely missed-alarm detector, and the 15-min interval is not proven performance. Part 2 needs a more reliable detection and recovery design (REQUIREMENT). A second exact alarm as a self-check is a design proposal only (HYPOTHESIS, untested); WorkManager may stay as a backstop | Lateness CONFIRMED; design HYPOTHESIS | Phase 3 watchdog results |
| CF-4 | Keep-awake: alarm-wake only, no standing wake lock. Evidence: K1 plugged in, n = 1; K2-U not run, so wake-lock battery cost is unmeasured. Use independent alarms plus a self-check rather than one chain (HYPOTHESIS) | Decision made with limits | Phase 3 item 16 |
| CF-5 | Android-version compatibility. `USE_EXACT_ALARM` is untested on API 31-32; the proposed manifest (declare `SCHEDULE_EXACT_ALARM` with `maxSdkVersion="32"` as well) is a HYPOTHESIS. Phone A's evidence is split between Android 16 and Android 17. Part 2 must be tested on each Android version it supports | Gap CONFIRMED; fix HYPOTHESIS | Phase 3 limitations 4, 7 |
| CF-6 | Restored app data after a reinstall: observed on Phone B. Cause likely Android Auto Backup, **not confirmed**; `allowBackup=false` is a HYPOTHESIS to test. Part 2 enrollment must not trust local state after an install | Observation CONFIRMED; cause HYPOTHESIS | Phase 3 audit 10.6 |
| CF-7 | Deep Doze: exact alarms were on time while the app was on the battery allowlist. That the allowlist is the reason is untested | Observation CONFIRMED; mechanism HYPOTHESIS | Phase 3 C-09 |
| CF-8 | Tooling: log an export-time EVENT row so a chain exported mid-run is not read as MISSING | REQUIREMENT for any Part 2 log | Phase 3 audit F-7 |

## Final Architecture

```
 LAPTOP (Windows/macOS browser)
   Dashboard (React) on Firebase Hosting
        |  login (Firebase Auth), live updates
        v
 FIREBASE ---------------------------------------------+
   Auth | Firestore | Cloud Functions | FCM | Hosting   |
   Firestore: batches, devices, callSchedules,          |
   callEvents, dataSessions, dailyReports,              |
   enrollmentTokens, auditLog                           |
 +------------------------------------------------------+
        ^  schedules down, status/logs up (outbound from phones)
        |
 ANDROID PHONES (own SIM, mobile data)
   Agent: Sync | Scheduler | Call Manager | Auto-Answer |
          Data Engine | Health/Telemetry | Setup Wizard | Local store
   Phone <----- voice calls over carrier network -----> Phone
        |
        v  HTTPS Range downloads
 CLOUDFLARE R2: random-byte test files + manifest
```

Key rules: phones only connect **out**; calls never pass through the cloud; calls only to fleet-directory numbers; one call at a time per phone; kill switch; honest logs. (All subject to change if Part 1 proves otherwise.)

## Technology Stack

| Layer | Choice | Status |
|---|---|---|
| Android agent | Kotlin, native; exact alarms + watchdog; Telecom APIs; WorkManager; Firestore SDK; OkHttp | Core APIs verified in Part 1 |
| Backend | Firebase: Auth, Firestore, Cloud Functions (TypeScript), FCM, Hosting | UNVERIFIED (Part 2 Phase 3) |
| File storage | Cloudflare R2 | Public URL limits tested in Part 1 Phase 8 |
| Dashboard | React + Vite on Firebase Hosting | UNVERIFIED |
| Source control | Git, versioned releases, changelog | — |
| Distribution of agent | Private APK link/QR, one tap per phone | UNVERIFIED |
| Environments | Firebase **test** project and **live** project | — |

I will not add technologies that Part 1 does not require.

---

## Part 2 — Phase 1: Project foundation

> Status: NOT STARTED

**1. Phase objective.** Create the repositories, environments and data model, and apply Part 1 decisions.
**2. What we are building/testing.** Git repo (agent, functions, dashboard, docs), Firebase test and live projects, R2 bucket with final files, final data model and security-rule skeleton.
**3. Why this phase is necessary.** A clean base prevents rework and keeps test and live data separate.
**4. Exact prerequisites.** Part 1 GO. Updated parameter table.
**5. Required hardware.** Laptop.
**6. Required software.** Android Studio, Node.js LTS, Firebase CLI, Git.
**7. Android settings/permissions.** None new.
**8. Files/code that need to be created.** Repo scaffold, `docs/decision-log.md`, `docs/brand-matrix.md`, Firestore schema doc, empty rules file, CI scripts.
**9. Exact step-by-step instructions.** (1) Create repo and folders. (2) Create two Firebase projects. (3) Set a spending alert. (4) Enable Auth and Firestore on test. (5) Apply Part 1 parameters to the schema. (6) Write the rules skeleton. (7) Move test files to the final R2 bucket setup chosen in Part 1.
**10. Expected result.** Empty but working environments.
**11. How I can verify the result.** You can log into the Firebase console of both projects and see the empty collections/rules.
**12. Pass criteria.** Repo, two projects, alert, schema and rules skeleton exist.
**13. Failure criteria.** Missing billing alert or unclear environment separation.
**14. Common problems and troubleshooting.** Billing plan required for Functions; region choice; permissions on the Google account.
**15. Evidence to report.** Screenshots of both projects and the repo tree.
**16. Decision based on the result.** Confirm schema and region.
**17. Must be completed before the next phase.** Foundation approved.

**STOP. Wait for your confirmation before Part 2 Phase 2.**

## Part 2 — Phase 2: Android Agent core

> Status: NOT STARTED

**1. Phase objective.** Build the production agent shell: enrollment, setup wizard, readiness checks, foreground service, local store.
**2. What we are building/testing.** Agent app with QR/code enrollment (against a stub), brand-aware setup wizard using the Part 1 matrix, readiness self-test, local log store.
**3. Why this phase is necessary.** Per-batch setup effort is the biggest recurring cost; the wizard reduces it.
**4. Exact prerequisites.** Phase 1 done.
**5. Required hardware.** 2–3 phones of different brands.
**6. Required software.** Android Studio.
**7. Android settings/permissions.** Everything from the Part 1 Settings Reference that is mandatory.
**8. Files/code that need to be created.** `agent/` modules: Setup, Readiness, Service, LocalStore.
**9. Exact step-by-step instructions.** (1) Port proven Part 1 pieces. (2) Build the wizard screens. (3) Add the self-test (alarm in 1 minute + 5 MB download). (4) Install on test phones and time the setup.
**10. Expected result.** A phone reaches READY only when all checks and the self-test pass.
**11. How I can verify the result.** Readiness screen and self-test results on each phone.
**12. Pass criteria.** READY achieved on every test brand; setup time recorded (target from Part 1).
**13. Failure criteria.** READY shown while a mandatory setting is wrong.
**14. Common problems and troubleshooting.** Settings that cannot be auto-detected need manual confirmation.
**15. Evidence to report.** Screenshots and timings per phone.
**16. Decision based on the result.** Accept setup time or plan a device-provisioning improvement.
**17. Must be completed before the next phase.** Agent shell approved.

**STOP. Wait for your confirmation before Phase 3.**

## Part 2 — Phase 3: Firebase backend

> Status: NOT STARTED

**1. Phase objective.** Build Auth, Firestore rules and Cloud Functions the agent and dashboard depend on.
**2. What we are building/testing.** `enrollDevice`, `offlineChecker`, access rules per role, device credentials, heartbeat writes, FCM nudges.
**3. Why this phase is necessary.** All status, schedules and reports flow through it.
**4. Exact prerequisites.** Phases 1–2.
**5. Required hardware.** 2–3 phones.
**6. Required software.** Firebase CLI, Node.js, emulator suite.
**7. Android settings/permissions.** None new.
**8. Files/code that need to be created.** `functions/`, `firestore.rules`, rules tests.
**9. Exact step-by-step instructions.** (1) Write rules and tests. (2) Implement functions. (3) Run the emulator tests. (4) Deploy to the test project. (5) Enroll a phone for real; confirm it can read only its own data.
**10. Expected result.** A phone enrolls, appears online and cannot read other devices' data.
**11. How I can verify the result.** Firestore console and rules test output.
**12. Pass criteria.** All rule tests pass; heartbeat appears every 5 minutes (value to be validated); a revoked device is rejected.
**13. Failure criteria.** Any cross-device access.
**14. Common problems and troubleshooting.** Quota/billing; clock skew; function cold starts.
**15. Evidence to report.** Test output, screenshots, quota usage.
**16. Decision based on the result.** Confirm heartbeat interval and cost.
**17. Must be completed before the next phase.** Backend approved.

**STOP. Wait for your confirmation before Phase 4.**

## Part 2 — Phase 4: Scheduling and call automation

> Status: NOT STARTED

**1. Phase objective.** Sync schedules to phones and run calls and auto-answer as proven in Part 1.
**2. What we are building/testing.** Schedule sync with offline cache, exact alarms + watchdog, call manager, auto-answer, conflict rules, retries, call events upload.
**3. Why this phase is necessary.** This is the core product behavior.
**4. Exact prerequisites.** Phases 1–3.
**5. Required hardware.** 4 phones (mixed brands).
**6. Required software.** Same.
**7. Android settings/permissions.** As in the Part 1 matrix.
**8. Files/code that need to be created.** Agent Scheduler, CallManager, AutoAnswer, conflict-check function.
**9. Exact step-by-step instructions.** (1) Write schedules in the Firebase console. (2) Verify phones pick them up. (3) Run a day of paired calls. (4) Test offline operation. (5) Test refusal of non-fleet numbers.
**10. Expected result.** Calls run on schedule and are logged to Firestore.
**11. How I can verify the result.** `callEvents` records match both phones' call history.
**12. Pass criteria.** ≥ 95 % success over a day on 4 phones (target to be confirmed by Part 1 data).
**13. Failure criteria.** Missed calls without a logged reason.
**14. Common problems and troubleshooting.** As Part 1 Phases 3–7.
**15. Evidence to report.** Event log export and call histories.
**16. Decision based on the result.** Confirm retry and spacing rules.
**17. Must be completed before the next phase.** Automation proven with schedules from the cloud.

**STOP. Wait for your confirmation before Phase 5.**

## Part 2 — Phase 5: Data engine

> Status: NOT STARTED

**1. Phase objective.** Production data engine using the Part 1 rules.
**2. What we are building/testing.** Manifest-driven chunked downloads, counters (chosen in Part 1), goal/cap/window, cellular binding, reporting to `dataSessions`.
**3. Why this phase is necessary.** It protects the SIM plans and feeds the reports.
**4. Exact prerequisites.** Phases 1–4.
**5. Required hardware.** 4 phones.
**6. Required software.** Same.
**7. Android settings/permissions.** Usage access, background data, service type as decided.
**8. Files/code that need to be created.** `DataEngine`, `DataPlanner`, `dataSessions` writer.
**9. Exact step-by-step instructions.** (1) Port Part 1 downloader. (2) Add planner. (3) Run scaled test, then a full day. (4) Compare with carrier next day.
**10. Expected result.** Each phone reaches the goal, stops, and reports honest numbers.
**11. How I can verify the result.** `dataSessions` versus carrier figure.
**12. Pass criteria.** Within the agreed tolerance; cap never exceeded.
**13. Failure criteria.** Cap crossed or counts disagree.
**14. Common problems and troubleshooting.** As Part 1 Phases 8–11.
**15. Evidence to report.** Session records, carrier screenshots.
**16. Decision based on the result.** Final goal/cap.
**17. Must be completed before the next phase.** Data engine approved.

**STOP. Wait for your confirmation before Phase 6.**

## Part 2 — Phase 6: Dashboard

> Status: NOT STARTED

**1. Phase objective.** The laptop dashboard for operating the system.
**2. What we are building/testing.** Login, live status, fleet directory, batches, per-phone schedule editor with conflict warnings, copy schedule, pause/kill switch, run-now.
**3. Why this phase is necessary.** Operators must schedule 20 phones without the console.
**4. Exact prerequisites.** Phases 1–5.
**5. Required hardware.** Laptop (Windows/macOS), 4+ phones.
**6. Required software.** Node.js, React/Vite, Firebase Hosting.
**7. Android settings/permissions.** None.
**8. Files/code that need to be created.** `dashboard/` screens and components.
**9. Exact step-by-step instructions.** (1) Build screens in the order: status, directory, schedule editor, batches. (2) Deploy to the test project. (3) Schedule phones from the editor. (4) Test conflicts and kill switch.
**10. Expected result.** An operator schedules a phone in under 2 minutes.
**11. How I can verify the result.** Time a new operator doing it.
**12. Pass criteria.** Schedules save and sync; conflicts refused; kill switch stops phones.
**13. Failure criteria.** Stale status; conflicting schedules accepted.
**14. Common problems and troubleshooting.** Listener costs; time zone handling.
**15. Evidence to report.** Screenshots and a timed run.
**16. Decision based on the result.** Usability changes.
**17. Must be completed before the next phase.** Dashboard v1 approved.

**STOP. Wait for your confirmation before Phase 7.**

## Part 2 — Phase 7: Reports, alerts and audit

> Status: NOT STARTED

**1. Phase objective.** Daily reports, CSV export, alerts and the audit log.
**2. What we are building/testing.** `dailyReport` function, report screen, CSV export, alert rules (offline, failed calls, setup regression, data at risk, clock drift, low battery), audit log writer.
**3. Why this phase is necessary.** The owner needs true, verifiable reports.
**4. Exact prerequisites.** Phases 1–6.
**5. Required hardware.** 4+ phones running for several days.
**6. Required software.** Same.
**7. Android settings/permissions.** None new.
**8. Files/code that need to be created.** Functions, report/alert/audit screens.
**9. Exact step-by-step instructions.** (1) Build report function. (2) Compare output with raw logs. (3) Trigger each alert on purpose. (4) Export CSV.
**10. Expected result.** A report that matches raw events and the carrier within tolerance.
**11. How I can verify the result.** Spot-check numbers against logs.
**12. Pass criteria.** Report matches raw logs; each alert fires; edits are audited.
**13. Failure criteria.** Any report number that cannot be traced to a logged event.
**14. Common problems and troubleshooting.** Day boundary and time zones.
**15. Evidence to report.** Report samples and alert screenshots.
**16. Decision based on the result.** Retention defaults.
**17. Must be completed before the next phase.** Reports approved.

**STOP. Wait for your confirmation before Phase 8.**

## Part 2 — Phase 8: Security, hardening and error handling

> Status: NOT STARTED

**1. Phase objective.** Make the system safe and robust.
**2. What we are building/testing.** Rules penetration tests, token revocation, enrollment-code limits, kill switch, retention purge, error handling, brand-specific fixes, update and rollback mechanism for the agent.
**3. Why this phase is necessary.** The system can place calls and use data on many SIMs.
**4. Exact prerequisites.** Phases 1–7.
**5. Required hardware.** Phones of every supported brand.
**6. Required software.** Same.
**7. Android settings/permissions.** Final mandatory list.
**8. Files/code that need to be created.** Security tests, runbooks, `agent-update.md`.
**9. Exact step-by-step instructions.** (1) Run security tests. (2) Reboot/network-drop tests on each brand. (3) Practice an agent update and rollback on two canary phones. (4) Review logging and error messages.
**10. Expected result.** No cross-device access, no calls outside the fleet, clean recovery.
**11. How I can verify the result.** Test results table.
**12. Pass criteria.** All security tests pass; update and rollback rehearsed.
**13. Failure criteria.** Any bypass of the allow-list or revocation.
**14. Common problems and troubleshooting.** Old agent/new schema mismatches.
**15. Evidence to report.** Test results and rehearsal notes.
**16. Decision based on the result.** Go to pilot or fix.
**17. Must be completed before the next phase.** Hardening approved.

**STOP. Wait for your confirmation before Phase 9.**

## Part 2 — Phase 9: Multi-phone pilot

> Status: NOT STARTED

**1. Phase objective.** Run real batches at growing size.
**2. What we are building/testing.** 5 → 10 → 20 phones, a 7-day run, a full batch rotation dry run.
**3. Why this phase is necessary.** Scale exposes problems small tests miss.
**4. Exact prerequisites.** Phases 1–8.
**5. Required hardware.** Up to 20 phones, chargers/hubs.
**6. Required software.** Live-like Firebase project.
**7. Android settings/permissions.** As per matrix.
**8. Files/code that need to be created.** Pilot report template.
**9. Exact step-by-step instructions.** (1) Enroll 5 phones, run 24 hours. (2) Add up to 10, then 20. (3) Run 7 days. (4) Close the batch and enroll a new one, timing each step.
**10. Expected result.** Stable operation and a realistic rotation time.
**11. How I can verify the result.** Daily reports and the rotation timing sheet.
**12. Pass criteria.** Meets the targets confirmed in Part 1 for 7 days; rotation within the agreed time.
**13. Failure criteria.** Repeated unexplained failures or rotation far over target.
**14. Common problems and troubleshooting.** Setup mistakes, brand quirks, router/network limits.
**15. Evidence to report.** Pilot report and reports exports.
**16. Decision based on the result.** Rollout or fix and repeat.
**17. Must be completed before the next phase.** Pilot approved by the owner.

**STOP. Wait for your confirmation before Phase 10.**

## Part 2 — Phase 10: Production rollout

> Status: NOT STARTED

**1. Phase objective.** Go live safely.
**2. What we are building/testing.** Deploy to the live Firebase project, production logins, spending alert, runbooks, first real batch.
**3. Why this phase is necessary.** Separates experiment from operation.
**4. Exact prerequisites.** Phase 9 approved; owner decisions answered.
**5. Required hardware.** The first live batch.
**6. Required software.** Production deployment tools.
**7. Android settings/permissions.** Final list.
**8. Files/code that need to be created.** Runbooks, handover document.
**9. Exact step-by-step instructions.** (1) Deploy. (2) Create logins with two-step for the owner. (3) Enroll the first live batch. (4) Watch the first 48 hours. (5) Hand over to the operator.
**10. Expected result.** A running live batch.
**11. How I can verify the result.** Daily reports; no unexplained alerts.
**12. Pass criteria.** First batch runs to the end and closes cleanly.
**13. Failure criteria.** Data or call limits breached.
**14. Common problems and troubleshooting.** Per-batch setup delays.
**15. Evidence to report.** First-batch final report.
**16. Decision based on the result.** Version 2 candidates (screen view/control, SMS, device-owner provisioning).
**17. Must be completed before the next phase.** None; project in operation.

**STOP. Wait for your confirmation before declaring the project complete.**

---

## Final Integration

- Run the complete flow with one batch: create → enroll → READY → schedule → run → alerts → reports → close.
- Verify the dashboard, backend and agents agree on every number.
- Freeze versions and record them in the changelog.

## Production Testing

- Test plan T1–T14 from the PDF (scheduled call with screen off/locked, auto-answer, unexpected call ignored, conflict refusal, reboot, data off, battery saver, data goal, data accuracy, revoke, non-fleet number, clock drift, report accuracy, batch rotation), each repeated on every supported brand.
- A 7-day soak on the live project with the first real batch.

## Deployment

1. Deploy backend rules and functions to the live project.
2. Deploy the dashboard to Firebase Hosting.
3. Upload the final agent APK to a private download link and QR.
4. Create owner and operator accounts.
5. Enable spending alerts and backups (Firestore export schedule).
6. Enroll the first batch following the operator runbook.

## Rollback Strategy

| Component | Rollback |
|---|---|
| Agent | Reinstall the previous APK on affected phones; server accepts old and new versions |
| Cloud Functions | Redeploy the previous tagged version |
| Firestore rules | Redeploy the previous rules file |
| Dashboard | Roll back to the previous Hosting release |
| Data | Restore from the latest Firestore export |
| Whole system | Kill switch: pause all phones, keep reporting status |

Every rollback is logged in the Decision Log.

## Final Definition of Done

- [ ] Part 1 ended in GO / GO WITH CHANGES and its evidence is archived.
- [ ] 20 phones enrolled, READY, running their own schedules for 7 days.
- [ ] ≥ the agreed call success target, with every failure explained.
- [ ] Each phone reaches its data goal and never crosses the cap.
- [ ] Live status and daily reports match logs and the carrier within tolerance.
- [ ] Calls only to fleet numbers; no cross-device access in security tests.
- [ ] A full batch closed and a new batch enrolled within the agreed time.
- [ ] Update and rollback rehearsed.
- [ ] Runbooks handed to the operator; owner decisions answered.

---

# TESTING CHECKLIST

Mark exactly one box per row. Default is NOT TESTED.

## Part 1

**C-01 FleetPoC builds and installs by cable (Phase 1)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (Marked from your Phase 1 PASS message of 2026-10-08; per-test evidence was not itemised.)

**C-02 FleetPoC installs by sideloading the APK (Phase 1)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (Same note.)

**C-03 Update in place, reset and uninstall work (Phase 1)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (Same note.)

**C-04 Call permissions can be granted and detected (Phase 2)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (Both phones: granted through the dialog, detected RED and GREEN. Revoke shows as RED after an Android restart of the app. Calls themselves are Phase 4. Evidence: phase2-results.md sections B, C.)

**C-05 Battery/autostart/background-data settings can be set and detected (Phase 2)**
- [ ] PASS  - [ ] FAIL  - [x] PARTIAL  - [ ] NOT TESTED
  (Battery and background data set and detected both ways on both phones. Autostart and Samsung "Never auto sleeping apps" cannot be detected by the app and were not recorded.)

**C-06 Foreground service survives 1 hour screen-off (Phase 2)**
- [ ] PASS  - [ ] FAIL  - [x] PARTIAL  - [ ] NOT TESTED
  (Process survived on both phones, same PID in every run. Phone B heartbeat within 120 s. **Phone A heartbeat FAILED without a wake lock: max gaps 575.8 / 462.0 / 439.6 s.** With a wake lock it ran clean in a separate diagnostic; that does not retroactively pass the original test. Carried into Phase 3.)

**C-07 Setup time per phone measured (Phase 2)**
- [ ] PASS  - [ ] FAIL  - [x] PARTIAL  - [ ] NOT TESTED
  (Phone B 19.6 s log-derived from first Fix tap to all-green; no stopwatch; brand-specific manual steps not measured. Phone A: no valid measurement because four items were pre-granted. The 10-minute ESTIMATE stays in the parameter table, to be revised only after a full-setup measurement including manual steps.)

**C-08 Exact alarms on time, screen on/off, plugged in (Phase 3)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (Build 5 grid rows a-f on both phones, build 6 rows a and b on both phones: every batch 100 % within +-30 s; worst drift 2.0 s (build 5) and 0.080 s (build 6). The `charging` flag is unreliable, so "plugged in" rests on battery trend. Evidence: `PHASE3_FINAL_RESULTS.md`, `PHASE3_EVIDENCE_INDEX.md`. Declared 2026-10-29.)

**C-09 Exact alarms in battery saver / unplugged / overnight (Phase 3)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (Battery saver verified in the CSV on both phones; unplugged rows; overnight 48/48 x4 (worst 1.995 s); close spacing 15/15 on both phones. On time in deep Doze (A 40/48, B 21/48 overnight fires) while the app was on the battery allowlist; the allowlist as the cause is untested. Android 17 on Phone A not covered by these results.)

**C-10 Exact-alarm permission route chosen (A or B) (Phase 3)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (**PASS with limitations: Route B (`USE_EXACT_ALARM`) for the tested configuration.** Tested: Phone B, Android 14, fresh install of build 6 (install 2026-10-29 00:03:50; first logged session 00:46:57, Exact alarms GREEN, no Exact alarms tap, five other items RED); build 6 timing on both phones. **Not tested: Android 12/12L (API 31-32); not generalised.** Phone A cannot discriminate the variants. Build 5 manifest unknown. The reinstall restored older app data (cause likely Auto Backup, unconfirmed). OD-4 closed.)

**C-11 Force-stop behavior documented (Phase 3)**
- [x] PASS  - [ ] FAIL  - [ ] PARTIAL  - [ ] NOT TESTED
  (**PASS (documented), with limitations.** Four runs, 0 of 5 alarms fired each time (Phone A x2, Phone B x2); recovery after reopening the app, then recovery batch B2 10/10. Consistent with the reported force-stop action, **not independently witnessed**: the Force stop itself was not captured and the raw `dumpsys alarm` output was not supplied. K1-3 (accidental) is not counted. Part 2 must re-arm alarms on launch.)

**C-12 Alarm → call with screen on (Phase 4)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-13 Alarm → call with screen off, locked, app swiped away (Phase 4)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-14 Automatic hang-up after set length (Phase 4)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-15 Connect timeout / busy handling (Phase 4)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-16 Allow-list refuses non-fleet number (Phase 4)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-17 Dual-SIM call behavior documented (Phase 4)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-18 Auto-answer of an expected call (Phase 5)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-19 Unexpected call ignored (outside window) (Phase 5)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-20 Unexpected caller inside window handled (caller-ID question) (Phase 5)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-21 Receiver safety hang-up works (Phase 5)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-22 Busy/call-waiting and simultaneous-dial behavior documented (Phases 5–6)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-23 Scheduled A→B cycles meet target (Phase 6)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-24 Scheduled B→A cycles meet target (Phase 6)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-25 Survives swipe-away and battery saver with real calls (Phase 7)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-26 Reboot recovery with lock = None (Phase 7)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-27 Reboot behavior with PIN lock documented (Phase 7)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-28 24-hour soak meets target (Phase 7)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-29 Test files generated and hosted; hashes match (Phase 8)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-30 50 MB chunk downloads over mobile data verified (Phase 8)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-31 Resume after interruption (Phase 8)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-32 R2 public URL not throttled (or alternative chosen) (Phase 8)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-33 Device mobile counter readable (Phase 9)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-34 App counter within tolerance of device counter (Phase 9)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-35 Carrier figure compared; unit and delay known (Phase 9)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-36 Other-app data usage detected (Phase 9)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-37 Goal stops downloads (scaled and full) (Phase 10)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-38 Hard cap never crossed, incl. interference (Phase 10)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-39 Download window respected (Phase 10)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-40 Service type survives the long job (Phase 10)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-41 Carrier day boundary known (Phase 10)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-42 Mobile data lost / airplane mode handled (Phase 11)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-43 Phone offline: schedule still runs, logs kept (Phase 11)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-44 Downloads stay on cellular when Wi-Fi is on (Phase 11)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-45 Clock change and low battery behavior documented (Phase 11)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-46 Brand 1 Quick Suite (Phase 12): ______**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-47 Brand 2 Quick Suite (Phase 12): ______**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-48 Cross-brand calls (Phase 12)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-49 Carrier/network limitations recorded (all phases)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**C-50 Go / No-Go decision made (Phase 13)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

## Part 2

**P-01 Foundation: repo, test and live projects, spending alert**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-02 Agent enrollment by QR/code**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-03 Setup wizard and readiness self-test**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-04 Firestore rules: phone sees only its own data**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-05 Heartbeat and offline detection**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-06 Schedule sync with offline cache**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-07 Scheduled calls and auto-answer from cloud schedules**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-08 Conflict checking (dashboard and phone)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-09 Data engine: goal, cap, window, counters**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-10 Dashboard: login, live status**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-11 Dashboard: directory, batches, schedule editor, copy schedule**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-12 Kill switch (one phone and all)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-13 Daily report matches raw logs; CSV export**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-14 Alerts fire (all six types)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-15 Audit log records changes**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-16 Revocation and batch closing**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-17 Security tests (allow-list, tokens, rules)**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-18 Agent update and rollback rehearsal**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-19 Pilot 5 / 10 / 20 phones**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-20 7-day run and batch rotation dry run**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

**P-21 Production deployment and first live batch**
- [ ] PASS  - [ ] FAIL  - [ ] PARTIAL  - [x] NOT TESTED

---

# DECISION LOG

Record every decision here. Add a row after every phase.

| Date | Phase | Test performed | Result | Problem | Decision | Changes required |
|---|---|---|---|---|---|---|
| 2026-10-07 | Planning | Restructured the project into Part 1 (proof of concept) and Part 2 (final app) | Agreed | PDF assumptions not yet proven on real phones | Build nothing from Part 2 until Part 1 ends in GO | This master plan created |
| 2026-10-07 | Planning | Treat PDF numbers as hypotheses | Agreed | Some numbers are doubtful (for example 2 GB = 2,048 MB, 5 % cap margin) | All PDF numbers are ESTIMATES until measured | Parameter table added |
| 2026-10-07 | P1-1 | Phase 1 package delivered | Awaiting your test | Code not compiled by me (no Android SDK reachable) | Build errors, if any, are reported back and fixed before judging the phase | Manifest unchanged in Phase 1; export to Download folder |
| 2026-10-08 | P1-1 | Phase 1 tested by you on real phones | PASS (build, install, device detection, logging, export, second-device test) | None reported | Phase 1 code on GitHub is the baseline; not to be changed or re-committed | Baseline tagged `phase1-verified`; Phase 2 work goes on branch `phase2-readiness` |
| 2026-10-09 | P1-2 | Phase 2 service test, run 1 on both phones (unplugged at start, some screen-on moments) | Phone A: alive, same PID, 25 ticks, 6 gaps >120 s, stall ≥611 s. Phone B: alive, 56 ticks, max gap 98.2 s | A fails the 2-minute gap criterion; B meets it | Runs not clean (charging=false at start) so a clean re-test was requested | Re-test on charger, hands off |
| 2026-10-10 | P1-2 | Phase 2 service test, run 2 on both phones (charging=true at start, hands off) | Phone A: alive, 21 ticks, 9 gaps >120 s, max 462 s, stall about 49 min. Phone B: alive, 59 ticks, max gap 86.0 s | A fails again on the charger; charger and 5G are not the cause. B meets the criterion. Special grants (4 of 7 items) were pre-granted on reruns, so setup times from reruns are invalid; B's first run log shows 47.8 s from app open to all-green and 19.6 s from first Fix tap to all-green (the plan's definition; corrected 2026-10-11) | Verdict stays with the user. Diagnostic build 2.1-diag approved: instrumentation + wake-lock switch, Phone A only | New files: none; FleetService.kt and MainActivity.kt replaced; WAKE_LOCK added to manifest for the diagnostic only |
| 2026-10-08 | P1-2 | Phase 2 package delivered | Awaiting your test | Code not compiled by me; service-timer behaviour under CPU sleep unknown (no wake lock by design) | Foreground type `specialUse` for the test only; 10-minute setup ESTIMATE stays until measured | New files: ReadinessChecker.kt, SettingsLinks.kt, FleetService.kt; MainActivity.kt and manifest extended |
| 2026-10-11 | P1-2 → P1-3 | Phase 2 evidence review of both phones' logs and screenshots; Phase 3 plan change proposed and approved by user | Review verdict PARTIAL. Phone A heartbeat FAILED in 3 of 3 no-wake-lock runs (max 575.8 s / 462 s / 439.6 s); with wake lock 64/64 on time. Phone B met the criterion. Readiness 7/7 GREEN on both. Flip-back verified for one item on one phone only | Mechanism (CPU suspend) is a HYPOTHESIS (LIKELY). Flip-back coverage and a Phone A setup time are still open. Phone A grant paths undocumented (4 items pre-granted) | Phase 3 test plan extended with a keep-awake test (K1/K2/K3) and `WAKE_LOCK` permission. Phase 3 prerequisite relaxed to "Phase 2 PASS or PARTIAL accepted by user". Phase 2 final closure waits for the flip-back results. Phase 3 not started | Master plan Phase 3 amended (this row). No code changed. Phase 1 baseline untouched |
| 2026-10-11 | Planning | User deadline: complete within 30 days (Day 30 = 2026-11-10). Option A chosen | Schedule drafted in `PHONE_FLEET_30_DAY_SCHEDULE.md` | Full plan (Part 1 + Part 2 + 20-phone rotation) does not fit 30 days serially: ESTIMATE, no timing data past Phase 2 | "Complete" redefined as: Part 1 done with GO; agent + dashboard + daily report working on the 2 test phones; 7-day unattended run. Merged phases 4+5 and 8+9+10 (all original criteria kept, separate verdict lines). Phase 12 narrowed to brands in use. Overlap allowed: next package may be delivered during a long run (not tested before a verdict); non-Android Part 2 work (Firebase, rules, dashboard on mock data) may proceed in parallel. Row of 2026-10-07 "build nothing from Part 2 until Part 1 ends in GO" narrowed accordingly | Phase 3 still needs "Start Phase 3" from user. No code changed |
| 2026-10-11 | P1-2 | Flip-back of all seven readiness items on both phones (logs L-FA, L-FB) and user acceptance of the Phase 2 verdict | All 7 items detected RED then GREEN on both phones; final `ALL 7 ITEMS GREEN` on both. Phone calls, notifications, exact alarms went RED only after Android restarted the app (first-seen); battery, background data, usage access, overlay went RED live | **Phase 2 closed as PARTIAL, accepted by user.** Phone A heartbeat failure (no wake lock) stays documented; not retroactively passed by the wake-lock diagnostic. Setup time: B 19.6 s log-derived, A not valid, no stopwatch | Revoking a runtime permission or exact alarms restarts the app, so a running agent must re-check readiness on every start. The "Open settings page" button on a GREEN phone row opens no page (Part 2 fix: link to App info). Background-data status 2 never exercised. Phone B header now shows Developer options / USB debugging OFF | Phase 2 status and C-04..C-07 updated. On-screen settings paths still not received. Phase 3 package requested by user |
| 2026-10-11 | P1-3 | Phase 3 package built and delivered (guide, AlarmStore/Scheduler/Receiver, KeepAwakeService K2, WatchdogWorker, MainActivity, manifest additions, results sheet, analysis script) | Package only. No test run. Code not compiled (no Android SDK in my sandbox). Analysis script run on an invented CSV only | User message was cut off after "covering", so scope = whole Phase 3 section + K1/K2/K3. Settings-path text not received | Built exactly to master plan Phase 3 + 2026-10-11 amendment. Added assumptions: rows d/e/f plugged in; K tests plugged in (so wake-lock battery cost needs the optional unplugged K2-U run); Variant B tested last, after uninstall; watchdog run alone | Waiting for the user to say "Start Phase 3" and report results. Phase 1 baseline untouched |
| 2026-10-21 | P1-3 | Independent audit of the Phase 3 evidence (24 CSVs, 24 logs, 41 screenshots, review package) | Core alarm and keep-awake results confirmed; the user's report corrected in both directions; verdict recommended PARTIAL | Variant B had no evidence; force-stop runs mislabelled and unwitnessed; `charging` flag unreliable; Phase 3 verdict 6 days behind the 2026-10-15 plan | PARTIAL kept until Variant B and force-stop evidence existed | `PHASE3_AUDIT.md` sections 1-7 |
| 2026-10-26 to 2026-10-28 | P1-3 | Variant B round: six timing batches, then build 6 (`versionCode 6`, `USE_EXACT_ALARM`) installed in place on both phones; build 6 rows a and b on both phones; `aapt` check of the APK | Six build 5 batches 10/10; build 6: 4 of 4 batches 10/10, worst drift 0.080 s; APK declares `USE_EXACT_ALARM` only | The first "Variant B" runs were build 5 (version number not bumped), so not attributable; in-place updates and Clear-data starts are not fresh installs | Results are attributed to the build in the log header. Build bumped to 6 | `PHASE3_AUDIT.md` sections 8-9 |
| 2026-10-27 to 2026-10-29 | P1-3 | Force stop x4 (A x2, B x2), recovery batch B2, accidental K1-3, Phone B uninstall and reinstall, `dumpsys package`, first-seen log | Force stop 0/5 x4; B2 10/10 (worst 41 ms); K1-3 17 of 17 due fired (partial, not counted). Phone B install 00:03:50, first logged session 00:46:57: Exact alarms GREEN, five other items RED, no Exact alarms tap | Force stop not captured and raw `dumpsys alarm` not supplied; exported log held restored Oct 27 data and no Oct 28 lines (cause likely Auto Backup, unconfirmed); Phone A went from Android 16 to 17; Route B untested on API 31-32 | Route B chosen for the tested configuration; keep-awake: alarm-wake only; WorkManager not usable as a miss detector | `PHASE3_AUDIT.md` sections 10-11 |
| 2026-10-29 | P1-3 | **Phase 3 verdict** | **PASS with limitations (declared by the user)**. C-08, C-09, C-10, C-11 = PASS | Ten limitations (Phase 3 result block). Phase 2 carry-overs still open | OD-4 closed. Phase 2 stays PARTIAL. Phase 4 not started | This plan and `PHONE_FLEET_30_DAY_SCHEDULE.md` updated; `PHASE3_FINAL_RESULTS.md` and `PHASE3_EVIDENCE_INDEX.md` revision 2 |
| 2026-10-29 | Planning | Schedule checked against its own checkpoints W1 (Oct 18) and W2 (Oct 25) | Both missed: Phase 3 verdict came on Day 18, not Day 4; Phases 4 to 7 not started | On the schedule's own durations (ESTIMATE) the 7-day run could not start before about Nov 18 and Day 30 would move to about Nov 25; no cut line touches that path | Cut lines 1-2 active per the W1/W2 rule. **Re-baseline decision left to the user** | `PHONE_FLEET_30_DAY_SCHEDULE.md` section 10 |
| 2026-10-29 | Planning | **User decisions on the schedule and Phase 4+5** (after reviewing the updated plan and schedule) | R1 chosen: full scope kept, Day 30 re-baselined to about Nov 25 **ESTIMATE, not a commitment**. Cut lines 1-2 retained, 3-4 not invoked. Firebase, billing alert, R2 and parallel Part 2 work: status **UNKNOWN** until you confirm. 30 s call-start target: PROVISIONAL. Watchdog interval: NOT VALIDATED. Git untouched. Phase 3 limitations carried forward, no tests repeated | None of the cut lines recovers time on the Part 1 critical path (they affect parallel Part 2 work only) | Phase 3 PASS with limitations accepted again; Phase 2 stays PARTIAL; Phase 4+5 package authorised for **preparation only** | Plan and schedule updated; Part 2 carry-forward table CF-1 to CF-8 added; parameter rows annotated; no acceptance criterion changed |
| 2026-10-29 | P1-4/5 | Phase 4+5 package prepared (`fleetpoc-phase45/`: guide, 11 new + 1 modified Kotlin source files plus manifest additions, analyzer script, results sheet, 2 invented-data test CSVs for the script) | Written; type-checked only (Kotlin compiler vs Android 14 framework jar with AndroidX stand-ins, 0 errors) - NOT a Gradle build; not tested on a phone; not authorised | Design findings recorded before any test: Phone A probably cannot see when B answers (call length is measured from dial); the connect timeout cannot be tested as written; Phase 4 step 6 needs a third phone or number; T1 wording is ambiguous | No criterion changed; each interpretation is listed in the guide section "What I had to interpret" for your confirmation. Phase 4 starts only when you authorise it; Phase 5 only after the Phase 4 verdict and a separate authorisation | None to Phase 3 source; new files only. Manifest additions listed in the guide |
| | | | | | | |

## Open decisions (to be closed by evidence)

| ID | Question | Closed in | Status |
|---|---|---|---|
| OD-1 | Which counter governs the cap (app wire bytes or device counter)? | P1-9 | Open |
| OD-2 | R2 public URL, custom domain, or signed URLs? | P1-8 / Part 2 | Open |
| OD-3 | Foreground service type for the long download job | P1-10 | Open |
| OD-4 | Exact-alarm permission route (manual toggle vs auto-granted) | P1-3 | **Closed 2026-10-29** for the tested configuration: Route B (`USE_EXACT_ALARM`). Android 12/12L (API 31-32) untested |
| OD-5 | Auto-answer rule: caller ID or time window only | P1-5 | Open |
| OD-6 | Screen lock policy (None required for reboot recovery?) | P1-7 | Open |
| OD-7 | Final goal and cap numbers | P1-9 / P1-10 | Open |
| OD-8 | Accept per-batch manual setup effort, or fund device-owner provisioning later | P1-12 / Part 2 Phase 10 | Open |
| OD-9 | Owner confirms carrier terms allow automated own-SIM calls and about 2 GB/day | Before Part 2 | Open |
| OD-10 | Firebase project, billing alert, Cloudflare R2 account, parallel Part 2 work: do they exist? | Owner confirmation | **UNKNOWN** (no evidence on record; recorded as unknown until you confirm, 2026-10-29) |
| OD-11 | Day-30 date | Schedule 10.4 | **Closed 2026-10-29: R1**, about Nov 25, ESTIMATE, not a commitment, revised as phase durations become known |
| OD-12 | Phase 4+5 interpretations (call length measured from dial; T1 per screen state; step 6 needs a third phone or number; T5-T8 repeat counts) | Review of the Phase 4+5 package | Open, awaiting your review |

---

*End of master plan. Execution starts only when you say: "Start Part 1 → Phase 1."*
