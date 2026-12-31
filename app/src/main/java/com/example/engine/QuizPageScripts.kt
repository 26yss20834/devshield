package com.example.engine

import org.json.JSONObject

/**
 * In-app WebView DOM reader & screen-control scripts for AI Quiz & Auto-Play Mode.
 * Only inspects and interacts with the current webpage inside DevShield's WebView.
 */
object QuizPageScripts {

    const val QUIZ_LAB_URL = "https://devshield.local/quiz"

    /**
     * Collects visible page text, viewport dimensions, and interactive DOM elements
     * (including buttons, inputs, cards, clickable divs/spans, number pads, and role="button")
     * with normalized 0..1000 center coordinates so Gemini can control quizzes and math games accurately.
     */
    fun extractQuizSnapshotScript(): String = """
        (function() {
          try {
            document.querySelectorAll('[data-ds-quiz-id]').forEach(function(el) {
              el.removeAttribute('data-ds-quiz-id');
            });
            var vw = Math.max(1, window.innerWidth || document.documentElement.clientWidth || 1);
            var vh = Math.max(1, window.innerHeight || document.documentElement.clientHeight || 1);
            var items = [];
            var seenEls = new Set();
            var candidates = document.querySelectorAll(
              'button, input, textarea, select, label, [role="button"], [role="radio"], [role="checkbox"], [role="option"], [role="tab"], a, [onclick], [tabindex], [data-action], [data-value], [class*="choice"], [class*="option"], [class*="answer"], [class*="quiz"], [class*="card"], [class*="tile"], [class*="btn"], [class*="key"], [class*="num"]'
            );
            function isVisible(el) {
              if (!el || !el.getBoundingClientRect) return false;
              var style = window.getComputedStyle(el);
              if (style.display === 'none' || style.visibility === 'hidden' || style.pointerEvents === 'none' || parseFloat(style.opacity || '1') === 0) return false;
              var r = el.getBoundingClientRect();
              if (r.width < 14 || r.height < 14) return false;
              if (r.bottom < -40 || r.top > vh + 120 || r.right < -40 || r.left > vw + 40) return false;
              return true;
            }
            function cleanText(s) {
              return (s || '').replace(/\s+/g, ' ').trim().slice(0, 140);
            }
            var idx = 0;
            function addCandidate(el) {
              if (items.length >= 110) return;
              if (!el || seenEls.has(el)) return;
              if (el.closest('#ds-ai-quiz-overlay')) return;
              if (!isVisible(el)) return;
              var tag = (el.tagName || '').toLowerCase();
              var type = (el.getAttribute('type') || '').toLowerCase();
              if (type === 'hidden' || type === 'password') return;
              var role = (el.getAttribute('role') || '').toLowerCase();
              var text = cleanText(
                el.innerText || el.value || el.getAttribute('aria-label') ||
                el.getAttribute('data-value') || el.getAttribute('placeholder') || el.getAttribute('title')
              );
              if (!text && tag === 'input' && (type === 'radio' || type === 'checkbox')) {
                var parent = el.closest('label') || el.parentElement;
                text = cleanText(parent ? parent.innerText : '');
              }
              if (!text && tag !== 'input' && tag !== 'textarea' && tag !== 'select') return;
              if (tag === 'a' && text.length < 2) return;
              // Skip huge container wrappers that enclose too much of the screen
              var r = el.getBoundingClientRect();
              if ((tag === 'div' || tag === 'section' || tag === 'main') && r.width > vw * 0.85 && r.height > vh * 0.55) return;

              seenEls.add(el);
              var id = 'q_' + (idx++);
              el.setAttribute('data-ds-quiz-id', id);
              var cx = Math.round(((r.left + r.width / 2) / vw) * 1000);
              var cy = Math.round(((r.top + r.height / 2) / vh) * 1000);
              items.push({
                id: id,
                tag: tag,
                type: type,
                role: role,
                text: text,
                checked: !!el.checked || el.getAttribute('aria-checked') === 'true',
                disabled: !!el.disabled || el.getAttribute('aria-disabled') === 'true',
                cx: Math.max(0, Math.min(1000, cx)),
                cy: Math.max(0, Math.min(1000, cy)),
                w: Math.round(r.width),
                h: Math.round(r.height)
              });
            }

            for (var i = 0; i < candidates.length && items.length < 110; i++) {
              addCandidate(candidates[i]);
            }

            // Fallback scan for clickable cursor:pointer elements (common in HTML5 math/card games)
            if (items.length < 80) {
              var allDivs = document.querySelectorAll('div, span, li, td');
              for (var j = 0; j < allDivs.length && items.length < 110; j++) {
                var d = allDivs[j];
                if (seenEls.has(d)) continue;
                var st = window.getComputedStyle(d);
                if (st.cursor === 'pointer') addCandidate(d);
              }
            }

            var hasCanvas = document.querySelectorAll('canvas').length > 0;
            var rawText = (document.body ? document.body.innerText : '')
              .replace(/[ \t]+/g, ' ')
              .replace(/\n{3,}/g, '\n\n')
              .trim()
              .slice(0, 6000);
            return JSON.stringify({
              url: location.href,
              title: document.title || '',
              vw: vw,
              vh: vh,
              hasCanvas: hasCanvas,
              text: rawText,
              items: items
            });
          } catch (e) {
            return JSON.stringify({ error: String(e), url: location.href, title: document.title || '', text: '', items: [] });
          }
        })();
    """.trimIndent()

