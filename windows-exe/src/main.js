const { app, BrowserWindow, ipcMain, session, safeStorage, webContents, Menu } = require("electron");
const path = require("path");
const fs = require("fs");
const { createAdBlockEngine } = require("./adblock");
const {
  MAX_GEMINI_KEYS,
  GEMINI_MODEL_AUTO,
  DEFAULT_GEMINI_MODELS,
  GeminiDirectClient,
} = require("./geminiClient");

let mainWindow = null;
const adBlock = createAdBlockEngine((count) => {
  if (mainWindow && !mainWindow.isDestroyed()) {
    mainWindow.webContents.send("adblock:count", count);
  }
});

const STORE_FILE = () => path.join(app.getPath("userData"), "devshield-settings.json");

function emptyStore() {
  return {
    keys: Array(MAX_GEMINI_KEYS).fill(""),
    statuses: Array(MAX_GEMINI_KEYS).fill("미입력"),
    activeSlot: 0,
    selectedModel: GEMINI_MODEL_AUTO,
    torEnabled: false,
    torProxy: "socks5://127.0.0.1:9050",
    adBlockEnabled: true,
  };
}

function loadStore() {
  const file = STORE_FILE();
  if (!fs.existsSync(file)) return emptyStore();
  try {
    const raw = JSON.parse(fs.readFileSync(file, "utf8"));
    const base = emptyStore();
    base.activeSlot = Number.isInteger(raw.activeSlot) ? Math.max(0, Math.min(MAX_GEMINI_KEYS - 1, raw.activeSlot)) : 0;
    base.selectedModel = raw.selectedModel || GEMINI_MODEL_AUTO;
    base.torEnabled = Boolean(raw.torEnabled);
    base.torProxy = raw.torProxy || "socks5://127.0.0.1:9050";
    base.adBlockEnabled = raw.adBlockEnabled !== false;

    const encKeys = Array.isArray(raw.encKeys) ? raw.encKeys : [];
    for (let i = 0; i < MAX_GEMINI_KEYS; i += 1) {
      const enc = encKeys[i];
      if (enc && typeof enc === "string") {
        try {
          if (safeStorage.isEncryptionAvailable()) {
            base.keys[i] = safeStorage.decryptString(Buffer.from(enc, "base64"));
          } else {
            base.keys[i] = Buffer.from(enc, "base64").toString("utf8");
          }
        } catch {
          base.keys[i] = "";
        }
      }
      base.statuses[i] = raw.statuses?.[i] || (base.keys[i] ? "대기 중" : "미입력");
    }
    return base;
  } catch {
    return emptyStore();
  }
}

let store = emptyStore();

function saveStore(next) {
  store = next;
  const encKeys = store.keys.map((plain) => {
    const clean = (plain || "").trim();
    if (!clean) return "";
    if (safeStorage.isEncryptionAvailable()) {
      return safeStorage.encryptString(clean).toString("base64");
    }
    return Buffer.from(clean, "utf8").toString("base64");
  });
  const payload = {
    encKeys,
    statuses: store.statuses,
    activeSlot: store.activeSlot,
    selectedModel: store.selectedModel,
    torEnabled: store.torEnabled,
    torProxy: store.torProxy,
    adBlockEnabled: store.adBlockEnabled,
  };
  fs.mkdirSync(path.dirname(STORE_FILE()), { recursive: true });
  fs.writeFileSync(STORE_FILE(), JSON.stringify(payload, null, 2), "utf8");
}

function publicSettings() {
  return {
    keys: store.keys,
    statuses: store.statuses,
    activeSlot: store.activeSlot,
    configuredCount: store.keys.filter((k) => k && k.trim()).length,
    selectedModel: store.selectedModel,
    defaultModels: DEFAULT_GEMINI_MODELS,
    torEnabled: store.torEnabled,
    torProxy: store.torProxy,
    adBlockEnabled: store.adBlockEnabled,
    blockedCount: adBlock.getBlockedCount(),
  };
}

const geminiClient = new GeminiDirectClient(
  () => store,
  (updated) => saveStore(updated),
);

const SUMMARY_SYSTEM_PROMPT =
  "당신은 DevShield PC 브라우저에 내장된 한국어 웹페이지 요약 어시스턴트입니다. " +
  "제공된 본문만 근거로 핵심만 깔끔하게 정리하세요.\n형식:\n• 한 줄 요약: ...\n• 핵심 포인트 (3~5개)\n• 정리/시사점: ...";

