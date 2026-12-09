# TeleDrive PC v2.0 — The Whole History and the Plan

Written 2026-12-09. This is the one document that holds everything: where this
app came from, what went wrong along the way, what we tested before building,
what we decided, and what happens next. Plain words on purpose.

---

## 1. What this is

TeleDrive PC v2.0 is a full redesign of the PC app, built in a **separate new
home** (a separate branch/repo line) so it can never touch what you use today.

- **The app you use right now stays exactly as it is.** It is your fallback.
  If anything in v2.0 ever goes wrong, you go back to it and nothing is lost.
- **v2.0 installs as a separate app, never over the current one** (Pranto's
  rule, 2026-12-09): its own name, its own install place, and its own data
  folder, so the two apps can sit side by side on the same PC and never
  touch each other's files or settings. Installing v2.0 over the current
  app would destroy the whole point of the fallback, so it is built as a
  separate app from the start.
- v2.0 keeps everything TeleDrive already does with Telegram — channels,
  trash, restore, indexing, uploads, all the sections, all the viewers — and
  rebuilds how the app feels and performs on a PC: faster, smoother, easier
  to use, with a mouse and keyboard the way a PC app should work.
- TeleDrive's job does not change: it is your online file manager on
  Telegram, your replacement for Google Drive / Mega / Box / Dropbox, for
  the terabytes of files that fit on neither your PC nor your phone. It is
  **not** becoming a Windows file manager.
- The rule for anything borrowed from other apps is one question: *does it
  make Telegram-based file work better?* If it only makes sense for local
  disks, it stays out.

---

## 2. The history of the app

### How it started

TeleDrive began as an existing open-source app (made by Mahmud0808). Your
version — "Pranto Drive" — grew out of it through months of builds, first on
Android, then on PC. You field-tested every build yourself, on your phone
and your PC, between exams and everything else.

### The Android rounds

The Android app went through a long run of builds (the December run alone
went from vc188 to vc224). That work was done first on purpose: it taught
every hard lesson about viewers crashing, sync getting stuck, and files
breaking — so the PC redesign could use those lessons instead of repeating
them. The Android app is settled and working.

### The PC builds

The PC line went: 1.5.0 (2026-11-19) → the 1.6.0 merge → a long series of
1.6.x builds → the settled line **1.6.11 → 1.6.12**, which is the family of
the app you use now. Alongside it grew a "modified line" of experimental
builds carrying extra work (more on that in section 4 — some of its proven
pieces are being carried into v2.0, the rest is left behind).

### What worked, and is protected

These parts work and are treated as protected ground in v2.0 — they get
checked first in every build, and a build that breaks any of them does not
reach you:

- Channel creation and channel management
- Trash, and restore/recover from trash
- Indexing of channels and files
- Upload, including rename on upload
- Copy, delete, and rename on channels
- The sections: Files, Gallery, Trash, Favourites
- All the viewers: image, video, audio, ZIP and other archives, PDF, TXT,
  HTML, MD
- The audio player in its settled form (restored in the Android rounds and
  confirmed by you as working perfectly — it is never redesigned, only
  added beside)
- The file-checking work (per-part integrity hashes) that you verified
  yourself with a real 2 GB upload/download round trip where the check
  numbers matched exactly

### What kept going wrong — the repeating patterns, in plain words

The full history was read back and analysed on 2026-12-09. The same kinds of
failure kept coming back, build after build. These are the patterns:

1. **Fixing against a guess.** Fixes were written based on a guessed idea of
   how a part worked inside, without checking the real thing first. Example:
   about ten PC builds (1.6.0 → 1.6.10) chased a subtitle setting problem,
   when the real cause was the *type* of subtitle file — your files use a
   subtitle format that ignores those settings by design, in every version.
   The feature could never have worked on your library, and nobody checked
   that first.
