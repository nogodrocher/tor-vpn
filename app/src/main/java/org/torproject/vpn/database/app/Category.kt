package org.torproject.vpn.database.app

import androidx.annotation.StringRes
import org.torproject.vpn.R
import org.torproject.vpn.paging.PagingItem

/**
 * Categories for [App]
 */
enum class Category(@StringRes val localizedTitle: Int) : PagingItem {
    TOR(R.string.app_routing_tor_apps),
    BROWSER(R.string.app_routing_browsers),
    OTHER(R.string.app_routing_other_apps),
    SYSTEM(R.string.app_routing_system_apps);

    override val itemKey: String
        get() = this.name
}
