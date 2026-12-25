# Delivery gate — PC 2.1.18 integration round 2026-12-25

Build: PC 2.1.18 round/pc2118-20261225 at 7863c251 (base d0c5094f 2.1.17; slices A 5328115a, B 257fcde4, C a64b0fc9, D widget-revert 346ad439/d633200e/5f498c44; guardian fix round 4ab27cc1+7863c251; slice D branch fix/pc2118-widgets off-default family NOT merged — old bubble+strip restored instead per Pranto rejection)
Version / version code: desktopVersion 2.1.18
Artifact file + hash: Pranto Drive 2.1.18.msi sha256 07e31a8ba618c6b8dd963190c54aeb2b9ab5000efb1f56a0459f94c1ad4d814e (330656344 bytes, CI run 51740271185 Windows success, desktopVersion 2.1.18)
Known-good fallback kept untouched: installed PC 2.1.16, PC 1.6.26, Android vc263 — nothing installed
Builder: Florence integration subagent + guardian fix-round subagent (round/pc2118-20261225)
Independent checker (must not be the builder): fresh-context guardian FIX-THEN-DELIVER + bug hunt on ebf9df37 (defects G1/3/4/9/10/12 + 2 needs-validation, all fixed in this round and re-proven by CI run 51740271185 Windows/Linux/Android/AppImage success)

## 1. Control inventory

| Screen / route | Control | Action tried | Expected result | Reverse path tried | Status | Evidence |
|---|---|---|---|---|---|---|
| PDF viewer | Open Bengali-named PDF | PdfOpen2118Test CI Windows | Opens and renders first page via block reads | ASCII name still opens, truncated fails named | pass | CI 51740271185, 3 pass 1 corpus skip |
| PDF viewer | Compact chrome, Documents tabs | Chrome2118RenderTest 1920 CI | Reading area at least 85 percent, tabs collapsible | Tabs open/close, more menu | pass | screenshots/01,02,03 looked at |
| HTML viewer | Info sheet | Chrome2118RenderTest 1920 CI | Full height, pinned Close inside window | Close | pass | screenshots/04 looked at, no clip |
| Gallery | Selection cancel X | Pc2118UiRevertTest tap CI | Selection clears, mode off | Re-select | pass | CI green, pc2118-gallery-1920.png looked at |
| Collection | Selection cancel X | Pc2118UiRevertTest tap CI | Selection clears, mode off | Re-select | pass | CI green after FileSharer provider fix |
| Gallery/Files | Scrollbar lane vs chevron pill | Pc2118UiRevertTest geometry 1920 | Pill clear of scrollbar lane | Go first/last | pass | CI green |
| Widgets | Bubble tap, right-click hide, Show pill | WidgetInteractionTest CI | Tap opens Transfers, hide/show reverses | Show restores 42 percent | pass | CI green, bubble-maximised.png |
| Widgets | Strip pause, body tap, hide | WidgetInteractionTest CI | Pause acts without opening, body opens, hide leaves Show | Show pill | pass | CI green, strip-maximised.png |
| Widgets | Viewer suppression, semantics hide | WidgetInteractionTest CI | Gone in viewer, returns, hide action works | Viewer close | pass | CI green, viewer-suppressed/return shots |
| Widgets | Family pref migration | WidgetFamilyMigrationTest 15 CI | Card to strip, Capsule/Island to bubble, colour/anchor kept | n/a | pass | CI shared green |
| Widgets | Reset place | WidgetInteractionTest resetPlaceMovesWidgetToDefaultAnchor + WidgetFixRound2118Test CI | Blank anchor = default bottom-right immediately, even after drag | Drag again persists new anchor | pass | CI 51740271185 green |
| Widgets | Drag from inner Pause button | WidgetInteractionTest dragFromInnerButtonDoesNotAlsoClickIt CI | Strip moves/persists once, Pause and Open do not fire | Plain Pause tap still pauses (row above) | pass | CI 51740271185 green |
| Widgets | Viewer suppression anchor return | WidgetInteractionTest suppressionReturnKeepsAnchorPlace CI | Same bounds before/after suppression (anchor in session) | Viewer close | pass | CI 51740271185 green |
| Widgets | NaN/Infinity anchor + slop jump | WidgetFixRound2118Test 5 + WidgetFamilyMigrationTest 16 CI | Non-finite decode/encode/migration rejected, drag moves overshoot only | n/a | pass | CI 51740271185 green |
| Settings | Widget style strip/bubble chips | Merged SettingsSectionScreen, CI compile+tests | Old pair only, no Card/Capsule/Island rows | Switch style | held-back | grep family only in migration comments; no settings screenshot render exists, named limit |
| macOS | Build | CI macOS job | DMG | n/a | held-back | Adoptium API offline 403 infra, same as 2.1.17 |

