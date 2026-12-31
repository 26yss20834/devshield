const BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models";
const MAX_GEMINI_KEYS = 7;
const GEMINI_MODEL_AUTO = "auto";

const DEFAULT_GEMINI_MODELS = [
  { id: GEMINI_MODEL_AUTO, label: "자동 (한도 최적·500/일 우선)", thinkingLevel: "MINIMAL" },
  { id: "gemini-3.5-flash-lite", label: "3.5 Flash-Lite (15RPM·500/일 추천)", thinkingLevel: "MINIMAL" },
  { id: "gemini-3.1-flash-lite", label: "3.1 Flash-Lite (15RPM·500/일)", thinkingLevel: "MINIMAL" },
  { id: "gemini-4-hydrogen", label: "4 Hydrogen (5RPM·20/일)", thinkingLevel: "LOW" },
  { id: "gemini-helium", label: "Helium (5RPM·20/일)", thinkingLevel: "LOW" },
  { id: "gemini-3.8-flash", label: "3.8 Flash (5RPM·20/일)", thinkingLevel: "LOW" },
  { id: "gemini-3.6-flash", label: "3.6 Flash (5RPM·20/일)", thinkingLevel: "LOW" },
  { id: "gemini-3-flash", label: "3 Flash (5RPM·20/일)", thinkingLevel: "LOW" },
  { id: "gemini-4-neon", label: "4 Neon (무료 한도 0/0)", thinkingLevel: "LOW" },
  { id: "gemini-4-carbon", label: "4 Carbon (무료 한도 0/0)", thinkingLevel: "MEDIUM" },
];

const AUTO_CANDIDATES = [
  { id: "gemini-3.5-flash-lite", thinkingLevel: "MINIMAL" }, // 15 RPM / 500 RPD
  { id: "gemini-3.1-flash-lite", thinkingLevel: "MINIMAL" }, // 15 RPM / 500 RPD
  { id: "gemini-4-hydrogen", thinkingLevel: "LOW" },         // 5 RPM / 20 RPD
  { id: "gemini-helium", thinkingLevel: "LOW" },             // 5 RPM / 20 RPD
  { id: "gemini-3.8-flash", thinkingLevel: "LOW" },          // 5 RPM / 20 RPD
  { id: "gemini-3.6-flash", thinkingLevel: "LOW" },          // 5 RPM / 20 RPD
  { id: "gemini-3-flash", thinkingLevel: "LOW" },            // 5 RPM / 20 RPD
];

function buildModelCandidates(selectedModel) {
  const clean = (selectedModel || "").trim();
  if (!clean || clean === GEMINI_MODEL_AUTO) return AUTO_CANDIDATES;
  const known = DEFAULT_GEMINI_MODELS.find((m) => m.id === clean);
  const thinking = known ? known.thinkingLevel : clean.toLowerCase().includes("lite") ? "MINIMAL" : "LOW";
  return [{ id: clean, thinkingLevel: thinking }, ...AUTO_CANDIDATES.filter((c) => c.id !== clean)];
}

function shortHttpReason(code, bodyText) {
  let msg = "";
  try {
    msg = JSON.parse(bodyText)?.error?.message || "";
  } catch {
    msg = "";
  }
  const lower = msg.toLowerCase();
  if (code === 429 || lower.includes("quota") || lower.includes("resource_exhausted")) return "한도초과(429)";
  if (lower.includes("api_key_invalid") || lower.includes("api key not valid")) return `잘못된 키(${code})`;
  if (code === 401 || code === 403) return `권한오류(${code})`;
  if (code === 404) return "모델없음(404)";
  if (code >= 500 && code <= 599) return `서버오류(${code})`;
  return `HTTP ${code}`;
}

