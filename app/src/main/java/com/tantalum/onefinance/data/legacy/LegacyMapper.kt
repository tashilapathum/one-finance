package com.tantalum.onefinance.data.legacy

import com.tantalum.onefinance.core.money.AmountParser
import com.tantalum.onefinance.core.security.PinHasher
import com.tantalum.onefinance.core.money.Money
import com.tantalum.onefinance.data.db.AccountEntity
import com.tantalum.onefinance.data.db.AccountEventEntity
import com.tantalum.onefinance.data.db.AccountKind
import com.tantalum.onefinance.data.db.BillEntity
import com.tantalum.onefinance.data.db.CartItemEntity
import com.tantalum.onefinance.data.db.CategoryEntity
import com.tantalum.onefinance.data.db.InvestmentEntity
import com.tantalum.onefinance.data.db.InvestmentEventEntity
import com.tantalum.onefinance.data.db.InvestmentEventKind
import com.tantalum.onefinance.data.db.LoanDirection
import com.tantalum.onefinance.data.db.LoanEntity
import com.tantalum.onefinance.data.db.QuickItemEntity
import com.tantalum.onefinance.data.db.TransactionEntity
import com.tantalum.onefinance.data.db.TxType
import com.tantalum.onefinance.data.prefs.AppSettings
import com.tantalum.onefinance.data.prefs.HomeTab
import com.tantalum.onefinance.data.prefs.LegacyMigrationState
import com.tantalum.onefinance.data.prefs.ThemeMode
import java.math.BigDecimal
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** Labels the new app writes for things that did not exist as such in 1.x. */
data class ImportLabels(
    val walletName: String,
    val carriedOver: String,
    val deletedAccount: String,
)

/** Everything to write, with ids pre-assigned (the target tables are empty). */
data class ImportPlan(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val accountEvents: List<AccountEventEntity>,
    val bills: List<BillEntity>,
    val loans: List<LoanEntity>,
    val cart: List<CartItemEntity>,
    val investments: List<InvestmentEntity>,
    val investmentEvents: List<InvestmentEventEntity>,
    val quickItems: List<QuickItemEntity>,
    val settings: (AppSettings) -> AppSettings,
    /** BCP-47 tag for AppCompat per-app language, or null to follow the system. */
    val languageTag: String?,
    /** Account id → balance the account must have after import (equals 1.x balance). */
    val expectedBalances: Map<Long, Money>,
    val warnings: List<String>,
) {
    val summary: String
        get() = "accounts=${accounts.size} transactions=${transactions.count { it.type != TxType.ADJUSTMENT }} " +
            "categories=${categories.size} bills=${bills.size} loans=${loans.size} cart=${cart.size} " +
            "investments=${investments.size} quick=${quickItems.size} warnings=${warnings.size}"
}

