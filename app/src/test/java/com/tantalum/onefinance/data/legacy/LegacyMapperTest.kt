package com.tantalum.onefinance.data.legacy

import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.core.security.PinHasher
import com.tantalum.onefinance.data.db.AccountKind
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.prefs.AppSettings
import com.tantalum.onefinance.data.prefs.HomeTab
import com.tantalum.onefinance.data.prefs.LegacyMigrationState
import com.tantalum.onefinance.data.prefs.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import java.util.Locale

/** Maps the "seeded" data set captured on a Pixel 6a running 1.2.0 (see docs/refactor/02-legacy-fixtures.md). */
@RunWith(RobolectricTestRunner::class)
class LegacyMapperTest {
    private lateinit var plan: ImportPlan
    private val labels = ImportLabels("Wallet", "Balance carried over", "Deleted account")

    @Before fun setUp() {
        val tmp = Files.createTempDirectory("legacy").toFile()
        Fixtures.copyTo("seeded", File(tmp, "databases"), File(tmp, "shared_prefs"))
        val snapshot = LegacyReader(File(tmp, "databases"), File(tmp, "shared_prefs/myPref.xml")).read()
        plan = LegacyMapper(labels, Locale.US, now = { 1_800_000_000_000 }).map(snapshot)
    }

    private fun balance(accountId: Long) = Money(plan.transactions.filter { it.accountId == accountId }.sumOf { it.amount })
    private fun accountNamed(name: String) = plan.accounts.single { it.name == name }

    @Test fun balancesMatch1x() {
        assertEquals(Money(8357001), balance(1))
        assertEquals(Money(14219960), balance(accountNamed("Commercial Bank").id))
        assertEquals(Money(6750080), balance(accountNamed("Sampath Savings").id))
        plan.expectedBalances.forEach { (id, expected) -> assertEquals("account $id", expected, balance(id)) }
        assertTrue(plan.warnings.toString(), plan.warnings.isEmpty())
    }

    @Test fun accounts() {
        assertEquals(listOf(AccountKind.WALLET, AccountKind.BANK, AccountKind.BANK), plan.accounts.map { it.kind })
        assertEquals("Savings acc 1234", accountNamed("Commercial Bank").details)
        assertEquals(4, plan.accountEvents.count { it.accountId == accountNamed("Commercial Bank").id })
        assertEquals(2, plan.accountEvents.count { it.accountId == accountNamed("Sampath Savings").id })
    }

    @Test fun transactions() {
        val visible = plan.transactions.filter { it.type != TxType.ADJUSTMENT }
        // 8 wallet expenses + 2 incomes + 1 bank payment + transfer (2 rows)
        assertEquals(13, visible.size)
        assertEquals(9, visible.count { it.type == TxType.EXPENSE })
        assertEquals(2, visible.count { it.type == TxType.INCOME })
        assertEquals(2, visible.count { it.type == TxType.TRANSFER })

        val payment = visible.single { it.description == "Electricity bill" }
        assertEquals(accountNamed("Commercial Bank").id, payment.accountId)
        assertEquals(-780040L, payment.amount)
        assertEquals("Other", plan.categories.single { it.id == payment.categoryId }.name)

        val tea = visible.single { it.description == "Tea" } // trailing space trimmed
        assertEquals(-8000L, tea.amount)

        val salary = visible.single { it.description == "December salary" }
        assertNull(salary.categoryId)
        assertNull(visible.single { it.description == "Snacks" }.categoryId)

        val transfer = visible.filter { it.type == TxType.TRANSFER }
        assertEquals(setOf(-1000000L, 1000000L), transfer.map { it.amount }.toSet())
        assertEquals(1, transfer.map { it.transferGroupId }.distinct().size)
        assertEquals(accountNamed("Sampath Savings").id, transfer.single { it.amount > 0 }.accountId)
    }

    @Test fun categories() {
        assertEquals(listOf("Food", "Transport", "Clothes", "Education", "Other", "Health"), plan.categories.map { it.name })
        assertEquals(2001264486 or 0xFF000000.toInt(), plan.categories[0].color)
    }

