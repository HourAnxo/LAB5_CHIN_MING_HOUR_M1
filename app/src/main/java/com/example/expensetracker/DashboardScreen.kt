package com.example.expensetracker

import android.content.res.Configuration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.expensetracker.ui.theme.ExpenseTrackerTheme
import java.time.YearMonth

// Stateless: it only shows the state it is given and calls the events it is given.
// CHANGED (Lab 6): gets ONE uiState (Loading / Error / Success) instead of a list.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,                         // CHANGED (Lab 6)
    snackbarHostState: SnackbarHostState,
    onAddExpense: () -> Unit,
    onDeleteExpense: (Expense) -> Unit,
    onExpenseClick: (Expense) -> Unit,                 // Lab 5: open Detail
    onRetry: () -> Unit,                               // NEW (Lab 6): D11 Retry button
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.app_name)) })
        },
        floatingActionButton = {
            // CHANGED (Lab 6): "+" only when the list is there (not while loading / on error)
            if (uiState is DashboardUiState.Success) {
                FloatingActionButton(onClick = onAddExpense) {
                    Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_expense))
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        // NEW (Lab 6): one `when` -> exactly one of the 3 views is on screen.
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
        when (uiState) {
            DashboardUiState.Loading -> LoadingView(contentModifier)                     // D10
            DashboardUiState.Error -> ErrorView(onRetry = onRetry, modifier = contentModifier) // D11
            is DashboardUiState.Success -> DashboardContent(
                expenses = uiState.expenses,
                onDeleteExpense = onDeleteExpense,
                onExpenseClick = onExpenseClick,
                modifier = contentModifier
            )
        }
    }
}

// NEW (Lab 6 / D10): shown while the list loads.
// TODO: if your D10 design is a progress bar or skeleton rows, draw that here instead.
@Composable
private fun LoadingView(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.loading_expenses),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// NEW (Lab 6 / D11): shown when the load fails (e.g. airplane mode). Retry loads again.
// TODO: if your D11 design is a banner or a snackbar, draw that here instead.
@Composable
private fun ErrorView(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(dimensionResource(R.dimen.spacing_large)),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error
        )
        Text(
            text = stringResource(R.string.error_load_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.error_load_message),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Button(onClick = onRetry) { Text(stringResource(R.string.retry)) }
    }
}

// The Lab 5 Dashboard, unchanged except: it is now the "Success" view,
// and the Scaffold moved up into DashboardScreen.
@Composable
private fun DashboardContent(
    expenses: List<Expense>,
    onDeleteExpense: (Expense) -> Unit,
    onExpenseClick: (Expense) -> Unit,
    modifier: Modifier = Modifier
) {
    // NEW (Part 4): the chosen category. null = "All".
    // rememberSaveable -> the choice stays after a rotation.
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }

    // NEW (Part 4): a PLAIN val for the filtered list.
    // Worked out again on every change, so it can never get out of sync.
    val visibleExpenses =
        if (selectedCategory == null) expenses
        else expenses.filter { it.category == selectedCategory }

    // NEW (Part 5): the total follows the filter, in KHR (USD x 4,000).
    val totalKhr = visibleExpenses.sumOf { it.amountInKhr() }

    // Plain vals: worked out from the list on every change. No second state to keep in sync.
    // CHANGED: category totals are now in KHR too, so USD and KHR add up correctly.
    val thisMonth = YearMonth.now()
    val monthExpenses = expenses.filter { YearMonth.from(it.date) == thisMonth }
    val categoryTotals = Categories.all.associateWith { category ->
        monthExpenses.filter { it.category == category }.sumOf { it.amountInKhr() }
    }

    // CHANGED: a plain val. visibleExpenses already follows the filter, so just ask it.
    val isEmpty = visibleExpenses.isEmpty()

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = dimensionResource(R.dimen.screen_padding),
            top = dimensionResource(R.dimen.screen_padding),
            end = dimensionResource(R.dimen.screen_padding),
            bottom = dimensionResource(R.dimen.fab_clearance)
        ),
        verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_medium))
    ) {
        // CHANGED: the total (follows the filter, animated, in KHR)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(modifier = Modifier.padding(dimensionResource(R.dimen.card_padding))) {
                    Text(
                        text = stringResource(R.string.total),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    AnimatedTotal(totalKhr = totalKhr)
                }
            }
        }

        // NEW (Part 4 / D9): the category filter
        item {
            CategoryFilterRow(
                selected = selectedCategory,
                onSelect = { selectedCategory = it }
            )
        }

        // Spending by category (this month, in KHR)
        // CHANGED: the title now says "Spending this month" (only the text in strings.xml changed)
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(dimensionResource(R.dimen.card_padding)),
                    verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
                ) {
                    Text(
                        text = stringResource(R.string.spending_by_category),
                        style = MaterialTheme.typography.titleMedium
                    )
                    categoryTotals.forEach { (category, total) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(categoryLabelRes(category)),
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                text = formatMoney(total, "KHR"),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        // Recent expenses heading
        item {
            Text(
                text = stringResource(R.string.recent_expenses),
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Empty message OR the list
        if (isEmpty) {
            item {
                // CHANGED: a different message when a category filter is on
                Text(
                    text = if (selectedCategory == null) stringResource(R.string.no_expenses_yet)
                    else stringResource(R.string.no_expenses_in_category),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(dimensionResource(R.dimen.spacing_large))
                )
            }
        } else {
            // CHANGED: visibleExpenses instead of expenses
            items(visibleExpenses, key = { it.id }) { expense ->
                ExpenseRow(
                    expense = expense,
                    onClick = { onExpenseClick(expense) },   // NEW
                    onDelete = { onDeleteExpense(expense) }
                )
            }
        }
    }
}

// NEW (Part 5): the total counts to its new value in about half a second.
//
// Problem: when we come back from Detail or Form, Navigation 3 builds the
// Dashboard again, so animateFloatAsState would START at the new total and
// there would be nothing to animate.
// Fix: remember the last number we SHOWED (rememberSaveable keeps it while the
// Dashboard is in the back stack), start from it, then move to the real total.
@Composable
private fun AnimatedTotal(totalKhr: Double) {
    var lastShown by rememberSaveable { mutableFloatStateOf(totalKhr.toFloat()) }
    var target by remember { mutableFloatStateOf(lastShown) }

    LaunchedEffect(totalKhr) { target = totalKhr.toFloat() }

    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 500),
        label = "total",
        finishedListener = { lastShown = it }
    )

    // A Float can't hold every big number exactly (e.g. 20,000,001).
    // While counting, show the Float. When it arrives, show the exact Double.
    val shown = if (animated == totalKhr.toFloat()) totalKhr else animated.toDouble()

    Text(
        text = formatMoney(shown, "KHR"),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onPrimaryContainer
    )
}

