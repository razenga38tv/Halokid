package com.halokids.browser

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Message
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        settingsManager = SettingsManager(this)
        config = settingsManager.loadConfig()

        bindViews()
        setupResponsiveGrid()
        setupWebView()
        setupListeners()
        refreshUiFromConfig()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (blockedOverlay.visibility == View.VISIBLE) {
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
                promptPinThen {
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
                    // Block external app intents (market://, intent://, etc.)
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
        btnHome.setOnClickListener { showHome() }
        btnBackHomeFromBlock.setOnClickListener { showHome() }

        btnGo.setOnClickListener {
            val raw = etUrl.text.toString().trim()
            if (raw.isNotEmpty()) {
                navigateTo(raw)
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
            promptPinThen { openParentSettingsDialog() }
        }
    }

    private fun navigateTo(input: String) {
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

    private fun refreshUiFromConfig() {
        val ageText = HaloConfig.AGE_LABELS.getOrElse(config.ageGroupIndex) { "9 – 11 ans" }.substringBefore(" (")
        tvShieldStatus.text = if (config.protectionEnabled) {
            "Bouclier actif • $ageText"
        } else {
            "Protection en pause"
        }
        urlBarContainer.visibility = if (config.showUrlBar) View.VISIBLE else View.GONE
        shortcutAdapter.updateItems(config.shortcuts)
    }

    private fun promptPinThen(onSuccess: () -> Unit) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "Code PIN (défaut : 1234)"
            setPadding(40, 30, 40, 30)
        }

        AlertDialog.Builder(this)
            .setTitle("Accès Parent sécurisé")
            .setMessage("Entrez votre code PIN parental :")
            .setView(input)
            .setPositiveButton("Valider") { _, _ ->
                if (input.text.toString() == config.pin) {
                    onSuccess()
                } else {
                    Toast.makeText(this, "Code PIN incorrect", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    private fun openParentSettingsDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_parent_settings, null)

        val swProtection = view.findViewById<SwitchMaterial>(R.id.swProtectionEnabled)
        val swAds = view.findViewById<SwitchMaterial>(R.id.swBlockAds)
        val swPopups = view.findViewById<SwitchMaterial>(R.id.swBlockPopups)
        val swBlur = view.findViewById<SwitchMaterial>(R.id.swBlurInsteadOfHide)
        val swWhitelist = view.findViewById<SwitchMaterial>(R.id.swWhitelistOnly)
        val swUrlBar = view.findViewById<SwitchMaterial>(R.id.swShowUrlBar)
        val spinnerAge = view.findViewById<Spinner>(R.id.spinnerAge)
        val etKeywords = view.findViewById<EditText>(R.id.etKeywords)
        val etNewShortcutName = view.findViewById<EditText>(R.id.etNewShortcutName)
        val etNewShortcutUrl = view.findViewById<EditText>(R.id.etNewShortcutUrl)
        val btnAddShortcut = view.findViewById<Button>(R.id.btnAddShortcut)
        val etNewPin = view.findViewById<EditText>(R.id.etNewPin)
        val btnExport = view.findViewById<Button>(R.id.btnExportBackup)
        val btnImport = view.findViewById<Button>(R.id.btnImportBackup)

        swProtection.isChecked = config.protectionEnabled
        swAds.isChecked = config.blockAds
        swPopups.isChecked = config.blockPopups
        swBlur.isChecked = config.blurInsteadOfHide
        swWhitelist.isChecked = config.whitelistOnly
        swUrlBar.isChecked = config.showUrlBar

        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, HaloConfig.AGE_LABELS)
        spinnerAge.adapter = adapter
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
                Toast.makeText(this, "Favori « $name » ajouté (pensez à enregistrer)", Toast.LENGTH_SHORT).show()
            }
        }

        btnExport.setOnClickListener {
            val json = settingsManager.toJsonString(config)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("HaloKids Backup", json))
            Toast.makeText(this, "Sauvegarde copiée dans le presse-papiers !", Toast.LENGTH_LONG).show()
        }

        btnImport.setOnClickListener {
            val importInput = EditText(this).apply {
                hint = "Collez ici votre sauvegarde JSON"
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

                val newPinText = etNewPin.text.toString().trim()
                val updatedPin = if (newPinText.length >= 4) newPinText else config.pin

                config = config.copy(
                    pin = updatedPin,
                    ageGroupIndex = spinnerAge.selectedItemPosition,
                    protectionEnabled = swProtection.isChecked,
                    blockAds = swAds.isChecked,
                    blockPopups = swPopups.isChecked,
                    blurInsteadOfHide = swBlur.isChecked,
                    whitelistOnly = swWhitelist.isChecked,
                    showUrlBar = swUrlBar.isChecked,
                    keywords = parsedKeywords,
                    shortcuts = currentShortcuts
                )
                settingsManager.saveConfig(config)
                refreshUiFromConfig()
                if (webView.visibility == View.VISIBLE) {
                    webView.reload()
                }
                Toast.makeText(this, "Paramètres HaloKids enregistrés", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Fermer", null)
            .show()
    }
}
