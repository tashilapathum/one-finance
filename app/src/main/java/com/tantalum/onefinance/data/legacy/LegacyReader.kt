package com.tantalum.onefinance.data.legacy

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File

/** The seven 1.x database files and the one preferences file. */
object LegacyFiles {
    const val TRANSACTIONS = "transactions_database"
    const val ACCOUNTS = "accounts_database"
    const val BILLS = "bills_database"
    const val CART = "cart_item_database"
    const val INVESTMENTS = "investments_database"
    const val LOANS = "loans_database"
    const val QUICK = "quick_item_database"
    val DATABASES = listOf(TRANSACTIONS, ACCOUNTS, BILLS, CART, INVESTMENTS, LOANS, QUICK)
    val DB_SUFFIXES = listOf("", "-wal", "-shm", "-journal")
    const val PREFS = "myPref.xml"
}

/**
 * Reads a 1.x data set from [databasesDir] and [prefsFile]. Tolerant by design: a missing file, table
 * or column yields empty/null values instead of an exception, so every historical schema version works.
 * The files must be private copies: they are opened read-write so SQLite can replay a WAL.
 */
class LegacyReader(private val databasesDir: File, private val prefsFile: File) {

    fun read(): LegacySnapshot = LegacySnapshot(
        transactions = query(LegacyFiles.TRANSACTIONS, "transactions_table") { c ->
            LegacyTransaction(
                id = c.long("id"), prefix = c.str("prefix"), amount = c.str("amount"),
                description = c.str("description"), timeInMillis = c.str("timeInMillis"), category = c.str("category"),
            )
        },
        accounts = query(LegacyFiles.ACCOUNTS, "accounts_table") { c ->
            LegacyAccount(
                id = c.long("id"), name = c.str("accName"), balance = c.str("accBalance"),
                details = c.str("moreDetails"), activities = splitList(c.str("activities")),
            )
        },
        bills = query(LegacyFiles.BILLS, "bills_table") { c ->
            LegacyBill(
                id = c.long("id"), isPaid = c.bool("isPaid"), title = c.str("title"), amount = c.str("amount"),
                paidDate = c.str("paidDate"), dueDate = c.str("dueDate"), remarks = c.str("remarks"),
                isMonthly = c.bool("isMonthly"), lastPaidMonth = c.int("lastPaidMonth", -1),
            )
        },
        loans = query(LegacyFiles.LOANS, "loans_table") { c ->
            LegacyLoan(
                id = c.long("id"), isLent = c.bool("isLent"), isSettled = c.bool("isSettled"), person = c.str("person"),
                amount = c.str("amount"), settledDate = c.str("settledDate"), lentDate = c.str("lentDate"),
                dueDate = c.str("dueDate"), details = c.str("details"),
            )
        },
        cart = query(LegacyFiles.CART, "cart_items_table") { c ->
            LegacyCartItem(
                id = c.long("id"), name = c.str("itemName"), price = c.str("itemPrice"),
                quantity = c.int("quantity", 1), checked = c.bool("isChecked"),
            )
        },
        investments = query(LegacyFiles.INVESTMENTS, "investments_table") { c ->
            LegacyInvestment(
                id = c.long("id"), title = c.str("title"), description = c.str("description"),
                invested = c.double("investValue"), returned = c.double("returnValue"),
                dateInMillis = c.long("dateInMillis"), tag = c.str("tag"), history = splitList(c.str("history")),
            )
        },
        quickItems = query(LegacyFiles.QUICK, "quick_items_table") { c ->
            LegacyQuickItem(id = c.long("id"), name = c.str("itemName"), price = c.str("itemPrice"), category = c.str("category"))
        },
        prefs = readPrefs(),
    )

    private fun <T> query(dbName: String, table: String, map: (Cursor) -> T): List<T> {
        val file = File(databasesDir, dbName)
        if (!file.exists()) return emptyList()
        return runCatching {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                val exists = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table' AND name=?", arrayOf(table))
                    .use { it.moveToFirst() }
                if (!exists) return@use emptyList()
                db.rawQuery("SELECT * FROM $table ORDER BY id", null).use { c ->
                    buildList { while (c.moveToNext()) add(map(c)) }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun readPrefs(): Map<String, Any?> {
        if (!prefsFile.exists()) return emptyMap()
        return runCatching {
            prefsFile.inputStream().use { input ->
                val parser = Xml.newPullParser()
                parser.setInput(input, "UTF-8")
                val out = mutableMapOf<String, Any?>()
                while (parser.next() != XmlPullParser.END_DOCUMENT) {
                    if (parser.eventType != XmlPullParser.START_TAG) continue
                    val name = parser.getAttributeValue(null, "name") ?: continue
                    when (parser.name) {
                        "string" -> out[name] = parser.nextText()
                        "boolean" -> out[name] = parser.getAttributeValue(null, "value").toBoolean()
                        "int" -> out[name] = parser.getAttributeValue(null, "value").toIntOrNull()
                        "long" -> out[name] = parser.getAttributeValue(null, "value").toLongOrNull()
                        "float" -> out[name] = parser.getAttributeValue(null, "value").toFloatOrNull()
                    }
                }
                out
            }
        }.getOrDefault(emptyMap())
    }

    private fun splitList(raw: String?): List<String> =
        raw.orEmpty().split(",,,").map { it.trim() }.filter { it.isNotEmpty() }

    private fun Cursor.idx(col: String) = getColumnIndex(col)
    private fun Cursor.str(col: String): String? = idx(col).takeIf { it >= 0 && !isNull(it) }?.let(::getString)
    private fun Cursor.long(col: String, default: Long = 0): Long = idx(col).takeIf { it >= 0 && !isNull(it) }?.let(::getLong) ?: default
    private fun Cursor.int(col: String, default: Int = 0): Int = idx(col).takeIf { it >= 0 && !isNull(it) }?.let(::getInt) ?: default
    private fun Cursor.double(col: String): Double = idx(col).takeIf { it >= 0 && !isNull(it) }?.let(::getDouble) ?: 0.0
    private fun Cursor.bool(col: String): Boolean = int(col) != 0
}
