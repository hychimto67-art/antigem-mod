package ai.antigem.ui.browser

import android.webkit.WebSettings
import android.webkit.WebView

/**
 * Web development utilities for AntiGem Mod's integrated browser:
 * - Responsive Viewport Switcher (Auto / Mobile 375 / Tablet 768 / Desktop 1280)
 * - CSS Layout Debug Overlay (Pesticide-style outlines + live W x H viewport HUD + overflow highlight)
 * - 1-tap Hard Reload & Clear Cache
 */
enum class ViewportPreset(val label: String, val widthPx: Int?) {
    AUTO("Auto", null),
    MOBILE("Mobile 375", 375),
    TABLET("Tablet 768", 768),
    DESKTOP("Desktop 1280", 1280),
}

object WebDevToolsHelper {

    fun applyViewport(webView: WebView, preset: ViewportPreset) {
        val w = preset.widthPx
        if (w == null) {
            webView.settings.useWideViewPort = true
            webView.settings.loadWithOverviewMode = true
            webView.setInitialScale(0)
            webView.evaluateJavascript(
                """
                (function() {
                    var m = document.querySelector('meta[name="viewport"]');
                    if (m && m.dataset.antigemOrig !== undefined) {
                        m.setAttribute('content', m.dataset.antigemOrig);
                    }
                    document.documentElement.style.removeProperty('max-width');
                    document.documentElement.style.removeProperty('margin');
                    var badge = document.getElementById('__antigem_vp_badge__');
                    if (badge) badge.remove();
                })();
                """.trimIndent(),
                null
            )
            return
        }

        webView.settings.useWideViewPort = true
        webView.settings.loadWithOverviewMode = true
        val viewWidth = webView.width
        if (viewWidth > 0) {
            val scalePct = ((viewWidth.toFloat() / w.toFloat()) * 100f).toInt().coerceIn(25, 300)
            webView.setInitialScale(scalePct)
        }
        webView.evaluateJavascript(
            """
            (function() {
                var targetW = $w;
                var m = document.querySelector('meta[name="viewport"]');
                if (!m) {
                    m = document.createElement('meta');
                    m.name = 'viewport';
                    m.dataset.antigemOrig = 'width=device-width, initial-scale=1';
                    (document.head || document.documentElement).appendChild(m);
                } else if (m.dataset.antigemOrig === undefined) {
                    m.dataset.antigemOrig = m.getAttribute('content') || '';
                }
                m.setAttribute('content', 'width=' + targetW);
                var badge = document.getElementById('__antigem_vp_badge__');
                if (!badge) {
                    badge = document.createElement('div');
                    badge.id = '__antigem_vp_badge__';
                    badge.style.cssText = 'position:fixed;top:8px;right:8px;z-index:2147483647;background:rgba(15,23,42,0.86);color:#38bdf8;font:600 11px/1.2 monospace;padding:4px 8px;border-radius:999px;pointer-events:none;border:1px solid rgba(56,189,248,0.45);';
                    document.documentElement.appendChild(badge);
                }
                badge.textContent = '${preset.label} (' + window.innerWidth + 'x' + window.innerHeight + ')';
            })();
            """.trimIndent(),
            null
        )
    }

    fun setCssDebug(webView: WebView, enabled: Boolean) {
        if (!enabled) {
            webView.evaluateJavascript(
                """
                (function() {
                    var s = document.getElementById('__antigem_css_debug__');
                    if (s) s.remove();
                    var h = document.getElementById('__antigem_css_hud__');
                    if (h) h.remove();
                    if (window.__antigemHudResize) {
                        window.removeEventListener('resize', window.__antigemHudResize);
                        delete window.__antigemHudResize;
                    }
                })();
                """.trimIndent(),
                null
            )
            return
        }

        webView.evaluateJavascript(
            """
            (function() {
                if (!document.getElementById('__antigem_css_debug__')) {
                    var s = document.createElement('style');
                    s.id = '__antigem_css_debug__';
                    s.textContent =
                        '*:not(#__antigem_css_hud__):not(#__antigem_vp_badge__) { outline: 1px solid rgba(255, 0, 90, 0.35) !important; }\n' +
                        'div, section, main, article, header, footer, nav { outline-color: rgba(56, 189, 248, 0.45) !important; }\n' +
                        'img, svg, video, canvas { outline: 1.5px dashed rgba(34, 197, 94, 0.75) !important; }\n' +
                        'a, button, input, select, textarea { outline: 1.5px solid rgba(250, 204, 21, 0.7) !important; }';
                    (document.head || document.documentElement).appendChild(s);
                }
                var hud = document.getElementById('__antigem_css_hud__');
                if (!hud) {
                    hud = document.createElement('div');
                    hud.id = '__antigem_css_hud__';
                    hud.style.cssText = 'position:fixed;bottom:10px;left:10px;z-index:2147483647;background:rgba(15,23,42,0.88);color:#f8fafc;font:600 11px/1.3 monospace;padding:5px 9px;border-radius:8px;pointer-events:none;border:1px solid rgba(244,63,94,0.65);box-shadow:0 2px 8px rgba(0,0,0,0.3);';
                    document.documentElement.appendChild(hud);
                }
                var updateHud = function() {
                    var overflow = document.documentElement.scrollWidth > window.innerWidth;
                    hud.textContent = 'CSS Debug • ' + window.innerWidth + '×' + window.innerHeight + 'px' + (overflow ? ' • OVERFLOW!' : '');
                    hud.style.borderColor = overflow ? '#ef4444' : 'rgba(56,189,248,0.65)';
                };
                updateHud();
                if (!window.__antigemHudResize) {
                    window.__antigemHudResize = updateHud;
                    window.addEventListener('resize', updateHud);
                }
            })();
            """.trimIndent(),
            null
        )
    }

    fun hardReload(webView: WebView) {
        val prevMode = webView.settings.cacheMode
        webView.clearCache(true)
        webView.settings.cacheMode = WebSettings.LOAD_NO_CACHE
        val url = webView.url
        if (!url.isNullOrBlank()) {
            webView.loadUrl(url, mapOf("Cache-Control" to "no-cache", "Pragma" to "no-cache"))
        } else {
            webView.reload()
        }
        webView.postDelayed({
            runCatching { webView.settings.cacheMode = prevMode }
        }, 1500L)
    }
}