const SCREEN_CONTROL_SYSTEM_PROMPT =
  "You are DevShield AI Screen Controller for quizzes, math games, and interactive educational webpages inside Chromium. " +
  "Given the screenshot, visible text, and interactive DOM elements (`items`, each with exact `id`, `text`, and normalized `cx`,`cy` 0..1000), calculate carefully step-by-step and choose the single best next action. " +
  "Rules: (1) Compute exact math answers step-by-step first. " +
  "(2) Prefer exact `targetId` from `items`. " +
  "(3) If visible in screenshot (canvas/SVG) but absent from `items`, use action='click_xy' with normalized 0..1000 `targetX`/`targetY` and targetId=''. " +
  "(4) Use action='fill_enter' for math/text inputs that submit on Enter, or 'fill' if separate Submit button exists. " +
  "(5) Return status='NEXT_AVAILABLE' when only a Next button remains, 'WAIT' during animation, 'NO_QUIZ' when nothing actionable exists. " +
  "(6) Write `explanation` concisely in Korean (show math steps when relevant).";

const SCREEN_CONTROL_SCHEMA = {
  type: "OBJECT",
  properties: {
    status: { type: "STRING", enum: ["SOLVED", "NEXT_AVAILABLE", "WAIT", "NO_QUIZ"] },
    question: { type: "STRING" },
    answerText: { type: "STRING" },
    targetId: { type: "STRING" },
    action: { type: "STRING", enum: ["click", "fill", "fill_enter", "click_xy", "wait", "none"] },
    fillValue: { type: "STRING" },
    nextButtonId: { type: "STRING" },
    targetX: { type: "INTEGER" },
    targetY: { type: "INTEGER" },
    explanation: { type: "STRING" },
    confidence: { type: "STRING", enum: ["높음", "보통", "낮음"] },
  },
  required: ["status", "question", "answerText", "targetId", "action", "fillValue", "nextButtonId", "targetX", "targetY", "explanation", "confidence"],
};

async function applyTorProxy(enabled, proxyUrl) {
  const ses = session.fromPartition("persist:devshield");
  if (enabled) {
    const clean = (proxyUrl || "socks5://127.0.0.1:9050").trim();
    await ses.setProxy({ proxyRules: clean, proxyBypassRules: "localhost,127.0.0.1" });
    store.torEnabled = true;
    store.torProxy = clean;
  } else {
    await ses.setProxy({ mode: "direct" });
    store.torEnabled = false;
  }
  saveStore(store);
}

function createWindow() {
  Menu.setApplicationMenu(null);
  mainWindow = new BrowserWindow({
    width: 1360,
    height: 860,
    minWidth: 920,
    minHeight: 600,
    backgroundColor: "#111318",
    title: "DevShield Desktop (Chromium)",
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true,
      nodeIntegration: false,
      webviewTag: true,
    },
  });

  mainWindow.loadFile(path.join(__dirname, "renderer", "index.html"));

  mainWindow.webContents.on("before-input-event", (event, input) => {
    if (input.type !== "keyDown") return;
    if (input.key === "F12" || (input.control && input.shift && input.key.toLowerCase() === "i")) {
      event.preventDefault();
      mainWindow.webContents.send("app:shortcut", "devtools");
    } else if (input.control && input.key.toLowerCase() === "t") {
      event.preventDefault();
      mainWindow.webContents.send("app:shortcut", "new-tab");
    } else if (input.control && input.key.toLowerCase() === "w") {
      event.preventDefault();
      mainWindow.webContents.send("app:shortcut", "close-tab");
    } else if (input.key === "F5" || (input.control && input.key.toLowerCase() === "r")) {
      event.preventDefault();
      mainWindow.webContents.send("app:shortcut", "reload");
    }
  });
}

