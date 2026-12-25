# 2.1.19 regression gate — flicker, audio, PDF, header, Find

Branch `round/pc2119-20261225`. Nothing installed. 1.6.26 untouched.
No test list for Pranto; Florence proves, his test confirms.

## 1. Video controls flicker (locked ground, unauthorised change)

History audit: core show/hide from `84533dfc` (2026-12-11), same basic
logic as 1.6.26. Regressing changes 2026-12-24: `00ecab49` (measured
chrome inset, animated subtitle inset, tray width derived from the
animated inset in composition, scrim/fade changes, subtitle-drag
pointerInput keyed on the animated inset) and `b766dc78` (inset active
whenever tray visible). Shipped 2.1.16–2.1.18, matching the recording.

Proven mechanisms:
- Tray/inset feedback loop: controls show → inset animates → tray
  width recomputed per frame → tray height reported back as inset
  target → continuous resize/recomposition = flicker.
- Per-mouse-move snapshot tick: every move >4px wrote state and
  restarted the idle timer, recomposing the player per move event.
- Slow-mouse defect: distance vs previous event, so 2px/event moves
  never counted and controls hid while the mouse still moved.

Fix (controls layer only, video engine untouched): plain
`VideoControlsActivity` clock (no snapshot state per move, distance
accumulates from last counted position), idle effect checks the plain
deadline, tray restored to known-good full-width + default fade +
full-width 120dp/0.35 scrim, subtitle-drag key stable, play/pause
glyph on the readable text token. Subtitle lift retained per the
explicit task (not covered), decoupled from tray geometry; the
1.6.26 zero-inset form is therefore not claimed as exact restoration.
Held-back: header/side-arrow overlays are siblings of the player
pointer area; pointer resting only on the header was not plumbed
through — named unverified, not claimed fixed.

Evidence: `VideoControlsFlicker2119Test` frame-sequence/timing
harness (16ms frames; fast move 10s never hides; slow 2px/frame
counts; stillness hides once after delay, move reveals once, hides
again; manual hide never revived; glyph contrast ≥3.0 all
themes/backings). Written before the fix; local compile was
dependency-blocked (sqlite artifacts unfetchable), so red was not
observed locally — CI is the compile/run proof.

## 2. PC audio: flat orange controls + most audios not playing

Cover colour: dominant/cover accent pipeline deleted in the 2.1.5
era (`c3d2b04b`, 2026-12-13); accent became theme/chrome only.
Restored: `AudioPlayerTokens.from(coverAverage, adaptToArtwork)` —
cover average drives disc/seek/active accent through the contrast
guard when the existing adapt-to-artwork preference is on; off/no
art = previous accent exact; text colours never change per song.
Wired in full player and mini bar. Android parity note: current
Android player code shows artwork with no cover-derived control
accent found, so this restores the PC customization Pranto named;
it is not claimed as matching current Android behaviour.

Playback: MPV engine unchanged since 2026-12-21 (`0361a22e`).
2026-12-24 audio-stream slices (`501b8c7c`, `c4b0f47e`, `4e543cdb`,
`9b1d9c30`, `2de00e8d`) made exact-length/main-reader behaviour
MIME-gated (`mimeType.startsWith("audio/")`). A song routed as audio
by category/extension with generic stored MIME
(`application/octet-stream`) silently lost that behaviour — far
reads classified as probes and restored to head, fighting playback.
Fix: `MimeTypes.audioMimeType(name, stored)` (stored audio wins,
else name decides, else audio fallback) at all three PC serve sites.
Tests: generic-MIME mp3/m4a/opus/flac/wav/ogg derive audio MIME
(`Regression2119Test`), existing Pc2116/SliceE audio stream tests in
CI. Unverified, named: real Telegram/TDLib download and MPV audio
output on Pranto's PC, his exact library files/drives, and the
exact-length supersede-truncation hypothesis (not implemented
blind). Prime-wait delay (≤8s cap) unchanged.

## 3. PDF scanned-page notice

