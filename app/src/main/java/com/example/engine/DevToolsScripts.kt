package com.example.engine

import org.json.JSONObject

object DevToolsScripts {

    /**
     * Installs runtime hooks for console, error handling, fetch, XHR, and popup guarding.
     * Safe to invoke multiple times per page load (idempotent via window.__devshieldHooked).
     */
    fun bootstrapScript(): String = """
        (function() {
          if (window.__devshieldHooked) return;
          window.__devshieldHooked = true;

          function safeStr(arg) {
            try {
              if (arg === undefined) return 'undefined';
              if (arg === null) return 'null';
              if (arg instanceof Error) return arg.name + ': ' + arg.message;
              if (typeof arg === 'object') return JSON.stringify(arg, null, 0).slice(0, 1200);
              return String(arg);
            } catch (e) {
              return '[Unserializable]';
            }
          }

          function sendConsole(level, args, src, line) {
            try {
              if (window.DevShieldBridge && window.DevShieldBridge.postConsole) {
                var msg = Array.prototype.slice.call(args).map(safeStr).join(' ');
                window.DevShieldBridge.postConsole(level, msg, src || location.pathname, line || 0);
              }
            } catch (e) {}
          }

          ['log', 'info', 'warn', 'error', 'debug'].forEach(function(lvl) {
            var orig = console[lvl] ? console[lvl].bind(console) : function() {};
            console[lvl] = function() {
              sendConsole(lvl, arguments, '', 0);
              return orig.apply(console, arguments);
            };
          });

          window.addEventListener('error', function(e) {
            sendConsole('error', [e.message || 'Uncaught Error'], e.filename || '', e.lineno || 0);
          });

          window.addEventListener('unhandledrejection', function(e) {
            sendConsole('error', ['Unhandled Promise Rejection: ' + safeStr(e.reason)], location.pathname, 0);
          });

          // Guard window.open popups
          var origOpen = window.open;
          window.open = function(url, target, features) {
            try {
              if (window.DevShieldBridge && window.DevShieldBridge.postPopupBlocked) {
                window.DevShieldBridge.postPopupBlocked(url ? String(url) : 'popup');
              }
            } catch (e) {}
            sendConsole('warn', ['[DevShield] Blocked popup: ' + (url || 'about:blank')], 'adblock', 0);
            return null;
          };

          // Proxy fetch
          if (window.fetch) {
            var origFetch = window.fetch.bind(window);
            window.fetch = function(input, init) {
              var url = (typeof input === 'string') ? input : (input && input.url ? input.url : '');
              var method = (init && init.method) ? init.method.toUpperCase() : 'GET';
              var payload = (init && init.body) ? safeStr(init.body).slice(0, 600) : '';
              var start = performance.now();
              return origFetch(input, init).then(function(res) {
                var dur = Math.round(performance.now() - start);
                var clone = null;
                try { clone = res.clone(); } catch (e) {}
                var emit = function(preview) {
                  try {
                    window.DevShieldBridge && window.DevShieldBridge.postNetwork(JSON.stringify({
                      url: res.url || url,
                      method: method,
                      type: 'XHR',
                      status: res.status,
                      statusText: res.statusText || 'OK',
                      durationMs: dur,
                      sizeBytes: parseInt(res.headers.get('content-length') || '-1', 10) || (preview ? preview.length : -1),
                      payload: payload,
                      responsePreview: preview || ''
                    }));
                  } catch (e) {}
                };
                if (clone && (res.headers.get('content-type') || '').match(/json|text|xml/i)) {
                  clone.text().then(function(t) { emit(t.slice(0, 800)); }).catch(function() { emit(''); });
                } else {
                  emit('');
                }
                return res;
              }).catch(function(err) {
                var dur = Math.round(performance.now() - start);
                try {
                  window.DevShieldBridge && window.DevShieldBridge.postNetwork(JSON.stringify({
                    url: url,
                    method: method,
                    type: 'XHR',
                    status: 0,
                    statusText: 'Failed',
                    durationMs: dur,
                    sizeBytes: 0,
                    payload: payload,
                    responsePreview: String(err)
                  }));
                } catch (e) {}
                throw err;
              });
            };
          }

          // Proxy XMLHttpRequest
          var origOpenXhr = XMLHttpRequest.prototype.open;
          var origSendXhr = XMLHttpRequest.prototype.send;
          XMLHttpRequest.prototype.open = function(method, url) {
            this.__dsMeta = { method: (method || 'GET').toUpperCase(), url: String(url || '') };
            return origOpenXhr.apply(this, arguments);
          };
          XMLHttpRequest.prototype.send = function(body) {
            var self = this;
            var meta = self.__dsMeta || { method: 'GET', url: '' };
            var start = performance.now();
            self.addEventListener('loadend', function() {
              try {
                var dur = Math.round(performance.now() - start);
                var resp = '';
                try {
                  if (!self.responseType || self.responseType === 'text') {
                    resp = (self.responseText || '').slice(0, 800);
                  }
                } catch (e) {}
                window.DevShieldBridge && window.DevShieldBridge.postNetwork(JSON.stringify({
                  url: meta.url,
                  method: meta.method,
                  type: 'XHR',
                  status: self.status,
                  statusText: self.statusText || (self.status === 0 ? 'Blocked/Error' : 'OK'),
                  durationMs: dur,
                  sizeBytes: resp ? resp.length : -1,
                  payload: body ? safeStr(body).slice(0, 600) : '',
                  responsePreview: resp
                }));
              } catch (e) {}
            });
            return origSendXhr.apply(this, arguments);
          };

          // Build unique CSS selector helper for Elements & Picker
          window.__devshieldGetSelector = function(el) {
            if (!el || el.nodeType !== 1) return '';
            if (el.id) return '#' + el.id;
            var parts = [];
            var cur = el;
            while (cur && cur.nodeType === 1 && parts.length < 5) {
              var tag = cur.tagName.toLowerCase();
              if (cur.id) {
                parts.unshift('#' + cur.id);
                break;
              }
              var cls = (cur.className && typeof cur.className === 'string')
                ? cur.className.trim().split(/\s+/).filter(Boolean).slice(0, 2).join('.')
                : '';
              var seg = tag + (cls ? '.' + cls : '');
              var parent = cur.parentElement;
              if (parent && !cls) {
                var siblings = Array.prototype.filter.call(parent.children, function(c) { return c.tagName === cur.tagName; });
                if (siblings.length > 1) {
                  seg += ':nth-of-type(' + (siblings.indexOf(cur) + 1) + ')';
                }
              }
              parts.unshift(seg);
              cur = parent;
            }
            return parts.join(' > ');
          };
        })();
    """.trimIndent()

