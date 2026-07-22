package org.torproject.vpn.ui.navigation

import kotlinx.serialization.Serializable
import androidx.navigation3.runtime.NavKey

/**
 * Destinations for navigation in compose
 */
@Serializable
sealed interface Destination : NavKey {

    @Serializable
    data object AppRouting : Destination

    @Serializable
    data class AppDetail(val packageName: String) : Destination

    @Serializable
    data object AppSearch : Destination
}
