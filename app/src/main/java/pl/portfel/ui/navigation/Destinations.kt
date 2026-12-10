package pl.portfel.ui.navigation

import kotlinx.serialization.Serializable

// Bezpieczne typowo trasy nawigacji (Navigation Compose + kotlinx.serialization).
@Serializable data object DashboardDestination
@Serializable data object TransactionsDestination
@Serializable data object BudgetsDestination
@Serializable data object ReportsDestination
@Serializable data object SettingsDestination
@Serializable data object CategoriesDestination
@Serializable data object RatesDestination

/** @param id 0 oznacza nową transakcję. */
@Serializable data class TransactionEditDestination(val id: Long = 0L, val type: String? = null)
