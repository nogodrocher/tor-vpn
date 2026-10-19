package org.torproject.vpn.utils

import android.content.Context
import android.graphics.drawable.Drawable
import org.torproject.vpn.ui.bridgesettings.model.BridgeBotType

class GetBridgeBotAppDrawable(private val context: Context) {

    operator fun invoke(): List<Pair<BridgeBotType, Drawable?>> {
        return listOf(
            BridgeBotType.Email to getDrawable(BridgeBotType.Email.uri),
            BridgeBotType.WebBrowser to getDrawable(BridgeBotType.WebBrowser.uri),
            BridgeBotType.Telegram to getDrawable(BridgeBotType.Telegram.uri)
        )
    }

    private fun getDrawable(uri: String): Drawable? {
        val activityInfo = resolveActivityForUri(context.packageManager, uri)
        return activityInfo?.applicationInfo?.loadIcon(context.packageManager)
    }
}
