# Audio coordinator proof evidence (slice order 3)

Fixture (synthetic, never LIFE files; not committed, regenerate):
```
mkdir -p fixture
ffmpeg -f lavfi -i "sine=frequency=440:sample_rate=44100:duration=369" \
  -ac 1 -codec:a libmp3lame -b:a 320k -write_xing 1 -id3v2_version 3 \
  -metadata title="Synthetic Long Mono" -metadata artist="Coord Fixture" \
  fixture/long-mono-320.mp3   # 14,762,418 B, Info at frame+21, no TLEN
ffmpeg -f lavfi -i "sine=frequency=330:sample_rate=44100:duration=30" -ac 2 \
  -codec:a libmp3lame -b:a 192k fixture/control-stereo.mp3
ffmpeg -f lavfi -i "sine=frequency=262:sample_rate=44100:duration=30" -ac 2 \
  -codec:a aac -b:a 128k fixture/control.m4a
ffmpeg -f lavfi -i "sine=frequency=392:sample_rate=48000:duration=30" -ac 2 \
  -codec:a libopus -b:a 96k fixture/control.opus
python3 proof_harness.py
```

Result: proof-verdict.txt all PASS; proof-screenshot.png;
proof-log-excerpt.txt (range-vs-available lines); proof-results.json.
20/20 cold, first sound max 1.895 s at 1.5 MB/s fake Telegram,
seek 90% first chunk 0.805 s, duration 369.0 = local, 0 flip-flops,
no tail fetch before play, probe restores head, controls play.
Client is ffmpeg (demuxer proxy). mpv/PC and Android device
UNVERIFIED — slice order: no install, no PC.

Kotlin: Gradle daemon socket denied in VM, so changed files were
compiled with kotlinc-embeddable 2.4.20 from the local cache
(stub TelegramClient/LyricsSearchHit only) and JUnit run directly:
Pc2116AudioCoordTest + Pc2116ProbeRestoreTest +
Pc2116AudioCoordLyricsTest = 10/10 OK. MediaStreamServer +
ActiveStream compile OK. Android Media3 APIs verified by javap
against media3 1.11.1 AARs (DefaultExtractorsFactory is
androidx.media3.extractor; setConstantBitrateSeekingEnabled,
ProgressiveMediaSource.Factory(DataSource.Factory,
ExtractorsFactory), MediaItem.Builder.setMimeType all present).
Full Gradle build/test remains for CI/integration.
