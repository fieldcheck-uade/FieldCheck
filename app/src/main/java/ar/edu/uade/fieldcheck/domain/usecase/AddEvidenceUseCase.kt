package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.domain.repository.InspectionRepository
import ar.edu.uade.fieldcheck.domain.repository.LocationProvider
import ar.edu.uade.fieldcheck.domain.repository.PhotoStorage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Clock
import javax.inject.Inject

/**
 * Caso de uso: guardar una foto ya tomada como evidencia de un ítem.
 *
 * Reglas:
 * - La foto tiene que tener un archivo: sin ruta no hay nada que guardar.
 * - Antes de guardarla se reduce (RNF07): una foto de la cámara puede pesar varios MB y
 *   tardaría mucho en subir con señal débil. Si no se puede reducir, no se guarda.
 * - La fecha de captura es el momento en que la cámara devolvió la foto.
 * - Se guarda dónde se sacó (geoetiquetado). Es opcional: sin permiso o sin señal de GPS,
 *   la foto se guarda igual, sin coordenadas. Se lee una sola vez por foto (RNF09).
 */
class AddEvidenceUseCase @Inject constructor(
    private val repository: InspectionRepository,
    private val photoStorage: PhotoStorage,
    private val locationProvider: LocationProvider,
    private val clock: Clock,
) {

    suspend operator fun invoke(itemResultId: Long, filePath: String): Resource<Unit> {
        if (filePath.isBlank()) {
            return Resource.Error("No se pudo guardar la foto. Intentá de nuevo.")
        }

        val capturedAt = clock.millis()

        return coroutineScope {
            // La ubicación se pide mientras se reduce la foto: así no se suman las dos esperas.
            val location = async { locationProvider.getCurrentLocation() }

            val compressResult = photoStorage.compressPhoto(filePath)
            if (compressResult is Resource.Error) {
                location.cancel()
                return@coroutineScope compressResult
            }

            repository.addEvidence(
                itemResultId = itemResultId,
                filePath = filePath,
                capturedAt = capturedAt,
                location = location.await(),
            )
        }
    }
}
