package com.example.expensetracker

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.metadata
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.flow.collectLatest

// REMOVED (Lab 6): ExpenseListSaver, DeletedExpense and the rememberSaveable list.
// The list now lives in ExpenseViewModel, which survives rotation by itself.

// Part 1: Detail slides in from the right and slides out to the right
// (back arrow, phone Back, and the predictive back gesture).
private val slideFromRight = metadata {
    put(NavDisplay.TransitionKey) {
        slideInHorizontally(initialOffsetX = { it }) togetherWith ExitTransition.KeepUntilTransitionsFinished
    }
    put(NavDisplay.PopTransitionKey) {
        EnterTransition.None togetherWith slideOutHorizontally(targetOffsetX = { it })
    }
    put(NavDisplay.PredictivePopTransitionKey, { _: Int ->
        EnterTransition.None togetherWith slideOutHorizontally(targetOffsetX = { it })
    })
}

// The "caller". CHANGED (Lab 6): it no longer OWNS the list. It reads the state from
// the ViewModel and passes the user's actions to it. No screen calls the network.
@Composable
fun ExpenseApp(
    viewModel: ExpenseViewModel = viewModel(factory = ExpenseViewModel.Factory),   // NEW (Lab 6)
) {
    // NEW (Lab 6): ONE state for the Dashboard: Loading / Error / Success(list)
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Part 1: the back stack. Saved in the Bundle -> rotation keeps the same screen.
    val backStack = rememberNavBackStack(DashboardKey)

    // NEW (Lab 6): shows the snackbar for each one-time event from the ViewModel.
    // collectLatest: a new event replaces the snackbar that is showing (like Lab 4).
    LaunchedEffect(Unit) {
        viewModel.events.collectLatest { event ->
            when (event) {
                is ExpenseEvent.Deleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = context.getString(R.string.expense_deleted),
                        actionLabel = context.getString(R.string.undo),
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoDelete(event.expense)          // Undo -> POST again
                    }
                }
                ExpenseEvent.Saved ->
                    snackbarHostState.showSnackbar(context.getString(R.string.expense_saved))
                ExpenseEvent.ActionFailed ->
                    snackbarHostState.showSnackbar(context.getString(R.string.error_action))
            }
        }
    }

    // Looks in the list we are SHOWING. Reading `uiState` (a Compose State) here means
    // Detail and Form update by themselves when the list changes.
    fun findExpense(id: String): Expense? =
        (uiState as? DashboardUiState.Success)?.expenses?.find { it.id == id }

    // Pop only if this screen is still on top, so a double tap can't pop two screens.
    fun popIfTop(key: NavKey) {
        if (backStack.lastOrNull() == key) backStack.removeLastOrNull()
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
        entryProvider = entryProvider {

            entry<DashboardKey> {
                DashboardScreen(
                    uiState = uiState,                                        // CHANGED (Lab 6)
                    snackbarHostState = snackbarHostState,
                    onAddExpense = { backStack.add(FormKey()) },
                    onDeleteExpense = { viewModel.deleteExpense(it) },        // CHANGED (Lab 6)
                    onExpenseClick = { backStack.add(DetailKey(it.id)) },
                    onRetry = { viewModel.loadExpenses() },                   // NEW (Lab 6): D11 Retry
                )
            }

            entry<DetailKey>(metadata = slideFromRight) { key ->
                DetailScreen(
                    expense = findExpense(key.expenseId),           // CHANGED (Lab 6)
                    snackbarHostState = snackbarHostState,
                    onBack = { popIfTop(key) },
                    onEdit = { backStack.add(FormKey(key.expenseId)) },
                    onDelete = {
                        findExpense(key.expenseId)?.let { viewModel.deleteExpense(it) }
                        popIfTop(key)          // Detail leaves the stack -> Back never shows it again
                    },
                )
            }

            entry<FormKey> { key ->
                val existing = key.expenseId?.let { findExpense(it) }   // CHANGED (Lab 6)
                if (key.expenseId != null && existing == null) {
                    NotFoundScreen(stringResource(R.string.edit_expense), onBack = { popIfTop(key) })
                } else {
                    ExpenseFormScreen(
                        existing = existing,
                        onClose = { popIfTop(key) },
                        onSave = { expense ->
                            viewModel.saveExpense(expense)   // CHANGED (Lab 6): POST (new) or PUT (edit)
                            popIfTop(key)      // Form leaves the stack -> Back never shows it again
                            // "Expense saved" now comes from the ViewModel, AFTER the server said OK.
                        },
                    )
                }
            }
        },
    )
}
