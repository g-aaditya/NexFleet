# 30-day schedule (Option A) — Phone Fleet Automation

Created 2026-10-11. Day 1 = Mon 2026-10-12, Day 30 = Tue 2026-11-10.
Status: PROPOSED (original calendar below is kept unchanged as the baseline). **Updated 2026-10-29: Phase 3 closed, PASS with limitations (Day 18 of 30). Phase 2 stays PARTIAL. Phase 4 not started. Checkpoints W1 and W2 were missed. User chose R1 (full scope, Day 30 re-baselined to about Nov 25, an ESTIMATE and not a commitment). The Phase 4+5 package is prepared for review; Phase 4 is not authorised. See section 10.**
All durations below are ESTIMATES. Nothing here is measured. The master plan (`PHONE_FLEET_AUTOMATION_MASTER_PLAN.md`) remains the source of truth for every phase's steps and criteria.

## 1. What "complete" means by Day 30 (agreed: Option A)

Complete = all of these, on the two test phones (Phone A SM-S921E, Phone B SM-M135FU):
1. Part 1 finished with a recorded Go / No-Go decision.
2. The Android agent runs scheduled calls between fleet phones, auto-answers only allow-listed fleet numbers, and downloads test files to a daily data goal that never crosses the hard cap.
3. A dashboard shows live status per phone; a daily report is generated from logged events only (every number traceable to a log line).
4. The two phones run **unattended for 7 days** with the keep-awake strategy chosen in Phase 3.

Explicitly **not** in the 30 days: the 20-phone, two-week rotation proof; phones of other brands (unless the owner supplies them in time); dashboard editing/audit polish.

## 2. Rules that do not change

- Safety and control rules in the master plan are unchanged: fleet-only numbers, no arbitrary external numbers, no faked activity or reports, everything honestly logged.
- Merged phases keep **every original pass/fail criterion**. Each original phase gets its own PASS / FAIL / PARTIAL / NEEDS CHANGE line in one shared results file. A merge saves round trips, not rigour.
- Status words stay: nothing is VERIFIED until Aadi tests and reports.
- Phase 1 baseline (`phase1-verified`) is not modified.

## 3. Process exceptions approved with Option A

| Exception | Limit |
|---|---|
| Next phase's package may be written and delivered while the current phase's long run is in progress | It is **not tested or started** until the current phase has a verdict. If the current phase fails, the next package may need rework (accepted risk). |
| Part 2 non-Android work in parallel: Firebase project skeleton, security rules, dashboard UI on mock data, report generator | No Part 2 acceptance test is judged until Part 1 has a GO. The standing Decision Log rule "build nothing from Part 2 until Part 1 ends in GO" is narrowed to the Android agent's acceptance and anything that depends on unproven phone behaviour. |
| Android agent assembled incrementally from phases that already PASSed | Only code whose behaviour was verified in Part 1; unverified behaviour is not copied in as if it were proven. |

## 4. Calendar

