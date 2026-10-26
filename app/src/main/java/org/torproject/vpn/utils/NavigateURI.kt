package org.torproject.vpn.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import org.torproject.onionmasq.logging.LogObservable
import org.torproject.vpn.R

class NavigateURI(private val context: Context) {

    operator fun invoke(uriStr: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, uriStr.toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (exception: ActivityNotFoundException) {
            LogObservable.getInstance().addLog("No handler found: ${exception.message}")
            // TODO: message should be more generic
            Toast.makeText(
                context,
                R.string.error_no_email_client,
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
