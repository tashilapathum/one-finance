package com.tantalum.onefinance.navigation

import com.tantalum.onefinance.core.time.PeriodKind
import kotlinx.serialization.Serializable

@Serializable data object WalletRoute
@Serializable data object AccountsRoute
@Serializable data object ActivityRoute
@Serializable data object InvestmentsRoute
@Serializable data object ToolsRoute

@Serializable data class AccountDetailRoute(val id: Long)
@Serializable data class InvestmentDetailRoute(val id: Long)
/** [period] is a [PeriodKind] name; a string because R8 renames enums that routes look up by class. */
@Serializable data class ReportsRoute(val period: String = PeriodKind.MONTH.name)
@Serializable data object CategoriesRoute
@Serializable data object QuickListRoute
@Serializable data object SettingsRoute
@Serializable data object ProRoute
@Serializable data object AboutRoute
@Serializable data object LicensesRoute
@Serializable data object BillsRoute
@Serializable data object CartRoute
@Serializable data object LoansRoute
@Serializable data object CalculatorRoute
