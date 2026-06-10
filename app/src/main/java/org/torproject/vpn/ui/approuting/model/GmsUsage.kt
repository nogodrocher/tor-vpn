package org.torproject.vpn.ui.approuting.model

/**
 * Describes how an app depends on Google Mobile Services (GMS) / Google Services Framework (GSF),
 * broken down by which signal(s) matched. An app counts as using Google services when any flag is
 * set ([usesGoogleServices]).
 */
data class GmsUsage(
    /** Requests a GMS/GSF-related permission (e.g. READ_GSERVICES, C2DM RECEIVE, AD_ID). */
    val viaPermissions: Boolean,
    /** Declares the GMS SDK version meta-data (com.google.android.gms.version). */
    val viaMetadata: Boolean,
    /** Links the legacy Google Maps shared library (best-effort). */
    val viaLibrary: Boolean,
) {
    val usesGoogleServices: Boolean
        get() = viaPermissions || viaMetadata || viaLibrary

    companion object {
        val NONE = GmsUsage(viaPermissions = false, viaMetadata = false, viaLibrary = false)
    }
}
