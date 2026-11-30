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
            if (cleanKw.isEmpty()) continue
            if (normalizedText.contains(" $cleanKw ") || normalizedText.contains(cleanKw)) {
                return kw
            }
        }
        return null
    }

    fun buildInjectionScript(config: HaloConfig): String {
        if (!config.protectionEnabled) return ""

        val cleanKeywords = config.keywords
            .map { it.trim() }
            .filter { it.isNotEmpty() }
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

                const normKeywords = rawKeywords
                    .map(k => ({ raw: k, norm: norm(k) }))
                    .filter(k => k.norm.length > 0);

                function matchKeyword(str) {
                    const nStr = ' ' + norm(str) + ' ';
                    if (nStr.trim().length === 0) return null;
                    for (let i = 0; i < normKeywords.length; i++) {
                        const item = normKeywords[i];
                        if (nStr.indexOf(' ' + item.norm + ' ') !== -1 || nStr.indexOf(item.norm) !== -1) {
                            return item.raw;
                        }
                    }
                    return null;
                }

                function applyRestriction(el) {
                    if (!el || el.dataset.haloRestricted === '1') return;
                    el.dataset.haloRestricted = '1';
                    if (filterMode === 'blur') {
                        el.style.filter = 'blur(14px)';
                        el.style.webkitFilter = 'blur(14px)';
                        el.style.transition = 'filter 0.2s ease';
                    } else {
                        el.style.display = 'none';
                        el.style.visibility = 'hidden';
                    }
                }

                function checkPageUrlAndTitle() {
                    const currentInfo = [
                        window.location.href || '',
                        document.title || ''
                    ].join(' ');
                    const hit = matchKeyword(currentInfo);
                    if (hit && window.HaloBridge && window.HaloBridge.onPageBlocked) {
                        window.HaloBridge.onPageBlocked(hit);
                        return true;
                    }
                    return false;
                }

                function scanNode(root) {
                    if (!root) return;
                    if (checkPageUrlAndTitle()) return;

                    const selector = 'article, section, li, .card, .item, .episode, .anime, a, h1, h2, h3, h4, p, span, video, iframe, img';
                    const nodes = root.querySelectorAll ? root.querySelectorAll(selector) : [];
                    for (let i = 0; i < nodes.length; i++) {
                        const node = nodes[i];
                        const combined = [
                            node.innerText || '',
                            node.textContent || '',
                            node.alt || '',
                            node.title || '',
                            node.getAttribute ? (node.getAttribute('aria-label') || '') : '',
                            node.getAttribute ? (node.getAttribute('href') || '') : '',
                            node.getAttribute ? (node.getAttribute('src') || '') : ''
                        ].join(' ');

                        if (matchKeyword(combined)) {
                            const target = node.closest
                                ? (node.closest('article, .card, .item, .episode, .anime, li') || node)
                                : node;
                            applyRestriction(target);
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
                }, 1500);

                let lastUrl = window.location.href;
                setInterval(function() {
                    if (window.location.href !== lastUrl) {
                        lastUrl = window.location.href;
                        checkPageUrlAndTitle();
                        window.__haloRunScan();
                    }
                }, 700);
            })();
        """.trimIndent()
    }
}
