package com.tantalum.onefinance.navigation

import kotlinx.serialization.Serializable

@Serializable data object WalletRoute
@Serializable data object AccountsRoute
@Serializable data object ActivityRoute
@Serializable data object InvestmentsRoute
@Serializable data object ToolsRoute

@Serializable data class AccountDetailRoute(val id: Long)
@Serializable data class InvestmentDetailRoute(val id: Long)
@Serializable data object ReportsRoute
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
