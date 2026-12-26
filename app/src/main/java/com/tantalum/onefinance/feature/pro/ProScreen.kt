package com.tantalum.onefinance.feature.pro

import com.tantalum.onefinance.feature.common.AppScaffold
import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.designsystem.IconBadge
import com.tantalum.onefinance.core.designsystem.Spacing
import com.tantalum.onefinance.core.designsystem.enterOnce
import com.tantalum.onefinance.data.billing.ProLimits
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.billing.PurchaseState
import com.tantalum.onefinance.feature.common.BackTopBar
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import org.koin.compose.viewmodel.koinViewModel
import androidx.compose.material.icons.rounded.Block

class ProViewModel(val repo: ProRepository) : ViewModel() {
    val isPro = repo.isPro.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val price = repo.price
    val purchase = repo.purchaseState
    fun buy(activity: Activity) = repo.launchPurchase(activity)
    fun restore() = repo.restore()
}

@Composable
fun ProScreen(vm: ProViewModel = koinViewModel()) {
    val isPro by vm.isPro.collectAsStateWithLifecycle()
    val price by vm.price.collectAsStateWithLifecycle()
    val purchase by vm.purchase.collectAsStateWithLifecycle()
    val activity = androidx.activity.compose.LocalActivity.current
    AppScaffold(topBar = { BackTopBar("") }) { padding ->
        LazyColumn(contentPadding = PaddingValues(top = padding.calculateTopPadding(), start = Spacing.gutter, end = Spacing.gutter, bottom = padding.calculateBottomPadding() + 40.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            item {
                Column(Modifier.fillMaxWidth().enterOnce(0), horizontalAlignment = Alignment.CenterHorizontally) {
                    IconBadge(if (isPro) Icons.Rounded.Verified else Icons.Rounded.Favorite, MaterialTheme.colorScheme.primary, size = 72.dp)
                    Spacer(Modifier.height(Spacing.lg))
                    Text(stringResource(if (isPro) R.string.pro_owned_title else R.string.pro_title), style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(Spacing.sm))
                    Text(stringResource(if (isPro) R.string.pro_owned_body else R.string.pro_body), style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
            item { Perk(Icons.Rounded.Block, stringResource(R.string.perk_no_ads), stringResource(R.string.perk_no_ads_body), 1) }
            item { Perk(Icons.Rounded.AccountBalance, stringResource(R.string.perk_accounts), stringResource(R.string.perk_accounts_body, ProLimits.BANK_ACCOUNTS), 2) }
            item { Perk(Icons.Rounded.ShowChart, stringResource(R.string.perk_investments), stringResource(R.string.perk_investments_body, ProLimits.INVESTMENTS), 3) }
            item { Perk(Icons.Rounded.Bolt, stringResource(R.string.perk_quick), stringResource(R.string.perk_quick_body, ProLimits.QUICK_ITEMS), 4) }
            if (!isPro) item {
                Column(Modifier.enterOnce(5)) {
                    Button(onClick = { activity?.let(vm::buy) }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = MaterialTheme.shapes.medium,
                        enabled = purchase != PurchaseState.Pending) {
                        Text(price?.let { stringResource(R.string.buy_for, it) } ?: stringResource(R.string.buy_pro))
                    }
                    when (val p = purchase) {
                        PurchaseState.Pending -> Text(stringResource(R.string.purchase_pending), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Spacing.sm))
                        is PurchaseState.Error -> Text(p.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = Spacing.sm))
                        else -> Unit
                    }
                    TextButton(onClick = vm::restore, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.restore_purchase)) }
                    Text(stringResource(R.string.pro_footnote), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Perk(icon: ImageVector, title: String, body: String, index: Int) {
    Row(Modifier.enterOnce(index), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Spacing.lg))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
