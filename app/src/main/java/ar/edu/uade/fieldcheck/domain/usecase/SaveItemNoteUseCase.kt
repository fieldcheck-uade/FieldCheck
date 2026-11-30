package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.domain.model.ItemResult
import ar.edu.uade.fieldcheck.domain.repository.InspectionRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Caso de uso: guardar la nota de un ítem mientras el inspector escribe (regla R3).
 *
 * Reglas:
 * - Solo cambia la nota: el resultado queda como esté guardado. Si guardara también el
 *   resultado, podría pisar uno que el usuario eligió un instante antes con un valor viejo.
 * - Una nota en blanco se guarda como `null` (ver [ItemResult.normalizeNote]).
 */
class SaveItemNoteUseCase @Inject constructor(
    private val repository: InspectionRepository,
    private val clock: Clock,
) {

    suspend operator fun invoke(itemResultId: Long, note: String?): Resource<Unit> {
        return repository.saveItemNote(
            itemResultId = itemResultId,
            note = ItemResult.normalizeNote(note),
            now = clock.millis(),
        )
    }
}