class LegacyMapper(
    private val labels: ImportLabels,
    private val locale: Locale = Locale.getDefault(),
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val warnings = mutableListOf<String>()

    fun map(s: LegacySnapshot): ImportPlan {
        warnings.clear()

        // ---- categories -------------------------------------------------------------------
        val categories = mutableListOf<CategoryEntity>()
        fun categoryId(name: String, color: Int?): Long {
            val clean = name.trim()
            categories.firstOrNull { it.name.equals(clean, ignoreCase = true) }?.let { return it.id }
            val id = categories.size + 1L
            categories += CategoryEntity(id = id, name = clean, color = color ?: DEFAULT_COLOR, sortOrder = categories.size)
            return id
        }
        s.prefString("categories").orEmpty().split("~~~").map { it.trim() }.filter { it.isNotEmpty() }.forEach { item ->
            val (name, color) = splitNameColor(item)
            if (name.isNotBlank()) categoryId(name, color)
        }

        // ---- accounts ---------------------------------------------------------------------
        val accounts = mutableListOf<AccountEntity>()
        val events = mutableListOf<AccountEventEntity>()
        val walletId = 1L
        accounts += AccountEntity(id = walletId, name = labels.walletName, kind = AccountKind.WALLET, sortOrder = 0, createdAt = 0)
        val bankIdByLegacy = mutableMapOf<Long, Long>()
        val expected = mutableMapOf<Long, Money>()
        s.accounts.forEachIndexed { i, a ->
            val id = accounts.size + 1L
            bankIdByLegacy[a.id] = id
            val parsedEvents = a.activities.mapNotNull { splitTextTime(it) }
            val created = parsedEvents.minOfOrNull { it.second } ?: now()
            accounts += AccountEntity(
                id = id, name = a.name?.trim().orEmpty().ifEmpty { "Account ${i + 1}" }, kind = AccountKind.BANK,
                details = a.details?.trim().orEmpty(), sortOrder = i, createdAt = created,
            )
            parsedEvents.forEach { (text, time) -> events += AccountEventEntity(accountId = id, text = text, timestamp = time) }
            expected[id] = money(a.balance, "account '${a.name}' balance")
        }
        expected[walletId] = money(s.prefString("balance"), "wallet balance")

        // Which bank account a 1.x payment came from: its activity shares the same millis.
        val accountByEventTime = events.groupBy { it.timestamp }.mapValues { (_, v) -> v.map { it.accountId }.distinct() }
        var deletedAccountId: Long? = null
        fun deletedAccount(): Long = deletedAccountId ?: (accounts.size + 1L).also {
            deletedAccountId = it
            accounts += AccountEntity(id = it, name = labels.deletedAccount, kind = AccountKind.BANK, archived = true, sortOrder = 999, createdAt = 0)
        }
        fun bankByName(text: String): Long? = accounts
            .filter { it.kind == AccountKind.BANK && !it.archived && it.name.isNotEmpty() }
            .sortedByDescending { it.name.length }
            .firstOrNull { text.trim().endsWith(it.name.trim()) }?.id

        // ---- transactions -----------------------------------------------------------------
        val txs = mutableListOf<TransactionEntity>()
        var transferSeq = 0
        s.transactions.forEach { t ->
            val amount = money(t.amount, "transaction #${t.id} amount").abs()
            val time = t.timeInMillis?.trim()?.toLongOrNull() ?: run {
                warnings += "transaction #${t.id}: no timestamp"; now()
            }
            val description = t.description.orEmpty().substringBefore("###").trim()
            val (catName, catColor) = splitNameColor(t.category.orEmpty())
            val categoryRef: Long? = when {
                catName.isBlank() -> null
                catName in INCOME || catName in UNCATEGORIZED || catName in TRANSFER || catName in WITHDRAWAL -> null
                else -> categoryId(catName, catColor)
            }
            val isWalletTransfer = catName in TRANSFER || DEPOSIT_PREFIXES.any { description.startsWith(it) }
            when {
                t.prefix == "+" && catName in WITHDRAWAL -> {
                    txs += TransactionEntity(accountId = walletId, type = TxType.TRANSFER, amount = amount.minor,
                        description = description, timestamp = time, transferGroupId = "legacy-w-${t.id}")
                }
                t.prefix == "+" -> txs += TransactionEntity(accountId = walletId, type = TxType.INCOME, amount = amount.minor,
                    description = description, categoryId = categoryRef, timestamp = time)
                t.prefix == "-" -> txs += TransactionEntity(accountId = walletId, type = TxType.EXPENSE, amount = -amount.minor,
                    description = description, categoryId = categoryRef, timestamp = time)
                isWalletTransfer -> {
                    val target = bankByName(description)
                    if (target != null) {
                        val group = "legacy-t-${++transferSeq}"
                        txs += TransactionEntity(accountId = walletId, type = TxType.TRANSFER, amount = -amount.minor,
                            description = description, timestamp = time, transferGroupId = group, counterAccountId = target)
                        txs += TransactionEntity(accountId = target, type = TxType.TRANSFER, amount = amount.minor,
                            description = description, timestamp = time, transferGroupId = group, counterAccountId = walletId)
                    } else {
                        warnings += "transaction #${t.id}: transfer target not found, kept as wallet expense"
                        txs += TransactionEntity(accountId = walletId, type = TxType.EXPENSE, amount = -amount.minor,
                            description = description, timestamp = time)
                    }
                }
                else -> { // bank payment
                    val candidates = accountByEventTime[time].orEmpty()
                    val banks = accounts.filter { it.kind == AccountKind.BANK && !it.archived }
                    val accountId = candidates.firstOrNull() ?: banks.singleOrNull()?.id ?: run {
                        warnings += "transaction #${t.id}: payment account not found"
                        deletedAccount()
                    }
                    txs += TransactionEntity(accountId = accountId, type = TxType.EXPENSE, amount = -amount.minor,
                        description = description, categoryId = categoryRef, timestamp = time)
                }
            }
        }

        // 1.x wrote a payment/transfer twice: a transaction row and an activity note with the same millis.
        val txKeys = txs.map { it.accountId to it.timestamp }.toSet()
        events.removeAll { (it.accountId to it.timestamp) in txKeys }

        // ---- reconcile balances with "carried over" adjustments ----------------------------
        expected.forEach { (accountId, target) ->
            val sum = txs.filter { it.accountId == accountId }.sumOf { it.amount }
            val diff = target.minor - sum
            if (diff != 0L) {
                val first = (txs.filter { it.accountId == accountId }.map { it.timestamp } +
                    events.filter { it.accountId == accountId }.map { it.timestamp }).minOrNull()
                txs += TransactionEntity(accountId = accountId, type = TxType.ADJUSTMENT, amount = diff,
                    description = labels.carriedOver, timestamp = (first ?: now()) - 1)
            }
        }
        val walletCreated = txs.filter { it.accountId == walletId }.minOfOrNull { it.timestamp } ?: now()
        accounts[0] = accounts[0].copy(createdAt = walletCreated)

        val sortedTx = txs.sortedWith(compareBy({ it.timestamp }, { it.amount })).mapIndexed { i, tx -> tx.copy(id = i + 1L, createdAt = tx.timestamp) }

        // ---- tools ------------------------------------------------------------------------
        val bills = s.bills.map { b ->
            val paid = LegacyDates.parse(b.paidDate, locale)
            val due = LegacyDates.parse(b.dueDate, locale)
            val remarks = buildList {
                b.remarks?.trim()?.takeIf { it.isNotEmpty() }?.let(::add)
                if (due == null && !b.dueDate.isNullOrBlank() && b.dueDate != "N/A") add("Due: ${b.dueDate}")
            }.joinToString("\n")
            val lastPaid = when {
                !b.isPaid -> null
                paid != null -> paid.year * 100 + paid.monthValue
                b.lastPaidMonth in 1..12 -> YearMonth.now(zone).let { now ->
                    val year = if (b.lastPaidMonth > now.monthValue) now.year - 1 else now.year
                    year * 100 + b.lastPaidMonth
                }
                else -> null
            }
            BillEntity(title = b.title?.trim().orEmpty(), amount = money(b.amount, "bill '${b.title}'").abs().minor, isPaid = b.isPaid,
                paidDate = paid, dueDate = due, isMonthly = b.isMonthly, lastPaidYearMonth = lastPaid, remarks = remarks)
        }

        val loans = s.loans.map { l ->
            LoanEntity(direction = if (l.isLent) LoanDirection.LENT else LoanDirection.BORROWED, person = l.person?.trim().orEmpty(),
                amount = money(l.amount, "loan '${l.person}'").abs().minor, startDate = LegacyDates.parse(l.lentDate, locale),
                dueDate = LegacyDates.parse(l.dueDate, locale), settled = l.isSettled,
                settledDate = LegacyDates.parse(l.settledDate, locale), details = l.details?.trim().orEmpty())
        }

        val cart = s.cart.mapIndexed { i, c ->
            CartItemEntity(name = c.name?.trim().orEmpty(), unitPrice = money(c.price, "cart '${c.name}'").abs().minor,
                quantity = c.quantity.coerceAtLeast(1), checked = c.checked, createdAt = now() - (s.cart.size - i))
        }

        val investments = mutableListOf<InvestmentEntity>()
        val investmentEvents = mutableListOf<InvestmentEventEntity>()
        s.investments.forEachIndexed { i, inv ->
            val id = i + 1L
            investments += InvestmentEntity(id = id, title = inv.title?.trim().orEmpty(), description = inv.description?.trim().orEmpty(),
                invested = Money.of(BigDecimal.valueOf(inv.invested)).minor, returned = Money.of(BigDecimal.valueOf(inv.returned)).minor,
                startedAt = inv.dateInMillis.takeIf { it > 0 } ?: now(), tag = inv.tag?.trim().orEmpty())
            inv.history.mapNotNull { splitTextTime(it) }.forEach { (text, time) ->
                val created = text in CREATED_INVESTMENT
                investmentEvents += InvestmentEventEntity(investmentId = id,
                    kind = if (created) InvestmentEventKind.CREATED else InvestmentEventKind.LEGACY,
                    note = if (created) "" else text, timestamp = time)
            }
        }

        val quick = s.quickItems.mapIndexed { i, q ->
            val (catName, catColor) = splitNameColor(q.category.orEmpty())
            val cat = if (catName.isBlank() || catName in UNCATEGORIZED) null else categoryId(catName, catColor)
            QuickItemEntity(name = q.name?.trim().orEmpty(), price = money(q.price, "quick item '${q.name}'").abs().minor,
                categoryId = cat, accountId = null, sortOrder = i)
        }

        // ---- preferences -----------------------------------------------------------------
        val prefs = s
        val pin = prefs.prefString("userPin")?.takeIf { prefs.prefBool("pinEnabled") && it.isNotBlank() }
        val pinHash = pin?.let { PinHasher.hash(it) }
        val homeTab = when (prefs.prefString("homeScreen")?.trim()?.lowercase()) {
            "bank" -> HomeTab.ACCOUNTS
            "transactions" -> HomeTab.ACTIVITY
            "investments" -> HomeTab.INVESTMENTS
            "tools" -> HomeTab.TOOLS
            else -> HomeTab.WALLET
        }
        val theme = when (prefs.prefString("theme")?.trim()?.lowercase()) {
            "dark" -> ThemeMode.DARK
            "light" -> ThemeMode.LIGHT
            else -> ThemeMode.SYSTEM
        }
        val language = prefs.prefString("language")?.trim()
        val languageTag = when {
            language == null -> null
            language == "සිංහල" || language.equals("sinhala", true) -> "si"
            language.equals("english", true) -> "en"
            else -> null
        }
        val budget = prefs.prefString("monthlyBudget")?.let { AmountParser.parse(it, locale) } ?: Money.ZERO
        val reminderMinute = prefs.prefString("timeString")?.let { LegacyDates.parseTimeOfDay(it, locale) }
        val settings: (AppSettings) -> AppSettings = { current ->
            current.copy(
                themeMode = theme,
                currencySymbol = prefs.prefString("currency")?.trim().orEmpty(),
                monthlyBudget = budget.minor,
                allowNegativeBalance = prefs.prefBool("negativeEnabled"),
                confirmExit = prefs.prefBool("exitConfirmation"),
                homeTab = homeTab,
                pinHash = pinHash?.hash,
                pinSalt = pinHash?.salt,
                onboardingDone = true,
                lastWhatsNewVersion = 0,
                // Not MyWalletPro: 1.x set that for everyone on launch.
                proCached = current.proCached || prefs.prefBool("one_finance_pro"),
                legacyMigration = LegacyMigrationState.DONE,
                quickListHintDismissed = prefs.prefBool("quick_list_helper_dismissed"),
                dailyReminder = prefs.prefBool("isNotificationSet"),
                reminderMinuteOfDay = reminderMinute ?: current.reminderMinuteOfDay,
            )
        }

        if (categories.isEmpty()) DEFAULT_CATEGORIES.forEachIndexed { i, (n, c) -> categories += CategoryEntity(i + 1L, n, c, i) }

        return ImportPlan(
            accounts = accounts, categories = categories, transactions = sortedTx, accountEvents = events, bills = bills,
            loans = loans, cart = cart, investments = investments, investmentEvents = investmentEvents, quickItems = quick,
            settings = settings, languageTag = languageTag, expectedBalances = expected, warnings = warnings.toList(),
        )
    }

    private fun money(raw: String?, what: String): Money {
        if (raw.isNullOrBlank()) return Money.ZERO
        return AmountParser.parse(raw, locale) ?: run {
            warnings += "$what: could not read \"$raw\", imported as 0"
            Money.ZERO
        }
    }

    companion object {
        const val DEFAULT_COLOR = 0xFF8A8F98.toInt()
        val INCOME = setOf("Income", "ආදායම්")
        val UNCATEGORIZED = setOf("Uncategorized", "වර්ගීකරණය නොකළ")
        val TRANSFER = setOf("Account transfer", "ගිණුම අතර මාරු කිරීම")
        val WITHDRAWAL = setOf("Withdrawal", "මුදල් ආපසු ගැනීම")
        val CREATED_INVESTMENT = setOf("Created investment", "ආයෝජනය සාදන ලදී")
        val DEPOSIT_PREFIXES = listOf("Deposit from Wallet to ", "පසුම්බියෙන් ->")
        val DEFAULT_CATEGORIES = listOf(
            "Food" to 0xFF2E9E6B.toInt(), "Transport" to 0xFF2F6FDE.toInt(), "Clothes" to 0xFFC2569B.toInt(),
            "Education" to 0xFFE0A030.toInt(), "Other" to 0xFF8A8F98.toInt(),
        )

        /** "Food###2001264486" → ("Food", colour). 1.x colours carry ~47% alpha; made opaque here. */
        fun splitNameColor(raw: String): Pair<String, Int?> {
            val parts = raw.split("###")
            val color = parts.getOrNull(1)?.trim()?.toIntOrNull()?.let { it or 0xFF000000.toInt() }
            return parts[0].trim() to color
        }

        /** "Some text###1798061197478" → ("Some text", 1798061197478). */
        fun splitTextTime(raw: String): Pair<String, Long>? {
            val idx = raw.lastIndexOf("###")
            if (idx < 0) return null
            val time = raw.substring(idx + 3).trim().toLongOrNull() ?: return null
            return raw.substring(0, idx).trim() to time
        }
    }
}
