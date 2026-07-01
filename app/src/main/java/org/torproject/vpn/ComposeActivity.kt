package org.torproject.vpn

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.torproject.vpn.ui.navigation.Destination
import org.torproject.vpn.ui.navigation.NavDisplay
import org.torproject.vpn.ui.theme.AppTheme
import org.torproject.vpn.utils.Json

/**
 * Activity to host compose-related UI components
 */
class ComposeActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AppTheme {
                NavDisplay(
                    // TODO: Change when everything is in compose and this is the primary activity
                    startDestination = Json.decodeFromString<Destination>(
                        intent.getStringExtra(Constants.INTENT_SCREEN_KEY)!!
                    ),
                    onCloseRequest = ::finish
                )
            }
        }
    }
}
