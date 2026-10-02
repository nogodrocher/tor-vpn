package org.torproject.vpn

import android.app.Application
import org.torproject.vpn.ui.appdetail.model.AppDetailViewModel
import org.torproject.vpn.ui.approuting.data.AppManager
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.vpn.VpnServiceCommand

class Dependencies(
    val app: Application
) {
    val appManager by lazy { AppManager(app) }

    val preferenceHelper by lazy { PreferenceHelper(app) }

    fun appDetailViewModel(packageName: String) = AppDetailViewModel(
        appManager = appManager,
        packageName = packageName,
        startVpn = { VpnServiceCommand.startVpn(app, onlyIfActive = true) }
    )
}