| Days | Dates | Work | Gate |
|---|---|---|---|
| Day 0 | Sun Oct 11 | Aadi: flip-back test on both phones (≈10 min each), send logs; say "Start Phase 3" | Phase 2 final closure; Phase 3 approval |
| 1–3 | Oct 12–14 | **Phase 3** (alarms + keep-awake K1/K2/K3): grid, close-spacing, force-stop, overnight on both phones | |
| 4 | Oct 15 | Phase 3 verdict; keep-awake strategy chosen | **Checkpoint 3** |
| 4–7 | Oct 15–18 | **Phases 4+5 merged** (outgoing call + auto-hang-up, auto-answer + ignore unexpected calls) | Verdicts for 4 and 5 by Oct 18 |
| in parallel, Wk 1 | | Aadi (≈45 min): Firebase project + billing alert. Me: security rules skeleton, dashboard mock UI | |
| 8–10 | Oct 19–21 | **Phase 6** scheduled call cycles between the two phones | Phase 6 verdict |
| 9–10 | Oct 20–21 | Aadi (≈30 min): Cloudflare R2 account; me: test-file set | |
| 10–14 | Oct 21–25 | **Phase 7** reliability: screen/lock/background, reboot 3 of 3, soak | Phase 7 verdict Oct 25 = **Checkpoint 2** |
| 15–20 | Oct 26–31 | **Phases 8+9+10 merged** (chunked downloads, counting accuracy, goal and hard cap, including the 1 full-day run) | Verdicts for 8, 9, 10 |
| 19–21 | Oct 30–Nov 1 | **Phase 11** (failure, offline, network switching); **Phase 12 narrowed** to brands actually in use, others recorded as excluded | |
| 21 | Nov 1 | **Phase 13** report and Go / No-Go | **Checkpoint 1: GO / NO-GO** |
| 22 | Nov 2 | Part 2 integration smoke test: both phones READY, status reaches the dashboard, kill switch works, allow-list refusal works | Start-of-soak gate |
| **23** | **Nov 3** | **Start the 7-day unattended run.** Latest possible start. | |
| 23–29 | Nov 3–9 | Run unattended. Dashboard/report fixes only; restarting the run resets the clock | |
| 30 | Nov 10 | 7-day result, daily reports checked against raw logs, final report | **Final** |

Zero slack: the 7-day run must start by Nov 3 to end by Nov 10. *(Superseded 2026-10-29 by section 10: R1 re-baseline. This table is kept as the original baseline.)*

## 5. Checkpoints (weekly pass/fail)

| Checkpoint | Date | Pass if | If failed |
|---|---|---|---|
| W1 | Oct 18 | Phase 3, 4, 5 have verdicts; keep-awake strategy chosen; Firebase project and billing alert exist | Apply cut line 1 immediately |
| W2 | Oct 25 | Phase 6 and 7 have verdicts; no open FAIL on call placement or auto-answer | Cut lines 1–2; more than 2 days behind means the date is at risk |
| W3 | Nov 1 | Phases 8–13 have verdicts; Go decision recorded | NO-GO ⇒ the 30-day date is lost; report what is missing |
| W4 | Nov 10 | 7-day run complete, reports trace to logs | Report the shortened run honestly (e.g. "5 of 7 days") |

## 6. Cut lines (what drops first when behind)

1. Phase 12 beyond the brands in use (already narrowed).
2. Dashboard extras: editing screens, audit views, alert tuning.
3. Part 2 multi-phone scale beyond the 2 test phones.
4. Report layout polish (content stays, every number still traceable).

**Never cut:** the allow-list (fleet numbers only), the hard data cap, honest logging, and the 7-day unattended run's integrity.

*Note added 2026-10-29: these cut lines trim parallel Part 2 work and polish. They do not shorten the Part 1 critical path (Phases 4 to 13, then the 7-day run), so cutting them does not recover calendar time on that path.*

## 7. What each side does

- **Aadi:** about 1–2 hours of hands-on testing per day plus overnight runs [ESTIMATE]; two short account setups (Firebase, Cloudflare R2); SIMs with call and data balance; send logs, screenshots and menu paths per phase using the results template.
- **Me:** write each phase package, the parallel Part 2 pieces, the phase results files and the Decision Log rows; flag every deviation, protocol breach and unmeasured claim.

## 8. Biggest risks to the date

| Risk | Tag | Where |
|---|---|---|
| Auto-answer behaviour on Android 16 / Samsung | [Likely] | Phases 4+5 |
| Data-cap accuracy and counters that disagree | [Likely] | Phases 8–10 |
| ~~Phone A keep-awake strategy fails or costs too much battery~~ **Resolved for the tested case 2026-10-29:** alarm-wake only, no standing wake lock (K1 passed, plugged, n = 1; battery cost unmeasured, K2-U not run) | [Guessing] | Phase 3 |
| Overnight and soak runs spoiled by a protocol breach (unplugged, screen touched) forcing a rerun, as happened in Phase 2 | [Likely] | Phases 3, 7, 10 |
| Mobile-data balance or SIM limits during the download phases | [Guessing] | Phases 8–10 |
| Festival period around Nov 8 reducing availability | [Guessing] | Soak week |
| Getting the code compiled and installed first time; none of my code is compiled before it reaches your phone | [Certain] | Every phase |
| *Added 2026-10-29:* A phase takes several times its estimate (Phase 3: 3 days planned, 18 actual, mostly evidence rounds and retests) | [Certain] for Phase 3; [Likely] for later phases | Every phase |
| *Added 2026-10-29:* A test phone changes Android version between runs (Phone A went from Android 16 to 17), splitting evidence across OS versions | [Certain] it happened once | Every phase |
| *Added 2026-10-29:* Restored app data or an in-place update makes a "fresh" test not fresh | [Certain] it happened once; cause [Likely] Auto Backup | Phases 4+ |

