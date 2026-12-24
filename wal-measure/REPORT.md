# WAL measurement — Pranto Drive PC 2.1.15 base (092fc571), branch measure/pc2116-wal

Measurement only, no fix. Seeded shape: 19,000 files / 400 folders
(db ≈29 MB), sync writes = 100-row immediate transactions (real
SyncRepositoryImpl PAGE_SIZE), Home collectors = observeHomeAggregates
+ observeUsageByCategory throttled 300 ms downstream (as HomeViewModel)
+ observeRecent(60) + observeDecorationInvalidation. Two full runs
(run1, run2) in this VM (1.5 shared CPUs, sibling builds running —
absolute times are VM numbers, not his PC; ratios/deltas are the signal).

## 1. SQLite version vs WAL-reset bug — AFFECTED

- `sqlite_version()` from the bundled driver = **3.50.1**
  (androidx.sqlite:sqlite-bundled 2.7.1, gradle/libs.versions.toml).
  Native strings in both linux_x64 and windows_x64 libs: 3.50.1.
- WAL-reset corruption bug: likely present 3.7.0–3.51.2, fixed
  3.51.3, backports 3.44.6 / 3.50.7 (sqlite.org WAL doc §11).
  **3.50.1 is inside the affected range.** Conditions (WAL + ≥2
  connections + simultaneous write/checkpoint) are exactly this app's
  shape (Room pool 4R+1W observed: 5 connections). Rare, but the
  upgrade is not optional hygiene — smallest fix direction includes
  bumping sqlite-bundled to a release shipping ≥3.51.3 (or 3.50.7+).
- Live pragmas (production builder shape): journal_mode=wal,
  page_size=4096, wal_autocheckpoint=1000 (default),
  **journal_size_limit=-1 (unlimited)**, synchronous=1/NORMAL
  (Room sets it), busy_timeout=3000 (Room sets it). No pragma,
  checkpoint, or db.close() anywhere in desktop/shared production code.

## 2. Evidence table (which cause?)

| Suspect | Test | Measured | Verdict |
|---|---|---|---|
| Long-lived reader | Registry dump >2 s every 1 s during sync; max statement ages | No reader >2 s in either run (dumps always empty). Max ages: usage 253 ms, recent 190 ms, aggregates 100 ms. 0–3 open readers at probe instants | **Not a single long-lived reader** |
| Reader-overlap starvation | Sync 19k WITH Home collectors vs control WITHOUT | WAL peak 73.55 MB (run1) / 28.04 MB (run2) vs **4.89 MB control** (5.7–15×). Sync wall 14.5/16.1 s vs 9.4 s. Probes: occasional busy=1, checkpointed lagging log (444/224) | **Yes — primary growth cause during sync** |
| Downstream throttle not bounding SQL | SQL executions vs downstream emissions (run2) | aggregates SQL ×159 vs 55 emissions; usage ×150 vs 55; recent ×147; decoration ×159. throttleLatest(300) sits downstream of Room re-query | **Confirmed: ~3× re-query, readers re-pin constantly** |
| Oversized txn | One txn, 21,000 upserts (detach-shaped) | WAL 4.99 → 32.70 MB in one commit (+27.7 MB), txn 7.25 s, maxWritesPerTxn=21000. Normal sync max = 100 writes/txn, max write-txn 187 ms | **Not sync; yes for detach-stale** (finishSync detach = one unbounded txn) |
| Never truncated / retained | After sync: probe log=checkpointed=5567 pages, WAL file 28.04 MB; idle 60 s; collectors off | WAL unchanged 28.04 MB through idle 60 s and after collectors off. PASSIVE checkpoint does not shrink file. TRUNCATE → 0. journal_size_limit=-1 | **Yes — retention cause: high-water mark stays forever** |
| Pinned reader (remove/restore) | Raw reader stepped+held, +3,000 rows, then released | While pinned: checkpointed=0 (stall). After release: checkpointed=9457/9457 | Mechanism proven; not present in app collectors |
| Clean exit | Subprocess exit-no-close (current Main.kt shape) vs exit-close | No-close: -wal (4.56 MB) + -shm retained. Close: both deleted | **App never closes DB → WAL retained across restarts** |
| Kill mid-sync | kill -9 during sync writes, reopen | integrity_check=ok, count consistent (34,200), WAL recovered then deleted on close | Pass |

