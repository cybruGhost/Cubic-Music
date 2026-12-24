/*
 * Copyright (C) 2026 DxV Studio ~~ Dark
 *
 * Originally created by DxV Studio ~~ Dark.
 * Credits: DxV Studio, AirBeats, and Dark.
 *
 * This file is part of iTune and is licensed under the GNU General Public License v3.0 (GPL-3.0).
 * Any copying, modification, or redistribution of this code must strictly comply with the
 * terms of the project LICENSE file and retain full author credit.
 */

package com.darkxvenom.itune.ui.auth

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ContextThemeWrapper
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature

private val WEBVIEW_VERSION_REGEX = Regex("""\s?Version/\d+(\.\d+)*""")

/**
 * Strips both the embedded `; wv` token and Chromium's `Version/x.y` tag so
 * sign-in pages (especially Google OAuth) treat the session as a standard mobile Chrome browser.
 */
internal fun chromeBrowserUserAgent(defaultAgent: String): String =
    defaultAgent
        .replace("; wv", "")
        .replace(WEBVIEW_VERSION_REGEX, "")
        .trim()

/**
 * Suppresses `X-Requested-With: <package>` header emission on Android System WebView
 * and locks down local file/content URI access inside authentication WebViews.
 */
@SuppressLint("RequiresFeature")
internal fun WebView.hideAppIdentity() {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST)) {
        runCatching {
            WebSettingsCompat.setRequestedWithHeaderOriginAllowList(settings, emptySet())
        }
    }
    settings.apply {
        allowFileAccess = false
        allowContentAccess = false
        @Suppress("DEPRECATION")
        allowFileAccessFromFileURLs = false
        @Suppress("DEPRECATION")
        allowUniversalAccessFromFileURLs = false
        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
    }
}

/**
 * Disables WebView's algorithmic forced darkening so light/dark login pages never
 * invert or blink between dark/light frames inside our dark-themed Activity.
 */
@SuppressLint("RequiresFeature")
internal fun WebView.disableForcedDarkening() {
    if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)) {
        runCatching {
            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, false)
        }
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        isForceDarkAllowed = false
    }
}

internal fun lightWebViewContext(context: Context): Context =
    ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_Light_NoActionBar)

/**
 * Stops page loads immediately and destroys the WebView after Compose detaches
 * its AndroidView host, preventing compositor surface flicker/teardown glitches.
 */
internal fun destroyWebViewSafely(webView: WebView) {
    runCatching { webView.stopLoading() }
    Handler(Looper.getMainLooper()).postDelayed(
        { runCatching { webView.destroy() } },
        500L,
    )
}