2. **Fix one thing, break another.** A fix in one place broke something
   somewhere else, because the changed part was shared by everything. One
   Android build's lyrics wiring crashed the whole app when pressing *any*
   file. A safety guard added to stop a crash then refused to open even a
   tiny 15 KB text file.
3. **Features missing their other half.** A feature was built but its normal
   companion behaviours were not — a viewer that opens a file but cannot
   zoom, rotate, or mirror; a search filter that existed but had no button;
   a feature that existed in the code but was never connected to the screen,
   so you could never reach it.
4. **Screens placed by eye, never measured.** Buttons overlapping, text the
   wrong size, elements sitting in the wrong place — because layouts were
   judged by looking at code, not by measuring the real screen.
5. **Tests that measured the wrong thing.** Test rounds reported green
   while the real use failed — one PC build passed 743 tests and then failed
   your real test in exactly the same way as before. The tests were checking
   internal numbers instead of the actual result: does the file open, does
   it play, is the page sharp.
6. **One bad file wedging everything.** Sync got stuck again and again —
   at least five separate times, in five different ways — because one
   broken file could stop the whole queue: a banner stuck at "0 of 144
   saved" for hours, a download with no time limit that never ended, one
   permanently failing file freezing a batch of 100. What finally settled
   sync was giving every file its own outcome: each item finishes, fails
   with a named reason, or gets parked — it can never hold the others
   hostage. After that, your full trash + restore test passed end to end.
7. **The same viewer behaving differently in different places.** A viewer
   inside a zip file is not quite the same machinery as the same viewer
   opened normally. Fixes were checked in one place while the bug lived in
   the other — one crash family survived four builds that way.
8. **Your devices were the test lab.** There was no test setup that matched
   your phone and PC, so problems were discovered by you, from your logs
   and recordings, round after round. That is the thing this whole plan
   exists to change.
9. **Rounds growing while being built.** New items were added mid-round and
   several rounds ran at the same time, so it became unclear which build a
   verdict belonged to.
10. **Safety rules built on a wrong assumption.** A protective rule assumed
    the data looked one way; when it didn't, the rule itself became the
    thing that blocked the fix.
11. **Claims bigger than the proof.** Builds were described as "verified"
    when the check had been narrower than the claim — checked on a still
    page when the problem happened while scrolling, checked on a fake fast
    source when the real one is Telegram.
12. **Limits of the hardware or the tools found too late.** A feature was
    built, and only afterwards did it turn out the phone or the graphics
    chip simply cannot do that thing. Example: your PC's graphics chip has
    no built-in AV1 video decoding — that is a fact of the hardware, in
    every app, not a bug anyone can fix.

The worst sagas, for the record: subtitles on PC (about ten builds, ended
by parking the approach), sync getting stuck (five different mechanisms,
Nov 17 → Dec 3), PC zip files that listed but would not open (three builds),
Android 7z archives (five builds, five different failures, settled in vc207
after the mechanism was properly studied first), the PDF viewer (rebuilt
four times), and an HTML viewer crash that kept returning in new forms.

The pattern behind every saga that *did* end: it ended when the real
mechanism was proven from the actual thing — the library's own source, the
device log, a measurement — and the fix was the smallest change at that
exact spot. It continued for exactly as long as fixes were written against
guesses.

---

## 3. What we tested before building

Before any building, the open questions were tested on **your PC** (Ryzen 5
3400G, Vega 11 graphics, 8 GB RAM), so every answer below is measured on
your real hardware, not guessed.

- **New player engine test (libmpv).** The new video engine played local
  files — 1080p H.264, 1080p HEVC, and a real 4K VP9 file — using the
  graphics chip properly, with almost no dropped frames and very low CPU
  and memory. **Passed, all three.**
- **Current engine comparison (VLC).** The current app's engine was tested
  two ways. Used the way the current app uses it (every picture frame copied
  through the processor), it is heavy — that copying is the real reason the
  current player feels heavy. Used the direct way, it is just as fast as
  the new engine. So the current engine is kept as a **proven fallback**.