    @Test fun tools() {
        assertEquals(3, plan.bills.size)
        val internet = plan.bills.single { it.title == "Internet" }
        assertTrue(internet.isPaid); assertTrue(internet.isMonthly)
        assertEquals(LocalDate.of(2026, 12, 24), internet.paidDate)
        assertEquals(202612, internet.lastPaidYearMonth)
        assertEquals("Fiber 100Mbps", internet.remarks)
        assertEquals(120050L, plan.bills.single { it.title == "Water bill" }.amount)
        assertEquals(LocalDate.of(2026, 12, 24), plan.bills.single { it.title == "Water bill" }.dueDate)

        val amaya = plan.loans.single { it.person == "Amaya" }
        assertTrue(amaya.settled); assertEquals(LoanDirection.LENT, amaya.direction)
        assertEquals(LoanDirection.BORROWED, plan.loans.single { it.person == "Kasun" }.direction)
        assertEquals(1250075L, plan.loans.single { it.person == "Nimal" }.amount)

        assertEquals(listOf(45050L, 22000L, 6500L), plan.cart.map { it.unitPrice })
        assertEquals(177100L, plan.cart.sumOf { it.unitPrice * it.quantity })
        assertTrue(plan.cart.single { it.name == "Bread" }.checked)

        val cse = plan.investments.single { it.title == "CSE shares" }
        assertEquals(5000000L, cse.invested); assertEquals(6250050L, cse.returned); assertEquals("Stocks", cse.tag)
        assertEquals(3, plan.investmentEvents.count { it.investmentId == cse.id })

        assertEquals(listOf(8000L, 35050L), plan.quickItems.map { it.price })
        assertEquals("Food", plan.categories.single { it.id == plan.quickItems[0].categoryId }.name)
    }

    @Test fun settings() {
        val s = plan.settings(AppSettings())
        assertEquals("Rs.", s.currencySymbol)
        assertEquals(6000000L, s.monthlyBudget)
        assertEquals(ThemeMode.DARK, s.themeMode)
        assertEquals(HomeTab.ACTIVITY, s.homeTab)
        assertTrue(s.proCached); assertTrue(s.onboardingDone)
        assertEquals(LegacyMigrationState.DONE, s.legacyMigration)
        assertTrue(PinHasher.verify("1357", s.pinHash!!, s.pinSalt!!))
        assertFalse(PinHasher.verify("0000", s.pinHash!!, s.pinSalt!!))
        assertEquals("en", plan.languageTag)
    }

    /** 1.x set MyWalletPro for every user on launch; only one_finance_pro meant a purchase. */
    @Test fun onlyThePurchaseFlagGrantsPro() {
        assertFalse(proWithout("one_finance_pro"))
        assertTrue(proWithout("MyWalletPro"))
    }

    private fun proWithout(flag: String): Boolean {
        val tmp = Files.createTempDirectory("legacy-pro").toFile()
        Fixtures.copyTo("seeded", File(tmp, "databases"), File(tmp, "shared_prefs"))
        val prefs = File(tmp, "shared_prefs/myPref.xml")
        val lines = prefs.readLines()
        val kept = lines.filterNot { "name=\"$flag\"" in it }
        assertEquals(lines.size - 1, kept.size)
        prefs.writeText(kept.joinToString("\n"))
        val snapshot = LegacyReader(File(tmp, "databases"), prefs).read()
        return LegacyMapper(labels, Locale.US).map(snapshot).settings(AppSettings()).proCached
    }
}

/** Same data, Sinhala UI, light theme, no PIN, comma-decimal prefs (written by 1.x in a comma locale). */
@RunWith(RobolectricTestRunner::class)
class LegacyMapperSinhalaTest {
    @Test fun sinhalaCommaLocale() {
        val tmp = Files.createTempDirectory("legacy-si").toFile()
        Fixtures.copyTo("seeded-si", File(tmp, "databases"), File(tmp, "shared_prefs"))
        val snapshot = LegacyReader(File(tmp, "databases"), File(tmp, "shared_prefs/myPref.xml")).read()
        val plan = LegacyMapper(ImportLabels("පසුම්බිය", "ඉදිරියට ගෙන ආ ශේෂය", "මකා දැමූ ගිණුම"), Locale.forLanguageTag("si-LK")).map(snapshot)
        val s = plan.settings(AppSettings())
        assertEquals("si", plan.languageTag)
        assertEquals(ThemeMode.LIGHT, s.themeMode)
        assertEquals("රු", s.currencySymbol)
        assertEquals(6000000L, s.monthlyBudget)
        assertNull(s.pinHash)
        assertEquals(HomeTab.WALLET, s.homeTab)
        assertEquals(Money(8357001), Money(plan.transactions.filter { it.accountId == 1L }.sumOf { it.amount }))
    }
}
