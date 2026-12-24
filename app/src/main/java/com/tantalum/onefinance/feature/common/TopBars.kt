package com.tantalum.onefinance.feature.common

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.tantalum.onefinance.R
import com.tantalum.onefinance.app.LocalNavigator
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.navigation.SettingsRoute

/** Top bar for the five tab roots: title + screen actions + Settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabTopBar(title: String, scroll: TopAppBarScrollBehavior? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val nav = LocalNavigator.current
    TopAppBar(
        title = {
            // App name on launch; the screen name from the first tab switch on.
            val shown = if (nav.showAppName) stringResource(R.string.app_name) else title
            AnimatedContent(shown, label = "tab-title", transitionSpec = { Motion.fadeThrough() }) {
                Text(it, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        actions = {
            actions()
            IconButton(onClick = { nav.open(SettingsRoute) }) { Icon(Icons.Rounded.Settings, stringResource(R.string.settings)) }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        scrollBehavior = scroll,
    )
}

/** Top bar for pushed screens: back arrow + title + actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackTopBar(title: String, scroll: TopAppBarScrollBehavior? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val nav = LocalNavigator.current
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back)) } },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        scrollBehavior = scroll,
    )
}
