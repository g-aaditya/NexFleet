# Part 1 — Phase 2: Phone preparation, permissions and readiness checks

**Status: READY TO RUN. Nothing in this phase has been tested yet. Every API behaviour below is THEORETICAL until you test it on your phones.**

> **Honest warning 1 — the code is not compiled.** This sandbox has no Android SDK. The four Kotlin files and the manifest blocks were written but never built. Phase 1 compiled on your side after the same situation, but do not assume Phase 2 will. If Android Studio shows a red error, copy the **exact text** to me. A clean build is part of what this phase tests.
>
> **Honest warning 2 — your original 16-step list is gone.** When our conversation was compacted, the exact numbered list from your Phase 2 request was lost and I cannot recover it word for word. I built the sequence from the **master plan's Phase 2 steps 1–9, in the same order, nothing removed**. The table below shows where each master-plan step sits. If your 16-step list differs, paste it and I will align this guide before you start.

Labels used: **THEORETICAL** = should work, not tried by us. **UNVERIFIED** = not tested yet. **VERIFIED** = passed on our phones (nothing is VERIFIED in this phase until you report). **ESTIMATE** = a number we guessed.

---

## Where each master-plan step sits in this guide

| Master plan step | Guide step |
|---|---|
| 1. Build and install the Phase 2 version on Phone A | Part A (laptop) + B1 |
| 2. Open Readiness, note the red items | B2 |
| 3. Stopwatch, tap Fix on each red item, write down menu path and surprises | B3 |
| 4. Greyed-out toggle → Allow restricted settings | B3 (box inside) |
| 5. Stop the stopwatch when everything is green | B4 |
| 6. Start the foreground service, confirm the notification | B5 |
| 7. Screen off one hour on the charger, check the log | B6, B7 |
| 8. Repeat 1–7 on Phone B | Part C |
| 9. Try to break it: Battery back to Optimized, reopen Readiness | B8 |

---

## Decisions I made that you should know about (not hidden)

| # | What | Why | Your option |
|---|---|---|---|
| D1 | The foreground service uses type **specialUse**. | Android 14+ forces every foreground service to declare a type. Some types (for example `dataSync`) are time-limited on recent Android (LIKELY). `specialUse` has no such limit as far as I know (LIKELY). The final type is open question OQ-14 and is **not** settled here. | Tell me if you want another type tested. |
| D2 | **No wake lock.** The master plan's permission list has none, so I did not add `WAKE_LOCK`. | A timer inside a service can run late while the CPU sleeps, even if the service is alive. Each log line records the real gap and the process id, so we can tell "killed" from "late". | If the result is "alive but late", I will propose a re-run with a wake lock as a **NEEDS CHANGE**, not silently. |
| D3 | The service does **not** restart itself after a kill (`START_NOT_STICKY`). | A silent restart would hide a kill. For this test a kill must be visible. | none |
| D4 | I classed **Display over other apps** as *fallback / not required*; the other six items as *required*. | The master plan calls it a fallback. It does not say which items are "required". | Override in your verdict if you disagree. |
| D5 | The "flip it back and the app notices" test is done for **all seven** items, not only Battery. | The master plan's pass criterion says "each state is detected correctly (flip it back and the app notices)". Step 9 only names Battery. | none, it is inside B8 |
| D6 | These cannot be detected by the app: brand autostart, Samsung "Never auto sleeping apps", Xiaomi/Oppo/Vivo background layers, "lock in Recents", whether "Allow restricted settings" was used. | Android gives apps no way to read them (LIKELY). They are **manual** items you record in the results sheet. | none |
| D7 | I recommend installing the Phase 2 build on both phones by **sideloading the APK** (Phase 1 Method B), after uninstalling the Phase 1 copy. | The real fleet will not use USB debugging. The "restricted settings" lock is expected mostly on sideloaded apps (LIKELY), and a sideloaded install gives a realistic setup time. | Use cable install (Method A) if sideloading fails. Write down which you used. |
| D8 | Version number goes up to `2.0-phase2` (code 3). | So exported logs show which build produced them. | none |

