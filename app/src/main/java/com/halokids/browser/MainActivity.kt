package com.halokids.browser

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
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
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
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.google.android.material.switchmaterial.SwitchMaterial
import java.io.ByteArrayInputStream
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private lateinit var settingsManager: SettingsManager
    private lateinit var config: HaloConfig

    private var headerStackContainer: View? = null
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
    private var headerToggleLockUntil = 0L
    private var lastStackHeight = 0
    private var isPageLoading = false
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var fullscreenContainer: FrameLayout? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private lateinit var fileChooserLauncher: ActivityResultLauncher<Intent>
    private var activePopupDialog: AlertDialog? = null
    private var activePopupWebView: WebView? = null

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val adShieldScript = """
(function(){
  try{
  if(window.__haloShield) return; window.__haloShield=1;
  if(/(^|\.)lecoinapprentissage\.netlify\.app$/i.test(location.hostname)) return;
  if(/(^|\.)senpai-stream\.works$/i.test(location.hostname)) return;
  function on(){try{return !window.HaloCfg||window.HaloCfg.adsOn();}catch(e){return true;}}
  var KW=/(f[ée]licitations|bonus|casino|jackpot|gagnez|vous avez gagn|you have won|€\s?\d|\d\s?€|retirer de l.argent|transf[ée]rer de l.argent|\bvpn\b|essai gratuit|free trial|plus de 18 ans|over 18|autoriser|allow notifications|activer les notifications|mise [àa] jour (requise|disponible)|virus|1xbet|betway|rencontres? |sexy|xxx|gift card|click allow|cliquez sur .?autoriser)/i;
  var SAFE=/(youtube\.com|youtube-nocookie\.com|vimeo\.com|dailymotion\.com)/i;
  try{window.open=function(){if(!on()){return null;}return null;};}catch(e){}
  try{if(window.Notification){Notification.requestPermission=function(){return Promise.resolve('denied');};}}catch(e){}
  document.addEventListener('click',function(ev){
    if(!on())return;
    var a=ev.target&&ev.target.closest?ev.target.closest('a'):null;
    if(a&&a.target==='_blank'&&a.hostname&&a.hostname!==location.hostname){ev.preventDefault();ev.stopPropagation();}
  },true);
  function cand(e,cs){
    var pos=cs.position;if(pos!=='fixed'&&pos!=='absolute'&&pos!=='sticky')return false;
    var z=parseInt(cs.zIndex,10)||0,r=e.getBoundingClientRect(),vw=innerWidth,vh=innerHeight;
    var w=Math.min(r.right,vw)-Math.max(r.left,0),h=Math.min(r.bottom,vh)-Math.max(r.top,0);
    if(w<=0||h<=0)return false;
    var big=w*h>0.2*vw*vh;
    return (pos==='fixed'&&(z>=100||big))||z>=1000||(big&&z>=10);
  }
  function hide(e){e.style.setProperty('display','none','important');e.setAttribute('data-halo-hidden','1');}
  function scan(){
    if(!on()||!document.body)return;
    var list=document.body.querySelectorAll('div,a,iframe,aside,section,ins,center,form'),hits=[],i;
    for(i=0;i<list.length;i++){
      var e=list[i];if(e.getAttribute('data-halo-hidden'))continue;
      var cs=getComputedStyle(e);
      if(cs.display==='none'||cs.visibility==='hidden'||cs.pointerEvents==='none')continue;
      var tag=e.tagName;
      if(tag==='IFRAME'){
        var src=e.src||'';
        if(cs.position==='fixed'&&(parseInt(cs.zIndex,10)||0)>=1000&&!SAFE.test(src))hits.push(e);
        continue;
      }
      if(!cand(e,cs))continue;
      var t=e.textContent||'';
      if(t.length<900&&KW.test(t)&&!e.querySelector('video')){hits.push(e);continue;}
      if(tag==='A'&&cs.position!=='sticky'){
        var r=e.getBoundingClientRect();
        if(r.width*r.height>0.6*innerWidth*innerHeight&&!t.trim())hits.push(e);
      }
    }
    for(i=0;i<hits.length;i++){
      var inner=false;
      for(var j=0;j<hits.length;j++){if(i!==j&&hits[i].contains(hits[j])){inner=true;break;}}
      if(!inner)hide(hits[i]);
    }
  }
  var tm=null;function later(){if(tm)return;tm=setTimeout(function(){tm=null;try{scan();}catch(e){}},400);}
  function start(){
    try{new MutationObserver(later).observe(document.documentElement,{childList:true,subtree:true});}catch(e){}
    setInterval(function(){try{scan();}catch(e){}},1500);later();
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',start);else start();
  }catch(e){}
})();
""".trimIndent()

    private val extraAdHosts = listOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "adservice.google",
        "popads.net", "popcash.net", "propellerads.com", "exoclick.com", "exosrv.com", "juicyads.com",
        "trafficjunky.net", "adsterra.com", "clickadu.com", "hilltopads.net", "onclickads.net",
        "admaven.com", "adcash.com", "mgid.com", "taboola.com", "outbrain.com", "revcontent.com",
        "yllix.com", "a-ads.com", "ad-maven.com", "pushnice.com", "pushwhy.com", "notix.io",
        "richpush.co", "adnxs.com", "criteo.com", "pubmatic.com", "rubiconproject.com", "openx.net",
        "smartadserver.com", "adform.net", "amazon-adsystem.com", "moatads.com", "bidgear.com",
        "ero-advertising.com", "tsyndicate.com", "realsrv.com",
        "betwinner", "1xbet", "melbet", "mostbet", "parimatch", "bet365", "casino"
    )

    private fun isExtraAdUrl(url: String): Boolean {
        val host = try { Uri.parse(url).host.orEmpty().lowercase() } catch (_: Exception) { "" }
        if (host.isEmpty()) return false
        return extraAdHosts.any { host.contains(it) }
    }

    private fun isSenpaiUrl(url: String?): Boolean {
        return url?.contains("senpai-stream.works", ignoreCase = true) == true
    }

    private fun baseDomain(host: String): String {
        val parts = host.lowercase().split(".").filter { it.isNotEmpty() }
        return if (parts.size <= 2) parts.joinToString(".") else parts.takeLast(2).joinToString(".")
    }

    private val ttsPolyfill = """
(function(){
  if(window.speechSynthesis||!window.HaloTTS) return;
  var cur={},n=0;
  function Utt(t){this.text=t==null?'':String(t);this.lang='';this.voice=null;this.rate=1;this.pitch=1;this.volume=1;
    this.onstart=null;this.onend=null;this.onerror=null;}
  window.__haloTts=function(id,ev){
    var u=cur[id];if(!u)return;
    if(ev==='start'){if(u.onstart)try{u.onstart({});}catch(e){}}
    else{delete cur[id];var f=ev==='error'?u.onerror:u.onend;if(f)try{f({});}catch(e){}}
  };
  window.speechSynthesis={
    speaking:false,pending:false,paused:false,onvoiceschanged:null,
    getVoices:function(){return [];},
    speak:function(u){var id='u'+(++n);cur[id]=u;
      try{window.HaloTTS.speak(id,u.text,u.lang||'',u.rate||1,u.pitch||1);}catch(e){window.__haloTts(id,'error');}},
    cancel:function(){try{window.HaloTTS.cancel();}catch(e){}},
    pause:function(){},resume:function(){},
    addEventListener:function(){},removeEventListener:function(){}
  };
  window.SpeechSynthesisUtterance=Utt;
})();
""".trimIndent()

    private fun jsEvt(id: String, ev: String) {
        runOnUiThread {
            webView.evaluateJavascript(
                "window.__haloTts&&window.__haloTts('${id.replace("'", "")}','$ev')", null
            )
        }
    }

    private fun setupTts() {
        tts = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { utteranceId?.let { jsEvt(it, "start") } }
            override fun onDone(utteranceId: String?) { utteranceId?.let { jsEvt(it, "end") } }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) { utteranceId?.let { jsEvt(it, "error") } }
            override fun onStop(utteranceId: String?, interrupted: Boolean) { utteranceId?.let { jsEvt(it, "end") } }
        })
    }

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
        setupTts()
        setupWebView()
        setupSmartHeader()
        setupListeners()
        refreshUiFromConfig()
        checkAccessRestrictionsOnStart()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (activePopupDialog?.isShowing == true) {
                    dismissPopupDialog()
                } else if (customView != null) {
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
                    showSmartHeader()
                    webView.goBack()
                } else if (webView.visibility == View.VISIBLE) {
                    showHome()
                } else {
                    finish()
                }
            }
        })
    }

    private fun dismissPopupDialog() {
        try {
            activePopupWebView?.stopLoading()
            activePopupWebView?.destroy()
        } catch (_: Exception) {
        }
        activePopupWebView = null
        try {
            activePopupDialog?.dismiss()
        } catch (_: Exception) {
        }
        activePopupDialog = null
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
        dismissPopupDialog()
        filePathCallback?.onReceiveValue(null)
        filePathCallback = null
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    private fun setSystemBarsHidden(hidden: Boolean) {
        try {
            if (Build.VERSION.SDK_INT >= 28) {
                val attrs = window.attributes
                attrs.layoutInDisplayCutoutMode = if (hidden) {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                } else {
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT
                }
                window.attributes = attrs
            }
        } catch (_: Exception) {
        }
        try {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (hidden) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        } catch (_: Exception) {
        }
    }

    private fun normalizeFullscreenContainerBounds(container: FrameLayout) {
        container.setPadding(0, 0, 0, 0)
        container.translationX = 0f
        container.translationY = 0f
        container.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        customView?.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    }

    private fun setupFullscreenContainer() {
        val root = window.decorView as? ViewGroup ?: return
        fullscreenContainer?.let { existing ->
            (existing.parent as? ViewGroup)?.removeView(existing)
        }
        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        try {
            root.addView(container)
            fullscreenContainer = container
        } catch (_: Exception) {
            fullscreenContainer = null
        }
    }

    private fun enterVideoFullscreen(view: View?, callback: WebChromeClient.CustomViewCallback?) {
        if (view == null) return
        if (customView != null) {
            try {
                callback?.onCustomViewHidden()
            } catch (_: Exception) {
            }
            return
        }
        val container = fullscreenContainer ?: return
        try {
            (view.parent as? ViewGroup)?.removeView(view)
            customView = view
            customViewCallback = callback
            headerStackContainer?.visibility = View.GONE
            container.removeAllViews()
            container.addView(
                view,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            normalizeFullscreenContainerBounds(container)
            container.visibility = View.VISIBLE
            container.bringToFront()
            setSystemBarsHidden(true)
        } catch (_: Exception) {
            customView = null
            customViewCallback = null
            setSystemBarsHidden(false)
            if (!isHeaderHidden) {
                headerStackContainer?.visibility = View.VISIBLE
            }
        }
    }

    private fun exitVideoFullscreen() {
        val currentCustomView = customView
        val currentCallback = customViewCallback
        if (currentCustomView == null && currentCallback == null) return

        customView = null
        customViewCallback = null
        setSystemBarsHidden(false)
        try {
            fullscreenContainer?.apply {
                setPadding(0, 0, 0, 0)
                translationX = 0f
                translationY = 0f
                removeAllViews()
                visibility = View.GONE
            }
            (currentCustomView?.parent as? ViewGroup)?.removeView(currentCustomView)
        } catch (_: Exception) {
        }
        if (!isHeaderHidden) {
            headerStackContainer?.visibility = View.VISIBLE
            headerStackContainer?.post { syncOverlayTopOffsets() }
        }
        try {
            currentCallback?.onCustomViewHidden()
        } catch (_: Exception) {
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (webView.visibility == View.VISIBLE && !isScreenLocked) {
            if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                setSystemBarsHidden(true)
                hideSmartHeader()
            } else if (customView == null) {
                setSystemBarsHidden(false)
                showSmartHeader()
            }
        }
        setupResponsiveGrid()
        headerStackContainer?.post {
            lastStackHeight = 0
            syncOverlayTopOffsets()
        }
        fullscreenContainer?.let { container ->
            if (container.visibility == View.VISIBLE || customView != null) {
                container.post {
                    try {
                        normalizeFullscreenContainerBounds(container)
                        setSystemBarsHidden(true)
                        container.requestLayout()
                        customView?.requestLayout()
                    } catch (_: Exception) {
                    }
                }
            }
        }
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
        headerStackContainer = findViewById(R.id.headerStackContainer)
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

    private fun syncOverlayTopOffsets() {
        val stack = headerStackContainer ?: return
        if (stack.visibility == View.VISIBLE && stack.height > 0) {
            lastStackHeight = stack.height
        }
        if (webView.parent is LinearLayout) return

        val visibleHeight = if (stack.visibility == View.VISIBLE) lastStackHeight else 0
        val dp16 = (16 * resources.displayMetrics.density).toInt()
        val dp24 = (24 * resources.displayMetrics.density).toInt()

        homeContainer.setPadding(dp16, visibleHeight + dp16, dp16, dp16)
        blockedOverlay.setPadding(dp24, visibleHeight + dp24, dp24, dp24)

        val lp = webView.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        if (lp.topMargin != visibleHeight) {
            lp.topMargin = visibleHeight
            webView.layoutParams = lp
        }
    }

    private fun setupSmartHeader() {
        headerStackContainer?.post { syncOverlayTopOffsets() }
        webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            if (webView.visibility != View.VISIBLE || isScreenLocked) return@setOnScrollChangeListener
            if (System.currentTimeMillis() < headerToggleLockUntil) return@setOnScrollChangeListener
            val dy = scrollY - oldScrollY
            if (abs(dy) < 24 && scrollY > 24) return@setOnScrollChangeListener
            if (scrollY <= 24 || dy < -24) {
                if (isHeaderHidden) showSmartHeader()
            } else if (dy > 24 && scrollY > 120) {
                if (!isHeaderHidden) hideSmartHeader()
            }
        }
    }

    private fun hideSmartHeader() {
        val stack = headerStackContainer ?: return
        if (stack.height > 0) lastStackHeight = stack.height
        isHeaderHidden = true
        headerToggleLockUntil = System.currentTimeMillis() + 350L
        stack.animate().cancel()
        stack.translationY = 0f
        stack.visibility = View.GONE
        syncOverlayTopOffsets()
    }

    private fun showSmartHeader() {
        val stack = headerStackContainer ?: return
        val wasHidden = isHeaderHidden || stack.visibility != View.VISIBLE
        isHeaderHidden = false
        if (wasHidden) headerToggleLockUntil = System.currentTimeMillis() + 350L
        stack.animate().cancel()
        stack.translationY = 0f
        stack.visibility = View.VISIBLE
        topHeaderContainer?.visibility = View.VISIBLE
        urlBarContainer.visibility = if (config.showUrlBar) View.VISIBLE else View.GONE
        syncOverlayTopOffsets()
        stack.post { syncOverlayTopOffsets() }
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

        val defaultUa = settings.userAgentString.orEmpty()
        if (defaultUa.contains("; wv")) {
            settings.userAgentString = defaultUa.replace("; wv", "")
        }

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

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun speak(id: String, text: String, lang: String, rate: Float, pitch: Float) {
                val engine = tts
                if (engine == null || !ttsReady || text.isBlank()) { jsEvt(id, "error"); return }
                try {
                    if (lang.isNotBlank()) engine.language = Locale.forLanguageTag(lang)
                    engine.setSpeechRate(rate.coerceIn(0.3f, 2.0f))
                    engine.setPitch(pitch.coerceIn(0.5f, 2.0f))
                    engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
                } catch (_: Exception) { jsEvt(id, "error") }
            }

            @JavascriptInterface
            fun cancel() { try { tts?.stop() } catch (_: Exception) {} }
        }, "HaloTTS")

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun adsOn(): Boolean = config.protectionEnabled && config.blockAds
        }, "HaloCfg")

        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            try {
                WebViewCompat.addDocumentStartJavaScript(webView, ttsPolyfill, setOf("*"))
            } catch (_: Exception) {
            }
            if (config.protectionEnabled && config.blockAds) {
                try {
                    WebViewCompat.addDocumentStartJavaScript(webView, adShieldScript, setOf("*"))
                } catch (_: Exception) {
                }
            }
        }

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
                val transport = resultMsg?.obj as? WebView.WebViewTransport
                if (transport != null && view != null) {
                    dismissPopupDialog()
                    val originUrl = view.url.orEmpty()
                    val originHost = try { Uri.parse(originUrl).host.orEmpty().lowercase() } catch (_: Exception) { "" }
                    var promotedToMain = false
                    val handler = Handler(Looper.getMainLooper())

                    val popupWebView = WebView(view.context).apply {
                        @Suppress("SetJavaScriptEnabled")
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        val ua = settings.userAgentString.orEmpty()
                        if (ua.contains("; wv")) {
                            settings.userAgentString = ua.replace("; wv", "")
                        }
                        webViewClient = object : WebViewClient() {
                            private fun maybePromote(target: String?): Boolean {
                                if (promotedToMain || target.isNullOrBlank()) return false
                                val targetHost = try { Uri.parse(target).host.orEmpty().lowercase() } catch (_: Exception) { "" }
                                val sameSite = originHost.isNotEmpty() && targetHost.isNotEmpty() &&
                                    baseDomain(originHost) == baseDomain(targetHost)
                                if (sameSite) {
                                    promotedToMain = true
                                    handler.post {
                                        dismissPopupDialog()
                                        etUrl.setText(target)
                                        view.loadUrl(target)
                                    }
                                    return true
                                }
                                return false
                            }

                            override fun shouldOverrideUrlLoading(v: WebView?, req: WebResourceRequest?): Boolean {
                                val target = req?.url?.toString().orEmpty()
                                if (maybePromote(target)) return true
                                if (target.startsWith("http://") || target.startsWith("https://")) {
                                    v?.loadUrl(target)
                                }
                                return true
                            }

                            override fun onPageStarted(v: WebView?, url: String?, favicon: Bitmap?) {
                                super.onPageStarted(v, url, favicon)
                                maybePromote(url)
                            }

                            override fun onPageFinished(v: WebView?, url: String?) {
                                super.onPageFinished(v, url)
                                maybePromote(url)
                            }
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onCloseWindow(window: WebView?) {
                                dismissPopupDialog()
                            }
                        }
                    }

                    val dialog = androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("Fenêtre publicitaire")
                        .setView(popupWebView)
                        .setNeutralButton("Ouvrir ici") { _, _ ->
                            val currentTarget = activePopupWebView?.url
                            dismissPopupDialog()
                            if (!currentTarget.isNullOrBlank()) {
                                etUrl.setText(currentTarget)
                                view.loadUrl(currentTarget)
                            }
                        }
                        .setPositiveButton("Fermer et continuer") { _, _ ->
                            dismissPopupDialog()
                        }
                        .setOnCancelListener {
                            dismissPopupDialog()
                        }
                        .create()

                    activePopupWebView = popupWebView
                    activePopupDialog = dialog
                    dialog.show()

                    transport.webView = popupWebView
                    resultMsg.sendToTarget()
                    return true
                }
                return super.onCreateWindow(view, isDialog, isUserGesture, resultMsg)
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val url = request?.url?.toString() ?: return super.shouldInterceptRequest(view, request)
                if (config.protectionEnabled && config.blockAds && (AdAndContentFilter.isAdUrl(url) || isExtraAdUrl(url))) {
                    runOnUiThread { incrementBlockedCount() }
                    return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val targetUrl = request?.url?.toString() ?: return false
                if (config.protectionEnabled && config.blockPopups && request.isForMainFrame &&
                    !request.hasGesture() && !request.isRedirect
                ) {
                    val fromHost = try { Uri.parse(view?.url.orEmpty()).host.orEmpty() } catch (_: Exception) { "" }
                    val toHost = request.url.host.orEmpty()
                    if (fromHost.isNotEmpty() && toHost.isNotEmpty() && baseDomain(fromHost) != baseDomain(toHost)) {
                        incrementBlockedCount()
                        return true
                    }
                }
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
                showSmartHeader()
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
        webView.evaluateJavascript(ttsPolyfill, null)
        if (config.protectionEnabled && config.blockAds && !isSenpaiUrl(webView.url)) {
            webView.evaluateJavascript(adShieldScript, null)
        }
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
        showSmartHeader()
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
        syncOverlayTopOffsets()
        webView.onResume()
        webView.resumeTimers()
        etUrl.setText(formattedUrl)
        webView.loadUrl(formattedUrl)
        webView.postInvalidateOnAnimation()
    }

    private fun showHome() {
        exitVideoFullscreen()
        setSystemBarsHidden(false)
        showSmartHeader()
        wasBrowsingBeforeLock = false
        webView.stopLoading()
        isPageLoading = false
        progressBar.visibility = View.GONE
        btnReloadStop.contentDescription = getString(R.string.btn_reload)
        webView.setPadding(0, 0, 0, 0)
        webView.visibility = View.GONE
        blockedOverlay.visibility = View.GONE
        homeContainer.visibility = View.VISIBLE
        syncOverlayTopOffsets()
        etUrl.setText("")
        refreshUiFromConfig()
    }

    private fun resumeActiveSessionAfterUnlock() {
        showSmartHeader()
        if (wasBrowsingBeforeLock && !webView.url.isNullOrBlank()) {
            wasBrowsingBeforeLock = false
            blockedOverlay.visibility = View.GONE
            homeContainer.visibility = View.GONE
            webView.visibility = View.VISIBLE
            syncOverlayTopOffsets()
            webView.onResume()
            refreshUiFromConfig()
            webView.postInvalidateOnAnimation()
        } else {
            showHome()
        }
    }

    private fun showBlockedPage(reason: String) {
        exitVideoFullscreen()
        showSmartHeader()
        wasBrowsingBeforeLock = false
        webView.stopLoading()
        isPageLoading = false
        progressBar.visibility = View.GONE
        btnReloadStop.contentDescription = getString(R.string.btn_reload)
        webView.setPadding(0, 0, 0, 0)
        webView.visibility = View.GONE
        homeContainer.visibility = View.GONE
        blockedOverlay.visibility = View.VISIBLE
        syncOverlayTopOffsets()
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
        showSmartHeader()
        if (webView.visibility == View.VISIBLE && !webView.url.isNullOrBlank()) {
            wasBrowsingBeforeLock = true
            webView.onPause()
        }
        isPageLoading = false
        progressBar.visibility = View.GONE
        webView.setPadding(0, 0, 0, 0)
        webView.visibility = View.GONE
        homeContainer.visibility = View.GONE
        blockedOverlay.visibility = View.VISIBLE
        syncOverlayTopOffsets()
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
            headerStackContainer?.post { syncOverlayTopOffsets() }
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
                titleTv.text = "$arrow  $rawTitle"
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
        val etSearchKeyword = view.findViewById<EditText>(R.id.etSearchKeyword)
        val btnDeleteMatchedKeyword = view.findViewById<Button>(R.id.btnDeleteMatchedKeyword)
        val tvKeywordMatchPreview = view.findViewById<TextView>(R.id.tvKeywordMatchPreview)
        val etKeywords = view.findViewById<EditText>(R.id.etKeywords)
        val swPauseNavigation = view.findViewById<SwitchMaterial>(R.id.swPauseNavigation)
        val swScreenTimeEnabled = view.findViewById<SwitchMaterial>(R.id.swScreenTimeEnabled)
        val npScreenHours = view.findViewById<NumberPicker>(R.id.npScreenHours)
        val npScreenMinutes = view.findViewById<NumberPicker>(R.id.npScreenMinutes)
        val swCurfewEnabled = view.findViewById<SwitchMaterial>(R.id.swCurfewEnabled)
        val btnCurfewStart = view.findViewById<Button>(R.id.btnCurfewStart)
        val btnCurfewEnd = view.findViewById<Button>(R.id.btnCurfewEnd)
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
        swPauseNavigation.isChecked = config.navigationPaused
        swScreenTimeEnabled.isChecked = config.screenTimeEnabled
        swCurfewEnabled.isChecked = config.curfewEnabled

        var selectedCurfewStart = config.curfewStartMinutes
        var selectedCurfewEnd = config.curfewEndMinutes
        btnCurfewStart.text = "${getString(R.string.label_curfew_start)}\n${formatMinutesAsClock(selectedCurfewStart)}"
        btnCurfewEnd.text = "${getString(R.string.label_curfew_end)}\n${formatMinutesAsClock(selectedCurfewEnd)}"

        btnCurfewStart.setOnClickListener {
            TimePickerDialog(this, { _, hour, minute ->
                selectedCurfewStart = hour * 60 + minute
                btnCurfewStart.text = "${getString(R.string.label_curfew_start)}\n${formatMinutesAsClock(selectedCurfewStart)}"
            }, selectedCurfewStart / 60, selectedCurfewStart % 60, true).show()
        }

        btnCurfewEnd.setOnClickListener {
            TimePickerDialog(this, { _, hour, minute ->
                selectedCurfewEnd = hour * 60 + minute
                btnCurfewEnd.text = "${getString(R.string.label_curfew_end)}\n${formatMinutesAsClock(selectedCurfewEnd)}"
            }, selectedCurfewEnd / 60, selectedCurfewEnd % 60, true).show()
        }

        npScreenHours.minValue = 0
        npScreenHours.maxValue = 12
        npScreenHours.wrapSelectorWheel = false
        npScreenHours.value = (config.dailyLimitMinutes / 60).coerceIn(0, 12)

        npScreenMinutes.minValue = 0
        npScreenMinutes.maxValue = 59
        npScreenMinutes.wrapSelectorWheel = true
        npScreenMinutes.value = (config.dailyLimitMinutes % 60).coerceIn(0, 59)

        spinnerAge.adapter = createThemedSpinnerAdapter(HaloConfig.AGE_LABELS)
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
                tvKeywordMatchPreview.text = "(${list.size})"
                return
            }
            val matches = list.filter { it.lowercase().contains(query) }
            tvKeywordMatchPreview.text = if (matches.isEmpty()) {
                "0"
            } else {
                "(${matches.size}) ${matches.take(8).joinToString(", ")}"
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

        btnDeleteMatchedKeyword.setOnClickListener {
            val query = etSearchKeyword.text.toString().trim().lowercase()
            if (query.isEmpty()) return@setOnClickListener
            val list = currentKeywordsList()
            val removed = list.filter { it.lowercase().contains(query) }
            if (removed.isEmpty()) return@setOnClickListener
            list.removeAll { it.lowercase().contains(query) }
            etKeywords.setText(list.joinToString(", "))
            updateKeywordSearchPreview()
            Toast.makeText(this, "- ${removed.joinToString(", ")}", Toast.LENGTH_SHORT).show()
        }

        val themeKeys = listOf("dark", "light", "system")
        val themeLabels = listOf(
            getString(R.string.theme_dark),
            getString(R.string.theme_light),
            getString(R.string.theme_system)
        )
        spinnerTheme.adapter = createThemedSpinnerAdapter(themeLabels)
        spinnerTheme.setSelection(themeKeys.indexOf(config.themeMode).coerceAtLeast(0))

        val langKeys = HaloConfig.SUPPORTED_LANGUAGES.map { it.first }
        val langLabels = HaloConfig.SUPPORTED_LANGUAGES.map { it.second }
        spinnerLanguage.adapter = createThemedSpinnerAdapter(langLabels)
        val currentLangKey = config.languageCode.ifBlank { "system" }
        spinnerLanguage.setSelection(langKeys.indexOf(currentLangKey).coerceAtLeast(0))

        val currentShortcuts = config.shortcuts.toMutableList()
        btnAddShortcut.setOnClickListener {
            val name = etNewShortcutName.text.toString().trim()
            var url = etNewShortcutUrl.text.toString().trim()
            if (name.isNotEmpty() && url.isNotEmpty()) {
                if (!url.startsWith("http://") && !url.startsWith("https://")) {
                    url = "https://$url"
                }
                val newItem = ShortcutItem(name, url)
                currentShortcuts.add(newItem)
                config = config.copy(shortcuts = currentShortcuts.toList())
                settingsManager.saveConfig(config)
                refreshUiFromConfig()
                etNewShortcutName.setText("")
                etNewShortcutUrl.setText("")
                Toast.makeText(this, "+ $name", Toast.LENGTH_SHORT).show()
            }
        }

        btnExport.setOnClickListener {
            val json = settingsManager.toJsonString(config)
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("HaloKids Backup", json))
            Toast.makeText(this, getString(R.string.btn_export_backup), Toast.LENGTH_SHORT).show()
        }

        btnImport.setOnClickListener {
            val importInput = EditText(this).apply {
                hint = "JSON"
                minLines = 3
            }
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.btn_import_backup))
                .setView(importInput)
                .setPositiveButton(getString(R.string.btn_import_backup)) { _, _ ->
                    val pasted = importInput.text.toString().trim()
                    if (pasted.isNotEmpty()) {
                        config = settingsManager.parseJson(pasted)
                        settingsManager.saveConfig(config)
                        applyThemeAndLocale(config.themeMode, config.languageCode)
                        window.decorView.post { recreate() }
                    }
                }
                .setNegativeButton(getString(R.string.btn_cancel), null)
                .show()
        }

        androidx.appcompat.app.AlertDialog.Builder(this)
            .setView(view)
            .setPositiveButton(getString(R.string.btn_save)) { _, _ ->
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
                val selectedLang = langKeys.getOrElse(spinnerLanguage.selectedItemPosition) { "system" }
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
                    navigationPaused = swPauseNavigation.isChecked,
                    screenTimeEnabled = swScreenTimeEnabled.isChecked,
                    dailyLimitMinutes = totalMinutes,
                    curfewEnabled = swCurfewEnabled.isChecked,
                    curfewStartMinutes = selectedCurfewStart,
                    curfewEndMinutes = selectedCurfewEnd,
                    themeMode = selectedTheme,
                    languageCode = selectedLang,
                    keywords = parsedKeywords,
                    shortcuts = currentShortcuts.toList()
                )
                settingsManager.saveConfig(config)
                refreshUiFromConfig()
                checkAccessRestrictionsOnStart()

                Toast.makeText(this, getString(R.string.toast_settings_saved), Toast.LENGTH_SHORT).show()

                if (languageChanged || themeChanged) {
                    applyThemeAndLocale(config.themeMode, config.languageCode)
                    window.decorView.post { recreate() }
                } else if (webView.visibility == View.VISIBLE) {
                    webView.reload()
                }
            }
            .setNegativeButton(getString(R.string.btn_close), null)
            .show()
    }
}
