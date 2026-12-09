package org.torproject.vpn.ui.help.offline

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import androidx.webkit.WebViewAssetLoader
import androidx.webkit.WebViewClientCompat
import kotlinx.serialization.Serializable
import org.torproject.vpn.R
import org.torproject.vpn.ui.composable.TopAppBar
import org.torproject.vpn.ui.preview.ThemePreviewProvider

@Serializable
sealed class OfflineHelpPage(
    val htmlPage: String,
    @StringRes val title: Int
) {
    @Serializable
    data object Default : OfflineHelpPage(
        htmlPage = "offline/tor-vpn/index.html",
        title = R.string.help
    )

    @Serializable
    data object BugReport : OfflineHelpPage(
        htmlPage = "offline/tor-vpn/encountering-issues/feedback-and-support/index.html",
        title = R.string.help
    )

    @Serializable
    data object Licenses : OfflineHelpPage(
        htmlPage = "OPEN_SOURCE_LICENSES.md.html",
        title = R.string.open_source_licenses
    )

    @Serializable
    data object PrivacyPolicy : OfflineHelpPage(
        htmlPage = "PRIVACY_POLICY.md.html",
        title = R.string.privacy_policy
    )

    @Serializable
    data object PrivateDns : OfflineHelpPage(
        htmlPage =
        "offline/tor-vpn/encountering-issues/troubleshooting/index.html#tor-vpn-private-dns",
        title = R.string.help
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfflineHelpScreen(
    page: OfflineHelpPage = OfflineHelpPage.Default,
    onNavigateUp: () -> Unit = {}
) {
    val stateHolder = rememberSaveable(saver = WebViewStateSaver) { WebViewStateHolder() }
    var canGoBack by rememberSaveable { mutableStateOf(false) }
    var webViewGeneration by remember { mutableIntStateOf(0) }

    BackHandler(enabled = canGoBack) {
        stateHolder.webView?.takeIf { it.canGoBack() }?.goBack()
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(rememberTopAppBarState())
    // WebView is not supported in Compose Previews (Layoutlib environment).
    val isPreview = LocalInspectionMode.current

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = stringResource(page.title),
                onNavigateUp = onNavigateUp,
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->

        // TODO: Migrate to official Compose WebView API when available.
        // See https://developer.android.com/develop/ui/compose/migrate/interoperability-apis/wrap-webview-in-compose
        key(webViewGeneration) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                factory = { context ->
                    // Avoid initializing WebView during preview inspection to prevent NoSuchMethodError in Layoutlib
                    if (isPreview) {
                        return@AndroidView View(context)
                    }

                    val assetLoader = WebViewAssetLoader.Builder()
                        .setDomain("localhost")
                        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
                        .build()

                    WebView(context).apply {
                        stateHolder.webView = this
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        setBackgroundColor(
                            ResourcesCompat.getColor(context.resources, R.color.surface, null)
                        )
                        // WebView does not dispatch nested scroll events to Compose, so feed its
                        // scroll position to the top app bar to get the "lift on scroll" color change.
                        setOnScrollChangeListener { _, _, scrollY, _, _ ->
                            scrollBehavior.state.contentOffset = -scrollY.toFloat()
                        }
                        webViewClient = object : WebViewClientCompat() {
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: RenderProcessGoneDetail?
                            ): Boolean {
                                if (stateHolder.webView === view) {
                                    stateHolder.webView = null
                                }
                                canGoBack = false
                                view?.stopLoading()
                                view?.destroy()
                                webViewGeneration++
                                return true
                            }

                            override fun doUpdateVisitedHistory(
                                view: WebView,
                                url: String,
                                isReload: Boolean
                            ) {
                                canGoBack = view.canGoBack()
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView,
                                request: WebResourceRequest
                            ): Boolean {
                                val url = request.url.toString()
                                if (!url.startsWith("file:///android_asset/help/") &&
                                    url.startsWith("https://")
                                ) {
                                    val intent = Intent(Intent.ACTION_VIEW, request.url)
                                    context.startActivity(intent)
                                    return true
                                }

                                val fixedUrl = appendIndexIfDirectory(request.url).toString()
                                if (fixedUrl != url) {
                                    view.loadUrl(fixedUrl)
                                    return true
                                }

                                return false
                            }

                            override fun shouldInterceptRequest(
                                view: WebView,
                                request: WebResourceRequest
                            ): WebResourceResponse? {
                                val originalUri = request.url
                                val fixedUri = appendIndexIfDirectory(originalUri)
                                return assetLoader.shouldInterceptRequest(fixedUri)
                            }

                            private fun appendIndexIfDirectory(uri: Uri): Uri {
                                val path = uri.path ?: return uri
                                val normalized = path.trimEnd('/')

                                if (normalized.endsWith("index.html", ignoreCase = true)) {
                                    return uri
                                }

                                val lastSegment = uri.lastPathSegment
                                val looksLikeFile = lastSegment?.contains('.') == true

                                if (looksLikeFile) {
                                    return uri
                                }

                                val newPath = "$normalized/index.html"
                                return uri.buildUpon().path(newPath).build()
                            }
                        }
                        // Restore back/forward history after configuration change or process death,
                        // otherwise load the requested start page.
                        val restored = stateHolder.restored
                            ?.takeUnless { it.isEmpty }
                            ?.let { restoreState(it) }
                        stateHolder.restored = null
                        if (restored == null) {
                            loadUrl("file:///android_asset/help/${page.htmlPage}")
                        }
                        canGoBack = canGoBack()
                    }
                },
                onRelease = { view ->
                    if (view is WebView) {
                        stateHolder.webView = null
                        view.stopLoading()
                        view.destroy()
                    }
                }
            )
        }
    }
}

/**
 * Holds the live [WebView] so its state can be captured when the host saves instance state
 * (before the composition is disposed), and carries the restored state into the next WebView.
 */
private class WebViewStateHolder(var restored: Bundle? = null) {
    var webView: WebView? = null
}

private val WebViewStateSaver = Saver<WebViewStateHolder, Bundle>(
    save = { holder -> Bundle().also { bundle -> holder.webView?.saveState(bundle) } },
    restore = { bundle -> WebViewStateHolder(restored = bundle) }
)

@PreviewWrapper(ThemePreviewProvider::class)
@Preview
@Composable
private fun OfflineHelpScreenPreview() {
    OfflineHelpScreen()
}