282 MB on his PC reads as: starvation growth during a long sync
(collectors re-pinning) + never-truncated retention + no close on
exit, accumulated over sessions. No single reader and no sync txn
needs to be oversized to explain it. Detach-stale can add a
one-commit jump on top.

## 3. Timings (process / db-open / first-query / first-list)

Subprocess cold runs ×10 each on 26,000-file DB, retained-WAL
(4.56 MB, copied db+wal+shm together) vs checkpointed duplicate:

- Retained-WAL: dbOpen median ≈0.62 s, firstQuery ≈4.07 s,
  firstList ≈4.20 s (worst 7.91 s).
- Checkpointed: dbOpen median ≈0.74 s, firstQuery ≈4.67 s,
  firstList ≈4.85 s (worst 6.24 s).

WAL presence makes no measurable difference (retained was faster —
noise/contention). The ~3.5 s dbOpen→firstQuery gap is JVM/Room
class-load + JIT + cold page cache in this VM, present in both
shapes: **do not assume WAL causes the freeze**; this measurement
does not support WAL as the cold-start cost. First-frame (Compose)
not measured here — startup slice owns it. Cold <1.5 s pass mark
cannot be verdicted from this VM; needs his PC or the startup
harness with JFR on the UI thread.

## 4. Pass marks vs measured

| Mark | Measured | Verdict |
|---|---|---|
| Cold usable median/worst 10 <1.5 s | VM first-list median ≈4.2–4.9 s, WAL-independent | Not verdicted here (VM ≠ PC, no first-frame) |
| Peak WAL during sync <64 MB | 28.04 MB run2, **73.55 MB run1** | **Fail** (variance itself is the finding) |
| After 60 s idle ≤32 MB | 28.04 MB, unchanged from peak; run1 shape would stay 73.55 | **Fail by mechanism** (never shrinks) |
| No reader >2 s after sync | Max 253 ms, none >2 s | Pass |
| -wal absent/0 after clean exit | Retained (no db.close in app) | **Fail** |
| Kill mid-sync integrity | ok | Pass |

## 5. Smallest fix direction (not implemented)

1. Upgrade sqlite-bundled past the WAL-reset fix (≥3.51.3 / 3.50.7 line).
2. Reader gaps first: coalesce upstream of SQL for Home aggregates/
   usage like 2.1.15 decoration already does (cheap invalidation
   trigger + debounce + one-shot query); recent(60) same treatment
   or accept. This kills starvation growth at the source.
3. journal_size_limit=32 MB per connection (writer+readers, verified
   per connection) + one checkpoint policy: default autocheckpoint
   with idle PASSIVE, TRUNCATE only after bulk sync/idle >64 MB and
   at shutdown — never UI/startup.
4. Shutdown: stop writers → bounded TRUNCATE → db.close() → exit.
5. Chunk detach-stale into PAGE_SIZE txns like sync pages.

## 6. Instrumentation (removable, small)

- `shared/src/desktopMain/.../database/WalMeasure.kt` — driver/
  connection/statement wrapper (cycle-aware: Room caches prepared
  statements), open-reader registry with >2 s dump + stacks, txn
  timing/write marks, WAL sampler. One file.
- `DesktopModules.kt` — 8-line env gate: wraps driver only when
  TELEDRIVE_WAL_MEASURE=1. Off by default, zero behaviour change.
- `shared/src/desktopTest/.../WalMeasureHarnessTest.kt` — gated by
  WAL_MEASURE=1 env, skipped otherwise. `WalMeasureMain.kt` —
  subprocess modes (cold/exit-no-close/exit-close/sync-forever/
  integrity). Delete these 4 touches to remove entirely.
- Never deleted -wal by hand; all WAL removal via checkpoint/close.

Build note for this VM: Gradle daemon + test workers need
JAVA_TOOL_OPTIONS=-Djava.net.preferIPv4Stack=true (Java loopback
accept otherwise never fires in the sandbox) and JAVA_HOME=
jdk25-2110 with GRADLE_USER_HOME=gradle-home-wal2116, --offline.