- **The engine decision:** the new build uses **libmpv**, because speed was
  equal and only libmpv can do the picture-enhancement features (video
  shaders) that are part of the plan. If libmpv ever misbehaves in the real
  build, the fallback is already measured and known to work.
- **Jump test (far seeking in a streamed movie).** You streamed a full
  2.2 GB movie and made about 40 random jumps all over it, and sent a
  screen recording, which was read second by second. Result: **jumps are
  fast at any distance** — near the start, the middle, and the far end
  (1:45, 1:50, 1:55) all came back in about a second or two. The old fear —
  that jumping far into a streamed file could mean a ~30 second wait — is
  disproven. A few landings waited about 5–7 seconds while the player
  refilled its buffer; the new player is planned with a bigger cushion so
  those waits shrink.
- **The stuck-player finding (from the same test).** The recording also
  caught a real problem in the current app: after lots of quick dragging,
  the player got stuck once — the time label moved when you dragged, the
  download kept running, but the picture stayed frozen. Only quitting the
  video and reopening it fixed it. **Fix rule for v2.0, now binding:** the
  new player must unstick itself — if data is coming in but the picture is
  not moving, it restarts the stream on its own. You should never have to
  quit a video to make it play again. The new player's final test includes
  40 rapid random jumps, and it must survive all of them.
- **Paused-drag finding (your report).** In the current app, dragging while
  paused does not update the shown time until you press play. **Rule for
  v2.0:** the time must follow the drag live, paused or playing.
- **PDF test (PDFium).** The document engine planned for v2.0 opened a
  500-page test book and your real 154-page scanned Bengali book — pages
  drew effectively instantly, cancelling a page render stopped in about
  30 ms (the limit was 100 ms), and memory stayed low. **Passed, including
  on your real book.**
- **Archive test (ZIP / 7z / RAR / TAR and more).** Sixteen test archives
  were built on your PC — normal ones, one inside another, split into
  pieces, a very large 2.2 GB one, Bengali file names, deliberately broken
  ones, media inside an archive. Listing and opening entries worked, broken
  archives failed cleanly without hanging or crashing, and Bengali names
  showed exactly right. Two honest findings: (1) an old 2016 archive
  library could not open password-protected archives made by modern tools —
  so the plan was changed to use current libraries for those, and the fix
  was then tested and **passed** (password 7z and password zip both opened
  and extracted correctly); (2) tar.gz / tar.xz files need a two-step open
  (unwrap, then open) — tested and working. **Passed, with the modern-
  library rule written into the plan.** The same test set must pass inside
  the finished app before it reaches you.

---

## 4. What we decided for v2.0

### The starting point (the "base")

There were three versions of the code to choose from. The decision:

- **Base: the clean official version 1.6.0** — the newest clean release
  from the original project. It contains everything the older clean copy
  has, plus more, and nothing needs to be removed from it.
- **The modified line is not the base.** It holds 244 extra files of mixed
  quality — some proven, some never properly tested. Instead, it is used
  as a **quarry**: proven pieces are carried over one by one, each checked
  on the way in. Nothing unproven rides along.
- **Choosing this base does not reduce the plan.** The full v2.0 feature
  set is built on top of it. The base is only the foundation.

### The 9 pieces carried over from the modified line, in order

1. **File-checking (integrity) work** — each part of a big file carries a
   check number, so uploads and downloads can prove the file arrived
   exactly right. The one piece you verified yourself (the 2 GB round
   trip). Goes in first; it is required.
2. **The "remote missing" mark** — files whose Telegram copy is truly gone
   get marked, so the app stops retrying them forever.
3. **The thumbnail job system** — the bookkeeping that lets picture
   thumbnails be made in an orderly queue instead of all at once.
   (Items 1–3 move together as one careful set, with a check that the
   Android app is not affected, since they share some code.)
4. **Player pieces** — subtitle appearance settings, resume-where-you-left,
   background playback, volume and control preferences. (Comes later, with
   the player work.)
