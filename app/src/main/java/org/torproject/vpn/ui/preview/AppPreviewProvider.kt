package org.torproject.vpn.ui.preview

import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import org.torproject.vpn.ui.approuting.model.App
import org.torproject.vpn.ui.approuting.model.Category

/**
 * Preview provider for composable working with [App]
 */
class AppPreviewProvider : PreviewParameterProvider<App> {

    override val values: Sequence<App>
        get() = sequenceOf(
            App(
                name = "Tor VPN",
                packageName = "org.torproject.vpn",
                uid = 54321,
                category = Category.TOR
            )
        )
}
