package org.torproject.vpn.ui.iconsetting.model

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import org.torproject.vpn.R

sealed class Launcher(
    val id: String,
    @DrawableRes val drawableForeground: Int,
    @DrawableRes val drawableBackground: Int,
    @StringRes val label: Int
) {

    data object Default : Launcher(
        id = "Default",
        drawableForeground = R.drawable.ic_launcher_foreground,
        drawableBackground = R.drawable.ic_launcher_background,
        label = R.string.app_name
    )

    data object Garden : Launcher(
        id = "Garden",
        drawableForeground = R.drawable.ic_launcher_garden_foreground,
        drawableBackground = R.drawable.ic_launcher_garden_background,
        label = R.string.app_name_garden
    )

    data object Weather : Launcher(
        id = "Weather",
        drawableForeground = R.drawable.ic_launcher_weather_foreground,
        drawableBackground = R.drawable.ic_launcher_weather_background,
        label = R.string.app_name_weather
    )

    data object PingPong : Launcher(
        id = "PingPong",
        drawableForeground = R.drawable.ic_launcher_pingpong_foreground,
        drawableBackground = R.drawable.ic_launcher_pingpong_background,
        label = R.string.app_name_pingpong
    )

    companion object {
        val entries: List<Launcher>
            get() = listOf(Default, Weather, Garden, PingPong)
    }
}
