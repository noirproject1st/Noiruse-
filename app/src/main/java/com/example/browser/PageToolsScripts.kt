package com.example.browser

import org.json.JSONArray
import org.json.JSONObject

enum class ReaderBlockKind {
    HEADING,
    PARAGRAPH,
    QUOTE,
    LIST_ITEM,
}

data class ReaderBlock(
    val kind: ReaderBlockKind,
    val text: String,
)

data class ReaderArticle(
    val title: String,
    val byline: String,
    val siteName: String,
    val url: String,
    val blocks: List<ReaderBlock>,
) {
    val fullSpeechText: String
        get() = buildString {
            if (title.isNotBlank()) {
                append(title.trim())
                append(". ")
            }
            blocks.forEach { block ->
                val clean = block.text.trim()
                if (clean.isNotEmpty()) {
                    append(clean)
                    if (!clean.endsWith(".") && !clean.endsWith("!") && !clean.endsWith("?")) {
                        append(".")
                    }
                    append(" ")
                }
            }
        }.trim()
}

object PageToolsScripts {
    val EXTRACT_READER_JS: String = """
        (function() {
          try {
            var root = document.querySelector('article') || document.querySelector('main') || document.querySelector('[role="main"]') || document.body;
            if (!root) return JSON.stringify({ title: document.title || '', byline: '', siteName: location.hostname || '', url: location.href || '', blocks: [] });
            var blocks = [];
            var seen = {};
            var nodes = root.querySelectorAll('h1, h2, h3, p, blockquote, li');
            for (var i = 0; i < nodes.length && blocks.length < 180; i++) {
              var el = nodes[i];
              var tag = (el.tagName || '').toLowerCase();
              var parent = el.closest('nav, footer, aside, header, script, style, noscript, form, .ad, .ads, .advertisement, .cookie-banner');
              if (parent && parent !== root && tag !== 'h1') continue;
              var text = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
              if (!text) continue;
              if (tag === 'p' && text.length < 28) continue;
              if (tag === 'li' && text.length < 12) continue;
              if (seen[text]) continue;
              seen[text] = true;
              var kind = 'paragraph';
              if (tag === 'h1' || tag === 'h2' || tag === 'h3') kind = 'heading';
              else if (tag === 'blockquote') kind = 'quote';
              else if (tag === 'li') kind = 'list_item';
              blocks.push({ kind: kind, text: text.slice(0, 2000) });
            }
            var bylineEl = document.querySelector('meta[name="author"], [rel="author"], .author, .byline');
            var byline = bylineEl ? (bylineEl.content || bylineEl.innerText || '').replace(/\s+/g, ' ').trim().slice(0, 120) : '';
            var siteEl = document.querySelector('meta[property="og:site_name"]');
            var siteName = siteEl && siteEl.content ? siteEl.content.trim() : (location.hostname || '').replace(/^www\./, '');
            var h1 = root.querySelector('h1');
            var title = (h1 && h1.innerText ? h1.innerText : document.title || '').replace(/\s+/g, ' ').trim();
            return JSON.stringify({ title: title, byline: byline, siteName: siteName, url: location.href || '', blocks: blocks });
          } catch (e) {
            return JSON.stringify({ title: document.title || '', byline: '', siteName: '', url: location.href || '', blocks: [] });
          }
        })();
    """.trimIndent()

    fun parseReaderResult(rawEvaluateResult: String?): ReaderArticle? {
        if (rawEvaluateResult.isNullOrBlank() || rawEvaluateResult == "null") return null
        return runCatching {
            val unwrapped = if (rawEvaluateResult.startsWith("\"") && rawEvaluateResult.endsWith("\"")) {
                // WebView.evaluateJavascript returns a JSON-encoded string literal.
                JSONArray("[$rawEvaluateResult]").getString(0)
            } else {
                rawEvaluateResult
            }
            val obj = JSONObject(unwrapped)
            val blocksJson = obj.optJSONArray("blocks") ?: JSONArray()
            val blocks = buildList {
                for (i in 0 until blocksJson.length()) {
                    val item = blocksJson.optJSONObject(i) ?: continue
                    val text = item.optString("text").trim()
                    if (text.isEmpty()) continue
                    val kind = when (item.optString("kind").lowercase()) {
                        "heading" -> ReaderBlockKind.HEADING
                        "quote" -> ReaderBlockKind.QUOTE
                        "list_item" -> ReaderBlockKind.LIST_ITEM
                        else -> ReaderBlockKind.PARAGRAPH
                    }
                    add(ReaderBlock(kind = kind, text = text))
                }
            }
            if (blocks.isEmpty()) return null
            ReaderArticle(
                title = obj.optString("title").trim(),
                byline = obj.optString("byline").trim(),
                siteName = obj.optString("siteName").trim(),
                url = obj.optString("url").trim(),
                blocks = blocks,
            )
        }.getOrNull()
    }

