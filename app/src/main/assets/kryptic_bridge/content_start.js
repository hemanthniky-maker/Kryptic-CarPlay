(() => {
  "use strict";

  try {
    const pageWin = window.wrappedJSObject || window;
    const pageDoc = pageWin.document;

    if (pageWin.__krypticKeepAliveInstalled) return;
    pageWin.__krypticKeepAliveInstalled = true;

    const exportFn = typeof exportFunction === "function"
      ? (fn, target) => exportFunction(fn, target)
      : (fn) => fn;

    const cloneObj = typeof cloneInto === "function"
      ? (obj, target) => cloneInto(obj, target)
      : (obj) => obj;

    // 1) Keep Page Visibility active so locking the phone screen doesn't auto-pause YouTube / YouTube Music
    try {
      Object.defineProperty(pageDoc, "hidden", {
        configurable: true,
        get: exportFn(() => false, pageWin)
      });
      Object.defineProperty(pageDoc, "visibilityState", {
        configurable: true,
        get: exportFn(() => "visible", pageWin)
      });
    } catch (_e) {}

    const blockHidden = exportFn((ev) => {
      try {
        ev.stopImmediatePropagation();
      } catch (_e) {}
    }, pageWin);

    try {
      pageDoc.addEventListener("visibilitychange", blockHidden, true);
      pageWin.addEventListener("visibilitychange", blockHidden, true);
    } catch (_e) {}

    // 2) Capture site-registered MediaSession action handlers so lock-screen controls drive YT Music natively
    try {
      if (!pageWin.__krypticMediaHandlers) {
        pageWin.__krypticMediaHandlers = cloneObj({}, pageWin);
      }
      const ms = pageWin.navigator && pageWin.navigator.mediaSession;
      if (ms && typeof ms.setActionHandler === "function") {
        const origSetActionHandler = ms.setActionHandler.bind(ms);
        ms.setActionHandler = exportFn((action, handler) => {
          try {
            if (typeof handler === "function") {
              pageWin.__krypticMediaHandlers[action] = handler;
            } else {
              delete pageWin.__krypticMediaHandlers[action];
            }
          } catch (_e) {}
          return origSetActionHandler(action, handler);
        }, pageWin);
      }
    } catch (_e) {}
  } catch (_e) {}
})();
