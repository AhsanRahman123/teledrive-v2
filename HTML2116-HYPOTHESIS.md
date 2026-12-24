# pc2116 HTML slice — hypothesis + disproof log (written before code)

Base: pc2115-hotfix @092fc571. Branch: fix/pc2116-html (own worktree).
Spec: claude-html-2026-12-24.md + methods.md §2. The fix/pc2116-htmlvideo
probe hardening is NOT bundled; this slice replaces the workaround with
the controller contract.

## Hypothesis

Return-to-HTML blank / "Rendering page…" -> error is caused by breaking
the WebView2 controller contract, not by the page:
1. Leaving the viewer (or any overlay) REMOVES the heavyweight
   WebViewComponent from its panel (HtmlViewer.detach /
   applyStageVisibility stand-down: `view.parent.remove(view)`).
   Removal = AWT peer destroyed = removeNotify = controller bound to a
   dead HWND. The cached holder then reuses that controller on return
   and re-parents it into a new panel.
2. Load truth is then recovered by JS probes + watchdog timers; when the
   completion event/probe answer never matches (stale generation, dead
   peer), the stage waits forever, then errors. Probe hardening only
   makes the workaround fail later.

## Disproof checks (what would prove the hypothesis wrong)

- If removeNotify never fires between leave and return in the current
  code, the hypothesis is dead. Code read at base: detach() removes
  component+stage from panel; stand-down removes component; attach()
  re-parents `existing.parent?.remove(existing)` then addToPanel.
  removeNotify therefore fires on every leave/overlay. CONFIRMED in code.
- If the wrapper exposed no controller surface, the contract could not
  be implemented without forking. javap on webview-1.16.0.jar:
  ca.weblite.webview.EmbeddedWebView exposes attach(Component),
  setBounds, setVisible, navigate, addJavascriptFunction,
  addOnBeforeLoad, setNavigationCallback, setPopupCallback, evalAsync,
  addOnAttachComplete, getAttachState, dispose — the controller
  contract surface. WebViewComponent (swing) hides it and its
  addNotify/removeNotify create/destroy the peer. So: bypass the swing
  component, own one EmbeddedWebView on one host Canvas.
- Virtual host: wrapper has no SetVirtualHostNameToFolderMapping, but
  WebViewSchemes.register(scheme, handler) is the equivalent: serve
  only the current document folder under prantohtml://doc/…, relative
  assets resolve against it, traversal outside the folder refused.
  Fallback if scheme unsupported: file:// URI (relative assets still
  work; no NavigateToString, so no 2 MB cap either way).

## Contract implemented

- ONE controller per app window: HtmlControllerHost singleton; host
  panel (Canvas + stage canvas) lives in a permanent root SwingPanel
  in Main's window Box, never removed/reparented for the window's life.
  The viewer only publishes its rect; the root surface follows bounds.
- Hide = controller setVisible(false) only (leave, overlay). Show =
  bounds first, then setVisible(true). No removal, no Close on hide.
- removeNotify on host Canvas = handle loss: log, dispose controller,
  drop refs; next open creates anew. Creations counter logged.
- Generation: every load gets g in the URL (?__pdg=g); navigation
  callback + bridge DOM-ready/load match g; only current g changes UI;
  stale reports logged and ignored.
- Skip reload already loaded: return to the loaded document goes
  straight to Ready, setVisible(true), no navigation, no waiting for
  an event that will not come. Return time logged.
- States Creating -> Navigating -> Ready/Failed; one bounded stall
  timer (size-aware, existing htmlLoadTimeoutMs) -> named Failed.
  No probes, no watchdog re-arms, no cache of 4 holders, no graveyard.
- Log: time/thread/creations/generation/url/visibility/bounds/
  addNotify/removeNotify/attach state/dispose (SafeLog "HtmlViewer").

## Pass criteria (CI Windows, real composed run)

- Open-leave-return 20x: 0 errors, controller creations == 1.
- A-B-A: correct document each time (bridge/eval identity + screenshot).
- Return to loaded document < 300 ms.
- Screenshot artifact from the Windows CI run + log lines.
- Existing desktop tests green (tests of deleted workaround machinery
  updated to the contract, named in the gate).

## Known limits named up front

- One controller = one document kept alive; switching A->B navigates
  the same controller (scroll state of A not kept). That is the spec's
  contract (creations=1), replacing the 4-holder cache.
- Wrapper gives no NavigationId/WebErrorStatus/ProcessFailed; g-in-URL
  matching is the equivalent token. ProcessFailed recreation cannot be
  hooked through this wrapper; attach-failed + stall -> Failed state
  with Try again (fresh controller) is the recovery door.
