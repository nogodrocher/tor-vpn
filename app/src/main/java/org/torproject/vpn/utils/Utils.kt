package org.torproject.vpn.utils

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ObjectAnimator
import android.animation.TimeAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.animation.AccelerateInterpolator
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.constraintlayout.widget.Guideline
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.PagingSource
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.transition.MaterialContainerTransform
import java.io.BufferedReader
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.serialization.json.Json
import org.torproject.onionmasq.BridgeLineParser
import org.torproject.onionmasq.BridgeLineParser.getIPtConfigFrom
import org.torproject.vpn.R
import org.torproject.vpn.vpn.DataUsage

private const val TAG = "Utils"

/**
 * Reusable configuration for JSON serialization
 */
val Json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    encodeDefaults = true
}

fun getTextColorAnimation(
    textView: TextView,
    startColorRes: Int,
    endColorRes: Int,
    duration: Int
): ObjectAnimator {
    val startColor = ContextCompat.getColor(textView.context, startColorRes)
    val endColor = ContextCompat.getColor(textView.context, endColorRes)
    // Log.d("ANIMATE", "setUI animate colors ${String.format("#%08X", 0xFFFFFFFF and startColor.toLong())} -> ${String.format("#%08X", 0xFFFFFFFF and endColor.toLong())}")
    val animator: ObjectAnimator =
        ObjectAnimator.ofArgb(textView, "textColor", startColor, endColor)
    animator.duration = (duration.toLong() - 50).coerceAtLeast(50)
    return animator
}

fun getVerticalBiasChangeAnimator(view: View, startSize: Float, endSize: Float): Animator {
    val animationDuration: Long = 250 // Animation duration in ms

    val animator = ValueAnimator.ofFloat(startSize, endSize)
    animator.duration = animationDuration

    animator.addUpdateListener { valueAnimator ->
        view.updateLayoutParams<ConstraintLayout.LayoutParams> {
            verticalBias = (valueAnimator.animatedValue as Float)
        }
    }
    return animator
}

fun getVisibilityAnimator(
    view: View,
    startVisibility: Int,
    endVisibility: Int,
    lifecycle: Lifecycle
): Animator? {
    if (startVisibility == endVisibility) {
        return null
    }

    if ((
            startVisibility != View.VISIBLE &&
                startVisibility != View.INVISIBLE &&
                startVisibility != View.GONE
            ) ||
        (
            endVisibility != View.VISIBLE &&
                endVisibility != View.INVISIBLE &&
                endVisibility != View.GONE
            )
    ) {
        throw IllegalArgumentException(
            "animated start or end visibility is neither VISIBLE, INVISIBLE or GONE"
        )
    }

    var animator: ValueAnimator? = null
    when (startVisibility) {
        View.VISIBLE -> {
            view.alpha = 1f
            view.visibility = View.VISIBLE
            animator = ValueAnimator.ofFloat(1f, 0f)
        }

        View.GONE, View.INVISIBLE -> {
            view.alpha = 0f
            view.visibility = View.VISIBLE
            if (endVisibility == View.VISIBLE) {
                animator = ValueAnimator.ofFloat(0f, 1f)
            }
        }
    }

    animator?.duration = 250
    animator?.addUpdateListener { valueAnimator ->
        view.alpha = valueAnimator.animatedValue as Float
    }
    animator?.addListener(object : AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: Animator) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                view.visibility = endVisibility
            }
        }
    })

    return animator
}

fun animateTextSizeChange(
    textView: TextView,
    startSize: Float,
    endSize: Float,
    lifecycle: Lifecycle,
    endCallback: () -> Unit
) {
    val animationDuration: Long = 6000 // Animation duration in ms

    val animator = ValueAnimator.ofFloat(startSize, endSize)
    animator.duration = animationDuration

    animator.addUpdateListener { valueAnimator ->
        textView.textSize = (valueAnimator.animatedValue as Float)
    }

    animator.addListener(object : AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: Animator) {
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                endCallback()
            }
        }
    })

    animator.start()
}

