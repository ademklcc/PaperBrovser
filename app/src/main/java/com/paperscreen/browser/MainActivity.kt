package com.paperscreen.browser

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import androidx.core.content.FileProvider
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import java.io.File
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var swipeRefresh: SwipeRefreshLayout
    private lateinit var webContainer: FrameLayout
    private lateinit var urlInput: EditText
    private lateinit var statusText: TextView
    private lateinit var topChrome: LinearLayout
    private lateinit var btnTabs: Button
    private val tabs = mutableListOf<WebView>()
    private var activeTabIndex = 0
    private var isPaperScreenMode = true
    private var isAutoHideToolbar = true
    private var isDesktopMode = false
    private var defaultUserAgent: String? = null
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private var cameraPhotoUri: Uri? = null
    private val ytHandler = Handler(Looper.getMainLooper())
    private val ytWatchdogRunnable = object : Runnable {
        override fun run() {
            enforceYouTubeExpiry()
            ytHandler.postDelayed(this, 10_000L)
        }
    }

    private val qrLauncher = registerForActivityResult(ScanContract()) { result ->
        val contents = result.contents?.trim()
        if (!contents.isNullOrEmpty()) {
            navigateInput(contents)
        }
    }

    private val fileChooserLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uris: Array<Uri>? = if (result.resultCode == RESULT_OK) {
            when {
                result.data?.data != null -> arrayOf(result.data!!.data!!)
                cameraPhotoUri != null -> arrayOf(cameraPhotoUri!!)
                else -> null
            }
        } else {
            null
        }
        filePathCallback?.onReceiveValue(uris)
        filePathCallback = null
        cameraPhotoUri = null
    }

    private val webView: WebView
        get() = tabs[activeTabIndex]

    companion object {
        private const val HOME_URL = "file:///android_asset/home.html"
        private const val BLOCKED_URL = "file:///android_asset/blocked.html"
        const val PREFS_NAME = "paperscreen_prefs"
        const val KEY_HISTORY = "visit_history"
        const val KEY_SEARCHES = "search_queries"
        const val KEY_RECIPIENTS = "email_recipients"
        const val KEY_SMTP_USER = "smtp_user"
        const val KEY_SMTP_PASS = "smtp_pass"
        const val KEY_PAPER_MODE = "paper_mode"
        const val KEY_PARENT_PIN = "parent_pin"
        const val KEY_STRICT_MODE = "strict_whitelist_mode"
        const val KEY_WHITELIST = "whitelist_domains"
        const val KEY_BOOKMARKS = "user_bookmarks"
        const val KEY_CHILD_NAME = "child_full_name"
        const val KEY_ADBLOCK = "adblock_enabled"
        const val KEY_DIGEST_HOUR = "digest_hour"
        const val KEY_DIGEST_MINUTE = "digest_minute"
        const val KEY_AUTO_HIDE_TOOLBAR = "auto_hide_toolbar"
        const val KEY_DESKTOP_MODE = "desktop_mode"
        const val KEY_YT_UNLOCK_UNTIL = "yt_unlock_until_ms"
        const val KEY_YT_ALLOW_MIN = "yt_allow_duration_min"
        private const val DESKTOP_USER_AGENT = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        const val DEFAULT_RECIPIENTS = "ademklc@gmail.com, tugbaaklc@gmail.com"
        const val DEFAULT_WHITELIST = "google.com, eba.gov.tr, tr.wikipedia.org, en.wikipedia.org, khanacademy.org, tdk.gov.tr, tubitak.gov.tr"

        private val YOUTUBE_DOMAINS = setOf(
            "youtube.com", "youtu.be", "m.youtube.com", "music.youtube.com", "youtube-nocookie.com"
        )

        private val YOUTUBE_MEDIA_CDN_DOMAINS = setOf(
            "ytimg.com", "googlevideo.com", "ggpht.com"
        )

        private val LOCKED_SOCIAL_AND_ADULT_DOMAINS = setOf(

            "x.com", "twitter.com", "t.co",
            "tiktok.com", "vm.tiktok.com",
            "instagram.com", "instagr.am",
            "facebook.com", "fb.com", "fb.watch",
            "threads.net", "snapchat.com", "reddit.com",
            "twitch.tv", "pinterest.com", "discord.com",
            "izlesene.com", "dailymotion.com", "dai.ly", "vimeo.com",
            "rutube.ru", "vk.com", "vkvideo.ru", "ok.ru",
            "rumble.com", "bitchute.com", "odysee.com", "bilibili.com",
            "streamable.com", "coub.com", "kick.com", "dlive.tv", "trovo.live",
            "likee.video", "kwai.com", "snackvideo.com", "triller.co",
            "youku.com", "iqiyi.com", "tudou.com", "vidio.com", "9gag.com",
            "pornhub.com", "xvideos.com", "xnxx.com", "xhamster.com",
            "onlyfans.com", "redtube.com", "youporn.com", "chaturbate.com",
            "bet365.com", "1xbet.com", "nesine.com", "bilyoner.com"
        )

        private val BLOCKED_HOST_KEYWORDS = listOf(
            "porn", "xxx", "xvideo", "xnxx", "hentai", "casino", "bahis", "betting", "kumar",
            "slot", "poker", "rulet", "blackjack", "jackpot", "iddaa", "tombala", "aviator",
            "bonanza", "meritking", "pashabet", "holigan", "onwin", "matbet", "marsbahis",
            "sahabet", "tipobet", "betpas", "bets10", "mobilbahis", "tempobet", "youwin",
            "rexbet", "jetbahis", "intobet", "hovarda", "betroad", "cratosslot", "tarafbet",
            "fixbet", "betchip", "winbir", "sekabet", "pinup", "mostbet", "melbet", "parimatch",
            "pradabet", "grandpasha", "betturkey", "roobet",
            "izlesene", "dailymotion", "vimeo", "rutube", "bitchute",
            "odysee", "streamable", "filmizle", "diziizle", "hdfilm", "dizipal", "dizibox"
        )

        private val BET_DOMAIN_REGEX = Regex("(^|.*[^a-z])bet\\d*(\\.|$)|.*(bet\\d+)\\..*")
        private val SAFE_BET_WORDS = setOf("alphabet", "sorbet", "tibet", "tibetan", "diabetes")

        private val AD_AND_TRACKER_DOMAINS = hashSetOf(
            "doubleclick.net", "googlesyndication.com", "googleadservices.com",
            "adservice.google.com", "google-analytics.com", "googletagmanager.com",
            "pagead2.googlesyndication.com", "tpc.googlesyndication.com",
            "adnxs.com", "criteo.com", "taboola.com", "outbrain.com",
            "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com",
            "adform.net", "advertising.com", "amazon-adsystem.com", "moatads.com",
            "scorecardresearch.com", "quantserve.com", "mc.yandex.ru",
            "popads.net", "propellerads.com", "adsterra.com", "mgid.com",
            "revcontent.com", "hotjar.com", "clarity.ms", "ads.yahoo.com",
            "zedo.com", "bidswitch.net", "smartadserver.com", "yieldmo.com"
        )

        fun buildSmartReport(dateStr: String, childName: String, historyArr: JSONArray, searchArr: JSONArray): String {
            var visitedCount = 0
            var blockedCount = 0
            val blockedLines = mutableListOf<String>()
            val allLines = mutableListOf<String>()

            for (i in 0 until historyArr.length()) {
                val item = historyArr.getJSONObject(i)
                val time = item.optString("time", "")
                val status = item.optString("status", "ZİYARET")
                val url = item.optString("url", "")
                if (status == "ENGELLENDİ") {
                    blockedCount++
                    blockedLines.add("- [$time] $url")
                } else {
                    visitedCount++
                }
                allLines.add("${i + 1}. [$time] [$status] $url")
            }

            val sb = StringBuilder()
            sb.append("BAMBAM BROWSER — GÜN SONU EBEVEYN RAPORU ($dateStr)\n")
            if (childName.isNotEmpty()) {
                sb.append("Kullanıcı: $childName\n")
            }
            sb.append("==================================================\n")
            sb.append("ÖZET:\n")
            sb.append("- Ziyaret Edilen Sayfa: $visitedCount\n")
            sb.append("- Engellenen Deneme: $blockedCount\n")
            sb.append("- Google Arama Sayısı: ${searchArr.length()}\n\n")

            if (blockedLines.isNotEmpty()) {
                sb.append("DİKKAT — ENGELLENEN SİTE DENEMELERİ:\n")
                blockedLines.forEach { sb.append(it).append("\n") }
                sb.append("\n")
            }

            if (searchArr.length() > 0) {
                sb.append("GOOGLE'DA ARANAN KELİMELER:\n")
                for (i in 0 until searchArr.length()) {
                    val s = searchArr.getJSONObject(i)
                    sb.append("- [${s.optString("time", "")}] \"${s.optString("query", "")}\"\n")
                }
                sb.append("\n")
            }

            sb.append("TÜM ZİYARET GEÇMİŞİ:\n")
            if (allLines.isEmpty()) {
                sb.append("Kayıtlı site ziyareti yok.\n")
            } else {
                allLines.forEach { sb.append(it).append("\n") }
            }
            return sb.toString()
        }

        fun scheduleDailyDigest(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, DigestReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context,
                1001,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val hour = prefs.getInt(KEY_DIGEST_HOUR, 22)
            val minute = prefs.getInt(KEY_DIGEST_MINUTE, 0)
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                if (timeInMillis <= System.currentTimeMillis()) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val rootLayout: LinearLayout = findViewById(R.id.rootLayout)
        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_RECIPIENTS)) {
            prefs.edit().putString(KEY_RECIPIENTS, DEFAULT_RECIPIENTS).apply()
        }
        if (!prefs.contains(KEY_WHITELIST)) {
            prefs.edit().putString(KEY_WHITELIST, DEFAULT_WHITELIST).apply()
        }
        if (!prefs.contains(KEY_BOOKMARKS)) {
            val defaultBm = JSONArray().apply {
                put(JSONObject().apply { put("title", "Google Ana Sayfa"); put("url", HOME_URL) })
                put(JSONObject().apply { put("title", "EBA"); put("url", "https://www.eba.gov.tr") })
                put(JSONObject().apply { put("title", "Vikipedi (TR)"); put("url", "https://tr.wikipedia.org") })
                put(JSONObject().apply { put("title", "TDK Sözlük"); put("url", "https://sozluk.gov.tr") })
                put(JSONObject().apply { put("title", "TÜBİTAK Bilim Genç"); put("url", "https://bilimgenc.tubitak.gov.tr") })
            }
            prefs.edit().putString(KEY_BOOKMARKS, defaultBm.toString()).apply()
        }
        isPaperScreenMode = prefs.getBoolean(KEY_PAPER_MODE, true)
        isAutoHideToolbar = prefs.getBoolean(KEY_AUTO_HIDE_TOOLBAR, true)
        isDesktopMode = prefs.getBoolean(KEY_DESKTOP_MODE, false)

        scheduleDailyDigest(this)

        topChrome = findViewById(R.id.topChrome)
        swipeRefresh = findViewById(R.id.swipeRefresh)
        swipeRefresh.setColorSchemeColors(Color.parseColor("#181715"))
        swipeRefresh.setProgressBackgroundColorSchemeColor(Color.parseColor("#F8F6F1"))
        swipeRefresh.setOnRefreshListener {
            webView.reload()
        }
        swipeRefresh.setOnChildScrollUpCallback { _, _ ->
            webView.scrollY > 0
        }
        webContainer = findViewById(R.id.webContainer)
        urlInput = findViewById(R.id.urlInput)
        statusText = findViewById(R.id.statusText)
        btnTabs = findViewById(R.id.btnTabs)

        val btnLens: View = findViewById(R.id.btnLens)
        val btnGo: Button = findViewById(R.id.btnGo)
        val btnBack: View = findViewById(R.id.btnBack)
        val btnForward: View = findViewById(R.id.btnForward)
        val btnHome: View = findViewById(R.id.btnHome)
        val btnBookmarks: View = findViewById(R.id.btnBookmarks)
        val btnReload: View = findViewById(R.id.btnReload)
        val btnParentMenu: Button = findViewById(R.id.btnParentMenu)

        btnLens.setOnClickListener { openGoogleLensDialog() }
        val btnQr: View = findViewById(R.id.btnQr)
        btnQr.setOnClickListener {
            val options = ScanOptions().apply {
                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                setPrompt("BamBam QR Okuyucu — Kodu çerçeveye hizalayın")
                setCaptureActivity(PortraitCaptureActivity::class.java)
                setBeepEnabled(false)
                setOrientationLocked(true)
            }
            qrLauncher.launch(options)
        }
        btnTabs.setOnClickListener { showTabsDialog() }
        btnGo.setOnClickListener { navigateInput(urlInput.text.toString()) }
        btnBack.setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        btnForward.setOnClickListener { if (webView.canGoForward()) webView.goForward() }
        btnHome.setOnClickListener { webView.loadUrl(HOME_URL) }
        btnBookmarks.setOnClickListener { showBookmarksDialog() }
        btnReload.setOnClickListener { webView.reload() }
        btnParentMenu.setOnClickListener { showGeneralSettingsDialog() }

        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO || actionId == EditorInfo.IME_ACTION_DONE) {
                navigateInput(urlInput.text.toString())
                true
            } else {
                false
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) webView.goBack() else finish()
            }
        })

        val incomingUrl = intent?.dataString
        if (!incomingUrl.isNullOrBlank() && (incomingUrl.startsWith("http://") || incomingUrl.startsWith("https://"))) {
            createTab(HOME_URL)
            navigateInput(incomingUrl)
        } else {
            createTab(HOME_URL)
        }

        // Ask First & Last Name once on initial launch
        val childName = prefs.getString(KEY_CHILD_NAME, "") ?: ""
        if (childName.isEmpty()) {
            askChildNameOnce()
        } else if (intent?.getBooleanExtra("FOCUS_SEARCH", false) == true) {
            focusSearchBar()
        }
        ytHandler.postDelayed(ytWatchdogRunnable, 10_000L)
    }

    override fun onDestroy() {
        ytHandler.removeCallbacks(ytWatchdogRunnable)
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createTab(initialUrl: String) {
        val wv = WebView(this)
        wv.layoutParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        )
        wv.setBackgroundColor(Color.parseColor("#F2EFE9"))
        var lastTouchY = 0f
        var touchMovedDelta = 0f
        wv.setOnTouchListener { _, event ->
            if (!isAutoHideToolbar) {
                if (topChrome.visibility != View.VISIBLE) topChrome.visibility = View.VISIBLE
                return@setOnTouchListener false
            }
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchY = event.y
                    touchMovedDelta = 0f
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.y - lastTouchY
                    lastTouchY = event.y
                    touchMovedDelta += dy
                    if (touchMovedDelta < -45f && topChrome.visibility == View.VISIBLE) {
                        topChrome.visibility = View.GONE
                        touchMovedDelta = 0f
                    } else if (touchMovedDelta > 45f && topChrome.visibility != View.VISIBLE) {
                        topChrome.visibility = View.VISIBLE
                        touchMovedDelta = 0f
                    }
                }
            }
            false
        }
        wv.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            if (isAutoHideToolbar && scrollY <= 5 && topChrome.visibility != View.VISIBLE) {
                topChrome.visibility = View.VISIBLE
            }
        }
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            useWideViewPort = true
            loadWithOverviewMode = true
            textZoom = 100
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        }
        if (defaultUserAgent == null) {
            defaultUserAgent = wv.settings.userAgentString
        }
        applyDesktopModeToWebView(wv)
        wv.setDownloadListener { _, _, _, _, _ ->
            Toast.makeText(this, "Güvenlik nedeniyle dosya indirme engellidir.", Toast.LENGTH_SHORT).show()
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                this@MainActivity.filePathCallback?.onReceiveValue(null)
                this@MainActivity.filePathCallback = filePathCallback

                val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                var takePictureIntent: Intent? = null
                if (cameraIntent.resolveActivity(packageManager) != null) {
                    try {
                        val photoFile = File.createTempFile("bambam_lens_", ".jpg", cacheDir)
                        val photoUri = FileProvider.getUriForFile(
                            this@MainActivity,
                            "$packageName.fileprovider",
                            photoFile
                        )
                        cameraPhotoUri = photoUri
                        cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri)
                        takePictureIntent = cameraIntent
                    } catch (_: Exception) {
                        cameraPhotoUri = null
                    }
                }

                val galleryIntent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                val chooser = Intent(Intent.ACTION_CHOOSER).apply {
                    putExtra(Intent.EXTRA_INTENT, galleryIntent)
                    putExtra(Intent.EXTRA_TITLE, "Kamera veya Galeri Seç")
                    if (takePictureIntent != null) {
                        putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(takePictureIntent))
                    }
                }
                try {
                    fileChooserLauncher.launch(chooser)
                } catch (e: Exception) {
                    this@MainActivity.filePathCallback = null
                    cameraPhotoUri = null
                    return false
                }
                return true
            }
        }
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (url.startsWith("file:///android_asset/")) return false

                if (isBlockedOrRestrictedUrl(url)) {
                    logVisit(url, "ENGELLENDİ")
                    view?.loadUrl(BLOCKED_URL)
                    return true
                }

                val uri = Uri.parse(url)
                val host = (uri.host ?: "").lowercase(Locale.ROOT)
                if (host.contains("google.") && uri.path?.startsWith("/search") == true) {
                    val q = uri.getQueryParameter("q")
                    if (!q.isNullOrBlank()) logSearchQuery(q)
                    if (uri.getQueryParameter("safe") != "active") {
                        val safeUri = uri.buildUpon().appendQueryParameter("safe", "active").build().toString()
                        view?.loadUrl(safeUri)
                        return true
                    }
                }
                return false
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val url = request?.url?.toString() ?: return null
                if (!url.startsWith("file:///android_asset/")) {
                    if (isHardBlockedDomain(url) || isAdTrackerUrl(url)) {
                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                super.doUpdateVisitedHistory(view, url, isReload)
                applyResponsiveViewport(view)
                applyPaperScreenCss(view)
                applyAdBlockCss(view)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (view == webView) {
                    if (url != null && !url.startsWith("file:///android_asset/")) {
                        urlInput.setText(url)
                        statusText.text = "Yükleniyor: $url"
                    } else {
                        urlInput.setText("")
                    }
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                swipeRefresh.isRefreshing = false
                applyResponsiveViewport(view)
                applyPaperScreenCss(view)
                applyAdBlockCss(view)

                if (url != null && !url.startsWith("file:///android_asset/")) {
                    val host = (Uri.parse(url).host ?: "").lowercase(Locale.ROOT)
                    if (!host.contains("google.")) {
                        val contentCheckJs = "(function(){var t=(document.title+' '+(document.body?document.body.innerText.slice(0,2500):'')).toLowerCase();var hits=['canlı bahis','canlı casino','deneme bonusu','hoşgeldin bonusu','çevrim şartsız','freespin','slot oyunları','yatırım bonusu','betconstruct','sweet bonanza','gates of olympus','casino oyunları'];for(var i=0;i<hits.length;i++){if(t.indexOf(hits[i])!==-1)return hits[i];}return '';})();"
                        view?.evaluateJavascript(contentCheckJs) { matched ->
                            val clean = matched?.trim('"') ?: ""
                            if (clean.isNotEmpty()) {
                                logVisit(url, "ENGELLENDİ")
                                view.loadUrl(BLOCKED_URL)
                            }
                        }
                    }
                }

                if (url != null && !url.startsWith("file:///android_asset/")) {
                    logVisit(url, "ZİYARET")
                    if (view == webView) {
                        val modeTag = if (isPaperScreenMode) "PaperScreen E-Ink" else "Normal Mod"
                        statusText.text = "$modeTag: ${view.title ?: url}"
                    }
                } else if (view == webView) {
                    val modeTag = if (isPaperScreenMode) "PaperScreen E-Ink" else "Normal Mod"
                    statusText.text = "$modeTag • Çocuk Kalkanı Aktif"
                }
            }
        }

        tabs.add(wv)
        switchTab(tabs.size - 1)
        wv.loadUrl(initialUrl)
    }

    private fun switchTab(index: Int) {
        if (index !in tabs.indices) return
        activeTabIndex = index
        topChrome.visibility = View.VISIBLE
        webContainer.removeAllViews()
        webContainer.addView(tabs[activeTabIndex])
        btnTabs.text = "[${tabs.size}]"
        val curUrl = tabs[activeTabIndex].url ?: HOME_URL
        if (curUrl.startsWith("file:///android_asset/")) {
            urlInput.setText("")
            val modeTag = if (isPaperScreenMode) "PaperScreen E-Ink" else "Normal Mod"
            statusText.text = "$modeTag • Çocuk Kalkanı Aktif"
        } else {
            urlInput.setText(curUrl)
            val modeTag = if (isPaperScreenMode) "PaperScreen E-Ink" else "Normal Mod"
            statusText.text = "$modeTag: ${tabs[activeTabIndex].title ?: curUrl}"
        }
    }

    private fun closeTab(index: Int) {
        if (tabs.size <= 1) {
            tabs[0].loadUrl(HOME_URL)
            return
        }
        val removed = tabs.removeAt(index)
        removed.destroy()
        val nextIdx = (index - 1).coerceAtLeast(0).coerceAtMost(tabs.size - 1)
        switchTab(nextIdx)
    }

    private fun showTabsDialog() {
        val labels = tabs.mapIndexed { idx, wv ->
            val prefix = if (idx == activeTabIndex) "● " else "○ "
            val title = wv.title?.takeIf { it.isNotBlank() } ?: "Google Ana Sayfa"
            "$prefix${idx + 1}. $title"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Açık Sekmeler (${tabs.size})")
            .setItems(labels) { _, which ->
                switchTab(which)
            }
            .setPositiveButton("+ Yeni Sekme") { _, _ ->
                createTab(HOME_URL)
            }
            .setNeutralButton("Aktif Sekmeyi Kapat") { _, _ ->
                closeTab(activeTabIndex)
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun openGoogleLensDialog() {
        val options = arrayOf(
            "Google Lens Uygulamasını Aç",
            "Tarayıcıda Kamera / Görsel ile Ara"
        )
        AlertDialog.Builder(this)
            .setTitle("Google Lens")
            .setItems(options) { _, which ->
                if (which == 0) {
                    val candidates = listOfNotNull(
                        Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).setPackage("com.google.ar.lens"),
                        Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).setPackage("com.google.android.googlequicksearchbox"),
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com/")).setPackage("com.google.ar.lens"),
                        Intent().setComponent(ComponentName("com.google.android.googlequicksearchbox", "com.google.android.apps.search.lens.LensActivity")),
                        packageManager.getLaunchIntentForPackage("com.google.ar.lens"),
                        packageManager.getLaunchIntentForPackage("com.google.android.googlequicksearchbox")
                    )
                    var launched = false
                    for (intent in candidates) {
                        try {
                            if (intent.resolveActivity(packageManager) != null) {
                                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                startActivity(intent)
                                launched = true
                                break
                            }
                        } catch (_: Exception) {}
                    }
                    if (!launched) {
                        Toast.makeText(this, "Cihazda Google Lens uygulaması yok; tarayıcıda görsel arama açılıyor.", Toast.LENGTH_SHORT).show()
                        webView.loadUrl("https://images.google.com/")
                    }
                } else {
                    webView.loadUrl("https://images.google.com/")
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incomingUrl = intent.dataString
        if (!incomingUrl.isNullOrBlank() && (incomingUrl.startsWith("http://") || incomingUrl.startsWith("https://"))) {
            createTab(HOME_URL)
            navigateInput(incomingUrl)
        } else if (intent.getBooleanExtra("FOCUS_SEARCH", false)) {
            focusSearchBar()
        }
    }

    private fun focusSearchBar() {
        urlInput.requestFocus()
        urlInput.postDelayed({
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showSoftInput(urlInput, InputMethodManager.SHOW_IMPLICIT)
        }, 200)
    }

    private fun askChildNameOnce() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nameInput = EditText(this).apply {
            hint = "Adınız ve Soyadınız (örn. Ali Yılmaz)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
            addView(nameInput)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Hoş Geldiniz")
            .setMessage("Lütfen adınızı ve soyadınızı girin. Bu isim yalnızca bir kez sorulur ve gün sonu rapor başlıklarında görünür.")
            .setView(box)
            .setCancelable(false)
            .setPositiveButton("Kaydet", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val entered = nameInput.text.toString().trim()
                if (entered.length < 2) {
                    Toast.makeText(this, "Lütfen geçerli bir ad soyad girin.", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit().putString(KEY_CHILD_NAME, entered).apply()
                    dialog.dismiss()
                    Toast.makeText(this, "Kaydedildi: $entered", Toast.LENGTH_SHORT).show()
                }
            }
        }
        dialog.show()
    }

    private fun showBookmarksDialog() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_BOOKMARKS, "[]") ?: "[]")

        val titles = ArrayList<String>()
        val urls = ArrayList<String>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            titles.add("★ " + obj.optString("title", obj.optString("url", "")))
            urls.add(obj.optString("url", HOME_URL))
        }

        val currentUrl = webView.url ?: HOME_URL
        val currentTitle = (webView.title ?: currentUrl).take(35)

        val builder = AlertDialog.Builder(this)
            .setTitle("Sık Kullanılanlar")
            .setItems(titles.toTypedArray()) { _, which ->
                val target = urls[which]
                if (target.startsWith("file:///android_asset/")) {
                    webView.loadUrl(target)
                } else {
                    navigateInput(target)
                }
            }
            .setNegativeButton("Kapat", null)

        if (!currentUrl.startsWith("file:///android_asset/")) {
            builder.setPositiveButton("Bu Sayfayı Ekle") { _, _ ->
                if (isBlockedOrRestrictedUrl(currentUrl)) {
                    Toast.makeText(this, "Engelli siteler sık kullanılanlara eklenemez.", Toast.LENGTH_SHORT).show()
                } else {
                    val newObj = JSONObject().apply {
                        put("title", currentTitle)
                        put("url", currentUrl)
                    }
                    arr.put(newObj)
                    prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
                    Toast.makeText(this, "Sık kullanılanlara eklendi.", Toast.LENGTH_SHORT).show()
                }
            }
        }
        builder.show()
    }

    private fun isAdTrackerUrl(raw: String): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_ADBLOCK, true)) return false
        return try {
            val host = (Uri.parse(raw).host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            AD_AND_TRACKER_DOMAINS.any { host == it || host.endsWith(".$it") }
        } catch (e: Exception) {
            false
        }
    }

    private fun applyDesktopModeToWebView(view: WebView) {
        view.settings.userAgentString = if (isDesktopMode) DESKTOP_USER_AGENT else defaultUserAgent
        view.settings.useWideViewPort = true
        view.settings.loadWithOverviewMode = true
    }

    private fun applyResponsiveViewport(view: WebView?) {
        val desktopVpJs = if (isDesktopMode) {
            "var vp=document.querySelector('meta[name=viewport]');if(!vp&&document.head){vp=document.createElement('meta');vp.name='viewport';document.head.appendChild(vp);}if(vp){vp.setAttribute('content','width=1280, initial-scale=0.5, user-scalable=yes');}"
        } else {
            ""
        }
        val js = "(function(){$desktopVpJs var el=document.getElementById('paperscreen-responsive-style');if(!el){el=document.createElement('style');el.id='paperscreen-responsive-style';el.textContent='html,body{min-height:100% !important;} img,video,picture{max-width:100% !important;height:auto !important;}';document.head&&document.head.appendChild(el);}})();"
        view?.evaluateJavascript(js, null)
    }

    private fun applyAdBlockCss(view: WebView?) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ADBLOCK, true)
        val adCss = "ins.adsbygoogle, [id^=\"google_ads_\"], [class*=\"adsbygoogle\"], iframe[src*=\"doubleclick\"], iframe[src*=\"googlesyndication\"], .ad-banner, .ad-container, .advertisement, [data-ad-slot], [aria-label=\"Reklamlar\"], [aria-label=\"Ads\"] { display: none !important; }"
        val js = if (enabled) {
            "(function(){var el=document.getElementById('paperscreen-adblock-style');if(!el){el=document.createElement('style');el.id='paperscreen-adblock-style';document.head.appendChild(el);}el.textContent='$adCss';})();"
        } else {
            "(function(){var el=document.getElementById('paperscreen-adblock-style');if(el){el.remove();}})();"
        }
        view?.evaluateJavascript(js, null)
    }

    private fun applyPaperScreenCss(view: WebView?) {
        val paperCss = """
            html {
                background-color: #F2EFE9 !important;
                color: #181715 !important;
            }
            body {
                background-color: #F2EFE9 !important;
                background-image: radial-gradient(rgba(24, 23, 21, 0.045) 1px, transparent 0) !important;
                background-size: 6px 6px !important;
                color: #181715 !important;
                font-family: Georgia, 'Times New Roman', serif !important;
            }
            header, nav, main, section, article, aside, footer, div, span, p, li, ul, ol, table, tr, td, th, blockquote {
                background-color: transparent !important;
                background-image: none !important;
                color: #181715 !important;
                border-color: #22201D !important;
                text-shadow: none !important;
            }
            article, section, form, pre, code, .g, .MjjYud, .card, [role="listitem"] {
                background-color: #F8F6F1 !important;
            }
            h1, h2, h3, h4, h5, h6 {
                font-family: Georgia, 'Times New Roman', serif !important;
                color: #181715 !important;
            }
            a, a * {
                color: #181715 !important;
                text-decoration: underline !important;
            }
            input, textarea, select {
                background-color: #F8F6F1 !important;
                color: #181715 !important;
                border: 1.5px solid #22201D !important;
                font-family: monospace !important;
                box-shadow: 2px 2px 0 #22201D !important;
            }
            button, input[type="submit"], input[type="button"] {
                background-color: #181715 !important;
                color: #F8F6F1 !important;
                border: 1.5px solid #22201D !important;
                font-family: monospace !important;
                box-shadow: 2px 2px 0 #767166 !important;
            }
            img, video, picture, svg, canvas, iframe {
                filter: grayscale(100%) contrast(1.12) sepia(16%) !important;
            }
        """.trimIndent().replace("\n", " ").replace("'", "\\'")

        val js = if (isPaperScreenMode) {
            "(function(){var el=document.getElementById('paperscreen-eink-style');if(!el){el=document.createElement('style');el.id='paperscreen-eink-style';document.head.appendChild(el);}el.textContent='$paperCss';})();"
        } else {
            "(function(){var el=document.getElementById('paperscreen-eink-style');if(el){el.remove();}})();"
        }
        view?.evaluateJavascript(js, null)
    }

    private fun navigateInput(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return

        if (isBlockedOrRestrictedUrl(input)) {
            logVisit(input, "ENGELLENDİ")
            webView.loadUrl(BLOCKED_URL)
            return
        }

        val target = if (input.startsWith("http://") || input.startsWith("https://")) {
            input
        } else if (!input.contains(" ") && input.contains(".")) {
            "https://$input"
        } else {
            logSearchQuery(input)
            "https://www.google.com/search?safe=active&q=" + URLEncoder.encode(input, "UTF-8")
        }

        if (isBlockedOrRestrictedUrl(target)) {
            logVisit(target, "ENGELLENDİ")
            webView.loadUrl(BLOCKED_URL)
        } else {
            webView.loadUrl(target)
        }
    }

    private fun isYouTubeHost(host: String): Boolean {
        return YOUTUBE_DOMAINS.any { host == it || host.endsWith(".$it") }
    }

    private fun isYouTubeTemporarilyAllowed(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val unlockUntil = prefs.getLong(KEY_YT_UNLOCK_UNTIL, 0L)
        return System.currentTimeMillis() < unlockUntil
    }

    private fun getYouTubeRemainingMinutes(): Long {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val unlockUntil = prefs.getLong(KEY_YT_UNLOCK_UNTIL, 0L)
        val diff = unlockUntil - System.currentTimeMillis()
        if (diff <= 0L) return 0L
        return ((diff - 1L) / 60_000L) + 1L
    }

    private fun enforceYouTubeExpiry() {
        if (isYouTubeTemporarilyAllowed()) return
        for (tab in tabs) {
            val cur = tab.url ?: continue
            if (cur.startsWith("file:///android_asset/")) continue
            val host = (Uri.parse(cur).host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            if (isYouTubeHost(host)) {
                logVisit(cur, "ENGELLENDİ (YouTube Süresi Doldu)")
                tab.loadUrl(BLOCKED_URL)
                if (tab == webView) {
                    Toast.makeText(this, "YouTube izin süresi doldu.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun isHardBlockedDomain(raw: String): Boolean {
        return try {
            val normalized = if (raw.startsWith("http")) raw else "https://$raw"
            val host = (Uri.parse(normalized).host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            if (isYouTubeHost(host)) {
                return !isYouTubeTemporarilyAllowed()
            }
            if (LOCKED_SOCIAL_AND_ADULT_DOMAINS.any { host == it || host.endsWith(".$it") }) return true
            if (BLOCKED_HOST_KEYWORDS.any { host.contains(it) }) return true
            val mainLabel = host.split(".").firstOrNull() ?: ""
            if (mainLabel.isNotEmpty() && SAFE_BET_WORDS.none { mainLabel.contains(it) }) {
                if (BET_DOMAIN_REGEX.containsMatchIn(host) || mainLabel.endsWith("bet")) return true
            }
            false
        } catch (e: Exception) {
            false
        }
    }

    private fun isBlockedOrRestrictedUrl(raw: String): Boolean {
        if (isHardBlockedDomain(raw)) return true
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val strictMode = prefs.getBoolean(KEY_STRICT_MODE, false)
        if (!strictMode) return false

        return try {
            val normalized = if (raw.startsWith("http")) raw else "https://$raw"
            val host = (Uri.parse(normalized).host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            if (host.isEmpty()) return false
            if (isYouTubeTemporarilyAllowed() && (isYouTubeHost(host) || YOUTUBE_MEDIA_CDN_DOMAINS.any { host == it || host.endsWith(".$it") })) {
                return false
            }
            val whitelistRaw = prefs.getString(KEY_WHITELIST, DEFAULT_WHITELIST) ?: DEFAULT_WHITELIST
            val allowed = whitelistRaw.split(",").map { it.trim().lowercase(Locale.ROOT).removePrefix("www.") }.filter { it.isNotEmpty() }
            val isAllowed = allowed.any { host == it || host.endsWith(".$it") } || host.endsWith("gstatic.com") || host.endsWith("googleapis.com")
            !isAllowed
        } catch (e: Exception) {
            true
        }
    }

    private fun logVisit(url: String, status: String) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_HISTORY, "[]") ?: "[]")
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale("tr", "TR")).format(Date())
        val obj = JSONObject().apply {
            put("url", url)
            put("status", status)
            put("time", timeStr)
        }
        arr.put(obj)
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    private fun logSearchQuery(query: String) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val arr = JSONArray(prefs.getString(KEY_SEARCHES, "[]") ?: "[]")
        val timeStr = SimpleDateFormat("HH:mm:ss", Locale("tr", "TR")).format(Date())
        val obj = JSONObject().apply {
            put("query", query)
            put("time", timeStr)
        }
        arr.put(obj)
        prefs.edit().putString(KEY_SEARCHES, arr.toString()).apply()
    }

    private fun showGeneralSettingsDialog() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentAdBlock = prefs.getBoolean(KEY_ADBLOCK, true)
        val prevDesktop = isDesktopMode

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }

        val desktopCheck = CheckBox(this).apply {
            text = "Masaüstü Sitesi"
            isChecked = isDesktopMode
            textSize = 13f
        }
        val paperModeCheck = CheckBox(this).apply {
            text = "PaperScreen (E-INK) Modu (Kapalıysa Normal Mod)"
            isChecked = isPaperScreenMode
            textSize = 13f
        }
        val autoHideCheck = CheckBox(this).apply {
            text = "Kaydırırken Üst Çubuğu Otomatik Gizle"
            isChecked = isAutoHideToolbar
            textSize = 13f
        }
        val adBlockCheck = CheckBox(this).apply {
            text = "Reklam Engelleyici (AdBlock)"
            isChecked = currentAdBlock
            textSize = 13f
        }

        fun saveGeneralSettings() {
            isDesktopMode = desktopCheck.isChecked
            isPaperScreenMode = paperModeCheck.isChecked
            isAutoHideToolbar = autoHideCheck.isChecked
            prefs.edit()
                .putBoolean(KEY_DESKTOP_MODE, isDesktopMode)
                .putBoolean(KEY_PAPER_MODE, isPaperScreenMode)
                .putBoolean(KEY_AUTO_HIDE_TOOLBAR, isAutoHideToolbar)
                .putBoolean(KEY_ADBLOCK, adBlockCheck.isChecked)
                .apply()

            if (!isAutoHideToolbar) topChrome.visibility = View.VISIBLE
            tabs.forEach { applyDesktopModeToWebView(it) }
            applyPaperScreenCss(webView)
            applyAdBlockCss(webView)

            val curUrl = webView.url ?: HOME_URL
            val modeTag = if (isPaperScreenMode) "PaperScreen E-Ink" else "Normal Mod"
            statusText.text = if (curUrl.startsWith("file:///android_asset/")) {
                "$modeTag • Çocuk Kalkanı Aktif"
            } else {
                "$modeTag: ${webView.title ?: curUrl}"
            }

            if (prevDesktop != isDesktopMode && !curUrl.startsWith("file:///android_asset/")) {
                webView.reload()
            }
        }

        var dialogRef: AlertDialog? = null

        val addShortcutBtn = Button(this).apply {
            text = "➕ Telefona Ekle (Ana Ekran Kısayolu)"
            textSize = 13f
            setOnClickListener {
                saveGeneralSettings()
                dialogRef?.dismiss()
                showAddShortcutDialog()
            }
        }

        val parentalBtn = Button(this).apply {
            text = "🔒 Ebeveyn Kontrolü (Şifreli)"
            textSize = 13f
            setOnClickListener {
                saveGeneralSettings()
                dialogRef?.dismiss()
                requestParentPinThenOpenParentalControls()
            }
        }

        val spacer1 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 16)
        }
        val spacer2 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 16)
        }

        layout.addView(desktopCheck)
        layout.addView(paperModeCheck)
        layout.addView(autoHideCheck)
        layout.addView(adBlockCheck)
        layout.addView(spacer1)
        layout.addView(addShortcutBtn)
        layout.addView(spacer2)
        layout.addView(parentalBtn)

        val scroll = ScrollView(this).apply { addView(layout) }

        dialogRef = AlertDialog.Builder(this)
            .setTitle("Ayarlar")
            .setView(scroll)
            .setPositiveButton("Kaydet") { _, _ ->
                saveGeneralSettings()
                Toast.makeText(this, "Ayarlar uygulandı.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Kapat", null)
            .create()
        dialogRef.show()
    }

    private fun showAddShortcutDialog() {
        val currentUrl = webView.url ?: HOME_URL
        if (currentUrl.startsWith("file:///android_asset/")) {
            Toast.makeText(this, "Önce kısayol eklemek istediğiniz web sitesini açın.", Toast.LENGTH_SHORT).show()
            return
        }
        if (isBlockedOrRestrictedUrl(currentUrl)) {
            Toast.makeText(this, "Engelli siteler telefona eklenemez.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(this)) {
            Toast.makeText(this, "Telefon başlatıcısı ana ekran kısayolu eklemeyi desteklemiyor.", Toast.LENGTH_LONG).show()
            return
        }

        val defaultTitle = webView.title?.takeIf { it.isNotBlank() }
            ?: Uri.parse(currentUrl).host
            ?: "Web Sitesi"

        val titleInput = EditText(this).apply {
            setText(defaultTitle)
            hint = "Kısayol adı"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
            addView(titleInput)
        }

        AlertDialog.Builder(this)
            .setTitle("Telefona Ekle")
            .setMessage("Bu site telefonun ana ekranına kısayol olarak eklenecek:")
            .setView(box)
            .setPositiveButton("Ekle") { _, _ ->
                val label = titleInput.text.toString().trim().ifEmpty { defaultTitle }
                val shortcutIntent = Intent(this, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    data = Uri.parse(currentUrl)
                    setPackage(packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
                val favicon = webView.favicon
                val icon = if (favicon != null) {
                    IconCompat.createWithBitmap(favicon)
                } else {
                    IconCompat.createWithResource(this, R.mipmap.ic_launcher)
                }
                val shortcut = ShortcutInfoCompat.Builder(this, "web_${currentUrl.hashCode()}")
                    .setShortLabel(label.take(25))
                    .setLongLabel(label.take(50))
                    .setIcon(icon)
                    .setIntent(shortcutIntent)
                    .build()

                ShortcutManagerCompat.requestPinShortcut(this, shortcut, null)
                Toast.makeText(this, "Kısayol ana ekrana eklendi: $label", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun requestParentPinThenOpenParentalControls() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedPin = prefs.getString(KEY_PARENT_PIN, "") ?: ""

        val pinInput = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = if (savedPin.isEmpty()) "Yeni 4 haneli ebeveyn PIN'i belirleyin" else "Ebeveyn PIN'ini girin"
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 8)
            addView(pinInput)
        }

        AlertDialog.Builder(this)
            .setTitle(if (savedPin.isEmpty()) "Ebeveyn PIN Oluştur" else "Ebeveyn Kontrolü")
            .setMessage(if (savedPin.isEmpty()) "Ebeveyn kontrolü ayarları için 4 haneli bir PIN belirleyin." else "Devam etmek için ebeveyn PIN'ini girin.")
            .setView(container)
            .setPositiveButton("Devam") { _, _ ->
                val entered = pinInput.text.toString().trim()
                if (savedPin.isEmpty()) {
                    if (entered.length < 4) {
                        Toast.makeText(this, "PIN en az 4 haneli olmalıdır.", Toast.LENGTH_SHORT).show()
                    } else {
                        prefs.edit().putString(KEY_PARENT_PIN, entered).apply()
                        Toast.makeText(this, "Ebeveyn PIN'i kaydedildi.", Toast.LENGTH_SHORT).show()
                        showParentalControlsDialog()
                    }
                } else if (entered == savedPin) {
                    showParentalControlsDialog()
                } else {
                    Toast.makeText(this, "Hatalı PIN!", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("İptal", null)
            .show()
    }

    private fun showParentalControlsDialog() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentRecipients = prefs.getString(KEY_RECIPIENTS, DEFAULT_RECIPIENTS) ?: DEFAULT_RECIPIENTS
        val currentSmtpUser = prefs.getString(KEY_SMTP_USER, "") ?: ""
        val currentSmtpPass = prefs.getString(KEY_SMTP_PASS, "") ?: ""
        val currentStrict = prefs.getBoolean(KEY_STRICT_MODE, false)
        val currentWhitelist = prefs.getString(KEY_WHITELIST, DEFAULT_WHITELIST) ?: DEFAULT_WHITELIST
        val currentPin = prefs.getString(KEY_PARENT_PIN, "") ?: ""
        val currentChildName = prefs.getString(KEY_CHILD_NAME, "") ?: ""

        var selectedHour = prefs.getInt(KEY_DIGEST_HOUR, 22)
        var selectedMinute = prefs.getInt(KEY_DIGEST_MINUTE, 0)

        val historyArr = JSONArray(prefs.getString(KEY_HISTORY, "[]") ?: "[]")
        val searchArr = JSONArray(prefs.getString(KEY_SEARCHES, "[]") ?: "[]")

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }

        fun fmtTime(h: Int, m: Int): String = String.format(Locale.US, "%02d:%02d", h, m)

        val info = TextView(this).apply {
            text = "Ziyaret: ${historyArr.length()} • Arama: ${searchArr.length()}\n\nYouTube Süreli İzin:"
            textSize = 12f
        }

        val ytStatusText = TextView(this).apply {
            textSize = 12f
            text = if (isYouTubeTemporarilyAllowed()) {
                "Durum: İZİNLİ (${getYouTubeRemainingMinutes()} dk kaldı)"
            } else {
                "Durum: ENGELLİ"
            }
        }

        val ytMinField = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt(KEY_YT_ALLOW_MIN, 15).toString())
            hint = "Dakika"
            textSize = 12f
        }

        val ytPresetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        listOf(15, 30, 60).forEach { mins ->
            val pBtn = Button(this).apply {
                text = "${mins}dk"
                textSize = 11f
                setOnClickListener { ytMinField.setText(mins.toString()) }
            }
            ytPresetRow.addView(pBtn)
        }

        val ytActionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val ytAllowBtn = Button(this).apply {
            text = "▶ İzin Ver"
            textSize = 11f
            setOnClickListener {
                val mins = ytMinField.text.toString().trim().toIntOrNull()?.coerceIn(1, 360) ?: 15
                val until = System.currentTimeMillis() + mins * 60_000L
                prefs.edit()
                    .putInt(KEY_YT_ALLOW_MIN, mins)
                    .putLong(KEY_YT_UNLOCK_UNTIL, until)
                    .apply()
                ytStatusText.text = "Durum: İZİNLİ ($mins dk kaldı)"
                Toast.makeText(this@MainActivity, "YouTube $mins dakika için açıldı.", Toast.LENGTH_SHORT).show()
            }
        }
        val ytRevokeBtn = Button(this).apply {
            text = "⛔ İptal Et"
            textSize = 11f
            setOnClickListener {
                prefs.edit().putLong(KEY_YT_UNLOCK_UNTIL, 0L).apply()
                ytStatusText.text = "Durum: ENGELLİ"
                enforceYouTubeExpiry()
                Toast.makeText(this@MainActivity, "YouTube izni kapatıldı.", Toast.LENGTH_SHORT).show()
            }
        }
        ytActionRow.addView(ytAllowBtn)
        ytActionRow.addView(ytRevokeBtn)

        val ytDivider = TextView(this).apply {
            text = "\nEbeveyn Koruma ve Rapor Ayarları:"
            textSize = 12f
        }

        val strictCheck = CheckBox(this).apply {
            text = "Sıkı Mod (Sadece İzin Verilen Siteler)"
            isChecked = currentStrict
            textSize = 12f
        }
        val whitelistField = EditText(this).apply {
            setText(currentWhitelist)
            hint = "google.com, eba.gov.tr, ..."
            textSize = 11f
        }

        val timeBtn = Button(this).apply {
            text = "Mail Gönderim Saati: ${fmtTime(selectedHour, selectedMinute)} (Değiştir)"
            textSize = 12f
            setOnClickListener {
                TimePickerDialog(this@MainActivity, { _, h, m ->
                    selectedHour = h
                    selectedMinute = m
                    text = "Mail Gönderim Saati: ${fmtTime(selectedHour, selectedMinute)} (Değiştir)"
                }, selectedHour, selectedMinute, true).show()
            }
        }

        val nameLabel = TextView(this).apply {
            text = "\nKullanıcı Adı Soyadı:"
            textSize = 12f
        }
        val childNameField = EditText(this).apply {
            setText(currentChildName)
            textSize = 12f
        }
        val recLabel = TextView(this).apply {
            text = "\nAlıcılar:"
            textSize = 12f
        }
        val emailField = EditText(this).apply {
            setText(currentRecipients)
            textSize = 12f
        }
        val smtpLabel = TextView(this).apply {
            text = "\nOnaysız Otomatik Gönderim (Gmail SMTP):"
            textSize = 12f
        }
        val smtpUserField = EditText(this).apply {
            setText(currentSmtpUser)
            hint = "gonderici@gmail.com"
            textSize = 12f
        }
        val smtpPassField = EditText(this).apply {
            setText(currentSmtpPass)
            hint = "Gmail Uygulama Şifresi (16 hane)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            textSize = 12f
        }
        val pinLabel = TextView(this).apply {
            text = "\nEbeveyn PIN'i:"
            textSize = 12f
        }
        val pinField = EditText(this).apply {
            setText(currentPin)
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            textSize = 12f
        }

        layout.addView(info)
        layout.addView(ytStatusText)
        layout.addView(ytMinField)
        layout.addView(ytPresetRow)
        layout.addView(ytActionRow)
        layout.addView(ytDivider)
        layout.addView(strictCheck)
        layout.addView(whitelistField)
        layout.addView(timeBtn)
        layout.addView(nameLabel)
        layout.addView(childNameField)
        layout.addView(recLabel)
        layout.addView(emailField)
        layout.addView(smtpLabel)
        layout.addView(smtpUserField)
        layout.addView(smtpPassField)
        layout.addView(pinLabel)
        layout.addView(pinField)

        val scroll = ScrollView(this).apply { addView(layout) }

        fun saveParental() {
            val newPin = pinField.text.toString().trim()
            prefs.edit()
                .putBoolean(KEY_STRICT_MODE, strictCheck.isChecked)
                .putString(KEY_WHITELIST, whitelistField.text.toString().trim())
                .putInt(KEY_DIGEST_HOUR, selectedHour)
                .putInt(KEY_DIGEST_MINUTE, selectedMinute)
                .putString(KEY_CHILD_NAME, childNameField.text.toString().trim())
                .putString(KEY_RECIPIENTS, emailField.text.toString().trim())
                .putString(KEY_SMTP_USER, smtpUserField.text.toString().trim())
                .putString(KEY_SMTP_PASS, smtpPassField.text.toString().trim())
                .apply {
                    if (newPin.length >= 4) putString(KEY_PARENT_PIN, newPin)
                }
                .apply()

            scheduleDailyDigest(this@MainActivity)
        }

        AlertDialog.Builder(this)
            .setTitle("Ebeveyn Kontrolü")
            .setView(scroll)
            .setPositiveButton("Şimdi Mail Gönder") { _, _ ->
                saveParental()
                sendSilentOrFallback(
                    smtpUserField.text.toString().trim(),
                    smtpPassField.text.toString().trim(),
                    emailField.text.toString().trim(),
                    childNameField.text.toString().trim(),
                    historyArr,
                    searchArr
                )
            }
            .setNeutralButton("Kaydet") { _, _ ->
                saveParental()
                Toast.makeText(this, "Ebeveyn ayarları kaydedildi (${fmtTime(selectedHour, selectedMinute)}).", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun sendSilentOrFallback(
        sender: String,
        pass: String,
        recipientsRaw: String,
        childName: String,
        historyArr: JSONArray,
        searchArr: JSONArray
    ) {
        val recipients = recipientsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (recipients.isEmpty()) {
            Toast.makeText(this, "Alıcı adresi boş olamaz.", Toast.LENGTH_SHORT).show()
            return
        }
        val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(Date())
        val nameTag = if (childName.isNotEmpty()) "$childName - " else ""
        val subject = "BamBam Gün Sonu Raporu - ${nameTag}$dateStr"
        val body = buildSmartReport(dateStr, childName, historyArr, searchArr)

        if (sender.isNotEmpty() && pass.isNotEmpty()) {
            Toast.makeText(this, "Arka planda mail gönderiliyor...", Toast.LENGTH_SHORT).show()
            Thread {
                val res = SmtpSender.sendGmailSsl(sender, pass, recipients, subject, body)
                runOnUiThread {
                    if (res.isSuccess) {
                        Toast.makeText(this, "Mail başarıyla gönderildi!", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(this, "SMTP Hatası: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        } else {
            Toast.makeText(this, "Onaysız gönderim için Gmail Uygulama Şifresi girin.", Toast.LENGTH_LONG).show()
        }
    }
}
