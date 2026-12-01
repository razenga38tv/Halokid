package com.halokids.browser

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Activity
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var settingsManager: SettingsManager
    private lateinit var config: HaloConfig

    private var topHeaderContainer: View? = null
    private lateinit var btnHome: ImageButton
    private lateinit var btnReloadStop: ImageButton
    private lateinit var tvShieldStatus: TextView
    private lateinit var btnLockNow: ImageButton
    private lateinit var btnParent: ImageButton
    private lateinit var urlBarContainer: LinearLayout
    private lateinit var etUrl: EditText
    private lateinit var btnGo: ImageButton
    private lateinit var progressBar: ProgressBar
    private lateinit var homeContainer: LinearLayout
    private lateinit var tvBlockedStats: TextView
    private lateinit var emptyFavoritesCard: LinearLayout
    private lateinit var btnOpenSettingsFromEmpty: Button
    private lateinit var rvShortcuts: RecyclerView
    private lateinit var webView: WebView
    private lateinit var blockedOverlay: LinearLayout
    private lateinit var tvBlockReason: TextView
    private lateinit var btnBackHomeFromBlock: Button

    private lateinit var shortcutAdapter: ShortcutAdapter
    private var blockedCounter = 0
    private val timerHandler = Handler(Looper.getMainLooper())
    private var isScreenLocked = false
    private var wasBrowsingBeforeLock = false
    private var isHeaderHidden = false
    private var headerAnimator: ValueAnimator? = null
    private var originalTopHeaderHeight: Int = 0
    private var originalUrlBarHeight: Int = 0
    private var isPageLoading = false
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var fullscreenContainer: FrameLayout? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var fileChooserLauncher: ActivityResultLauncher<Intent>

    private val screenTimerRunnable = object : Runnable {
        override fun run() {
            if (!isScreenLocked) {
                if (isOutsideCurfew()) {
                    triggerCurfewLock()
                } else if (config.screenTimeEnabled && !config.navigationPaused) {
                    config = config.copy(usedScreenMinutes = config.usedScreenMinutes + 1)
                    settingsManager.saveConfig(config)
                    refreshUiFromConfig()
                    if (config.usedScreenMinutes >= config.dailyLimitMinutes) {
                        triggerScreenTimeLock()
                    }
                }
            }
            timerHandler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        settingsManager = SettingsManager(this)
        config = settingsManager.loadConfig()
        ensureDefaultLearningShortcut()
        applyThemeAndLocale(config.themeMode, config.languageCode)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        fileChooserLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            val callback = filePathCallback
            filePathCallback = null
            if (callback == null) return@registerForActivityResult

            if (result.resultCode == Activity.RESULT_OK && result.data != null) {
                val clipData = result.data?.clipData
                val singleUri = result.data?.data
                val results: Array<Uri>? = when {
                    clipData != null && clipData.itemCount > 0 -> {
                        Array(clipData.itemCount) { index -> clipData.getItemAt(index).uri }
                    }
                    singleUri != null -> arrayOf(singleUri)
                    else -> null
                }
                callback.onReceiveValue(results)
            } else {
                callback.onReceiveValue(null)
            }
        }

        bindViews()
        setupFullscreenContainer()
        setupResponsiveGrid()
        setupWebView()
        setupSmartHeader()
        setupListeners()
        refreshUiFromConfig()
        checkAccessRestrictionsOnStart()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (customView != null) {
                    exitVideoFullscreen()
                } else if (isScreenLocked) {
                    promptUnlockPin()
                } else if (blockedOverlay.visibility == View.VISIBLE) {
                    if (!config.navigationPaused && !isOutsideCurfew()) {
                        showHome()
                    } else {
                        promptUnlockPin()
                    }
                } else if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
                    showSmartHeader(animated = false)
                    webView.goBack()
                } else if (webView.visibility == View.VISIBLE) {
                    showHome()
                } else {
                    finish()
                }
            }
        })
    }

    private fun ensureDefaultLearningShortcut() {
        val prefs = getSharedPreferences("halokids_internal_flags", Context.MODE_PRIVATE)
        if (prefs.getBoolean("learning_shortcut_seeded", false)) return
        prefs.edit().putBoolean("learning_shortcut_seeded", true).apply()

        val learningUrl = "https://lecoinapprentissage.netlify.app/"
        val alreadyPresent = config.shortcuts.any {
            it.url.trim().trimEnd('/').equals(learningUrl.trimEnd('/'), ignoreCase = true)
        }
        if (!alreadyPresent) {
            val updated = listOf(ShortcutItem("Le coin d'apprentissage", learningUrl)) + config.shortcuts
            config = config.copy(shortcuts = updated)
            settingsManager.saveConfig(config)
        }
    }

    override fun onResume() {
        super.onResume()
        config = settingsManager.loadConfig()
        refreshUiFromConfig()
        timerHandler.removeCallbacks(screenTimerRunnable)
        timerHandler.postDelayed(screenTimerRunnable, 60_000L)
    }

    override fun onPause() {
        super.onPause()
        exitVideoFullscreen()
        timerHandler.removeCallbacks(screenTimerRunnable)
    }

    override fun onDestroy() {
        headerAnimator?.cancel()
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        super.onDestroy()
    }

    private fun setupFullscreenContainer() {
        val root = window.decorView as? ViewGroup ?: return
        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        root.addView(container)
        fullscreenContainer = container
    }

    private fun enterVideoFullscreen(view: View?, callback: WebChromeClient.CustomViewCallback?) {
        if (view == null) return
        if (customView != null) {
            callback?.onCustomViewHidden()
            return
        }
        customView = view
        customViewCallback = callback
        fullscreenContainer?.apply {
            removeAllViews()
            addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            visibility = View.VISIBLE
            bringToFront()
        }
    }

    private fun exitVideoFullscreen() {
        val currentCustomView = customView
        val currentCallback = customViewCallback
        if (currentCustomView == null && currentCallback == null) return

        fullscreenContainer?.apply {
            removeAllViews()
            visibility = View.GONE
        }
        customView = null
        customViewCallback = null
        currentCallback?.onCustomViewHidden()
    }

    private fun applyThemeAndLocale(themeMode: String, languageCode: String) {
        val nightMode = when (themeMode) {
            "light" -> AppCompatDelegate.MODE_NIGHT_NO
            "system" -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            else -> AppCompatDelegate.MODE_NIGHT_YES
        }
        if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
            AppCompatDelegate.setDefaultNightMode(nightMode)
        }

        val effectiveLang = languageCode.ifBlank { "system" }
        val locales = if (effectiveLang == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(effectiveLang)
        }
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != locales.toLanguageTags()) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    private fun createThemedSpinnerAdapter(items: List<String>): ArrayAdapter<String> {
        val primaryColor = ContextCompat.getColor(this, R.color.text_primary)
        val surfaceColor = ContextCompat.getColor(this, R.color.surface_dark)
        return object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getView(position, convertView, parent) as TextView
                v.setTextColor(primaryColor)
                return v
            }

            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = super.getDropDownView(position, convertView, parent) as TextView
                v.setTextColor(primaryColor)
                v.setBackgroundColor(surfaceColor)
                return v
            }
        }.also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
    }

    private fun bindViews() {
        btnHome = findViewById(R.id.btnHome)
        btnReloadStop = findViewById(R.id.btnReloadStop)
        tvShieldStatus = findViewById(R.id.tvShieldStatus)
        btnLockNow = findViewById(R.id.btnLockNow)
        btnParent = findViewById(R.id.btnParent)
        topHeaderContainer = btnHome.parent as? View
        urlBarContainer = findViewById(R.id.urlBarContainer)
        etUrl = findViewById(R.id.etUrl)
        btnGo = findViewById(R.id.btnGo)
        progressBar = findViewById(R.id.progressBar)
        homeContainer = findViewById(R.id.homeContainer)
        tvBlockedStats = findViewById(R.id.tvBlockedStats)
        emptyFavoritesCard = findViewById(R.id.emptyFavoritesCard)
        btnOpenSettingsFromEmpty = findViewById(R.id.btnOpenSettingsFromEmpty)
        rvShortcuts = findViewById(R.id.rvShortcuts)
        webView = findViewById(R.id.webView)
        blockedOverlay = findViewById(R.id.blockedOverlay)
        tvBlockReason = findViewById(R.id.tvBlockReason)
        btnBackHomeFromBlock = findViewById(R.id.btnBackHomeFromBlock)
    }

    private fun captureHeaderHeightsIfNeeded() {
        val header = topHeaderContainer
        if (header != null && header.height > 0 && originalTopHeaderHeight <= 0) {
            originalTopHeaderHeight = header.height
        }
        if (config.showUrlBar && urlBarContainer.height > 0 && originalUrlBarHeight <= 0) {
            originalUrlBarHeight = urlBarContainer.height
        }
    }

    private fun applyHeaderHeights(headerHeight: Int, urlHeight: Int) {
        topHeaderContainer?.let { header ->
            val lp = header.layoutParams
            if (lp != null && lp.height != headerHeight) {
                lp.height = headerHeight
                header.layoutParams = lp
            }
            header.alpha = if (originalTopHeaderHeight > 0) {
                (headerHeight.toFloat() / originalTopHeaderHeight.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
        }

        val urlLp = urlBarContainer.layoutParams
        if (urlLp != null && urlLp.height != urlHeight) {
            urlLp.height = urlHeight
            urlBarContainer.layoutParams = urlLp
        }
        urlBarContainer.alpha = if (originalUrlBarHeight > 0) {
            (urlHeight.toFloat() / originalUrlBarHeight.toFloat()).coerceIn(0f, 1f)
        } else {
            1f
        }
    }

    private fun setupSmartHeader() {
        topHeaderContainer?.post { captureHeaderHeightsIfNeeded() }
        urlBarContainer.post { captureHeaderHeightsIfNeeded() }

        webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (webView.visibility != View.VISIBLE || isScreenLocked) return@setOnScrollChangeListener
            captureHeaderHeightsIfNeeded()
            val dy = scrollY - oldScrollY
            if (scrollY <= 24 || dy < -24) {
                showSmartHeader(animated = true)
            } else if (dy > 24 && scrollY > 120) {
                hideSmartHeader()
            }
        }
    }

    private fun hideSmartHeader() {
        captureHeaderHeightsIfNeeded()
        if (isHeaderHidden) return
        isHeaderHidden = true

        val header = topHeaderContainer ?: return
        val startHeaderH = if (header.layoutParams.height >= 0) header.layoutParams.height else header.height
        val targetUrlH = 0
        val startUrlH = if (config.showUrlBar) {
            if (urlBarContainer.layoutParams.height >= 0) urlBarContainer.layoutParams.height else urlBarContainer.height
        } else {
            0
        }

        headerAnimator?.cancel()
        headerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val frac = anim.animatedValue as Float
                val nextHeaderH = (startHeaderH * (1f - frac)).toInt().coerceAtLeast(0)
                val nextUrlH = (startUrlH * (1f - frac)).toInt().coerceAtLeast(targetUrlH)
                applyHeaderHeights(nextHeaderH, nextUrlH)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    applyHeaderHeights(0, 0)
                    webView.requestLayout()
                    webView.invalidate()
                }
            })
            start()
        }
    }

    private fun showSmartHeader(animated: Boolean = false) {
        captureHeaderHeightsIfNeeded()
        val wasHidden = isHeaderHidden
        isHeaderHidden = false
        headerAnimator?.cancel()

        val header = topHeaderContainer
        val targetHeaderH = if (originalTopHeaderHeight > 0) originalTopHeaderHeight else ViewGroup.LayoutParams.WRAP_CONTENT
        val targetUrlH = if (config.showUrlBar) {
            if (originalUrlBarHeight > 0) originalUrlBarHeight else ViewGroup.LayoutParams.WRAP_CONTENT
        } else {
            0
        }

        header?.visibility = View.VISIBLE
        urlBarContainer.visibility = if (config.showUrlBar) View.VISIBLE else View.GONE

        if (!animated || !wasHidden || targetHeaderH !is Int || targetUrlH !is Int) {
            applyHeaderHeights(targetHeaderH, targetUrlH)
            webView.requestLayout()
            webView.invalidate()
            return
        }

        val startHeaderH = if (header != null && header.layoutParams.height >= 0) header.layoutParams.height else 0
        val startUrlH = if (urlBarContainer.layoutParams.height >= 0) urlBarContainer.layoutParams.height else 0

        headerAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 160L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val frac = anim.animatedValue as Float
                val nextHeaderH = (startHeaderH + (targetHeaderH - startHeaderH) * frac).toInt()
                val nextUrlH = (startUrlH + (targetUrlH - startUrlH) * frac).toInt()
                applyHeaderHeights(nextHeaderH, nextUrlH)
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    applyHeaderHeights(targetHeaderH, targetUrlH)
                    webView.requestLayout()
                    webView.invalidate()
                }
            })
            start()
        }
    }

    private fun setupResponsiveGrid() {
        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val screenWidthDp = resources.configuration.screenWidthDp
        val spanCount = when {
            screenWidthDp >= 840 -> 5
            isLandscape || screenWidthDp >= 600 -> 4
            else -> 3
        }
        rvShortcuts.layoutManager = GridLayoutManager(this, spanCount)
        shortcutAdapter = ShortcutAdapter(
            items = config.shortcuts,
            onClick = { shortcut ->
                val rawUrl = shortcut.url.trim()
                val isLearning = shortcut.name.trim().equals("Le coin d'apprentissage", ignoreCase = true) ||
                    rawUrl.contains("lecoinapprentissage.netlify.app", ignoreCase = true)
                val targetUrl = if (rawUrl.isEmpty() && isLearning) {
                    "https://lecoinapprentissage.netlify.app/"
                } else {
                    rawUrl
                }
                if (targetUrl.isEmpty()) {
                    Toast.makeText(this, "URL vide", Toast.LENGTH_SHORT).show()
                } else {
                    navigateTo(targetUrl)
                }
            },
            onLongClick = { position, shortcut ->
                promptSettingsPinThen {
                    AlertDialog.Builder(this)
                        .setTitle(getString(R.string.dialog_delete_shortcut_title))
                        .setMessage(getString(R.string.dialog_delete_shortcut_msg, shortcut.name))
                        .setPositiveButton(getString(R.string.btn_delete)) { _, _ ->
                            val updated = config.shortcuts.toMutableList().apply { removeAt(position) }
                            config = config.copy(shortcuts = updated)
                            settingsManager.saveConfig(config)
                            refreshUiFromConfig()
                        }
                        .setNegativeButton(getString(R.string.btn_cancel), null)
                        .show()
                }
            }
        )
        rvShortcuts.adapter = shortcutAdapter
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.loadWithOverviewMode = true
        settings.useWideViewPort = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun onPageBlocked(matchedKeyword: String) {
                runOnUiThread {
                    exitVideoFullscreen()
                    incrementBlockedCount()
                    showBlockedPage(getString(R.string.reason_keyword_blocked, matchedKeyword))
                }
            }
        }, "HaloBridge")

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val intent = try {
                    fileChooserParams?.createIntent()
                } catch (_: Exception) {
                    null
                } ?: Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }

                val chooserIntent = Intent.createChooser(intent, "Choisir un fichier")
                return try {
                    fileChooserLauncher.launch(chooserIntent)
                    true
                } catch (_: Exception) {
                    this@MainActivity.filePathCallback = null
                    filePathCallback?.onReceiveValue(null)
                    Toast.makeText(this@MainActivity, "Impossible d'ouvrir le sélecteur de fichiers", Toast.LENGTH_SHORT).show()
                    false
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                enterVideoFullscreen(view, callback)
            }

            override fun onHideCustomView() {
                exitVideoFullscreen()
            }

            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                val loading = newProgress in 1..99
                isPageLoading = loading
                progressBar.visibility = if (loading) View.VISIBLE else View.GONE
                progressBar.progress = newProgress
                btnReloadStop.contentDescription = getString(if (loading) R.string.btn_stop else R.string.btn_reload)
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (config.protectionEnabled && config.blockPopups) {
                    runOnUiThread {
                        incrementBlockedCount()
                        Toast.makeText(this@MainActivity, getString(R.string.toast_popup_blocked), Toast.LENGTH_SHORT).show()
                    }
                    return false
                }
                return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val url = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)
                if (config.protectionEnabled && config.blockAds && AdAndContentFilter.isAdUrl(url)) {
                    runOnUiThread { incrementBlockedCount() }
                    return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val targetUrl = request?.url?.toString() ?: return false
                if (!targetUrl.startsWith("http://") && !targetUrl.startsWith("https://")) {
                    if (config.protectionEnabled && config.blockPopups) {
                        incrementBlockedCount()
                        return true
                    }
                }
                if (config.protectionEnabled && config.whitelistOnly && !AdAndContentFilter.isUrlAllowedByWhitelist(targetUrl, config.shortcuts)) {
                    showBlockedPage(getString(R.string.reason_whitelist_only))
                    return true
                }
                etUrl.setText(targetUrl)
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                exitVideoFullscreen()
                showSmartHeader(animated = false)
                isPageLoading = true
                btnReloadStop.contentDescription = getString(R.string.btn_stop)
                if (url != null) etUrl.setText(url)
                injectHaloFilter()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                isPageLoading = false
                btnReloadStop.contentDescription = getString(R.string.btn_reload)
                injectHaloFilter()
            }
        }
    }

    private fun injectHaloFilter() {
        val script = AdAndContentFilter.buildInjectionScript(config)
        if (script.isNotEmpty()) {
            webView.evaluateJavascript(script, null)
        }
    }

    private fun setupListeners() {
        btnHome.setOnClickListener {
            exitVideoFullscreen()
            if (!isScreenLocked && !config.navigationPaused && !isOutsideCurfew()) {
                showHome()
            } else {
                promptUnlockPin()
            }
        }

        btnReloadStop.setOnClickListener {
            if (isScreenLocked || config.navigationPaused || isOutsideCurfew()) {
                promptUnlockPin()
                return@setOnClickListener
            }
            if (webView.visibility == View.VISIBLE) {
                if (isPageLoading) {
                    webView.stopLoading()
                    isPageLoading = false
                    progressBar.visibility = View.GONE
                    btnReloadStop.contentDescription = getString(R.string.btn_reload)
                } else {
                    webView.reload()
                }
            }
        }

        btnLockNow.setOnClickListener {
            exitVideoFullscreen()
            triggerImmediateLock()
            Toast.makeText(this, getString(R.string.toast_screen_locked), Toast.LENGTH_SHORT).show()
        }

        btnBackHomeFromBlock.setOnClickListener { showHome() }

        btnOpenSettingsFromEmpty.setOnClickListener {
            promptSettingsPinThen { openParentSettingsDialog() }
        }

        btnGo.setOnClickListener {
            val raw = etUrl.text.toString().trim()
            if (raw.isNotEmpty()) {
                navigateTo(raw)
            } else {
                etUrl.requestFocus()
            }
        }

        etUrl.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                val raw = etUrl.text.toString().trim()
                if (raw.isNotEmpty()) navigateTo(raw)
                true
            } else {
                false
            }
        }

        btnParent.setOnClickListener {
            exitVideoFullscreen()
            promptSettingsPinThen { openParentSettingsDialog() }
        }
    }

    private fun formatMinutesAsClock(totalMinutes: Int): String {
        val h = (totalMinutes / 60).coerceIn(0, 23)
        val m = (totalMinutes % 60).coerceIn(0, 59)
        return String.format(Locale.getDefault(), "%02d:%02d", h, m)
    }

    private fun isOutsideCurfew(): Boolean {
        if (!config.curfewEnabled) return false
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val start = config.curfewStartMinutes
        val end = config.curfewEndMinutes
        val allowed = if (start <= end) {
            nowMinutes in start..end
        } else {
            nowMinutes >= start || nowMinutes <= end
        }
        return !allowed
    }

    private fun checkAccessRestrictionsOnStart() {
        when {
            config.navigationPaused -> triggerPauseLock()
            isOutsideCurfew() -> triggerCurfewLock()
            config.screenTimeEnabled && config.usedScreenMinutes >= config.dailyLimitMinutes -> triggerScreenTimeLock()
        }
    }

    private fun navigateTo(input: String) {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) return
        if (isScreenLocked || config.navigationPaused || isOutsideCurfew()) {
            checkAccessRestrictionsOnStart()
            if (isScreenLocked) promptUnlockPin()
            return
        }
        exitVideoFullscreen()
        showSmartHeader(animated = false)
        val formattedUrl = when {
            cleaned.startsWith("http://") || cleaned.startsWith("https://") -> cleaned
            cleaned.contains(".") && !cleaned.contains(" ") -> "https://$cleaned"
            else -> "https://www.qwantjunior.com/?q=${cleaned.replace(" ", "+")}"
        }

        if (config.protectionEnabled && config.whitelistOnly && !AdAndContentFilter.isUrlAllowedByWhitelist(formattedUrl, config.shortcuts)) {
            showBlockedPage(getString(R.string.reason_whitelist_only))
            return
        }

        blockedOverlay.visibility = View.GONE
        homeContainer.visibility = View.GONE
        webView.visibility = View.VISIBLE
        webView.onResume()
        webView.resumeTimers()
        etUrl.setText(formattedUrl)
        webView.loadUrl(formattedUrl)
    }

    private fun showHome() {
        exitVideoFullscreen()
        showSmartHeader(animated = false)
        wasBrowsingBeforeLock = false
        webView.stopLoading()
        isPageLoading = false
        progressBar.visibility = View.GONE
        btnReloadStop.contentDescription = getString(R.string.btn_reload)
        webView.visibility = View.GONE
        blockedOverlay.visibility = View.GONE
        homeContainer.visibility = View.VISIBLE
        etUrl.setText("")
        refreshUiFromConfig()
    }

    private fun resumeActiveSessionAfterUnlock() {
        showSmartHeader(animated = false)
        if (wasBrowsingBeforeLock && !webView.url.isNullOrBlank()) {
            wasBrowsingBeforeLock = false
            blockedOverlay.visibility = View.GONE
            homeContainer.visibility = View.GONE
            webView.visibility = View.VISIBLE
            webView.onResume()
            refreshUiFromConfig()
        } else {
            showHome()
        }
    }

    private fun showBlockedPage(reason: String) {
        exitVideoFullscreen()
        showSmartHeader(animated = false)
        wasBrowsingBeforeLock = false
        webView.stopLoading()
        isPageLoading = false
        progressBar.visibility = View.GONE
        btnReloadStop.contentDescription = getString(R.string.btn_reload)
        webView.visibility = View.GONE
        homeContainer.visibility = View.GONE
        blockedOverlay.visibility = View.VISIBLE
        tvBlockReason.text = reason
        btnBackHomeFromBlock.text = getString(R.string.btn_back_home)
        btnBackHomeFromBlock.setOnClickListener { showHome() }
    }

    private fun incrementBlockedCount() {
        blockedCounter++
        tvBlockedStats.text = getString(R.string.blocked_stats_format, blockedCounter)
    }

    private fun triggerImmediateLock() {
        isScreenLocked = true
        showLockOverlay(getString(R.string.reason_manual_lock), getString(R.string.btn_unlock_screen))
    }

    private fun triggerPauseLock() {
        isScreenLocked = true
        showLockOverlay(getString(R.string.reason_pause_active), getString(R.string.btn_unlock_screen))
    }

    private fun triggerCurfewLock() {
        isScreenLocked = true
        val startStr = formatMinutesAsClock(config.curfewStartMinutes)
        val endStr = formatMinutesAsClock(config.curfewEndMinutes)
        showLockOverlay(
            getString(R.string.reason_curfew_active, startStr, endStr),
            getString(R.string.btn_unlock_screen)
        )
    }

    private fun triggerScreenTimeLock() {
        isScreenLocked = true
        showLockOverlay(
            getString(R.string.reason_screen_time_over, config.dailyLimitMinutes),
            getString(R.string.btn_unlock_plus_10)
        )
    }

    private fun showLockOverlay(message: String, buttonText: String) {
        exitVideoFullscreen()
        showSmartHeader(animated = false)
        if (webView.visibility == View.VISIBLE && !webView.url.isNullOrBlank()) {
            wasBrowsingBeforeLock = true
            webView.onPause()
        }
        isPageLoading = false
        progressBar.visibility = View.GONE
        webView.visibility = View.GONE
        homeContainer.visibility = View.GONE
        blockedOverlay.visibility = View.VISIBLE
        tvBlockReason.text = message
        btnBackHomeFromBlock.text = buttonText
        btnBackHomeFromBlock.setOnClickListener { promptUnlockPin() }
    }

    private fun promptUnlockPin() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = getString(R.string.hint_unlock_pin)
            setPadding(40, 30, 40, 30)
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_unlock_pin_title))
            .setMessage(getString(R.string.dialog_unlock_pin_msg))
            .setView(input)
            .setPositiveButton(getString(R.string.btn_validate)) { _, _ ->
                if (input.text.toString() == config.unlockPin) {
                    isScreenLocked = false
                    var updated = config
                    if (updated.navigationPaused) {
                        updated = updated.copy(navigationPaused = false)
                    }
                    if (updated.screenTimeEnabled && updated.usedScreenMinutes >= updated.dailyLimitMinutes) {
                        updated = updated.copy(dailyLimitMinutes = updated.dailyLimitMinutes + 10)
                    }
                    config = updated
                    settingsManager.saveConfig(config)
                    refreshUiFromConfig()
                    resumeActiveSessionAfterUnlock()
                } else {
                    Toast.makeText(this, getString(R.string.toast_wrong_pin), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    private fun refreshUiFromConfig() {
        val ageShort = HaloConfig.AGE_LABELS.getOrElse(config.ageGroupIndex) { "9–11" }
            .replace(" ans", "")
            .replace(" ", "")
        val timeInfo = if (config.screenTimeEnabled) {
            " • ${config.usedScreenMinutes}/${config.dailyLimitMinutes}m"
        } else {
            ""
        }
        tvShieldStatus.text = if (config.navigationPaused || !config.protectionEnabled) {
            "⏸ $ageShort"
        } else {
            "🛡️ $ageShort$timeInfo"
        }

        tvBlockedStats.text = getString(R.string.blocked_stats_format, blockedCounter)
        if (!isHeaderHidden) {
            urlBarContainer.visibility = if (config.showUrlBar) View.VISIBLE else View.GONE
        }

        val favs = config.shortcuts
        if (favs.isEmpty()) {
            emptyFavoritesCard.visibility = View.VISIBLE
            rvShortcuts.visibility = View.GONE
        } else {
            emptyFavoritesCard.visibility = View.GONE
            rvShortcuts.visibility = View.VISIBLE
            if (::shortcutAdapter.isInitialized) {
                shortcutAdapter.updateItems(favs)
            }
        }
    }

    private fun promptSettingsPinThen(onSuccess: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = getString(R.string.hint_settings_pin)
            setPadding(40, 30, 40, 30)
        }

        AlertDialog.Builder(this)
            .setTitle(getString(R.string.dialog_settings_pin_title))
            .setMessage(getString(R.string.dialog_settings_pin_msg))
            .setView(input)
            .setPositiveButton(getString(R.string.btn_validate)) { _, _ ->
                if (input.text.toString() == config.settingsPin) {
                    onSuccess()
                } else {
                    Toast.makeText(this, getString(R.string.toast_wrong_pin), Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .show()
    }

    private fun findHeaderTitleTextView(view: View): TextView? {
        if (view is TextView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findHeaderTitleTextView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun bindCollapsible(header: View, body: View, initiallyExpanded: Boolean = false) {
        val surfaceColor = ContextCompat.getColor(this, R.color.surface_dark)
        val strokeColor = Color.parseColor("#14B8A6")
        header.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18f
            setColor(surfaceColor)
            setStroke(2, strokeColor)
        }
        header.setPadding(24, 18, 24, 18)

        val titleTv = findHeaderTitleTextView(header)
        val rawTitle = titleTv?.text?.toString()
            ?.replace(Regex("^[▸▾]\\s*"), "")
            ?.trim()
            .orEmpty()

        fun renderHeaderState(expanded: Boolean) {
            body.visibility = if (expanded) View.VISIBLE else View.GONE
            if (titleTv != null && rawTitle.isNotEmpty()) {
                val arrow = if (expanded) "▾" else "▸"
                titleTv.text = "$arrow$rawTitle"
            }
        }

        renderHeaderState(initiallyExpanded)
        header.setOnClickListener {
            val nextState = body.visibility != View.VISIBLE
            renderHeaderState(nextState)
        }
    }

    private fun openParentSettingsDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_parent_settings, null)

        bindCollapsible(view.findViewById(R.id.headerProtection), view.findViewById(R.id.bodyProtection), false)
        bindCollapsible(view.findViewById(R.id.headerAgeKeywords), view.findViewById(R.id.bodyAgeKeywords), false)
        bindCollapsible(view.findViewById(R.id.headerScreenTime), view.findViewById(R.id.bodyScreenTime), false)
        bindCollapsible(view.findViewById(R.id.headerShortcuts), view.findViewById(R.id.bodyShortcuts), false)
        bindCollapsible(view.findViewById(R.id.headerPins), view.findViewById(R.id.bodyPins), false)
        bindCollapsible(view.findViewById(R.id.headerAppearance), view.findViewById(R.id.bodyAppearance), false)

        val swProtection = view.findViewById<SwitchMaterial>(R.id.swProtectionEnabled)
        val swAds = view.findViewById<SwitchMaterial>(R.id.swBlockAds)
        val swPopups = view.findViewById<SwitchMaterial>(R.id.swBlockPopups)
        val swBlur = view.findViewById<SwitchMaterial>(R.id.swBlurInsteadOfHide)
        val swWhitelist = view.findViewById<SwitchMaterial>(R.id.swWhitelistOnly)
        val swUrlBar = view.findViewById<SwitchMaterial>(R.id.swShowUrlBar)
        val spinnerAge = view.findViewById<Spinner>(R.id.spinnerAge)
        val etSearchKeyword = view.findViewById<EditText>(R.id.
