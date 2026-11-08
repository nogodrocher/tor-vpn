package org.torproject.vpn.utils

import android.Manifest
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.action.ViewActions.click
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.hasDescendant
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.espresso.matcher.ViewMatchers.withText
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.util.regex.Pattern
import org.hamcrest.Matchers
import org.torproject.vpn.R
import org.torproject.vpn.utils.CustomInteractions.tryResolve
import org.torproject.vpn.vpn.VpnStatusObservable
import tools.fastlane.screengrab.Screengrab

class ConnectHelper {

    companion object {
        fun connect(device: UiDevice?, takeScreenshots: Boolean) {
            if (VpnStatusObservable.isVPNActive()) {
                return
            }
            val preferenceHelper = PreferenceHelper(ApplicationProvider.getApplicationContext())
            preferenceHelper.shouldShowGuide = false
            // determine required permissions
            var needsNotificationPermission = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                if (ContextCompat.checkSelfPermission(
                        ApplicationProvider.getApplicationContext(),
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    needsNotificationPermission = true
                }
            }
            val needsVpnPermission =
                VpnService.prepare(ApplicationProvider.getApplicationContext()) != null

            // start VPN
            val firstDialog = when {
                needsNotificationPermission -> NOTIFICATION_ALLOW_BUTTON
                needsVpnPermission -> VPN_DIALOG_OK_BUTTON
                else -> null
            }
            clickConnectUntilHandled(device, firstDialog)

            if (needsNotificationPermission) {
                // handle Notification permission dialog
                clickDialogButton(device!!, NOTIFICATION_ALLOW_BUTTON, "notification permission")
            }

            if (needsVpnPermission) {
                // handle VPN permission dialog
                clickDialogButton(device!!, VPN_DIALOG_OK_BUTTON, "VPN permission")
            }

            tryResolve(
                onView(withId(R.id.toolbar)),
                matches(
                    Matchers.anyOf(
                        hasDescendant(withText(R.string.state_connecting)),
                        hasDescendant(withText(R.string.state_connected))
                    )
                ),
                5
            )

            val isStillConnecting = runCatching {
                onView(withId(R.id.tv_connect_action_btn)).check(
                    matches(withText(R.string.action_cancel))
                )
            }.isSuccess
            if (takeScreenshots && isStillConnecting) {
                Screengrab.screenshot("connect_fragment_connecting_state")
            }

            tryResolve(
                onView(withId(R.id.toolbar)),
                matches(hasDescendant(withText(R.string.state_connected))),
                120
            )
            if (takeScreenshots) {
                Screengrab.screenshot("connect_fragment_connected_state")
            }
        }

        private const val CLICK_ATTEMPTS = 3
        private const val CLICK_EFFECT_TIMEOUT_MS = 5_000L
        private const val DIALOG_TIMEOUT_MS = 10_000L
        private const val POLL_INTERVAL_MS = 100L

        // The resource package stays "com.android.permissioncontroller" even on GMS images,
        // where the app package is "com.google.android.permissioncontroller".
        private val NOTIFICATION_ALLOW_BUTTON: BySelector =
            By.res(Pattern.compile(".*:id/permission_allow_button"))
        private val VPN_DIALOG_OK_BUTTON: BySelector =
            By.pkg("com.android.vpndialogs").res("android:id/button1")

        /**
         * Clicks the connect button and verifies the click had an effect: either [expectedDialog]
         * appears, or (if no dialog is expected) the VPN state changes. Espresso reports a click as
         * performed even when the InputDispatcher drops it, e.g. while the activity window is still
         * animating in after returning from another task. In that case the click is retried.
         */
        private fun clickConnectUntilHandled(device: UiDevice?, expectedDialog: BySelector?) {
            val stateBeforeClick = VpnStatusObservable.statusLiveData.value
            repeat(CLICK_ATTEMPTS) { attempt ->
                device?.waitForIdle()
                onView(withId(R.id.tv_connect_action_btn)).perform(click())

                val handled = if (expectedDialog != null) {
                    device!!.wait(Until.hasObject(expectedDialog), CLICK_EFFECT_TIMEOUT_MS)
                } else {
                    waitFor(CLICK_EFFECT_TIMEOUT_MS) {
                        VpnStatusObservable.statusLiveData.value != stateBeforeClick
                    }
                }
                if (handled) {
                    return
                }
                Log.w(TAG, "Connect click had no effect (attempt ${attempt + 1}), retrying")
            }
            throw AssertionError(
                "Connect button click had no effect after $CLICK_ATTEMPTS attempts"
            )
        }

        private fun clickDialogButton(device: UiDevice, selector: BySelector, name: String) {
            val button = device.wait(Until.findObject(selector), DIALOG_TIMEOUT_MS)
                ?: throw AssertionError("$name dialog did not appear within ${DIALOG_TIMEOUT_MS}ms")
            button.click()
            if (!device.wait(Until.gone(selector), DIALOG_TIMEOUT_MS)) {
                throw AssertionError("$name dialog did not close after clicking the button")
            }
        }

        private fun waitFor(timeoutMs: Long, condition: () -> Boolean): Boolean {
            val deadline = SystemClock.uptimeMillis() + timeoutMs
            while (SystemClock.uptimeMillis() < deadline) {
                if (condition()) {
                    return true
                }
                SystemClock.sleep(POLL_INTERVAL_MS)
            }
            return condition()
        }

        private const val TAG = "ConnectHelper"
    }
}