function parseCandidateDetailed(rawJson) {
  try {
    const root = JSON.parse(rawJson);
    const first = root?.candidates?.[0];
    if (!first) return { text: "", emptyReason: "응답 후보 없음" };
    const finishReason = first.finishReason || "";
    const parts = first?.content?.parts || [];
    const text = parts
      .filter((p) => !p.thought && typeof p.text === "string")
      .map((p) => p.text)
      .join("");
    let emptyReason = "";
    if (!text.trim()) {
      if (finishReason === "SAFETY") emptyReason = "안전 필터 차단";
      else if (finishReason === "RECITATION") emptyReason = "저작권 필터 차단";
      else if (finishReason === "MAX_TOKENS") emptyReason = "토큰 부족";
      else emptyReason = "빈 응답";
    }
    return { text, emptyReason };
  } catch {
    return { text: "", emptyReason: "응답 파싱 오류" };
  }
}

function buildRequestBody({ systemPrompt, userPrompt, imageBase64, jsonMode, responseSchema, thinkingLevel, maxOutputTokens }) {
  const parts = [];
  if (imageBase64) {
    parts.push({
      inline_data: {
        mime_type: "image/jpeg",
        data: imageBase64,
      },
    });
  }
  parts.push({ text: userPrompt });

  const generationConfig = { maxOutputTokens };
  if (jsonMode) {
    generationConfig.responseMimeType = "application/json";
    if (responseSchema) generationConfig.responseSchema = responseSchema;
  }
  if (thinkingLevel) {
    generationConfig.thinkingConfig = { thinkingLevel };
  }

  return {
    system_instruction: { parts: [{ text: systemPrompt }] },
    contents: [{ role: "user", parts }],
    generationConfig,
  };
}

class GeminiDirectClient {
  constructor(getStore, onStoreUpdated) {
    this.getStore = getStore;
    this.onStoreUpdated = onStoreUpdated;
  }

  getOrderedCandidates() {
    const store = this.getStore();
    const start = Math.max(0, Math.min(MAX_GEMINI_KEYS - 1, store.activeSlot || 0));
    const list = [];
    for (let offset = 0; offset < MAX_GEMINI_KEYS; offset += 1) {
      const idx = (start + offset) % MAX_GEMINI_KEYS;
      const key = (store.keys[idx] || "").trim();
      if (key) list.push({ idx, key });
    }
    return list;
  }

