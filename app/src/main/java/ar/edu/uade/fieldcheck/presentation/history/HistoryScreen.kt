package ar.edu.uade.fieldcheck.presentation.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ar.edu.uade.fieldcheck.R
import ar.edu.uade.fieldcheck.core.model.UiState
import ar.edu.uade.fieldcheck.core.theme.FieldCheckTheme
import ar.edu.uade.fieldcheck.domain.model.Inspection
import ar.edu.uade.fieldcheck.domain.model.InspectionHistory
import ar.edu.uade.fieldcheck.domain.model.InspectionStatus
import ar.edu.uade.fieldcheck.domain.model.SyncStatus
import ar.edu.uade.fieldcheck.presentation.common.components.DarkModeToggleButton
import ar.edu.uade.fieldcheck.presentation.common.components.EmptyState
import ar.edu.uade.fieldcheck.presentation.common.components.ErrorState
import ar.edu.uade.fieldcheck.presentation.common.components.OfflineBanner
import ar.edu.uade.fieldcheck.presentation.history.components.HistoryLoadingSkeleton
import ar.edu.uade.fieldcheck.presentation.history.components.InspectionCard

/**
 * Pantalla P1 sin lógica: recibe el estado y avisa las acciones por callbacks.
 * Al no depender del ViewModel se puede ver en el Preview de Android Studio.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    uiState: UiState<InspectionHistory>,
    isOnline: Boolean,
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onNewInspectionClick: () -> Unit,
    onInspectionClick: (Inspection) -> Unit,
    onRetryClick: () -> Unit,
    modifier: Modifier = Modifier,
    discardActions: DiscardActions = DiscardActions(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    nowMillis: Long = System.currentTimeMillis(),
) {
    val pendingDiscard = discardActions.inspectionPendingDiscard
    if (pendingDiscard != null) {
        DiscardInspectionDialog(
            siteName = pendingDiscard.siteName,
            onConfirm = discardActions.onConfirm,
            onDismiss = discardActions.onDismiss,
        )
    }

    Scaffold(
        modifier = modifier,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                // En Figma la barra no tiene fondo propio: es del mismo color que la pantalla.
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                actions = {
                    DarkModeToggleButton(
                        isDarkMode = isDarkMode,
                        onDarkModeChange = onDarkModeChange,
                    )
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewInspectionClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = { Icon(imageVector = Icons.Filled.Add, contentDescription = null) },
                text = { Text(text = stringResource(R.string.history_new_inspection)) },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // El banner va arriba de todo y no deshabilita nada (docs/pantallas.md, P1 · Offline).
            if (!isOnline) {
                OfflineBanner()
            }

            HistoryContent(
                uiState = uiState,
                onInspectionClick = onInspectionClick,
                onDiscardClick = discardActions.onDiscardClick,
                onRetryClick = onRetryClick,
                nowMillis = nowMillis,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )
        }
    }
}

@Composable
private fun HistoryContent(
    uiState: UiState<InspectionHistory>,
    onInspectionClick: (Inspection) -> Unit,
    onDiscardClick: (Inspection) -> Unit,
    onRetryClick: () -> Unit,
    nowMillis: Long,
    modifier: Modifier = Modifier,
) {
    when (uiState) {
        is UiState.Loading -> {
            HistoryLoadingSkeleton(modifier = modifier)
        }

        is UiState.Error -> {
            ErrorState(
                message = uiState.message,
                onRetryClick = onRetryClick,
                modifier = modifier,
            )
        }

        is UiState.Success -> {
            val history = uiState.data
            if (history.isEmpty()) {
                EmptyState(
                    title = stringResource(R.string.history_empty_title),
                    description = stringResource(R.string.history_empty_description),
                    modifier = modifier,
                )
            } else {
                HistoryList(
                    history = history,
                    onInspectionClick = onInspectionClick,
                    onDiscardClick = onDiscardClick,
                    nowMillis = nowMillis,
                    modifier = modifier,
                )
            }
        }
    }
}

@Composable
private fun HistoryList(
    history: InspectionHistory,
    onInspectionClick: (Inspection) -> Unit,
    onDiscardClick: (Inspection) -> Unit,
    nowMillis: Long,
    modifier: Modifier = Modifier,
) {
    val inProgressTitle = stringResource(R.string.history_section_in_progress)
    val finishedTitle = stringResource(R.string.history_section_finished)

    LazyColumn(
        modifier = modifier,
        // Espacio abajo para que el FAB no tape la última tarjeta.
        contentPadding = PaddingValues(start = 16.dp, top = 0.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // "En curso" va primero y solo se muestra si hay alguna.
        if (history.inProgress.isNotEmpty()) {
            inspectionSection(
                title = inProgressTitle,
                inspections = history.inProgress,
                onInspectionClick = onInspectionClick,
                onDiscardClick = onDiscardClick,
                nowMillis = nowMillis,
            )
        }
        if (history.finished.isNotEmpty()) {
            inspectionSection(
                title = finishedTitle,
                inspections = history.finished,
                onInspectionClick = onInspectionClick,
                // Una finalizada no se descarta (R6): su tarjeta no tiene menú.
                onDiscardClick = null,
                nowMillis = nowMillis,
            )
        }
    }
}

/** Agrega a la lista un título de sección seguido de sus tarjetas. */
private fun LazyListScope.inspectionSection(
    title: String,
    inspections: List<Inspection>,
    onInspectionClick: (Inspection) -> Unit,
    onDiscardClick: ((Inspection) -> Unit)?,
    nowMillis: Long,
) {
    item(key = "section-$title") {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(start = 4.dp, top = 8.dp)
                .semantics { heading() },
        )
    }
    items(
        items = inspections,
        key = { inspection -> inspection.clientUuid },
    ) { inspection ->
        InspectionCard(
            inspection = inspection,
            onClick = { onInspectionClick(inspection) },
            onDiscardClick = onDiscardClick?.let { discard -> { discard(inspection) } },
            nowMillis = nowMillis,
        )
    }
}

