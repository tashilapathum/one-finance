package com.tantalum.onefinance.di

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.tantalum.onefinance.R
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
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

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