## 9. Honest confidence

- [Likely] The schedule meets Day 30 only if no phase needs a second full round and the cut lines are used.
- [Guessing] The date is hit with the full scope in section 1. I have no timing data beyond Phase 2, which took about three days instead of one because of retests.
- [Certain] Nothing here can guarantee a "perfect" result. The gates exist so a failure is found in week 1 or 2, not on Day 29.

## 10. Actuals and re-baseline (added 2026-10-29)

Sections 1–9 above are the original plan of 2026-10-11 and are left as written. Everything below uses that plan's own dates, durations and rules. All forward dates are ESTIMATES.

### 10.1 What actually happened

| Item | Plan | Actual |
|---|---|---|
| Phase 3 verdict (Checkpoint 3) | Oct 15 (Day 4) | **Oct 29 (Day 18): PASS with limitations**, declared by the user. 14 days late |
| Phase 3 effort | 3 days | 18 days; build 5 grid, Variant B round (build 5), build 6, four force-stop runs, recovery batch B2, Phone B fresh-install check |
| Phase 2 | closed 2026-10-11 | PARTIAL, unchanged. Carry-overs open: 14 readiness settings-path lines, Phone A stopwatch setup time |
| Keep-awake strategy chosen | Oct 15 | Alarm-wake only, no standing wake lock, recorded 2026-10-29 (qualified: plugged only, n = 1, K2-U not run) |
| Phases 4, 5, 6, 7 | Oct 15–25 | Not started |
| Firebase project + billing alert (W1 criterion) | by Oct 18 | **UNKNOWN** until you confirm (no evidence on record; not assumed complete) |
| Cloudflare R2 account (W2 area) | Oct 20–21 | **UNKNOWN** until you confirm (not assumed complete) |
| Parallel Part 2 pieces (rules skeleton, dashboard mock UI) | Week 1 | **UNKNOWN**: status will be recorded only from evidence you supply |

### 10.2 Checkpoints, applying the plan's own rules

| Checkpoint | Date | Result | Rule in section 5 | Consequence |
|---|---|---|---|---|
| W1 | Oct 18 | **Missed.** Phases 3, 4, 5 had no verdicts on Oct 18; Firebase and billing alert not evidenced | Apply cut line 1 immediately | Cut line 1 (Phase 12 beyond brands in use) was already applied in the original plan; nothing further to cut there |
| W2 | Oct 25 | **Missed.** Phases 6 and 7 had no verdicts | Cut lines 1–2; more than 2 days behind means the date is at risk | Cut line 2 now active (dashboard extras: editing screens, audit views, alert tuning). The date is at risk: it is 14–15 days behind, not 2 |
| W3 | Nov 1 | Not yet reached; cannot be met on the original calendar | NO-GO means the 30-day date is lost | See 10.3 |
| W4 | Nov 10 | Not yet reached | Report a shortened run honestly | See 10.4 |

Cut lines 3 (Part 2 multi-phone scale beyond 2 phones) and 4 (report layout polish) are **not invoked**: no rule in section 5 calls for them, and they are your decision (10.5). "Never cut" items are unchanged: the allow-list, the hard data cap, honest logging, the 7-day run's integrity.

### 10.3 Re-baseline on the plan's own durations [ESTIMATE]