5. **Selection behaviour** — right-click selects an item, always-visible
   tick boxes, drag the mouse to select many.
6. **Side navigation sections** — Favourites, Offline, Archived, Hidden,
   Transfers as real sections, not just views.
7. **Gallery pieces** — search, quick filters (Favourites / Offline /
   Backed up / Not backed up), album grid and list, sorting, bulk actions.
   (Raw material only — each piece is re-checked before it counts as done.)
8. **Startup hardening** — the app starts cleanly and recovers unfinished
   work from last time.
9. **Your name and packaging** — the app installs as "Pranto Drive", with
   your icon, as its own app beside the current one.

Explicitly **not** carried over: the modified line's database as a whole
(only the three careful steps above), its Android-side changes, and
anything whose only proof is "a button exists".

### What the current PC code actually is (checked, not assumed)

An honest audit of the current code was done before planning, and it
corrected an important mistake: earlier plan documents assumed the PC
player was already built on the new engine. It is not. The truth:

- The app is built with Kotlin and Compose (a modern app toolkit), in one
  window. Its Telegram core is genuinely strong: streaming by ranges
  (downloading only the part being watched), a real upload/download queue,
  and a file catalogue are all already there and reusable.
- The video player uses the older VLC engine in the heavy way — every
  frame copied through the processor (measured: about 6 GB of copying for
  a 30-second 1080p clip, about 25 GB for 4K). That copying, not VLC
  itself, is the heaviness.
- **PDFs are not shown inside the app at all today** — they are handed to
  your system viewer. There is no document engine yet; it is new work, and
  the PDF test above proves the chosen one works on your PC.
- **Archives today: ZIP only, listing only, and only for files already on
  the PC.** Entries cannot be opened, and 7z/RAR/TAR are not recognised at
  all. Full archive support is new work on an existing seam, and the
  archive test above proves the chosen libraries work.
- The only sections today are Home, Files, Gallery, Settings; Favourites,
  Trash and the rest are views over the same list, not real sections yet.
- There are no measurements of the app's speed or memory anywhere in the
  old code — which is why the tests in section 3 had to come first.

### The reference apps — what each one donates

v2.0 learns from apps that already solved these problems on PC. Their
behaviour and methods are studied and re-implemented in our own code —
their code is never copied (their licences do not allow it, and the plan
never needed it to).

- **Arke** (file manager) — file browsing, layouts, shortcuts, instant
  preview (press Space, see the file), and above all its never-freeze
  method: all heavy work happens off the screen's path, so a slow network
  or a huge folder can never freeze the window.
- **Limusic PC** (music player) — the audio player: gapless playback,
  loudness balancing, tempo/pitch/reverb effects, word-by-word synced
  lyrics from multiple sources (in the order you choose), a lyrics editor,
  playlists and queue, mini player, media keys, and deep customisation
  including colours taken from the playing song's cover.
- **ImageGlass** (image viewer) — the image viewer and Gallery, in full:
  its speed method (you tested it yourself and called it lightning fast)
  and its design. One rule differs on purpose: ImageGlass absorbs whatever
  folder a file sits in; TeleDrive works the other way — the folder or
  channel you opened is the boundary for next/previous, the thumbnail
  strip, and slideshows.
- **CloudStream PC** (streaming app) — the video player's *looks only*:
  its panels and popups (quality/source, audio and subtitle tracks,
  episodes, speed, zoom, playback settings). Its speed is not the bar and
  is not copied. It also lacks six things TeleDrive already has — Shuffle,
  Repeat all, Repeat one, Background playback, the seek-interval setting,
  and manual brightness — and all six are **added** in v2.0, not dropped.
- **SumatraPDF** (document reader) — document *behaviour* only: fast page
  rendering that can be cancelled instantly, a small bounded page cache,
  remembering where you were in each document, keyboard-first reading. Its
  dated look is not copied.