---

## 1. Phase objective

Find out exactly which permissions and settings the final agent needs, how each is granted on each phone, whether the app can detect each one's state, and how long preparing a phone takes. (Answers OQ-6 and OQ-16.)

## 2. What we are building / testing

The FleetPoC app gets a **Readiness screen** with live RED/GREEN for:

1. Phone-call permissions
2. Notifications
3. Exact alarms
4. Battery unrestricted
5. Background data
6. Usage access
7. Display over other apps (fallback)

Each item has a **Fix** button that opens the right Android page. Below it is a **foreground service** (Start/Stop) that writes one log line per minute. We test whether it survives **1 hour with the screen off**.

The Phase 1 parts (device information, log viewer, three buttons) stay as they were.

## 3. Why this phase is necessary

Wrong or missing settings cause most later failures (alarms late, calls not placed, service killed). This phase gives the real manual setup cost per phone, which replaces the 10-minute ESTIMATE.

## 4. Exact prerequisites

- Phase 1 is PASS (you confirmed).
- SIMs inserted **and active** in both phones. On the FleetPoC screen, "Default SIM state" should say `READY`.
- Both phones charged, with a charger and cable each.
- You know each phone's unlock method.

## 5. Required hardware

Phone A, Phone B, laptop, one charger per phone (for the 1-hour test), the USB data cable.

## 6. Required software

Android Studio and Git (as Phase 1), plus a stopwatch (the phone's clock app is fine, **but use a different device than the phone under test**, for example the laptop or a second phone's stopwatch).

## 7. Android settings / permissions

### 7a. What goes into the manifest, and why

| Permission | Type | Why it is added | When the final agent uses it |
|---|---|---|---|
| `CALL_PHONE` | Runtime (dialog) | Place a call without opening the dialer. | Phase 4 |
| `ANSWER_PHONE_CALLS` | Runtime (dialog) | Accept an incoming call automatically. | Phase 5 |
| `READ_PHONE_STATE` | Runtime (dialog) | See whether the phone is ringing, in a call, or idle. | Phases 4–6 |
| `POST_NOTIFICATIONS` | Runtime (dialog, Android 13+) | A foreground service must show a notification. Without this permission the notification is hidden. | now |
| `SCHEDULE_EXACT_ALARM` | Special access (toggle in Settings) | Lets the app set alarms that fire at the exact minute. Android 14+ does not grant it by default (LIKELY). | Phase 3 |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | Normal (no dialog) | Lets the app ask "allow always running in the background?". Without it the Fix button cannot open that dialog. | now |
| `PACKAGE_USAGE_STATS` | Special access (toggle in Settings) | Read the phone's data-usage counters (counter layer C in Phase 9). A normal permission dialog cannot grant it. | Phase 9 |
| `SYSTEM_ALERT_WINDOW` | Special access (toggle in Settings) | Fallback: apps with this can start screens from the background, which may help with call screens. Only needed if Phases 4–5 show a problem. | fallback |
| `FOREGROUND_SERVICE` | Normal | Required to run any foreground service. | now |
| `FOREGROUND_SERVICE_SPECIAL_USE` | Normal | Required by Android 14+ for the `specialUse` service type (decision D1). | now |

Not added on purpose: `WAKE_LOCK` (decision D2), `USE_EXACT_ALARM` (tested in Phase 3), storage permissions (Phase 1 export needs none).

### 7b. What YOU switch on in the phone during the test

The Fix buttons do this. The brand table in section 9 gives the manual paths if a button opens the wrong page. **Developer options and USB debugging stay as in Phase 1** (you can leave them on; they are not part of this test).

---

## 8. Files / code that need to be created

All files are in the folder you received next to this guide: `fleetpoc-phase2/src/`.