Phase 4 cannot start before Oct 30 (Day 19) and only after you ask for the package. The original calendar had Phase 4 starting Oct 15, so every later date moves by 15 days if each phase takes exactly its planned time:

| Gate | Original | Shifted by 15 days |
|---|---|---|
| Phases 4+5 verdicts | Oct 18 | Nov 2 |
| Phase 6 verdict | Oct 21 | Nov 5 |
| Phase 7 verdict (Checkpoint 2) | Oct 25 | Nov 9 |
| Phases 8, 9, 10 verdicts | Oct 31 | Nov 15 |
| Phase 13 GO / NO-GO (Checkpoint 1) | Nov 1 | Nov 16 |
| Integration smoke test | Nov 2 | Nov 17 |
| **7-day unattended run starts** | Nov 3 | **Nov 18** |
| **Final report (original Day 30)** | **Nov 10** | **Nov 25** |

- [Certain] The Nov 10 date cannot be met with the full scope in section 1: on these durations the GO / NO-GO decision itself (Nov 16) falls after Nov 10.
- [Certain] Shortening the 7-day run does not recover the date: the soak is the last item, and the GO / NO-GO is already past Nov 10 before it starts.
- [Certain] Cut lines 1–4 do not touch the Part 1 critical path (Phases 4 to 13, then the soak). They affect parallel Part 2 work. They do not recover the 15 days.
- [Guessing] Phase 3 took six times its estimate. If Phases 4 to 7 behave similarly, Nov 25 is optimistic. This schedule has no measured duration for any phase after Phase 3.
- [Likely] Phases 4+5 (outgoing call, auto-hang-up, auto-answer) are the highest-risk step after Phase 3 (risk table, first row).

### 10.4 Decision on Day 30 (recorded 2026-10-29)

**R1 chosen by the user.** The full original scope is kept, including the seven-day unattended run and the final report. Day 30 is re-baselined to **about Nov 25, an ESTIMATE and not a commitment**, revised as actual phase durations become known. The original calendar (sections 1–9) stays as the baseline. R2 (shrink scope) and R3 (interim report) were not chosen.

Rules for keeping this date honest:
- Every forward date in 10.3 is the original duration plus 15 days. It is not based on measured durations for Phases 4 to 13.
- After each phase verdict this section is re-run with the real duration, and the date is restated.
- If a phase needs a second full round, or Phase 4/5 shows a brand-level blocker, the date moves again and I say so at that verdict.
- Cut lines 1 and 2 stay active as documented. Cut lines 3 and 4 are **not invoked**. None of them recovers time on the Part 1 critical path.

### 10.5 What happens next

| Step | Status |
|---|---|
| Phase 4+5 package (`fleetpoc-phase45/`) | Prepared 2026-10-29, written only. Not compiled, not tested |
| Phase 4 start | **Not authorised.** Begins only when you explicitly say so after reviewing the package |
| Phase 5 start | Not before Phase 4 has your verdict **and** you separately authorise Phase 5 |
| Firebase, billing alert, R2, parallel Part 2 work | UNKNOWN until you confirm. Recorded as unknown, not as done and not as missing |
| Cut lines 3, 4 | Not invoked |
| Git | Untouched; no Git command is part of any step |
| Phase 3 limitations | Carried forward, listed in the master plan. No test is repeated to improve documentation. A test is recommended only where a limitation blocks a later phase or is a material safety or reliability concern (see the Phase 4+5 guide, section "Phase 3 limitations that touch these phases") |

### 10.6 Calendar if Phase 4 is authorised on a given day (ESTIMATE)

| Phase 4 authorised on | Phase 4+5 verdicts (4 days) | 7-day run start (plan offset: +19 days from Phase 4 start) | Final report (+26 days) |
|---|---|---|---|
| Oct 30 | Nov 2 | Nov 18 | Nov 25 |
| Nov 1 | Nov 4 | Nov 20 | Nov 27 |
| Nov 3 | Nov 6 | Nov 22 | Nov 29 |

[Certain] Every day between this review and the Phase 4 authorisation moves the final report by one day. [Guessing] The offsets assume no phase needs a second round.