    fun injectCosmeticCssScript(css: String, selectors: List<String>): String {
        val cssQuoted = JSONObject.quote(css)
        val countSelector = JSONObject.quote(selectors.joinToString(","))
        return """
            (function() {
              try {
                var styleId = '__devshield_cosmetic_style';
                var el = document.getElementById(styleId);
                if (!el) {
                  el = document.createElement('style');
                  el.id = styleId;
                  (document.head || document.documentElement).appendChild(el);
                }
                el.textContent = $cssQuoted;
                var matched = document.querySelectorAll($countSelector).length;
                if (window.DevShieldBridge && window.DevShieldBridge.postCosmeticHidden) {
                  window.DevShieldBridge.postCosmeticHidden(matched);
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun removeCosmeticCssScript(): String = """
        (function() {
          var el = document.getElementById('__devshield_cosmetic_style');
          if (el) el.remove();
          if (window.DevShieldBridge && window.DevShieldBridge.postCosmeticHidden) {
            window.DevShieldBridge.postCosmeticHidden(0);
          }
        })();
    """.trimIndent()

    /**
     * Hardens page runtime when Tor mode is active by disabling WebRTC peer connections
     * (preventing real IP leaks outside proxy) and navigator.sendBeacon tracking.
     */
    fun torPrivacyHardeningScript(): String = """
        (function() {
          if (window.__devshieldTorHardened) return;
          window.__devshieldTorHardened = true;
          try {
            var blocked = function() {
              throw new DOMException('WebRTC disabled in DevShield Tor Mode', 'SecurityError');
            };
            Object.defineProperty(window, 'RTCPeerConnection', { value: blocked, writable: false, configurable: false });
            Object.defineProperty(window, 'webkitRTCPeerConnection', { value: blocked, writable: false, configurable: false });
            if (navigator.sendBeacon) {
              navigator.sendBeacon = function() { return false; };
            }
            if (navigator.mediaDevices && navigator.mediaDevices.enumerateDevices) {
              navigator.mediaDevices.enumerateDevices = function() { return Promise.resolve([]); };
            }
          } catch (e) {}
        })();
    """.trimIndent()

    fun extractDomTreeScript(): String = """
        (function() {
          try {
            var out = [];
            var maxNodes = 220;
            function walk(node, depth) {
              if (!node || node.nodeType !== 1 || out.length >= maxNodes) return;
              var tag = node.tagName.toLowerCase();
              if (tag === 'style' && node.id === '__devshield_cosmetic_style') return;
              if (node.id === '__devshield_picker_overlay' || node.id === '__devshield_picker_tip') return;
              var attrs = {};
              for (var i = 0; i < node.attributes.length && i < 8; i++) {
                var a = node.attributes[i];
                attrs[a.name] = String(a.value).slice(0, 120);
              }
              var directText = '';
              for (var j = 0; j < node.childNodes.length; j++) {
                var cn = node.childNodes[j];
                if (cn.nodeType === 3) {
                  var t = cn.textContent.trim();
                  if (t) { directText = t.slice(0, 80); break; }
                }
              }
              var selector = window.__devshieldGetSelector ? window.__devshieldGetSelector(node) : tag;
              out.push({
                path: selector,
                tag: tag,
                idAttr: node.id || '',
                classAttr: (node.className && typeof node.className === 'string') ? node.className.trim().slice(0, 100) : '',
                textPreview: directText,
                attrs: attrs,
                depth: depth,
                hasChildren: node.children.length > 0
              });
              for (var k = 0; k < node.children.length; k++) {
                walk(node.children[k], depth + 1);
              }
            }
            walk(document.documentElement, 0);
            window.DevShieldBridge && window.DevShieldBridge.postDomTree(JSON.stringify(out));
          } catch (e) {
            window.DevShieldBridge && window.DevShieldBridge.postDomTree('[]');
          }
        })();
    """.trimIndent()

    fun inspectSelectorScript(selector: String): String {
        val sel = JSONObject.quote(selector)
        return """
            (function() {
              try {
                var el = document.querySelector($sel);
                if (!el) return;
                var cs = window.getComputedStyle(el);
                var rect = el.getBoundingClientRect();
                function px(v) { return Math.round(parseFloat(v) || 0); }
                var inlineMap = {};
                for (var i = 0; i < el.style.length; i++) {
                  var p = el.style[i];
                  inlineMap[p] = el.style.getPropertyValue(p);
                }
                var attrMap = {};
                for (var j = 0; j < el.attributes.length && j < 20; j++) {
                  var a = el.attributes[j];
                  attrMap[a.name] = String(a.value).slice(0, 200);
                }
                var computedKeys = [
                  'display', 'position', 'color', 'background-color', 'font-family',
                  'font-size', 'font-weight', 'line-height', 'width', 'height',
                  'margin', 'padding', 'border', 'border-radius', 'z-index', 'opacity', 'overflow'
                ];
                var computedMap = {};
                computedKeys.forEach(function(k) {
                  var val = cs.getPropertyValue(k);
                  if (val) computedMap[k] = val;
                });
                var detail = {
                  selector: $sel,
                  tag: el.tagName.toLowerCase(),
                  outerHtml: (el.outerHTML || '').slice(0, 1500),
                  inlineStyles: inlineMap,
                  computedStyles: computedMap,
                  attributes: attrMap,
                  boxModel: {
                    width: Math.round(rect.width),
                    height: Math.round(rect.height),
                    marginTop: px(cs.marginTop),
                    marginRight: px(cs.marginRight),
                    marginBottom: px(cs.marginBottom),
                    marginLeft: px(cs.marginLeft),
                    borderTop: px(cs.borderTopWidth),
                    borderRight: px(cs.borderRightWidth),
                    borderBottom: px(cs.borderBottomWidth),
                    borderLeft: px(cs.borderLeftWidth),
                    paddingTop: px(cs.paddingTop),
                    paddingRight: px(cs.paddingRight),
                    paddingBottom: px(cs.paddingBottom),
                    paddingLeft: px(cs.paddingLeft)
                  }
                };
                window.DevShieldBridge && window.DevShieldBridge.postElementDetail(JSON.stringify(detail));
                if (window.__devshieldHighlightEl) window.__devshieldHighlightEl(el);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun highlightHelpersScript(): String = """
        (function() {
          if (window.__devshieldHighlightEl) return;
          window.__devshieldHighlightEl = function(el) {
            var old = document.getElementById('__devshield_picker_overlay');
            var oldTip = document.getElementById('__devshield_picker_tip');
            if (!el) {
              if (old) old.remove();
              if (oldTip) oldTip.remove();
              return;
            }
            var r = el.getBoundingClientRect();
            if (!old) {
              old = document.createElement('div');
              old.id = '__devshield_picker_overlay';
              old.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483646;background:rgba(26,115,232,0.22);border:1.5px solid #1A73E8;box-sizing:border-box;transition:all 80ms ease;';
              document.documentElement.appendChild(old);
            }
            old.style.left = r.left + 'px';
            old.style.top = r.top + 'px';
            old.style.width = r.width + 'px';
            old.style.height = r.height + 'px';
            if (!oldTip) {
              oldTip = document.createElement('div');
              oldTip.id = '__devshield_picker_tip';
              oldTip.style.cssText = 'position:fixed;pointer-events:none;z-index:2147483647;background:#202124;color:#8AB4F8;font:11px/1.3 monospace;padding:3px 6px;border-radius:4px;box-shadow:0 2px 6px rgba(0,0,0,0.35);white-space:nowrap;';
              document.documentElement.appendChild(oldTip);
            }
            var tag = el.tagName.toLowerCase();
            var idTxt = el.id ? '#' + el.id : '';
            oldTip.textContent = tag + idTxt + ' | ' + Math.round(r.width) + '×' + Math.round(r.height);
            oldTip.style.left = Math.max(4, Math.min(window.innerWidth - 180, r.left)) + 'px';
            oldTip.style.top = Math.max(4, r.top > 26 ? r.top - 24 : r.bottom + 4) + 'px';
          };
        })();
    """.trimIndent()

    fun setInspectPickerScript(enabled: Boolean): String = """
        ${highlightHelpersScript()}
        (function() {
          window.__devshieldInspectActive = $enabled;
          if (!$enabled) {
            if (window.__devshieldHighlightEl) window.__devshieldHighlightEl(null);
            if (window.__devshieldPickerHandler) {
              document.removeEventListener('click', window.__devshieldPickerHandler, true);
              window.__devshieldPickerHandler = null;
            }
            return;
          }
          if (window.__devshieldPickerHandler) {
            document.removeEventListener('click', window.__devshieldPickerHandler, true);
          }
          window.__devshieldPickerHandler = function(e) {
            if (!window.__devshieldInspectActive) return;
            e.preventDefault();
            e.stopPropagation();
            var target = e.target;
            if (!target || target.id === '__devshield_picker_overlay' || target.id === '__devshield_picker_tip') return;
            window.__devshieldHighlightEl(target);
            var sel = window.__devshieldGetSelector ? window.__devshieldGetSelector(target) : target.tagName.toLowerCase();
            window.DevShieldBridge && window.DevShieldBridge.postElementPicked(sel);
            window.__devshieldInspectActive = false;
            document.removeEventListener('click', window.__devshieldPickerHandler, true);
          };
          document.addEventListener('click', window.__devshieldPickerHandler, true);
        })();
    """.trimIndent()

    fun clearHighlightScript(): String = """
        (function() { if (window.__devshieldHighlightEl) window.__devshieldHighlightEl(null); })();
    """.trimIndent()

    fun applyInlineStyleScript(selector: String, property: String, value: String): String {
        val sel = JSONObject.quote(selector)
        val prop = JSONObject.quote(property)
        val v = JSONObject.quote(value)
        return """
            (function() {
              try {
                var el = document.querySelector($sel);
                if (!el) return;
                el.style.setProperty($prop, $v);
                if (window.__devshieldHighlightEl) window.__devshieldHighlightEl(el);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun hideElementScript(selector: String): String {
        val sel = JSONObject.quote(selector)
        return """
            (function() {
              try {
                var el = document.querySelector($sel);
                if (el) el.style.setProperty('display', 'none', 'important');
                if (window.__devshieldHighlightEl) window.__devshieldHighlightEl(null);
              } catch (e) {}
            })();
        """.trimIndent()
    }

    fun readStorageScript(scope: String): String {
        return when (scope) {
            "LOCAL" -> """
                (function() {
                  var items = [];
                  for (var i = 0; i < localStorage.length; i++) {
                    var k = localStorage.key(i);
                    items.push({ key: k, value: String(localStorage.getItem(k) || '') });
                  }
                  window.DevShieldBridge && window.DevShieldBridge.postStorage('LOCAL', JSON.stringify(items));
                })();
            """.trimIndent()
            "SESSION" -> """
                (function() {
                  var items = [];
                  for (var i = 0; i < sessionStorage.length; i++) {
                    var k = sessionStorage.key(i);
                    items.push({ key: k, value: String(sessionStorage.getItem(k) || '') });
                  }
                  window.DevShieldBridge && window.DevShieldBridge.postStorage('SESSION', JSON.stringify(items));
                })();
            """.trimIndent()
            else -> """
                (function() {
                  var items = [];
                  var raw = document.cookie || '';
                  if (raw.trim()) {
                    raw.split(';').forEach(function(pair) {
                      var idx = pair.indexOf('=');
                      if (idx > 0) {
                        items.push({ key: pair.slice(0, idx).trim(), value: pair.slice(idx + 1).trim() });
                      }
                    });
                  }
                  window.DevShieldBridge && window.DevShieldBridge.postStorage('COOKIES', JSON.stringify(items));
                })();
            """.trimIndent()
        }
    }

    fun setStorageItemScript(scope: String, key: String, value: String): String {
        val k = JSONObject.quote(key)
        val v = JSONObject.quote(value)
        return when (scope) {
            "LOCAL" -> "try { localStorage.setItem($k, $v); } catch(e) {}"
            "SESSION" -> "try { sessionStorage.setItem($k, $v); } catch(e) {}"
            else -> "try { document.cookie = $k + '=' + $v + '; path=/'; } catch(e) {}"
        }
    }

    fun removeStorageItemScript(scope: String, key: String): String {
        val k = JSONObject.quote(key)
        return when (scope) {
            "LOCAL" -> "try { localStorage.removeItem($k); } catch(e) {}"
            "SESSION" -> "try { sessionStorage.removeItem($k); } catch(e) {}"
            else -> "try { document.cookie = $k + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/'; } catch(e) {}"
        }
    }

    fun clearStorageScript(scope: String): String {
        return when (scope) {
            "LOCAL" -> "try { localStorage.clear(); } catch(e) {}"
            "SESSION" -> "try { sessionStorage.clear(); } catch(e) {}"
            else -> """
                try {
                  (document.cookie || '').split(';').forEach(function(c) {
                    var eq = c.indexOf('=');
                    var name = eq > -1 ? c.slice(0, eq).trim() : c.trim();
                    if (name) document.cookie = name + '=; expires=Thu, 01 Jan 1970 00:00:00 GMT; path=/';
                  });
                } catch(e) {}
            """.trimIndent()
        }
    }
}
