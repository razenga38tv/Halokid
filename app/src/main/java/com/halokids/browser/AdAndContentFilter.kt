package com.halokids.browser

import android.net.Uri
import org.json.JSONArray
import java.text.Normalizer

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
        "hotjar.com",
        "bidvertiser.com",
        "ero-advertising.com",
        "plugrush.com",
        "adcash.com",
        "trafficstars.com",
        "realsrv.com",
        "tsyndicate.com"
    )

    fun normalizeCompact(input: String): String {
        val noDiacritics = Normalizer.normalize(input.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return noDiacritics.replace(Regex("[^a-z0-9+]"), "")
    }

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
        val rawKwArray = JSONArray()
        val normKwArray = JSONArray()
        config.keywords.forEach { kw ->
            val low = kw.trim().lowercase()
            if (low.isNotEmpty()) {
                rawKwArray.put(low)
                val compact = normalizeCompact(low)
                if (compact.isNotEmpty()) normKwArray.put(compact)
            }
        }
        val blurMode = config.blurInsteadOfHide
        val blockPopups = config.blockPopups
        val blockAds = config.blockAds

        return """
            (function() {
                if (window.__haloKidsInjected) return;
                window.__haloKidsInjected = true;

                const keywords = $rawKwArray;
                const normKeywords = $normKwArray;
                const blurMode = $blurMode;
                const blockPopups = $blockPopups;
                const blockAds = $blockAds;

                function compactText(str) {
                    if (!str) return '';
                    return str
                        .toLowerCase()
                        .normalize('NFD')
                        .replace(/[\u0300-\u036f]/g, '')
                        .replace(/[^a-z0-9+]/g, '');
                }

                if (blockPopups) {
                    window.open = function() {
                        console.log('[HaloKids] Pop-up bloquée');
                        return null;
                    };
                    window.onbeforeunload = null;
                    window.alert = function() { return true; };
                    window.confirm = function() { return false; };
                    try {
                        const origPushState = history.pushState;
                        history.pushState = function() {
                            return origPushState.apply(this, arguments);
                        };
                    } catch (e) {}
                }

                function hideAdElements() {
                    if (!blockAds) return;
                    const adSelectors = [
                        'iframe[src*="ads"]',
                        'iframe[src*="doubleclick"]',
                        'iframe[src*="pop"]',
                        'div[id*="ad-"]',
                        'div[class*="ad-banner"]',
                        'div[class*="popup"]',
                        'div[id*="popup"]',
                        'div[class*="overlay-ad"]',
                        'ins.adsbygoogle'
                    ];
                    adSelectors.forEach(sel => {
                        document.querySelectorAll(sel).forEach(el => {
                            el.style.setProperty('display', 'none', 'important');
                            el.style.setProperty('pointer-events', 'none', 'important');
                        });
                    });

                    // Neutralise les calques transparents plein écran au-dessus des lecteurs vidéo
                    document.querySelectorAll('div, a, section').forEach(el => {
                        const style = window.getComputedStyle(el);
                        const z = parseInt(style.zIndex || '0', 10);
                        const opacity = parseFloat(style.opacity || '1');
                        const rect = el.getBoundingClientRect();
                        if ((style.position === 'fixed' || style.position === 'absolute') && z >= 999) {
                            if (opacity < 0.25 || (rect.width > window.innerWidth * 0.8 && rect.height > window.innerHeight * 0.5 && !(el.querySelector('video')))) {
                                if (!el.dataset.haloOverlayCleaned) {
                                    el.dataset.haloOverlayCleaned = '1';
                                    el.style.setProperty('display', 'none', 'important');
                                }
                            }
                        }
                    });
                }

                function matchesKeyword(rawStr, compactStr) {
                    for (let i = 0; i < keywords.length; i++) {
                        const kw = keywords[i];
                        if (kw && rawStr.includes(kw)) return kw;
                    }
                    for (let j = 0; j < normKeywords.length; j++) {
                        const nkw = normKeywords[j];
                        if (nkw && compactStr.includes(nkw)) return nkw;
                    }
                    return null;
                }

                function filterAgeContent() {
                    if ((!keywords || keywords.length === 0) && (!normKeywords || normKeywords.length === 0)) return;

                    const pageTitle = (document.title || '').toLowerCase();
                    const pageUrl = (window.location.href || '').toLowerCase();
                    const pageCompact = compactText(pageTitle + ' ' + pageUrl);
                    const matchedPage = matchesKeyword(pageTitle + ' ' + pageUrl, pageCompact);

                    if (matchedPage) {
                        if (window.HaloBridge && window.HaloBridge.onPageBlocked) {
                            window.HaloBridge.onPageBlocked(matchedPage);
                        }
                        return;
                    }

                    const cards = document.querySelectorAll('a, article, div[class*="card"], div[class*="item"], div[class*="movie"], div[class*="anime"], li');
                    cards.forEach(el => {
                        if (el.dataset.haloChecked === '1') return;
                        const text = (el.innerText || '').toLowerCase();
                        const aria = (el.getAttribute('title') || el.getAttribute('aria-label') || '').toLowerCase();
                        const combined = text + ' ' + aria;

                        if (combined.trim().length > 0 && combined.length < 400) {
                            const hit = matchesKeyword(combined, compactText(combined));
                            if (hit) {
                                el.dataset.haloChecked = '1';
                                if (blurMode) {
                                    el.style.setProperty('filter', 'blur(14px)', 'important');
                                    el.style.setProperty('pointer-events', 'none', 'important');
                                    el.style.setProperty('opacity', '0.45', 'important');
                                } else {
                                    el.style.setProperty('display', 'none', 'important');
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
