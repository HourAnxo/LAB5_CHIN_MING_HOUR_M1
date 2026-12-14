package com.example.expensetracker

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

private const val TAG = "ExpenseTracker"

// NEW (Lab 6 / App 2): ONE UI state for the Dashboard.
// The screen is always in exactly one of these. It can never be "loading AND error".
sealed interface DashboardUiState {
    data object Loading : DashboardUiState                              // D10
    data object Error : DashboardUiState                                // D11 + Retry
    data class Success(val expenses: List<Expense>) : DashboardUiState  // the normal Dashboard
}

// NEW (Lab 6): one-time messages for the snackbar (not "state": they happen once).
sealed interface ExpenseEvent {
    data class Deleted(val expense: Expense) : ExpenseEvent   // "Expense deleted" + Undo
    data object Saved : ExpenseEvent                           // "Expense saved"
    data object ActionFailed : ExpenseEvent                    // save/delete/undo didn't reach the server
}

// NEW (Lab 6): owns the list (it used to live in ExpenseApp).
// It survives rotation, so the list is NOT downloaded again when you turn the phone.
class ExpenseViewModel(private val repository: ExpenseRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<DashboardUiState>(DashboardUiState.Loading)
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _events = Channel<ExpenseEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        loadExpenses()   // the Dashboard loads its list from the API when the app opens
    }

    // Also used by the Retry button (D11).
    fun loadExpenses() {
        _uiState.value = DashboardUiState.Loading
        viewModelScope.launch {
            _uiState.value = try {
                DashboardUiState.Success(repository.getExpenses().newestFirst())
            } catch (e: Exception) {
                if (!e.isNetworkError()) throw e
                Log.e(TAG, "Load failed", e)
                DashboardUiState.Error
            }
        }
    }

    private fun findExpense(id: String): Expense? =
        (uiState.value as? DashboardUiState.Success)?.expenses?.find { it.id == id }

    // New id -> POST. Same id as one in the list -> PUT (edit).
    fun saveExpense(expense: Expense) {
        val isNew = findExpense(expense.id) == null
        viewModelScope.launch {
            try {
                if (isNew) repository.addExpense(expense) else repository.updateExpense(expense)
                // Only AFTER the server said OK -> the list always matches the server.
                updateList { list -> listOf(expense) + list.filterNot { it.id == expense.id } }
                _events.send(ExpenseEvent.Saved)
                Log.d(TAG, "Saved expense ${expense.id} (${if (isNew) "POST" else "PUT"})")
            } catch (e: Exception) {
                if (!e.isNetworkError()) throw e
                Log.e(TAG, "Save failed", e)
                _events.send(ExpenseEvent.ActionFailed)
            }
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            try {
                repository.deleteExpense(expense)
                updateList { list -> list.filterNot { it.id == expense.id } }
                _events.send(ExpenseEvent.Deleted(expense))      // shows Undo
                Log.d(TAG, "Deleted expense ${expense.id}")
            } catch (e: Exception) {
                if (!e.isNetworkError()) throw e
                Log.e(TAG, "Delete failed", e)
                _events.send(ExpenseEvent.ActionFailed)
            }
        }
    }

    // Undo after a delete -> send the SAME expense (same id) back with POST.
    fun undoDelete(expense: Expense) {
        viewModelScope.launch {
            try {
                repository.addExpense(expense)
                updateList { list -> listOf(expense) + list }
                Log.d(TAG, "Undo: restored expense ${expense.id}")
            } catch (e: Exception) {
                if (!e.isNetworkError()) throw e
                Log.e(TAG, "Undo failed", e)
                _events.send(ExpenseEvent.ActionFailed)
            }
        }
    }

    // Changes the list only when we are showing one (Success).
    // Sorting by date puts an Undo-ed expense back where it was.
    private fun updateList(change: (List<Expense>) -> List<Expense>) {
        _uiState.update { state ->
            if (state is DashboardUiState.Success) DashboardUiState.Success(change(state.expenses).newestFirst())
            else state
        }
    }

    companion object {
        // Tells viewModel() how to build this ViewModel (it needs a repository).
        val Factory = viewModelFactory {
            initializer { ExpenseViewModel(ExpenseRepository(ApiClient.expenseApi)) }
        }
    }
}

// Newest date at the top ("Recent expenses").
// For two expenses on the same day, the sort keeps their order, and we always
// put the changed one FIRST, so a new expense shows at the top like in Lab 5.
private fun List<Expense>.newestFirst(): List<Expense> = sortedByDescending { it.date }

// The errors we EXPECT from the network. Anything else is a real bug and should crash
// (so you see it), and CancellationException must never be caught (it stops coroutines).
//  - IOException:           no internet, airplane mode, timeout
//  - HttpException:         the server answered 4xx / 5xx
//  - SerializationException: the JSON didn't match ExpenseDto
private fun Exception.isNetworkError(): Boolean =
    this is IOException || this is HttpException || this is SerializationException
