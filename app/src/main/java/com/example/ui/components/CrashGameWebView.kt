package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Color
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CrashGameWebView(
    assetFileName: String,
    backgroundColorHex: String,
    soundEnabled: Boolean,
    modifier: Modifier = Modifier,
    testTag: String = "crash_game_webview"
) {
    val context = LocalContext.current
    val assetUrl = remember(assetFileName) { "file:///android_asset/$assetFileName" }

    val webView = remember(assetFileName) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor(backgroundColorHex))
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                useWideViewPort = true
                loadWithOverviewMode = true
                allowFileAccess = true
                cacheMode = WebSettings.LOAD_DEFAULT
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    view?.evaluateJavascript(
                        "try{localStorage.setItem('${if (assetFileName.contains("jetx")) "jetx_sound_v1" else "aviator_sound_enabled_v1"}', '${soundEnabled}');}catch(e){}",
                        null
                    )
                }
            }
            loadUrl(assetUrl)
        }
    }

    LaunchedEffect(soundEnabled, webView) {
        val key = if (assetFileName.contains("jetx")) "jetx_sound_v1" else "aviator_sound_enabled_v1"
        webView.evaluateJavascript(
            "try{localStorage.setItem('$key', '$soundEnabled');}catch(e){}",
            null
        )
    }

    DisposableEffect(webView) {
        onDispose {
            webView.onPause()
            webView.destroy()
        }
    }

    AndroidView(
        factory = { webView },
        modifier = modifier.testTag(testTag)
    )
}