fun connectionStateGradientAnimation(
    drawable: Drawable,
    context: Context,
    @ColorRes sixColors: IntArray
) {
    val colors = sixColors.map { ContextCompat.getColor(context, it) }
    val duration = context.resources.getInteger(R.integer.default_transition_anim_duration)
    // val gradient = drawable as GradientDrawable
    val gd = GradientDrawable()
    gd.orientation = GradientDrawable.Orientation.TOP_BOTTOM
    val evaluator = ArgbEvaluator()
    val animator = TimeAnimator.ofFloat(0.0f, 1.0f)
    animator.duration = duration.toLong()
    animator.interpolator = AccelerateInterpolator()
    animator.addUpdateListener {
        val fraction = it.animatedFraction

        val newStart = evaluator.evaluate(fraction, colors[0], colors[3]) as Int
        val newMid = evaluator.evaluate(fraction, colors[1], colors[4]) as Int
        val newEnd = evaluator.evaluate(fraction, colors[2], colors[5]) as Int

        gd.colors = intArrayOf(newStart, newMid, newEnd)
        // TODO cant use gd here.... :(. custom view required.
        drawable.setTint(newMid)
    }

    animator.start()
}

fun isRunningOnMainThread(): Boolean {
    return Looper.getMainLooper().thread === Thread.currentThread()
}

fun getFormattedDate(timestamp: Long, locale: Locale?): String? {
    val sdf = SimpleDateFormat("dd/MM/yy, HH:mm:ss.SSS", locale)
    return sdf.format(timestamp)
}

fun updateDataUsage(lastDataUsage: DataUsage, downstreamData: Long, upstreamData: Long): DataUsage {
    val currentTimeStamp = System.currentTimeMillis()
    val timeDelta = ((currentTimeStamp - lastDataUsage.timeStamp) / 1000).coerceAtLeast(1)

    return DataUsage(
        downstreamData = downstreamData,
        upstreamData = upstreamData,
        timeStamp = currentTimeStamp,
        upstreamDataPerSec = (upstreamData - lastDataUsage.upstreamData) / timeDelta,
        downstreamDataPerSec = (downstreamData - lastDataUsage.downstreamData) / timeDelta
    )
}

fun formatBits(bits: Long): String {
    return if (bits < 1000000) {
        "%.2f Kbit".format(bits / 1000.0)
    } else if (bits < 1000000000) {
        "%.2f Mbit".format(bits / 1000000.0)
    } else {
        "%.2f Gbit".format(bits / 1000000000.0)
    }
}

fun formatBytes(bytes: Long): String = when {
    bytes < 1_000_000 -> "%.1f KB".format(bytes / 1_000.0)
    bytes < 1_000_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
    else -> "%.1f GB".format(bytes / 1_000_000_000.0)
}

fun formatBitRate(bitsPerSec: Long): String = when {
    bitsPerSec < 1_000 -> "$bitsPerSec bit/s"
    bitsPerSec < 1_000_000 -> "%.1f Kbit/s".format(bitsPerSec / 1_000.0)
    bitsPerSec < 1_000_000_000 -> "%.1f Mbit/s".format(bitsPerSec / 1_000_000.0)
    else -> "%.1f Gbit/s".format(bitsPerSec / 1_000_000_000.0)
}

fun formatByteRateToBitRate(bytesPerSec: Long): String {
    return formatBitRate(bytesPerSec * 8)
}

fun getDpInPx(context: Context, dp: Float): Int {
    val scale: Float = context.resources.displayMetrics.density
    return (dp * scale + 0.5f).toInt()
}

@DrawableRes
fun getFlagResByCountryCode(countryCode: String?): Int? {
    if (countryCode.isNullOrEmpty() || countryCode.length != 2) {
        Log.e(TAG, "$countryCode is an invalid country code")
        return null
    }

    val countryCodeCaps = countryCode.uppercase()
    if (!countryCodeCaps[0].isLetter() || !countryCodeCaps[1].isLetter()) {
        return null
    }

    return getFlagDrawableRes(countryCodeCaps)
}

fun getFlagByCountryCode(context: Context, countryCode: String?): Drawable? {
    val resID: Int = getFlagResByCountryCode(countryCode) ?: return null
    return try {
        ContextCompat.getDrawable(context, resID)
    } catch (e: Resources.NotFoundException) {
        null
    }
}

fun getCountryByCode(context: Context, code: String?): String {
    if (code != null) {
        return Locale.Builder().setRegion(code).build().displayCountry
    }
    return context.getString(R.string.unknown)
}

fun readAsset(context: Context, fileName: String): String {
    return context
        .assets
        .open(fileName)
        .bufferedReader()
        .use(BufferedReader::readText)
}

