package com.example.core.mcp

import org.json.JSONObject

/**
 * Safe JavaScript snippets injected into the in-app Android WebView for MCP browser tools.
 * Assigns stable `data-aiagent-id` attributes during `browser_read_page` and strictly omits
 * password input values.
 */
object BrowserJsHelpers {

    fun buildReadPageScript(maxChars: Int): String = """
        (function() {
          try {
            var counter = 0;
            function tag(el) {
              var id = el.getAttribute('data-aiagent-id');
              if (!id) {
                counter++;
                id = 'el_' + counter;
                el.setAttribute('data-aiagent-id', id);
              }
              return id;
            }
            var rawText = (document.body ? document.body.innerText : '') || '';
            var truncated = rawText.length > $maxChars;
            var text = truncated ? rawText.slice(0, $maxChars) : rawText;

            var links = Array.from(document.querySelectorAll('a[href]')).slice(0, 60).map(function(a) {
              return { id: tag(a), text: (a.innerText || a.getAttribute('aria-label') || '').trim().slice(0, 80), href: a.href };
            });

            var inputs = Array.from(document.querySelectorAll('input, textarea, select')).slice(0, 60).map(function(el) {
              var type = (el.getAttribute('type') || el.tagName.toLowerCase()).toLowerCase();
              var item = {
                id: tag(el),
                type: type,
                name: el.getAttribute('name') || '',
                placeholder: el.getAttribute('placeholder') || ''
              };
              if (type !== 'password') {
                item.value = (el.value || '').toString().slice(0, 80);
              }
              return item;
            });

            var buttons = Array.from(document.querySelectorAll('button, input[type="submit"], input[type="button"], [role="button"]')).slice(0, 50).map(function(b) {
              return { id: tag(b), text: (b.innerText || b.value || b.getAttribute('aria-label') || '').trim().slice(0, 60) };
            });

            var forms = Array.from(document.querySelectorAll('form')).slice(0, 20).map(function(f, i) {
              return { index: i, id: tag(f), action: f.getAttribute('action') || '', method: (f.getAttribute('method') || 'get').toUpperCase() };
            });

            return JSON.stringify({
              url: location.href,
              title: document.title || '',
              truncated: truncated,
              totalChars: rawText.length,
              text: text,
              links: links,
              inputs: inputs,
              buttons: buttons,
              forms: forms
            });
          } catch (e) {
            return JSON.stringify({ error: String(e) });
          }
        })();
    """.trimIndent()

    fun buildClickScript(selector: String?, elementId: String?): String {
        val selLiteral = if (elementId != null) {
            JSONObject.quote("[data-aiagent-id=\"${escapeAttr(elementId)}\"]")
        } else {
            JSONObject.quote(selector.orEmpty())
        }
        return """
            (function() {
              try {
                var el = document.querySelector($selLiteral);
                if (!el) return JSON.stringify({ ok: false, error: 'Element not found. Page may have navigated; run browser_read_page again.' });
                el.scrollIntoView({ behavior: 'instant', block: 'center' });
                el.click();
                return JSON.stringify({
                  ok: true,
                  clicked: (el.tagName || '') + ' ' + ((el.innerText || el.value || '').trim().slice(0, 80)),
                  url: location.href,
                  title: document.title || ''
                });
              } catch (e) {
                return JSON.stringify({ ok: false, error: String(e) });
              }
            })();
        """.trimIndent()
    }

    fun buildTypeScript(selector: String?, elementId: String?, text: String, submit: Boolean): String {
        val selLiteral = if (elementId != null) {
            JSONObject.quote("[data-aiagent-id=\"${escapeAttr(elementId)}\"]")
        } else {
            JSONObject.quote(selector.orEmpty())
        }
        val textLiteral = JSONObject.quote(text)
        return """
            (function() {
              try {
                var el = document.querySelector($selLiteral);
                if (!el) return JSON.stringify({ ok: false, error: 'Input element not found. Run browser_read_page again to refresh IDs.' });
                el.scrollIntoView({ behavior: 'instant', block: 'center' });
                el.focus();
                var proto = el.tagName === 'TEXTAREA' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                if (setter && setter.set) setter.set.call(el, $textLiteral);
                else el.value = $textLiteral;
                el.dispatchEvent(new Event('input', { bubbles: true }));
                el.dispatchEvent(new Event('change', { bubbles: true }));
                if ($submit) {
                  if (el.form && typeof el.form.submit === 'function') {
                    el.form.submit();
                  } else {
                    el.dispatchEvent(new KeyboardEvent('keydown', { key: 'Enter', bubbles: true }));
                    el.dispatchEvent(new KeyboardEvent('keyup', { key: 'Enter', bubbles: true }));
                  }
                }
                return JSON.stringify({ ok: true, url: location.href, title: document.title || '' });
              } catch (e) {
                return JSON.stringify({ ok: false, error: String(e) });
              }
            })();
        """.trimIndent()
    }

    fun buildScrollScript(direction: String, amount: Int): String {
        val delta = if (direction == "up") -amount else amount
        return """
            (function() {
              window.scrollBy(0, $delta);
              return JSON.stringify({ scrollY: Math.round(window.scrollY || 0), scrollHeight: Math.round(document.documentElement.scrollHeight || 0) });
            })();
        """.trimIndent()
    }

    fun buildExistsScript(selector: String): String {
        val selLiteral = JSONObject.quote(selector)
        return "(function(){ return document.querySelector($selLiteral) !== null; })();"
    }

    private fun escapeAttr(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")
}
