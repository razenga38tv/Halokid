package com.halokids.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.switchmaterial.SwitchMaterial
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var settingsManager: SettingsManager
    private lateinit var config: HaloConfig

    private lateinit var btnHome: Button
    private lateinit var tvShieldStatus: TextView
    private lateinit var btnParent: Button
    private lateinit var urlBarContainer: LinearLayout
    private lateinit var etUrl: EditText
    private lateinit var btnGo: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var homeContainer: LinearLayout
    private lateinit var tvBlockedStats: TextView
    private lateinit var rvShortcuts: RecyclerView
    private lateinit var webView: WebView
    private lateinit var blockedOverlay: LinearLayout
    private lateinit var tvBlockReason: TextView
    private lateinit var btnBackHomeFromBlock: Button

    private lateinit var shortcutAdapter: ShortcutAdapter
    private var blockedCounter = 0
    private val timerHandler = Handler(Looper.getMainLooper())
    private var isScreenLocked = false

    private val screenTimerRunnable = object : Runnable {
        override fun run() {
            if (config.screenTimeEnabled && !isScreenLocked) {
                config = config.copy(usedScreenMinutes = config.usedScreenMinutes + 1)
                settingsManager.saveConfig(config)
                refreshUiFromConfig()
                if (config.usedScreenMinutes >= config.dailyLimitMinutes) {
                    triggerScreenTimeLock()
                }
            }
            timerHandler.postDelayed(this, 60_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsManager = SettingsManager(this)
        config = settingsManager.loadConfig()

        applyThemeAndLocale(config.themeMode, config.languageCode)
        setContentView(R.layout.activity_main)

        bindViews()
        setupResponsiveGrid()
        setupWebView()
        setupListeners()
        refreshUiFromConfig()

        if (config.screenTimeEnabled && config.usedScreenMinutes >= config.dailyLimitMinutes) {
            triggerScreenTimeLock()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isScreenLocked) {
                    promptUnlockPin()
                } else if (blockedOverlay.visibility == View.VISIBLE) {
                    showHome()
                } else if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
                    webView.goBack()
                } else if (webView.visibility == View.VISIBLE) {
                    showHome()
                } else {
                    finish()
                }
            }
        })
    }

    override fun onResume() {
        super.onResume()
        timerHandler.removeCallbacks(screenTimerRunnable)
        timerHandler.postDelayed(screenTimerRunnable, 60_000L)
    }

    override fun onPause() {
        super.onPause()
        timerHandler.removeCallbacks(screenTimerRunnable)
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

        val locales = if (languageCode == "system") {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageCode)
        }
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != locales.toLanguageTags()) {
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }

    private fun bindViews() {
        btnHome = findViewById(R.id.btnHome)
        tvShieldStatus = findViewById(R.id.tvShieldStatus)
        btnParent = findViewById(R.id.btnParent)
        urlBarContainer = findViewById(R.id.urlBarContainer)
        etUrl = findViewById(R.id.etUrl)
        btnGo = findViewById(R.id.btnGo)
        progressBar = findViewById(R.id.progressBar)
        homeContainer = findViewById(R.id.homeContainer)
        tvBlockedStats = findViewById(R.id.tvBlockedStats)
        rvShortcuts = findViewById(R.id.rvShortcuts)
        webView = findViewById(R.id.webView)
        blockedOverlay = findViewById(R.id.blockedOverlay)
        tvBlockReason = findViewById(R.id.tvBlockReason)
        btnBackHomeFromBlock = findViewById(R.id.btnBackHomeFromBlock)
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
            onClick = { shortcut -> navigateTo(shortcut.url) },
            onLongClick = { position, shortcut ->
                promptSettingsPinThen {
                    AlertDialog.Builder(this)
                        .setTitle("Supprimer le raccourci ?")
                        .setMessage("Retirer « ${shortcut.name} » de l'accueil enfant ?")
                        .setPositiveButton("Supprimer") { _, _ ->
                            val updated = config.shortcuts.toMutableList().apply { removeAt(position) }
                            config = config.copy(shortcuts = updated)
                            settingsManager.saveConfig(config)
                            refreshUiFromConfig()
                        }
                        .setNegativeButton("Annuler", null)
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
                    incrementBlockedCount()
                    showBlockedPage("Mot-clé ou catégorie non autorisé détecté : « $matchedKeyword »")
                }
            }
        }, "HaloBridge")

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progressBar.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
                progressBar.progress = newProgress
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
                        Toast.makeText(this@MainActivity, "Pop-up bloquée par HaloKids", Toast.LENGTH_SHORT).show()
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
                    showBlockedPage("Ce site n'est pas dans la liste des favoris autorisés par les parents.")
                    return true
                }
                etUrl.setText(targetUrl)
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (url != null) etUrl.setText(url)
                injectHaloFilter()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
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
            if (webView.visibility == View.VISIBLE && webView.canGoBack()) {
                webView.goBack()
            } else {
                showHome()
            }
        }
        btnHome.setOnLongClickListener {
            showHome()
            true
        }

        btnBackHomeFromBlock.setOnClickListener { showHome() }

        btnGo.setOnClickListener {
            val raw = etUrl.text.toString().trim()
            if (raw.isNotEmpty()) navigateTo(raw)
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
            promptSettingsPinThen { openParentSettingsDialog() }
        }
    }

    private fun navigateTo(input: String) {
        if (isScreenLocked) {
            promptUnlockPin()
            return
        }
        val formattedUrl = when {
            input.startsWith("http://") || input.startsWith("https://") -> input
            input.contains(".") && !input.contains(" ") -> "https://$input"
            else -> "https://www.qwantjunior.com/?q=${input.replace(" ", "+")}"
        }

        if (config.protectionEnabled && config.whitelistOnly && !AdAndContentFilter.isUrlAllowedByWhitelist(formattedUrl, config.shortcuts)) {
            showBlockedPage("Seuls les sites favoris enregistrés sont autorisés.")
            return
        }

        blockedOverlay.visibility = View.GONE
        homeContainer.visibility = View.GONE
        webView.visibility = View.VISIBLE
        etUrl.setText(formattedUrl)
        webView.loadUrl(formattedUrl)
    }

    private fun showHome() {
        webView.stopLoading()
        webView.visibility = View.GONE
        blockedOverlay.visibility = View.GONE
        homeContainer.visibility = View.VISIBLE
        etUrl.setText("")
    }

    private fun showBlockedPage(reason: String) {
        webView.stopLoading()
        webView.visibility = View.GONE
        homeContainer.visibility = View.GONE
        blockedOverlay.visibility = View.VISIBLE
        tvBlockReason.text = reason
    }

    private fun incrementBlockedCount() {
        blockedCounter++
        tvBlockedStats.text = "Pubs et pop-ups bloqués : $blockedCounter"
    }

    private fun triggerScreenTimeLock() {
        isScreenLocked = true
        webView.stopLoading()
        webView.visibility = View.GONE
        homeContainer.visibility = View.GONE
        blockedOverlay.visibility = View.VISIBLE
        tvBlockReason.text = "Temps d'écran écoulé (${config.dailyLimitMinutes} min)."
        btnBackHomeFromBlock.text = "Déverrouiller (+10 min)"
        btnBackHomeFromBlock.setOnClickListener { promptUnlockPin() }
    }

    private fun promptUnlockPin() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "PIN de déverrouillage"
            setPadding(40, 30, 40, 30)
        }

        AlertDialog.Builder(this)
            .setTitle("Déverrouiller l'écran")
            .setMessage("Entrez le code PIN de déverrouillage :")
            .setView(input)
            .setPositiveButton("Valider (+10 min)") { _, _ ->
                if (input.text.toString() == config.unlockPin) {
                    isScreenLocked = false
                    config = config.copy(dailyLimitMinutes = config.dailyLimitMinutes + 10)
                    settingsManager.saveConfig(config)
                    btnBackHomeFromBlock.text = "Retour à l'accueil"
                    btnBackHomeFromBlock.setOnClickListener { showHome() }
                    refreshUiFromConfig()
                    showHome()
                } else {
                    Toast.makeText(this, "PIN de déverrouillage incorrect", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun refreshUiFromConfig() {
        val ageText = HaloConfig.AGE_LABELS.getOrElse(config.ageGroupIndex) { "9 – 11 ans" }.substringBefore(" (")
        val timeInfo = if (config.screenTimeEnabled) {
            " • ${config.usedScreenMinutes}/${config.dailyLimitMinutes}m"
        } else {
            ""
        }
        tvShieldStatus.text = if (config.protectionEnabled) {
            "Bouclier actif • $ageText$timeInfo"
        } else {
            "Protection en pause$timeInfo"
        }
        urlBarContainer.visibility = if (config.showUrlBar) View.VISIBLE else View.GONE
        shortcutAdapter.updateItems(config.shortcuts)
    }

    private fun promptSettingsPinThen(onSuccess: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "PIN Paramètres (défaut : 1234)"
            setPadding(40, 30, 40, 30)
        }

        AlertDialog.Builder(this)
            .setTitle("Paramètres Parents")
            .setMessage("Entrez le code PIN des paramètres :")
            .setView(input)
            .setPositiveButton("Valider") { _, _ ->
                if (input.text.toString() == config.settingsPin) {
                    onSuccess()
                } else {
                    Toast.makeText(this, "Code PIN incorrect", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun bindCollapsible(header: View, body: View, initiallyExpanded: Boolean = true) {
        body.visibility = if (initiallyExpanded) View.VISIBLE else View.GONE
        header.setOnClickListener {
            body.visibility = if (body.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
    }

    private fun openParentSettingsDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_parent_settings, null)

        bindCollapsible(view.findViewById(R.id.headerProtection), view.findViewById(R.id.bodyProtection), true)
        bindCollapsible(view.findViewById(R.id.headerAgeKeywords), view.findViewById(R.id.bodyAgeKeywords), true)
        bindCollapsible(view.findViewById(R.id.headerScreenTime), view.findViewById(R.id.bodyScreenTime), true)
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
        val etSearchKeyword = view.findViewById<EditText>(R.id.etSearchKeyword)
        val btnDeleteMatchedKeyword = view.findViewById<Button>(R.id.btnDeleteMatchedKeyword)
        val tvKeywordMatchPreview = view.findViewById<TextView>(R.id.tvKeywordMatchPreview)
        val etKeywords = view.findViewById<EditText>(R.id.etKeywords)
        val swScreenTimeEnabled = view.findViewById<SwitchMaterial>(R.id.swScreenTimeEnabled)
        val npScreenHours = view.findViewById<NumberPicker>(R.id.npScreenHours)
        val npScreenMinutes = view.findViewById<NumberPicker>(R.id.npScreenMinutes)
        val etNewShortcutName = view.findViewById<EditText>(R.id.etNewShortcutName)
        val etNewShortcutUrl = view.findViewById<EditText>(R.id.etNewShortcutUrl)
        val btnAddShortcut = view.findViewById<Button>(R.id.btnAddShortcut)
        val etNewPin = view.findViewById<EditText>(R.id.etNewPin)
        val etUnlockPin = view.findViewById<EditText>(R.id.etUnlockPin)
        val spinnerTheme = view.findViewById<Spinner>(R.id.spinnerTheme)
        val spinnerLanguage = view.findViewById<Spinner>(R.id.spinnerLanguage)
        val btnExport = view.findViewById<Button>(R.id.btnExportBackup)
        val btnImport = view.findViewById<Button>(R.id.btnImportBackup)

        swProtection.isChecked = config.protectionEnabled
        swAds.isChecked = config.blockAds
        swPopups.isChecked = config.blockPopups
        swBlur.isChecked = config.blurInsteadOfHide
        swWhitelist.isChecked = config.whitelistOnly
        swUrlBar.isChecked = config.showUrlBar
        swScreenTimeEnabled.isChecked = config.screenTimeEnabled

        npScreenHours.minValue = 0
        npScreenHours.maxValue = 12
        npScreenHours.wrapSelectorWheel = false
        npScreenHours.value = (config.dailyLimitMinutes / 60).coerceIn(0, 12)

        npScreenMinutes.minValue = 0
        npScreenMinutes.maxValue = 59
        npScreenMinutes.wrapSelectorWheel = true
        npScreenMinutes.value = (config.dailyLimitMinutes % 60).coerceIn(0, 59)

        val ageAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, HaloConfig.AGE_LABELS)
        spinnerAge.adapter = ageAdapter
        spinnerAge.setSelection(config.ageGroupIndex)

        var lastSelectedAge = config.ageGroupIndex
        spinnerAge.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, v: View?, position: Int, id: Long) {
                if (position != lastSelectedAge) {
                    lastSelectedAge = position
                    etKeywords.setText(HaloConfig.defaultKeywordsForAge(position).joinToString(", "))
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        etKeywords.setText(config.keywords.joinToString(", "))

        fun currentKeywordsList(): MutableList<String> {
            return etKeywords.text.toString()
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toMutableList()
        }

        fun updateKeywordSearchPreview() {
            val query = etSearchKeyword.text.toString().trim().lowercase()
            val list = currentKeywordsList()
            if (query.isEmpty()) {
                tvKeywordMatchPreview.text = "Total mots-clés : ${list.size}. Tape un mot pour filtrer."
                return
            }
            val matches = list.filter { it.lowercase().contains(query) }
            tvKeywordMatchPreview.text = if (matches.isEmpty()) {
                "Aucun mot trouvé pour « $query »"
            } else {
                "Correspondances (${matches.size}) : ${matches.take(8).joinToString(", ")}"
            }
        }

        updateKeywordSearchPreview()

        etSearchKeyword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                updateKeywordSearchPreview()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Suppression directe de toutes les correspondances trouvées par la recherche
        btnDeleteMatchedKeyword.setOnClickListener {
            val query = etSearchKeyword.text.toString().trim().lowercase()
            if (query.isEmpty()) {
                Toast.makeText(this, "Saisis d'abord un mot dans la recherche", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val list = currentKeywordsList()
            val removed = list.filter { it.lowercase().contains(query) }
            if (removed.isEmpty()) {
                Toast.makeText(this, "Aucun mot-clé correspondant à supprimer", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            list.removeAll { it.lowercase().contains(query) }
            etKeywords.setText(list.joinToString(", "))
            updateKeywordSearchPreview()
            Toast.makeText(this, "Supprimé : ${removed.joinToString(", ")}", Toast.LENGTH_SHORT).show()
        }

        val themeKeys = listOf("dark", "light", "system")
        val themeLabels = listOf("Thème : Sombre", "Thème : Clair", "Thème : Système")
        spinnerTheme.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, themeLabels)
        spinnerTheme.setSelection(themeKeys.indexOf(config.themeMode).coerceAtLeast(0))

        val langKeys = HaloConfig.SUPPORTED_LANGUAGES.map { it.first }
        val langLabels = HaloConfig.SUPPORTED_LANGUAGES.map { "Langue : ${it.second}" }
        spinnerLanguage.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, langLabels)
        spinnerLanguage.setSelection(langKeys.indexOf(config.languageCode).coerceAtLeast(0))

        val currentShortcuts = config.shortcuts.toMutableList()
        btnAddShortcut.setOnClickListener {
            val name = etNewShortcutName.text.toString().trim()
            var url = etNewShortcutUrl.text.toString().trim()
            if (name.isNotEmpty() && url.isNotEmpty()) {
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    url = "https://$url"
                }
                currentShortcuts.add(ShortcutItem(name, url))
                etNewShortcutName.setText("")
                etNewShortcutUrl.setText("")
                Toast.makeText(this, "Favori « $name » ajouté", Toast.LENGTH_SHORT).show()
            }
        }

        btnExport.setOnClickListener {
            val json = settingsManager.toJsonString(config)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("HaloKids Backup", json))
            Toast.makeText(this, "Sauvegarde copiée !", Toast.LENGTH_LONG).show()
        }

        btnImport.setOnClickListener {
            val importInput = EditText(this).apply {
                hint = "Collez votre sauvegarde JSON"
                minLines = 3
            }
            AlertDialog.Builder(this)
                .setTitle("Restaurer une sauvegarde")
                .setView(importInput)
                .setPositiveButton("Restaurer") { _, _ ->
                    val pasted = importInput.text.toString().trim()
                    if (pasted.isNotEmpty()) {
                        config = settingsManager.parseJson(pasted)
                        settingsManager.saveConfig(config)
                        applyThemeAndLocale(config.themeMode, config.languageCode)
                        refreshUiFromConfig()
                        Toast.makeText(this, "Réglages restaurés !", Toast.LENGTH_SHORT).show()
                    }
                }
                .setNegativeButton("Annuler", null)
                .show()
        }

        AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton("Enregistrer") { _, _ ->
                val parsedKeywords = etKeywords.text.toString()
                    .split(",")
                    .map { it.trim().lowercase() }
                    .filter { it.isNotEmpty() }
                    .distinct()

                val newSettingsPin = etNewPin.text.toString().trim()
                val updatedSettingsPin = if (newSettingsPin.length >= 4) newSettingsPin else config.settingsPin

                val newUnlockPin = etUnlockPin.text.toString().trim()
                val updatedUnlockPin = if (newUnlockPin.length >= 4) newUnlockPin else config.unlockPin

                val totalMinutes = (npScreenHours.value * 60 + npScreenMinutes.value).coerceAtLeast(5)
                val selectedTheme = themeKeys.getOrElse(spinnerTheme.selectedItemPosition) { "dark" }
                val selectedLang = langKeys.getOrElse(spinnerLanguage.selectedItemPosition) { "fr" }
                val languageChanged = selectedLang != config.languageCode
                val themeChanged = selectedTheme != config.themeMode

                config = config.copy(
                    settingsPin = updatedSettingsPin,
                    unlockPin = updatedUnlockPin,
                    ageGroupIndex = spinnerAge.selectedItemPosition,
                    protectionEnabled = swProtection.isChecked,
                    blockAds = swAds.isChecked,
                    blockPopups = swPopups.isChecked,
                    blurInsteadOfHide = swBlur.isChecked,
                    whitelistOnly = swWhitelist.isChecked,
                    showUrlBar = swUrlBar.isChecked,
                    screenTimeEnabled = swScreenTimeEnabled.isChecked,
                    dailyLimitMinutes = totalMinutes,
                    themeMode = selectedTheme,
                    languageCode = selectedLang,
                    keywords = parsedKeywords,
                    shortcuts = currentShortcuts
                )
                settingsManager.saveConfig(config)
                refreshUiFromConfig()

                if (languageChanged || themeChanged) {
                    applyThemeAndLocale(config.themeMode, config.languageCode)
                    recreate()
                } else if (webView.visibility == View.VISIBLE) {
                    webView.reload()
                }
                Toast.makeText(this, "Paramètres HaloKids enregistrés", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Fermer", null)
            .show()
    }
}
