# Delivery gate — PC 2.1.17 integration round 2026-12-25

Build: PC 2.1.17 round/pc2117-20261225, MSI built at 2dad2784 (later commits test/docs only)
Version / version code: desktopVersion 2.1.17, DB v25 (MIGRATION_24_25)
Artifact file + hash: Pranto Drive 2.1.17.msi sha256 cd4f5f0796a2e8505815a7960880b0e4f53460b554967b19a8e7b1f046e8a80a (330877528 bytes, CI run 51684963468)
Known-good fallback kept untouched: installed PC 2.1.16, PC 1.6.26, Android vc263 — nothing installed
Builder: Florence integration subagent (round/pc2117-20261225)
Independent checker (must not be the builder): slice build guardians (WAL/folders/layout/video DELIVER; audio/uploads/widgets HOLD fixed in-round) + GitHub CI

## 1. Control inventory

| Screen / route | Control | Action tried | Expected result | Reverse path tried | Status | Evidence |
|---|---|---|---|---|---|---|
| Files folder | Open deep folder, long name | FolderOpenPlanTest, FolderStatesRenderTest CI | Direct children first paint, empty only after success | Back to parent | pass | CI 51684963468 green; folders CI 51676525058 1609 tests |
| Files/Gallery/Collection | Grid zoom, adaptive columns | AdaptiveLayoutTest CI | Compact exact, wide clamp, 599/600 continuity | Zoom back | pass | screenshots/layout-matrix 10 named shots |
| Audio player | Play, seek, lyrics | Pc2116AudioCoordTest, ProbeRestore, LyricsMatch both suites | Seek claims frontier, probe restores, no flip-flop | Seek back, close evicts coordinator | pass | CI shared 424 tests 0 fail |
| Video player | Play, mini/full, Brightness Auto, tray | Pc2116VideoTest composed proof CI | Session surface set-once, tray ends video area, mini-full 30x under 100ms | Expand mini | held-back | screenshots 01/02/03; real libVLC PC test pending |
| Widgets | Card/Capsule/Island tap, panel, hide/show, drag | WidgetQ4ProofTest 20 cycles, session, split-pane | Not composed in viewer/split, panel survives, one snapshot counts | Hide to tab, tap returns | pass | screenshots/widget-q4-proof active + cycles |
| Widgets | 16 colour presets light/dark | WidgetPresetContrastMatrixTest | Text/accent/chip/on-gradient contrast pass | n/a | pass | screenshots/widget-preset-matrix 32 named |
| Uploads | 500-file batch, pause/resume/cancel | UploadQ5SimulationTest CI | Slots at most 6, percent at most 99 active, no double posts | Cancel/retry | pass | CI shared green; proof-uploads/GATE.md |
| Settings | Widget toggle | Q4 idle-over-settings measure | Idle minimal under 3 percent, actions reachable | Toggle off/on | pass | idle-over-settings.png |
| HTML viewer | Open HTML packaged runtime | CI verifyHtmlEngineRuntime | Scripted page renders in MSI runtime | Close | pass | html-contract-proof.png; HTML frozen |
| TXT viewer | Open TXT | Existing TXT tests CI | Protected behaviour, layout arrow inset only | Close | pass | CI desktop 1035 tests 0 fail |
| Android vc264 | Install over vc263 | Parity patch apply-check on vc263 | Shared slices proven on Android base | n/a | held-back | Patch does not apply, DB v26 vs v25 diverged; no APK, vc263 untouched |

## 2. Visual matrix

| Screen | Portrait/landscape or window size | Theme | Content behind it | Clipping / overlap / scroll checked | Status | Screenshot |
|---|---|---|---|---|---|---|
| Files grid | 360/600/840/1280/1920 | light+dark | bright | No clipped tiles, grid fills pane | pass | screenshots/layout-matrix/ |
| Widgets active | 1280x800 | light | bright | No overlap, chips inside card | pass | widget-q4-proof/active-all-widgets.png |
| Widgets idle Settings | 1280x800 | light | bright | Idle minimal, rows reachable | pass | widget-q4-proof/idle-over-settings.png |
| Widget presets | 640x360 cells | light+dark | gradient | Words and chips readable | pass | widget-preset-matrix/ 32 shots |
| Upload counts | 800x1200 | light | bright | 6 active 494 waiting one snapshot | pass | upload-screenshots/widget-counts-6-running-494-waiting.png |
| Video tray/brightness | composed proof | dark | dark | Tray ends video area, Auto label | held-back | 01-portrait-tray-subtitle.png 02-mini-full-same-frame.png 03-brightness-auto.png |
| Split pane | 1280x800 | light | bright | Suppressed over Transfers/Preview, returns Files | pass | widget-q4-proof/split-pane-*.png |