    /**
     * Generates a safe, non-submitting credential fill script using strict JSON string escaping.
     */
    fun buildAutofillJs(username: String, password: String): String {
        val safeUser = JSONObject.quote(username)
        val safePass = JSONObject.quote(password)
        return """
            (function() {
              try {
                function setNativeValue(el, value) {
                  var setter = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
                  if (setter && setter.set) { setter.set.call(el, value); } else { el.value = value; }
                  el.dispatchEvent(new Event('input', { bubbles: true }));
                  el.dispatchEvent(new Event('change', { bubbles: true }));
                }
                var passInput = document.querySelector('input[type="password"]:not([disabled])');
                var userInput = document.querySelector('input[type="email"]:not([disabled]), input[name*="user" i]:not([disabled]), input[name*="email" i]:not([disabled]), input[autocomplete="username"]:not([disabled]), input[type="text"]:not([disabled])');
                var filled = false;
                if (userInput) { setNativeValue(userInput, $safeUser); filled = true; }
                if (passInput) { setNativeValue(passInput, $safePass); filled = true; }
                return filled;
              } catch (e) {
                return false;
              }
            })();
        """.trimIndent()
    }

    @Volatile
    private var cachedReadabilityJs: String? = null

    fun loadReadabilityJs(context: android.content.Context): String {
        cachedReadabilityJs?.let { return it }
        val loaded = runCatching {
            context.assets.open("readability.js").bufferedReader().use { it.readText() }
        }.getOrNull()
        val result = if (!loaded.isNullOrBlank()) loaded else EXTRACT_READER_JS
        cachedReadabilityJs = result
        return result
    }

    data class SampledPageColors(
        val topArgb: Int? = null,
        val bottomArgb: Int? = null,
    )

    /**
     * Samples both the top (status bar area) and bottom (behind bottom toolbar) webpage colors
     * so dark/light sites like AI Studio, YouTube, or Facebook blend seamlessly edge-to-edge.
     */
    val SAMPLE_PAGE_COLORS_JS: String = """
        (function() {
          try {
            function isOpaque(c) {
              if (!c || c === 'transparent' || c === 'rgba(0, 0, 0, 0)') return false;
              var m = c.match(/rgba\(\s*\d+\s*,\s*\d+\s*,\s*\d+\s*,\s*([0-9.]+)\s*\)/i);
              if (m && parseFloat(m[1]) < 0.35) return false;
              return true;
            }
            function sampleAt(x, y) {
              var el = document.elementFromPoint(x, y);
              var guard = 0;
              while (el && guard < 12) {
                var c = getComputedStyle(el).backgroundColor || '';
                if (isOpaque(c)) return c;
                el = el.parentElement;
                guard++;
              }
              return '';
            }
            function effectiveBg(el) {
              if (!el) return '';
              var c = getComputedStyle(el).backgroundColor || '';
              return isOpaque(c) ? c : '';
            }
            var w = Math.max(window.innerWidth || 0, 1);
            var h = Math.max(window.innerHeight || 0, 1);
            var meta = document.querySelector('meta[name="theme-color"]');
            var metaColor = (meta && meta.content && meta.content.trim()) ? meta.content.trim() : '';
            var bodyBg = effectiveBg(document.body) || effectiveBg(document.documentElement) || '';
            var topColor = sampleAt(Math.floor(w * 0.5), 6) || metaColor || bodyBg;
            var bottomColor = sampleAt(Math.floor(w * 0.5), Math.max(h - 8, 6)) || bodyBg || metaColor;
            return JSON.stringify({ top: topColor || '', bottom: bottomColor || '' });
          } catch (e) {
            return JSON.stringify({ top: '', bottom: '' });
          }
        })();
    """.trimIndent()

    val SAMPLE_PAGE_COLOR_JS: String = SAMPLE_PAGE_COLORS_JS

