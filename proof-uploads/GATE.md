# Gate — uploads slice order 5 (Q5), branch fix/pc2116-uploads, base 092fc571

- [x] Symptom/measure written (MEASURE.md), hypothesis + disproof named
- [x] One slice: committing reconcile, one-snapshot counts/percent,
      pacer reservation + flood recorded at once, retry_after not a
      failed attempt. No schema migration (stage is TEXT, marker
      reuses messageId/remoteFileId columns).
- [x] 500-file simulated run written as a real test
      (UploadQ5SimulationTest: 470 queued incl. 30 duplicates,
      3 killed mid-commit, network drop every 37th, flood wait
      every 53rd, 5 permanent failures, 20 zero-byte placeholders,
      10 cancelled; asserts slots<=6, percent<=99 while active,
      retrying announced, terminal states, posts==1 per file)
- [ ] That test RUN green — UNVERIFIED: gradle daemon dies on
      dispatch in this VM even for an empty project (parallel
      slices, ~1.5GB available; log in gradle-q5.log). Same
      failure the folders slice recorded. Must run in CI / quiet VM:
      :shared:desktopTest --tests "*UploadQ5SimulationTest*"
      :ui:desktopTest --tests "*TransferSnapshotSummaryTest*"
      :ui:desktopTest --tests "*WidgetCountsScreenshotTest*"
- [x] Pacer + batchPercent proven standalone with kotlinc on the
      real files (standalone-pacer-percent.log): 12 sends at
      10/s burst 2 in 1023ms; flood holds other sends 1943ms;
      percent 99 while active, 100 only when idle.
- [x] Snapshot SQL verified against sqlite3 with a mixed table:
      counts and batch byte sums correct, old completed excluded.
- [x] Widget counts screenshot (proof render, labelled; real
      composable test WidgetCountsScreenshotTest writes the true
      PNG when gradle runs): widget-counts-6-running-494-waiting.png
- [x] Already-correct invariants untouched: slots<=6 CAS claim,
      pacer gates sends only, zero-byte placeholder, duplicates
      never block, new folder navigates by returned ID.
- [ ] Android/Windows real-path — UNVERIFIED, no real upload/PC/
      install per task. Merge note: widget slice's
      WidgetFamilyRenderTest fake must override observeSnapshot()
      or its counts read empty (interface default is empty).
- [x] Fallback untouched; install only on his word.

Residual risks: kill between Telegram post and the marker write
(milliseconds) can still double-post — closing it needs a caption
search before resend; flood/disk waits still hold their slot while
waiting (named RETRYING, counts truthful) — releasing needs a
not-before column (schema, serialised per Q7).

## Integration update 2026-12-25 (2.1.17 round, guardian HOLD fixes)

- Snapshot ownership resolved: ONE snapshot only —
  TransferWidgetSnapshot (widgets Q4) wins; uploads
  TransferSnapshot/observeSnapshot removed, percent +
  committing/cancelled fields folded into the widget snapshot,
  TransferStrip rewired to observeWidgetSnapshot.
- preparingCount no longer double-counts RETRYING/COMMITTING
  rows (SQL + task-list summary both exclude them; committing
  has its own count).
- Android TdLibTelegramClient now uses pacedWithFloodRetry
  (parity with desktop; 429 recorded account-wide at once).
- Honesty: the 500-file simulation and screenshot tests are
  still UNVERIFIED until the 2.1.17 CI run on the round branch
  is green — this file does not claim them run. Real-path
  upload on his PC/phone remains his test; nothing installed.
