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

    fun maxAllowedAgeForGroup(ageGroupIndex: Int): Int {
        return when (ageGroupIndex) {
            0 -> 5
            1 -> 8
            2 -> 11
            3 -> 13
            4 -> 15
            5 -> 17
            else -> 99
        }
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
            if (cleanKw.length < 3) continue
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
            .filter { it.length >= 3 }
            .distinct()

        val jsKeywords = cleanKeywords.joinToString(",") { kw ->
            val escaped = kw.replace("\\", "\\\\").replace("'", "\\'")
            "'$escaped'"
        }

        val mode = if (config.blurInsteadOfHide) "blur" else "hide"
        val blockAdsFlag = if (config.blockAds) "true" else "false"
        val blockPopupsFlag = if (config.blockPopups) "true" else "false"
        val maxAllowedAge = maxAllowedAgeForGroup(config.ageGroupIndex)
        val enforceAgeRatingFlag = if (config.ageGroupIndex <= 3) "true" else "false"

        return """
            (function() {
                const host = (window.location && window.location.hostname) ? window.location.hostname.toLowerCase() : '';
                if (host === 'lecoinapprentissage.netlify.app' || host.endsWith('--lecoinapprentissage.netlify.app')) {
                    return;
                }

                if (window.__haloFilterInstalled) {
                    window.__haloRunScan && window.__haloRunScan();
                    return;
                }
                window.__haloFilterInstalled = true;

                const rawKeywords = [$jsKeywords];
                const filterMode = '$mode';
                const blockAds = $blockAdsFlag;
                const blockPopups = $blockPopupsFlag;
                const maxAllowedAge = $maxAllowedAge;
                const enforceAgeRating = $enforceAgeRatingFlag;
                let adBannerTimer = null;
                let pageBlockedSent = false;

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
                    .filter(k => k.norm.length >= 3)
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

                function triggerPageBlock(reasonLabel) {
                    if (pageBlockedSent) return;
                    pageBlockedSent = true;
                    if (window.HaloBridge && window.HaloBridge.onPageBlocked) {
                        window.HaloBridge.onPageBlocked(reasonLabel);
                    }
                }

                function checkMatureWarningAndAgeBadges() {
                    if (!enforceAgeRating) return;
                    const bodyText = norm((document.body && document.body.innerText) ? document.body.innerText.slice(0, 6000) : '');
                    if (!bodyText) return;

                    if (
                        bodyText.indexOf('contenu pour public averti') !== -1 ||
                        bodyText.indexOf('public averti') !== -1 ||
                        bodyText.indexOf('deconseille aux moins de 16 ans') !== -1 ||
                        bodyText.indexOf('deconseille aux moins de 18 ans') !== -1
                    ) {
                        triggerPageBlock('Public averti');
                        return;
                    }

                    const badgeCandidates = document.querySelectorAll
                        ? document.querySelectorAll('span, div, button, a, badge, p')
                        : [];
                    for (let i = 0; i < badgeCandidates.length; i++) {
                        const el = badgeCandidates[i];
                        if (!el || el.children && el.children.length > 1) continue;
                        const txt = (el.innerText || el.textContent || '').trim();
                        if (!txt || txt.length > 12) continue;
                        const match = txt.match(/^(\d{1,2})\s*\+$/);
                        if (match) {
                            const ratingAge = parseInt(match[1], 10);
                            if (!isNaN(ratingAge) && ratingAge > maxAllowedAge) {
                                triggerPageBlock(ratingAge + '+ (max ' + maxAllowedAge + ' ans)');
                                return;
                            }
                        }
                    }
                }

                function showAdNoticeBanner() {
                    if (!blockAds && !blockPopups) return;
                    let banner = document.getElementById('halo-ad-notice');
                    if (!banner) {
                        banner = document.createElement('div');
                        banner.id = 'halo-ad-notice';
                        banner.textContent = 'Publicités et pop-ups bloqués par HaloKids';
                        banner.style.position = 'fixed';
                        banner.style.bottom = '18px';
                        banner.style.left = '50%';
                        banner.style.transform = 'translateX(-50%)';
                        banner.style.background = 'rgba(15, 23, 42, 0.94)';
                        banner.style.color = '#E2E8F0';
                        banner.style.border = '1px solid #14B8A6';
                        banner.style.borderRadius = '999px';
                        banner.style.padding = '8px 16px';
                        banner.style.fontSize = '12px';
                        banner.style.zIndex = '2147483647';
                        banner.style.pointerEvents = 'none';
                        banner.style.opacity = '1';
                        banner.style.transition = 'opacity 0.35s ease';
                        (document.body || document.documentElement).appendChild(banner);
                    } else {
                        banner.style.display = 'block';
                        banner.style.opacity = '1';
                    }

                    if (adBannerTimer) {
                        clearTimeout(adBannerTimer);
                    }
                    adBannerTimer = setTimeout(function() {
                        const current = document.getElementById('halo-ad-notice');
                        if (!current) return;
                        current.style.opacity = '0';
                        setTimeout(function() {
                            if (current.parentNode) {
                                current.parentNode.removeChild(current);
                            }
                        }, 350);
                    }, 3000);
                }

                document.addEventListener('click', function(ev) {
                    const restrictedEl = ev.target && ev.target.closest ? ev.target.closest('[data-halo-restricted="1"]') : null;
                    if (restrictedEl) {
                        ev.preventDefault();
                        ev.stopPropagation();
                        ev.stopImmediatePropagation();
                        return false;
                    }
                }, true);

                function cleanAdElements() {
                    if (!blockAds && !blockPopups) return;
                    const adSelectors = '[id*="ad" i], [class*="pub" i], [class*="sponsor" i], [data-ad], ins.adsbygoogle';
                    const ads = document.querySelectorAll ? document.querySelectorAll(adSelectors) : [];
                    let hiddenNow = false;
                    for (let i = 0; i < ads.length; i++) {
                        const el = ads[i];
                        if (el.id === 'halo-ad-notice' || el.closest('#halo-ad-notice')) continue;
                        if (el.dataset.haloAdHidden === '1') continue;
                        if (el.querySelector && el.querySelector('video')) continue;
                        const label = norm((el.id || '') + ' ' + (el.className || ''));
                        if (label.indexOf('header') !== -1 || label.indexOf('player') !== -1 || label.indexOf('video') !== -1) continue;
                        if (el.style.display !== 'none') {
                            el.style.display = 'none';
                            el.dataset.haloAdHidden = '1';
                            hiddenNow = true;
                        }
                    }
                    if (hiddenNow) {
                        showAdNoticeBanner();
                    }
                }

                function lockInteractionsOn(el) {
                    el.style.pointerEvents = 'none';
                    el.setAttribute('aria-disabled', 'true');
                    if (el.tagName === 'A') {
                        el.removeAttribute('href');
                    }
                    const links = el.querySelectorAll ? el.querySelectorAll('a, button') : [];
                    for (let i = 0; i < links.length; i++) {
                        links[i].style.pointerEvents = 'none';
                        if (links[i].tagName === 'A') {
                            links[i].removeAttribute('href');
                        }
                    }
                }

                function applyRestriction(el) {
                    if (!el || el.dataset.haloRestricted === '1') return;
                    if (el === document.body || el === document.documentElement) return;
                    if (el.querySelector && el.querySelectorAll('article, .card, .item, .episode, .anime').length > 2) return;
                    el.dataset.haloRestricted = '1';
                    lockInteractionsOn(el);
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
                    if (!root || normKeywords.length === 0) return;
                    const selector = 'article, .card, .item, .episode, .anime, .thumb, .poster, a';
                    const nodes = root.querySelectorAll ? root.querySelectorAll(selector) : [];
                    for (let i = 0; i < nodes.length; i++) {
                        const node = nodes[i];
                        if (node.closest && node.closest('[data-halo-restricted="1"]')) continue;

                        const text = (node.innerText || node.textContent || '').trim();
                        if (!text || text.length > 250) continue;

                        const altTitle = [
                            node.alt || '',
                            node.title || '',
                            node.getAttribute ? (node.getAttribute('aria-label') || '') : ''
                        ].join(' ');

                        if (matchKeyword(text + ' ' + altTitle)) {
                            const target = (node.tagName === 'A' && node.closest)
                                ? (node.closest('article, .card, .item, .episode, .anime, .thumb, .poster') || node)
                                : node;
                            applyRestriction(target);
                        }
                    }
                }

                window.__haloRunScan = function() {
                    cleanAdElements();
                    checkMatureWarningAndAgeBadges();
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