    fun parseSampledPageColors(rawEvaluateResult: String?): SampledPageColors {
        if (rawEvaluateResult.isNullOrBlank() || rawEvaluateResult == "null") return SampledPageColors()
        val unwrapped = runCatching {
            if (rawEvaluateResult.startsWith("\"") && rawEvaluateResult.endsWith("\"")) {
                JSONArray("[$rawEvaluateResult]").getString(0)
            } else {
                rawEvaluateResult
            }
        }.getOrNull()?.trim().orEmpty()
        if (unwrapped.isBlank()) return SampledPageColors()
        return runCatching {
            if (unwrapped.startsWith("{")) {
                val obj = JSONObject(unwrapped)
                val top = parseSampledColorArgb(obj.optString("top"))
                val bottom = parseSampledColorArgb(obj.optString("bottom")) ?: top
                SampledPageColors(topArgb = top ?: bottom, bottomArgb = bottom)
            } else {
                val single = parseSampledColorArgb(unwrapped)
                SampledPageColors(topArgb = single, bottomArgb = single)
            }
        }.getOrDefault(SampledPageColors())
    }

    fun parseSampledColorArgb(rawEvaluateResult: String?): Int? {
        if (rawEvaluateResult.isNullOrBlank() || rawEvaluateResult == "null") return null
        val unwrapped = runCatching {
            if (rawEvaluateResult.startsWith("\"") && rawEvaluateResult.endsWith("\"")) {
                JSONArray("[$rawEvaluateResult]").getString(0)
            } else {
                rawEvaluateResult
            }
        }.getOrNull()?.trim().orEmpty()
        if (unwrapped.isBlank()) return null

        // Hex formats: #rgb, #rrggbb
        if (unwrapped.startsWith("#")) {
            val hex = unwrapped.removePrefix("#")
            return when (hex.length) {
                3 -> {
                    val expanded = "${hex[0]}${hex[0]}${hex[1]}${hex[1]}${hex[2]}${hex[2]}"
                    expanded.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
                }
                6 -> hex.toLongOrNull(16)?.let { (0xFF000000L or it).toInt() }
                else -> null
            }
        }
        // rgb(r, g, b) or rgba(r, g, b, a)
        val match = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)(?:\s*,\s*([0-9.]+))?\s*\)""")
            .find(unwrapped) ?: return null
        val r = match.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val g = match.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val b = match.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
        val aStr = match.groupValues.getOrNull(4).orEmpty()
        val alpha = if (aStr.isNotEmpty()) aStr.toFloatOrNull() ?: 1f else 1f
        if (alpha < 0.2f) return null
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    /**
     * Injects a CSS stylesheet hiding all user-selected distracting elements for the current host.
     */
    fun buildApplyHiddenSelectorsJs(selectors: List<String>): String {
        val cleaned = selectors
            .map { it.trim() }
            .filter { it.isNotEmpty() && it.length <= 240 && !it.contains("}") && !it.contains("{") }
        val css = if (cleaned.isEmpty()) "" else cleaned.joinToString(", ") + " { display: none !important; }"
        val quotedCss = JSONObject.quote(css)
        return """
            (function() {
              try {
                var id = '__noir_hidden_style__';
                var existing = document.getElementById(id);
                var css = $quotedCss;
                if (!css) {
                  if (existing && existing.parentNode) existing.parentNode.removeChild(existing);
                  return true;
                }
                if (!existing) {
                  existing = document.createElement('style');
                  existing.id = id;
                  (document.head || document.documentElement).appendChild(existing);
                }
                existing.textContent = css;
                return true;
              } catch (e) {
                return false;
              }
            })();
        """.trimIndent()
    }

    /**
     * Enables or disables interactive "Hide Distracting Items" tap-to-hide element picker.
     * Calls `window.NoirBrowserBridge.onElementHidden(selector)` when the user taps an element.
     */
    fun buildHidePickerJs(enabled: Boolean): String {
        if (!enabled) {
            return """
                (function() {
                  if (window.__noirHidePickerCleanup) {
                    window.__noirHidePickerCleanup();
                    window.__noirHidePickerCleanup = null;
                  }
                })();
            """.trimIndent()
        }
        return """
            (function() {
              if (window.__noirHidePickerCleanup) window.__noirHidePickerCleanup();
              function buildSelector(el) {
                if (!el || el === document.body || el === document.documentElement) return '';
                if (el.id && /^[a-zA-Z][\w\-:.]*$/.test(el.id)) return '#' + el.id;
                var parts = [];
                var cur = el;
                var depth = 0;
                while (cur && cur !== document.body && cur !== document.documentElement && depth < 5) {
                  var tag = (cur.tagName || '').toLowerCase();
                  if (!tag) break;
                  if (cur.id && /^[a-zA-Z][\w\-:.]*$/.test(cur.id)) {
                    parts.unshift('#' + cur.id);
                    break;
                  }
                  var cls = (typeof cur.className === 'string') ? cur.className.trim().split(/\s+/).filter(function(c) {
                    return c && /^[a-zA-Z][\w\-]*$/.test(c) && c.length < 36;
                  }).slice(0, 2) : [];
                  var seg = tag + (cls.length ? '.' + cls.join('.') : '');
                  var parent = cur.parentElement;
                  if (parent) {
                    var siblings = Array.prototype.filter.call(parent.children, function(s) { return s.tagName === cur.tagName; });
                    if (siblings.length > 1) {
                      seg += ':nth-of-type(' + (siblings.indexOf(cur) + 1) + ')';
                    }
                  }
                  parts.unshift(seg);
                  cur = parent;
                  depth++;
                }
                return parts.join(' > ');
              }
              function onClick(e) {
                e.preventDefault();
                e.stopPropagation();
                var target = e.target;
                if (!target || target === document.body || target === document.documentElement) return;
                var sel = buildSelector(target);
                if (!sel) return;
                target.style.setProperty('display', 'none', 'important');
                if (window.NoirBrowserBridge && window.NoirBrowserBridge.onElementHidden) {
                  window.NoirBrowserBridge.onElementHidden(sel);
                }
              }
              document.addEventListener('click', onClick, true);
              window.__noirHidePickerCleanup = function() {
                document.removeEventListener('click', onClick, true);
              };
            })();
        """.trimIndent()
    }

    /**
     * Adjusts viewport meta tag alongside User-Agent for genuine Desktop Website rendering.
     * Tracks overrides with data-noiruse-desktop so switching back to mobile resets cleanly.
     */
    fun buildDesktopViewportJs(desktop: Boolean): String {
        val content = if (desktop) {
            "width=1280, initial-scale=0.35, user-scalable=yes"
        } else {
            "width=device-width, initial-scale=1.0, maximum-scale=5.0, user-scalable=yes"
        }
        val quoted = JSONObject.quote(content)
        return """
            (function() {
              try {
                var vp = document.querySelector('meta[name="viewport"]');
                if (!vp) {
                  if (!${if (desktop) "true" else "false"}) return;
                  vp = document.createElement('meta');
                  vp.name = 'viewport';
                  (document.head || document.documentElement).appendChild(vp);
                }
                if (${if (desktop) "true" else "false"}) {
                  if (!vp.hasAttribute('data-noiruse-orig')) {
                    vp.setAttribute('data-noiruse-orig', vp.content || '');
                  }
                  vp.setAttribute('data-noiruse-desktop', '1');
                  vp.content = $quoted;
                } else {
                  var orig = vp.getAttribute('data-noiruse-orig');
                  vp.removeAttribute('data-noiruse-desktop');
                  vp.removeAttribute('data-noiruse-orig');
                  vp.content = (orig && orig.trim()) ? orig : $quoted;
                }
              } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Ensures focused inputs and nearby submit/Next buttons (such as Google Sign-In)
     * remain visible above the soft keyboard once IME resizing finishes.
     */
    val FOCUS_SCROLL_HELPER_JS: String = """
        (function() {
          if (window.__noirFocusScrollInstalled) return;
          window.__noirFocusScrollInstalled = true;
          document.addEventListener('focusin', function(e) {
            var el = e.target;
            if (!el || !el.tagName) return;
            var tag = el.tagName.toLowerCase();
            if (tag !== 'input' && tag !== 'textarea' && tag !== 'select' && !el.isContentEditable) return;
            setTimeout(function() {
              try {
                el.scrollIntoView({ behavior: 'smooth', block: 'center', inline: 'nearest' });
              } catch (err) {
                try { el.scrollIntoView(true); } catch (e2) {}
              }
            }, 320);
          }, true);
        })();
    """.trimIndent()
}
