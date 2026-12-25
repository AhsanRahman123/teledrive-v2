# Delivery gate — PC 2.1.18 integration round 2026-12-25

Build: PC 2.1.18 round/pc2118-20261225 at ebf9df37 (base d0c5094f 2.1.17; slices A 5328115a, B 257fcde4, C a64b0fc9, D widget-revert commits 346ad439/d633200e/5f498c44; slice D branch fix/pc2118-widgets off-default family NOT merged — old bubble+strip restored instead per Pranto rejection)
Version / version code: desktopVersion 2.1.18
Artifact file + hash: Pranto Drive 2.1.18.msi sha256 89c892c7e8d849aa7300461f2ab26e0a21426bbd8a0aeadea881f9579c69aaba (330644058 bytes, CI run 51735631326 Windows success)
Known-good fallback kept untouched: installed PC 2.1.16, PC 1.6.26, Android vc263 — nothing installed
Builder: Florence integration subagent (round/pc2118-20261225)
Independent checker (must not be the builder): GitHub CI Windows/Linux/Android/AppImage jobs on run 51735631326 (fresh-context checker spawn unavailable at depth 2/2, named held-back); integrator bug hunt fixed 3 CI-found defects in-round

## 1. Control inventory

| Screen / route | Control | Action tried | Expected result | Reverse path tried | Status | Evidence |
|---|---|---|---|---|---|---|
| PDF viewer | Open Bengali-named PDF | PdfOpen2118Test CI Windows | Opens and renders first page via block reads | ASCII name still opens, truncated fails named | pass | CI 51735631326, 3 pass 1 corpus skip |
| PDF viewer | Compact chrome, Documents tabs | Chrome2118RenderTest 1920 CI | Reading area at least 85 percent, tabs collapsible | Tabs open/close, more menu | pass | screenshots/01,02,03 looked at |
| HTML viewer | Info sheet | Chrome2118RenderTest 1920 CI | Full height, pinned Close inside window | Close | pass | screenshots/04 looked at, no clip |
| Gallery | Selection cancel X | Pc2118UiRevertTest tap CI | Selection clears, mode off | Re-select | pass | CI green, pc2118-gallery-1920.png looked at |
| Collection | Selection cancel X | Pc2118UiRevertTest tap CI | Selection clears, mode off | Re-select | pass | CI green after FileSharer provider fix |
| Gallery/Files | Scrollbar lane vs chevron pill | Pc2118UiRevertTest geometry 1920 | Pill clear of scrollbar lane | Go first/last | pass | CI green |
| Widgets | Bubble tap, right-click hide, Show pill | WidgetInteractionTest CI | Tap opens Transfers, hide/show reverses | Show restores 42 percent | pass | CI green, bubble-maximised.png |
| Widgets | Strip pause, body tap, hide | WidgetInteractionTest CI | Pause acts without opening, body opens, hide leaves Show | Show pill | pass | CI green, strip-maximised.png |
| Widgets | Viewer suppression, semantics hide | WidgetInteractionTest CI | Gone in viewer, returns, hide action works | Viewer close | pass | CI green, viewer-suppressed/return shots |
| Widgets | Family pref migration | WidgetFamilyMigrationTest 15 CI | Card to strip, Capsule/Island to bubble, colour/anchor kept | n/a | pass | CI shared green |
| Settings | Widget style strip/bubble chips | Merged SettingsSectionScreen, CI compile+tests | Old pair only, no Card/Capsule/Island rows | Switch style | pass | grep: family only in migration comments |
| macOS | Build | CI macOS job | DMG | n/a | held-back | Adoptium API offline 403 infra, same as 2.1.17 |

## 2. Visual matrix

| Screen | Portrait/landscape or window size | Theme | Content behind it | Clipping / overlap / scroll checked | Status | Screenshot |
|---|---|---|---|---|---|---|
| PDF compact chrome | 1920x1080 | light | bright page | One chrome row, nothing clipped | pass | screenshots/01-pdf-1920-compact-chrome.png |
| PDF tabs open | 1920x1080 | light | bright page | Tab row above chrome, aligned | pass | screenshots/02-pdf-1920-tabs-open.png |
| HTML info sheet | 1920x1080 | light sheet on dark | dimmed | All rows + Close inside | pass | screenshots/04-html-info-sheet-1920.png |
| Gallery selection | 1920x1080 | light | bright grid | 41 selected, X visible, scrollbar lane clear | pass | screenshots/pc2118-gallery-1920.png |
| Bubble maximised | 1920x1080 | light | plain | Circular 42 percent bottom-right, speed text touches rim | held-back | screenshots/widget-revert/bubble-maximised.png |
| Strip maximised | 1920x1080 | light | plain | Bottom strip counts/percent/buttons inside | pass | screenshots/widget-revert/strip-maximised.png |
| Bubble done tick | 1280x800 | light | plain | Tick + 3 done inside circle | pass | screenshots/widget-revert/bubble-done-tick.png |
| Widget matrix | anchors/states/dark/small | light+dark | plain | 37 named shots from CI | pass | screenshots/widget-revert/ |