Persistent under-toolbar banner removed. All three scanned toast
sites route through `PdfScannedNoticeGate`: one brief popup
(2.6s) once per document/session, then silence; new document may
speak once. Find-bar scanned explanation kept (contextual, user
opened find). Gate unit-tested.

## 4. Empty header band (PDF, HTML, TXT, all document viewers)

Reserve was a guessed 64dp. Now the content reserve is the title
row's measured height (`previewHeaderReserveDp` + onSizeChanged on
the header overlay): toolbar directly under the share/info/3-dot
row, no empty band, page keeps reclaimed height. Media pages still
reserve 0 (chrome over picture). Applies to every non-media viewer
through the one seam — PDF, HTML, TXT/MD, book, comic, archive.
HTML behaviour otherwise frozen; only the layout seam changed.
Evidence: `Chrome2118RenderTest.pdfToolbarDirectlyUnderTitleRow
BeforeAfter` screenshots `05-pdf-header-before-64dp-reserve.png` /
`06-pdf-header-after-measured.png` in the CI ui-screenshots
artifact, asserting toolbar top within 6dp of measured title-row
height and reclaimed height vs before.

## 5. Find in every document viewer (standing rule)

Matrix (visible/labelled, highlight, Prev/Next, count, Bengali-safe):

| Viewer | Find entry | Highlight | Prev/Next | Count | Bengali-safe |
|---|---|---|---|---|---|
| PDF | labelled "Find" toolbar button (was icon-only) | page hits | up/down | current/total, auto-jumps to first | normalizedFindRanges |
| HTML | labelled "Find" toolbar button | CSS highlights, current amber | Previous/Next buttons | "current of total" (script returns position) | JS normalized key + index map |
| TXT | labelled "Find" button (was unlabelled icon) | match spans | up/down | total until stepped, then 1-based (never "0 of 14") | normalizedFindRanges |
| MD | same PlainDocumentViewer as TXT | match spans | up/down | same truthful count | normalizedFindRanges |
| EPUB/FB2 book | labelled "Find in book" (was icon-only) | hit highlight | up/down | current/total, auto-jumps | BookTextIndex → normalizedFindRanges |
| Comic CBZ/CBR/CBT/CB7 | image pages, no text body — Find not applicable | — | — | — | — |
| Archive entry list | name list, no document text — held-back, named | — | — | — | — |
| APK preview | facts card, no text body — not applicable | — | — | — | — |
| HTML text-only fallback | plain text blocks when file not on PC — held-back, named | — | — | — | — |

Bengali matching (skill: NFC copies, originals untouched):
NFC both sides (decomposed কো/য়/ড়), ZWJ/ZWNJ/ZWSP/BOM dropped
from matching copy only, hyphen/dash variants and whitespace runs
as one space, Bengali digits as ASCII, cluster-mapped ranges back
to original text. HTML also matches across inline element splits
in one block, with a block separator against false cross-paragraph
matches. Fixtures in `Regression2119Test.bengaliFindMatches
AcrossForms`; actual HTML script run under Node with a fake DOM:
space query vs hyphen heading split across inline span = 2 matches
(heading + body), digit query = 1, absent = 0, first range spans
"সমাজ-" node → "কর্ম" node. TXT render proof:
`07-txt-find-labelled-count.png` ("14 matches" → Next → "1 of 14").

## CI / MSI

CI run 51777550437 (workflow_dispatch, branch
round/pc2119-20261225): Windows SUCCESS (desktop tests +
packageMsi + HTML engine verify; first attempt failed only
the HTML-engine relative-image verify, rerun green), Linux
SUCCESS, Android SUCCESS, Linux AppImage SUCCESS, macOS
failure (not part of this delivery). Screenshots looked at:
06-pdf-header-after-measured (toolbar directly under title
row, labelled Find), 08-audio-cover-tiles (cover vs OPUS
fallback), plus 05/07/09 matrix shots in ui-screenshots
artifact.

