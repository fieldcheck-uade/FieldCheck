package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.domain.model.InspectionDetail
import ar.edu.uade.fieldcheck.domain.model.ItemResultValue
import ar.edu.uade.fieldcheck.domain.repository.PhotoStorage
import javax.inject.Inject

/**
 * Caso de uso: elegir las fotos que se adjuntan al compartir el resumen (RF04).
 *
 * Reglas:
 * - Se adjuntan las fotos de los ítems "No cumple": son las que el resumen menciona con
 *   "(ver foto)" y las que el supervisor necesita ver. Las de otros ítems no aportan al aviso.
 * - Van en el orden del resumen: por ítem y, dentro de cada ítem, en el orden en que se sacaron.
 * - Una foto cuyo archivo ya no está se saltea: el texto se comparte igual.
 *
 * @return direcciones `content://` listas para compartir; vacía si no hay fotos para adjuntar.
 */
class GetSharePhotosUseCase @Inject constructor(
    private val photoStorage: PhotoStorage,
) {

    suspend operator fun invoke(detail: InspectionDetail): List<String> {
        val uris = mutableListOf<String>()
        val notCompliesItems = detail.items
            .filter { item -> item.result == ItemResultValue.NOT_COMPLIES }
            .sortedBy { item -> item.position }

        for (item in notCompliesItems) {
            for (photo in item.evidence) {
                if (photo.isFileMissing) {
                    continue
                }
                val uri = photoStorage.shareableUri(photo.filePath)
                if (uri != null) {
                    uris.add(uri)
                }
            }
        }
        return uris
    }
}
