# Uploads slice (order 5, Q5) — measure first, base 092fc571

Hypothesis: the queue engine is sound (CAS claim, per-direction slots
coerced 1..6, named stages, pacer gates only SendMessage, zero-byte
placeholder at import, duplicates never block, new folder navigates by
returned ID) but four Q5 invariants fail. Disproof = the new tests
passing on the base code.

## Gaps found by reading (each pinned by a test)
1. No Committing state. Telegram post lands, then file mapping, then
   setCompleted. Kill in between -> requeueRunning() blindly resends
   -> double post. Transfer row already has messageId/remoteFileId
   columns, unused on this path.
2. Counts/percent are not one snapshot: widget combines 10 flows;
   runningCount is derived from the active list capped at 50 rows
   (observeActive LIMIT 50), so counts can disagree with each other
   and with byte totals mid-batch. Percent can read 100% while a
   file is still committing (transferredBytes == sizeBytes before
   the commit lands).
3. Flood wait is not obeyed account-wide: Desktop paced{} wraps
   withRateLimitRetry, so the pacer only records floodUntil after
   5 retries are exhausted; other sends keep going meanwhile.
   Drainer also counts a server-given retry_after wait against the
   user's retry count, so repeated flood waits end FAILED instead
   of Waiting. Pacer token waiters all wake together and race
   (no reservation), so order/utilisation are luck.
4. Retry byte loss: percent floor holds in-session (good), stage
   RETRYING is named (good). Kept.

## Already correct, not touched
Slots <=6 per direction (claim CAS under mutex); pacer gates only
message sends, byte upload runs after SendMessage returns; zero-byte
files stay visible placeholders, never queued (DropImporter/
FilesViewModel); duplicates upload as-is with unique name, no modal;
new folder returns DriveFolder and FilesScreen navigates by folder.id;
percent floor monotonic in session; byte totals one aggregate query
incl. queue + batch-completed.

## Fix (smallest)
- TransferStage.COMMITTING persisted with chat/message/remote ids on
  the transfer row as the FIRST write after Telegram confirms; on
  recovery the executor reconciles via getDocument (caption manifest
  fileId must match) and adopts without resending. Document gone ->
  clear marker, upload. Network error -> wait/retry reconcile,
  never blind resend. Parts path marks committing too (parts resume
  already skips recorded parts).
- One-snapshot DAO query: every state/stage count + byte totals in a
  single SQL statement; widget counts/percent come from it. Percent
  capped at 99 while anything is active/enqueueing (never 100 before
  all commits), shared batchPercent() so sim and UI use one formula.
- Pacer: token reservation (FIFO by arrival, utilisation), flood
  recorded on the first 429 before the retry delay, retry re-enters
  the pacer. Drainer: retry_after waits do not consume retry count.