/**
 * Lo que P1 necesita para descartar una inspección en curso. Por defecto no hace nada,
 * así los previews no tienen que pasarlo.
 *
 * @property inspectionPendingDiscard la inspección del diálogo de confirmación abierto, o `null`.
 */
data class DiscardActions(
    val inspectionPendingDiscard: Inspection? = null,
    val onDiscardClick: (Inspection) -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/** "¿Descartar la inspección?": borra datos que no están en ningún otro lado, por eso se confirma. */
@Composable
private fun DiscardInspectionDialog(
    siteName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.history_discard_title)) },
        text = { Text(text = stringResource(R.string.history_discard_message, siteName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.history_discard_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.history_discard_cancel))
            }
        },
    )
}

// ----- Previews: se ven en Android Studio sin correr la app -----

/** "Ahora" fijo de los previews: 25/09/2026 18:00 (hora local aproximada). */
private const val PREVIEW_NOW = 1_790_362_800_000L
private const val ONE_HOUR = 60L * 60L * 1000L

private fun previewInspection(
    id: String,
    siteName: String,
    templateName: String,
    status: InspectionStatus,
    syncStatus: SyncStatus,
    completedItems: Int,
    hoursAgo: Long,
): Inspection {
    val date = PREVIEW_NOW - hoursAgo * ONE_HOUR
    return Inspection(
        clientUuid = id,
        templateName = templateName,
        siteName = siteName,
        status = status,
        syncStatus = syncStatus,
        startedAt = date,
        finishedAt = date,
        totalItems = 20,
        completedItems = completedItems,
    )
}

private fun previewHistory(): InspectionHistory {
    return InspectionHistory(
        inProgress = listOf(
            previewInspection(
                "1", "Obra Av. Siempreviva 742 — Subsuelo 2", "Control semanal de obra",
                InspectionStatus.IN_PROGRESS, SyncStatus.PENDING, completedItems = 7, hoursAgo = 8,
            ),
        ),
        finished = listOf(
            previewInspection(
                "2", "Planta Norte — Sala de bombas", "Sala técnica",
                InspectionStatus.FINISHED, SyncStatus.PENDING, completedItems = 20, hoursAgo = 26,
            ),
            previewInspection(
                "3", "Edificio Rivadavia 1200 — Azotea", "Control semanal de obra",
                InspectionStatus.FINISHED, SyncStatus.SYNCED, completedItems = 20, hoursAgo = 55,
            ),
            previewInspection(
                "4", "Depósito Lanús — Nave 3", "Seguridad e higiene",
                InspectionStatus.FINISHED, SyncStatus.FAILED, completedItems = 20, hoursAgo = 104,
            ),
        ),
    )
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenContentPreview() {
    FieldCheckTheme {
        HistoryScreen(
            uiState = UiState.Success(previewHistory()),
            isOnline = true,
            isDarkMode = false,
            onDarkModeChange = {},
            onNewInspectionClick = {},
            onInspectionClick = {},
            onRetryClick = {},
            nowMillis = PREVIEW_NOW,
        )
    }
}

@Preview(showBackground = true, name = "Modo oscuro")
@Composable
private fun HistoryScreenDarkPreview() {
    FieldCheckTheme(darkTheme = true) {
        HistoryScreen(
            uiState = UiState.Success(previewHistory()),
            isOnline = true,
            isDarkMode = true,
            onDarkModeChange = {},
            onNewInspectionClick = {},
            onInspectionClick = {},
            onRetryClick = {},
            nowMillis = PREVIEW_NOW,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenOfflinePreview() {
    FieldCheckTheme {
        HistoryScreen(
            uiState = UiState.Success(previewHistory()),
            isOnline = false,
            isDarkMode = false,
            onDarkModeChange = {},
            onNewInspectionClick = {},
            onInspectionClick = {},
            onRetryClick = {},
            nowMillis = PREVIEW_NOW,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenLoadingPreview() {
    FieldCheckTheme {
        HistoryScreen(
            uiState = UiState.Loading,
            isOnline = true,
            isDarkMode = false,
            onDarkModeChange = {},
            onNewInspectionClick = {},
            onInspectionClick = {},
            onRetryClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenEmptyPreview() {
    val emptyHistory = InspectionHistory(inProgress = emptyList(), finished = emptyList())
    FieldCheckTheme {
        HistoryScreen(
            uiState = UiState.Success(emptyHistory),
            isOnline = true,
            isDarkMode = false,
            onDarkModeChange = {},
            onNewInspectionClick = {},
            onInspectionClick = {},
            onRetryClick = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoryScreenErrorPreview() {
    FieldCheckTheme {
        HistoryScreen(
            uiState = UiState.Error("No pudimos leer las inspecciones guardadas."),
            isOnline = true,
            isDarkMode = false,
            onDarkModeChange = {},
            onNewInspectionClick = {},
            onInspectionClick = {},
            onRetryClick = {},
        )
    }
}
