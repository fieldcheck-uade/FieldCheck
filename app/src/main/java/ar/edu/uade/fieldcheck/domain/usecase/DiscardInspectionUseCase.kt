package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.domain.model.Inspection
import ar.edu.uade.fieldcheck.domain.repository.InspectionRepository
import javax.inject.Inject

/**
 * Caso de uso: descartar una inspección "En curso" creada por error (desde P1).
 *
 * Reglas:
 * - Solo se descartan inspecciones en curso. Una finalizada es de solo lectura (R6) y puede
 *   estar ya en el servidor: borrarla del teléfono dejaría las dos copias distintas.
 * - Se borra todo lo del teléfono: ítems, notas y fotos (también sus archivos). No se puede deshacer;
 *   por eso la pantalla pide confirmación antes.
 */
class DiscardInspectionUseCase @Inject constructor(
    private val repository: InspectionRepository,
) {

    suspend operator fun invoke(inspection: Inspection): Resource<Unit> {
        if (inspection.isFinished()) {
            return Resource.Error(FINISHED_MESSAGE)
        }
        return repository.discardInspection(inspection.clientUuid)
    }

    companion object {
        const val FINISHED_MESSAGE = "Una inspección finalizada no se puede descartar."
    }
}
