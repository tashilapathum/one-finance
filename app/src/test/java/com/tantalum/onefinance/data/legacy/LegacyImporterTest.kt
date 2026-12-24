package com.tantalum.onefinance.data.legacy

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.prefs.LegacyMigrationState
import com.tantalum.onefinance.data.prefs.SettingsRepository
import com.tantalum.onefinance.data.repository.AccountRepository
import com.tantalum.onefinance.data.repository.TransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class LegacyImporterTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var importer: LegacyImporter
    private var appliedLanguage: String? = null

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).allowMainThreadQueries().build()
        val store = PreferenceDataStoreFactory.create { File(context.filesDir, "test-${System.nanoTime()}.preferences_pb") }
        settings = SettingsRepository(store)
        importer = LegacyImporter(context, db, settings,
            labels = { ImportLabels("Wallet", "Balance carried over", "Deleted account") },
            applyLanguage = { appliedLanguage = it }, locale = { Locale.US })
        val dbDir = context.getDatabasePath("x").parentFile!!
        Fixtures.copyTo("seeded", dbDir, File(context.applicationInfo.dataDir, "shared_prefs"))
    }

    @After fun tearDown() = db.close()

    @Test fun importsSeededDataSetEndToEnd() = runTest {
        assertTrue(importer.needsImport())
        val result = importer.run()
        assertTrue(result.toString(), result is ImportResult.Success)

        val accounts = AccountRepository(db).accounts.first()
        assertEquals(listOf("Wallet", "Commercial Bank", "Sampath Savings"), accounts.map { it.name })
        assertEquals(listOf(Money(8357001), Money(14219960), Money(6750080)), accounts.map { it.balance })

        val feed = TransactionRepository(db).feed.first()
        assertEquals(12, feed.size) // 11 income/expense + 1 transfer shown once

        val s = settings.current()
        assertEquals(LegacyMigrationState.DONE, s.legacyMigration)
        assertEquals("en", appliedLanguage)

        // originals removed, backup kept
        assertFalse(importer.hasLegacyData())
        assertTrue(File(importer.latestBackup(), "databases/transactions_database").exists())
        assertFalse(importer.needsImport())
    }

    @Test fun secondRunIsANoOp() = runTest {
        importer.run()
        assertEquals(ImportResult.NothingToImport, importer.run())
        assertEquals(3, AccountRepository(db).accounts.first().size)
    }
}
