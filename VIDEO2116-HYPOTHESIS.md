# pc2116 video slice (order 4) — hypothesis + disproof, before code

Base 092fc571, branch fix/pc2116-video, own worktree.
Spec: claude-video-2026-12-24.md + methods.md §3.
Held branch fix/pc2116-htmlvideo (9dcea363) evaluated, NOT bundled:
its HTML parts stay out; its video parts are unproven until re-proved here.
No install, no PC contact. Locked: byte source / MediaStreamServer /
prime / token, 150% volume capability (MAX_PLAYER_VOLUME=150).

## Held video parts — verdict per part
- VideoFrameSinkRegistry set-once + sink repoint + last-frame seed:
  right shape (methods §3: vlcj surface set() only takes effect on
  (re)play). KEEP, harden (below).
- Brightness stored-0 migration + explicit marker: right direction,
  incomplete — a live DDC readback of 0 still paints the slider 0%
  in Auto (never-set) state, and there is no "Auto" label. KEEP+fix.
- Tray backing alpha 0.72->0.90: treats ghosting, not the spec row
  (tray ends video area, subtitles visible). Alpha alone still lets
  the tray cover burned-in cues when no subtitle track is active.
  KEEP alpha, ADD the geometry row.
- Ambient backdrop sample: presentation only; spec says pillarbox
  full height is correct, backdrop optional. It also samples on the
  frame path every 500ms. KEEP only if it cannot break Fit height;
  it draws behind the picture, so it cannot. Low risk, keep.

## Hypotheses (cheapest falsifying check named)
H1 Black expand: configurePlayer calls videoSurface().set(new) on an
   already-playing adopted player; libVLC never renegotiates, frames
   keep flowing to the dead viewer. Falsify: count set() calls per
   player across 30 mini<->full cycles in a harness — must be 1,
   frames must keep arriving at the current sink <100ms after expand.
H2 Paused expand black: no frame is retained outside the disposed
   viewer, so a paused adoption has nothing to draw until play/seek.
   Falsify: seed from session-owned last frame synchronously on
   adopt; harness asserts picture present before any new dispatch.
H3 Brightness 0%: DDC readback (0 on unsupported/ignored DDC) is
   shown and/or persisted as if chosen. Falsify: Auto (never-set)
   state never displays/persists a readback; label reads Auto;
   deliberate user 0 (explicit marker) still preserved exactly.
H4 Tray covers subtitles: subtitle inset applies only when an
   external subtitle track is active; burned-in cues (unknown to the
   app) sit under the tray. Spec: tray visible => video area ends
   at tray top. Falsify: geometry test — picture bottom <= tray top
   whenever tray visible (video), restored full-height when hidden.
   Risk: picture moves on controls show/hide (PC-8/PC-14 history).
   Mitigation already in base: inset animates 220ms, transform is
   analytic, surface layout never resizes. That is the spec's own
   "fullscreen restore hide" behaviour.
H5 Portrait Fit not full height: cappedVideoBufferSize even-rounds
   DOWN (value.toInt()/2*2) so a 9:16 picture in a 16:9 stage can
   land >1px short, and ContentScale.Fit then letterboxes inside an
   already-short bitmap. Falsify: portrait Fit rendered height ==
   stage height ±1px across sizes; fix rounding to nearest even and
   prove picture-box height, not just buffer size.
H6 Per-frame alloc: every render callback allocates a full
   ByteArray and copies, even frames the conflated channel then
   drops. Falsify: pool + latest-slot — superseded frames dropped
   before copy when a frame is already waiting, buffers reused,
   allocation count flat over 30x cycles / replay 10x. Skia retains
   the array handed to installPixels, so the pooled buffer is NOT
   handed to Skia: consumer copies pool->owned once, pool returns.
H7 Replay black: restart reuses same player/surface (good) but
   hasCurrentMediaFrame=false + buffering overlay over kept frame;
   if a surface swap crept in, replay would go black. Falsify:
   replay 10x in harness, same player id, set() count still 1,
   picture (last frame, then new frame) every time.

## Out of scope / locked
Byte source, stream server, prime, token: untouched, diff-checked.
Volume cap 150: untouched, test-pinned. HTML: not in this branch.
libVLC brightness filter (spec alternative): NOT adopted — existing
DDC monitor brightness is his settled control (0% deliberate, monitor
sync); replacing it with a video filter changes behaviour he chose.
Auto row is satisfied in DDC terms: unset = Auto, readback never
shown as 0%/persisted, manual gesture writes marker + value.
