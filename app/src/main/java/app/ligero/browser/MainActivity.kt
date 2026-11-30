package app.ligero.browser

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.google.android.material.color.DynamicColors
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.progressindicator.LinearProgressIndicator
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private lateinit var urlBar: EditText
    private lateinit var progress: LinearProgressIndicator
    private lateinit var fullscreen: FrameLayout
    private lateinit var adBlocker: AdBlocker

    private var customView: View? = null
    private var customCallback: WebChromeClient.CustomViewCallback? = null

    private val defaultHome = "https://duckduckgo.com"
    private val prefs by lazy { getSharedPreferences("rabbit", MODE_PRIVATE) }
    private fun homeUrl(): String = prefs.getString("home", defaultHome) ?: defaultHome

    private val cosmeticJs = """
        (function(){
          var s=document.createElement('style');
          s.textContent='ins.adsbygoogle,.adsbygoogle,[id^="google_ads"],[id^="div-gpt-ad"],'
            +'ytd-ad-slot-renderer,ytm-promoted-sparkles-web-renderer,ytm-companion-ad-renderer,'
            +'.ytp-ad-overlay-container{display:none!important}';
          (document.head||document.documentElement).appendChild(s);
        })();
    """.trimIndent()

    private val chromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            progress.setProgressCompat(newProgress, true)
            progress.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
        }

        override fun onShowCustomView(view: View, callback: CustomViewCallback) {
            if (customView != null) { callback.onCustomViewHidden(); return }
            customView = view
            customCallback = callback
            fullscreen.addView(view)
            fullscreen.visibility = View.VISIBLE
            WindowInsetsControllerCompat(window, window.decorView)
                .hide(WindowInsetsCompat.Type.systemBars())
        }

        override fun onHideCustomView() {
            val v = customView ?: return
            fullscreen.removeView(v)
            fullscreen.visibility = View.GONE
            customView = null
            customCallback?.onCustomViewHidden()
            customCallback = null
            WindowInsetsControllerCompat(window, window.decorView)
                .show(WindowInsetsCompat.Type.systemBars())
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Material You opcional (por defecto se usa el tema naranja)
        if (prefs.getBoolean("dynamic", false)) DynamicColors.applyToActivityIfAvailable(this)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        setContentView(R.layout.activity_main)

        web = findViewById(R.id.web)
        urlBar = findViewById(R.id.urlBar)
        progress = findViewById(R.id.progress)
        fullscreen = findViewById(R.id.fullscreen)
        adBlocker = AdBlocker(this)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setGeolocationEnabled(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            // Se presenta como Chrome móvil normal (YouTube y otros sitios funcionan mejor)
            userAgentString = userAgentString.replace("; wv", "")
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false)

        web.webChromeClient = chromeClient
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView, request: WebResourceRequest
            ): WebResourceResponse? =
                if (adBlocker.isBlocked(request.url.host))
                    WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                else null

            override fun shouldOverrideUrlLoading(
                view: WebView, request: WebResourceRequest
            ): Boolean {
                val scheme = request.url.scheme
                if (scheme == "http" || scheme == "https") return false
                try { startActivity(Intent(Intent.ACTION_VIEW, request.url)) } catch (_: Exception) {}
                return true
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                if (!urlBar.hasFocus()) urlBar.setText(url)
            }

            override fun onPageFinished(view: WebView, url: String) {
                view.evaluateJavascript(cosmeticJs, null)
            }
        }

        urlBar.setOnEditorActionListener { v, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                web.loadUrl(toUrl(v.text.toString()))
                v.clearFocus()
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager)
                    .hideSoftInputFromWindow(v.windowToken, 0)
                true
            } else false
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { if (web.canGoBack()) web.goBack() }
        findViewById<View>(R.id.btnForward).setOnClickListener { if (web.canGoForward()) web.goForward() }
        findViewById<View>(R.id.btnReload).setOnClickListener { web.reload() }
        findViewById<View>(R.id.btnHome).setOnClickListener { web.loadUrl(homeUrl()) }

        findViewById<View>(R.id.btnMenu).setOnClickListener { showSettings() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    customView != null -> chromeClient.onHideCustomView()
                    web.canGoBack() -> web.goBack()
                    else -> { isEnabled = false; onBackPressedDispatcher.onBackPressed() }
                }
            }
        })

        if (savedInstanceState == null) {
            web.loadUrl(intent?.data?.toString() ?: homeUrl())
        } else {
            web.restoreState(savedInstanceState)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { web.loadUrl(it.toString()) }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    private fun toUrl(input: String): String {
        val t = input.trim()
        return when {
            t.startsWith("http://") || t.startsWith("https://") -> t
            t.contains(" ") || !t.contains(".") -> "https://duckduckgo.com/?q=" + Uri.encode(t)
            else -> "https://$t"
        }
    }

    private fun normalizeHome(input: String): String {
        val t = input.trim()
        return when {
            t.isEmpty() -> defaultHome
            t.startsWith("http://") || t.startsWith("https://") -> t
            else -> "https://$t"
        }
    }

    private fun showSettings() {
        val v = layoutInflater.inflate(R.layout.dialog_settings, null)
        val homeInput = v.findViewById<EditText>(R.id.homeInput)
        val dynSwitch = v.findViewById<MaterialSwitch>(R.id.dynamicSwitch)
        homeInput.setText(homeUrl())
        dynSwitch.isChecked = prefs.getBoolean("dynamic", false)
        if (!DynamicColors.isDynamicColorAvailable()) dynSwitch.visibility = View.GONE

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings)
            .setView(v)
            .setPositiveButton(R.string.save) { _, _ ->
                val newDyn = dynSwitch.isChecked
                val changed = newDyn != prefs.getBoolean("dynamic", false)
                prefs.edit()
                    .putString("home", normalizeHome(homeInput.text.toString()))
                    .putBoolean("dynamic", newDyn)
                    .apply()
                if (changed) recreate()
            }
            .setNeutralButton(R.string.use_current) { _, _ ->
                web.url?.let { prefs.edit().putString("home", it).apply() }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
