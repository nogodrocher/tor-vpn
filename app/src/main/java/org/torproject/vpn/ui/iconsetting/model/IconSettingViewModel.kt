package org.torproject.vpn.ui.iconsetting.model

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import org.torproject.vpn.extensions.observe
import org.torproject.vpn.utils.PreferenceHelper
import org.torproject.vpn.utils.PreferenceHelper.Companion.LAUNCHER_CLASS

class IconSettingViewModel(private val application: Application) : AndroidViewModel(application) {

    val preferenceHelper = PreferenceHelper(application)
    val currentLauncher = preferenceHelper.observe(LAUNCHER_CLASS, viewModelScope) {
        val selected = preferenceHelper.launcherClass
        Launcher.entries.find { launcher ->
            // Preserve compatibility with old logic that saved class reference path instead of id
            selected == launcher.id || selected == launcher::class.java.name
        }!!
    }

    fun setLauncherIcon(id: String) {
        preferenceHelper.launcherClass = id
        Launcher.entries.forEach { launcher ->
            setState(launcher, launcher.id == id)
        }
    }

    private fun setState(launcher: Launcher, enabled: Boolean) {
        application.packageManager.setComponentEnabledSetting(
            ComponentName(application, launcher::class.java.name),
            when {
                enabled -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else -> PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            },
            PackageManager.DONT_KILL_APP
        )
    }
}
