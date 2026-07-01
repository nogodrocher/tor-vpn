package org.torproject.vpn.ui.navigation

import kotlinx.serialization.Serializable
import androidx.navigation3.runtime.NavKey
import org.torproject.vpn.ui.approuting.model.App

/**
 * Destinations for navigation in compose
 */
@Serializable
sealed interface Destination : NavKey {

    @Serializable
    data class AppDetail(val app: App) : Destination
}
