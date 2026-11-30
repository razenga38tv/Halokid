package com.halokids.browser

import android.net.Uri
import java.text.Normalizer

object AdAndContentFilter {

    private val adDomains = listOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "adsrvr.org",
        "moatads.com",
        "zedo.com",
        "propellerads.com",
        "popads.net",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.com",
        "revcontent.com",
        "mgid.com"
    )

    fun isAdUrl(url: String): Boolean {
        val lower = url.lowercase()
        return adDomains.any { lower.contains(it) }
    }

    fun isUrlAllowedByWhitelist(url: String, shortcuts: List<ShortcutItem>): Boolean {
        val allowedHosts = mutableSetOf(
            "qwantjunior.com",
            "www.qwantjunior.com",
            "vikidia.org",
            "fr.vikidia.org",
            "lumni.fr",
            "www.lumni.fr"
        )
        for (s in shortcuts) {
            val host = Uri.parse(s.url).host?.lowercase()
            if (!host.isNullOrBlank()) {
                allowedHosts.add(host)
                allowedHosts.add(host.removePrefix("www."))
            }
        }
        val targetHost = Uri.parse(url).host?.lowercase()?.removePrefix("www.") ?: return false
        return allowedHosts.any { targetHost == it || targetHost.endsWith(".$it") }
    }

    fun normalizeForMatch(raw: String): String {
        val decomposed = Normalizer.normalize(raw.lowercase(), Normalizer.Form.NFD)
        val withoutAccents = decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return withoutAccents
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")
    }

    fun findMatchingKeyword(text: String, keywords: List<String>): String? {
        val normalizedText = " ${normalizeForMatch(text)} "
        if (normalizedText.isBlank()) return null
        for (kw in keywords) {
            val cleanKw = normalizeForMatch(kw)
            if (cleanKw.length < 2) continue
            val pattern = Regex("(^| )${Regex.escape(cleanKw)}( |$)")
            if (pattern.containsMatchIn(normalizedText)) {
                return kw
            }
        }
        return null
    }

    fun buildInjectionScript(config: HaloConfig): String {
        if (!config.protectionEnabled) return ""

        val cleanKeywords = config.keywords
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()

        if (cleanKeywords.isEmpty()) return ""

        val jsKeywords = cleanKeywords.joinToString(",") { kw ->
            val escaped = kw.replace("\\", "\\\\").replace("'", "\\'")
            "'$escaped'"
        }

        val mode = if (config.blurInsteadOfHide) "blur" else "hide"

        return """
            (function() {
                if (window.__haloFilterInstalled) {
                    window.__haloRunScan && window.__haloRunScan();
                    return;
                }
                window.__haloFilterInstalled = true;

                const rawKeywords = [$jsKeywords];
                const filterMode = '$mode';

                function norm(str) {
                    if (!str) return '';
                    return str
                        .toString()
                        .toLowerCase()
                        .normalize('NFD')
                        .replace(/[\u0300-\u036f]/g, '')
                        .replace(/[^a-z0-9]+/g, ' ')
                        .trim()
                        .replace(/\s+/g, ' ');
                }

                function escapeRegExp(str) {
                    return str.replace(/[.*+?^${'$'}{}()|[\]\\]/g, '\\${'$'}&');
                }

                const normKeywords = rawKeywords
                    .map(k => ({ raw: k, norm: norm(k) }))
                    .filter(k => k.norm.length >= 2)
                    .map(k => ({
                        raw: k.raw,
                        regex: new RegExp('(^| )' + escapeRegExp(k.norm) + '( |$)')
                    }));

                function matchKeyword(str) {
                    const nStr = norm(str);
                    if (!nStr) return null;
                    for (let i = 0; i < normKeywords.length; i++) {
                        if (normKeywords[i].regex.test(nStr)) {
                            return normKeywords[i].raw;
                        }
                    }
                    return null;
                }

                function applyRestriction(el) {
                    if (!el || el.dataset.haloRestricted === '1') return;
                    if (el === document.body || el === document.documentElement) return;
                    if (el.querySelector && el.querySelectorAll('article, .card, .item, .episode, .anime').length > 3) return;
                    el.dataset.haloRestricted = '1';
                    if (filterMode === 'blur') {
                        el.style.filter = 'blur(12px)';
                        el.style.webkitFilter = 'blur(12px)';
                        el.style.transition = 'filter 0.2s ease';
                    } else {
                        el.style.display = 'none';
                        el.style.visibility = 'hidden';
                    }
                }

                function scanNode(root) {
                    if (!root) return;
                    const selector = 'article, .card, .item, .episode, .anime, .thumb, .poster';
                    const nodes = root.querySelectorAll ? root.querySelectorAll(selector) : [];
                    for (let i = 0; i < nodes.length; i++) {
                        const node = nodes[i];
                        if (node.closest && node.closest('[data-halo-restricted="1"]')) continue;

                        const text = (node.innerText || node.textContent || '').trim();
                        if (!text || text.length > 350) continue;

                        const altTitle = [
                            node.alt || '',
                            node.title || '',
                            node.getAttribute ? (node.getAttribute('aria-label') || '') : ''
                        ].join(' ');

                        if (matchKeyword(text + ' ' + altTitle)) {
                            applyRestriction(node);
                        }
                    }
                }

                window.__haloRunScan = function() {
                    scanNode(document.body || document.documentElement);
                };

                window.__haloRunScan();

                const observer = new MutationObserver(function(mutations) {
                    let shouldScan = false;
                    for (let i = 0; i < mutations.length; i++) {
                        if (mutations[i].addedNodes && mutations[i].addedNodes.length > 0) {
                            shouldScan = true;
                            break;
                        }
                    }
                    if (shouldScan) {
                        window.__haloRunScan();
                    }
                });

                observer.observe(document.documentElement, {
                    childList: true,
                    subtree: true
                });

                setInterval(function() {
                    window.__haloRunScan();
                }, 2000);
            })();
        """.trimIndent()
    }
}
