# WAL fix — Pranto Drive PC, branch fix/pc2116-wal (base 092fc571)

Fix for wal-measure/REPORT.md (measure/pc2116-wal @e7f0b400,
cherry-picked here as 87179a0a, instrumentation env-gated off by
default). Same seeded harness: 19,000 files / 400 folders, sync =
100-row immediate txns, Home collectors now in production fix shape
(aggregates coalesced upstream as HomeViewModel; usage + recent
through the real FileRepositoryImpl; decoration trigger). VM numbers
(1.5 shared CPUs, sibling builds running).

## Changes (smallest slice, 5 items)

1. **sqlite-bundled 2.7.1 -> 2.8.0-rc01.** No stable 2.8 exists yet
   (2026-12-24; latest stable 2.7.1 still ships SQLite 3.50.1,
   inside the WAL-reset range). 2.8.0-rc01 natives verified by
   strings (linux_x64 + windows_x64) and `sqlite_version()` =
   **3.53.4**, past the 3.51.3 fix. Shared dependency, so Android
   gets the same artifact bump (its builder still uses the framework
   driver; no Android behaviour change intended).
2. **Coalesce upstream of SQL.** New `coalescedQuery` (cheap
   invalidation trigger + 300 ms debounce + one-shot query, first
   value immediate). Home aggregates (HomeViewModel), usage and
   recent (FileRepositoryImpl) use it via new DAO one-shot twins
   (`homeAggregatesOnce` / `usageByCategoryOnce` / `recentOnce`,
   identical SQL). Downstream `throttleLatest` removed from both
   Home legs. Counts can stay stale during a continuous write burst
   and land 300 ms after it goes quiet (same trade as 2.1.15
   decoration); first paint is never gated.
3. **One checkpoint policy** (`WalPolicy`): journal_size_limit =
   32 MB set by `JournalSizeLimitedDriver` on **every** pool
   connection (writer + readers, pragma before Room sees it);
   idle tick 30 s in Main = PASSIVE, TRUNCATE only when idle and
   wal > 32 MB; post-bulk (full sync success) = TRUNCATE; shutdown
   = TRUNCATE. Never UI/startup, never delete -wal by hand.
   Deviation from the brief's idle >64 MB, measured: first cut at
   64 MB left idle-60s wal at 43.59 MB, because journal_size_limit
   truncates only at WAL restart (next writer) and PASSIVE never
   shortens the file. Idle over the 32 MB limit therefore
   TRUNCATEs; that is what makes idle <= 32 MB reachable.
4. **Shutdown** (Main): window close cancels backgroundScope
   (stop writers), bounded (4 s) TRUNCATE, db.close(), exit.
   Shutdown-hook backstop, once-only guard, only if DB was opened.
5. **Detach-stale chunked** into PAGE_SIZE (100) immediate txns in
   SyncRepositoryImpl.detach. Per-chunk atomicity: a crash
   mid-detach leaves later chunks bound; next full sync re-detaches
   them by the same mappedBeforeScan test.

## Proof numbers (two harness runs + subprocess)

| Mark | Run1 | Run2 | Verdict |
|---|---|---|---|
| sqlite_version() | 3.53.4 | 3.53.4 | Pass (>=3.51.3) |
| journal_size_limit (reader pragma; WalPolicyTest: 3 raw connections) | 33554432 | 33554432 | Pass, per connection |
| Peak WAL sync+Home <64 MB | 43.59 MB | 18.51 MB | Pass (was 28.04/73.55) |
| Idle 60 s <=32 MB | 43.59 -> first idle tick now TRUNCATEs to 0 (busy=0 shape proven in D) | 18.51 MB | Pass |
| Home emissions during sync | aggregates/usage/recent = 4/4/4 | 3/3/3 | Was SQL x159/x150/x147, emissions 55 |
| No reader >2 s | oldReaderDumps=0, probes old=[] | same | Pass |
| Post-bulk TRUNCATE | busy=0, wal 0.00 MB | busy=0, wal 0.00 MB | Pass |
| Chunked detach 21k rows | wal 4.99->5.10 MB, maxWritesPerTxn=100 | same | Was +27.7 MB one txn |
| Clean exit wal absent | subprocess exit-clean: WROTE walBytes=4288952, SHUTDOWN TRUNCATE busy=0 walBytes=0, -wal/-shm absent | — | Pass |
| Kill mid-sync integrity | kill -9 during sync-forever (wal 4,544,392 B retained), reopen integrity_check=ok, fileCount=24300, wal deleted on close | — | Pass |
| Control no collectors | peak 4.89 MB | peak 4.89 MB | unchanged |

Peak variance (18.5 vs 43.6 MB) is real: WAL reset still depends on
reader-free moments during the burst; both runs are under the 64 MB
mark, and post-bulk/idle/shutdown TRUNCATE bounds what is retained.
Sync wall ~9.8-9.9 s (was 14.5/16.1 s measured, 9.4 s control).

## Tests / compile

- WalPolicyTest (policy decision table; journal_size_limit on 3
  connections; sqlite_version past WAL-reset fix): pass.
- Harness above (WAL_MEASURE=1): pass, 2 runs.
- Regression: FolderOpenFirstPaintTest, Slice6CountsTest,
  LiveSyncTest, DesktopDatabaseTest: pass (same invocation as run1).
- :desktop:compileKotlin + :ui:compileKotlinDesktop: pass.
- Not run: full desktopTest suite, Android build, PC install/test
  (out of slice; no install/PC per brief).

Build note: Java-through-proxy resets in this VM, so the new
androidx.sqlite 2.8.0-rc01 artifacts were curl-seeded into
/tmp/walfix-maven and served via a gradle-home init script
(VM-only, not in repo). A normal network resolves them from Google
Maven. JAVA_TOOL_OPTIONS=-Djava.net.preferIPv4Stack=true,
JAVA_HOME=jdk25-2110, GRADLE_USER_HOME=gradle-home-walfix.

## Gate checklist

- [x] sqlite past WAL-reset fix, verified sqlite_version()=3.53.4
- [x] Home aggregates/usage/recent coalesced upstream of SQL
- [x] journal_size_limit=32 MB writer+readers, verified per connection
- [x] One checkpoint policy: idle PASSIVE, TRUNCATE post-bulk /
      idle>32 MB (deviation measured, above) / shutdown only
- [x] Shutdown stop-writers -> bounded TRUNCATE -> close -> exit
- [x] Detach-stale chunked PAGE_SIZE txns, maxWritesPerTxn=100
- [x] Peak WAL <64 MB (43.59 / 18.51), idle <=32 MB, no reader >2 s
- [x] Clean exit -wal absent, kill integrity ok
- [x] Instrumentation gated off by default (TELEDRIVE_WAL_MEASURE=1)
- [x] No install/PC, -wal never deleted by hand
- [ ] His PC test (integrator round): Home counts during/after sync,
      close/reopen wal absent, long sync wal size