- **The Files app's tag design** — one idea only (see colour tagging
  below). The Files app itself is excluded completely: it is not fast on
  your PC.
- **Rejected:** uosc (you tested it yourself — no real controls, too
  basic). Also removed: "Supermax" source-racing — it races multiple
  sources for one file, but TeleDrive streams **one file from Telegram in
  one quality**, so there is nothing to race. It solves a problem
  TeleDrive does not have.

### Colour tagging — the final, simple form

This was your own idea from the very first build era (you asked for Google
Drive-style colour tagging in November). ChatGPT's version drowned it in
extras. The final form for v2.0 is deliberately small:

- **One colour per item.** Right-click → a row of colour dots → pick one.
- **Each colour has a name you can rename** (for example, Red = "Urgent").
- **Clicking a colour in the sidebar gathers everything wearing it**,
  across all folders and channels.
- That is the whole feature. **Not included:** multiple colours per item,
  a tag management page, tag search codes. If it cannot be explained in
  one sentence, it has become the over-complicated version, and it is out.

### Picture enhancement and karaoke — in, with honest limits

Both were first removed, then put back at your order ("put everything in
that can be done"), with the truth stated beside them:

- **Video shaders** (Anime4K and similar picture enhancement): they are a
  standard feature of the new engine and work on graphics chips like
  yours at normal resolutions. The one unproven point is whether the
  heaviest mode stays smooth at 4K on your chip — so heavy modes are
  switched on only where the hardware proves it can carry them.
- **Karaoke** (removing vocals from a song on your own PC): it can be
  done — the method runs on your graphics chip, prepares the current song
  and the next two in the background, and keeps a cache with a size limit
  you control. The unproven point is how fast and how clean the separation
  is on your chip; the plain processor-based levels are the guaranteed
  floor.

### What cannot be done — the short, complete list

For the v2.0 build being planned (not the current app — the new one):

1. **Smooth 4K60 AV1 video** — your Vega 11 graphics chip has no AV1
   decoding built in. AV1 files still play, but 4K60 AV1 will not be
   smooth in any app on this hardware. (For 4K downloads, VP9 is the right
   pick — your chip decodes it in hardware.)
2. **Editing a file in place on Telegram** — a file on Telegram cannot be
   changed after upload. An edited document or a marked-up PDF is saved
   as a **new file** instead.
3. **A downloaded badge on files inside a zip** — the badge works
   everywhere else, but a file inside an archive has no record of its own,
   so the zip itself carries the badge, not its contents.
4. **Other services' machinery** — YouTube's catalogue and sign-in,
   Limusic's hosted lyrics servers, Google accounts. Those belong to
   other services; TeleDrive's source is Telegram.
5. **Racing multiple sources for one file** — Telegram gives one download
   stream per file by design, so there is nothing to race.

Everything else in the plan is in the "can be done" group, with the tests
choosing *how*, not *whether*.

### The success standard — 80/20, set by you

- About **80% of the app good and usable on first delivery is success.**
- The remaining ~20% — small new things you find by testing — is normal
  and gets fixed quickly.
- What is **not** acceptable is the old shape: 30% working and 70%
  *repeated* mistakes. The line is repetition, not imperfection. A known
  failure coming back is a broken promise; a new small issue is normal
  product work.

### The nine failure classes — now delivery gates

Your nine named failure classes from the Android and PC builds are checked
**as classes** before any delivery, across all sections and viewers — not
one reported incident at a time:

1. UI overlapping.
2. Text wrong — wrong sizes, elements off their intended place.
3. A feature arriving with a crowd of new bugs of its own.
4. A fix that makes the same viewer lose features or buttons.
5. Open a file, then crash.
6. A half-working viewer — opens, but cannot zoom, rotate, or mirror.
7. Inconsistent playback — one video plays, another doesn't.
8. Trash breaking the index.
9. Restore from trash glitching.

The delivery report must state what was checked for each class. A build
that fails any class does not reach you. Around these sit the wider checks:
the protected core first, the viewer-switching sequence (from one folder:
video → audio → image → PDF → HTML → TXT/MD, each opening, working,
closing, and returning cleanly), the archive test set, the poison-file
operation test (bad items placed first, middle, and alone in the queue —
everything else must still finish), per-viewer feature checklists proven
by actually clicking through the real screens, and screenshots measured at
your PC's real resolution.

---

## 5. What is changing vs the current app

Same app, same job, same protected core. What changes:

- **Video player:** new engine (libmpv) with direct graphics rendering —
  no more copying every frame through the processor (the current heaviness
  is gone at the root). CloudStream-style panels and popups, plus the six
  TeleDrive features it lacks, plus picture shaders, plus live time while
  dragging (even paused), plus self-recovery if a stream ever gets stuck.
- **Audio player:** a real music player this time — gapless playback,
  loudness balancing, effects, word-by-word lyrics from multiple sources,
  a lyrics editor, karaoke, playlists, mini player, Windows media keys.
  The settled classic player stays as it is; the new views live beside it.
- **Documents:** PDFs (and EPUB and other document types) open **inside
  the app** for the first time, with fast cancellable page rendering,
  per-document memory of where you were, and one consistent document mode
  instead of being handed to the system viewer.
- **Archives:** from ZIP-listing-only to a real archive browser — ZIP, 7z,
  RAR, TAR (including the two-step .tar.gz / .tar.xz), password-protected,
  split, and nested archives open like folders, and a file inside an
  archive opens into the same viewers as a normal file.
- **Instant preview (DirectLook):** press Space on a file and preview it in
  place — image, video, audio, document, archive — without opening a new
  screen; Esc closes; arrows move through the folder; everything the
  preview used is fully released when it closes.
- **Images and Gallery:** ImageGlass-grade speed and design; zoom, pan,
  rotate, mirror all present; Gallery with search, filters, and albums
  (folders/channels are the albums).
- **Sections become real:** Favourites, Trash, Offline, Archived, Hidden,
  Transfers as proper destinations, with a navigation rail.
- **Colour tags:** the simple final form in section 4.
- **Viewer switching made safe:** one heavy pipeline alive at a time; a
  viewer fully lets go of the graphics/processor before the next one
  opens. Switching is treated as a handover, not just a screen change.
- **Failure isolation everywhere:** one broken file or one stuck operation
  fails alone, with a named reason; it can never wedge the app or sync.
- **Settings in the app, never in a file you must edit by hand.**

What does **not** change: your channels, your files, your Telegram
accounts, the way trash/restore/indexing/upload work, and the app you use
today, which stays installed and untouched as your fallback.

---

## 6. What is implemented so far

Plainly: **no part of v2.0 is built yet.**

What is finished is everything that had to happen *before* building:

- The full plan (the merged specification) is written and corrected
  against the real code.
- The honest audit of the current code is done — including catching the
  wrong assumption about the player engine before it cost a build.
- The base is chosen (clean official 1.6.0) and the 9-piece carry-over
  list is written, in order.
- All the before-building tests are done on your PC: engine test, engine
  comparison, jump test (with the stuck-player fix rule), PDF test, and
  the archive test including its follow-up fixes.
- The road is divided into 11 phases, each with a clear "done" check.

**The current step is Phase 1** — set up the base, carry over the first
pieces, and run the protected-core check on that foundation before
anything new is added.

---

## 7. What comes next — the phases, in plain words

1. **Phase 0 — Tests before building.** ✅ Done. (Section 3.)
2. **Phase 1 — Base and carry-overs.** Start from the clean 1.6.0 base;
   carry over the file-checking work, the remote-missing mark, and the
   thumbnail system as one careful set, then selection behaviour, the
   navigation sections, startup hardening, and your Pranto Drive name and
   packaging. *Done when:* the protected core (channels, trash/restore,
   indexing, upload, all sections) is checked and passing on the new
   foundation — before any new feature is added — and the Android app is
   confirmed unaffected.
3. **Phase 2 — Foundation: speed and stability.** Heavy work kept off the
   screen's path everywhere; strict limits on caches; the handover rule
   (one heavy viewer at a time, full release before the next opens); the
   operation centre over the existing queue — pause everything, every
   failure named, no item able to wedge the rest. *Done when:* the
   poison-file test drains correctly and the viewer-switching sequence
   passes on the existing viewers under the new rules.
4. **Phase 3 — The shell and Files.** Tabs, split view, saved workspaces,
   session restore, the command palette (Ctrl+K) and changeable shortcuts;
   batch rename, file properties with check numbers; colour tags in their
   final form; instant search. *Done when:* the measured screenshot check
   passes at your real screen size and failure classes 1–4 are checked.
5. **Phase 4 — Instant preview (DirectLook).** Space-bar preview as its own
   phase (see section 5). *Done when:* preview opens and closes with full
   release proven, for every protected file type, from one folder.
6. **Phase 5 — Video and audio players.** The new engine as the single
   player; the CloudStream-style face plus the six added TeleDrive
   features; seek previews; then the Limusic audio set — gapless, lyrics
   system and editor, karaoke, mini player, media keys. *Done when:* both
   players pass their full feature checklists by real clicking, playback
   is consistent across the tested file types, and the jump test is
   re-run on the new player — including the 40 rapid jumps with no stuck
   player.
7. **Phase 6 — Images and Gallery.** The ImageGlass-grade viewer (zoom,
   pan, rotate, mirror, filmstrip, folder-scoped) and the Gallery built on
   the carried-over pieces. *Done when:* the image checklist passes in
   full and the switching sequence still passes with images included.
8. **Phase 7 — Documents.** The new document system on the tested PDF
   engine: PDF, EPUB and the other document types in one mode, with the
   fast cancellable rendering and per-document memory. *Done when:* the
   document checklist passes, the 500-page book test is re-run inside the
   app, and no document can ever sit on a silent blank white page.
9. **Phase 8 — Archives.** The virtual-folder archive layer on the tested
   libraries: browse without extracting, open entries into the same
   viewers, passwords, split and nested archives, the two-step open for
   tar.gz/tar.xz. *Done when:* the whole archive test set passes inside
   the app — including both password files with the right password — and
   the switching sequence passes from *inside* an archive, and a broken
   archive fails alone without wedging anything.
10. **Phase 9 — Trash, Favourites, settings, appearance.** Trash in its
    new shell (its own search, drag to restore, Empty/Restore-all with
    confirmation), Favourites finished, the downloaded badge everywhere
    (with the one zip-contents exception from section 4), every setting
    reachable in the app's own screens, and the glass/cover-adaptive
    appearance. *Done when:* failure classes 8–9 (trash/index, restore)
    are checked as classes, including closing the app mid-restore.
11. **Phase 10 — Full check and delivery.** No new features. The whole
    gate, in order: protected core → switching sequence → archive test
    set → poison-file test → per-viewer checklists → the nine failure
    classes as classes → the remaining checks → the museum of past
    failures re-run (every failure you ever found becomes a permanent test
    case, spent once, never re-spent). *Done when:* the delivery report
    states what was checked for each class and each gate, the build is
    attached in the same message, and the result is judged by your 80/20
    standard.

One combined build, on one line, in this order. No parallel rounds, no
scope added mid-round — anything new that appears waits for the next round
by default.

---

*Companion documents (the detailed records this summary distils): the
merged specification (`TeleDrive-PC-Merged-Spec.md`), the governing
inventory (`TeleDrive-PC-Arke-Limusic-Inventory.md`), the build-history
root-cause analysis, the codebase capability audit, the base-and-ports
document (P5), the execution roadmap, and the probe results P1/P2/P3/P6/P7
— all in this goal's workspace.*
