package com.paperscreen.browser

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private lateinit var urlInput: EditText
    private lateinit var statusText: TextView

    companion object {
        private const val HOME_URL = "file:///android_asset/home.html"
        private const val BLOCKED_URL = "file:///android_asset/blocked.html"
        private const val PREFS_NAME = "paperscreen_prefs"
        private const val KEY_HISTORY = "visit_history"
        private const val KEY_RECIPIENTS = "email_recipients"

        private val LOCKED_SOCIAL_DOMAINS = setOf(
            "youtube.com", "youtu.be", "m.youtube.com", "music.youtube.com",
            "x.com", "twitter.com", "t.co",
            "tiktok.com", "vm.tiktok.com",
            "instagram.com", "instagr.am",
            "facebook.com", "fb.com", "fb.watch",
            "threads.net", "snapchat.com", "reddit.com",
            "twitch.tv", "pinterest.com", "discord.com"
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        webView = findViewById(R.id.webView)
        urlInput = findViewById(R.id.urlInput)
        statusText = findViewById(R.id.statusText)

        val btnBack: Button = findViewById(R.id.btnBack)
        val btnForward: Button = findViewById(R.id.btnForward)
        val btnHome: Button = findViewById(R.id.btnHome)
        val btnReload: Button = findViewById(R.id.btnReload)
        val btnDigest: Button = findViewById(R.id.btnDigest)

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            useWideViewPort = true
            loadWithOverviewMode = true
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                if (isBlockedUrl(url)) {
                    logVisit(url, "ENGELLENDİ")
                    view?.loadUrl(BLOCKED_URL)
                    return true
                }
                return false
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val url = request?.url?.toString() ?: return null
                if (isBlockedUrl(url)) {
                    return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                if (url != null && !url.startsWith("file:///android_asset/")) {
                    urlInput.setText(url)
                    statusText.text = "Yükleniyor: $url"
                } else {
                    urlInput.setText("")
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val cssScript = "(function(){if(!document.getElementById('paperscreen-eink-style')){var s=document.createElement('style');s.id='paperscreen-eink-style';s.innerHTML='html{filter:grayscale(100%) contrast(1.08) sepia(12%) !important;}';document.head.appendChild(s);}})();"
                view?.evaluateJavascript(cssScript, null)

                if (url != null && !url.startsWith("file:///android_asset/")) {
                    logVisit(url, "ZİYARET")
                    statusText.text = "PaperScreen E-Ink: ${view?.title ?: url}"
                } else {
                    statusText.text = "PaperScreen E-Ink • Sosyal Medya Kilitli"
                }
            }
        }

        btnBack.setOnClickListener { if (webView.canGoBack()) webView.goBack() }
        btnForward.setOnClickListener { if (webView.canGoForward()) webView.goForward() }
        btnHome.setOnClickListener { webView.loadUrl(HOME_URL) }
        btnReload.setOnClickListener { webView.reload() }
        btnDigest.setOnClickListener { showDigestDialog() }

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

        webView.loadUrl(HOME_URL)
    }

    private fun navigateInput(raw: String) {
        val input = raw.trim()
        if (input.isEmpty()) return

        if (isBlockedUrl(input)) {
            logVisit(input, "ENGELLENDİ")
            webView.loadUrl(BLOCKED_URL)
            return
        }

        val target = if (input.startsWith("http://") || input.startsWith("https://")) {
            input
        } else if (!input.contains(" ") && input.contains(".")) {
            "https://$input"
        } else {
            "https://www.google.com/search?q=" + URLEncoder.encode(input, "UTF-8")
        }

        if (isBlockedUrl(target)) {
            logVisit(target, "ENGELLENDİ")
            webView.loadUrl(BLOCKED_URL)
        } else {
            webView.loadUrl(target)
        }
    }

    private fun isBlockedUrl(raw: String): Boolean {
        return try {
            val normalized = if (raw.startsWith("http")) raw else "https://$raw"
            val host = (Uri.parse(normalized).host ?: "").lowercase(Locale.ROOT).removePrefix("www.")
            LOCKED_SOCIAL_DOMAINS.any { host == it || host.endsWith(".$it") }
        } catch (e: Exception) {
            false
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

    private fun showDigestDialog() {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentRecipients = prefs.getString(KEY_RECIPIENTS, "") ?: ""
        val historyArr = JSONArray(prefs.getString(KEY_HISTORY, "[]") ?: "[]")

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 32, 48, 16)
        }

        val info = TextView(this).apply {
            text = "Bugün kaydedilen ziyaret/deneme sayısı: ${historyArr.length()}\nAlıcı e-posta adreslerini virgülle ayırarak girin:"
            textSize = 13f
        }
        val emailField = EditText(this).apply {
            setText(currentRecipients)
            hint = "ornek1@mail.com, ornek2@mail.com"
        }
        layout.addView(info)
        layout.addView(emailField)

        AlertDialog.Builder(this)
            .setTitle("Gün Sonu E-Posta Raporu")
            .setView(layout)
            .setPositiveButton("Mail Gönder") { _, _ ->
                val emails = emailField.text.toString().trim()
                prefs.edit().putString(KEY_RECIPIENTS, emails).apply()
                sendDigestEmail(emails, historyArr)
            }
            .setNeutralButton("Kaydet") { _, _ ->
                prefs.edit().putString(KEY_RECIPIENTS, emailField.text.toString().trim()).apply()
                Toast.makeText(this, "Alıcılar kaydedildi.", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Kapat", null)
            .show()
    }

    private fun sendDigestEmail(recipients: String, historyArr: JSONArray) {
        if (recipients.isEmpty()) {
            Toast.makeText(this, "Lütfen en az bir e-posta adresi girin.", Toast.LENGTH_SHORT).show()
            return
        }
        val sb = StringBuilder()
        sb.append("PaperScreen Browser - Gün Sonu Ziyaret Raporu\n\n")
        for (i in 0 until historyArr.length()) {
            val item = historyArr.getJSONObject(i)
            sb.append("${i + 1}. [${item.getString("time")}] [${item.getString("status")}] ${item.getString("url")}\n")
        }

        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, recipients.split(",").map { it.trim() }.toTypedArray())
            putExtra(Intent.EXTRA_SUBJECT, "PaperScreen Gün Sonu Raporu")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        try {
            startActivity(Intent.createChooser(intent, "E-posta uygulaması seçin"))
        } catch (e: Exception) {
            Toast.makeText(this, "Cihazda e-posta uygulaması bulunamadı.", Toast.LENGTH_SHORT).show()
        }
    }
}
