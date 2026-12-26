package com.tantalum.onefinance.notifications

import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.testing.TestListenableWorkerBuilder
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.data.repository.BillRepository
import com.tantalum.onefinance.data.repository.LoanRepository
import com.tantalum.onefinance.domain.model.Bill
import com.tantalum.onefinance.domain.model.Loan
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class BillsWorkerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        startKoin { modules(module { single { BillRepository(db) }; single { LoanRepository(db) } }) }
        Channels.create(context)
        shadowOf(context as android.app.Application).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }
    @After fun tearDown() { stopKoin(); db.close() }

    @Test fun notifiesDueAndOverdueBillsAndLoansDueToday() = runTest {
        val today = LocalDate.now()
        val bills = BillRepository(db)
        bills.save(Bill(0, "Water", Money(100), false, null, today, false, null, "", true))
        bills.save(Bill(0, "Rent", Money(100), false, null, today.minusDays(3), true, null, "", true))
        bills.save(Bill(0, "Muted", Money(100), false, null, today, false, null, "", false))
        bills.save(Bill(0, "Later", Money(100), false, null, today.plusDays(5), false, null, "", true))
        LoanRepository(db).save(Loan(0, LoanDirection.LENT, "Nimal", Money(500), today, today, false, null, ""))

        val result = TestListenableWorkerBuilder<BillsWorker>(context).build().doWork()
        assertEquals(ListenableWorker.Result.success(), result)
        val posted = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
            .map { it.extras.getString("android.text") }
        assertEquals(setOf("Water is due today.", "Rent is overdue.", "The loan with Nimal is due today."), posted.toSet())
    }
}
