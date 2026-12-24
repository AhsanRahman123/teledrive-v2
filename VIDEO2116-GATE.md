# pc2116 video slice (order 4) — gate checklist

Base 092fc571, branch fix/pc2116-video, own worktree.
Hypothesis+disproof: VIDEO2116-HYPOTHESIS.md (written before code).
Held htmlvideo video parts evaluated there; HTML not bundled.
No install, no PC contact. Proof = composed renders + Windows CI.

## Contract rows
- [x] Session owns player/surface/last frame: surface set exactly
      once per native player at creation, before first play;
      expand/replay/adopt never set again, only sink repoints
      (VideoFrameSinkRegistry.attach returns true once).
- [x] Mini and full draw the same frame state (one surface, sink
      moves mini<->full via attachMini/attach; mini bar now draws
      the live frame thumbnail, seeded from last frame; providers
      stay the full viewer's so buffer cap never shrinks to thumb).
- [x] Last frame kept across pause/end/park/replay; cleared only
      by teardown detach; different-media switch clears waiting
      slot so an outgoing frame is never taken as incoming.
- [x] Brightness Auto (never set): label/readout "Auto", never
      0%, DDC readback never persisted or shown as chosen
      (autoBrightnessDisplay ignores 0/invalid readback; Auto
      snapshot carries -1); deliberate user value incl. 0
      preserved via explicit marker (saveBrightness + snapshot);
      legacy stored 0 unmarked migrates to Auto on load.
      Note: libVLC-filter brightness NOT adopted — DDC monitor
      control is his settled behaviour, Auto satisfied in DDC
      terms (see hypothesis).
- [x] Tray visible => video area ends at tray top (inset no
      longer subtitle-track-only; burned-in cues visible, zero
      overlap, geometry-tested); tray hidden => full height
      restored; inset animates, surface layout never resizes.
- [x] Portrait Fit height fills stage ±1px (pictureBoxHeightPx
      across 6 stages x 4 portrait sizes; nearest-even buffer
      rounding, no more truncating several px short).
- [x] Frame buffer pool: superseded frames dropped before copy
      (LatestVideoFrameSlot), pooled buffers reused (allocations
      flat over 60 frames in test), no per-frame full-size alloc
      on render callback; Skia only gets owned copies.
- [x] Locked untouched: byte source/server/prime/token files not
      in diff (name-checked vs base); 150% volume capability
      test-pinned (MAX_PLAYER_VOLUME=150).

## Pass rows
- [x] Mini<->full 30x: new frame <100ms after expand (asserted
      per cycle, max printed VIDEO2116 in test), 1 player,
      surface set count == 1, mini seed == full last frame.
- [x] Paused expand: last frame immediate (seeded synchronously
      before any new dispatch, asserted).
- [x] Replay 10x: picture every time, same player/surface.
- [x] Portrait Fit ±1px; tray/subtitle geometry zero overlap.
- [x] Brightness Auto never 0% (unit + composed render label).
- [x] Desktop tests green Windows + Linux CI; screenshot proof
      composed on Windows CI, downloaded and looked at:
      video-proof-windows/01-portrait-tray-subtitle.png
      (subtitle fully above tray, tray follows picture width,
      Brightness Auto, Volume 150%),
      02-mini-full-same-frame.png (paused expand picture +
      mini same frame), 03-brightness-auto.png.

## Evidence
- Windows CI run 51651359773: Windows success (Desktop tests,
  Package installer, Verify HTML engine), Linux success,
  Android success, Linux AppImage success; macOS queued at
  report time (previous run macOS failed at setup-java infra).
- Artifact video-proof-windows downloaded to
  video-proof-windows/ in this worktree, all 3 PNGs looked at.
- Earlier CI failures fixed in-round: nearest-even type,
  proof ByteArray types, held Proxy fake (MediaPlayer is a
  class — allocateInstance fake), Auto display default,
  deliberate-0 snapshot marker vs VideoFix217 regression.
- Local VM compile: shared/ui compiled; desktop compile hit
  shared-memory OOM then the type error above; CI is the
  desktop compile/test proof. No install, no PC contact.

## Known limits
- Real libVLC on his Vega 11 (portrait/landscape/rotated/
  1080p/subtitled, 10min dropped/memory) still needs the
  coordinator's PC test after integration; harness here is
  registry/slot/geometry + composed renders, not native VLC.
- Appearance-swap candidate frames wait in its own slot until
  flip + next frame; paused swap keeps showing old player's
  last frame (same media), never black.
- Tray-visible picture now moves (animated inset) for all
  video, not only subtitled — spec row; watch his verdict.
