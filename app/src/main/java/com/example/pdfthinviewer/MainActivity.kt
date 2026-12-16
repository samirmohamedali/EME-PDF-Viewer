package com.example.pdfthinviewer

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private var currentPdfUri: Uri? = null

    private val openPdfLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }
            loadPdfUri(uri)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            cacheMode = WebSettings.LOAD_DEFAULT
            builtInZoomControls = false
            displayZoomControls = false
        }

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val url = request.url
                if (url.host == "appassets.androidplatform.net" && url.path == "/local.pdf") {
                    val uri = currentPdfUri
                    if (uri != null) {
                        val stream = contentResolver.openInputStream(uri)
                        if (stream != null) {
                            val headers = mapOf(
                                "Access-Control-Allow-Origin" to "*",
                                "Cache-Control" to "no-store"
                            )
                            return WebResourceResponse(
                                "application/pdf",
                                null,
                                200,
                                "OK",
                                headers,
                                stream
                            )
                        }
                    }
                    return WebResourceResponse(
                        "text/plain",
                        "utf-8",
                        404,
                        "Not Found",
                        emptyMap(),
                        ByteArrayInputStream(ByteArray(0))
                    )
                }
                return assetLoader.shouldInterceptRequest(url)
            }
        }

        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            currentPdfUri = intent.data
        }

        webView.loadUrl("https://appassets.androidplatform.net/assets/viewer.html")
    }

    private fun loadPdfUri(uri: Uri) {
        currentPdfUri = uri
        val ts = System.currentTimeMillis()
        webView.evaluateJavascript(
            "window.openPdfUrl('https://appassets.androidplatform.net/local.pdf?t=$ts');",
            null
        )
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun pickPdf() {
            runOnUiThread {
                openPdfLauncher.launch(arrayOf("application/pdf"))
            }
        }

        @JavascriptInterface
        fun hasInitialPdf(): Boolean {
            return currentPdfUri != null
        }
    }
}