fun applyInsetsToGuideLineBottom(view: Guideline, defaultBottomPixels: Float = 0.0f) {
    ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
        val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
        val params = v.layoutParams as ConstraintLayout.LayoutParams
        params.guideEnd = insets.bottom + defaultBottomPixels.toInt()
        v.layoutParams = params
        return@setOnApplyWindowInsetsListener windowInsets
    }
}

fun applyInsetsToViewPadding(
    view: View,
    left: Boolean,
    top: Boolean,
    right: Boolean,
    bottom: Boolean,
    defaultLeft: Float = 0.0f,
    defaultTop: Float = 0.0f,
    defaultRight: Float = 0.0f,
    defaultBottom: Float = 0.0f
) {
    ViewCompat.setOnApplyWindowInsetsListener(view) { v, windowInsets ->
        val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
        if (left) {
            v.setPadding(
                insets.left + defaultLeft.toInt(),
                v.paddingTop,
                v.paddingRight,
                v.paddingBottom
            )
        }
        if (right) {
            v.setPadding(
                v.paddingLeft,
                v.paddingTop,
                insets.right + defaultRight.toInt(),
                v.paddingBottom
            )
        }
        if (bottom) {
            v.setPadding(
                v.paddingLeft,
                v.paddingTop,
                v.paddingRight,
                insets.bottom + defaultBottom.toInt()
            )
        }
        if (top) {
            v.setPadding(
                v.paddingLeft,
                insets.top + defaultTop.toInt(),
                v.paddingRight,
                v.paddingBottom
            )
        }
        return@setOnApplyWindowInsetsListener windowInsets
    }
}

fun Fragment.applyDefaultContainerSharedElementTransition() {
    val duration = resources.getInteger(R.integer.default_transition_anim_duration).toLong()
    val containerColor = ContextCompat.getColor(requireContext(), R.color.surface)
    sharedElementEnterTransition = MaterialContainerTransform().apply {
        this.duration = duration
        scrimColor = Color.TRANSPARENT
        drawingViewId = R.id.nav_host_fragment_activity_main
        setAllContainerColors(containerColor)
    }
    sharedElementReturnTransition = MaterialContainerTransform().apply {
        this.duration = duration
        scrimColor = Color.TRANSPARENT
        drawingViewId = R.id.nav_host_fragment_activity_main
        setAllContainerColors(containerColor)
    }
}

fun String.isValidBridgeLine(): Boolean {
    return getIPtConfigFrom(this)?.let { true } ?: false
}

fun String.bridgeType(): String? {
    return getIPtConfigFrom(this)?.bridgeType
}

fun String.capitalizeFirstChar(): String {
    return this.replaceFirstChar {
        if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
    }
}

fun getBridgeTypeLabelRes(type: String?): Int? {
    return when (type) {
        BridgeLineParser.WEBTUNNEL -> R.string.webtunnel_label
        BridgeLineParser.OBFS4 -> R.string.obfs4_label
        BridgeLineParser.SNOWFLAKE -> R.string.snowflake_label
        else -> null
    }
}

fun getBridgeTypeLabel(c: Context, type: String?): String {
    return getBridgeTypeLabelRes(type)?.let { c.getString(it) } ?: ""
}

fun PreferenceHelper.Companion.BridgeType.getDisplayLabelRes(
    bridgeLines: List<String>
): Pair<Int, Int?> {
    return when (this) {
        PreferenceHelper.Companion.BridgeType.None -> R.string.connect_direct_to_tor to null
        PreferenceHelper.Companion.BridgeType.Snowflake -> R.string.snowflake_built_in to null
        PreferenceHelper.Companion.BridgeType.Obfs4 -> R.string.obfs4_built_in to null
        PreferenceHelper.Companion.BridgeType.Manual -> {
            val uniqueTypes = bridgeLines.mapNotNull { it.bridgeType() }.toSet()
            if (uniqueTypes.size > 1) {
                return R.string.multiple_added_by_you to null
            }
            val firstType = uniqueTypes.firstOrNull() ?: BridgeLineParser.VANILLA
            val typeLabelRes = getBridgeTypeLabelRes(firstType)
            if (typeLabelRes == null) {
                R.string.bridge_type_added_by_you to R.string.bridges
            } else {
                R.string.bridge_type_added_by_you to typeLabelRes
            }
        }
    }
}

fun PreferenceHelper.Companion.BridgeType.getDisplayLabel(
    context: Context,
    bridgeLines: List<String>
): String {
    val (resId, argResId) = getDisplayLabelRes(bridgeLines)
    return if (argResId != null) {
        context.getString(resId, context.getString(argResId)).trim()
    } else {
        context.getString(resId)
    }
}

