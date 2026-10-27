package org.torproject.vpn.ui.bridgesettings.model

import androidx.annotation.StringRes
import org.torproject.vpn.R

sealed class BridgeBotType(
    val uri: String,
    val handle: String,
    @StringRes val titleRes: Int,
    @StringRes val errorMessageRes: Int
) {
    data object Email : BridgeBotType(
        uri = "mailto:bridges@torproject.org",
        handle = "bridges@torproject.org",
        titleRes = R.string.email_providers,
        errorMessageRes = R.string.error_no_email_client
    )

    data object WebBrowser : BridgeBotType(
        uri = "https://bridges.torproject.org",
        handle = "bridges.torproject.org",
        titleRes = R.string.web,
        errorMessageRes = R.string.error_no_browser
    )

    data object Telegram : BridgeBotType(
        uri = "tg://resolve?domain=GetBridgesBot",
        handle = "@GetBridgesBot",
        titleRes = R.string.telegram,
        errorMessageRes = R.string.error_no_telegram_app
    )
}
