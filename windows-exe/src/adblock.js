const BLOCKED_HOST_PATTERNS = [
  "doubleclick.net",
  "googlesyndication.com",
  "googleadservices.com",
  "adservice.google.com",
  "pagead2.googlesyndication.com",
  "taboola.com",
  "outbrain.com",
  "adnxs.com",
  "advertising.com",
  "pubmatic.com",
  "rubiconproject.com",
  "openx.net",
  "criteo.com",
  "scorecardresearch.com",
  "popads.net",
  "popcash.net",
  "propellerads.com",
  "exoclick.com",
  "mgid.com",
  "amazon-adsystem.com",
  "adsafeprotected.com",
  "moatads.com",
  "quantserve.com",
  "hotjar.com",
  "mixpanel.com",
  "segment.io",
  "amplitude.com",
  "ad.doubleclick.net",
  "analytics.google.com",
  "connect.facebook.net",
  "bat.bing.com",
  "kakao-adfit.com",
  "t1.daumcdn.net/kas",
];

const BLOCKED_PATH_HINTS = [
  "/pagead/",
  "/ads/banner",
  "/adserver/",
  "/popunder",
  "/doubleclick/",
  "adsystem",
];

function createAdBlockEngine(onBlockedCountChanged) {
  let enabled = true;
  let blockedCount = 0;

  function shouldBlock(rawUrl) {
    if (!enabled || !rawUrl) return false;
    try {
      const parsed = new URL(rawUrl);
      if (parsed.protocol !== "http:" && parsed.protocol !== "https:") return false;
      const host = parsed.hostname.toLowerCase();
      const lowerUrl = rawUrl.toLowerCase();

      for (const pattern of BLOCKED_HOST_PATTERNS) {
        if (pattern.includes("/")) {
          if (lowerUrl.includes(pattern)) return true;
        } else if (host === pattern || host.endsWith("." + pattern)) {
          return true;
        }
      }
      for (const hint of BLOCKED_PATH_HINTS) {
        if (lowerUrl.includes(hint)) return true;
      }
    } catch {
      return false;
    }
    return false;
  }

  function attach(targetSession) {
    targetSession.webRequest.onBeforeRequest((details, callback) => {
      if (shouldBlock(details.url)) {
        blockedCount += 1;
        if (typeof onBlockedCountChanged === "function") {
          onBlockedCountChanged(blockedCount);
        }
        callback({ cancel: true });
        return;
      }
      callback({ cancel: false });
    });
  }

  return {
    attach,
    setEnabled(next) {
      enabled = Boolean(next);
    },
    isEnabled() {
      return enabled;
    },
    getBlockedCount() {
      return blockedCount;
    },
    resetCount() {
      blockedCount = 0;
      if (typeof onBlockedCountChanged === "function") onBlockedCountChanged(blockedCount);
    },
  };
}

module.exports = { createAdBlockEngine };
