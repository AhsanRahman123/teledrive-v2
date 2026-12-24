# Audio coordinator slice (order 3) — hypothesis + evaluation

Spec: claude-answers-remaining Q1 + methods §4. Held branch
fix/pc2116-audio @6d3a5b61 cherry-picked clean onto 092fc571
as 501b8c7c in worktree pc2116-audio2 / fix/pc2116-audio-coord.

## Held fix verdict
Sound, keep: exact Content-Length audio main reader (no EOF size
probe), HEAD length, probe window restore, 1 MiB head prime,
recording-stamp lyrics guard. Video main reader chunked untouched.

## Gaps vs spec (smallest slice)
1. One coordinator per file owns offset — PARTIAL. Frontier/probe
   state lived per byte-source instance; a replacement source for
   the same TDLib file reset it to 0 and could flip-flop against
   the window. Seek's first chunk also looked like a probe:
   requests head->seek->head(restore)->seek = flip-flop.
   Fix: per-fileId coordinator in companion (shared across
   instances) + main-reader hint from the edge (server epoch /
   Android DataSource) so a seek claims the frontier at once and
   only bounded probes restore. Disproof log line: a seek showing
   REQUEST ...->seek then ->head then ->seek again.
2. 0 never EOF — VIOLATED on Android: TelegramDataSource and
   PartedTelegramDataSource returned RESULT_END_OF_INPUT on an
   empty read with bytes remaining. Fix: throw IOException;
   END only when bytesRemaining == 0. Desktop server already
   truncates exact-length body on empty (honest failure), now logs.
3. Range-vs-available logging — ABSENT. Fix: SafeLog.d (verbose)
   one RANGE line per read (offset/len/total/dlOffset/availEnd/
   returned/waitMs/outcome) + REQUEST line per offset change with
   reason + flip-flop count. No extra TDLib call per chunk:
   availEnd from the info already fetched in awaitAvailable,
   else last known window end.
4. Mono Xing offset 21 — no in-app MP3 probe exists (mpv/Media3
   own demuxing); nothing to fix in code. Fixture proof: Info at
   frame+21, channel mode mono, no TLEN, ffprobe duration exact.
5. No tail fetch before play — exact length + prime already
   remove the need; withholding a probe read would deadlock a
   demuxer waiting on it, so serve+restore stays. Proof: 20 cold
   starts, 0 tail ranges before first byte.
6. Android MIME + CBR seeking — ABSENT: MediaItem.fromUri(
   "telegram://stream"), default extractors, pure sniffing.
   Fix (audio only, video locked): mime from file name via
   MimeTypes, DefaultExtractorsFactory
   .setConstantBitrateSeekingEnabled(true).
7. Lyrics title+artist+duration — PARTIAL: unknown artist or
   duration counted as agreement; tolerance 2.5s/1%. Fix: strict
   (cacheable) synced lyrics require all three present and
   agreeing within ±2s. Loose show-but-don't-cache path kept
   (LyricsPlus has no identity; killing it regresses working
   synced lyrics) — documented deviation from Q1 letter.

## Proof plan
Synthetic 369s mono 320k fixture (never LIFE files), single-window
fake Telegram at 1.5 MB/s, exact-length HTTP, ffmpeg demuxer:
20/20 cold, first sound ≤5s, seek 90% ≤5s, duration ±1s,
0 flip-flops, MP3/M4A/Opus controls. Kotlin unit tests pin
coordinator/hint/lyrics; Android compile-checked if toolchain
allows, device UNVERIFIED. No install, no PC.
