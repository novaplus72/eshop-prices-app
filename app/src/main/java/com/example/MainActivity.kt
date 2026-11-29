package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.example.navigation.EShopRadarApp
import com.example.webview.EShopWebViewController
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var webViewController: EShopWebViewController
    private val externalLinkEvents = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as EShopRadarApplication).container

        webViewController = EShopWebViewController(
            context = this,
            onGamePageVisited = { url, title ->
                lifecycleScope.launch {
                    appContainer.recentlyViewedRepository.recordPageVisit(url, title)
                }
            },
            onExternalLinkMessage = { isBlocked ->
                externalLinkEvents.tryEmit(isBlocked)
            }
        )

        setContent {
            EShopRadarApp(
                appContainer = appContainer,
                webViewController = webViewController,
                externalLinkEvents = externalLinkEvents.asSharedFlow()
            )
        }
    }

    override fun onDestroy() {
        if (::webViewController.isInitialized) {
            webViewController.destroy()
        }
        super.onDestroy()
    }
}
