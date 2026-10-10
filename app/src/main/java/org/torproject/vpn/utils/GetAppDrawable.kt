package org.torproject.vpn.utils

import android.content.Context
import android.graphics.drawable.Drawable

class GetAppDrawable(private val context: Context) {

    sealed class AppType(val uri: String) {
        data object Telegram : AppType("tg://resolve?domain=GetBridgesBot")
        data object WebBrowser : AppType("https://bridges.torproject.org")
        data object Email : AppType("mailto:bridges@torproject.org")
    }

    operator fun invoke(): List<Pair<AppType, Drawable?>> {
        return listOf(
            AppType.Email to getDrawable(AppType.Email.uri),
            AppType.WebBrowser to getDrawable(AppType.WebBrowser.uri),
            AppType.Telegram to getDrawable(AppType.Telegram.uri)
        )
    }

    private fun getDrawable(uri: String): Drawable? {
        val activityInfo = resolveActivityForUri(context.packageManager, uri)
        return activityInfo?.applicationInfo?.loadIcon(context.packageManager)
    }
}
