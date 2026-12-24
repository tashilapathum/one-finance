package com.tantalum.onefinance.feature

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.feature.entry.EntryError
import com.tantalum.onefinance.feature.entry.EntryEvent
import com.tantalum.onefinance.feature.entry.EntryKind
import com.tantalum.onefinance.feature.entry.EntryRequest
import com.tantalum.onefinance.feature.entry.TransactionEditorViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
class TransactionEditorViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsRepository
    private val models = mutableListOf<TransactionEditorViewModel>()

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(PreferenceDataStoreFactory.create { File(context.filesDir, "e-${System.nanoTime()}.preferences_pb") })
    }
    @After fun tearDown() {
        // The view models keep observing the database, so stop them before closing it.
        runBlocking { models.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        db.close()
        Dispatchers.resetMain()
    }

    private fun vm(request: EntryRequest) = TransactionEditorViewModel(request, AccountRepository(db), CategoryRepository(db), TransactionRepository(db), settings).also { models += it }

    @Test fun refusesSpendingMoreThanTheWalletUnlessAllowed() = runTest {
        val wallet = AccountRepository(db).walletId()
        TransactionRepository(db).setBalance(wallet, Money(1_000), "start")
        val model = vm(EntryRequest(EntryKind.EXPENSE, wallet))
        model.state.first { it.accounts.isNotEmpty() }
        model.setAmount("25")
        model.save().join()
        ShadowLooper.idleMainLooper()
        assertEquals(EntryError.INSUFFICIENT, model.state.value.error)

        settings.update { it.copy(allowNegativeBalance = true) }
        model.events.test {
            model.save()
            assertEquals(EntryEvent.Saved, awaitItem())
        }
        assertEquals(Money(-1_500), AccountRepository(db).accounts.first().single().balance)
    }

    @Test fun rejectsEmptyAmount() = runTest {
        val model = vm(EntryRequest(EntryKind.INCOME))
        model.save().join()
        assertEquals(EntryError.AMOUNT, model.state.value.error)
    }
}