  async callUnary(model, apiKey, body) {
    const res = await fetch(`${BASE_URL}/${model}:generateContent`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey,
      },
      body: JSON.stringify(body),
    });
    const raw = await res.text();
    if (!res.ok) {
      const err = new Error(`HTTP ${res.status}`);
      err.code = res.status;
      err.body = raw;
      throw err;
    }
    return parseCandidateDetailed(raw);
  }

  async callStreaming(model, apiKey, body, onPartial) {
    const res = await fetch(`${BASE_URL}/${model}:streamGenerateContent?alt=sse`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        "x-goog-api-key": apiKey,
      },
      body: JSON.stringify(body),
    });
    if (!res.ok) {
      const raw = await res.text();
      const err = new Error(`HTTP ${res.status}`);
      err.code = res.status;
      err.body = raw;
      throw err;
    }
    const reader = res.body.getReader();
    const decoder = new TextDecoder("utf-8");
    let buffer = "";
    let full = "";
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      buffer += decoder.decode(value, { stream: true });
      const lines = buffer.split("\n");
      buffer = lines.pop() || "";
      for (const rawLine of lines) {
        const line = rawLine.trim();
        if (!line.startsWith("data:")) continue;
        const data = line.slice(5).trim();
        if (!data || data === "[DONE]") continue;
        const { text } = parseCandidateDetailed(data);
        if (text) {
          full += text;
          if (typeof onPartial === "function") onPartial(full);
        }
      }
    }
    return full;
  }

  recordSuccess(idx, model) {
    const store = this.getStore();
    store.activeSlot = idx;
    store.statuses[idx] = `정상 (${model})`;
    this.onStoreUpdated(store);
  }

  recordFailure(idx, reason, rotate = true) {
    const store = this.getStore();
    store.statuses[idx] = String(reason || "실패").slice(0, 40);
    if (rotate) {
      for (let offset = 1; offset <= MAX_GEMINI_KEYS; offset += 1) {
        const candidate = (idx + offset) % MAX_GEMINI_KEYS;
        if ((store.keys[candidate] || "").trim()) {
          store.activeSlot = candidate;
          break;
        }
      }
    }
    this.onStoreUpdated(store);
  }

  async executeWithRotation({ systemPrompt, userPrompt, imageBase64, jsonMode, responseSchema, onPartial }) {
    const candidates = this.getOrderedCandidates();
    if (candidates.length === 0) {
      throw new Error("입력된 Gemini API 키가 없습니다. 우측 상단 [API 키] 버튼에서 최대 7개까지 등록하세요.");
    }
    const modelCandidates = buildModelCandidates(this.getStore().selectedModel);
    const failures = [];

    for (const { idx, key } of candidates) {
      let rotated = false;
      let lastReason = "";
      for (const modelCfg of modelCandidates) {
        let thinking = modelCfg.thinkingLevel;
        let triedNoThinking = false;
        let useSchema = Boolean(responseSchema);
        let triedNoSchema = false;

        while (true) {
          const body = buildRequestBody({
            systemPrompt,
            userPrompt,
            imageBase64,
            jsonMode,
            responseSchema: useSchema ? responseSchema : null,
            thinkingLevel: thinking,
            maxOutputTokens: jsonMode ? 4096 : 2048,
          });
          try {
            let output = "";
            if (onPartial) {
              output = await this.callStreaming(modelCfg.id, key, body, onPartial);
            } else {
              const parsed = await this.callUnary(modelCfg.id, key, body);
              if (!parsed.text.trim()) {
                lastReason = parsed.emptyReason || "빈 응답";
              } else {
                output = parsed.text;
              }
            }
            if (!output.trim()) {
              if (!triedNoThinking && thinking) {
                thinking = null;
                triedNoThinking = true;
                continue;
              }
              break;
            }
            this.recordSuccess(idx, modelCfg.id);
            return output;
          } catch (err) {
            const lowerBody = String(err.body || "").toLowerCase();
            if (err.code === 400 && !triedNoThinking && lowerBody.includes("thinking")) {
              thinking = null;
              triedNoThinking = true;
              continue;
            }
            if (err.code === 400 && !triedNoSchema && useSchema && lowerBody.includes("schema")) {
              useSchema = false;
              triedNoSchema = true;
              continue;
            }
            if (err.code === 404) {
              lastReason = "모델없음(404)";
              break;
            }
            if (err.code === 429 || lowerBody.includes("quota") || lowerBody.includes("resource_exhausted")) {
              lastReason = "한도초과(429)";
              break; // quotas are per-model; try remaining models on same key first
            }
            const reason = err.code ? shortHttpReason(err.code, err.body) : (err.message || "네트워크 오류").slice(0, 36);
            this.recordFailure(idx, reason, true);
            failures.push(`키 ${idx + 1}: ${reason}`);
            rotated = true;
            break;
          }
        }
        if (rotated) break;
      }
      if (!rotated && lastReason) {
        this.recordFailure(idx, lastReason, true);
        failures.push(`키 ${idx + 1}: ${lastReason}`);
      }
    }
    throw new Error(`등록된 Gemini API 키 ${candidates.length}개가 모두 실패했습니다. (${failures.join(" / ")})`);
  }

  async testAllKeys() {
    const candidates = this.getOrderedCandidates();
    if (candidates.length === 0) {
      return {
        workingSlotIndex: null,
        workingModel: null,
        summaryMessage: "입력된 API 키가 없습니다. 최소 1개 이상 입력하세요.",
        slotDetails: [],
      };
    }
    const modelCandidates = buildModelCandidates(this.getStore().selectedModel);
    const slotDetails = [];
    let firstWorkingSlot = null;
    let firstWorkingModel = null;

    for (const { idx, key } of candidates) {
      let ok = false;
      let lastReason = "";
      for (const modelCfg of modelCandidates) {
        let thinking = modelCfg.id.toLowerCase().includes("lite") ? "MINIMAL" : "LOW";
        let retriedNoThink = false;
        let moveNext = false;
        while (true) {
          try {
            const body = buildRequestBody({
              systemPrompt: "Reply with OK.",
              userPrompt: "Ping",
              jsonMode: false,
              thinkingLevel: thinking,
              maxOutputTokens: 128,
            });
            const parsed = await this.callUnary(modelCfg.id, key, body);
            if (parsed.text.trim()) {
              this.recordSuccess(idx, modelCfg.id);
              slotDetails.push(`키 ${idx + 1}: 정상 (${modelCfg.id})`);
              if (firstWorkingSlot === null) {
                firstWorkingSlot = idx;
                firstWorkingModel = modelCfg.id;
              }
              ok = true;
              break;
            }
            if (!retriedNoThink && thinking) {
              thinking = null;
              retriedNoThink = true;
              continue;
            }
            lastReason = parsed.emptyReason || "빈 응답";
            moveNext = true;
            break;
          } catch (err) {
            if (err.code === 400 && !retriedNoThink && String(err.body || "").toLowerCase().includes("thinking")) {
              thinking = null;
              retriedNoThink = true;
              continue;
            }
            const lowerErr = String(err.body || "").toLowerCase();
            lastReason = err.code ? shortHttpReason(err.code, err.body) : "네트워크 오류";
            if (err.code === 404 || err.code === 429 || lowerErr.includes("quota") || lowerErr.includes("resource_exhausted")) {
              moveNext = true;
              break;
            }
            break;
          }
        }
        if (ok || !moveNext) break;
      }
      if (!ok) {
        this.recordFailure(idx, lastReason || "실패", false);
        slotDetails.push(`키 ${idx + 1}: 실패 (${lastReason || "실패"})`);
      }
    }

    if (firstWorkingSlot !== null) {
      const store = this.getStore();
      store.activeSlot = firstWorkingSlot;
      this.onStoreUpdated(store);
    }
    return {
      workingSlotIndex: firstWorkingSlot,
      workingModel: firstWorkingModel,
      summaryMessage: firstWorkingSlot !== null
        ? `테스트 완료: 키 ${firstWorkingSlot + 1} (${firstWorkingModel}) 사용 가능!`
        : "사용 가능한 API 키가 없습니다. 키 유효성·한도를 확인하세요.",
      slotDetails,
    };
  }

  async fetchAvailableModels() {
    const candidates = this.getOrderedCandidates();
    if (candidates.length === 0) return DEFAULT_GEMINI_MODELS;
    let lastError = null;
    for (const { idx, key } of candidates) {
      try {
        const res = await fetch(`${BASE_URL}?pageSize=100`, {
          headers: { "x-goog-api-key": key },
        });
        const raw = await res.text();
        if (!res.ok) throw new Error(shortHttpReason(res.status, raw));
        const root = JSON.parse(raw);
        const models = root.models || [];
        const seen = new Set([GEMINI_MODEL_AUTO]);
        const discovered = [];
        for (const obj of models) {
          const id = String(obj.name || "").replace(/^models\//, "").trim();
          if (!id || seen.has(id)) continue;
          const lower = id.toLowerCase();
          if (!lower.startsWith("gemini-")) continue;
          if (["embedding", "imagen", "veo", "tts", "audio", "live", "gemini-1.5", "gemini-2.0", "aqa"].some((s) => lower.includes(s))) continue;
          if (!Array.isArray(obj.supportedGenerationMethods) || !obj.supportedGenerationMethods.includes("generateContent")) continue;
          seen.add(id);
          discovered.push({
            id,
            label: obj.displayName || id,
            thinkingLevel: lower.includes("lite") ? "MINIMAL" : "LOW",
          });
        }
        if (discovered.length > 0) {
          const store = this.getStore();
          store.activeSlot = idx;
          this.onStoreUpdated(store);
          const merged = [DEFAULT_GEMINI_MODELS[0]];
          const mergedIds = new Set([GEMINI_MODEL_AUTO]);
          for (const m of [...discovered, ...DEFAULT_GEMINI_MODELS]) {
            if (!mergedIds.has(m.id)) {
              mergedIds.add(m.id);
              merged.push(m);
            }
          }
          return merged;
        }
      } catch (err) {
        lastError = err;
      }
    }
    if (lastError) throw lastError;
    return DEFAULT_GEMINI_MODELS;
  }
}

module.exports = {
  BASE_URL,
  MAX_GEMINI_KEYS,
  GEMINI_MODEL_AUTO,
  DEFAULT_GEMINI_MODELS,
  GeminiDirectClient,
};
