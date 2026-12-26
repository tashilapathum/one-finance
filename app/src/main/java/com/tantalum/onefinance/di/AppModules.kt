package com.tantalum.onefinance.di

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.tantalum.onefinance.R
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.legacy.ImportLabels
import com.tantalum.onefinance.data.legacy.LegacyImporter
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.BillRepository
import com.tantalum.onefinance.data.repository.CartRepository
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.InvestmentRepository
import com.tantalum.onefinance.data.repository.LoanRepository
import com.tantalum.onefinance.data.repository.QuickItemRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.BuildConfig
import com.tantalum.onefinance.app.RootViewModel
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.data.backup.BackupManager
import com.tantalum.onefinance.data.billing.FakeProRepository
import com.tantalum.onefinance.data.billing.PlayProRepository
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.feature.accounts.AccountDetailViewModel
import com.tantalum.onefinance.feature.accounts.AccountsViewModel
import com.tantalum.onefinance.feature.activity.ActivityViewModel
import com.tantalum.onefinance.feature.categories.CategoriesViewModel
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionEditorViewModel
import com.tantalum.onefinance.feature.investments.InvestmentDetailViewModel
import com.tantalum.onefinance.feature.investments.InvestmentsViewModel
import com.tantalum.onefinance.feature.onboarding.OnboardingViewModel
import com.tantalum.onefinance.feature.onboarding.WelcomeBackViewModel
import com.tantalum.onefinance.feature.pro.ProViewModel
import com.tantalum.onefinance.feature.quicklist.QuickListViewModel
import com.tantalum.onefinance.feature.reports.ReportsViewModel
import com.tantalum.onefinance.feature.settings.SettingsViewModel
import com.tantalum.onefinance.feature.tools.BillsViewModel
import com.tantalum.onefinance.feature.tools.CartViewModel
import com.tantalum.onefinance.feature.tools.LoansViewModel
import com.tantalum.onefinance.feature.tools.ToolsViewModel
import com.tantalum.onefinance.feature.wallet.WalletViewModel
import com.tantalum.onefinance.notifications.BillsWorker
import com.tantalum.onefinance.notifications.DailyReminderWorker
import com.tantalum.onefinance.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.android.ext.koin.androidContext
import org.koin.androidx.workmanager.dsl.workerOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import com.tantalum.onefinance.data.ads.AdPlacement
import com.tantalum.onefinance.data.ads.AdsGateway
import com.tantalum.onefinance.data.ads.AdsManager
import com.tantalum.onefinance.data.ads.GoogleAdsGateway
import com.tantalum.onefinance.data.ads.InterstitialController
import com.tantalum.onefinance.data.ads.NativeAdStore
import kotlin.time.Duration.Companion.days

/** App-lifetime singletons that aren't data sources. */
val appModule = module {
    single<CoroutineScope> { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single { UndoBus(get()) }
    single { ReminderScheduler(androidContext()) }
    single<ProRepository> {
        if (BuildConfig.DEBUG) FakeProRepository(get(), get()) else PlayProRepository(androidContext(), get(), get())
    }
    single<AdsGateway> { GoogleAdsGateway(androidContext()) }
    single { AdsManager(get(), get(), get(), get(), BuildConfig.ADS_GRACE_DAYS.days, hasAdUnits = AdPlacement.entries.any { it.unitId.isNotBlank() } || BuildConfig.AD_UNIT_INTERSTITIAL.isNotBlank()) }
    single { NativeAdStore(get(), get()) }
    single { InterstitialController(get(), get(), get()) }
    workerOf(::DailyReminderWorker)
    workerOf(::BillsWorker)
}

val viewModelModule = module {
    viewModelOf(::RootViewModel)
    viewModelOf(::WalletViewModel)
    viewModelOf(::ActivityViewModel)
    viewModelOf(::AccountsViewModel)
    viewModel { [id: Long] -> AccountDetailViewModel(id, get(), get()) }
    viewModelOf(::InvestmentsViewModel)
    viewModel { [id: Long] -> InvestmentDetailViewModel(id, get()) }
    viewModelOf(::ToolsViewModel)
    viewModelOf(::CartViewModel)
    viewModelOf(::BillsViewModel)
    viewModelOf(::LoansViewModel)
    viewModel { [kind: PeriodKind] -> ReportsViewModel(kind, get(), get()) }
    viewModelOf(::CategoriesViewModel)
    viewModelOf(::QuickListViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ProViewModel)
    viewModelOf(::OnboardingViewModel)
    viewModelOf(::WelcomeBackViewModel)
    viewModel { [request: EntryRequest] -> TransactionEditorViewModel(request, get(), get(), get(), get()) }
}

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

val dataModule = module {
    single { AppDatabase.build(androidContext()) }
    single { androidContext().settingsStore }
    single { SettingsRepository(get()) }
    single { AccountRepository(get()) }
    single { CategoryRepository(get()) }
    single { TransactionRepository(get()) }
    single { BillRepository(get()) }
    single { LoanRepository(get()) }
    single { CartRepository(get()) }
    single { InvestmentRepository(get()) }
    single { QuickItemRepository(get(), get()) }
    single { BackupManager(androidContext(), get(), get()) }
    single {
        val ctx = androidContext()
        LegacyImporter(
            context = ctx,
            db = get(),
            settings = get(),
            labels = {
                ImportLabels(
                    walletName = ctx.getString(R.string.wallet),
                    carriedOver = ctx.getString(R.string.balance_carried_over),
                    deletedAccount = ctx.getString(R.string.deleted_account),
                )
            },
            applyLanguage = { tag -> AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) },
        )
    }
}
