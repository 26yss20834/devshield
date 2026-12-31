const state = {
  tabs: [],
  activeTabId: null,
  nextId: 1,
  settings: null,
  models: [],
  aiRunning: false,
  aiAbortFlag: false,
  aiSolvedCount: 0,
};

const $ = (id) => document.getElementById(id);

function showToast(msg) {
  const el = $("toast");
  el.textContent = msg;
  el.classList.remove("hidden");
  clearTimeout(showToast._timer);
  showToast._timer = setTimeout(() => el.classList.add("hidden"), 2600);
}

function normalizeUrl(input) {
  const raw = (input || "").trim();
  if (!raw) return "";
  if (/^https?:\/\//i.test(raw)) return raw;
  if (/^[\w-]+(\.[\w-]+)+(:\d+)?(\/.*)?$/.test(raw)) return "https://" + raw;
  return `https://www.google.com/search?q=${encodeURIComponent(raw)}`;
}

function activeTab() {
  return state.tabs.find((t) => t.id === state.activeTabId) || null;
}

function renderTabs() {
  const list = $("tab-list");
  list.innerHTML = "";
  for (const tab of state.tabs) {
    const el = document.createElement("div");
    el.className = "tab-item" + (tab.id === state.activeTabId ? " active" : "");
    const title = document.createElement("span");
    title.className = "tab-title";
    title.textContent = tab.title || "새 탭";
    const close = document.createElement("button");
    close.className = "tab-close";
    close.textContent = "✕";
    close.onclick = (e) => {
      e.stopPropagation();
      closeTab(tab.id);
    };
    el.appendChild(title);
    el.appendChild(close);
    el.onclick = () => switchTab(tab.id);
    list.appendChild(el);
  }
}

function createTab(initialUrl = "") {
  const id = state.nextId++;
  const tab = { id, url: initialUrl, title: "새 탭", webview: null };
  if (initialUrl) attachWebview(tab, initialUrl);
  state.tabs.push(tab);
  switchTab(id);
}

function attachWebview(tab, url) {
  const wv = document.createElement("webview");
  wv.setAttribute("partition", "persist:devshield");
  wv.setAttribute("allowpopups", "");
  wv.src = url;
  wv.addEventListener("page-title-updated", (e) => {
    tab.title = e.title || tab.url;
    renderTabs();
  });
  wv.addEventListener("did-navigate", (e) => {
    tab.url = e.url;
    if (tab.id === state.activeTabId) $("url-input").value = e.url;
  });
  wv.addEventListener("did-navigate-in-page", (e) => {
    tab.url = e.url;
    if (tab.id === state.activeTabId) $("url-input").value = e.url;
  });
  $("webview-stack").appendChild(wv);
  tab.webview = wv;
}

function switchTab(id) {
  state.activeTabId = id;
  for (const t of state.tabs) {
    if (t.webview) t.webview.classList.toggle("hidden", t.id !== id);
  }
  const cur = activeTab();
  const hasPage = Boolean(cur && cur.webview);
  $("start-page").classList.toggle("hidden", hasPage);
  $("url-input").value = cur?.url || "";
  renderTabs();
}

function closeTab(id) {
  const idx = state.tabs.findIndex((t) => t.id === id);
  if (idx === -1) return;
  const [removed] = state.tabs.splice(idx, 1);
  if (removed.webview) removed.webview.remove();
  if (state.tabs.length === 0) {
    createTab("");
  } else if (state.activeTabId === id) {
    switchTab(state.tabs[Math.max(0, idx - 1)].id);
  } else {
    renderTabs();
  }
}

function navigateActive(raw) {
  const url = normalizeUrl(raw);
  if (!url) return;
  const tab = activeTab();
  if (!tab) return;
  tab.url = url;
  if (!tab.webview) {
    attachWebview(tab, url);
  } else {
    tab.webview.src = url;
  }
  switchTab(tab.id);
}

function renderKeyModal() {
  const s = state.settings;
  if (!s) return;
  const select = $("model-select");
  select.innerHTML = "";
  const list = state.models.length > 0 ? state.models : s.defaultModels;
  for (const m of list) {
    const opt = document.createElement("option");
    opt.value = m.id;
    opt.textContent = `${m.label} (${m.id})`;
    if (m.id === s.selectedModel) opt.selected = true;
    select.appendChild(opt);
  }
  const wrap = $("key-slots");
  wrap.innerHTML = "";
  for (let i = 0; i < 7; i += 1) {
    const row = document.createElement("div");
    row.className = "key-row";
    const meta = document.createElement("div");
    meta.className = "key-meta";
    const activeMark = i === s.activeSlot && s.keys[i] ? " · 활성" : "";
    meta.innerHTML = `<span>키 ${i + 1}${activeMark}</span><span>${s.statuses[i] || "미입력"}</span>`;
    const inputWrap = document.createElement("div");
    inputWrap.className = "key-input-wrap";
    const input = document.createElement("input");
    input.type = "password";
    input.id = `key-input-${i}`;
    input.placeholder = `AIza... (슬롯 ${i + 1})`;
    input.value = s.keys[i] || "";
    const toggle = document.createElement("button");
    toggle.className = "pill-btn";
    toggle.textContent = "보기";
    toggle.onclick = () => {
      const showing = input.type === "text";
      input.type = showing ? "password" : "text";
      toggle.textContent = showing ? "보기" : "숨김";
    };
    inputWrap.appendChild(input);
    inputWrap.appendChild(toggle);
    row.appendChild(meta);
    row.appendChild(inputWrap);
    wrap.appendChild(row);
  }
  $("btn-keys").textContent = s.configuredCount > 0 ? `API 키 (${s.configuredCount}/7)` : "API 키";
}

function collectKeyInputs() {
  return Array.from({ length: 7 }, (_, i) => $(`key-input-${i}`)?.value || "");
}

function updateTopBadges() {
  const s = state.settings;
  if (!s) return;
  $("btn-adblock").classList.toggle("active", s.adBlockEnabled);
  $("btn-adblock").textContent = s.adBlockEnabled ? `광고 ${s.blockedCount || 0}` : "광고 OFF";
  $("btn-tor").classList.toggle("active", s.torEnabled);
  $("tor-proxy-input").value = s.torProxy || "socks5://127.0.0.1:9050";
  $("btn-keys").textContent = s.configuredCount > 0 ? `API 키 (${s.configuredCount}/7)` : "API 키";
}

async function runSummary() {
  const tab = activeTab();
  if (!tab || !tab.webview) return showToast("먼저 요약할 웹페이지를 열어주세요.");
  $("summary-modal").classList.remove("hidden");
  $("summary-output").textContent = "웹페이지 본문 추출 중…";
  try {
    const text = await tab.webview.executeJavaScript(`(document.body ? document.body.innerText : '').slice(0, 12000)`);
    if (!text || text.trim().length < 20) {
      $("summary-output").textContent = "요약할 텍스트가 충분하지 않습니다.";
      return;
    }
    $("summary-output").textContent = "Gemini AI가 요약 중…";
    const { full, settings } = await window.devshield.summarizePage({ title: tab.title, url: tab.url, text });
    state.settings = settings;
    updateTopBadges();
    $("summary-output").textContent = full;
  } catch (err) {
    $("summary-output").textContent = `오류: ${err.message}`;
  }
}

const EXTRACT_DOM_JS = `(() => {
  document.querySelectorAll('[data-ds-quiz-id]').forEach(el => el.removeAttribute('data-ds-quiz-id'));
  const vw = Math.max(1, window.innerWidth || 1);
  const vh = Math.max(1, window.innerHeight || 1);
  const items = [];
  const seen = new Set();
  const cands = document.querySelectorAll('button, input, textarea, select, label, [role="button"], [role="option"], a, [onclick], [tabindex], [class*="card"], [class*="choice"], [class*="btn"], [class*="key"], [class*="num"]');
  let idx = 0;
  for (const el of cands) {
    if (items.length >= 110 || seen.has(el)) continue;
    const st = getComputedStyle(el);
    const r = el.getBoundingClientRect();
    if (st.display === 'none' || st.visibility === 'hidden' || r.width < 14 || r.height < 14) continue;
    if (r.bottom < -40 || r.top > vh + 120) continue;
    const tag = el.tagName.toLowerCase();
    const type = (el.getAttribute('type') || '').toLowerCase();
    if (type === 'hidden' || type === 'password') continue;
    const text = (el.innerText || el.value || el.getAttribute('aria-label') || el.getAttribute('placeholder') || '').replace(/\\s+/g, ' ').trim().slice(0, 120);
    if (!text && tag !== 'input' && tag !== 'textarea') continue;
    seen.add(el);
    const id = 'q_' + (idx++);
    el.setAttribute('data-ds-quiz-id', id);
    items.push({ id, tag, type, text, cx: Math.round(((r.left + r.width / 2) / vw) * 1000), cy: Math.round(((r.top + r.height / 2) / vh) * 1000) });
  }
  return JSON.stringify({ url: location.href, title: document.title, vw, vh, text: (document.body?.innerText || '').slice(0, 5000), items });
})()`;

async function executeAiAction(wv, decision, autoClick) {
  if (decision.action === "click_xy" && decision.targetX >= 0 && decision.targetY >= 0) {
    await wv.executeJavaScript(`(() => {
      const vw = Math.max(1, innerWidth), vh = Math.max(1, innerHeight);
      const px = Math.round((${decision.targetX} / 1000) * vw);
      const py = Math.round((${decision.targetY} / 1000) * vh);
      const el = document.elementFromPoint(px, py);
      if (${Boolean(autoClick)} && el) { el.focus?.(); el.click?.(); }
      return !!el;
    })()`);
    return;
  }
  if (!decision.targetId) return;
  const target = JSON.stringify(String(decision.targetId));
  const fillVal = JSON.stringify(String(decision.fillValue ?? ""));
  if (decision.action === "fill" || decision.action === "fill_enter") {
    const enter = decision.action === "fill_enter";
    await wv.executeJavaScript(`(() => {
      const node = document.querySelector('[data-ds-quiz-id=' + ${target} + ']');
      if (!node || !${Boolean(autoClick)}) return false;
      node.focus();
      const proto = node.tagName === 'TEXTAREA' ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      const setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;
      if (setter) setter.call(node, ${fillVal});
      else node.value = ${fillVal};
      node.dispatchEvent(new Event('input', { bubbles: true }));
      node.dispatchEvent(new Event('change', { bubbles: true }));
      if (${enter}) {
        ['keydown','keypress','keyup'].forEach(n => node.dispatchEvent(new KeyboardEvent(n, { key: 'Enter', code: 'Enter', keyCode: 13, bubbles: true })));
        node.form?.requestSubmit?.();
      }
      return true;
    })()`);
  } else if (decision.action === "click" && autoClick) {
    await wv.executeJavaScript(`(() => {
      const node = document.querySelector('[data-ds-quiz-id=' + ${target} + ']');
      if (!node) return false;
      node.scrollIntoView({ block: 'center' });
      node.focus?.();
      node.click?.();
      return true;
    })()`);
  }
}

function getSafeWebContentsId(wv) {
  if (!wv) return null;
  try {
    return wv.getWebContentsId();
  } catch {
    return null;
  }
}

async function runAiControlLoop() {
  const tab = activeTab();
  if (!tab || !tab.webview) return showToast("먼저 웹페이지나 수학 게임을 열어주세요.");
  const autoClick = $("chk-auto-click").checked;
  const autoNext = $("chk-auto-next").checked;
  const goalHint = $("ai-goal-input").value;
  const maxSteps = autoNext ? 25 : 1;

  state.aiRunning = true;
  state.aiAbortFlag = false;
  $("btn-ai-run").classList.add("hidden");
  $("btn-ai-stop").classList.remove("hidden");

  try {
    let steps = 0;
    let noQuizStreak = 0;
    while (steps < maxSteps && !state.aiAbortFlag) {
      $("ai-hud-status").textContent = `화면 스캔 및 Gemini 계산 중… (${steps + 1}/${maxSteps})`;
      const snapshotJson = await tab.webview.executeJavaScript(EXTRACT_DOM_JS);
      const wcId = getSafeWebContentsId(tab.webview);
      if (wcId === null) {
        $("ai-hud-status").textContent = "페이지가 아직 로딩 중입니다. 잠시 후 다시 시도해주세요.";
        break;
      }
      const imageBase64 = await window.devshield.captureTabJpeg(wcId);
      const { decision, settings } = await window.devshield.solveScreen({ snapshotJson, imageBase64, goalHint });
      state.settings = settings;
      updateTopBadges();
      if (state.aiAbortFlag) break;

      if (decision.status === "NO_QUIZ") {
        noQuizStreak += 1;
        if (autoNext && steps > 0 && noQuizStreak < 2) {
          await new Promise((r) => setTimeout(r, 1200));
          continue;
        }
        $("ai-hud-status").textContent = decision.explanation || "풀 수 있는 문제나 버튼을 찾지 못했습니다.";
        break;
      }
      noQuizStreak = 0;
      if (decision.status === "WAIT") {
        $("ai-hud-status").textContent = "화면 전환 대기 중…";
        await new Promise((r) => setTimeout(r, 1100));
        steps += 1;
        continue;
      }
      await executeAiAction(tab.webview, decision, autoClick);
      state.aiSolvedCount += 1;
      $("ai-hud-count").textContent = `완료 ${state.aiSolvedCount}회`;
      $("ai-hud-status").textContent = `[${decision.answerText || decision.fillValue}]\n${decision.explanation || ""}`;
      steps += 1;
      if (!autoNext || !autoClick) break;
      await new Promise((r) => setTimeout(r, 1150));
    }
  } catch (err) {
    $("ai-hud-status").textContent = `오류: ${err.message}`;
  } finally {
    state.aiRunning = false;
    $("btn-ai-run").classList.remove("hidden");
    $("btn-ai-stop").classList.add("hidden");
  }
}

async function init() {
  state.settings = await window.devshield.getSettings();
  state.models = state.settings.defaultModels || [];
  const vers = await window.devshield.getChromiumVersion();
  $("engine-badge").textContent = `Chromium ${vers.chromium}`;
  $("start-engine-info").textContent = `Chromium ${vers.chromium} 내장 · 광고 차단 · Tor · F12 DevTools · 7키 Gemini AI`;
  updateTopBadges();
  createTab("");

  $("btn-new-tab").onclick = () => createTab("");
  $("btn-back").onclick = () => activeTab()?.webview?.canGoBack() && activeTab().webview.goBack();
  $("btn-forward").onclick = () => activeTab()?.webview?.canGoForward() && activeTab().webview.goForward();
  $("btn-reload").onclick = () => activeTab()?.webview?.reload();
  $("btn-home").onclick = () => {
    const t = activeTab();
    if (!t) return;
    if (t.webview) { t.webview.remove(); t.webview = null; }
    t.url = "";
    t.title = "새 탭";
    switchTab(t.id);
  };
  $("url-form").onsubmit = (e) => {
    e.preventDefault();
    navigateActive($("url-input").value);
  };
  document.querySelectorAll(".quick-card").forEach((b) => {
    b.onclick = () => navigateActive(b.dataset.url);
  });

  $("btn-adblock").onclick = async () => {
    state.settings = await window.devshield.setAdBlock(!state.settings.adBlockEnabled);
    updateTopBadges();
    showToast(state.settings.adBlockEnabled ? "광고 차단 켜짐" : "광고 차단 꺼짐");
  };
  $("btn-tor").onclick = () => $("tor-modal").classList.remove("hidden");
  $("btn-tor-on").onclick = async () => {
    state.settings = await window.devshield.setTorProxy({ enabled: true, proxyUrl: $("tor-proxy-input").value });
    updateTopBadges();
    showToast("Tor SOCKS5 프록시 켜짐");
  };
  $("btn-tor-off").onclick = async () => {
    state.settings = await window.devshield.setTorProxy({ enabled: false });
    updateTopBadges();
    showToast("Tor 꺼짐 (직접 연결)");
  };
  $("btn-tor-check").onclick = async () => {
    const out = $("tor-check-output");
    out.classList.remove("hidden");
    out.textContent = "연결 확인 중…";
    const res = await window.devshield.checkTorExit();
    out.textContent = res.ok
      ? `${res.isTor ? "Tor 연결됨 ✅" : "일반 IP 연결"} (${res.ip})`
      : `확인 실패: ${res.error}`;
  };

  $("btn-devtools").onclick = () => {
    const wv = activeTab()?.webview;
    if (!wv) return showToast("먼저 웹페이지를 열어주세요.");
    const wcId = getSafeWebContentsId(wv);
    if (wcId === null) return showToast("페이지가 아직 준비 중입니다.");
    window.devshield.openDevToolsFor(wcId);
  };

  $("btn-ai-control").onclick = () => $("ai-hud").classList.toggle("hidden");
  $("btn-hud-close").onclick = () => $("ai-hud").classList.add("hidden");
  $("btn-ai-run").onclick = () => runAiControlLoop();
  $("btn-ai-stop").onclick = () => { state.aiAbortFlag = true; };

  $("btn-summary").onclick = () => runSummary();
  $("btn-summary-retry").onclick = () => runSummary();

  $("btn-keys").onclick = () => {
    renderKeyModal();
    $("key-test-output").classList.add("hidden");
    $("keys-modal").classList.remove("hidden");
  };
  $("btn-keys-save").onclick = async () => {
    state.settings = await window.devshield.saveKeys({
      keys: collectKeyInputs(),
      selectedModel: $("model-select").value,
    });
    updateTopBadges();
    $("keys-modal").classList.add("hidden");
    showToast(`Gemini API 키 ${state.settings.configuredCount}/7개 저장됨`);
  };
  $("btn-keys-clear").onclick = async () => {
    state.settings = await window.devshield.clearKeys();
    renderKeyModal();
    updateTopBadges();
    showToast("저장된 키가 모두 삭제되었습니다.");
  };
  $("btn-keys-test").onclick = async () => {
    const out = $("key-test-output");
    out.classList.remove("hidden");
    out.textContent = "API 키 연결 테스트 중…";
    try {
      const { result, settings } = await window.devshield.testKeys({
        keys: collectKeyInputs(),
        selectedModel: $("model-select").value,
      });
      state.settings = settings;
      renderKeyModal();
      out.textContent = [result.summaryMessage, ...(result.slotDetails || []).map((d) => "• " + d)].join("\n");
    } catch (err) {
      out.textContent = `테스트 실패: ${err.message}`;
    }
  };
  $("btn-fetch-models").onclick = async () => {
    showToast("사용 가능한 모델 목록 조회 중…");
    try {
      const { models, settings } = await window.devshield.fetchModels({
        keys: collectKeyInputs(),
        selectedModel: $("model-select").value,
      });
      state.models = models;
      state.settings = settings;
      renderKeyModal();
      showToast(`모델 ${models.length - 1}개 불러옴`);
    } catch (err) {
      showToast(`모델 조회 실패: ${err.message}`);
    }
  };

  document.querySelectorAll("[data-close]").forEach((btn) => {
    btn.onclick = () => $(btn.dataset.close).classList.add("hidden");
  });

  window.devshield.onBlockedCount((count) => {
    if (!state.settings) return;
    state.settings.blockedCount = count;
    updateTopBadges();
  });
  window.devshield.onSummaryChunk((text) => {
    $("summary-output").textContent = text;
  });
  window.devshield.onShortcut((action) => {
    if (action === "devtools") $("btn-devtools").click();
    else if (action === "new-tab") createTab("");
    else if (action === "close-tab") closeTab(state.activeTabId);
    else if (action === "reload") activeTab()?.webview?.reload();
  });
}

init();