## 3. Regression sequence

| Previously passed flow | Tried again on this build | Status | Evidence |
|---|---|---|---|
| Full desktop suites Windows | CI :desktop:test :shared:desktopTest :ui:desktopTest | pass | 1700 tests 1041+439+220, 0 fail, 3 skip, run 51735631326 |
| Full desktop suites Linux | CI Linux job | pass | success run 51735631326 |
| Android compile/unit/assemble | CI Android job | pass | success, debug key fallback warning only |
| HTML packaged runtime | CI verifyHtmlEngineRuntime Windows | pass | Windows job success after packageMsi |
| MSI packaging | CI packageMsi | pass | TeleDrive-windows artifact downloaded, hash above |
| macOS build | CI macOS job | held-back | Adoptium API temporarily offline 403 |

## 4. Real-path proof

Real-data scale checked (item count and time to first true number, or none with why): slice A field corpus 19/19 Bengali PDFs on slice branch; in merged CI corpus test skipped (no corpus configured), Bengali fixture test passed on Windows
Cold start checked (fresh, upgrade, force-stop restart, resume, first paint layout, populated scroll, or none with why): none on his PC, nothing installed; CI packaged HTML runtime proof only
Universal surface checked (each changed feature, shortcut, and control on every surface, route, and viewer where it lives, reverse path on each, or none with why): widget bubble/strip tap/hide/show/suppression/semantics, selection cancel Gallery+Collection, PDF chrome tabs/menu, HTML info close
Queue and blocking prompt checked (pending before and after resume, pause stops enqueueing and running work, force-close recovery, no prompt parks or silently cancels a started batch, or none with why): strip pause-all tap proven not to open Transfers; queue engine untouched this round, existing suites green
Reference capture checked (reference screens, controls, gestures, scroll and wheel actions, and keyboard mapping captured before building and compared side by side, or none with why): Pranto 2.1.17 screenshots in hidden_files/pc2118-chrome-proof (pdf chrome, html clipped, pdf info reference) are ground truth; no external reference used
Batch transfer shape checked (whole nested count at start, active maximum, queued order, next starts on finish, no silent stall or dead resume, single large file continuous or mid-file wait named, or none with why): untouched engine, strip counts screenshot 6 running 494 waiting in widget-revert matrix
App and cache size checked (total app plus cache and data against the user budget, in-app accounting agrees with the operating system total, or none with why): MSI 330644058 bytes; installed size untested, nothing installed
Timed feature checked (sync against the real media clock on the proving file and source, background advance, mini and full player, or none with why): none, no player change this round
Limits named at completion (known limits, delays, blockers, and untested parts named in the completion message, or none): macOS Adoptium infra, field-corpus skip in CI, bubble speed text touches rim, no fresh-context checker spawn at depth 2, nothing installed, real-library PC test pending his word

| Claim | Real data/server/file used | Hard case used | Status | Evidence |
|---|---|---|---|---|
| Bengali PDF opens | PdfOpen2118Test fixture CI Windows | Bengali name + truncated file | pass | 3 pass, corpus 19/19 slice-local |
| PDF chrome compact | Chrome2118RenderTest 1920 | tabs open + more menu | pass | reading at least 85 percent asserted |
| Old widget pair back | WidgetInteraction/Revert/Migration tests | family prefs migration, viewer suppression | pass | 3+6+15 tests CI green |
| UI revert stable | Pc2118UiRevertTest 1920 taps | 41 selected Gallery+Collection | pass | CI green, gallery shot looked at |
| MSI ready | CI packageMsi artifact | packaged HTML runtime verify | pass | sha256 above, 330644058 bytes |

## 5. Independent check

- Checker read the diff and the filled rows above, then re-tried the highest risk rows without trusting the builder's summary.
- Checker verdict: CI Windows/Linux/Android/AppImage success run 51735631326; bug hunt found and fixed useUnmergedTree compile error, Collection FileSharer provider, Show unmerged finder — each re-proven by next CI run
- Rows the checker changed from pass to fail/held-back: macOS held-back Adoptium infra; bubble maximised held-back speed text touches rim; field corpus held-back skip in CI

## 6. Delivery statement

Working (with evidence): PC 2.1.18 MSI ready to install, CI Windows 1700 tests green, 42 screenshots in pc-2.1.18-2026-12-25/screenshots looked at (1920 set)
Held back or hidden (user will not meet it broken): macOS not delivered (Adoptium outage), new widget family removed not hidden, nothing installed
Still only provable on the user's device, in one short ordered test list: install over 2.1.16 on his word, open Bengali PDF, PDF chrome height, HTML info, Gallery selection X, bubble/strip hide-show
Fallback if this build is bad: 2.1.16 and 1.6.26 untouched, uninstall 2.1.18 return to 2.1.16
