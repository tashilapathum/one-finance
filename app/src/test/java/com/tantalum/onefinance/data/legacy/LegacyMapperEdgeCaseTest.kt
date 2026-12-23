package com.tantalum.onefinance.data.legacy

import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.prefs.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/** Synthetic snapshots for cases the device fixture does not cover. Pure JVM. */
class LegacyMapperEdgeCaseTest {
    private val labels = ImportLabels("Wallet", "Carried over", "Deleted account")
    private fun map(s: LegacySnapshot, locale: Locale = Locale.US) = LegacyMapper(labels, locale, now = { 1_000 }).map(s)
    private fun ImportPlan.balance(id: Long) = Money(transactions.filter { it.accountId == id }.sumOf { it.amount })

    @Test fun emptyInstallStillGetsWalletAndDefaultCategories() {
        val plan = map(LegacySnapshot(prefs = mapOf("balance" to "0.00")))
        assertEquals(1, plan.accounts.size)
        assertEquals(5, plan.categories.size)
        assertTrue(plan.transactions.isEmpty())
    }

    @Test fun commaLocaleAmountsAndSinhalaLabels() {
        val plan = map(
            LegacySnapshot(
                transactions = listOf(
                    LegacyTransaction(1, "+", "1500,50", "පඩිය", "100", "ආදායම්"),
                    LegacyTransaction(2, "-", "250,25", "කෑම", "200", "Food###2001264486"),
                    LegacyTransaction(3, "-", "10", "x", "300", "වර්ගීකරණය නොකළ"),
                ),
                prefs = mapOf("balance" to "1240,25", "language" to "සිංහල", "categories" to "Food###2001264486~~~"),
            ),
            Locale.GERMANY,
        )
        assertEquals(Money(124025), plan.balance(1))
        assertEquals("si", plan.languageTag)
        assertEquals(1, plan.categories.size)
        assertTrue(plan.transactions.none { it.type == TxType.ADJUSTMENT })
    }

    @Test fun unparseableValuesWarnButNeverCrash() {
        val plan = map(
            LegacySnapshot(
                transactions = listOf(LegacyTransaction(1, "-", "abc", null, null, null)),
                accounts = listOf(LegacyAccount(1, "Bank", "1.0E7", null, listOf("garbage", "Created###notatime"))),
                prefs = mapOf("balance" to "5"),
            )
        )
        assertTrue(plan.warnings.isNotEmpty())
        assertEquals(Money(500), plan.balance(1))
        assertEquals(Money(1_000_000_000), plan.balance(2))
        assertEquals(0, plan.accountEvents.size)
    }

    @Test fun paymentWithoutMatchingAccountGoesToArchivedAccount() {
        val plan = map(
            LegacySnapshot(
                transactions = listOf(LegacyTransaction(1, "", "100", "Rent", "500", "Other###1")),
                accounts = listOf(
                    LegacyAccount(1, "A", "0", null, emptyList()),
                    LegacyAccount(2, "B", "0", null, emptyList()),
                ),
                prefs = mapOf("balance" to "0"),
            )
        )
        val rent = plan.transactions.single { it.description == "Rent" }
        assertTrue(plan.accounts.single { it.id == rent.accountId }.archived)
        plan.expectedBalances.forEach { (id, m) -> assertEquals(m, plan.balance(id)) }
    }

    @Test fun pinOnlyWhenEnabled() {
        val off = map(LegacySnapshot(prefs = mapOf("userPin" to "1234", "pinEnabled" to false))).settings(AppSettings())
        assertEquals(null, off.pinHash)
    }

    @Test fun transferToUnknownAccountBecomesExpense() {
        val plan = map(LegacySnapshot(
            transactions = listOf(LegacyTransaction(1, "", "50", "Deposit from Wallet to Gone", "10", "Account transfer")),
            prefs = mapOf("balance" to "-50"),
        ))
        assertEquals(TxType.EXPENSE, plan.transactions.single().type)
        assertEquals(1, plan.warnings.size)
    }
}
