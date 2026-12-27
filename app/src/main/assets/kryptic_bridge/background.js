(() => {
  "use strict";

  let port = null;
  let activeTabId = null;

  function connectPort() {
    if (port) return port;
    try {
      port = browser.runtime.connectNative("kryptic_bridge");
      port.onDisconnect.addListener(() => {
        port = null;
      });
      port.onMessage.addListener((msg) => {
        if (!msg || typeof msg !== "object") return;
        const { id, action, args } = msg;
        handleNativeCommand(id, action, args || {});
      });
    } catch (_e) {
      port = null;
    }
    return port;
  }

  function postToNative(payload) {
    const p = connectPort();
    if (!p) return;
    try {
      p.postMessage(payload);
    } catch (_e) {}
  }

  async function resolveTabId() {
    try {
      const tabs = await browser.tabs.query({ active: true });
      if (tabs && tabs.length > 0) {
        const picked = tabs.find((t) => t.url && !t.url.startsWith("moz-extension://")) || tabs[0];
        if (picked && typeof picked.id === "number") {
          activeTabId = picked.id;
          return activeTabId;
        }
      }
    } catch (_e) {}
    return activeTabId;
  }

  async function handleNativeCommand(id, action, args) {
    const tabId = await resolveTabId();
    if (tabId == null) {
      postToNative({ id, ok: false, result: null });
      return;
    }
    try {
      const result = await browser.tabs.sendMessage(tabId, { action, args });
      postToNative({ id, ok: true, result });
    } catch (_e) {
      postToNative({ id, ok: false, result: null });
    }
  }

  browser.runtime.onMessage.addListener((msg, sender) => {
    if (sender && sender.tab && typeof sender.tab.id === "number") {
      activeTabId = sender.tab.id;
    }
    if (msg && msg.event) {
      postToNative(msg);
    }
  });

  browser.tabs.onActivated.addListener((info) => {
    if (info && typeof info.tabId === "number") {
      activeTabId = info.tabId;
    }
  });

  connectPort();
})();