## 3. Regression sequence

| Previously passed flow | Tried again on this build | Status | Evidence |
|---|---|---|---|
| Open app / home | CI Windows+Linux suites | pass | 1719 tests 424+260+1035, 0 failures, run 51684963468 |
| Open each media kind touched | Audio/video/PDF/HTML/TXT CI | pass | CI green, HTML packaged proof |
| Back/close every new panel | Widget panel, suppression return | pass | WidgetQ4ProofTest |
| Trash/restore/undo/deselect | Existing suites CI | pass | CI green, untouched logic |
| Queue inside its section | Q5 simulation, snapshot counts | pass | CI shared green |
| Android compile/unit/assemble PC lineage | CI Android job | pass | Run 51684963468 Android success, not vc264 |
| macOS build | CI macOS job | held-back | Adoptium API offline setup-java 403, infra only |

## 4. Real-path proof

Real-data scale checked (item count and time to first true number, or none with why): folders plan fixture, 500-file upload simulation, WAL harness peak 8.07MB; real library on his PC test
Cold start checked (fresh, upgrade, force-stop restart, resume, first paint layout, populated scroll, or none with why): none on his PC, nothing installed; CI packaged HTML runtime and folder first-paint tests
Universal surface checked (each changed feature, shortcut, and control on every surface, route, and viewer where it lives, reverse path on each, or none with why): widget suppression viewer/split/route/mini/fullscreen, layout Files/Gallery/Collection/Settings, snapshot card/capsule/island/panel
Queue and blocking prompt checked (pending before and after resume, pause stops enqueueing and running work, force-close recovery, no prompt parks or silently cancels a started batch, or none with why): Q5 kill-mid-commit reconcile, flood/retry named, duplicates never block; real kill untested
Reference capture checked (reference screens, controls, gestures, scroll and wheel actions, and keyboard mapping captured before building and compared side by side, or none with why): none new, round coordinator/vc263 parity base kept, Q4 ported onto it
Batch transfer shape checked (whole nested count at start, active maximum, queued order, next starts on finish, no silent stall or dead resume, single large file continuous or mid-file wait named, or none with why): slots at most 6, percent cap 99, retrying/committing named, preparing excludes retry/commit
App and cache size checked (total app plus cache and data against the user budget, in-app accounting agrees with the operating system total, or none with why): WAL 32MB journal limit and idle truncate harness; installed size untested, MSI 330877528 bytes
Timed feature checked (sync against the real media clock on the proving file and source, background advance, mini and full player, or none with why): lyrics match both suites, audio seek/probe; real song sync on his PC untested
Limits named at completion (known limits, delays, blockers, and untested parts named in the completion message, or none): video libVLC HOLD, Android vc264 held-back, macOS Adoptium outage, nothing installed

| Claim | Real data/server/file used | Hard case used | Status | Evidence |
|---|---|---|---|---|
| WAL bounded | WalMeasureHarnessTest sqlite 3.53.4 | over 32MB idle tick | pass | Peak WAL 8.07MB, guardian DELIVER |
| Folders open | FolderOpenPlanTest EXPLAIN | large fixture plan | pass | CI 51676525058, schema 25.json |
| One snapshot counts | WidgetSnapshotDaoTest, Q5 simulation | 6 running 494 waiting committing | pass | CI green, counts screenshot |
| Widgets never in viewer | Q4Proof 20 cycles split pane | finish inside viewer | pass | cycle screenshots differ |
| Video session/tray | Pc2116VideoTest composed | mini-full 30x under 100ms | held-back | Real libVLC PC test pending |

## 5. Independent check

- Checker read the diff and the filled rows above, then re-tried the highest risk rows without trusting the builder's summary.
- Checker verdict: guardians DELIVER WAL/folders/layout/video; HOLD audio/uploads/widgets fixed in-round and re-proven CI 51684963468 Windows/Linux/Android/AppImage success, macOS Adoptium only
- Rows the checker changed from pass to fail/held-back: video install held-back real libVLC; Android vc264 held-back patch does not apply vc263 DB v26; macOS held-back infra

## 6. Delivery statement

Working (with evidence): PC 2.1.17 MSI ready to install, CI 1719 Windows tests green, 110 screenshots in pc-2.1.17-2026-12-25/screenshots
Held back or hidden (user will not meet it broken): Android vc264 not built vc263 stays, video real-libVLC verdict pending, macOS not delivered
Still only provable on the user's device, in one short ordered test list: install over 2.1.16, deep folder, song seek+lyrics, video mini/full+brightness, upload batch widget counts, HTML/PDF/TXT
Fallback if this build is bad: 2.1.16 and 1.6.26 untouched, uninstall 2.1.17 return to 2.1.16
