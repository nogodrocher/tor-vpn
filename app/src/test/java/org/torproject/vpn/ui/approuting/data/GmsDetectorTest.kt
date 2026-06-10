package org.torproject.vpn.ui.approuting.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for the pure GMS/GSF detection logic in [GmsDetector].
 */
class GmsDetectorTest {

    @Test
    fun flagsAppRequestingGmsPermission() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = arrayOf(
                "android.permission.INTERNET",
                "com.google.android.providers.gsf.permission.READ_GSERVICES",
            ),
            metaDataKeys = null,
            sharedLibraryFiles = null,
        )
        assertTrue(usage.viaPermissions)
        assertFalse(usage.viaMetadata)
        assertFalse(usage.viaLibrary)
        assertTrue(usage.usesGoogleServices)
    }

    @Test
    fun flagsAppRequestingC2dmReceivePermission() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = arrayOf("com.google.android.c2dm.permission.RECEIVE"),
            metaDataKeys = null,
            sharedLibraryFiles = null,
        )
        assertTrue(usage.viaPermissions)
        assertTrue(usage.usesGoogleServices)
    }

    @Test
    fun flagsAppWithLegacyC2dMessagePermission() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = arrayOf("com.example.app.permission.C2D_MESSAGE"),
            metaDataKeys = null,
            sharedLibraryFiles = null,
        )
        assertTrue(usage.viaPermissions)
        assertTrue(usage.usesGoogleServices)
    }

    @Test
    fun flagsAppWithGmsVersionMetadata() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = arrayOf("android.permission.INTERNET"),
            metaDataKeys = setOf("com.google.android.gms.version"),
            sharedLibraryFiles = null,
        )
        assertFalse(usage.viaPermissions)
        assertTrue(usage.viaMetadata)
        assertTrue(usage.usesGoogleServices)
    }

    @Test
    fun flagsAppLinkingMapsLibrary() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = null,
            metaDataKeys = null,
            sharedLibraryFiles = arrayOf("/system/framework/com.google.android.maps.jar"),
        )
        assertTrue(usage.viaLibrary)
        assertTrue(usage.usesGoogleServices)
    }

    @Test
    fun reportsMultipleSignalsIndependently() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = arrayOf("com.google.android.gms.permission.AD_ID"),
            metaDataKeys = setOf("com.google.android.gms.version"),
            sharedLibraryFiles = arrayOf("/system/framework/com.google.android.maps.jar"),
        )
        assertTrue(usage.viaPermissions)
        assertTrue(usage.viaMetadata)
        assertTrue(usage.viaLibrary)
        assertTrue(usage.usesGoogleServices)
    }

    @Test
    fun doesNotFlagCleanApp() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = arrayOf(
                "android.permission.INTERNET",
                "android.permission.ACCESS_NETWORK_STATE",
            ),
            metaDataKeys = setOf("some.other.metadata"),
            sharedLibraryFiles = arrayOf("/system/framework/androidx.window.extensions.jar"),
        )
        assertFalse(usage.viaPermissions)
        assertFalse(usage.viaMetadata)
        assertFalse(usage.viaLibrary)
        assertFalse(usage.usesGoogleServices)
    }

    @Test
    fun doesNotFlagAppWithNoSignals() {
        val usage = GmsDetector.detectGmsUsage(
            requestedPermissions = null,
            metaDataKeys = null,
            sharedLibraryFiles = null,
        )
        assertFalse(usage.usesGoogleServices)
    }
}