    /**
     * Visually moves an animated AI cursor + glowing ring to the target DOM element,
     * scrolls it into view if off-screen, and executes click / fill / fill_enter / highlight.
     */
    fun executeQuizActionScript(
        targetId: String,
        action: String,
        fillText: String,
        badgeLabel: String,
    ): String {
        val safeTarget = JSONObject.quote(targetId)
        val safeAction = JSONObject.quote(action)
        val safeFill = JSONObject.quote(fillText)
        val safeBadge = JSONObject.quote(badgeLabel)
        return """
            (function() {
              try {
                var targetId = $safeTarget;
                var action = $safeAction;
                var fillText = $safeFill;
                var badgeLabel = $safeBadge;
                var el = targetId ? document.querySelector('[data-ds-quiz-id="' + targetId + '"]') : null;
                if (!el) {
                  return JSON.stringify({ ok: false, reason: '대상 요소를 찾지 못했습니다: ' + targetId });
                }

                var rectBefore = el.getBoundingClientRect();
                var vh = window.innerHeight || document.documentElement.clientHeight || 1;
                if (rectBefore.top < 12 || rectBefore.bottom > vh - 12) {
                  try { el.scrollIntoView({ behavior: 'auto', block: 'center' }); } catch (_) {}
                }

                var rect = el.getBoundingClientRect();
                showDsAiOverlay(rect.left, rect.top, rect.width, rect.height, badgeLabel);

                if (action === 'fill' || action === 'fill_enter') {
                  el.focus && el.focus();
                  var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                  var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                  if (setter && setter.set) {
                    setter.set.call(el, fillText);
                  } else {
                    el.value = fillText;
                  }
                  el.dispatchEvent(new Event('input', { bubbles: true }));
                  el.dispatchEvent(new Event('change', { bubbles: true }));
                  if (action === 'fill_enter') {
                    ['keydown', 'keypress', 'keyup'].forEach(function(evtName) {
                      try {
                        el.dispatchEvent(new KeyboardEvent(evtName, { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true }));
                      } catch (_) {}
                    });
                    if (el.form && el.form.requestSubmit) {
                      try { el.form.requestSubmit(); } catch (_) {}
                    } else if (el.form && el.form.submit) {
                      try { el.form.submit(); } catch (_) {}
                    }
                  }
                  return JSON.stringify({ ok: true, action: action });
                }

                if (action === 'click') {
                  dispatchFullClick(el, rect.left + rect.width / 2, rect.top + rect.height / 2);
                  return JSON.stringify({ ok: true, action: 'click' });
                }

                return JSON.stringify({ ok: true, action: 'highlight' });

                function dispatchFullClick(node, cx, cy) {
                  try { node.focus && node.focus(); } catch (_) {}
                  try {
                    if (typeof PointerEvent !== 'undefined') {
                      node.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true, clientX: cx, clientY: cy, pointerType: 'touch' }));
                      node.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, cancelable: true, clientX: cx, clientY: cy, pointerType: 'touch' }));
                    }
                  } catch (_) {}
                  ['mousedown', 'mouseup'].forEach(function(evt) {
                    try { node.dispatchEvent(new MouseEvent(evt, { bubbles: true, cancelable: true, view: window, clientX: cx, clientY: cy })); } catch (_) {}
                  });
                  try {
                    if (typeof node.click === 'function') {
                      node.click();
                    } else {
                      node.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, view: window, clientX: cx, clientY: cy }));
                    }
                  } catch (_) {}
                  var tag = (node.tagName || '').toLowerCase();
                  var type = (node.getAttribute && (node.getAttribute('type') || '').toLowerCase()) || '';
                  if (tag === 'input' && (type === 'radio' || type === 'checkbox')) {
                    node.checked = true;
                    node.dispatchEvent(new Event('input', { bubbles: true }));
                    node.dispatchEvent(new Event('change', { bubbles: true }));
                  }
                }

                function showDsAiOverlay(left, top, width, height, label) {
                  var old = document.getElementById('ds-ai-quiz-overlay');
                  if (old) old.remove();
                  var overlay = document.createElement('div');
                  overlay.id = 'ds-ai-quiz-overlay';
                  overlay.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:2147483647;';
                  var ring = document.createElement('div');
                  ring.style.cssText = 'position:fixed;border:3px solid #2563EB;border-radius:12px;background:rgba(37,99,235,0.14);box-shadow:0 0 0 6px rgba(37,99,235,0.22),0 8px 24px rgba(37,99,235,0.35);transition:all 200ms ease;' +
                    'left:' + Math.max(4, left - 5) + 'px;' +
                    'top:' + Math.max(4, top - 5) + 'px;' +
                    'width:' + Math.max(24, width + 10) + 'px;' +
                    'height:' + Math.max(24, height + 10) + 'px;';
                  var badge = document.createElement('div');
                  badge.textContent = label || 'AI 제어';
                  badge.style.cssText = 'position:fixed;background:#1D4ED8;color:#FFFFFF;font-family:sans-serif;font-size:12px;font-weight:700;padding:4px 10px;border-radius:999px;box-shadow:0 4px 12px rgba(0,0,0,0.28);white-space:nowrap;' +
                    'left:' + Math.max(8, Math.min(window.innerWidth - 170, left)) + 'px;' +
                    'top:' + Math.max(8, top - 32) + 'px;';
                  var cursor = document.createElement('div');
                  cursor.innerHTML = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none"><path d="M5 3L19 11L12 13L9 20L5 3Z" fill="#2563EB" stroke="#FFFFFF" stroke-width="2"/></svg>';
                  cursor.style.cssText = 'position:fixed;filter:drop-shadow(0 3px 6px rgba(0,0,0,0.35));' +
                    'left:' + Math.max(4, left + width * 0.5) + 'px;' +
                    'top:' + Math.max(4, top + height * 0.5) + 'px;';
                  overlay.appendChild(ring);
                  overlay.appendChild(badge);
                  overlay.appendChild(cursor);
                  document.body.appendChild(overlay);
                  setTimeout(function() {
                    var o = document.getElementById('ds-ai-quiz-overlay');
                    if (o) o.remove();
                  }, 4500);
                }
              } catch (e) {
                return JSON.stringify({ ok: false, reason: String(e) });
              }
            })();
        """.trimIndent()
    }

