# Video-switch gate — 2.1.19 slice (base 2.1.17 d0c5094f, parity check)

Same bug class as Android vc265, proven in PC code: switching
A -> B inside the full player changed the pane content to B's
Loading branch, disposing A's RestoredVideoPlayer composable;
its dispose-time park (background playback on) put A in the mini
bar over B's Opening page until B's player started and stopped
the parked one. Re-expanding the mini likewise showed it over
the Opening frame until adoption.

## Fix (smallest seam; mpv/VLC engine untouched)

- `BackgroundPlayback.viewerClaim`: the preview claims the route
  target on entry and the switch target the moment the index
  moves (SideEffect ahead of pane disposal); the pane claims the
  effective file (archive entry included). Claim never stops a
  parked player.
- Park gate: `viewerClaimAllowsPark(claim, mediaId)` feeds
  `backgroundLeaveAction(supersededByNewSurface)` — a switch
  supersedes the old player (release, never park); deliberate
  leave still parks (claim names the playing file, or preview
  already cleared it).
- Mini gate: `miniVideoVisible(hasParked, claim)` — no mini bar
  while any viewer claim stands.
- Video/image loading on the black stage (screen Opening + pane
  Loading), matching the existing handover branch.
- PlayerSession / engine / stream serving: untouched.

## Matrix

| Row | Evidence | Verdict |
|---|---|---|
| Switch next/prev/keys/queue, target resolving | BackgroundPlaybackDecisionTest claim rows (supersede, mini hidden) | PASS (unit) |
| Deliberate leave parks (background on) | claim==mediaId and claim==null rows + existing leave-action tests | PASS (unit) |
| Background off | existing decision tests unchanged | PASS (unit) |
| Re-expand mini | mini hidden under claim; adoption path untouched | PASS (unit) / device held back |
| Archive entry switch | pane claims effective entry id (code-read) | UNVERIFIED on device |
| Window sizes/fullscreen, streamed, mini seek when deliberately parked | mini geometry/seek untouched; no Windows run in this slice | HELD BACK — PC proof owed |
| Screenshots | none captured | HELD BACK |

## Red -> green

- New decision test rows reference `viewerClaimAllowsPark` /
  `miniVideoVisible`, absent at base (compile red by construction;
  Android slice captured the equivalent red explicitly).
- Green: standalone kotlinc compile of the actual
  BackgroundPlaybackDecision source + test (compose plugin),
  JUnitCore OK (9 tests). Gradle desktop compile/test recorded
  in the slice report.
