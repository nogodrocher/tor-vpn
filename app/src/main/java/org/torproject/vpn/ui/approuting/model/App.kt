package org.torproject.vpn.ui.approuting.model

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import org.torproject.vpn.utils.getIconForPackage
import androidx.core.graphics.createBitmap
import kotlinx.serialization.Serializable

/**
 * Class to hold data about an app
 */
@Serializable
data class App(
    val name: String,
    val packageName: String,
    val uid: Int,
    val isRoutingEnabled: Boolean,
    val hasTorSupport: Boolean,
    val category: Category
) {
    @get:Composable
    val icon: ImageBitmap
        get() = when {
            LocalInspectionMode.current -> {
                createBitmap(1, 1).apply {
                    eraseColor(Color.GRAY)
                }.asImageBitmap()
            }

            else -> getIconForPackage(LocalContext.current, packageName).asImageBitmap()
        }
}