## 2. Visual matrix

| Screen | Portrait/landscape or window size | Theme | Content behind it | Clipping / overlap / scroll checked | Status | Screenshot |
|---|---|---|---|---|---|---|
| PDF compact chrome | 1920x1080 | light | bright page | One chrome row, nothing clipped | pass | screenshots/01-pdf-1920-compact-chrome.png |
| PDF tabs open | 1920x1080 | light | bright page | Tab row above chrome, aligned | pass | screenshots/02-pdf-1920-tabs-open.png |
| HTML info sheet | 1920x1080 | light sheet on dark | dimmed | All rows + Close inside | pass | screenshots/04-html-info-sheet-1920.png |
| Gallery selection | 1920x1080 | light | bright grid | 41 selected, X visible, scrollbar lane clear | pass | screenshots/pc2118-gallery-1920.png |
| Bubble maximised | 1920x1080 | light | plain | Circular 42 percent, 11.4MB/s fully inside circle clear of ring/rim | pass | screenshots/widget-revert/bubble-maximised.png crop looked at |
| Bubble anchor top-left + uploading dark | 1100x760 | light+dark | plain | Speed line fully inside, final glyph clear | pass | bubble-anchor-top-left.png + bubble-uploading-dark.png crops looked at |
| Strip minimum window | 480x640 and 360x640 sidebar content | light | plain | Strip inside both margins, counts ellipsis, buttons visible | pass | strip-min-window-480.png + strip-min-window-sidebar-content.png looked at |
| Strip maximised | 1920x1080 | light | plain | Bottom strip counts/percent/buttons inside | pass | screenshots/widget-revert/strip-maximised.png |
| Bubble done tick | 1280x800 | light | plain | Tick + 3 done inside circle | pass | screenshots/widget-revert/bubble-done-tick.png |
| Widget matrix | anchors/states/dark/small/min | light+dark | plain | 40 named shots from CI 51740271185 | pass | screenshots/widget-revert/ |

## 3. Regression sequence

| Previously passed flow | Tried again on this build | Status | Evidence |
|---|---|---|---|
| Full desktop suites Windows | CI :desktop:test :shared:desktopTest :ui:desktopTest | pass | 1709 tests 1041+440+228, 0 fail, 3 skip, run 51740271185 |
| Full desktop suites Linux | CI Linux job | pass | success run 51740271185 |
| Android compile/unit/assemble | CI Android job | pass | success, debug key fallback warning only |
| HTML packaged runtime | CI verifyHtmlEngineRuntime Windows | pass | Windows job success after packageMsi |
| MSI packaging | CI packageMsi | pass | TeleDrive-windows artifact downloaded, hash above |
| macOS build | CI macOS job | held-back | Adoptium API temporarily offline 403 |

## 4. Real-path proof

