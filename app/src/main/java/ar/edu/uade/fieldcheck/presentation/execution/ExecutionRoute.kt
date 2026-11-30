package ar.edu.uade.fieldcheck.presentation.execution

import android.Manifest
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.uade.fieldcheck.R
import kotlinx.coroutines.launch

/**
 * Contenedor de la pantalla P3 · Ejecución de la inspección (patrón container / presentational).
 *
 * Se conecta con el [ExecutionViewModel] y resuelve lo que necesita Android:
 * pedir el permiso de ubicación, abrir la cámara del sistema, mostrar Snackbars y navegar. [ExecutionScreen] solo dibuja.
 *
 * @param onBackClick vuelve a P1. No hace falta confirmar: todo ya quedó guardado.
 * @param onGoToReview abre P4 · Revisión y finalización.
 */
@Composable
fun ExecutionRoute(
    onBackClick: () -> Unit,
    onGoToReview: (inspectionId: String) -> Unit,
    viewModel: ExecutionViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // La cámara del sistema escribe la foto en el archivo que preparó el ViewModel.
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { photoTaken ->
        viewModel.onPhotoResult(success = photoTaken)
    }

    // Pedido de ubicación (fina o aproximada, el usuario elige): con cualquiera de las dos alcanza.
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { isGranted -> isGranted }
        viewModel.onLocationPermissionResult(granted = granted)
    }

    // Si la app pasa a segundo plano (o se sale de la pantalla), la nota pendiente se guarda ya.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.onLeaveScreen()
    }

    ExecutionEventsEffect(
        viewModel = viewModel,
        snackbarHostState = snackbarHostState,
        cameraLauncher = cameraLauncher,
        locationPermissionLauncher = locationPermissionLauncher,
        onGoToReview = onGoToReview,
    )

    val actions = ExecutionActions(
        onBackClick = {
            viewModel.onLeaveScreen()
            onBackClick()
        },
        onSeeAllClick = viewModel::onReviewClick,
        onRetryClick = viewModel::loadInspection,
        onResultClick = viewModel::onResultClick,
        onNoteChange = viewModel::onNoteChange,
        onAddPhotoClick = viewModel::onAddPhotoClick,
        onPhotoLongClick = viewModel::onEvidenceLongClick,
        onConfirmDeletePhoto = viewModel::onConfirmDeleteEvidence,
        onDismissDeletePhoto = viewModel::onDismissDeleteEvidence,
        onPreviousClick = viewModel::onPreviousClick,
        onNextClick = viewModel::onNextClick,
    )

    ExecutionScreen(
        uiState = uiState,
        isOnline = isOnline,
        actions = actions,
        snackbarHostState = snackbarHostState,
    )
}

/** Escucha los eventos de una sola vez del ViewModel y los resuelve con APIs de Android. */
@Composable
private fun ExecutionEventsEffect(
    viewModel: ExecutionViewModel,
    snackbarHostState: SnackbarHostState,
    cameraLauncher: ActivityResultLauncher<Uri>,
    locationPermissionLauncher: ActivityResultLauncher<Array<String>>,
    onGoToReview: (inspectionId: String) -> Unit,
) {
    val photoSavedWithoutLocationMessage = stringResource(R.string.execution_photo_saved_without_location)
    val photoSavedMessage = stringResource(R.string.execution_photo_saved)
    val noCameraMessage = stringResource(R.string.execution_no_camera)
    val resultClearedMessage = stringResource(R.string.execution_result_cleared)
    val undoLabel = stringResource(R.string.execution_undo)

    // Los Snackbars se muestran en su propia corrutina: `showSnackbar` espera a que se cierre,
    // y no queremos que eso demore otros eventos (por ejemplo, ir a P4).
    val snackbarScope = rememberCoroutineScope()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is ExecutionEvent.NavigateToReview -> {
                    onGoToReview(event.inspectionId)
                }

                is ExecutionEvent.OpenCamera -> {
                    openCamera(
                        cameraLauncher = cameraLauncher,
                        contentUri = event.contentUri,
                        onCameraUnavailable = viewModel::onCameraUnavailable,
                    )
                }

                is ExecutionEvent.RequestLocationPermission -> {
                    locationPermissionLauncher.launch(LOCATION_PERMISSIONS)
                }

                is ExecutionEvent.PhotoSavedWithoutLocation -> {
                    snackbarScope.launch {
                        // Duración larga: es un texto más largo que "Foto guardada".
                        snackbarHostState.showSnackbar(
                            message = photoSavedWithoutLocationMessage,
                            duration = SnackbarDuration.Long,
                        )
                    }
                }

                is ExecutionEvent.PhotoSaved -> {
                    snackbarScope.launch {
                        snackbarHostState.showSnackbar(photoSavedMessage)
                    }
                }

                is ExecutionEvent.CameraUnavailable -> {
                    snackbarScope.launch {
                        snackbarHostState.showSnackbar(noCameraMessage)
                    }
                }

                is ExecutionEvent.ShowError -> {
                    snackbarScope.launch {
                        snackbarHostState.showSnackbar(event.message)
                    }
                }

                is ExecutionEvent.ResultCleared -> {
                    snackbarScope.launch {
                        // Duración larga: con guantes, el usuario necesita tiempo para llegar a "Deshacer".
                        val snackbarResult = snackbarHostState.showSnackbar(
                            message = resultClearedMessage,
                            actionLabel = undoLabel,
                            duration = SnackbarDuration.Long,
                        )
                        if (snackbarResult == SnackbarResult.ActionPerformed) {
                            viewModel.onUndoClearResult(
                                itemResultId = event.itemResultId,
                                previousResult = event.previousResult,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Fina (GPS) y aproximada: desde Android 12 el usuario puede elegir dar solo la aproximada. */
private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

/**
 * Abre la cámara del sistema. Si el teléfono no tiene app de cámara, Android lanza
 * [ActivityNotFoundException]: se atrapa para avisar en vez de cerrar la app.
 */
private fun openCamera(
    cameraLauncher: ActivityResultLauncher<Uri>,
    contentUri: String,
    onCameraUnavailable: () -> Unit,
) {
    val uri = contentUri.toUri()
    try {
        cameraLauncher.launch(uri)
    } catch (exception: ActivityNotFoundException) {
        onCameraUnavailable()
    }
}
