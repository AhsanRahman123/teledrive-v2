# Delivery gate — copy this file into the project for every build round

Build:
Version / version code:
Artifact file + hash:
Known-good fallback kept untouched:
Builder:
Independent checker (must not be the builder):

Rules:
- Every visible control gets a row. No row = not checked = do not deliver.
- Status is only: pass, fail, held-back. "Looks fine", "code exists", and
  "panel opens" are not evidence.
- Evidence means a test name/output, a screenshot/recording frame, a log line,
  or the exact manual step result. Name it, do not describe it from memory.
- A control that cannot work on a route is hidden or clearly disabled there.
  It is never left looking active and doing nothing.
- Any fail row stops delivery. A held-back row must say what was removed or
  hidden so the user never meets it broken.
- Fill every header, checker, real-data scale, cold-start,
  universal-surface, queue and blocking-prompt, reference capture,
  batch transfer shape, app and cache size, timed feature, limits
  named at completion, and delivery line on the same line as its
  label, writing none where nothing applies.
  check_gate.py rejects blank labels and a checker who is the builder.

## 1. Control inventory — tap/click every visible thing

| Screen / route | Control | Action tried | Expected result | Reverse path tried | Status | Evidence |
|---|---|---|---|---|---|---|
|  |  |  |  |  |  |  |

Include: first item, last item, empty list, long name, offline/cloud-only item,
local item, and every menu/sheet row — not only the changed feature.

## 2. Visual matrix — look at the real screen in every form it ships in

| Screen | Portrait/landscape or window size | Theme | Content behind it | Clipping / overlap / scroll checked | Status | Screenshot |
|---|---|---|---|---|---|---|
|  |  |  | bright / dark / busy |  |  |  |

Include: dark, light and glass/transparent forms when they exist; sheets with
more rows than fit; keyboard open when text entry exists; small height;
disabled and selected states; loading, empty and error states.

## 3. Regression sequence — things that passed before

| Previously passed flow | Tried again on this build | Status | Evidence |
|---|---|---|---|
| Open the app / home |  |  |  |
| Open each file/media kind the round touches |  |  |  |
| Back / close from every new panel |  |  |  |
| Trash and restore, undo, deselect (when present) |  |  |  |
| Queue stays inside its own section (media apps) |  |  |  |

## 4. Real-path proof

Real-data scale checked (item count and time to first true number, or none with why):

Cold start checked (fresh, upgrade, force-stop restart, resume, first paint layout, populated scroll, or none with why):

Universal surface checked (each changed feature, shortcut, and control on every surface, route, and viewer where it lives, reverse path on each, or none with why):

Queue and blocking prompt checked (pending before and after resume, pause stops enqueueing and running work, force-close recovery, no prompt parks or silently cancels a started batch, or none with why):

Reference capture checked (reference screens, controls, gestures, scroll and wheel actions, and keyboard mapping captured before building and compared side by side, or none with why):

Batch transfer shape checked (whole nested count at start, active maximum, queued order, next starts on finish, no silent stall or dead resume, single large file continuous or mid-file wait named, or none with why):

App and cache size checked (total app plus cache and data against the user budget, in-app accounting agrees with the operating system total, or none with why):

Timed feature checked (sync against the real media clock on the proving file and source, background advance, mini and full player, or none with why):

Limits named at completion (known limits, delays, blockers, and untested parts named in the completion message, or none):

| Claim | Real data/server/file used | Hard case used | Status | Evidence |
|---|---|---|---|---|
|  |  | large / cloud-only / renamed / moved / exact user recording / measuring at real count with no placeholder shown as fact |  |  |

## 5. Independent check

- Checker read the diff and the filled rows above, then re-tried the highest
  risk rows without trusting the builder's summary.
- Checker verdict:
- Rows the checker changed from pass to fail/held-back:

## 6. Delivery statement

Working (with evidence):
Held back or hidden (user will not meet it broken):
Still only provable on the user's device, in one short ordered test list:
Fallback if this build is bad:
