# Part 1 — Phase 1: Environment, test APK and install

**Status: READY TO RUN. Nothing in this phase has been tested yet.**

> Honest warning: the three code files were written without being compiled. This sandbox has no Android SDK and cannot download one. Android Studio may show a small error or warning on first build. That is expected. If it does, copy the exact error text to me. Getting a clean build is part of what this phase tests.

Words used: **THEORETICAL** = should work, not tried by us. **VERIFIED** = passed on our phones. **UNVERIFIED** = not tested yet.

---

## 1. Phase objective

Prove we can build the test app **FleetPoC** on your laptop, install it on both phones (by cable and by sideloading an APK file), see it run, read its log, update it, and remove it. Record every phone's details.

## 2. What we are building / testing

A "hello" version of FleetPoC with one screen: device information (brand, model, Android version, API level, security patch, SIM info, how it was installed), a log viewer with timestamps, and three buttons: **Write test log line**, **Export log**, **Refresh log view**.

It asks for **no permissions** and does nothing in the background.

## 3. Why this phase is necessary

Every later test depends on a repeatable loop: build → install → observe → export log. It also records which brands and Android versions we are testing.

## 4. Exact prerequisites

- Admin rights on the laptop, about 15 GB free disk space, internet.
- Both phones charged. You know each phone's unlock method.
- SIMs inserted (not used yet, but the device screen reports SIM info).

## 5. Required hardware

Laptop (Windows or macOS), Phone A, Phone B, one USB **data** cable (many cables only charge).

## 6. Required software

Android Studio (latest stable), Git. Windows only: the phone maker's USB driver if the phone is not detected.

## 7. Android settings / permissions

| Setting | Why |
|---|---|
| Developer options + USB debugging | Method A (cable install). Test phones only. |
| Install unknown apps | Method B (sideload). |
| Samsung: Auto Blocker off | It can block both sideloading and USB commands. |
| Google Play Protect prompt → "Install anyway" | Appears for apps not from the Play Store. |

App permissions: **none** in this phase.

## 8. Files / code that need to be created

| File | What it is |
|---|---|
| `MainActivity.kt` | Replaces the template's file. Builds the screen. |
| `LogStore.kt` | New. Writes and exports the log. |
| `DeviceInfo.kt` | New. Collects device facts. |
| `AndroidManifest.xml` | **No change needed in Phase 1.** (The master plan listed it; that was wrong for this phase because no permissions are needed yet.) |
| `phase1-results.md` | Your answer sheet (already prepared). |

---

## 9. Step-by-step instructions

### Step 1 — Install Android Studio

1. Download Android Studio from the official Android developer site (search "Android Studio download").
2. Install with default options. Open it once.
3. On first launch choose **Standard** setup. It downloads the Android SDK (several GB). Wait until it finishes.

### Step 2 — Create the project (names must match exactly)

1. Welcome screen → **New Project** → choose **Empty Views Activity** → Next.
2. Fill in:
   - **Name:** `FleetPoC`
   - **Package name:** `com.fleetpoc.test` (the wizard may fill something else. Change it.)
   - **Save location:** a folder you will remember
   - **Language:** Kotlin
   - **Minimum SDK:** API 31 ("Android 12")
   - **Build configuration language:** Kotlin DSL (default)
3. Click **Finish**. Wait for "Gradle sync" to complete (progress bar at the bottom). The first sync can take several minutes.

### Step 3 — Add the code

1. In the left **Project** panel switch the view to **Project** (not "Android") if you cannot find folders.
2. Go to `app/src/main/java/com/fleetpoc/test/`.
3. Open `MainActivity.kt`. Select all text, delete it, and paste the contents of my `MainActivity.kt`.
4. Right-click the folder `com.fleetpoc.test` → **New → Kotlin Class/File** → name `LogStore`. Replace the whole file with my `LogStore.kt`. (If the new file starts with `package com.fleetpoc.test`, keep my version of that line.)
5. Repeat for `DeviceInfo`.
6. Do **not** edit `AndroidManifest.xml`.
7. Top menu: **File → Sync Project with Gradle Files** (or the elephant icon). If the red error markers remain, copy the error text to me.

