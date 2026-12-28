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
}
