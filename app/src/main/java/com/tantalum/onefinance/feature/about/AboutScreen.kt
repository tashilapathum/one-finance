package com.tantalum.onefinance.feature.about

import com.tantalum.onefinance.feature.common.AppScaffold
import android.content.Intent
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.net.toUri
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.LibraryDefaults
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer
import com.mikepenz.aboutlibraries.ui.compose.m3.libraryColors
import com.mikepenz.aboutlibraries.ui.compose.m3.style.m3VariantColors
import com.tantalum.onefinance.BuildConfig
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.feature.common.BackTopBar
import com.tantalum.onefinance.navigation.LicensesRoute

@Composable
fun AboutScreen() {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val shareText = stringResource(R.string.share_text)
    fun open(url: String) = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) }
    AppScaffold(topBar = { BackTopBar(stringResource(R.string.about)) }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding() + 40.dp)) {
            item {
                Column(Modifier.fillMaxWidth().padding(Spacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                    AppIcon(Modifier.size(88.dp))
                    Spacer(Modifier.height(Spacing.md))
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                    Text(stringResource(R.string.version_x, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(Spacing.md))
                    Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { Link(stringResource(R.string.rate_app)) { open("https://play.google.com/store/apps/details?id=com.tantalum.onefinance") } }
            item { Link(stringResource(R.string.source_code)) { open("https://github.com/tashilapathum/one-finance") } }
            item { Link(stringResource(R.string.report_problem)) { open("https://github.com/tashilapathum/one-finance/issues") } }
            item { Link(stringResource(R.string.share_app)) {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_TEXT, shareText), null))
            } }
            item { Link(stringResource(R.string.open_source_licenses)) { nav.open(LicensesRoute) } }
        }
    }
}

/** painterResource() can't load adaptive icons, so the launcher icon is rendered to a bitmap first. */
@Composable
private fun AppIcon(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon = remember(context) { AppCompatResources.getDrawable(context, R.mipmap.ic_launcher)?.toBitmap(ICON_PX, ICON_PX)?.asImageBitmap() }
    icon?.let { Image(it, null, modifier) }
}

private const val ICON_PX = 352 // 88dp at the densest (4x) screens

@Composable
private fun Link(text: String, onClick: () -> Unit) {
    Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Spacing.gutter, vertical = 16.dp))
}

@Composable
fun LicensesScreen() {
    AppScaffold(topBar = { BackTopBar(stringResource(R.string.open_source_licenses)) }) { padding ->
        val libraries = produceLibraries()
        // The list and its rows each paint a background; clear both so the backdrop shows.
        LibrariesContainer(
            libraries.value, Modifier.fillMaxSize(),
            colors = LibraryDefaults.libraryColors(libraryBackgroundColor = Color.Transparent),
            variantColors = LibraryDefaults.m3VariantColors(rowBackground = Color.Transparent),
            contentPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = padding.calculateBottomPadding()),
        )
    }
}
