package org.torproject.vpn.ui.approuting.data

import org.torproject.vpn.ui.approuting.model.AppItemModel

sealed class AppListResult {
    data class Success(val apps: List<AppItemModel>) : AppListResult()
    data class Error(val apps: List<AppItemModel>, val message: String) : AppListResult()
}
