package ar.edu.uade.fieldcheck.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.core.model.UiState
import ar.edu.uade.fieldcheck.domain.model.Inspection
import ar.edu.uade.fieldcheck.domain.model.InspectionHistory
import ar.edu.uade.fieldcheck.domain.usecase.DiscardInspectionUseCase
import ar.edu.uade.fieldcheck.domain.usecase.GetInspectionHistoryUseCase
import ar.edu.uade.fieldcheck.domain.usecase.ObserveConnectivityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * ViewModel de la pantalla P1 · Historial.
 *
 * Responsabilidades:
 * 1. Pedir el historial al caso de uso y traducirlo a [UiState] para la UI.
 * 2. Informar si hay conexión, para mostrar el banner "Sin conexión".
 * 3. Descartar una inspección en curso creada por error, con confirmación antes.
 *
 * La navegación (tocar una tarjeta o "Nueva inspección") no pasa por acá: la pantalla
 * avisa por callbacks y `FieldCheckApp` decide a dónde ir. No hay lógica que testear
 * en "ir a otra pantalla", así que no hace falta un evento one-shot.
 *
 * No conoce Room ni Compose: solo habla con casos de uso. Por eso se puede testear
 * con un repositorio falso.
 */
@HiltViewModel
class HistoryViewModel @Inject constructor(
    private val getInspectionHistory: GetInspectionHistoryUseCase,
    private val observeConnectivity: ObserveConnectivityUseCase,
    private val discardInspection: DiscardInspectionUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<UiState<InspectionHistory>>(UiState.Loading)
    val uiState: StateFlow<UiState<InspectionHistory>> = _uiState.asStateFlow()

    /** Arranca en `true` para que el banner no aparezca un instante al abrir la pantalla con red. */
    private val _isOnline = MutableStateFlow(true)
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    /** Inspección para la que está abierto "¿Descartar la inspección?", o `null` si no hay diálogo. */
    private val _inspectionPendingDiscard = MutableStateFlow<Inspection?>(null)
    val inspectionPendingDiscard: StateFlow<Inspection?> = _inspectionPendingDiscard.asStateFlow()

    /** Snackbars de una sola vez: en un Channel para que no se repitan al rotar ni se pierdan. */
    private val _events = Channel<HistoryEvent>(Channel.BUFFERED)
    val events: Flow<HistoryEvent> = _events.receiveAsFlow()

    /** Guardamos el trabajo de lectura para poder cancelarlo si el usuario toca "Reintentar". */
    private var historyJob: Job? = null

    init {
        loadHistory()
        observeNetwork()
    }

    /** Empieza (o vuelve a empezar) a observar el historial guardado en el teléfono. */
    fun loadHistory() {
        historyJob?.cancel()
        _uiState.value = UiState.Loading

        historyJob = viewModelScope.launch {
            getInspectionHistory().collect { resource ->
                handleHistoryResult(resource)
            }
        }
    }

    /** "Descartar inspección" en el menú de una tarjeta en curso: primero se pide confirmación. */
    fun onDiscardClick(inspection: Inspection) {
        if (inspection.isFinished()) {
            return
        }
        _inspectionPendingDiscard.value = inspection
    }

    fun onDismissDiscard() {
        _inspectionPendingDiscard.value = null
    }

    /** Confirmó en el diálogo: se borra. La tarjeta desaparece sola porque la lista sale de Room. */
    fun onConfirmDiscard() {
        val inspection = _inspectionPendingDiscard.value
        _inspectionPendingDiscard.value = null
        if (inspection == null) {
            return
        }

        viewModelScope.launch {
            when (val result = discardInspection(inspection)) {
                is Resource.Success -> {
                    _events.send(HistoryEvent.InspectionDiscarded)
                }

                is Resource.Error -> {
                    _events.send(HistoryEvent.ShowError(result.message))
                }
            }
        }
    }

    private fun handleHistoryResult(resource: Resource<InspectionHistory>) {
        when (resource) {
            is Resource.Success -> {
                _uiState.value = UiState.Success(resource.data)
            }

            is Resource.Error -> {
                _uiState.value = UiState.Error(resource.message)
            }
        }
    }

    private fun observeNetwork() {
        viewModelScope.launch {
            observeConnectivity().collect { online ->
                _isOnline.value = online
            }
        }
    }
}

/** Eventos de una sola vez de P1. */
sealed interface HistoryEvent {

    /** Snackbar "Inspección descartada". */
    data object InspectionDiscarded : HistoryEvent

    /** Algo falló; [message] ya está en lenguaje simple. */
    data class ShowError(val message: String) : HistoryEvent
}
