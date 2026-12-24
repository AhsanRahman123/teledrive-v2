# Gate — pc2116 folders slice (base 092fc571, branch fix/pc2116-folders)

Spec: claude-answers-remaining Q2. Symptom: PC 2.1.15 sections/folder-open
freezes ~5–9.5s on real library (117-shot test); vc262/2.1.15 rows-first
decoration already landed. This slice measures first, fixes only gaps.

## Hypothesis + disproof
H: first paint still pays (a) per-child COUNT×2 in children query,
(b) ORDER BY temp b-tree (no index matching chatId+parent/folder+trashed+sort),
(c) error paging state renders as Empty.
Disproof would be: EXPLAIN shows SEARCH USING INDEX with no TEMP B-TREE and
first-page p95 ≤150ms on fixture; counts absent from open query; Error distinct.
Fixture (VM sqlite3, 1.5 shared CPU — relative only): 15,002 folders /
164,000 files (12k/114k + BIG 20k-child folder + MANY 3k child folders).
Measured BEFORE: children+counts root median 21.9ms, MANY 86.0ms, TEMP B-TREE;
file page BIG name 14.9ms/date 101.1ms median, TEMP B-TREE, hidden/archived
recursive CTE SCAN folders (~0.8ms each — not the bottleneck, left alone);
offset@10000 88.1ms. With matching indexes: children plain 0.4ms root,
file page 0.2ms name/date, no TEMP B-TREE (id tiebreak only).
H confirmed for (a)(b); (c) by code read (no LoadState.Error branch).

## Checklist
- [x] Symptom, device, data set, failure rate written (above; PC real library)
- [x] Failing repro run developer-side (fixture EXPLAIN+timings, /tmp scripts)
- [x] Contract cited (Q2 invariants + pass marks)
- [x] Hypothesis + disproving log line; unproven marked (below)
- [x] DB backup/rollback: additive indexes only, IF NOT EXISTS; rollback =
      previous build ignores extra indexes; no row touched. MERGE NOTE:
      Android vc262 already DB v25 — renumber MIGRATION_24_25 on merge.
- [x] One slice ~135 insertions incl. comments/migration wiring, excl tests
- [x] Same repro passes (fixture AFTER, migration indexes): children root
      0.46ms median SEARCH index_folders_..._name no temp b-tree; file page
      BIG name/modified/added/size 0.15-0.17ms median SEARCH USING INDEX;
      offset@10000 8.68ms. All << 150ms first-page / 100ms next-page marks
      (VM CPU, relative). Counts off open path; decoration counts root
      19.8ms / MANY 18.6ms median async.
- [ ] Regression test passes with it — UNVERIFIED: gradle daemon killed
      repeatedly (cell memory, sibling slice builds 2x~2GB daemons;
      even empty-project gradle help dies). Tests written:
      FolderOpenFirstPaintTest (unknown counts), FolderOpenPlanTest
      (EXPLAIN SEARCH USING INDEX), FolderStatesRenderTest (screenshot
      PNG + states), ReleaseUpgradeMigrationTest wired to v25.
      Schema 25.json will be generated on first successful build.
- [ ] Fault cases: sync burst test exists; error state code-only UNVERIFIED
- [x] Timings within pass marks on fixture (above); return ≤100 same
      scroll UNVERIFIED on device (path unchanged)
- [ ] Screenshot matrix — UNVERIFIED (test written, not run)
- [x] Android + Windows UNVERIFIED (no install/PC per task)
- [ ] Fresh checker (parent/guardian)
- [x] Second failed fix rule noted
- [x] Every claim evidence or UNVERIFIED
- [x] Fallback untouched (2.1.15/1.6.26 not installed over; no install)
- [x] Five-line handoff (in slice report)
- [x] Install only on user's word (none)

## Known spec gaps NOT fixed here (smallest-diff rule)
- folder_stats maintained table: not built; counts move to coalesced
  decoration instead (open path invariant met, recount = decoration query).
- Keyset paging: offset Paging3 kept; with matching index deep page
  9.1ms median fixture (≤100 pass mark). Page size 60 vs spec 100–200.
- Favorites/archived/hidden/search folder queries still carry per-child
  COUNT (not folder-open path; search LIMITed).
- Fresh-install DB: Room @Index cannot declare COLLATE NOCASE, so fresh
  name indexes are BINARY (SEARCH + temp b-tree over folder scope);
  migrated DBs (his real one) get NOCASE via migration SQL.
- Shell-before-DB: startup slice owns it; section-state survival already
  present (SavedStateHandle selection/scroll + FolderViewMemory +
  cachedIn paging + WhileSubscribed 5s) — verified by code read only.

## CI verification (2.1.17/vc264 integration, 2026-12-25)
Local gradle infeasible: sibling daemons ~4.8GB RSS, <1GB available.
CI run 51671261934 (workflow_dispatch): Linux+Windows desktopTest
404 tests, 1 failed — FolderOpenPlanTest: planner chose
index_files_chatId_isArchived_trashedAt + TEMP B-TREE because page
query filters isHidden/isArchived but Q2 indexes omitted them.
Fix: flags+id inside every Q2 index (entities+migration+test names),
verified in sqlite3 EXPLAIN before commit. DB renumber: round base
(2.1.16/vc263) is DB v24 (TeleDriveDatabase version=24, schemas to
24.json, top migration 23_24), so 24->25 fits round as-is; only if
vc263's separate Android-line v25 must also land in vc264 do these
indexes renumber to MIGRATION_25_26 / DB v26 / 26.json.
CI run 51672289580: plan now SEARCH USING COVERING INDEX (exact Q2
index); test string "SEARCH files USING INDEX" rejected COVERING.
Assertion fixed to SEARCH USING + exact index name (no weakening:
SCAN and temp-b-tree checks unchanged).
CI run 51673210048: Linux/Windows/Android/AppImage success;
Windows test-results 1609 tests, 0 failures, 1 skipped
(FolderOpenPlan 1, FirstPaint 3, FolderStatesRender 1,
ReleaseUpgradeMigration 1 — all pass). macOS failed at
setup-java (infra), rerun attempt 2. Room 25.json taken from
room-schemas-windows artifact and committed.