MSI: files/pc-2.1.19-2026-12-25/Pranto Drive v2 CI-2.1.19.msi
330,742,359 bytes, SHA-256
c5f71baf186e9fde06110abdcc9e35b1465f72627421e9698c749a37b94005ac
Nothing installed; 1.6.26 untouched; no test list for Pranto.
Independent guardian: depth-2 subagent cannot spawn one —
named limitation.

## 6. Albums/Audio separation (2.1.18 recording)

Cause: GalleryAlbum and GalleryAudioFolder shared SavedStateHandle
keys (folderId/title), so each route parsed as the other — opening
an album landed on the Audio view ("Search songs/folders,
Play/Shuffle, No audio, 0 items"). Route-key fix in `0524a233`:
audio route args renamed audioFolderId/audioTitle. Evidence rows:
- `Pc2119BugHuntTest.audio folder route keys cannot parse as album
  route` — neither handle parses as the other route.
- `Pc2119BugHuntTest.album and audio views separate a mixed
  folder` — mixed folder (2 photos, 1 video, 3 songs, 1 document):
  album view and Albums tab list exactly the photos/video; audio
  folder and Audio tab list exactly the songs; album categories
  never contain AUDIO. Real-library-shaped fixture, Florence-side;
  Pranto's exact library remains his confirmation, not claimed.

## 7. Audio card covers

Cause: `FileThumbnail.supportsThumbnail` excluded AUDIO, so
grid/list painted the generic MP3/OPUS icon even though
DesktopThumbnailStore already extracts embedded cover art (and
online fallback) and caches it for the player/mini. Fix: AUDIO
tiles load the same cached thumbnail; generic icon only on true
no-cover; no per-song spinner; audio retry budget capped at 2
(light scroll), shared Coil memory cache is the hard size budget.
Generic-MIME songs now also reach embedded-cover extraction by
category. Evidence: `AudioCoverTile2119Test` screenshot
`08-audio-cover-tiles.png` (cover song paints cover, coverless
song keeps icon) in CI ui-screenshots artifact.

## 8. Draggable sidebar/panel dividers (Pranto's idea)

Sequenced after the core fixes in this same round, not dropped:
main sidebar (160–420dp, default 232) and viewer side panels
(PDF outline/pages/favorites, book chapters; 180–480dp) get a
10dp grab divider with resize cursor and hover highlight; drag
reflows content/cards at every width (content is weight-based,
cards adaptive), double-click resets, widths persist in
UserPreferences (sidebarWidthDp / viewerSidePanelWidthDp) on
drag end. Evidence: `DraggableDivider2119Test` clamp math +
width matrix 160/232/320/420dp screenshots
`09-sidebar-<w>dp.png`, asserting first card starts right of
sidebar+divider at every width (no overlap/clipping).
Audio lyrics/queue panel not yet draggable — named held-back.

## 9. UI space: status tail removed, compact density

Bottom status tail row (28dp items count) removed everywhere;
height goes to Gallery/Files/all content (publishers now no-op
visually, no numbers invented elsewhere). Files rows/icons
compacted in both densities (list/folder icon 48→40dp comfortable,
38→34 compact; row padding 8→5 / 4→3; details icon 68→48,
padding 10→6; skeleton matched). Gallery grid padding 12→8dp,
album spacing 10→8dp. Combined with draggable divider reflow
(section 8 matrix). Before/after: divider matrix screenshots +
CI render tests; no-overlap asserted there.

## 10. Gallery unreachable after drive switch

Cause class: `navigateOnce` dropped every navigation while the
current back-stack entry was not RESUMED; after a drive switch
that state could stick, so deliberate sidebar clicks (Gallery)
silently did nothing repeatedly and Files stayed on show. Fix:
navigation allowed at CREATED or above, only the exact
double-tap on the destination already on top is dropped
(parameterised routes always allowed). Sidebar scroll text
overlap: end padding 8→16dp so labels clear the scrollbar.
Gate: `SafeNavigation2119Test` (every state × destination
allowed, destroyed/null/double-tap denied) + existing
RailShellRenderTest real-shell render in CI. Shelf row is the
same PlaceRow hit target as every destination.
