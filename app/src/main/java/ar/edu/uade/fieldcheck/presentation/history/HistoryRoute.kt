package ar.edu.uade.fieldcheck.presentation.history

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.uade.fieldcheck.R
import ar.edu.uade.fieldcheck.domain.model.Inspection

/**
 * Contenedor de la pantalla P1 (patrón container / presentational).
 *
 * Se conecta con el [HistoryViewModel]: lee el estado y le pasa todo a [HistoryScreen],
 * que solo dibuja. Las acciones de navegación suben a `FieldCheckApp` por callbacks.
 *
 * @param onInspectionClick recibe la inspección tocada; `FieldCheckApp` decide si abre
 *   la ejecución (en curso) o el detalle (finalizada).
 */
@Composable
fun HistoryRoute(
    isDarkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    onNewInspectionClick: () -> Unit,
    onInspectionClick: (Inspection) -> Unit,
    viewModel: HistoryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val inspectionPendingDiscard by viewModel.inspectionPendingDiscard.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val discardedMessage = stringResource(R.string.history_discard_done)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is HistoryEvent.InspectionDiscarded -> {
                    snackbarHostState.showSnackbar(discardedMessage)
                }

                is HistoryEvent.ShowError -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    HistoryScreen(
        uiState = uiState,
        isOnline = isOnline,
        isDarkMode = isDarkMode,
        onDarkModeChange = onDarkModeChange,
        onNewInspectionClick = onNewInspectionClick,
        onInspectionClick = onInspectionClick,
        onRetryClick = viewModel::loadHistory,
        discardActions = DiscardActions(
            inspectionPendingDiscard = inspectionPendingDiscard,
            onDiscardClick = viewModel::onDiscardClick,
            onConfirm = viewModel::onConfirmDiscard,
            onDismiss = viewModel::onDismissDiscard,
        ),
        snackbarHostState = snackbarHostState,
    )
}
