package org.torproject.vpn.utils

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import org.torproject.vpn.ui.approuting.model.AppItemModel
import org.torproject.vpn.ui.iconsetting.model.LauncherDefault
import java.lang.reflect.Type
import androidx.core.content.edit

private const val TOR_VPN_SP: String = "tor-vpn"

class PreferenceHelper(context: Context) {

    companion object {
        const val PROTECTED_APPS: String = "protected_apps"
        const val PROTECT_ALL_APPS: String = "protect_all_apps"
        const val SHOULD_SHOW_GUIDE: String = "should_show_guide"
        const val CACHED_APPS: String = "cached_apps"
        const val START_TIME: String = "start_time"
        const val START_ON_BOOT: String = "start_on_boot"
        const val WARNINGS_ENABLED: String = "warnings_enabled"
        const val EXIT_NODE_COUNTRY: String = "exit_node_country"
        const val AUTOMATIC_EXIT_NODE_SELECTION: String = "automatic_exit_node_selection"
        const val BRIDGE_TYPE = "bridge_type"
        const val BRIDGE_LINES = "bridge_lines"
        const val LAUNCHER_CLASS = "launcher_class"
        const val EXIT_NODE_COUNTRIES = "exit_node_countries"
        const val VERBOSE_LOGGING = "verbose_logging"

        private const val PREF_VERSION = 1 // BUMP THIS MANUALLY ON ADDING NEW MIGRATION STEP
        private const val MIGRATION_VERSION = "migration_version"
        private const val USE_BRIDGE = "use_bridge"

        enum class BridgeType {
            Obfs4,
            Snowflake,
            Manual,
            None
        }
    }

    private val TAG = PreferenceHelper::class.java.simpleName

    private val sharedPreference =
        context.applicationContext.getSharedPreferences(TOR_VPN_SP, Context.MODE_PRIVATE)

    /**
     * Whether guide in the connect screen need to be shown.
     *
     * */
    var shouldShowGuide
        get() = sharedPreference.getBoolean(SHOULD_SHOW_GUIDE, true)
        set(value) = sharedPreference.edit { putBoolean(SHOULD_SHOW_GUIDE, value) }

    var launcherClass: String
        get() = sharedPreference.getString(LAUNCHER_CLASS, LauncherDefault::class.java.name)!!
        set(value) = sharedPreference.edit { putString(LAUNCHER_CLASS, value) }

    fun updateAppSettings(protectAllApps: Boolean, protectedApps: MutableSet<String>, cachedApps: String) {
        sharedPreference.edit(commit = !isRunningOnMainThread()) {
            putBoolean(PROTECT_ALL_APPS, protectAllApps)
            putStringSet(PROTECTED_APPS, protectedApps)
            putString(CACHED_APPS, cachedApps)
        }
    }

    val protectAllApps
        get() = sharedPreference.getBoolean(PROTECT_ALL_APPS, true)


    var protectedApps: MutableSet<String>
        get() = sharedPreference.getStringSet(PROTECTED_APPS, mutableSetOf<String>()).orEmpty().toMutableSet()
        // setter used in tests
        set(value) = sharedPreference.edit(commit = !isRunningOnMainThread()) { putStringSet(PROTECTED_APPS, value) }

    // cached apps returns a json as string
    val cachedApps
        get() = sharedPreference.getString(CACHED_APPS, "[]")

    // cachedTorApps returns a list of appIds of tor-powered apps installed on the device
    val cachedTorApps: List<String>
        get() {
            val gson = Gson()
            val appItemModelListType: Type = object : TypeToken<ArrayList<AppItemModel?>?>() {}.type
            return gson.fromJson<List<AppItemModel>>(cachedApps, appItemModelListType)?.
            filter { it.hasTorSupport ?: false }?.
            mapNotNull { it.appId  } ?: run {
                return@run emptyList()
            }
        }


    var startOnBoot
        get() = sharedPreference.getBoolean(START_ON_BOOT, false)
        set(value) = sharedPreference.edit { putBoolean(START_ON_BOOT, value) }

    var exitNodeCountry
        get() = sharedPreference.getString(EXIT_NODE_COUNTRY, null)
        set(value) = sharedPreference.edit { putString(EXIT_NODE_COUNTRY, value) }

    var automaticExitNodeSelection
        get() = sharedPreference.getBoolean(AUTOMATIC_EXIT_NODE_SELECTION, true)
        set(value) = sharedPreference.edit { putBoolean(AUTOMATIC_EXIT_NODE_SELECTION, value) }

    var bridgeType: BridgeType
        get() = BridgeType.valueOf(sharedPreference.getString(BRIDGE_TYPE, BridgeType.None.name)!!)
        set(bridgeType) = sharedPreference.edit { putString(BRIDGE_TYPE, bridgeType.name) }

    var bridgeLines: List<String>
        get() {
            try {
                val json = sharedPreference.getString(BRIDGE_LINES, null) ?: return emptyList()
                val type: Type = object : TypeToken<List<String>>() {}.type
                return Gson().fromJson(json, type) ?: emptyList()
            } catch (_: ClassCastException) {
                // Legacy StringSet stored under this key — migrate to JSON list
                val legacySet = sharedPreference.getStringSet(BRIDGE_LINES, null) ?: return emptyList()
                val list = legacySet.toList()
                sharedPreference.edit { remove(BRIDGE_LINES) }
                sharedPreference.edit { putString(BRIDGE_LINES, Gson().toJson(list)) }
                return list
            }
        }
        set(value) = sharedPreference.edit { putString(BRIDGE_LINES, Gson().toJson(value)) }

    var relayCountries
        get() = sharedPreference.getStringSet(EXIT_NODE_COUNTRIES, mutableSetOf<String>()) as Set<String>
        set(value) = sharedPreference.edit { putStringSet(EXIT_NODE_COUNTRIES, value) }

    var verboseLogging
        get() = sharedPreference.getBoolean(VERBOSE_LOGGING, false)
        set(value) = sharedPreference.edit { putBoolean(VERBOSE_LOGGING, value) }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sharedPreference.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        sharedPreference.unregisterOnSharedPreferenceChangeListener(listener)
    }

    @VisibleForTesting
    fun clear() {
        sharedPreference.edit(commit = true) { clear() }
    }

    fun runMigrationsIfRequired() {
        val oldVersion = sharedPreference.getInt(MIGRATION_VERSION, 0)

        // Run required migrations on version upgrade for existing installs
        if (oldVersion != PREF_VERSION) {
            val newVersion = upgradeIfNeeded(oldVersion)
            sharedPreference.edit { putInt(MIGRATION_VERSION, newVersion) }
        } else {
            Log.i(TAG, "No need to run migrations")
        }
    }

    private fun upgradeIfNeeded(oldVersion: Int): Int {
        Log.i(TAG, "Upgrading from version $oldVersion to version $PREF_VERSION")
        var currentVersion = oldVersion

        // Add new migrations / defaults below this point
        // Always bump currentVersion at the end of migration for next release

        // 21 (1.7.0Beta) -> 22 (1.8.0Beta)
        if (currentVersion == 0) {
            // If user selected a bridge but turned off global switch, migrate it to none
            if (!sharedPreference.getBoolean(USE_BRIDGE, false) && bridgeType != BridgeType.None) {
                bridgeType = BridgeType.None
            }
            currentVersion++
        }

        // Add new migrations / defaults above this point.
        if (currentVersion != PREF_VERSION) {
            Log.e(TAG, "Upgrading to version $PREF_VERSION left it at $currentVersion instead")
        } else {
            Log.i(TAG, "Finished running required migrations!")
        }

        return currentVersion
    }
}
