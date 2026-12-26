package com.tantalum.onefinance.feature

import android.app.Activity
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tantalum.onefinance.app.UndoBus
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.time.PeriodKind
import com.tantalum.onefinance.data.billing.ProRepository
import com.tantalum.onefinance.data.billing.PurchaseState
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.db.CategoryEntity
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.BillRepository
import com.tantalum.onefinance.data.repository.CartRepository
import com.tantalum.onefinance.data.repository.CategoryRepository
import com.tantalum.onefinance.data.repository.LoanRepository
import com.tantalum.onefinance.data.repository.QuickItemRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import com.tantalum.onefinance.domain.model.CartItem
import com.tantalum.onefinance.feature.activity.ActivityViewModel
import com.tantalum.onefinance.feature.reports.ReportsViewModel
import com.tantalum.onefinance.feature.tools.CartUiState
import com.tantalum.onefinance.feature.tools.ToolsViewModel
import com.tantalum.onefinance.feature.wallet.WalletViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class ScreenViewModelsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsRepository
    private val models = mutableListOf<ViewModel>()

    private class FakePro(owned: Boolean) : ProRepository {
        override val isPro = MutableStateFlow(owned)
        override val price = MutableStateFlow<String?>(null)
        override val purchaseState = MutableStateFlow<PurchaseState>(PurchaseState.Idle)
        override fun connect() = Unit
        override fun launchPurchase(activity: Activity) = Unit
        override fun restore() = Unit
    }

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = SettingsRepository(PreferenceDataStoreFactory.create { File(context.filesDir, "s-${System.nanoTime()}.preferences_pb") })
    }
    @After fun tearDown() {
        runBlocking { models.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() } }
        db.close()
        Dispatchers.resetMain()
    }

    private fun wallet(pro: ProRepository) = WalletViewModel(
        AccountRepository(db), TransactionRepository(db), QuickItemRepository(db, CategoryRepository(db)), settings, UndoBus(CoroutineScope(Dispatchers.Main)), pro,
    ).also { models += it }

    @Test fun proBadgeShowsOnlyForFreeUsers() = runTest {
        val pro = FakePro(false)
        val free = wallet(pro)
        assertFalse("no flash while loading", free.state.value.showProBadge)
        free.state.first { it.showProBadge }
        pro.isPro.value = true
        free.state.first { !it.loading && !it.showProBadge }
    }

    @Test fun reportsOpenOnTheRequestedPeriod() = runTest {
        val vm = ReportsViewModel(PeriodKind.WEEK, TransactionRepository(db), settings).also { models += it }
        assertEquals(PeriodKind.WEEK, vm.state.value.kind)
        assertEquals(PeriodKind.WEEK, vm.state.first { it.summary != null }.summary?.kind)
    }

    @Test fun toolsShowThisMonthsSpending() = runTest {
        val transactions = TransactionRepository(db)
        transactions.addExpense(AccountRepository(db).walletId(), Money(2_500), "Tea", null, System.currentTimeMillis())
        val vm = ToolsViewModel(CartRepository(db), BillRepository(db), LoanRepository(db), transactions).also { models += it }
        assertEquals(Money(2_500), vm.state.first { !it.monthSpent.isZero }.monthSpent)
    }

    @Test fun uncategorizedFilterFindsExpensesWithoutACategory() = runTest {
        val transactions = TransactionRepository(db)
        val wallet = AccountRepository(db).walletId()
        val now = System.currentTimeMillis()
        val food = db.categoryDao().insert(CategoryEntity(name = "Food", color = 0, sortOrder = 0))
        transactions.addExpense(wallet, Money(100), "Lunch", food, now)
        transactions.addExpense(wallet, Money(200), "Mystery", null, now)
        transactions.addIncome(wallet, Money(300), "Salary", null, now)
        val vm = ActivityViewModel(transactions, CategoryRepository(db), UndoBus(CoroutineScope(Dispatchers.Main))).also { models += it }
        suspend fun shown(ids: Set<Long?>) = vm.state.first { !it.loading && it.filters.categoryIds == ids }
            .sections.flatMap { it.items }.map { it.description }.toSet()

        vm.toggleCategory(null)
        assertEquals(setOf("Mystery"), shown(setOf(null)))
        vm.toggleCategory(food)
        assertEquals(setOf("Mystery", "Lunch"), shown(setOf(null, food)))
        vm.toggleCategory(null)
        assertEquals(setOf("Lunch"), shown(setOf(food)))
        vm.toggleCategory(food)
        assertEquals(setOf("Lunch", "Mystery", "Salary"), shown(emptySet()))
    }

    @Test fun cartSplitsTickedItems() {
        val rice = CartItem(1, "Rice", Money(255), 2, checked = false)
        val milk = CartItem(2, "Milk", Money(120), 1, checked = true)
        val state = CartUiState(listOf(milk, rice))
        assertEquals(listOf(rice), state.toBuy)
        assertEquals(listOf(milk), state.inBasket)
        assertEquals(Money(630), state.total)
        assertEquals(Money(120), state.checkedTotal)
    }
}
