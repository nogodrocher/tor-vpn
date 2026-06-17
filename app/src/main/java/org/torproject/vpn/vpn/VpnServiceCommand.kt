package org.torproject.vpn.vpn

import android.content.Context
import android.content.Intent
import android.net.VpnService
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import org.torproject.vpn.vpn.TorVpnService.Companion.ACTION_START_VPN
import org.torproject.vpn.vpn.TorVpnService.Companion.ACTION_STOP_VPN

object VpnServiceCommand {

    fun prepareVpn(context: Context?): Intent? {
        try {
            return VpnService.prepare(context?.applicationContext) // stops the VPN connection created by another application.
        } catch (npe: NullPointerException) {
            VpnStatusObservable.update(ConnectionState.CONNECTION_ERROR)
        } catch (ise: IllegalStateException) {
            VpnStatusObservable.update(ConnectionState.CONNECTION_ERROR)
        }
        return null
    }

    /**
     * Starts the VPN service.
     *
     * @param requireConnectivity when true, the start is postponed until the device reports a
     * network connection. This is used on device boot, where networking is frequently not yet
     * available when [OnBootReceiver] fires. WorkManager holds the request (persisting it across
     * the reboot window) and only runs it once the [NetworkType.CONNECTED] constraint is met.
     */
    fun startVpn(context: Context?, requireConnectivity: Boolean = false) {
        launchTorVpnServiceWithAction(context, ACTION_START_VPN, requireConnectivity)
    }


    fun stopVpn(context: Context?) {
        launchTorVpnServiceWithAction(context, ACTION_STOP_VPN)
    }

    private fun launchTorVpnServiceWithAction(
        context: Context?,
        action: String,
        requireConnectivity: Boolean = true
    ) {
        if (context == null) {
            return
        }

        WorkManager.getInstance(context.applicationContext)
            .enqueue(buildVpnServiceWork(action, requireConnectivity))
    }

    /**
     * Builds the [VpnServiceLauncher] work request. When [requireConnectivity] is true the request
     * carries a [NetworkType.CONNECTED] constraint so WorkManager defers it until the device has a
     * network connection. Extracted so the gating behaviour can be unit tested without a runtime.
     */
    fun buildVpnServiceWork(action: String, requireConnectivity: Boolean): OneTimeWorkRequest {
        val data = Data.Builder()
            .putString(VpnServiceLauncher.COMMAND, action)
            .build()

        val workBuilder = OneTimeWorkRequestBuilder<VpnServiceLauncher>()
            .setInputData(data)

        if (requireConnectivity) {
            workBuilder.setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
        }

        return workBuilder.build()
    }
}