| File | New or changed | Location in the project | What it does |
|---|---|---|---|
| `ReadinessChecker.kt` | **New** | `app/src/main/java/com/fleetpoc/test/` | Reads the state of the seven items. Changes nothing. |
| `SettingsLinks.kt` | **New** | same folder | Opens the Android settings page for an item. |
| `FleetService.kt` | **New** | same folder | The foreground service. Logs one line per minute. |
| `MainActivity.kt` | **Changed** (replace whole file) | same folder | Phase 1 screen + Readiness section + service buttons. |
| `AndroidManifest.xml` | **Changed** (two blocks added) | `app/src/main/` | Permissions and the service. File: `AndroidManifest-additions.xml` shows the blocks. |
| `app/build.gradle.kts` | **Changed** (two numbers) | `app/` | Version number. |
| `phase2-results.md` | New (your answer sheet) | anywhere | You fill it in. |

`LogStore.kt` and `DeviceInfo.kt` are **not touched**.

---

## 9. Step-by-step instructions

### PART A — Prepare the code on the laptop

**A1. Protect the Phase 1 baseline (Git).**

Recommendation: **use a new branch plus a tag.** The tag marks the exact verified Phase 1 state forever. The branch holds all Phase 2 work, so the baseline on GitHub cannot be changed by accident. A tag is not a commit, so this respects "no new Phase 1 commit".

1. Open the FleetPoC project in Android Studio (**File → Open Recent → FleetPoC**).
2. Open the terminal: bottom-left **Terminal** tab (or **View → Tool Windows → Terminal**).
3. Run these one at a time:
   ```
   git status
   ```
   Expected: `nothing to commit, working tree clean`. **If it lists changed files, STOP and paste the output to me. Do not commit them as Phase 1.**
   ```
   git log --oneline -3
   ```
   Write down the top line's short code (this is the Phase 1 baseline).
   ```
   git remote -v
   ```
   Expected: your GitHub address twice (fetch/push).
   ```
   git tag phase1-verified
   git push origin phase1-verified
   git switch -c phase2-readiness
   ```
   (If `git switch` is not recognised, use `git checkout -b phase2-readiness`.)
4. Check: the bottom-right corner of Android Studio (or the top bar) shows **phase2-readiness**.

You will make Phase 2 commits on this branch only. **Do not merge it into the main branch yet.** That decision comes after your verdict.

**A2. Add the three new files.**

1. Left **Project** panel: switch the dropdown at its top from "Android" to **Project**. Open `app` → `src` → `main` → `java` → `com.fleetpoc.test`.
2. Right-click the folder `com.fleetpoc.test` → **New → Kotlin Class/File**. Type `ReadinessChecker`. In the list that appears choose **File**. Press Enter.
3. The file opens. Select all (Ctrl+A / Cmd+A), delete, paste the contents of my `ReadinessChecker.kt`. The first line must be `package com.fleetpoc.test`.
4. Repeat for `SettingsLinks` and `FleetService`.

**A3. Replace `MainActivity.kt`.**

1. Double-click `MainActivity.kt`. Select all, delete, paste my `MainActivity.kt`.
2. Safety check against your baseline: right-click the file tab → **Git → Show Diff** (or top menu **Git → Compare with the Same Repository Version**). The changes should be **additions** (green/blue) plus the two changed text lines (title and subtitle). Everything under the comment `// ----- Phase 1 code below (unchanged) -----` should show **no change**. If lines inside that part are marked as changed, tell me. Your baseline may differ from what I delivered.

**A4. Edit `AndroidManifest.xml`.**