@Suppress("DEPRECATION")
fun Fragment.setStatusBarColor(
    appBarLayout: AppBarLayout? = null,
    @ColorRes colorRes: Int? = null
) {
    // statusBarColor is deprecated and a no-op on API 35+ with edge-to-edge
    // https://developer.android.com/about/versions/16/behavior-changes-16#edge-to-edge
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) return
    if (appBarLayout != null) {
        appBarLayout.addOnOffsetChangedListener { _, _ ->
            requireActivity().window.statusBarColor = appBarLayout.solidColor
        }
    } else if (colorRes != null) {
        requireActivity().window.statusBarColor = ContextCompat.getColor(requireContext(), colorRes)
    }
}

/**
 * Apply system window insets to the fragment container and the AppBarLayout.
 *
 * - Pads `contentView` using system bar insets and adds `activityPaddingBottom` to the bottom.
 * - Pads `appBarLayout` using top and horizontal system bar insets.
 */
fun setupFragmentContainerInsets(
    contentView: View? = null,
    appBarLayout: AppBarLayout? = null,
    activityPaddingBottom: Int = 0
) {
    contentView?.let { view ->
        ViewCompat.setOnApplyWindowInsetsListener(view) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())

            val bottomPadding = activityPaddingBottom.takeIf { it != 0 } ?: systemBars.bottom

            view.updatePadding(
                left = systemBars.left,
                top = view.paddingTop,
                right = systemBars.right,
                bottom = bottomPadding
            )

            windowInsets
        }
    }

    appBarLayout?.let {
        ViewCompat.setOnApplyWindowInsetsListener(it) { view, windowInsets ->
            val systemBars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())

            view.updatePadding(
                left = systemBars.left,
                top = systemBars.top,
                right = systemBars.right
            )

            windowInsets
        }
    }
}

/**
 * Loads icon for the given package as bitmap
 */
@Composable
fun getIconForPackage(
    packageName: String,
    context: Context = LocalContext.current,
    isPreview: Boolean = LocalInspectionMode.current
): ImageBitmap {
    if (isPreview) {
        return createBitmap(1, 1).apply {
            eraseColor(Color.GRAY)
        }.asImageBitmap()
    }

    return try {
        val packageInfo = context.packageManager.getPackageInfo(packageName, 0)
        val icon = packageInfo.applicationInfo!!.loadIcon(context.packageManager)
        if (icon.intrinsicWidth > 0 && icon.intrinsicHeight > 0) {
            icon.toBitmap(96, 96)
        } else {
            context.packageManager.defaultActivityIcon.toBitmap(96, 96)
        }
    } catch (exception: Exception) {
        Log.e(TAG, "Failed to get icon for package!", exception)
        context.packageManager.defaultActivityIcon.toBitmap(96, 96)
    }.asImageBitmap()
}

/**
 * Returns a launch intent for the package if exists
 */
fun getLaunchIntent(context: Context, packageName: String): Intent? {
    val intent = when {
        isTv(context) -> context.packageManager.getLeanbackLaunchIntentForPackage(packageName)
        else -> context.packageManager.getLaunchIntentForPackage(packageName)
    } ?: return null

    return intent.apply {
        addCategory(
            if (isTv(context)) {
                Intent.CATEGORY_LEANBACK_LAUNCHER
            } else {
                Intent.CATEGORY_LAUNCHER
            }
        )
    }
}

/**
 * Returns a distinct flow of paging objects loaded from the database
 */
fun <T : Any> distinctPagedFlow(
    pageSize: Int = 20,
    enablePlaceholders: Boolean = false,
    data: () -> PagingSource<Int, T>
): Flow<PagingData<T>> = Pager(
    config = PagingConfig(enablePlaceholders = enablePlaceholders, pageSize = pageSize),
    pagingSourceFactory = data
).flow.distinctUntilChanged()

/**
 * Whether this device is TV
 */
private fun isTv(context: Context): Boolean {
    return context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
}

/**
 * Returns drawable representing country's flag
 */
