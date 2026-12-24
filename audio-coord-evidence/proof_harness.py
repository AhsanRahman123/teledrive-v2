#!/usr/bin/env python3
"""Audio coordinator proof harness (slice order 3, 2026-12-24).

Models the shipped contract, not the Kotlin code directly:
- exact Content-Length + 206 Content-Range + Accept-Ranges + HEAD
  (MediaStreamServer audio main reader, held 6d3a5b61)
- one Telegram download window per file; re-target resets the
  contiguous prefix; earlier-window bytes stay readable
  (TelegramMediaByteSource + probe restore + prime threshold)
- prime: engine gets the URL only after 1 MiB head prefix
  (AudioPlaybackService.audioPrimeReady), 8 s cap
- range-vs-available log line per read (new coordinator logging)

Client is ffmpeg (demuxer proxy; mpv/Android device UNVERIFIED).
Fixture: synthetic 369 s mono 320k MP3, ID3v2, Info at frame+21,
no TLEN. Never any real LIFE file.
"""
import json, os, re, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

HERE = os.path.dirname(os.path.abspath(__file__))
RATE = 1_500_000          # bytes/s fake Telegram (>= spec 1 MB/s)
PRIME = 1024 * 1024
PROBE_MAX = 1024 * 1024
PROBE_JUMP = 2 * 1024 * 1024
CHUNK = 256 * 1024

class Coordinator:
    """One per file: owns download offset, frontier, probe state."""
    def __init__(self, data: bytes, name: str):
        self.data, self.name = data, name
        self.total = len(data)
        self.lock = threading.Lock()          # serialized reads
        self.win_offset = 0
        self.win_since = None                 # None = no request yet
        self.intervals = []                   # downloaded [a,b)
        self.main_window = 0
        self.frontier = 0
        self.last_probe_end = -1
        self.requests = []                    # (offset, reason)
        self.log = []
        self.t0 = time.monotonic()
        self.first_byte_at = None
        self.tail_before_play = []

    def _prefix(self):
        if self.win_since is None:
            return 0
        grown = int((time.monotonic() - self.win_since) * RATE)
        return min(grown, self.total - self.win_offset)

    def _covered(self, pos, n):
        end = pos + n
        cur = pos
        for a, b in sorted(self.intervals + [(self.win_offset,
                                             self.win_offset + self._prefix())]):
            if a <= cur < b:
                cur = max(cur, b)
            if cur >= end:
                return True
        return cur >= end

    def request(self, offset, reason):
        # record downloaded interval of outgoing window before reset
        p = self._prefix()
        if p > 0:
            self.intervals.append((self.win_offset, self.win_offset + p))
        prev = self.requests[-1][0] if self.requests else None
        self.requests.append((offset, reason))
        self.win_offset = offset
        self.win_since = time.monotonic()
        self.log.append(
            f"t={time.monotonic()-self.t0:7.3f} REQUEST file={self.name} "
            f"offset {prev}->{offset} reason={reason} total={self.total}")

    def prime(self):
        """Resolve + prime from 0; wait head prefix >= PRIME (8s cap)."""
        with self.lock:
            self.request(0, "prime")
        deadline = time.monotonic() + 8
        while time.monotonic() < deadline:
            if self.win_offset == 0 and self._prefix() >= min(PRIME, self.total):
                return True
            time.sleep(0.02)
        return False

    def read(self, pos, n, reader, main=True):
        """Exactly n bytes or raise; empty only at real EOF."""
        started = time.monotonic()
        with self.lock:
            if pos >= self.total:
                return b""
            n = min(n, self.total - pos)
            probe = (not main and pos != self.last_probe_end and n <= PROBE_MAX and
                     (pos > self.frontier + PROBE_JUMP or
                      pos + n < self.main_window - PROBE_JUMP))
            if probe and self.first_byte_at is None:
                self.tail_before_play.append(pos)
            avail_at_entry = self.win_offset + self._prefix()
            deadline = time.monotonic() + 30
            while not self._covered(pos, n):
                if time.monotonic() > deadline:
                    raise TimeoutError(f"range {pos}+{n} not delivered")
                # re-target only when window cannot reach the range
                prefix_end = self.win_offset + self._prefix()
                if pos < self.win_offset or pos > prefix_end + n:
                    self.request(pos, "probe" if probe else "seek/wait")
                time.sleep(0.01)
            data = self.data[pos:pos + n]
            if probe:
                self.last_probe_end = pos + n
                self.request(self.main_window, "probe-restore")
            else:
                self.last_probe_end = -1
                far = (pos > self.frontier + PROBE_JUMP or
                       pos + n < self.main_window - PROBE_JUMP)
                if far:
                    self.main_window = pos
                    self.frontier = pos + n
                elif pos <= self.frontier + n and pos + n > self.frontier:
                    self.frontier = pos + n
            wait_ms = int((time.monotonic() - started) * 1000)
            self.log.append(
                f"t={time.monotonic()-self.t0:7.3f} RANGE reader={reader} "
                f"offset={pos} len={n} total={self.total} "
                f"dlOffset={self.win_offset} availEnd={avail_at_entry} "
                f"returned={len(data)} waitMs={wait_ms} "
                f"outcome={'probe' if probe else 'data'}")
            if self.first_byte_at is None and not probe:
                self.first_byte_at = time.monotonic()
            return data

    def flip_flops(self):
        offs = [o for o, _ in self.requests]
        seq = [o for i, o in enumerate(offs) if i == 0 or o != offs[i-1]]
        return sum(1 for i in range(2, len(seq)) if seq[i] == seq[i-2])

