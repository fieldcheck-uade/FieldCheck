package ar.edu.uade.fieldcheck.presentation.detail

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ar.edu.uade.fieldcheck.R

/**
 * Contenedor de la pantalla P5 · Detalle de inspección (patrón container / presentational).
 *
 * Se conecta con el [DetailViewModel]: lee el estado y le pasa todo a [DetailScreen],
 * que solo dibuja. Además escucha los eventos de una sola vez ([DetailEvent]):
 * abrir la hoja de compartir necesita un `Context`, y eso no puede vivir en el ViewModel.
 *
 * Mantiene la firma que usa `FieldCheckApp` para no tocar la navegación.
 */
@Composable
fun DetailRoute(
    onBackClick: () -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    // Se lanza una sola vez por ViewModel: cada evento se consume apenas llega.
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is DetailEvent.ShareSummary -> {
                    openShareSheet(context = context, summary = event.text, photoUris = event.photoUris)
                }

                is DetailEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    DetailScreen(
        uiState = uiState,
        isOnline = isOnline,
        snackbarHostState = snackbarHostState,
        onBackClick = onBackClick,
        onRetryLoadClick = viewModel::loadDetail,
        onRetrySyncClick = viewModel::onRetrySyncClick,
        onShareClick = viewModel::onShareClick,
    )
}

/**
 * Abre la hoja de compartir de Android con el resumen (regla R7) y, si hay, las fotos de los
 * ítems "No cumple".
 *
 * Usamos `createChooser` para que el usuario elija la app cada vez (WhatsApp, mail...)
 * en lugar de que quede una app fija por defecto. Funciona sin conexión.
 *
 * Las fotos van por el FileProvider con permiso de lectura temporal: la app que las recibe
 * puede leer solo esas fotos y solo mientras las usa. El `ClipData` hace falta para que ese
 * permiso pase a través de la hoja de compartir.
 */
private fun openShareSheet(context: Context, summary: String, photoUris: List<String>) {
    val sendIntent: Intent
    if (photoUris.isEmpty()) {
        sendIntent = Intent(Intent.ACTION_SEND)
        sendIntent.type = "text/plain"
    } else {
        val uris = ArrayList(photoUris.map { uri -> uri.toUri() })
        sendIntent = Intent(Intent.ACTION_SEND_MULTIPLE)
        sendIntent.type = "image/jpeg"
        sendIntent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        sendIntent.clipData = buildClipData(context, uris)
        sendIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    sendIntent.putExtra(Intent.EXTRA_TEXT, summary)

    val chooserTitle = context.getString(R.string.detail_share_chooser_title)
    val chooserIntent = Intent.createChooser(sendIntent, chooserTitle)
    context.startActivity(chooserIntent)
}

private fun buildClipData(context: Context, uris: List<Uri>): ClipData {
    val clipData = ClipData.newUri(context.contentResolver, null, uris[0])
    for (index in 1 until uris.size) {
        clipData.addItem(ClipData.Item(uris[index]))
    }
    return clipData
}