### Step 4 — Build the APK

1. Top menu: **Build → Generate App Bundles or APKs → Generate APKs** (older Android Studio: **Build → Build Bundle(s)/APK(s) → Build APK(s)**).
2. When it finishes, click **locate** in the notification at the bottom right.
3. The file is `app/build/outputs/apk/debug/app-debug.apk`. This is the file you will sideload.

### Step 5 — Prepare Phone A for Method A (cable)

1. **Developer options:** Settings → About phone → tap **Build number** seven times (path differs by brand, see table below). Enter your lock code if asked.
2. Settings → **Developer options** → turn on **USB debugging**.
3. Connect Phone A to the laptop with the cable. On the phone set USB mode to **File transfer**.
4. Tap **Allow** on "Allow USB debugging?" and tick "Always allow from this computer".
5. In Android Studio's top bar, the device dropdown should show your phone's model. If it says "No devices", see troubleshooting.
6. Press the green **Run ▶** button. The app installs and opens on the phone.

### Step 6 — Check the app on Phone A

1. You should see the **Device information** block filled in.
2. Tap **Write test log line** three times. Three new lines "Manual test line #1…#3" appear in the log.
3. Tap **Export log (to Downloads folder)**. A toast says `Saved to Download/fleetpoc-log-….txt`.
4. Open the phone's **Files** app → **Download** → open that file. It should contain a device header and your log lines.
5. Take a screenshot of the app screen.

### Step 7 — Method B (sideload) on Phone B

1. Copy `app-debug.apk` to Phone B: connect by USB (File transfer mode) and drag the file into the phone's **Download** folder. (Alternatives: email it to yourself, a private cloud link, or messaging it to yourself.)
2. On Phone B open **Files → Download → app-debug.apk**.
3. If asked "For your security, your phone isn't allowed to install unknown apps from this source", tap **Settings** and allow it for that app (usually Files or Chrome). Press back.
4. If Google Play Protect warns, tap **More details → Install anyway**.
5. Tap **Install**, then **Open**.
6. Repeat Step 6 checks on Phone B. In the exported file, note the **Installed by** line.

### Step 8 — Cross-install (so each phone is tried both ways)

1. Do **Method A** (cable + Run) on Phone B. Do **Method B** (sideload APK) on Phone A.
2. Because the debug key is the same on your laptop, the second install updates the first. If Android refuses with "app not installed", uninstall the old copy first.
3. Record the **Installed by** value you see after each method.

### Step 9 — Update test

1. In Android Studio open `app/build.gradle.kts`. Find `defaultConfig { … }` and change `versionCode = 1` to `versionCode = 2` and `versionName = "1.0"` to `versionName = "1.1-phase1"`. Click **Sync Now**.
2. Run again on a phone (Method A) or rebuild the APK and sideload it.
3. Open the app. The **App version** line should show `1.1-phase1 (code 2)`. The earlier log lines should still be there.

### Step 10 — Reset and remove test

1. Settings → Apps → FleetPoC → **Storage** → **Clear data**. Open the app: the log should be empty except the new "App opened" line.
2. Settings → Apps → FleetPoC → **Uninstall**. Confirm it is gone.
3. Install it again (any method). Confirm it works.

### Step 11 — Save your work in Git

1. In Android Studio open the **Terminal** tab (bottom).
2. Run:
   ```
   git init
   git add .
   git commit -m "Phase 1 FleetPoC hello app"
   ```
3. If Git asks who you are, run `git config --global user.name "Your Name"` and `git config --global user.email "you@example.com"`, then repeat the commit.

### Step 12 — Fill in the sheet

Fill `phase1-results.md` (inventory, install tests, behaviour, problems). Time yourself on one phone from "phone in hand" to "app running" for the setup-time field.

---

## Android settings by brand (verify on each phone — menu names change)

