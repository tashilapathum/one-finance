package com.tantalum.onefinance.app

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.LocalMoneyFormatter
import com.tantalum.onefinance.core.designsystem.Motion
import com.tantalum.onefinance.core.designsystem.OneFinanceTheme
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.money.MoneyFormatter
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.feature.lock.LockScreen
import com.tantalum.onefinance.feature.onboarding.OnboardingScreen
import com.tantalum.onefinance.feature.onboarding.OnboardingViewModel
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private enum class Gate { LOADING, MIGRATING, FAILED, ONBOARDING, LOCKED, MAIN }

@Composable
fun AppRoot(vm: RootViewModel, onExit: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val startup by vm.startup.collectAsStateWithLifecycle()
    val unlocked by vm.unlocked.collectAsStateWithLifecycle()
    val s = settings ?: return

    OneFinanceTheme(s.themeMode, s.dynamicColor) {
        val formatter = remember(s.currencySymbol) { MoneyFormatter(s.currencySymbol) }
        CompositionLocalProvider(LocalMoneyFormatter provides formatter) {
            val gate = when (val st = startup) {
                StartupState.Loading -> Gate.LOADING
                StartupState.Migrating -> Gate.MIGRATING
                is StartupState.MigrationFailed -> Gate.FAILED
                StartupState.Ready -> when {
                    !s.onboardingDone -> Gate.ONBOARDING
                    s.pinEnabled && !unlocked -> Gate.LOCKED
                    else -> Gate.MAIN
                }
            }
            AnimatedContent(gate, label = "gate", transitionSpec = { Motion.fadeThrough() }) { g ->
                when (g) {
                    Gate.LOADING -> Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
                    Gate.MIGRATING -> MigratingScreen()
                    Gate.FAILED -> MigrationFailedScreen((startup as? StartupState.MigrationFailed)?.message.orEmpty(), vm::start, vm::latestBackup)
                    Gate.ONBOARDING -> OnboardingScreen()
                    Gate.LOCKED -> LockScreen(s.pinHash!!, s.pinSalt!!, s.biometricUnlock, vm::unlock)
                    Gate.MAIN -> Main(s.homeTab, s.confirmExit, s.lastWhatsNewVersion, onExit, vm)
                }
            }
        }
    }
}

@Composable
private fun Main(homeTab: com.tantalum.onefinance.data.prefs.HomeTab, confirmExit: Boolean, whatsNewSeen: Int, onExit: () -> Unit, vm: RootViewModel) {
    val undoBus: UndoBus = koinInject()
    val settings: SettingsRepository = koinInject()
    val scope = rememberCoroutineScope()
    var askExit by remember { mutableStateOf(false) }
    val pending by vm.pendingEntry.collectAsStateWithLifecycle()
    Box {
        MainScaffold(homeTab)
        SnackbarBridge(undoBus)
    }
    pending?.let { kind ->
        com.tantalum.onefinance.feature.entry.TransactionSheet(com.tantalum.onefinance.feature.entry.EntryRequest(kind)) { vm.consumeEntry() }
    }
    if (whatsNewSeen < OnboardingViewModel.WHATS_NEW_VERSION) {
        WhatsNewSheet { scope.launch { settings.update { it.copy(lastWhatsNewVersion = OnboardingViewModel.WHATS_NEW_VERSION) } } }
    }
    if (confirmExit) BackHandler(enabled = !askExit) { askExit = true }
    if (askExit) AlertDialog(
        onDismissRequest = { askExit = false }, title = { Text(stringResource(R.string.exit_q)) },
        confirmButton = { TextButton(onExit) { Text(stringResource(R.string.exit)) } },
        dismissButton = { TextButton({ askExit = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** Shows [UndoBus] messages in the main scaffold's snackbar host. */
@Composable
private fun SnackbarBridge(bus: UndoBus) {
    val h = remember { appSnackbarHost() }
    LaunchedEffect(bus, h) {
        bus.messages.collect { m ->
            launch {
                val r = h.showSnackbar(m.text, m.actionLabel, withDismissAction = false,
                    duration = if (m.actionLabel != null) SnackbarDuration.Long else SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) bus.runUndo(m)
            }
        }
    }
}

@Composable
private fun MigratingScreen() {
    val t = rememberInfiniteTransition(label = "m")
    val pulse by t.animateFloat(0.92f, 1.06f, infiniteRepeatable(tween(900, easing = Motion.Standard), RepeatMode.Reverse), label = "p")
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding().padding(Spacing.xxl), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.graphicsLayer { scaleX = pulse; scaleY = pulse }) { IconBadge(Icons.Rounded.AutoAwesome, MaterialTheme.colorScheme.primary, size = 72.dp) }
            Spacer(Modifier.height(Spacing.xl))
            Text(stringResource(R.string.migrating_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.sm))
            Text(stringResource(R.string.migrating_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.xl))
            LinearProgressIndicator(Modifier.width(180.dp))
        }
    }
}

@Composable
private fun MigrationFailedScreen(message: String, onRetry: () -> Unit, backup: () -> File?) {
    val context = LocalContext.current
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding().padding(Spacing.xxl), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            IconBadge(Icons.Rounded.SyncProblem, MaterialTheme.colorScheme.error, size = 72.dp)
            Spacer(Modifier.height(Spacing.xl))
            Text(stringResource(R.string.migration_failed_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.sm))
            Text(stringResource(R.string.migration_failed_body), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(Spacing.sm))
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(Spacing.xl))
            Button(onRetry, Modifier.fillMaxWidth()) { Text(stringResource(R.string.try_again)) }
            OutlinedButton({ shareBackup(context, backup(), message) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.send_to_developer)) }
        }
    }
}

private fun shareBackup(context: android.content.Context, dir: File?, message: String) {
    val intent = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_SUBJECT, "One Finance upgrade problem")
        .putExtra(Intent.EXTRA_TEXT, message)
    if (dir != null && dir.exists()) {
        val zip = File(context.cacheDir, "shared/one-finance-1x-data.zip").apply { parentFile?.mkdirs() }
        ZipOutputStream(zip.outputStream()).use { out ->
            dir.walkTopDown().filter { it.isFile }.forEach { f ->
                out.putNextEntry(ZipEntry(f.relativeTo(dir).path)); f.inputStream().use { it.copyTo(out) }; out.closeEntry()
            }
        }
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", zip)
        intent.setType("application/zip").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } else intent.setType("text/plain")
    context.startActivity(Intent.createChooser(intent, null))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhatsNewSheet(onDone: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDone, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(horizontal = Spacing.gutter).navigationBarsPadding().padding(bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            Text(stringResource(R.string.whats_new_title), style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.whats_new_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            New(Icons.Rounded.Palette, R.string.wn_design, R.string.wn_design_body)
            New(Icons.Rounded.Undo, R.string.wn_undo, R.string.wn_undo_body)
            New(Icons.Rounded.Backup, R.string.wn_backup, R.string.wn_backup_body)
            New(Icons.Rounded.Fingerprint, R.string.wn_bio, R.string.wn_bio_body)
            Button(onDone, Modifier.fillMaxWidth().height(52.dp), shape = MaterialTheme.shapes.medium) { Text(stringResource(R.string.got_it)) }
        }
    }
}

@Composable
private fun New(icon: ImageVector, title: Int, body: Int) {
    Row(verticalAlignment = Alignment.Top) {
        IconBadge(icon, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Spacing.lg))
        Column(Modifier.fillMaxWidth()) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