// NEW (D9): "All" + each of your categories, as chips you can scroll sideways
@Composable
private fun CategoryFilterRow(selected: String?, onSelect: (String?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.filter_all)) }
        )
        Categories.all.forEach { category ->
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(category) },
                label = { Text(stringResource(categoryLabelRes(category))) }
            )
        }
    }
}

@Composable
private fun ExpenseRow(
    expense: Expense,
    onClick: () -> Unit,                               // NEW
    onDelete: () -> Unit
) {
    // CHANGED: Card(onClick = ...) makes the whole row tappable (opens Detail)
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(start = dimensionResource(R.dimen.card_padding)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(dimensionResource(R.dimen.spacing_small))
            ) {
                Text(
                    text = formatMoney(expense.amount, expense.currency),
                    style = MaterialTheme.typography.titleMedium
                )
                // Remark is optional user text, so it is shown only when there is one.
                expense.remark?.takeIf { it.isNotBlank() }?.let { remark ->
                    Text(
                        text = remark,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Text(
                    text = stringResource(
                        R.string.expense_row_summary,
                        stringResource(categoryLabelRes(expense.category)),
                        // Formatted for the phone's language (e.g. "Nov 7, 2026"), not ISO.
                        // CHANGED: uses formatDate, so Dashboard and Detail show dates the same way.
                        formatDate(expense.date)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(R.string.delete_expense),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

// Holds its own list (like ExpenseApp does) so + and delete really work in the previews.
// Android Studio previews are still pictures until you click "Start Interactive Mode".
@Composable
private fun InteractiveDashboardPreview(initial: List<Expense>) {
    val expenses = remember { initial.toMutableStateList() }
    var sampleCount by remember { mutableIntStateOf(initial.size) }
    DashboardScreen(
        uiState = DashboardUiState.Success(expenses),   // CHANGED (Lab 6)
        snackbarHostState = remember { SnackbarHostState() },
        onAddExpense = { expenses.add(0, createSampleExpense(sampleCount++)) },
        onDeleteExpense = { expenses.remove(it) },
        onExpenseClick = {},                           // no navigation in a preview
        onRetry = {}                                   // NEW (Lab 6)
    )
}

@Preview(name = "Light", showBackground = true)
@Composable
private fun DashboardPreviewLight() {
    ExpenseTrackerTheme(darkTheme = false) {
        InteractiveDashboardPreview(listOf(createSampleExpense(0), createSampleExpense(2)))
    }
}

@Preview(name = "Dark, empty", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DashboardPreviewDarkEmpty() {
    ExpenseTrackerTheme(darkTheme = true) {
        InteractiveDashboardPreview(emptyList())
    }
}

// Same screen with all text from values-km/strings.xml.
@Preview(name = "Khmer", showBackground = true, locale = "km")
@Composable
private fun DashboardPreviewKhmer() {
    ExpenseTrackerTheme(darkTheme = false) {
        InteractiveDashboardPreview(listOf(createSampleExpense(0), createSampleExpense(3)))
    }
}

// NEW (Lab 6): D10 and D11 previews (no network needed: we just pass the state).
@Preview(name = "D10 Loading", showBackground = true)
@Composable
private fun DashboardPreviewLoading() {
    ExpenseTrackerTheme {
        DashboardScreen(
            uiState = DashboardUiState.Loading,
            snackbarHostState = remember { SnackbarHostState() },
            onAddExpense = {}, onDeleteExpense = {}, onExpenseClick = {}, onRetry = {}
        )
    }
}

@Preview(name = "D11 Error (Khmer)", showBackground = true, locale = "km")
@Composable
private fun DashboardPreviewError() {
    ExpenseTrackerTheme {
        DashboardScreen(
            uiState = DashboardUiState.Error,
            snackbarHostState = remember { SnackbarHostState() },
            onAddExpense = {}, onDeleteExpense = {}, onExpenseClick = {}, onRetry = {}
        )
    }
}

// REMOVED (Lab 6): the "Full app" preview. ExpenseApp now needs the ViewModel and the
// real API, which a preview can't reach. Run the app on the emulator instead.