def serve(coord: Coordinator, mime: str):
    class H(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"
        def log_message(self, *a): pass
        def _range(self):
            h = self.headers.get("Range")
            if not h:
                return 0, coord.total - 1, False
            m = re.match(r"bytes=(\d*)-(\d*)", h)
            if not m:
                return None
            a, b = m.group(1), m.group(2)
            if a == "":
                return max(0, coord.total - int(b)), coord.total - 1, True
            start = int(a)
            if start >= coord.total:
                return None
            end = min(int(b), coord.total - 1) if b else coord.total - 1
            return start, end, True
        def do_HEAD(self): self._handle(head=True)
        def do_GET(self): self._handle(head=False)
        def _handle(self, head):
            r = self._range()
            if r is None:
                self.send_response(416)
                self.send_header("Content-Range", f"bytes */{coord.total}")
                self.send_header("Content-Length", "0")
                self.end_headers()
                return
            start, end, ranged = r
            length = end - start + 1
            self.send_response(206 if ranged else 200)
            self.send_header("Content-Type", mime)
            self.send_header("Accept-Ranges", "bytes")
            if ranged:
                self.send_header("Content-Range",
                                 f"bytes {start}-{end}/{coord.total}")
            self.send_header("Content-Length", str(length))  # exact
            self.end_headers()
            if head:
                return
            pos = start
            try:
                while pos <= end:
                    data = coord.read(pos, min(CHUNK, end - pos + 1),
                                      reader=self.client_address[1])
                    if not data:
                        break  # real EOF only
                    self.wfile.write(data)
                    self.wfile.flush()
                    pos += len(data)
            except (BrokenPipeError, ConnectionResetError, TimeoutError):
                pass
    srv = ThreadingHTTPServer(("127.0.0.1", 0), H)
    threading.Thread(target=srv.serve_forever, daemon=True).start()
    return srv, f"http://127.0.0.1:{srv.server_address[1]}/stream/{coord.name}"

def first_sound(url, seek=None, seconds=3):
    """Wall time to first decoded PCM bytes; also decoded duration."""
    cmd = ["ffmpeg", "-v", "error"]
    if seek is not None:
        cmd += ["-ss", str(seek)]
    cmd += ["-i", url, "-t", str(seconds), "-f", "s16le", "-ac", "1",
            "-ar", "44100", "-"]
    t0 = time.monotonic()
    p = subprocess.Popen(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE)
    first = None
    total = 0
    while True:
        chunk = p.stdout.read(65536)
        if not chunk:
            break
        if first is None:
            first = time.monotonic() - t0
        total += len(chunk)
    err = p.stderr.read().decode()
    p.wait(timeout=30)
    return first, total / (44100 * 2), p.returncode, err.strip()

def run_one(path, mime, seek=None, seconds=3):
    data = open(path, "rb").read()
    coord = Coordinator(data, os.path.basename(path))
    srv, url = serve(coord, mime)
    try:
        t0 = time.monotonic()
        primed = coord.prime()
        prime_s = time.monotonic() - t0
        first, decoded_s, rc, err = first_sound(url, seek=seek, seconds=seconds)
        return {
            "file": os.path.basename(path), "primed": primed,
            "prime_s": round(prime_s, 3),
            "first_sound_s": None if first is None else round(prime_s + first, 3),
            "decoded_s": round(decoded_s, 3), "rc": rc, "err": err,
            "requests": coord.requests, "flip_flops": coord.flip_flops(),
            "tail_before_play": coord.tail_before_play,
            "log": coord.log,
        }
    finally:
        srv.shutdown()

def main():
    fx = os.path.join(HERE, "fixture")
    long_mp3 = os.path.join(fx, "long-mono-320.mp3")
    results = {"rate_Bps": RATE, "cold_starts": [], "controls": []}
    for i in range(20):
        r = run_one(long_mp3, "audio/mpeg")
        results["cold_starts"].append(r)
        print(f"cold {i+1:2d}/20 first={r['first_sound_s']}s "
              f"decoded={r['decoded_s']}s rc={r['rc']} "
              f"requests={r['requests']} flips={r['flip_flops']} "
              f"tailBeforePlay={r['tail_before_play']}")
    # duration via ffprobe over the same exact-length stream
    data = open(long_mp3, "rb").read()
    coord = Coordinator(data, "long-mono-320.mp3")
    srv, url = serve(coord, "audio/mpeg")
    try:
        coord.prime()
        out = subprocess.run(
            ["ffprobe", "-v", "error", "-show_entries", "format=duration",
             "-of", "csv=p=0", url], capture_output=True, text=True, timeout=60)
        results["stream_duration_s"] = float(out.stdout.strip())
        results["duration_requests"] = coord.requests
        results["duration_log"] = coord.log
    finally:
        srv.shutdown()
    local = subprocess.run(
        ["ffprobe", "-v", "error", "-show_entries", "format=duration",
         "-of", "csv=p=0", long_mp3], capture_output=True, text=True)
    results["local_duration_s"] = float(local.stdout.strip())
    print(f"duration stream={results['stream_duration_s']} "
          f"local={results['local_duration_s']}")
    # seek to 90%: a player seek is a new main-reader range
    # connection at the 90% byte offset (ffmpeg -ss over HTTP
    # discards sequentially and does not model this). Fetch
    # 3 s of audio through the coordinator and decode the slice.
    data = open(long_mp3, "rb").read()
    coord = Coordinator(data, "long-mono-320.mp3")
    t0 = time.monotonic()
    coord.prime()
    seek_at = int(len(data) * 0.9)
    want = 320_000 // 8 * 3
    got = b""
    first_chunk_s = None
    while len(got) < want:
        chunk = coord.read(seek_at + len(got),
                           min(CHUNK, want - len(got)),
                           reader="seek", main=True)
        if first_chunk_s is None:
            first_chunk_s = time.monotonic() - t0
        got += chunk
    dec = subprocess.run(
        ["ffmpeg", "-v", "error", "-f", "mp3", "-i", "pipe:0",
         "-f", "s16le", "-ac", "1", "-ar", "44100", "-"],
        input=got, capture_output=True)
    r = {"first_sound_s": round(first_chunk_s, 3),
         "decoded_s": round(len(dec.stdout) / 88200, 3),
         "rc": dec.returncode, "requests": coord.requests,
         "flip_flops": coord.flip_flops(), "log": coord.log}
    results["seek90"] = r
    # probe injection: bounded tail probe mid-play restores head
    coord = Coordinator(data, "long-mono-320.mp3")
    coord.prime()
    coord.read(0, CHUNK, reader="main", main=True)
    coord.read(len(data) - 128 * 1024, 128 * 1024,
               reader="probe", main=False)
    coord.read(CHUNK, CHUNK, reader="main", main=True)
    results["probe_injection"] = {
        "requests": coord.requests, "log": coord.log}
    print(f"probe-injection requests={coord.requests}")
    print(f"seek90 first={r['first_sound_s']}s decoded={r['decoded_s']}s "
          f"requests={r['requests']} flips={r['flip_flops']}")
    # controls
    for name, mime in [("control-stereo.mp3", "audio/mpeg"),
                       ("control.m4a", "audio/mp4"),
                       ("control.opus", "audio/opus")]:
        r = run_one(os.path.join(fx, name), mime)
        results["controls"].append(r)
        print(f"control {name} first={r['first_sound_s']}s "
              f"decoded={r['decoded_s']}s rc={r['rc']} err={r['err']!r}")
    with open(os.path.join(HERE, "proof-results.json"), "w") as f:
        json.dump(results, f, indent=1)
    # verdicts
    cs = results["cold_starts"]
    checks = {
        "20/20 cold starts decode": all(
            r["rc"] == 0 and r["decoded_s"] >= 2.9 for r in cs),
        "first sound <=5s all": all(
            r["first_sound_s"] is not None and r["first_sound_s"] <= 5
            for r in cs),
        "0 flip-flops cold": all(r["flip_flops"] == 0 for r in cs),
        "no tail fetch before play": all(
            not r["tail_before_play"] for r in cs),
        "duration within 1s": abs(
            results["stream_duration_s"] - results["local_duration_s"]) <= 1,
        "seek90 <=5s + decodes": (
            r_ok := results["seek90"]["first_sound_s"] <= 5 and
            results["seek90"]["decoded_s"] >= 2.9),
        "probe restores head window": (
            results["probe_injection"]["requests"][-1] ==
            (0, "probe-restore")),
        "seek90 no flip-flop": results["seek90"]["flip_flops"] == 0,
        "controls play": all(
            r["rc"] == 0 and r["decoded_s"] >= 2.9
            for r in results["controls"]),
    }
    for k, v in checks.items():
        print(("PASS " if v else "FAIL ") + k)
    with open(os.path.join(HERE, "proof-verdict.txt"), "w") as f:
        for k, v in checks.items():
            f.write(("PASS " if v else "FAIL ") + k + "\n")
    sys.exit(0 if all(checks.values()) else 1)

if __name__ == "__main__":
    main()
