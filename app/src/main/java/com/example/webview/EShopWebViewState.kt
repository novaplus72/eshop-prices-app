package com.example.webview

import com.example.domain.EShopPageContext
import com.example.domain.SupportedCurrency
import com.example.domain.WebViewErrorState

data class EShopWebViewUiState(
    val currentUrl: String = SupportedCurrency.TRY.buildEShopPricesHomeUrl(),
    val pageTitle: String = "eShop-Prices",
    val pageContext: EShopPageContext = EShopPageContext.HOME,
    val currentGameSlug: String? = null,
    val isLoading: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val errorState: WebViewErrorState = WebViewErrorState.None,
    val activeCurrency: SupportedCurrency = SupportedCurrency.TRY,
    val isSecurityVerification: Boolean = false,
    val hasVerifiedSession: Boolean = false,
    val isDesktopMode: Boolean = false,
    val textZoomPercent: Int = 100,
    val findActiveMatchIndex: Int = 0,
    val findTotalMatches: Int = 0,
    val isViewingOfflineCache: Boolean = false,
    val offlineCachedAt: Long? = null,
    val webViewGeneration: Int = 0
)
