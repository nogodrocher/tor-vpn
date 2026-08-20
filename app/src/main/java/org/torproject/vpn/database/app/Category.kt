package org.torproject.vpn.database.app

import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import org.torproject.vpn.R
import org.torproject.vpn.extensions.isOAndAbove
import org.torproject.vpn.extensions.isSAndAbove
import org.torproject.vpn.paging.PagingItem

/**
 * Categories for [App]
 */
enum class Category(
    val canExpand: Boolean = false,
    val isExpandedByDefault: Boolean = true
) : PagingItem {
    // Custom
    TOR,
    BROWSER,
    OTHER,
    SYSTEM(canExpand = true, isExpandedByDefault = false),

    // System
    ACCESSIBILITY,
    AUDIO,
    GAME,
    IMAGE,
    MAPS,
    NEWS,
    PRODUCTIVITY,
    SOCIAL,
    VIDEO;

    override val itemKey: String
        get() = this.name

    override val contentType: String
        get() = "Category"

    @Composable
    fun localizedTitle(): String {
        return when (this) {
            TOR -> stringResource(R.string.app_routing_tor_apps)
            BROWSER -> stringResource(R.string.app_routing_browsers)
            OTHER -> stringResource(R.string.app_routing_other_apps)
            SYSTEM -> stringResource(R.string.app_routing_system_apps)
            else -> systemLocalizedTitle() ?: stringResource(R.string.app_routing_other_apps)
        }
    }

    @Composable
    private fun systemLocalizedTitle(): String? {
        if (!isOAndAbove) return null
        return ApplicationInfo.getCategoryTitle(
            LocalContext.current,
            systemCategories[this] ?: ApplicationInfo.CATEGORY_UNDEFINED
        )?.toString()
    }

    companion object {
        @RequiresApi(Build.VERSION_CODES.O)
        val systemCategories = mapOf(
            GAME to ApplicationInfo.CATEGORY_GAME,
            AUDIO to ApplicationInfo.CATEGORY_AUDIO,
            VIDEO to ApplicationInfo.CATEGORY_VIDEO,
            IMAGE to ApplicationInfo.CATEGORY_IMAGE,
            SOCIAL to ApplicationInfo.CATEGORY_SOCIAL,
            NEWS to ApplicationInfo.CATEGORY_NEWS,
            MAPS to ApplicationInfo.CATEGORY_MAPS,
            PRODUCTIVITY to ApplicationInfo.CATEGORY_PRODUCTIVITY,
            ACCESSIBILITY to if (isSAndAbove) ApplicationInfo.CATEGORY_ACCESSIBILITY else null
        )
    }
}