    /**
     * Executes a visual + real pointer/mouse click at normalized 0..1000 viewport coordinates.
     * Used when a math game / canvas / SVG target has no simple DOM ID in items.
     */
    fun executeCoordClickScript(
        normX: Int,
        normY: Int,
        doClick: Boolean,
        badgeLabel: String,
    ): String {
        val safeX = normX.coerceIn(0, 1000)
        val safeY = normY.coerceIn(0, 1000)
        val safeBadge = JSONObject.quote(badgeLabel)
        return """
            (function() {
              try {
                var vw = Math.max(1, window.innerWidth || document.documentElement.clientWidth || 1);
                var vh = Math.max(1, window.innerHeight || document.documentElement.clientHeight || 1);
                var px = Math.round(($safeX / 1000) * vw);
                var py = Math.round(($safeY / 1000) * vh);
                var old = document.getElementById('ds-ai-quiz-overlay');
                if (old) old.remove();

                var el = document.elementFromPoint(px, py);

                var overlay = document.createElement('div');
                overlay.id = 'ds-ai-quiz-overlay';
                overlay.style.cssText = 'position:fixed;inset:0;pointer-events:none;z-index:2147483647;';
                var ring = document.createElement('div');
                ring.style.cssText = 'position:fixed;border:3px solid #16A34A;border-radius:999px;background:rgba(22,163,74,0.18);box-shadow:0 0 0 6px rgba(22,163,74,0.22);' +
                  'left:' + Math.max(2, px - 22) + 'px;top:' + Math.max(2, py - 22) + 'px;width:44px;height:44px;';
                var badge = document.createElement('div');
                badge.textContent = $safeBadge || 'AI 좌표 터치';
                badge.style.cssText = 'position:fixed;background:#15803D;color:#FFFFFF;font-family:sans-serif;font-size:12px;font-weight:700;padding:4px 10px;border-radius:999px;box-shadow:0 4px 12px rgba(0,0,0,0.28);white-space:nowrap;' +
                  'left:' + Math.max(8, Math.min(vw - 170, px - 40)) + 'px;top:' + Math.max(8, py - 50) + 'px;';
                var cursor = document.createElement('div');
                cursor.innerHTML = '<svg width="24" height="24" viewBox="0 0 24 24" fill="none"><path d="M5 3L19 11L12 13L9 20L5 3Z" fill="#16A34A" stroke="#FFFFFF" stroke-width="2"/></svg>';
                cursor.style.cssText = 'position:fixed;left:' + px + 'px;top:' + py + 'px;filter:drop-shadow(0 3px 6px rgba(0,0,0,0.35));';
                overlay.appendChild(ring);
                overlay.appendChild(badge);
                overlay.appendChild(cursor);
                document.body.appendChild(overlay);
                setTimeout(function() {
                  var o = document.getElementById('ds-ai-quiz-overlay');
                  if (o) o.remove();
                }, 4500);

                if ($doClick && el) {
                  try { el.focus && el.focus(); } catch (_) {}
                  try {
                    if (typeof PointerEvent !== 'undefined') {
                      el.dispatchEvent(new PointerEvent('pointerdown', { bubbles: true, cancelable: true, clientX: px, clientY: py, pointerType: 'touch' }));
                      el.dispatchEvent(new PointerEvent('pointerup', { bubbles: true, cancelable: true, clientX: px, clientY: py, pointerType: 'touch' }));
                    }
                  } catch (_) {}
                  ['mousedown', 'mouseup'].forEach(function(evt) {
                    try { el.dispatchEvent(new MouseEvent(evt, { bubbles: true, cancelable: true, view: window, clientX: px, clientY: py })); } catch (_) {}
                  });
                  try {
                    if (typeof el.click === 'function') el.click();
                    else el.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true, view: window, clientX: px, clientY: py }));
                  } catch (_) {}
                }
                return JSON.stringify({ ok: !!el, action: 'click_xy', x: px, y: py });
              } catch (e) {
                return JSON.stringify({ ok: false, reason: String(e) });
              }
            })();
        """.trimIndent()
    }

    fun clearQuizOverlayScript(): String = """
        (function() {
          var o = document.getElementById('ds-ai-quiz-overlay');
          if (o) o.remove();
          document.querySelectorAll('[data-ds-quiz-id]').forEach(function(el) {
            el.removeAttribute('data-ds-quiz-id');
          });
        })();
    """.trimIndent()
}
