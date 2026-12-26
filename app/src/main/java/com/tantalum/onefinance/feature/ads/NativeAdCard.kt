package com.tantalum.onefinance.feature.ads

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.widget.ImageView
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.isVisible
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView
import com.tantalum.onefinance.R
import com.tantalum.onefinance.data.ads.AdPlacement
import com.tantalum.onefinance.data.ads.AdsManager
import com.tantalum.onefinance.data.ads.AdsPolicy
import com.tantalum.onefinance.data.ads.NativeAdStore
import kotlinx.coroutines.flow.first
import org.koin.compose.koinInject

/** The ad for [placement], requested when the screen opens. Null for Pro users, offline, or until it loads. */
@Composable
fun rememberNativeAd(placement: AdPlacement): NativeAd? {
    val store: NativeAdStore = koinInject()
    val ads: AdsManager = koinInject()
    val enabled by ads.adsEnabled.collectAsStateWithLifecycle()
    LaunchedEffect(enabled) { if (enabled) store.load(placement) }
    val ad by store.ad(placement).collectAsStateWithLifecycle()
    return ad.takeIf { enabled }
}

/**
 * Whether [ad] may take its place at [slotIndex] (null: the list has no place for one). It only
 * enters while that spot is off screen, so rows never jump under a finger; otherwise it waits for
 * the next visit.
 */
@Composable
fun rememberEntersOffScreen(ad: NativeAd?, list: LazyListState, slotIndex: Int?): Boolean {
    var placed by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ad == null, slotIndex) {
        if (ad == null || slotIndex == null) { placed = false; return@LaunchedEffect }
        if (placed) return@LaunchedEffect
        // Wait until the rows above the slot are actually laid out.
        val layout = snapshotFlow { list.layoutInfo }.first { it.totalItemsCount >= slotIndex && it.visibleItemsInfo.isNotEmpty() }
        placed = AdsPolicy.belowVisibleArea(slotIndex, layout.visibleItemsInfo.lastOrNull()?.index)
    }
    return placed && ad != null && slotIndex != null
}

/** A native ad styled like [com.tantalum.onefinance.core.designsystem.AppCard], always labelled as an ad. */
@Composable
fun NativeAdCard(ad: NativeAd, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    key(ad) {
        Surface(modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = scheme.surfaceContainer) {
            AndroidView(
                modifier = Modifier.fillMaxWidth(),
                factory = { context ->
                    @Suppress("InflateParams") // Compose supplies the layout params.
                    val view = LayoutInflater.from(context).inflate(R.layout.native_ad_card, null) as NativeAdView
                    view.apply { bind(ad) }
                },
                update = { view ->
                    val density = view.resources.displayMetrics.density
                    fun pill(color: Int, radius: Float) = GradientDrawable().apply { setColor(color); cornerRadius = radius * density }
                    view.findViewById<TextView>(R.id.ad_badge).apply {
                        setTextColor(scheme.onSecondaryContainer.toArgb())
                        background = pill(scheme.secondaryContainer.toArgb(), 6f)
                    }
                    view.findViewById<TextView>(R.id.ad_headline).setTextColor(scheme.onSurface.toArgb())
                    view.findViewById<TextView>(R.id.ad_body).setTextColor(scheme.onSurfaceVariant.toArgb())
                    view.findViewById<TextView>(R.id.ad_action).apply {
                        setTextColor(scheme.primary.toArgb())
                        background = pill(scheme.surfaceContainerHighest.toArgb(), 24f)
                    }
                },
                onRelease = { it.destroy() },
            )
        }
    }
}

/** Only these assets are tappable; the card itself is not. */
private fun NativeAdView.bind(ad: NativeAd) {
    val headline = findViewById<TextView>(R.id.ad_headline)
    val body = findViewById<TextView>(R.id.ad_body)
    val action = findViewById<TextView>(R.id.ad_action)
    val icon = findViewById<ImageView>(R.id.ad_icon)
    fun TextView.show(value: String?) { text = value; isVisible = !value.isNullOrBlank() }
    headline.show(ad.headline)
    body.show(ad.body)
    action.show(ad.callToAction)
    icon.setImageDrawable(ad.icon?.drawable)
    icon.isVisible = ad.icon?.drawable != null
    headlineView = headline
    bodyView = body
    callToActionView = action
    iconView = icon
    registerNativeAd(ad, null)
}
