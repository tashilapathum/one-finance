package com.tantalum.onefinance.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.backup.BackupManager
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.prefs.SettingsRepository
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class LedgerRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var accounts: AccountRepository
    private lateinit var txs: TransactionRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        accounts = AccountRepository(db); txs = TransactionRepository(db)
    }
    @After fun tearDown() = db.close()

    private suspend fun balances() = accounts.accounts.first().associate { it.name to it.balance }

    @Test fun expensesIncomesTransfersAndAdjustments() = runTest {
        val wallet = accounts.walletId()
        val bank = accounts.createBank("Bank", "", Money(100_000), "created")
        txs.addIncome(wallet, Money(50_000), "Salary", null, 1)
        txs.addExpense(wallet, Money(1_250), "Lunch", null, 2)
        txs.transfer(wallet, bank, Money(10_000), "", 3)
        assertEquals(mapOf("Wallet" to Money(38_750), "Bank" to Money(110_000)), balances())

        // Feed shows a transfer once and hides adjustments.
        assertEquals(listOf("", "Lunch", "Salary"), txs.feed.first().map { it.description })

        txs.setBalance(wallet, Money(40_000), "Counted")
        assertEquals(Money(40_000), balances()["Wallet"])

        // Editing a transfer updates both sides; deleting removes both; undo restores both.
        val transfer = txs.feed.first().first { it.type == TxType.TRANSFER }
        txs.update(transfer.id, TransactionEdit(Money(20_000), "Top-up", null, 3))
        assertEquals(mapOf("Wallet" to Money(30_000), "Bank" to Money(120_000)), balances())
        val removed = txs.delete(transfer.id)
        assertEquals(2, removed.size)
        assertEquals(mapOf("Wallet" to Money(50_000), "Bank" to Money(100_000)), balances())
        txs.restore(removed)
        assertEquals(mapOf("Wallet" to Money(30_000), "Bank" to Money(120_000)), balances())
    }

    @Test fun backupRoundTrip() = runTest {
        val store = PreferenceDataStoreFactory.create { File(context.filesDir, "b-${System.nanoTime()}.preferences_pb") }
        val settings = SettingsRepository(store)
        settings.update { it.copy(currencySymbol = "Rs.", monthlyBudget = 5_000_000) }
        val wallet = accounts.walletId()
        CategoryRepository(db).add("Food", 0xFF00FF00.toInt())
        txs.addExpense(wallet, Money(999), "Tea", 1, 10)
        val backup = BackupManager(context, db, settings)
        val snapshot = backup.create()

        val other = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val otherStore = PreferenceDataStoreFactory.create { File(context.filesDir, "c-${System.nanoTime()}.preferences_pb") }
        val otherSettings = SettingsRepository(otherStore)
        val restoredBy = BackupManager(context, other, otherSettings)
        restoredBy.restore(restoredBy.parse(kotlinx.serialization.json.Json.encodeToString(com.tantalum.onefinance.data.backup.Backup.serializer(), snapshot)))
        val tea = TransactionRepository(other).feed.first().single()
        assertEquals("Tea", tea.description)
        assertEquals("Food", tea.category?.name)
        assertEquals(Money(-999), AccountRepository(other).accounts.first().single().balance)
        assertEquals("Rs.", otherSettings.current().currencySymbol)
        assertTrue(otherSettings.current().onboardingDone)
        other.close()
    }
}
