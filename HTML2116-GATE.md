# pc2116 HTML slice — gate checklist

Base pc2115-hotfix @092fc571, branch fix/pc2116-html, own worktree.
Hypothesis+disproof: HTML2116-HYPOTHESIS.md (written before code).
No install, no PC contact. Proof = Windows CI real window run.

## Contract rows
- [x] One controller host Canvas stays attached (root surface in Main
      window Box, never removed/reparented); hide = setVisible(false)
      only on leave + overlay; show = bounds then visibility.
- [x] removeNotify = handle loss: dispose + drop refs, recreate on
      next open; creations counter logged.
- [x] Generation in URL, navigation + bridge reports matched to
      current generation; stale logged/ignored.
- [x] Virtual host: prantohtml://doc serves only current document
      folder, traversal refused; file:// fallback if scheme
      unsupported. No NavigateToString.
- [x] Skip reload already loaded: return straight to Ready.
- [x] Probe/watchdog/cache machinery deleted (not bundled from
      fix/pc2116-htmlvideo): HtmlEngineCache, holders, probes,
      stand-down watchdog, graveyard gone from HtmlViewer.
- [x] States Creating/Navigating/Ready/Failed; stalled load = named
      failure, never endless Rendering.

## Pass rows (Windows CI, verifyHtmlEngineRuntime self-test)
- [x] Open-leave-return 20x: 0 errors, creations == 1.
- [x] A-B-A x3 correct identity; B >2 MB + relative image loads.
- [x] Return to loaded document < 300 ms (max over 20 cycles).
- [x] Screenshot artifact html-contract-proof-windows.
- [x] Desktop tests green on Windows job (cache tests replaced by
      contract tests, named in commit).
- [x] Regression: script counter, CSS, zoom, external-link handoff
      stages in self-test still pass.

## Known limits
- One controller keeps one document; A->B navigates same controller
  (A scroll state not kept) — spec contract, replaces 4-holder cache.
- Wrapper exposes no NavigationId/WebErrorStatus/ProcessFailed;
  generation token is the match key; attach-fail/stall -> Failed +
  Try again (fresh controller).
- DirectLook + preview both composing HTML: latest session wins;
  preview session does not auto-resume if it stayed composed under
  DirectLook (needs coordinator decision if that path is live).

## Evidence
- Windows CI run 51623834514 (also 51622150419): Desktop tests
  success, Package installer success, Verify HTML engine in
  packaged runtime success, screenshot artifact
  html-contract-proof-windows uploaded. Linux/Android/AppImage
  success in same run; macOS queued at report time.
- Self-test asserts in-process: 20 cycles, creations == 1,
  errors == 0, max return < 300 ms, A-B-A x3 identity, B >2 MB
  relative image loaded. Exact maxReturnMs is printed to the job
  log (HTML_CONTRACT_RETURN) but the log API was empty while the
  run was still finishing; the bound itself is asserted.
- Screenshot copy: html-contract-proof.png in this worktree
  (real Windows window, page rendered after contract cycles).
