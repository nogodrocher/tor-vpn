package org.torproject.vpn.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.core.net.toUri
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.torproject.onionmasq.logging.LogObservable
import org.torproject.vpn.R

class NavigateURI(
    private val context: Context,
    private val snackBarHostState: SnackbarHostState,
    private val backgroundContext: CoroutineContext = Dispatchers.IO
) {

    suspend operator fun invoke(
        uriStr: String,
        @StringRes errorMessageRes: Int = R.string.error_app_open
    ) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, uriStr.toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (exception: ActivityNotFoundException) {
            LogObservable.getInstance().addLog("No handler found: ${exception.message}")
            withContext(backgroundContext) {
                snackBarHostState.showSnackbar(
                    message = context.getString(errorMessageRes)
                )
            }
        }
    }
}