Real-data scale checked (item count and time to first true number, or none with why): slice A field corpus 19/19 Bengali PDFs on slice branch; in merged CI corpus test skipped (no corpus configured), Bengali fixture test passed on Windows
Cold start checked (fresh, upgrade, force-stop restart, resume, first paint layout, populated scroll, or none with why): LIMIT plainly — no cold-start or upgrade-over-2.1.16 run was done anywhere (nothing installed, fallback untouched); CI packaged HTML runtime proof only, first-paint/populated-scroll on a real install unproven
Universal surface checked (each changed feature, shortcut, and control on every surface, route, and viewer where it lives, reverse path on each, or none with why): widget bubble/strip tap/hide/show/suppression/semantics, selection cancel Gallery+Collection, PDF chrome tabs/menu, HTML info close
Queue and blocking prompt checked (pending before and after resume, pause stops enqueueing and running work, force-close recovery, no prompt parks or silently cancels a started batch, or none with why): strip pause-all tap proven not to open Transfers; queue engine untouched this round, existing suites green
Reference capture checked (reference screens, controls, gestures, scroll and wheel actions, and keyboard mapping captured before building and compared side by side, or none with why): Pranto 2.1.17 screenshots in hidden_files/pc2118-chrome-proof (pdf chrome, html clipped, pdf info reference) are ground truth; no external reference used
Batch transfer shape checked (whole nested count at start, active maximum, queued order, next starts on finish, no silent stall or dead resume, single large file continuous or mid-file wait named, or none with why): untouched engine, strip counts screenshot 6 running 494 waiting in widget-revert matrix
App and cache size checked (total app plus cache and data against the user budget, in-app accounting agrees with the operating system total, or none with why): MSI 330656344 bytes; installed size untested, nothing installed
Timed feature checked (sync against the real media clock on the proving file and source, background advance, mini and full player, or none with why): none, no player change this round
Limits named at completion (known limits, delays, blockers, and untested parts named in the completion message, or none): macOS Adoptium infra 403, field-corpus test skipped in CI (no corpus configured; 19/19 was slice-local only), no cold-start/upgrade run, no settings screenshot render (compile+tests+grep only), nothing installed, install only on his word

| Claim | Real data/server/file used | Hard case used | Status | Evidence |
|---|---|---|---|---|
| Bengali PDF opens | PdfOpen2118Test fixture CI Windows | Bengali name + truncated file | pass | 3 pass, corpus 19/19 slice-local |
| PDF chrome compact | Chrome2118RenderTest 1920 | tabs open + more menu | pass | reading at least 85 percent asserted |
| Old widget pair back | WidgetInteraction/Revert/Migration/FixRound tests | family migration, suppression, reset, inner-button drag, NaN, slop | pass | 6+6+16+5 tests CI green |
| UI revert stable | Pc2118UiRevertTest 1920 taps | 41 selected Gallery+Collection | pass | CI green, gallery shot looked at |
| MSI ready | CI packageMsi artifact | packaged HTML runtime verify | pass | sha256 above, 330656344 bytes |

## 5. Independent check

- Checker read the diff and the filled rows above, then re-tried the highest risk rows without trusting the builder's summary.
- Checker verdict: fresh guardian FIX-THEN-DELIVER on ebf9df37 (G1 bubble speed clipped, 3 Reset place dead, 4 stale drag geometry, 9 anchor disposed on suppression, 10 NaN poison, 12 slop jump, needs-validation inner-button drag + min-window strip) — every item fixed in 4ab27cc1+7863c251, re-proven by CI Windows/Linux/Android/AppImage success run 51740271185 and re-rendered 40-shot widget matrix looked at (bubble crops, min-window strip)
- Rows the checker changed from pass to fail/held-back: macOS held-back Adoptium infra; settings render held-back (no screenshot render exists); field corpus held-back skip in CI; cold-start/upgrade unproven, named in limits

## 6. Delivery statement

Working (with evidence): PC 2.1.18 MSI ready, CI Windows 1709 tests green run 51740271185, 40 widget screenshots + 1920 set in pc-2.1.18-2026-12-25/screenshots looked at (bubble speed inside circle, min-window strip inside)
Held back or hidden (user will not meet it broken): macOS not delivered (Adoptium outage), new widget family removed not hidden, nothing installed, install only on his word
Still only provable on the user's device, in one short ordered test list: none — no test list for Pranto; Florence proved what CI and screenshots can prove, limits plainly: no cold-start or upgrade-over-2.1.16 run done; no settings screenshot render exists (compile, tests and grep only); field-corpus PDF test skipped in CI (19/19 slice-local only)
Fallback if this build is bad: 2.1.16 and 1.6.26 untouched, uninstall 2.1.18 return to 2.1.16
