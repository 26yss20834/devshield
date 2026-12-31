const { contextBridge, ipcRenderer } = require("electron");

contextBridge.exposeInMainWorld("devshield", {
  getSettings: () => ipcRenderer.invoke("settings:get"),
  saveKeys: (payload) => ipcRenderer.invoke("keys:save", payload),
  clearKeys: () => ipcRenderer.invoke("keys:clear"),
  testKeys: (payload) => ipcRenderer.invoke("keys:test", payload),
  fetchModels: (payload) => ipcRenderer.invoke("models:fetch", payload),
  setAdBlock: (enabled) => ipcRenderer.invoke("adblock:set", enabled),
  setTorProxy: (payload) => ipcRenderer.invoke("tor:set", payload),
  checkTorExit: () => ipcRenderer.invoke("tor:check"),
  summarizePage: (payload) => ipcRenderer.invoke("ai:summarize", payload),
  solveScreen: (payload) => ipcRenderer.invoke("ai:solve-screen", payload),
  openDevToolsFor: (webContentsId) => ipcRenderer.invoke("devtools:open", webContentsId),
  captureTabJpeg: (webContentsId) => ipcRenderer.invoke("tab:capture", webContentsId),
  onBlockedCount: (cb) => ipcRenderer.on("adblock:count", (_e, count) => cb(count)),
  onSummaryChunk: (cb) => ipcRenderer.on("ai:summary-chunk", (_e, text) => cb(text)),
  onShortcut: (cb) => ipcRenderer.on("app:shortcut", (_e, action) => cb(action)),
  getChromiumVersion: () => ipcRenderer.invoke("app:versions"),
});
