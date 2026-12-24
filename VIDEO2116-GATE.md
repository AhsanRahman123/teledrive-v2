# pc2116 video slice (order 4) — gate checklist

Base 092fc571, branch fix/pc2116-video, own worktree.
Hypothesis+disproof: VIDEO2116-HYPOTHESIS.md (written before code).
Held htmlvideo video parts evaluated there; HTML not bundled.
No install, no PC contact. Proof = composed renders + Windows CI.

## Contract rows
- [ ] Session owns player/surface/last frame: surface set exactly
      once per native player at creation, before first play;
      expand/replay/adopt never set again, only sink repoints.
- [ ] Mini and full draw the same frame state (one surface, sink
      moves mini<->full; mini shows the live frame, not an icon).
- [ ] Last frame kept across pause/end/park/replay; cleared only
      by a different media's first frame / teardown detach.
- [ ] Brightness Auto (never set): label Auto, never 0%, readback
      never persisted or shown as chosen; deliberate user value
      (incl. 0) preserved via explicit marker.
- [ ] Tray visible => video area ends at tray top (subtitles,
      burned-in included, fully visible, zero overlap); tray
      hidden => full height restored.
- [ ] Portrait Fit height fills stage ±1px.
- [ ] Frame buffer pool: superseded frames dropped before copy,
      pooled buffers reused, no per-frame full-size alloc on the
      render callback; Skia only ever gets owned arrays.
- [ ] Locked untouched: byte source/server/prime/token diff-empty;
      150% volume capability test-pinned.

## Pass rows
- [ ] Mini<->full 30x: new frame <100ms after expand, 1 player,
      surface set() count == 1, position/state continuous.
- [ ] Paused expand: last frame immediate (before any new frame).
- [ ] Replay 10x: picture every time, same player/surface.
- [ ] Portrait Fit ±1px; tray/subtitle geometry zero overlap.
- [ ] Brightness Auto never 0% (unit + composed render label).
- [ ] Desktop tests green locally + Windows CI; screenshot proof
      composed locally and as Windows CI artifact, looked at.

## Evidence
(pending)