1. Open `app/src/main/AndroidManifest.xml`.
2. Look at the first tag, `<manifest ...>`. It must contain `xmlns:tools="http://schemas.android.com/tools"`. If it does not, add it after the `xmlns:android=...` part.
3. **BLOCK 1** (all the `<uses-permission ...>` lines, copied from `AndroidManifest-additions.xml`): paste directly **under** the `<manifest ...>` tag and **above** the `<application` line.
4. **BLOCK 2** (the `<service ...> ... </service>`): paste inside `<application>`, directly **below** the closing `</activity>` line and above `</application>`.
5. The file should look like this shape (your template's attributes may differ, leave those alone):
   ```
   <manifest ... xmlns:tools="...">

       <uses-permission .../>      (the ten lines)

       <application ...>
           <activity ...> ... </activity>

           <service ...>
               <property .../>
           </service>
       </application>
   </manifest>
   ```

**A5. Version number.**

1. Open `app/build.gradle.kts`. Find `versionCode = ` and `versionName = ` inside `defaultConfig { }`.
2. Set `versionCode = 3` and `versionName = "2.0-phase2"`. (The code must be higher than what is installed.)
3. In the same file look at `compileSdk`. It must be **34 or higher**. If it says 33 or lower, tell me before changing it.
4. Click **Sync Now** in the yellow bar (or **File → Sync Project with Gradle Files**).

**A6. Build the APK.**

1. **Build → Generate App Bundles or APKs → Generate APKs** (older Android Studio: **Build → Build Bundle(s)/APK(s) → Build APK(s)**).
2. Click **locate** in the bottom-right notification. File: `app/build/outputs/apk/debug/app-debug.apk`.
3. **If there are red errors:** do not fix by guessing. Copy the exact text (Build tab, bottom) and send it to me.

**A7. Save a checkpoint.** Only when the build succeeded:
```
git add .
git commit -m "Phase 2: readiness screen and foreground service (built, not yet tested)"
```
Check the branch name in the bottom-right corner first: it must say `phase2-readiness`, not the main branch.

---

### PART B — Phone A

Have ready: stopwatch (on another device), a notepad, the charger.

**B1. Install the Phase 2 build (master step 1).**

1. On Phone A: **Settings → Apps → FleetPoC → Uninstall.** This removes the Phase 1 copy so every permission starts clean. (You already exported the Phase 1 log in Phase 1.)
2. Copy `app-debug.apk` to the phone's Download folder (USB cable, File transfer mode) and open it from **Files → Download** (Phase 1 Method B). Allow "install unknown apps" for Files if asked. Play Protect: **More details → Install anyway.**
   If sideloading fails on this phone, use the cable install (Phase 1 Method A) and **write that down**.
3. Tap **Open**. Write down in the sheet: install method used.

**B2. Open Readiness and note the red items (master step 2).**

1. The FleetPoC screen opens. Scroll down to **Readiness (live)**.
2. Write down which items are RED and which are already GREEN. **EXPECTED (THEORETICAL)** on a fresh install: RED for Phone-call permissions, Notifications (Android 13+), Battery unrestricted, Usage access, Display over other apps; Background data usually GREEN; Exact alarms RED on Android 14+, GREEN on Android 12–13.
3. Take no screenshot yet. The log in the app also records this (lines starting `Readiness:`).

**B3. Stopwatch — fix every red item (master steps 3–4).**

1. **Start the stopwatch** and tap **Fix** on the first red item.
2. For each red item: tap **Fix** → grant it → come back to FleetPoC (Back button) → the row must turn GREEN by itself. (If it does not, tap **Refresh readiness**. Note it as a surprise.)
3. While doing this, jot a **short** note per item: the pages you passed through, any warning, any hidden toggle. Keep the stopwatch running while you write short notes. Write the full paths afterwards.

What each Fix should do (EXPECTED, THEORETICAL):

| Item | Fix opens | What you do |
|---|---|---|
| Phone-call permissions | Android permission dialogs (up to 3) | Tap **Allow** each time. If Android stops showing the dialog, you are sent to App info: **Permissions → Phone → Allow**. |
| Notifications | A dialog (Android 13+), or the app's notification settings | **Allow** / switch notifications on. |
| Exact alarms | Alarms & reminders page | Switch **Allow setting alarms and reminders** on. |
| Battery unrestricted | A dialog "Allow app to always run in background?" | Tap **Allow**. |
| Background data | Unrestricted data usage page | Switch FleetPoC on. Already GREEN if Data Saver is off. |
| Usage access | Usage access page | Tap **FleetPoC** → switch **Allow usage access** on. |
| Display over other apps | Display over other apps page | Tap **FleetPoC** → switch **Allow display over other apps** on. |

> **If a toggle is greyed out or shows "Restricted setting" (master step 4):** go to **Settings → Apps → FleetPoC**, tap **⋮** (three dots, top right) → **Allow restricted settings** → confirm with your PIN/fingerprint → go back and try Fix again. This menu item appears only after Android has blocked something once. Write down which item was blocked and how you installed the app.

Brand paths if a Fix button opens the wrong page (from the master plan's Settings Reference; **verify on your phone, menu names change**):

| Item | Stock (Pixel, Motorola) | Samsung | Xiaomi / Redmi / Poco | Oppo / Realme / OnePlus | Vivo / iQOO |
|---|---|---|---|---|---|
| Notifications | App info → Notifications | same | same | same | same |
| Exact alarms | Settings → Apps → Special app access → Alarms & reminders | same | same | same | same |
| Battery unrestricted | App info → App battery usage → Unrestricted | App info → Battery → Unrestricted | App info → Battery saver → No restrictions | App info → Battery usage → Allow background activity | Settings → Battery → Background power consumption → Allow high |
| Background data | Network → Data Saver off; App info → Mobile data → Background data + Unrestricted data | Connections → Data usage → Data saver off; app Mobile data → allow background | Connection & sharing → Data usage → Data saver off; app → data restrictions off | Data saver off; app → allow background data | Data saver off; app → allow background data |
| Usage access | Special app access → Usage access | Special access → Usage data access | Special permissions → Usage access | Special app access → Usage access | Special app access → Usage access |
| Display over other apps | Special app access → Display over other apps (**GUESSING**: not in the master plan table; verify) | Special access → Appear on top (**GUESSING**) | App info → Other permissions → Display pop-up windows / Display over other apps (**GUESSING**) | Special app access → Display over other apps (**GUESSING**) | Special app access → Display over other apps (**GUESSING**) |

**B4. Stop the stopwatch (master step 5).**

1. When **Green: 7 of 7** is shown, stop the stopwatch. Write the time in the sheet (minutes and seconds). This is the **setup time** for this phone.
2. If an item will **not** go green (for example it cannot be granted), stop the stopwatch anyway, note which item and why, and write "NOT GRANTABLE" in the sheet. Do not hunt for more than about 10 extra minutes.
3. **Screenshot:** capture the Readiness section showing all rows and "Green: 7 of 7". If it does not fit one screen, take two screenshots, or use the phone's scrolling-screenshot option.
4. The log also holds a line `Readiness: ALL 7 ITEMS GREEN` with a timestamp. This cross-checks your stopwatch.

**B5. Start the foreground service (master step 6).**

1. Plug Phone A into its **charger**.
2. In FleetPoC, scroll to **Foreground service (1-hour test)** and tap **Start service**.
3. Within a few seconds the status line should say `RUNNING since HH:MM:SS - ticks so far: 1`. Pull down the notification shade: a notification **"FleetPoC service running"** must be visible.
4. Note the clock time. In the log (tap **Refresh log view**) you should see `SERVICE started ... charging=true` and `SERVICE tick #1`. If `charging=false`, plug in the charger and restart the service (Stop, then Start).

**B6. Screen off for one hour (master step 7).**

1. Press the power button once to turn the screen **off**. Leave the phone on the charger, untouched.
2. Start a 60-minute timer on another device.
3. During the hour **do not**: unlock the phone, open FleetPoC, swipe FleetPoC out of Recents, unplug the charger, switch Airplane mode on, or change any setting. These would spoil the test.
4. *Optional time saver (the master plan runs the phones one after the other):* you may do Phone B's setup steps (B1–B4) during this hour. Do not touch Phone A, and give Phone B its own stopwatch. If you prefer the master plan's strict order, just wait.

**B7. Check the result.**

1. After 60 minutes: wake the phone, check the notification **is still there** (write yes/no).
2. Open FleetPoC (do not stop the service yet). The status line should say RUNNING, ticks about 60.
3. Tap **Export log (to Downloads folder)**. Note the file name. Copy it to the laptop (USB, File transfer mode) or send it to yourself.
4. Look at the `SERVICE tick` lines in that file:
   - About **60** tick lines (59–62 is fine).
   - Each line has `gap=NN.Ns`. **Every gap must be 120.0 s or less.**
   - `pid=` should be the **same number** on every line.
   - Most lines should show `screen=off`.
   You do not need to count by hand: send me the file and I will count and measure. Please still record what you see in the sheet.
5. Tap **Stop service**. The log should show `SERVICE stopped (onDestroy) ... after N ticks`.

**What counts:**

| What you see | Meaning |
|---|---|
| ~60 ticks, all gaps ≤ 120 s, same pid | Service survived. Good. |
| Tick lines stop before the hour ends, notification gone | **Killed.** FAIL for this attempt. See troubleshooting. |
| Same pid, tick numbers continue, but some gap > 120 s | **Alive but late** (the timer was delayed). This is neither the pass nor the failure wording of the master plan. Report it as **PARTIAL** with the numbers. I will propose what to do (decision D2). |
| Different pid appears | The process died and started again. Treat as killed. |

**B8. Try to break it (master step 9, plus decision D5).**

Do this **after** the service test, with the service **stopped** (revoking a permission can close the app, which would end a running service).

1. **Battery (the master plan's step).** Open **Settings → Apps → FleetPoC → Battery (App battery usage)** and set it back to **Optimized**. Open FleetPoC (it resumes by itself). The Battery row must turn **RED**. Write down YES/NO.
2. **The other six (decision D5).** For each one, switch it off the way you switched it on, then reopen FleetPoC and see whether that row turns RED. If the app closes when you turn off a permission, that is normal (Android does this). Reopen it.
   - Phone-call permissions: App info → Permissions → Phone → Don't allow
   - Notifications: App info → Notifications → off
   - Exact alarms: Special app access → Alarms & reminders → FleetPoC off
   - Background data: App info → Mobile data → Background data off (or turn Data Saver on and make sure FleetPoC is not exempt). Write down which one you used.
   - Usage access: Special app access → Usage access → FleetPoC off
   - Display over other apps: Special app access → Display over other apps → FleetPoC off
3. Record YES/NO per item: "did the row turn RED?". A NO means **the app cannot detect that setting** (failure criterion).
4. Restore: use Fix to make all seven GREEN again.

---

### PART C — Phone B

Repeat **B1 to B8** on Phone B exactly. Use its own stopwatch time, notes, screenshot and exported log. Write down **different** paths or surprises compared with Phone A. They are the point of testing a second brand.

---

### PART D — Manual items the app cannot see (decision D6)

Do these **only if** the service was killed or its ticks were far late. They are not part of the master plan's first run; they are its troubleshooting list.

Apply them one group at a time and rerun the 1-hour test after each group. Write down which group made the difference.

| Group | Stock | Samsung | Xiaomi / Redmi / Poco | Oppo / Realme / OnePlus | Vivo / iQOO |
|---|---|---|---|---|---|
| Autostart / never sleeping | none | App info → Battery → Background usage limits → **Never auto sleeping apps** → add FleetPoC | Apps → Permissions → **Autostart** → on | App info → **Auto launch** → on | Apps → **Autostart** → on |
| Lock in Recents | n/a | Recents → tap app icon → **Keep open** | Recents → long-press card → lock | Recents → ⋮ → Lock | Recents → lock icon |
| Pop-ups from background | n/a | n/a | App info → Other permissions → Display pop-up windows while running in the background; Show on lock screen | Allow foreground activity | Display pop-up while in background |

Record the extra minutes these took. They count as **brand-specific setup**, separate from the 7-item setup time.

---

## 10. Expected result

Every item can be turned green by hand, the app detects each state, and the foreground service stays alive for an hour with the screen off. All of this is **THEORETICAL** until you report.

## 11. How you can verify the result

| Check | You should see |
|---|---|
| Readiness screen | Seven rows, each `[GREEN]` or `[RED]`, with a line of technical detail under it, and `Green: 7 of 7` |
| Log during setup | Lines like `Readiness: usage_access RED -> GREEN (...)` and `Readiness: ALL 7 ITEMS GREEN` |
| Service | Notification visible. `RUNNING since ...` in the app |
| Log after one hour | About 60 lines like `SERVICE tick #37 pid=12345 gap=60.0s screen=off idle=false` |
| Break test | A switched-off setting turns its row RED after you reopen the app |

## 12. Pass criteria (from the master plan)

All of these:

- All required items can be granted on **both** phones.
- Each state is detected correctly (flip it back and the app notices).
- Service log lines have **no gap larger than 2 minutes**.
- The setup time is recorded for both phones.

Display over other apps is classed as fallback (decision D4). If only that one item cannot be granted on a phone, I would call the phase **PARTIAL**, not FAIL. Your verdict decides.

## 13. Failure criteria (from the master plan)

- A required permission cannot be granted on a phone.
- The app cannot detect a setting's state.
- The service is killed within the hour.

## 14. Common problems and troubleshooting

| Problem | Try |
|---|---|
| Red error `Attribute android:foregroundServiceType value=(specialUse) is incorrect` | `compileSdk` is below 34. Tell me; do not guess. |
| Red error about `xmlns:tools` or `tools:ignore` | Add `xmlns:tools="http://schemas.android.com/tools"` to the `<manifest>` tag (step A4.2). |
| Any other red error | Copy the exact text to me. |
| The app crashes when you tap Start service | Reconnect the cable, open **View → Tool Windows → Logcat**, reproduce, and copy the red lines containing `FleetPoC` or `AndroidRuntime`. |
| Fix does nothing | Tap **Refresh log view** and read the last `Readiness: settings page opened for ... ->` line. If it says `NOTHING OPENED`, use the manual path from the brand table and note it. |
| Exact alarms toggle missing | Settings → Apps → Special app access → Alarms & reminders. |
| Toggle greyed out | App info → ⋮ → Allow restricted settings, then retry. |
| Notification permission denied | App info → Notifications. |
| Notification does not appear after Start | Check the Notifications row is GREEN. The service still runs without it, but the master-plan check needs the notification. |
| Service killed | Part D: Battery Unrestricted, Autostart / Never auto sleeping, lock in Recents. One group at a time. |
| Brand adds its own "protection" screen | Record it as a brand-specific step. |
| Row stays RED after you granted it | Tap **Refresh readiness**. If still RED, that is a detection problem: write the exact detail text under the row into the sheet. |

## 15. Evidence to report back (master plan list, nothing more)

1. A screenshot of the green Readiness screen **per phone**.
2. The **exported log** (service lines) **per phone**.
3. The **setup time per phone**.
4. A list of the **exact menu paths and surprises per phone** (in the results sheet).

## 16. Decision based on the result

- If a needed permission is impossible on a brand, that brand is flagged: excluded, or a workaround is required.
- Your measured setup time replaces the 10-minute ESTIMATE and goes into the Decision Log.

## 17. Must be completed before the next phase

- Both phones fully green.
- Menu paths recorded.

---

# STOP

I will not give you Phase 3 until you reply with **PASS, FAIL, PARTIAL or NEEDS CHANGE** and the evidence above. I will not assume a pass.

Send this, plus the filled `phase2-results.md`:

```
Phase: Part 1 – Phase 2
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: (brand, model, Android version for each)
What I did: (short)
What happened: (short, include numbers: setup time, ticks, largest gap)
Problems / surprises:
Evidence attached: (screenshots, exported log file names)
```
