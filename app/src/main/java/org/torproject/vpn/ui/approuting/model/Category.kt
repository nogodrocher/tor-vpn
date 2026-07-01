package org.torproject.vpn.ui.approuting.model

import androidx.annotation.StringRes
import org.torproject.vpn.R

/**
 * Categories for [App]
 */
enum class Category(@StringRes val localizedTitle: Int) {
    TOR(R.string.app_routing_tor_apps),
    BROWSER(R.string.app_routing_browsers),
    OTHER(R.string.app_routing_other_apps),
    SYSTEM(R.string.app_routing_system_apps)
}