| Setting | Pixel / Motorola | Samsung | Xiaomi / Redmi / Poco | Oppo / Realme / OnePlus | Vivo / iQOO |
|---|---|---|---|---|---|
| Developer options | About phone → Build number ×7 | About phone → Software information → Build number ×7 | About phone → tap OS version ×7 | About device → Version → Build number ×7 | About phone → Software information → tap version ×7 |
| USB debugging | Developer options → USB debugging | same | same; also turn on **Install via USB** if present (LIKELY needs a Mi account sign-in on some versions) | same; some older versions may have "Disable permission monitoring" (GUESSING) | same; may show an extra verification prompt |
| Install unknown apps | Settings → Apps → Special app access → Install unknown apps → pick the app you open the APK from | same; **Security and privacy → Auto Blocker → off** | A prompt appears at install; allow | A prompt appears; may ask to verify | A prompt appears; may ask to verify |

---

## 10. Expected result

FleetPoC installs both ways, shows device information, writes and exports log lines, updates in place without losing the log, and can be wiped and removed.

## 11. How you can verify the result

| Check | You should see |
|---|---|
| App screen | Device information block with brand, model, Android version, API level |
| Log | Timestamped lines such as `2026-10-07 14:03:12.345  Manual test line #1 …` |
| Exported file | In Files → Download: `fleetpoc-log-YYYYMMDD-HHMMSS.txt` with a header and the lines |
| Update | App version line changes to `1.1-phase1 (code 2)` and old lines remain |
| Clear data | Log shows only the new "App opened" line |

## 12. Pass criteria

All of these:

- Installed on both phones.
- Method A worked on at least one phone and Method B worked on at least one phone (ideally both ways on both).
- Log export works and the file contains your three test lines.
- Update in place works and keeps the log.
- Clear data and uninstall work.
- The inventory sheet is complete.

## 13. Failure criteria

- Cannot install by any method.
- App crashes on launch.
- Log lines missing, or export never produces a file.
- A phone cannot be detected after the troubleshooting steps.

## 14. Common problems and troubleshooting

| Problem | Try |
|---|---|
| Red errors after pasting code | Check the package line is `package com.fleetpoc.test` in all three files. Do File → Sync Project with Gradle Files. If it persists, send me the exact error text. |
| Gradle sync fails / no internet | Check the laptop's internet and proxy. Press **Sync Now** again. |
| Device list says "No devices" | Use a **data** cable. Set the phone's USB mode to **File transfer**. Re-plug and tap **Allow** on the phone. Windows: install the phone maker's USB driver. |
| "Allow USB debugging" prompt never appears | Toggle USB debugging off and on. Revoke USB debugging authorizations in Developer options, then reconnect. |
| "App not installed" | Uninstall any older FleetPoC first (different signing key or newer version already installed). Free some storage. |
| Samsung blocks install or USB | Security and privacy → **Auto Blocker → off**. |
| Xiaomi blocks cable install | Developer options → **Install via USB** on (and USB debugging (Security settings) if shown). May need a Mi account sign-in. |
| Play Protect warning | More details → Install anyway. |
| Oppo / Vivo ask for verification | Follow the prompt and write it down in the sheet. |
| Export says FAILED | Read the last log line: it shows the error. Send it to me. |
| Can't find the exported file | Files app → Download. Or connect by USB (File transfer) and open the Download folder. |

## 15. Evidence to report back

1. The completed `phase1-results.md`.
2. A screenshot of the FleetPoC screen on each phone.
3. The exported log file from each phone (attach the `.txt`).
4. Any error messages, copied exactly.
5. The "Installed by" value you saw for each install method.

## 16. Decision based on the result

| Result | Decision |
|---|---|
| PASS | Move on to Phase 2 (permissions and readiness checks). |
| A brand cannot sideload even after the settings above | Record it as a limitation. It may be excluded or need a special workaround later. |
| No install method works at all | We diagnose first. Nothing else starts. |

## 17. Must be completed before the next phase

- Both phones installed and the inventory complete.
- Project saved in Git.
- You have replied with **PASS / FAIL / PARTIAL / NEEDS CHANGE** and the evidence above.

---

# STOP

I will not start Phase 2 until you reply. Send me:

```
Phase: Part 1 – Phase 1
Result: PASS / FAIL / PARTIAL / NEEDS CHANGE
Phones used: (brand, model, Android version for each)
What I did: (short)
What happened: (short, include numbers)
Problems / surprises:
Evidence attached: (screenshots, exported log file names)
```
