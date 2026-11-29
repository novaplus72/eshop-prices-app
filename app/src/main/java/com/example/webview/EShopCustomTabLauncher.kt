package com.example.webview

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.ColorInt
import com.example.domain.UrlSafetyValidator

/**
 * Launches trusted eShop-Prices URLs inside a themed Android Custom Tab (Chrome / Brave / Edge /
 * Firefox) with zero extra dependencies.
 *
 * Why this permanently solves repeated Cloudflare "Verify you are human" challenges:
 * - Android System WebView runs in an isolated app cookie jar and sends `X-Requested-With`,
 *   without Chrome's Private Access Tokens (Privacy Pass).
 * - Custom Tabs run inside the user's real browser engine with a custom app-themed top bar,
 *   sharing genuine browser cookies & Turnstile clearance so verification rarely re-triggers.
 */
object EShopCustomTabLauncher {

    private const val EXTRA_SESSION = "android.support.customtabs.extra.SESSION"
    private const val EXTRA_TOOLBAR_COLOR = "android.support.customtabs.extra.TOOLBAR_COLOR"
    private const val EXTRA_SECONDARY_TOOLBAR_COLOR =
        "android.support.customtabs.extra.SECONDARY_TOOLBAR_COLOR"
    private const val EXTRA_TITLE_VISIBILITY =
        "android.support.customtabs.extra.TITLE_VISIBILITY"
    private const val EXTRA_ENABLE_URLBAR_HIDING =
        "android.support.customtabs.extra.ENABLE_URLBAR_HIDING"
    private const val EXTRA_COLOR_SCHEME = "androidx.browser.customtabs.extra.COLOR_SCHEME"
    private const val EXTRA_SHARE_STATE = "androidx.browser.customtabs.extra.SHARE_STATE"

    private const val SHOW_PAGE_TITLE = 1
    private const val SHARE_STATE_ON = 1
    private const val COLOR_SCHEME_LIGHT = 1
    private const val COLOR_SCHEME_DARK = 2

    fun launch(
        context: Context,
        rawUrl: String,
        @ColorInt toolbarColor: Int,
        isDarkTheme: Boolean
    ): Boolean {
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
        if (!UrlSafetyValidator.isSafeExternalUri(uri)) return false

        val extras = Bundle().apply {
            putBinder(EXTRA_SESSION, null)
            putInt(EXTRA_TOOLBAR_COLOR, toolbarColor)
            putInt(EXTRA_SECONDARY_TOOLBAR_COLOR, toolbarColor)
            putInt(EXTRA_TITLE_VISIBILITY, SHOW_PAGE_TITLE)
            putBoolean(EXTRA_ENABLE_URLBAR_HIDING, true)
            putInt(EXTRA_SHARE_STATE, SHARE_STATE_ON)
            putInt(EXTRA_COLOR_SCHEME, if (isDarkTheme) COLOR_SCHEME_DARK else COLOR_SCHEME_LIGHT)
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            putExtras(extras)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
