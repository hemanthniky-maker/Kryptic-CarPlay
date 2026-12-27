(() => {
  "use strict";

  const STYLE_ID = "kryptic-aspect-style";
  const EXPAND_STYLE_ID = "kryptic-expand-style";
  let lastFocusedInput = null;
  let cinemaExpanded = false;

  function pageWindow() {
    return window.wrappedJSObject || window;
  }

  function getHandlers() {
    try {
      const pw = pageWindow();
      return pw && pw.__krypticMediaHandlers ? pw.__krypticMediaHandlers : {};
    } catch (_e) {
      return {};
    }
  }

  function findActiveVideo() {
    const all = Array.from(document.querySelectorAll("video"));
    if (!all.length) return null;
    let best = all[0];
    for (const cand of all) {
      if (!cand.paused || cand.currentTime > best.currentTime) {
        best = cand;
      }
    }
    return best;
  }

  function isGenericLogoUrl(u) {
    if (!u || typeof u !== "string") return true;
    const l = u.toLowerCase();
    if (l.indexOf("http") !== 0) return true;
    if (l.indexOf("music.youtube.com/img/") !== -1) return true;
    if (l.indexOf("favicon") !== -1 || l.indexOf("logo") !== -1 || l.indexOf("ytm_logo") !== -1) return true;
    if (l.indexOf("youtube_music") !== -1 || l.indexOf("default_banner") !== -1 || l.indexOf("on_platform") !== -1) return true;
    if (l.indexOf("transparent") !== -1 || l.indexOf("pixel") !== -1) return true;
    return false;
  }

  function pollMediaState() {
    const v = findActiveVideo();
    let ms = null;
    try {
      const pw = pageWindow();
      ms = pw && pw.navigator && pw.navigator.mediaSession && pw.navigator.mediaSession.metadata
        ? pw.navigator.mediaSession.metadata
        : null;
    } catch (_e) {}
    const host = (location.hostname || "").toLowerCase();
    const isYtMusic = /music\.youtube\.com/i.test(host);
    const isYouTube = /youtube\.com|youtu\.be/i.test(host);

    const titleEl = document.querySelector(
      "ytmusic-player-bar .title, ytmusic-player-bar yt-formatted-string.title, .slim-video-information-title, .ytm-slim-video-information-title, h1.ytd-watch-metadata, h1.title"
    );
    let rawTitle = (ms && ms.title) ? String(ms.title).trim() : ((titleEl && titleEl.textContent) ? titleEl.textContent.trim() : (document.title || ""));
    rawTitle = rawTitle.replace(/\s*-\s*YouTube(\s*Music)?\s*$/i, "").trim();

    let artist = (ms && ms.artist) ? String(ms.artist).trim() : "";
    let album = (ms && ms.album) ? String(ms.album).trim() : "";
    if (!artist) {
      const bylineEl = document.querySelector(
        "ytmusic-player-bar .byline, ytmusic-player-bar .subtitle, .slim-owner-icon-and-title .ytm-slim-owner-name, ytd-video-owner-renderer #channel-name a, .ytm-channel-name"
      );
      if (bylineEl && bylineEl.textContent) {
        const parts = bylineEl.textContent.trim().split("•").map((s) => s.trim()).filter(Boolean);
        if (parts.length > 0) artist = parts[0];
        if (!album && parts.length > 1 && !/^\d{4}$/.test(parts[1]) && !/views|likes|plays/i.test(parts[1])) {
          album = parts[1];
        }
      }
    }

    let artworkUrl = "";
    try {
      if (ms && ms.artwork && ms.artwork.length) {
        let bestScore = -1;
        for (let i = 0; i < ms.artwork.length; i++) {
          const art = ms.artwork[i];
          if (!art || !art.src || isGenericLogoUrl(String(art.src))) continue;
          const src = String(art.src);
          const sizeMatch = String(art.sizes || "").match(/(\d+)\s*x\s*(\d+)/i);
          const area = sizeMatch ? (parseInt(sizeMatch[1], 10) * parseInt(sizeMatch[2], 10)) : 250000;
          const score = (area <= 1024 * 1024) ? area : (1024 * 1024 - 1);
          if (score >= bestScore) {
            bestScore = score;
            artworkUrl = src;
          }
        }
      }

      if (!artworkUrl && isYtMusic) {
        const imgs = document.querySelectorAll("ytmusic-player-bar img.image, ytmusic-player-bar img, #song-image img, ytmusic-player #thumbnail img, #thumbnail img");
        let bestW = 0;
        for (const im of imgs) {
          const isrc = im && (im.currentSrc || im.src || "");
          if (!isrc || isGenericLogoUrl(isrc)) continue;
          const w = im.naturalWidth || im.width || 0;
          if (w >= 48 && w >= bestW) {
            bestW = w;
            artworkUrl = isrc;
          }
        }
      }

      if (!artworkUrl && isYouTube) {
        let vid = "";
        try {
          const params = new URLSearchParams(location.search || "");
          vid = params.get("v") || "";
          if (!vid && location.pathname.indexOf("/shorts/") === 0) {
            vid = location.pathname.split("/")[2] || "";
          }
          if (!vid && isYtMusic) {
            const aLink = document.querySelector('ytmusic-player-bar a[href*="watch?v="]');
            if (aLink && aLink.href) {
              vid = new URL(aLink.href, location.origin).searchParams.get("v") || "";
            }
          }
        } catch (_e) {}
        if (vid) artworkUrl = "https://i.ytimg.com/vi/" + vid + "/hqdefault.jpg";
      }

      if (artworkUrl && /googleusercontent\.com/i.test(artworkUrl)) {
        artworkUrl = artworkUrl.replace(/=w\d+-h\d+[^&]*/i, "=w544-h544-l90-rj");
      }

      if (!artworkUrl && !isYtMusic) {
        const og = document.querySelector('meta[property="og:image"], meta[name="twitter:image"]');
        if (og && og.content && !isGenericLogoUrl(og.content)) artworkUrl = og.content;
      }

      if (!artworkUrl && v && v.poster && !isGenericLogoUrl(v.poster)) {
        artworkUrl = v.poster;
      }
    } catch (_e) {}

    if (!v) {
      return {
        hasVideo: false, playing: false, currentTime: 0, duration: 0,
        muted: false, rate: 1, videoWidth: 0, videoHeight: 0,
        title: rawTitle, artist, album, artworkUrl
      };
    }
    const dur = (typeof v.duration === "number" && isFinite(v.duration) && v.duration > 0) ? v.duration : 0;
    const cur = (typeof v.currentTime === "number" && isFinite(v.currentTime) && v.currentTime >= 0) ? v.currentTime : 0;
    return {
      hasVideo: true,
      playing: !v.paused && !v.ended,
      currentTime: cur,
      duration: dur,
      muted: !!v.muted,
      rate: (typeof v.playbackRate === "number" && isFinite(v.playbackRate)) ? v.playbackRate : 1,
      videoWidth: v.videoWidth || 0,
      videoHeight: v.videoHeight || 0,
      title: rawTitle,
      artist,
      album,
      artworkUrl
    };
  }

  function callHandler(name, payload) {
    try {
      const h = getHandlers()[name];
      if (typeof h === "function") {
        h(payload || { action: name });
        return true;
      }
    } catch (_e) {}
    return false;
  }

  function clickFirstVisible(selectors) {
    for (const sel of selectors) {
      const el = document.querySelector(sel);
      if (el && !el.disabled && el.offsetParent !== null) {
        el.click();
        return true;
      }
    }
    return false;
  }

  function applyAspectCss(mode) {
    const existing = document.getElementById(STYLE_ID);
    if (existing) existing.remove();
    let css = "";
    if (mode === "FILL") {
      css = "video { object-fit: cover !important; width: 100vw !important; height: 100vh !important; }";
    } else if (mode === "STRETCH") {
      css = "video { object-fit: fill !important; width: 100vw !important; height: 100vh !important; }";
    } else if (mode === "ZOOM") {
      css = "video { object-fit: cover !important; transform: scale(1.18) !important; transform-origin: center center !important; }";
    } else if (mode === "FIT") {
      css = "video { object-fit: contain !important; }";
    }
    if (css) {
      const style = document.createElement("style");
      style.id = STYLE_ID;
      style.textContent = css;
      (document.head || document.documentElement).appendChild(style);
    }
    return "OK";
  }

  function clearAspectCss() {
    const existing = document.getElementById(STYLE_ID);
    if (existing) existing.remove();
    return "OK";
  }

  function toggleExpandVideo(mode) {
    const v = findActiveVideo();
    if (!v) return "NO_VIDEO";
    if (cinemaExpanded) {
      cinemaExpanded = false;
      const st = document.getElementById(EXPAND_STYLE_ID);
      if (st) st.remove();
      clearAspectCss();
      return "EXITED";
    }
    cinemaExpanded = true;
    let st = document.getElementById(EXPAND_STYLE_ID);
    if (!st) {
      st = document.createElement("style");
      st.id = EXPAND_STYLE_ID;
      st.textContent = "video { position: fixed !important; inset: 0 !important; width: 100vw !important; height: 100vh !important; z-index: 2147483640 !important; background: #000 !important; }";
      (document.head || document.documentElement).appendChild(st);
    }
    applyAspectCss(mode || "FIT");
    return "EXPANDED";
  }

  function detectFieldKind(el) {
    if (!el) return "text";
    const type = (el.getAttribute("type") || el.type || "text").toLowerCase();
    if (type === "password") return "password";
    if (type === "email") return "email";
    if (type === "search") return "search";
    if (type === "url") return "url";
    if (type === "tel" || type === "number") return "number";
    return "text";
  }

  function isTextEditable(el) {
    if (!el) return false;
    const tag = (el.tagName || "").toUpperCase();
    if (tag === "TEXTAREA" || el.isContentEditable) return true;
    if (tag === "INPUT") {
      const t = (el.getAttribute("type") || "text").toLowerCase();
      return !["checkbox", "radio", "button", "submit", "reset", "file", "hidden", "range", "color"].includes(t);
    }
    return false;
  }

  function sendBridgeEvent(payload) {
    try {
      browser.runtime.sendMessage(payload);
    } catch (_e) {}
  }

  document.addEventListener("focusin", (e) => {
    const el = e.target;
    if (isTextEditable(el)) {
      lastFocusedInput = el;
      sendBridgeEvent({
        event: "inputFocused",
        kind: detectFieldKind(el),
        value: el.value || ""
      });
    }
  }, { capture: true, passive: true });

  document.addEventListener("submit", () => {
    sendBridgeEvent({ event: "searchSubmitted" });
  }, { capture: true, passive: true });

  function setInputValue(el, value) {
    if (!el) return;
    if (el.isContentEditable) {
      el.textContent = value;
    } else {
      const proto = el.tagName === "TEXTAREA"
        ? HTMLTextAreaElement.prototype
        : HTMLInputElement.prototype;
      const setter = Object.getOwnPropertyDescriptor(proto, "value");
      if (setter && setter.set) {
        setter.set.call(el, value);
      } else {
        el.value = value;
      }
    }
    el.dispatchEvent(new Event("input", { bubbles: true }));
    el.dispatchEvent(new Event("change", { bubbles: true }));
  }

  browser.runtime.onMessage.addListener((msg) => {
    if (!msg || !msg.action) return undefined;
    const args = msg.args || {};

    switch (msg.action) {
      case "pollMedia":
        return Promise.resolve(pollMediaState());
      case "play":
        if (callHandler("play")) return Promise.resolve("HANDLER_PLAY");
        {
          const v = findActiveVideo();
          if (v && (v.paused || v.ended)) v.play().catch(() => {});
          return Promise.resolve(v ? "PLAYING" : "NO_VIDEO");
        }
      case "pause":
        if (callHandler("pause")) return Promise.resolve("HANDLER_PAUSE");
        {
          const v = findActiveVideo();
          if (v) v.pause();
          return Promise.resolve(v ? "PAUSED" : "NO_VIDEO");
        }
      case "playPause": {
        const v = findActiveVideo();
        if (!v) return Promise.resolve("NO_VIDEO");
        if (v.paused || v.ended) {
          if (!callHandler("play")) v.play().catch(() => {});
          return Promise.resolve("PLAYING");
        }
        if (!callHandler("pause")) v.pause();
        return Promise.resolve("PAUSED");
      }
      case "skipNext":
        if (callHandler("nexttrack")) return Promise.resolve("HANDLER_NEXT");
        if (clickFirstVisible([
          "ytmusic-player-bar tp-yt-paper-icon-button#next-button",
          "ytmusic-player-bar .next-button",
          "button.ytp-next-button",
          ".ytp-next-button",
          'button[aria-label*="Next" i]'
        ])) return Promise.resolve("CLICKED_NEXT");
        return Promise.resolve("NO_NEXT");
      case "skipPrev":
        if (callHandler("previoustrack")) return Promise.resolve("HANDLER_PREV");
        if (clickFirstVisible([
          "ytmusic-player-bar tp-yt-paper-icon-button#previous-button",
          "ytmusic-player-bar .previous-button",
          "button.ytp-prev-button",
          ".ytp-prev-button",
          'button[aria-label*="Previous" i]'
        ])) return Promise.resolve("CLICKED_PREV");
        return Promise.resolve("NO_PREV");
      case "seekTo": {
        const sec = Math.max(0, Number(args.seconds) || 0);
        if (callHandler("seekto", { action: "seekto", seekTime: sec })) {
          return Promise.resolve("HANDLER_SEEK");
        }
        const v = findActiveVideo();
        if (!v) return Promise.resolve("NO_VIDEO");
        const dur = (typeof v.duration === "number" && isFinite(v.duration) && v.duration > 0) ? v.duration : sec;
        v.currentTime = Math.max(0, Math.min(dur, sec));
        return Promise.resolve("SEEKED");
      }
      case "skipBy": {
        const delta = Number(args.deltaSec) || 0;
        const v = findActiveVideo();
        if (!v) return Promise.resolve("NO_VIDEO");
        const dur = (typeof v.duration === "number" && isFinite(v.duration) && v.duration > 0) ? v.duration : Number.MAX_SAFE_INTEGER;
        v.currentTime = Math.max(0, Math.min(dur, (v.currentTime || 0) + delta));
        return Promise.resolve("SKIPPED");
      }
      case "toggleMute": {
        const v = findActiveVideo();
        if (v) v.muted = !v.muted;
        return Promise.resolve("OK");
      }
      case "setRate": {
        const rate = Math.max(0.5, Math.min(2.5, Number(args.rate) || 1));
        const v = findActiveVideo();
        if (v) v.playbackRate = rate;
        return Promise.resolve("OK");
      }
      case "applyAspect":
        return Promise.resolve(applyAspectCss(args.mode || "FIT"));
      case "clearAspect":
        return Promise.resolve(clearAspectCss());
      case "expandVideo":
        return Promise.resolve(toggleExpandVideo(args.mode || "FIT"));
      case "pauseAll":
        document.querySelectorAll("video,audio").forEach((m) => {
          try { m.pause(); } catch (_e) {}
        });
        return Promise.resolve("PAUSED_ALL");
      case "blurActive":
        try {
          if (document.activeElement && document.activeElement.blur) {
            document.activeElement.blur();
          }
        } catch (_e) {}
        return Promise.resolve("OK");
      case "inspectInput": {
        const el = isTextEditable(document.activeElement) ? document.activeElement : lastFocusedInput;
        if (!el || !el.isConnected) {
          return Promise.resolve({ attached: false, kind: "text", value: "" });
        }
        lastFocusedInput = el;
        return Promise.resolve({ attached: true, kind: detectFieldKind(el), value: el.value || "" });
      }
      case "applyInput": {
        const el = isTextEditable(document.activeElement) ? document.activeElement : lastFocusedInput;
        if (el && el.isConnected) {
          setInputValue(el, String(args.value || ""));
        }
        return Promise.resolve("OK");
      }
      case "submitInput": {
        const el = isTextEditable(document.activeElement) ? document.activeElement : lastFocusedInput;
        if (el && el.isConnected) {
          const form = el.closest("form");
          if (form) {
            if (typeof form.requestSubmit === "function") form.requestSubmit();
            else form.submit();
          } else {
            el.dispatchEvent(new KeyboardEvent("keydown", { key: "Enter", code: "Enter", keyCode: 13, bubbles: true }));
            el.dispatchEvent(new KeyboardEvent("keyup", { key: "Enter", code: "Enter", keyCode: 13, bubbles: true }));
          }
        }
        return Promise.resolve("OK");
      }
      case "focusInput": {
        const el = isTextEditable(document.activeElement) ? document.activeElement : lastFocusedInput;
        if (el && el.isConnected) el.focus();
        return Promise.resolve("OK");
      }
      default:
        return undefined;
    }
  });
})();