@DrawableRes
private fun getFlagDrawableRes(countryCode: String): Int? {
    return when (countryCode) {
        "AC" -> R.drawable.flag_1f1e6_1f1e8
        "AD" -> R.drawable.flag_1f1e6_1f1e9
        "AE" -> R.drawable.flag_1f1e6_1f1ea
        "AF" -> R.drawable.flag_1f1e6_1f1eb
        "AG" -> R.drawable.flag_1f1e6_1f1ec
        "AI" -> R.drawable.flag_1f1e6_1f1ee
        "AL" -> R.drawable.flag_1f1e6_1f1f1
        "AM" -> R.drawable.flag_1f1e6_1f1f2
        "AO" -> R.drawable.flag_1f1e6_1f1f4
        "AQ" -> R.drawable.flag_1f1e6_1f1f6
        "AR" -> R.drawable.flag_1f1e6_1f1f7
        "AS" -> R.drawable.flag_1f1e6_1f1f8
        "AT" -> R.drawable.flag_1f1e6_1f1f9
        "AU" -> R.drawable.flag_1f1e6_1f1fa
        "AW" -> R.drawable.flag_1f1e6_1f1fc
        "AX" -> R.drawable.flag_1f1e6_1f1fd
        "AZ" -> R.drawable.flag_1f1e6_1f1ff
        "BA" -> R.drawable.flag_1f1e7_1f1e6
        "BB" -> R.drawable.flag_1f1e7_1f1e7
        "BD" -> R.drawable.flag_1f1e7_1f1e9
        "BE" -> R.drawable.flag_1f1e7_1f1ea
        "BF" -> R.drawable.flag_1f1e7_1f1eb
        "BG" -> R.drawable.flag_1f1e7_1f1ec
        "BH" -> R.drawable.flag_1f1e7_1f1ed
        "BI" -> R.drawable.flag_1f1e7_1f1ee
        "BJ" -> R.drawable.flag_1f1e7_1f1ef
        "BL" -> R.drawable.flag_1f1e7_1f1f1
        "BM" -> R.drawable.flag_1f1e7_1f1f2
        "BN" -> R.drawable.flag_1f1e7_1f1f3
        "BO" -> R.drawable.flag_1f1e7_1f1f4
        "BQ" -> R.drawable.flag_1f1e7_1f1f6
        "BR" -> R.drawable.flag_1f1e7_1f1f7
        "BS" -> R.drawable.flag_1f1e7_1f1f8
        "BT" -> R.drawable.flag_1f1e7_1f1f9
        "BV" -> R.drawable.flag_1f1e7_1f1fb
        "BW" -> R.drawable.flag_1f1e7_1f1fc
        "BY" -> R.drawable.flag_1f1e7_1f1fe
        "BZ" -> R.drawable.flag_1f1e7_1f1ff
        "CA" -> R.drawable.flag_1f1e8_1f1e6
        "CC" -> R.drawable.flag_1f1e8_1f1e8
        "CD" -> R.drawable.flag_1f1e8_1f1e9
        "CF" -> R.drawable.flag_1f1e8_1f1eb
        "CG" -> R.drawable.flag_1f1e8_1f1ec
        "CH" -> R.drawable.flag_1f1e8_1f1ed
        "CI" -> R.drawable.flag_1f1e8_1f1ee
        "CK" -> R.drawable.flag_1f1e8_1f1f0
        "CL" -> R.drawable.flag_1f1e8_1f1f1
        "CM" -> R.drawable.flag_1f1e8_1f1f2
        "CN" -> R.drawable.flag_1f1e8_1f1f3
        "CO" -> R.drawable.flag_1f1e8_1f1f4
        "CR" -> R.drawable.flag_1f1e8_1f1f7
        "CU" -> R.drawable.flag_1f1e8_1f1fa
        "CV" -> R.drawable.flag_1f1e8_1f1fb
        "CW" -> R.drawable.flag_1f1e8_1f1fc
        "CX" -> R.drawable.flag_1f1e8_1f1fd
        "CY" -> R.drawable.flag_1f1e8_1f1fe
        "CZ" -> R.drawable.flag_1f1e8_1f1ff
        "DE" -> R.drawable.flag_1f1e9_1f1ea
        "DG" -> R.drawable.flag_1f1e9_1f1ec
        "DJ" -> R.drawable.flag_1f1e9_1f1ef
        "DK" -> R.drawable.flag_1f1e9_1f1f0
        "DM" -> R.drawable.flag_1f1e9_1f1f2
        "DO" -> R.drawable.flag_1f1e9_1f1f4
        "DZ" -> R.drawable.flag_1f1e9_1f1ff
        "EA" -> R.drawable.flag_1f1ea_1f1e8
        "EC" -> R.drawable.flag_1f1ea_1f1ea
        "EG" -> R.drawable.flag_1f1ea_1f1ec
        "EH" -> R.drawable.flag_1f1ea_1f1ed
        "ER" -> R.drawable.flag_1f1ea_1f1f7
        "ES" -> R.drawable.flag_1f1ea_1f1f8
        "ET" -> R.drawable.flag_1f1ea_1f1f9
        "EU" -> R.drawable.flag_1f1ea_1f1fa
        "FI" -> R.drawable.flag_1f1eb_1f1ee
        "FJ" -> R.drawable.flag_1f1eb_1f1ef
        "FK" -> R.drawable.flag_1f1eb_1f1f0
        "FM" -> R.drawable.flag_1f1eb_1f1f2
        "FO" -> R.drawable.flag_1f1eb_1f1f4
        "FR" -> R.drawable.flag_1f1eb_1f1f7
        "GA" -> R.drawable.flag_1f1ec_1f1e6
        "GB" -> R.drawable.flag_1f1ec_1f1e7
        "GD" -> R.drawable.flag_1f1ec_1f1e9
        "GE" -> R.drawable.flag_1f1ec_1f1ea
        "GF" -> R.drawable.flag_1f1ec_1f1eb
        "GG" -> R.drawable.flag_1f1ec_1f1ec
        "GH" -> R.drawable.flag_1f1ec_1f1ed
        "GI" -> R.drawable.flag_1f1ec_1f1ee
        "GL" -> R.drawable.flag_1f1ec_1f1f1
        "GM" -> R.drawable.flag_1f1ec_1f1f2
        "GN" -> R.drawable.flag_1f1ec_1f1f3
        "GP" -> R.drawable.flag_1f1ec_1f1f5
        "GQ" -> R.drawable.flag_1f1ec_1f1f6
        "GR" -> R.drawable.flag_1f1ec_1f1f7
        "GS" -> R.drawable.flag_1f1ec_1f1f8
        "GT" -> R.drawable.flag_1f1ec_1f1f9
        "GU" -> R.drawable.flag_1f1ec_1f1fa
        "GW" -> R.drawable.flag_1f1ec_1f1fc
        "GY" -> R.drawable.flag_1f1ec_1f1fe
        "HK" -> R.drawable.flag_1f1ed_1f1f0
        "HM" -> R.drawable.flag_1f1ed_1f1f2
        "HN" -> R.drawable.flag_1f1ed_1f1f3
        "HR" -> R.drawable.flag_1f1ed_1f1f7
        "HT" -> R.drawable.flag_1f1ed_1f1f9
        "HU" -> R.drawable.flag_1f1ed_1f1fa
        "ID" -> R.drawable.flag_1f1ee_1f1e9
        "IE" -> R.drawable.flag_1f1ee_1f1ea
        "IL" -> R.drawable.flag_1f1ee_1f1f1
        "IM" -> R.drawable.flag_1f1ee_1f1f2
        "IN" -> R.drawable.flag_1f1ee_1f1f3
        "IO" -> R.drawable.flag_1f1ee_1f1f4
        "IQ" -> R.drawable.flag_1f1ee_1f1f6
        "IR" -> R.drawable.flag_1f1ee_1f1f7
        "IS" -> R.drawable.flag_1f1ee_1f1f8
        "IT" -> R.drawable.flag_1f1ee_1f1f9
        "JE" -> R.drawable.flag_1f1ef_1f1ea
        "JM" -> R.drawable.flag_1f1ef_1f1f2
        "JO" -> R.drawable.flag_1f1ef_1f1f4
        "JP" -> R.drawable.flag_1f1ef_1f1f5
        "KE" -> R.drawable.flag_1f1f0_1f1ea
        "KG" -> R.drawable.flag_1f1f0_1f1ec
        "KH" -> R.drawable.flag_1f1f0_1f1ed
        "KI" -> R.drawable.flag_1f1f0_1f1ee
        "KM" -> R.drawable.flag_1f1f0_1f1f2
        "KN" -> R.drawable.flag_1f1f0_1f1f3
        "KP" -> R.drawable.flag_1f1f0_1f1f5
        "KR" -> R.drawable.flag_1f1f0_1f1f7
        "KW" -> R.drawable.flag_1f1f0_1f1fc
        "KY" -> R.drawable.flag_1f1f0_1f1fe
        "KZ" -> R.drawable.flag_1f1f0_1f1ff
        "LA" -> R.drawable.flag_1f1f1_1f1e6
        "LB" -> R.drawable.flag_1f1f1_1f1e7
        "LC" -> R.drawable.flag_1f1f1_1f1e8
        "LI" -> R.drawable.flag_1f1f1_1f1ee
        "LK" -> R.drawable.flag_1f1f1_1f1f0
        "LR" -> R.drawable.flag_1f1f1_1f1f7
        "LS" -> R.drawable.flag_1f1f1_1f1f8
        "LT" -> R.drawable.flag_1f1f1_1f1f9
        "LU" -> R.drawable.flag_1f1f1_1f1fa
        "LV" -> R.drawable.flag_1f1f1_1f1fb
        "LY" -> R.drawable.flag_1f1f1_1f1fe
        "MA" -> R.drawable.flag_1f1f2_1f1e6
        "MC" -> R.drawable.flag_1f1f2_1f1e8
        "MD" -> R.drawable.flag_1f1f2_1f1e9
        "ME" -> R.drawable.flag_1f1f2_1f1ea
        "MF" -> R.drawable.flag_1f1f2_1f1eb
        "MG" -> R.drawable.flag_1f1f2_1f1ec
        "MH" -> R.drawable.flag_1f1f2_1f1ed
        "MK" -> R.drawable.flag_1f1f2_1f1f0
        "ML" -> R.drawable.flag_1f1f2_1f1f1
        "MM" -> R.drawable.flag_1f1f2_1f1f2
        "MN" -> R.drawable.flag_1f1f2_1f1f3
        "MO" -> R.drawable.flag_1f1f2_1f1f4
        "MP" -> R.drawable.flag_1f1f2_1f1f5
        "MQ" -> R.drawable.flag_1f1f2_1f1f6
        "MR" -> R.drawable.flag_1f1f2_1f1f7
        "MS" -> R.drawable.flag_1f1f2_1f1f8
        "MT" -> R.drawable.flag_1f1f2_1f1f9
        "MU" -> R.drawable.flag_1f1f2_1f1fa
        "MV" -> R.drawable.flag_1f1f2_1f1fb
        "MW" -> R.drawable.flag_1f1f2_1f1fc
        "MX" -> R.drawable.flag_1f1f2_1f1fd
        "MY" -> R.drawable.flag_1f1f2_1f1fe
        "MZ" -> R.drawable.flag_1f1f2_1f1ff
        "NA" -> R.drawable.flag_1f1f3_1f1e6
        "NC" -> R.drawable.flag_1f1f3_1f1e8
        "NE" -> R.drawable.flag_1f1f3_1f1ea
        "NF" -> R.drawable.flag_1f1f3_1f1eb
        "NG" -> R.drawable.flag_1f1f3_1f1ec
        "NI" -> R.drawable.flag_1f1f3_1f1ee
        "NL" -> R.drawable.flag_1f1f3_1f1f1
        "NO" -> R.drawable.flag_1f1f3_1f1f4
        "NP" -> R.drawable.flag_1f1f3_1f1f5
        "NR" -> R.drawable.flag_1f1f3_1f1f7
        "NU" -> R.drawable.flag_1f1f3_1f1fa
        "NZ" -> R.drawable.flag_1f1f3_1f1ff
        "OM" -> R.drawable.flag_1f1f4_1f1f2
        "PA" -> R.drawable.flag_1f1f5_1f1e6
        "PE" -> R.drawable.flag_1f1f5_1f1ea
        "PF" -> R.drawable.flag_1f1f5_1f1eb
        "PG" -> R.drawable.flag_1f1f5_1f1ec
        "PH" -> R.drawable.flag_1f1f5_1f1ed
        "PK" -> R.drawable.flag_1f1f5_1f1f0
        "PL" -> R.drawable.flag_1f1f5_1f1f1
        "PM" -> R.drawable.flag_1f1f5_1f1f2
        "PN" -> R.drawable.flag_1f1f5_1f1f3
        "PR" -> R.drawable.flag_1f1f5_1f1f7
        "PS" -> R.drawable.flag_1f1f5_1f1f8
        "PT" -> R.drawable.flag_1f1f5_1f1f9
        "PW" -> R.drawable.flag_1f1f5_1f1fc
        "PY" -> R.drawable.flag_1f1f5_1f1fe
        "QA" -> R.drawable.flag_1f1f6_1f1e6
        "RE" -> R.drawable.flag_1f1f7_1f1ea
        "RO" -> R.drawable.flag_1f1f7_1f1f4
        "RS" -> R.drawable.flag_1f1f7_1f1f8
        "RU" -> R.drawable.flag_1f1f7_1f1fa
        "RW" -> R.drawable.flag_1f1f7_1f1fc
        "SA" -> R.drawable.flag_1f1f8_1f1e6
        "SB" -> R.drawable.flag_1f1f8_1f1e7
        "SC" -> R.drawable.flag_1f1f8_1f1e8
        "SD" -> R.drawable.flag_1f1f8_1f1e9
        "SE" -> R.drawable.flag_1f1f8_1f1ea
        "SG" -> R.drawable.flag_1f1f8_1f1ec
        "SH" -> R.drawable.flag_1f1f8_1f1ed
        "SI" -> R.drawable.flag_1f1f8_1f1ee
        "SJ" -> R.drawable.flag_1f1f8_1f1ef
        "SK" -> R.drawable.flag_1f1f8_1f1f0
        "SL" -> R.drawable.flag_1f1f8_1f1f1
        "SM" -> R.drawable.flag_1f1f8_1f1f2
        "SN" -> R.drawable.flag_1f1f8_1f1f3
        "SO" -> R.drawable.flag_1f1f8_1f1f4
        "SR" -> R.drawable.flag_1f1f8_1f1f7
        "SS" -> R.drawable.flag_1f1f8_1f1f8
        "ST" -> R.drawable.flag_1f1f8_1f1f9
        "SV" -> R.drawable.flag_1f1f8_1f1fb
        "SX" -> R.drawable.flag_1f1f8_1f1fd
        "SY" -> R.drawable.flag_1f1f8_1f1fe
        "SZ" -> R.drawable.flag_1f1f8_1f1ff
        "TC" -> R.drawable.flag_1f1f9_1f1e8
        "TD" -> R.drawable.flag_1f1f9_1f1e9
        "TF" -> R.drawable.flag_1f1f9_1f1eb
        "TG" -> R.drawable.flag_1f1f9_1f1ec
        "TH" -> R.drawable.flag_1f1f9_1f1ed
        "TJ" -> R.drawable.flag_1f1f9_1f1ef
        "TK" -> R.drawable.flag_1f1f9_1f1f0
        "TL" -> R.drawable.flag_1f1f9_1f1f1
        "TM" -> R.drawable.flag_1f1f9_1f1f2
        "TN" -> R.drawable.flag_1f1f9_1f1f3
        "TO" -> R.drawable.flag_1f1f9_1f1f4
        "TR" -> R.drawable.flag_1f1f9_1f1f7
        "TT" -> R.drawable.flag_1f1f9_1f1f9
        "TV" -> R.drawable.flag_1f1f9_1f1fb
        "TW" -> R.drawable.flag_1f1f9_1f1fc
        "TZ" -> R.drawable.flag_1f1f9_1f1ff
        "UA" -> R.drawable.flag_1f1fa_1f1e6
        "UG" -> R.drawable.flag_1f1fa_1f1ec
        "UM" -> R.drawable.flag_1f1fa_1f1f2
        "UN" -> R.drawable.flag_1f1fa_1f1f3
        "US" -> R.drawable.flag_1f1fa_1f1f8
        "UY" -> R.drawable.flag_1f1fa_1f1fe
        "UZ" -> R.drawable.flag_1f1fa_1f1ff
        "VA" -> R.drawable.flag_1f1fb_1f1e6
        "VC" -> R.drawable.flag_1f1fb_1f1e8
        "VE" -> R.drawable.flag_1f1fb_1f1ea
        "VG" -> R.drawable.flag_1f1fb_1f1ec
        "VI" -> R.drawable.flag_1f1fb_1f1ee
        "VN" -> R.drawable.flag_1f1fb_1f1f3
        "VU" -> R.drawable.flag_1f1fb_1f1fa
        "WF" -> R.drawable.flag_1f1fc_1f1eb
        "WS" -> R.drawable.flag_1f1fc_1f1f8
        "YE" -> R.drawable.flag_1f1fe_1f1ea
        "YT" -> R.drawable.flag_1f1fe_1f1f9
        "ZA" -> R.drawable.flag_1f1ff_1f1e6
        "ZM" -> R.drawable.flag_1f1ff_1f1f2
        "ZW" -> R.drawable.flag_1f1ff_1f1fc
        else -> null
    }
}
