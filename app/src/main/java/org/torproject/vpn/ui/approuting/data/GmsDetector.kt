package org.torproject.vpn.ui.approuting.data

import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import org.torproject.vpn.ui.approuting.model.GmsUsage

/**
 * Detects whether an app depends on Google Mobile Services (GMS) or the Google Services
 * Framework (GSF), and whether GMS/GSF are present on the device at all.
 *
 * An app is considered to "use Google services" if _any_ of the following per-app signals match:
 *  - it requests a GMS/GSF-related permission (see [GMS_PERMISSIONS] / [C2D_MESSAGE_SUFFIX]),
 *  - it declares the GMS SDK version meta-data ([GMS_VERSION_METADATA]) — the canonical marker
 *    that an app links the GMS client SDK,
 *  - it links the legacy Google Maps shared library ([MAPS_LIBRARY]) — best-effort, since there is
 *    no clean public API to read arbitrary <uses-library> entries.
 *
 * Device presence ([isGmsAvailableOnDevice]) is intentionally kept separate from the per-app flag:
 * an app can bundle/declare GMS dependencies even on a de-Googled device that lacks GMS, and that is
 * precisely the case worth surfacing.
 */
class GmsDetector(private val pm: PackageManager) {

    companion object {
        /** Core Google service packages whose presence indicates GMS/GSF is available on the device. */
        val GMS_PACKAGES = setOf(
            "com.google.android.gms",   // Google Mobile Services
            "com.google.android.gsf",   // Google Services Framework
        )

        /** GMS/GSF-related permissions an app requests when it integrates Google services. */
        val GMS_PERMISSIONS = setOf(
            "com.google.android.providers.gsf.permission.READ_GSERVICES",
            "com.google.android.c2dm.permission.RECEIVE",   // FCM / GCM push
            "com.google.android.gms.permission.AD_ID",      // advertising ID
        )

        /** Legacy per-app GCM permission, declared as "<app.package>.permission.C2D_MESSAGE". */
        const val C2D_MESSAGE_SUFFIX = ".permission.C2D_MESSAGE"

        /** Meta-data key written by the GMS SDK into an app's manifest. */
        const val GMS_VERSION_METADATA = "com.google.android.gms.version"

        /** Legacy Google Maps API v1 shared library. */
        const val MAPS_LIBRARY = "com.google.android.maps"

        /**
         * Pure detection logic, operating on plain values so it can be unit-tested without Android
         * framework types. Returns a [GmsUsage] describing which signal(s) matched.
         */
        fun detectGmsUsage(
            requestedPermissions: Array<String>?,
            metaDataKeys: Set<String>?,
            sharedLibraryFiles: Array<String>?,
        ): GmsUsage = GmsUsage(
            viaPermissions = requestedPermissions?.any { permission ->
                permission in GMS_PERMISSIONS || permission.endsWith(C2D_MESSAGE_SUFFIX)
            } == true,
            viaMetadata = metaDataKeys?.contains(GMS_VERSION_METADATA) == true,
            viaLibrary = sharedLibraryFiles?.any { it.contains(MAPS_LIBRARY) } == true,
        )
    }

    /** True if Google Mobile Services or the Google Services Framework is installed on the device. */
    fun isGmsAvailableOnDevice(): Boolean = GMS_PACKAGES.any { isPackageInstalled(it) }

    /**
     * Describes how the given app depends on Google services. The [packageInfo] should be queried
     * with [PackageManager.GET_PERMISSIONS] and [PackageManager.GET_META_DATA] so the permission and
     * meta-data signals are populated.
     */
    fun detectGmsUsage(packageInfo: PackageInfo): GmsUsage {
        val appInfo = packageInfo.applicationInfo
        return detectGmsUsage(
            requestedPermissions = packageInfo.requestedPermissions,
            metaDataKeys = appInfo?.metaData?.keySet(),
            sharedLibraryFiles = appInfo?.sharedLibraryFiles,
        )
    }

    private fun isPackageInstalled(packageName: String): Boolean {
        return try {
            pm.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