function registerIpcHandlers() {
  ipcMain.handle("settings:get", () => publicSettings());
  ipcMain.handle("app:versions", () => ({
    chromium: process.versions.chrome,
    electron: process.versions.electron,
    node: process.versions.node,
    platform: process.platform,
    arch: process.arch,
  }));

  ipcMain.handle("keys:save", (_e, { keys, selectedModel }) => {
    const next = { ...store, keys: [...store.keys], statuses: [...store.statuses] };
    let firstNonEmpty = -1;
    for (let i = 0; i < MAX_GEMINI_KEYS; i += 1) {
      const cleaned = String(keys?.[i] || "").trim();
      if (cleaned) {
        if (firstNonEmpty === -1) firstNonEmpty = i;
        if (cleaned !== next.keys[i]) next.statuses[i] = "저장됨 (미테스트)";
        next.keys[i] = cleaned;
      } else {
        next.keys[i] = "";
        next.statuses[i] = "미입력";
      }
    }
    if (!next.keys[next.activeSlot]) {
      next.activeSlot = firstNonEmpty !== -1 ? firstNonEmpty : 0;
    }
    if (selectedModel) next.selectedModel = selectedModel;
    saveStore(next);
    return publicSettings();
  });

  ipcMain.handle("keys:clear", () => {
    const next = {
      ...store,
      keys: Array(MAX_GEMINI_KEYS).fill(""),
      statuses: Array(MAX_GEMINI_KEYS).fill("미입력"),
      activeSlot: 0,
    };
    saveStore(next);
    return publicSettings();
  });

  ipcMain.handle("keys:test", async (_e, { keys, selectedModel }) => {
    const next = { ...store, keys: [...store.keys], statuses: [...store.statuses] };
    for (let i = 0; i < MAX_GEMINI_KEYS; i += 1) {
      const cleaned = String(keys?.[i] || "").trim();
      if (cleaned !== next.keys[i]) next.statuses[i] = cleaned ? "저장됨 (미테스트)" : "미입력";
      next.keys[i] = cleaned;
    }
    if (selectedModel) next.selectedModel = selectedModel;
    saveStore(next);
    const result = await geminiClient.testAllKeys();
    return { result, settings: publicSettings() };
  });

  ipcMain.handle("models:fetch", async (_e, { keys, selectedModel }) => {
    const next = { ...store, keys: [...store.keys], statuses: [...store.statuses] };
    for (let i = 0; i < MAX_GEMINI_KEYS; i += 1) {
      next.keys[i] = String(keys?.[i] || "").trim();
    }
    if (selectedModel) next.selectedModel = selectedModel;
    saveStore(next);
    const models = await geminiClient.fetchAvailableModels();
    return { models, settings: publicSettings() };
  });

  ipcMain.handle("adblock:set", (_e, enabled) => {
    adBlock.setEnabled(enabled);
    store.adBlockEnabled = Boolean(enabled);
    saveStore(store);
    return publicSettings();
  });

  ipcMain.handle("tor:set", async (_e, { enabled, proxyUrl }) => {
    await applyTorProxy(Boolean(enabled), proxyUrl);
    return publicSettings();
  });

  ipcMain.handle("tor:check", async () => {
    try {
      const ses = session.fromPartition("persist:devshield");
      const res = await ses.fetch("https://check.torproject.org/api/ip");
      const data = await res.json();
      return { ok: true, isTor: Boolean(data.IsTor), ip: data.IP || "" };
    } catch (err) {
      return { ok: false, error: err.message || "Tor 프록시 연결 실패 (127.0.0.1:9050 확인)" };
    }
  });

  ipcMain.handle("devtools:open", (_e, wcId) => {
    const target = webContents.fromId(wcId);
    if (target) {
      if (target.isDevToolsOpened()) target.closeDevTools();
      else target.openDevTools({ mode: "right" });
      return true;
    }
    return false;
  });

  ipcMain.handle("tab:capture", async (_e, wcId) => {
    const target = webContents.fromId(wcId);
    if (!target) return null;
    try {
      const img = await target.capturePage();
      const size = img.getSize();
      const maxSide = 960;
      const resized = Math.max(size.width, size.height) > maxSide
        ? img.resize(size.width >= size.height ? { width: maxSide } : { height: maxSide })
        : img;
      return resized.toJPEG(72).toString("base64");
    } catch {
      return null;
    }
  });

  ipcMain.handle("ai:summarize", async (_e, { title, url, text }) => {
    const prompt = `웹페이지 제목: ${title}\nURL: ${url}\n\n본문:\n${String(text || "").slice(0, 12000)}`;
    const full = await geminiClient.executeWithRotation({
      systemPrompt: SUMMARY_SYSTEM_PROMPT,
      userPrompt: prompt,
      jsonMode: false,
      onPartial: (partial) => {
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send("ai:summary-chunk", partial);
        }
      },
    });
    return { full, settings: publicSettings() };
  });

  ipcMain.handle("ai:solve-screen", async (_e, { snapshotJson, imageBase64, goalHint }) => {
    const hint = (goalHint || "").trim() ? `\n\nUser Goal / Strategy Hint:\n${goalHint.trim()}` : "";
    const prompt = `Analyze this webpage/game screen, solve any math or quiz problem carefully, and return the exact action JSON.${hint}\n\nDOM Snapshot JSON:\n${snapshotJson}`;
    const raw = await geminiClient.executeWithRotation({
      systemPrompt: SCREEN_CONTROL_SYSTEM_PROMPT,
      userPrompt: prompt,
      imageBase64: imageBase64 || null,
      jsonMode: true,
      responseSchema: SCREEN_CONTROL_SCHEMA,
    });
    const cleaned = raw.trim().replace(/^```json/i, "").replace(/^```/, "").replace(/```$/, "").trim();
    return { decision: JSON.parse(cleaned), settings: publicSettings() };
  });
}

app.whenReady().then(async () => {
  store = loadStore();
  adBlock.setEnabled(store.adBlockEnabled);
  const browserSession = session.fromPartition("persist:devshield");
  adBlock.attach(browserSession);
  if (store.torEnabled) {
    await applyTorProxy(true, store.torProxy).catch(() => {});
  }
  registerIpcHandlers();
  createWindow();

  app.on("activate", () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on("window-all-closed", () => {
  if (process.platform !== "darwin") app.quit();
});
