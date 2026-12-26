package com.tantalum.onefinance.data.legacy

import android.content.Context
import androidx.room.withTransaction
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AppDatabase
import com.tantalum.onefinance.data.prefs.LegacyMigrationState
import com.tantalum.onefinance.data.prefs.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

sealed interface ImportResult {
    data object NothingToImport : ImportResult
    data class Success(val plan: ImportPlan) : ImportResult
    data class Failure(val error: Throwable, val backupDir: File?) : ImportResult
}

/**
 * One-time upgrade path from 1.x (seven Room databases + `myPref.xml`) into the single 2.0 database.
 *
 * Safety: the 1.x files are first copied to `no_backup/legacy_backup/<time>/`; the copy is what gets
 * read. Writes happen in one Room transaction and are checked against the 1.x balances before the
 * originals are removed. On any failure the new tables are left empty and the originals untouched.
 */
class LegacyImporter(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsRepository,
    private val labels: () -> ImportLabels,
    private val applyLanguage: (String) -> Unit,
    private val locale: () -> Locale = { Locale.getDefault() },
) {
    private val databasesDir: File get() = context.getDatabasePath(LegacyFiles.TRANSACTIONS).parentFile!!
    private val prefsFile: File get() = File(context.applicationInfo.dataDir, "shared_prefs/${LegacyFiles.PREFS}")
    val backupRoot: File get() = File(context.noBackupFilesDir, "legacy_backup")

    fun hasLegacyData(): Boolean =
        LegacyFiles.DATABASES.any { File(databasesDir, it).exists() } || prefsFile.exists()

    suspend fun needsImport(): Boolean {
        val state = settings.current().legacyMigration
        return state != LegacyMigrationState.DONE && hasLegacyData()
    }

    suspend fun run(): ImportResult = withContext(Dispatchers.IO) {
        if (!hasLegacyData()) return@withContext ImportResult.NothingToImport
        var backup: File? = null
        try {
            backup = backupFiles()
            val snapshot = LegacyReader(File(backup, "databases"), File(backup, "shared_prefs/${LegacyFiles.PREFS}")).read()
            val plan = LegacyMapper(labels(), locale()).map(snapshot)
            write(plan)
            verify(plan)
            settings.update { plan.settings(it).copy(legacyMigrationSummary = plan.summary) }
            plan.languageTag?.let(applyLanguage)
            removeOriginals()
            ImportResult.Success(plan)
        } catch (t: Throwable) {
            runCatching { clearAll() }
            runCatching { settings.update { it.copy(legacyMigration = LegacyMigrationState.FAILED) } }
            ImportResult.Failure(t, backup)
        }
    }

    private fun backupFiles(): File {
        val dir = File(backupRoot, System.currentTimeMillis().toString())
        val dbOut = File(dir, "databases").apply { mkdirs() }
        LegacyFiles.DATABASES.forEach { name ->
            LegacyFiles.DB_SUFFIXES.forEach { suffix ->
                val src = File(databasesDir, name + suffix)
                if (src.exists()) src.copyTo(File(dbOut, name + suffix), overwrite = true)
            }
        }
        if (prefsFile.exists()) prefsFile.copyTo(File(dir, "shared_prefs/${LegacyFiles.PREFS}"), overwrite = true)
        return dir
    }

    private suspend fun write(plan: ImportPlan) = db.withTransaction {
        clearAllInTransaction()
        db.accountDao().let { dao -> plan.accounts.forEach { dao.insert(it) } }
        db.categoryDao().let { dao -> plan.categories.forEach { dao.insert(it) } }
        db.transactionDao().insertAll(plan.transactions)
        db.accountEventDao().insertAll(plan.accountEvents)
        db.billDao().insertAll(plan.bills)
        db.loanDao().insertAll(plan.loans)
        db.cartDao().insertAll(plan.cart)
        db.investmentDao().let { dao -> plan.investments.forEach { dao.insert(it) }; dao.insertEvents(plan.investmentEvents) }
        db.quickItemDao().insertAll(plan.quickItems)
    }

    private suspend fun verify(plan: ImportPlan) {
        plan.expectedBalances.forEach { (accountId, expected) ->
            val actual = Money(db.accountDao().balanceOf(accountId))
            check(actual == expected) { "Balance mismatch on account $accountId: expected $expected, got $actual" }
        }
        val visible = plan.transactions.count { it.type != com.tantalum.onefinance.data.db.TxType.ADJUSTMENT }
        check(db.transactionDao().visibleCount() == visible) { "Transaction count mismatch" }
    }

    private fun removeOriginals() {
        LegacyFiles.DATABASES.forEach { name -> context.deleteDatabase(name) }
        context.deleteSharedPreferences(LegacyFiles.PREFS.removeSuffix(".xml"))
        if (prefsFile.exists()) prefsFile.delete()
    }

    private suspend fun clearAll() = db.withTransaction { clearAllInTransaction() }

    private fun clearAllInTransaction() {
        db.openHelper.writableDatabase.apply {
            listOf("quick_items", "investment_events", "investments", "cart_items", "loans", "bills",
                "account_events", "transactions", "categories", "accounts").forEach { execSQL("DELETE FROM $it") }
        }
    }

    /** Files a user can share with the developer when the import fails. */
    fun latestBackup(): File? = backupRoot.listFiles()?.maxByOrNull { it.name }
}
