package com.tantalum.onefinance.data.legacy

/**
 * Raw rows as 1.x stored them. Every value is kept as text/primitive exactly as found so the
 * mapping logic ([LegacyMapper]) can be tested on plain JVM objects.
 */
data class LegacySnapshot(
    val transactions: List<LegacyTransaction> = emptyList(),
    val accounts: List<LegacyAccount> = emptyList(),
    val bills: List<LegacyBill> = emptyList(),
    val loans: List<LegacyLoan> = emptyList(),
    val cart: List<LegacyCartItem> = emptyList(),
    val investments: List<LegacyInvestment> = emptyList(),
    val quickItems: List<LegacyQuickItem> = emptyList(),
    val prefs: Map<String, Any?> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = transactions.isEmpty() && accounts.isEmpty() && bills.isEmpty() && loans.isEmpty() &&
            cart.isEmpty() && investments.isEmpty() && quickItems.isEmpty() && prefs.isEmpty()

    fun prefString(key: String): String? = prefs[key] as? String
    fun prefBool(key: String): Boolean = prefs[key] as? Boolean ?: false
}

data class LegacyTransaction(
    val id: Long,
    val prefix: String?,
    val amount: String?,
    val description: String?,
    val timeInMillis: String?,
    val category: String?,
)

data class LegacyAccount(
    val id: Long,
    val name: String?,
    val balance: String?,
    val details: String?,
    /** Already split on ",,,". */
    val activities: List<String>,
)

data class LegacyBill(
    val id: Long,
    val isPaid: Boolean,
    val title: String?,
    val amount: String?,
    val paidDate: String?,
    val dueDate: String?,
    val remarks: String?,
    val isMonthly: Boolean,
    val lastPaidMonth: Int,
)

data class LegacyLoan(
    val id: Long,
    val isLent: Boolean,
    val isSettled: Boolean,
    val person: String?,
    val amount: String?,
    val settledDate: String?,
    val lentDate: String?,
    val dueDate: String?,
    val details: String?,
)

data class LegacyCartItem(
    val id: Long,
    val name: String?,
    val price: String?,
    val quantity: Int,
    val checked: Boolean,
)

data class LegacyInvestment(
    val id: Long,
    val title: String?,
    val description: String?,
    val invested: Double,
    val returned: Double,
    val dateInMillis: Long,
    val tag: String?,
    val history: List<String>,
)

data class LegacyQuickItem(
    val id: Long,
    val name: String?,
    val price: String?,
    val category: String?,
)
