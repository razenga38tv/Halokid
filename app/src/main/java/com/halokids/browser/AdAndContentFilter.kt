package com.halokids.browser

import android.net.Uri
import org.json.JSONArray

object AdAndContentFilter {

    private val AD_DOMAINS = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adnxs.com",
        "adsrvr.org",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.com",
        "adsterra.com",
        "monetag.com",
        "hilltopads.net",
        "clickadu.com",
        "mgid.com",
        "revcontent.com",
        "scorecardresearch.com",
        "hotjar.com"
    )

    fun isAdUrl(url: String): Boolean {
        val host = Uri.parse(url).host?.lowercase() ?: return false
        return AD_DOMAINS.any { domain -> host == domain || host.endsWith(".$domain") }
    }

    fun isUrlAllowedByWhitelist(url: String, shortcuts: List<ShortcutItem>): Boolean {
        val targetHost = Uri.parse(url).host?.lowercase()?.removePrefix("www.") ?: return false
        return shortcuts.any { sc ->
            val allowedHost = Uri.parse(sc.url).host?.lowercase()?.removePrefix("www.") ?: ""
            allowedHost.isNotEmpty() && (targetHost == allowedHost || targetHost.endsWith(".$allowedHost"))
        }
    }

    fun buildInjectionScript(config: HaloConfig): String {
        if (!config.protectionEnabled) return ""
        val kwArray = JSONArray()
        config.keywords.forEach { kwArray.put(it.lowercase()) }
        val blurMode = config.blurInsteadOfHide
        val blockPopups = config.blockPopups
        val blockAds = config.blockAds

        return """
            (function() {
                if (window.__haloKidsInjected) return;
                window.__haloKidsInjected = true;

                const keywords = $kwArray;
                const blurMode = $blurMode;
                const blockPopups = $blockPopups;
                const blockAds = $blockAds;

                if (blockPopups) {
                    window.open = function() {
                        console.log('[HaloKids] Pop-up bloquée');
                        return null;
                    };
                }

                function hideAdElements() {
                    if (!blockAds) return;
                    const adSelectors = [
                        'iframe[src*="ads"]',
                        'iframe[src*="doubleclick"]',
                        'div[id*="ad-"]',
                        'div[class*="ad-banner"]',
                        'div[class*="popup"]',
                        'div[id*="popup"]',
                        'ins.adsbygoogle'
                    ];
                    adSelectors.forEach(sel => {
                        document.querySelectorAll(sel).forEach(el => {
                            el.style.setProperty('display', 'none', 'important');
                        });
                    });
                }

                function filterAgeContent() {
                    if (!keywords || keywords.length === 0) return;

                    const pageTitle = (document.title || '').toLowerCase();
                    const pageUrl = (window.location.href || '').toLowerCase();

                    for (let i = 0; i < keywords.length; i++) {
                        const kw = keywords[i];
                        if (kw && (pageTitle.includes(kw) || pageUrl.includes(kw))) {
                            if (window.HaloBridge && window.HaloBridge.onPageBlocked) {
                                window.HaloBridge.onPageBlocked(kw);
                            }
                            return;
                        }
                    }

                    const cards = document.querySelectorAll('a, article, div[class*="card"], div[class*="item"], div[class*="movie"], div[class*="anime"], li');
                    cards.forEach(el => {
                        if (el.dataset.haloChecked === '1') return;
                        const text = (el.innerText || '').toLowerCase();
                        const aria = (el.getAttribute('title') || el.getAttribute('aria-label') || '').toLowerCase();
                        const combined = text + ' ' + aria;

                        if (combined.trim().length > 0 && combined.length < 400) {
                            for (let i = 0; i < keywords.length; i++) {
                                const kw = keywords[i];
                                if (kw && combined.includes(kw)) {
                                    el.dataset.haloChecked = '1';
                                    if (blurMode) {
                                        el.style.setProperty('filter', 'blur(14px)', 'important');
                                        el.style.setProperty('pointer-events', 'none', 'important');
                                        el.style.setProperty('opacity', '0.45', 'important');
                                    } else {
                                        el.style.setProperty('display', 'none', 'important');
                                    }
                                    break;
                                }
                            }
                        }
                    });
                }

                function runAll() {
                    hideAdElements();
                    filterAgeContent();
                }

                runAll();
                const observer = new MutationObserver(() => runAll());
                if (document.body) {
                    observer.observe(document.body, { childList: true, subtree: true });
                }
            })();
        """.trimIndent()
    }
}
