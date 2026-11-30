package ar.edu.uade.fieldcheck.fakes

import ar.edu.uade.fieldcheck.data.local.dao.EvidenceDao
import ar.edu.uade.fieldcheck.data.local.dao.InspectionDao
import ar.edu.uade.fieldcheck.data.local.dao.TemplateDao
import ar.edu.uade.fieldcheck.data.local.entity.EvidenceEntity
import ar.edu.uade.fieldcheck.data.local.entity.InspectionEntity
import ar.edu.uade.fieldcheck.data.local.entity.InspectionWithItems
import ar.edu.uade.fieldcheck.data.local.entity.InspectionWithProgress
import ar.edu.uade.fieldcheck.data.local.entity.ItemResultEntity
import ar.edu.uade.fieldcheck.data.local.entity.ItemResultWithEvidence
import ar.edu.uade.fieldcheck.data.local.entity.TemplateEntity
import ar.edu.uade.fieldcheck.data.local.entity.TemplateItemEntity
import ar.edu.uade.fieldcheck.data.local.entity.TemplateWithItemCount
import kotlinx.coroutines.flow.Flow

/**
 * Base de datos falsa en memoria para probar los repositorios de Data sin emulador.
 *
 * Los DAOs de Room son interfaces, así que se pueden reemplazar igual que los repositorios.
 * Imitan lo que hacen las consultas SQL que usan los repositorios; las que ningún test usa
 * fallan con un mensaje claro en lugar de devolver algo inventado.
 */
class FakeDatabase {

    val inspections = mutableMapOf<String, InspectionEntity>()
    val items = mutableListOf<ItemResultEntity>()
    val evidence = mutableListOf<EvidenceEntity>()

    val inspectionDao: InspectionDao = FakeInspectionDao(this)
    val evidenceDao: EvidenceDao = FakeEvidenceDao(this)
    val templateDao: TemplateDao = FakeTemplateDao()

    fun itemById(itemResultId: Long): ItemResultEntity? {
        return items.firstOrNull { item -> item.id == itemResultId }
    }

    fun evidenceById(evidenceId: String): EvidenceEntity? {
        return evidence.firstOrNull { photo -> photo.clientUuid == evidenceId }
    }

    fun readInspectionWithItems(inspectionId: String): InspectionWithItems? {
        val inspection = inspections[inspectionId] ?: return null
        val itemsWithEvidence = items
            .filter { item -> item.inspectionId == inspectionId }
            .map { item ->
                ItemResultWithEvidence(
                    itemResult = item,
                    evidence = evidence.filter { photo -> photo.itemResultId == item.id },
                )
            }
        return InspectionWithItems(inspection = inspection, items = itemsWithEvidence)
    }
}

/** Guarda una inspección con sus ítems en la base falsa (los ids de ítem son 1, 2, 3...). */
fun FakeDatabase.givenInspection(
    clientUuid: String = "inspection-1",
    status: String = "IN_PROGRESS",
    syncStatus: String = "PENDING",
    results: List<String?> = listOf("COMPLIES"),
): InspectionEntity {
    val inspection = InspectionEntity(
        clientUuid = clientUuid,
        templateId = "template-1",
        templateName = "Seguridad e higiene",
        templateVersion = 2,
        siteName = "Planta Norte",
        status = status,
        startedAt = 1_000L,
        finishedAt = if (status == "FINISHED") 2_000L else null,
        syncStatus = syncStatus,
        lastSyncError = null,
        updatedAt = 2_000L,
    )
    inspections[clientUuid] = inspection
    for ((position, result) in results.withIndex()) {
        items.add(
            ItemResultEntity(
                id = items.size + 1L,
                inspectionId = clientUuid,
                itemText = "Ítem ${position + 1}",
                position = position,
                result = result,
                note = null,
                updatedAt = 1_000L,
            ),
        )
    }
    return inspection
}

/** Agrega una foto a un ítem de la base falsa. */
fun FakeDatabase.givenEvidence(
    itemResultId: Long,
    filePath: String,
    clientUuid: String = "evidence-${evidence.size + 1}",
    syncStatus: String = "PENDING",
): EvidenceEntity {
    val photo = EvidenceEntity(
        clientUuid = clientUuid,
        itemResultId = itemResultId,
        filePath = filePath,
        capturedAt = 1_500L,
        latitude = null,
        longitude = null,
        syncStatus = syncStatus,
    )
    evidence.add(photo)
    return photo
}

private class FakeInspectionDao(private val db: FakeDatabase) : InspectionDao {

    override fun observeAllWithProgress(): Flow<List<InspectionWithProgress>> = notUsed()

    override fun observeInspectionWithItems(inspectionId: String): Flow<InspectionWithItems?> = notUsed()

    override suspend fun insertInspection(inspection: InspectionEntity) {
        db.inspections[inspection.clientUuid] = inspection
    }

    override suspend fun insertItemResults(itemResults: List<ItemResultEntity>) {
        db.items.addAll(itemResults)
    }

    override suspend fun updateItemResult(itemResultId: Long, result: String?, note: String?, updatedAt: Long): Int {
        val item = db.itemById(itemResultId) ?: return 0
        db.items[db.items.indexOf(item)] = item.copy(result = result, note = note, updatedAt = updatedAt)
        return 1
    }

    override suspend fun updateItemNote(itemResultId: Long, note: String?, updatedAt: Long): Int {
        val item = db.itemById(itemResultId) ?: return 0
        db.items[db.items.indexOf(item)] = item.copy(note = note, updatedAt = updatedAt)
        return 1
    }

    override suspend fun getInspectionStatusOfItem(itemResultId: Long): String? {
        val item = db.itemById(itemResultId) ?: return null
        return db.inspections[item.inspectionId]?.status
    }

    override suspend fun getEvidenceFilePaths(inspectionId: String): List<String> {
        val itemIds = db.items.filter { item -> item.inspectionId == inspectionId }.map { item -> item.id }
        return db.evidence.filter { photo -> photo.itemResultId in itemIds }.map { photo -> photo.filePath }
    }

    override suspend fun deleteInProgressInspection(inspectionId: String): Int {
        val inspection = db.inspections[inspectionId]
        if (inspection == null || inspection.status != "IN_PROGRESS") {
            return 0
        }
        // Imita el ON DELETE CASCADE de Room: con la inspección se van sus ítems y sus fotos.
        val itemIds = db.items.filter { item -> item.inspectionId == inspectionId }.map { item -> item.id }
        db.evidence.removeAll { photo -> photo.itemResultId in itemIds }
        db.items.removeAll { item -> item.inspectionId == inspectionId }
        db.inspections.remove(inspectionId)
        return 1
    }

    override suspend fun finishInspection(inspectionId: String, finishedAt: Long): Int = notUsed()

    override suspend fun markForSyncRetry(inspectionId: String): Int = notUsed()

    override suspend fun getPendingFinishedIds(): List<String> {
        return db.inspections.values
            .filter { inspection -> inspection.status == "FINISHED" && inspection.syncStatus == "PENDING" }
            .map { inspection -> inspection.clientUuid }
    }

    override suspend fun getInspectionWithItems(inspectionId: String): InspectionWithItems? {
        return db.readInspectionWithItems(inspectionId)
    }

    override suspend fun markSynced(inspectionId: String): Int {
        val inspection = db.inspections[inspectionId] ?: return 0
        db.inspections[inspectionId] = inspection.copy(syncStatus = "SYNCED", lastSyncError = null)
        return 1
    }

    override suspend fun markFailed(inspectionId: String, message: String): Int {
        val inspection = db.inspections[inspectionId] ?: return 0
        db.inspections[inspectionId] = inspection.copy(syncStatus = "FAILED", lastSyncError = message)
        return 1
    }
}

private class FakeEvidenceDao(private val db: FakeDatabase) : EvidenceDao {

    override suspend fun insertEvidence(evidence: EvidenceEntity) {
        db.evidence.add(evidence)
    }

    override suspend fun getEvidence(evidenceId: String): EvidenceEntity? {
        return db.evidenceById(evidenceId)
    }

    override suspend fun deleteEvidence(evidenceId: String): Int {
        val removed = db.evidence.removeAll { photo -> photo.clientUuid == evidenceId }
        return if (removed) 1 else 0
    }

    override suspend fun markSynced(evidenceId: String): Int {
        return changeSyncStatus(evidenceId, "SYNCED")
    }

    override suspend fun markMissing(evidenceId: String): Int {
        return changeSyncStatus(evidenceId, "MISSING")
    }

    private fun changeSyncStatus(evidenceId: String, syncStatus: String): Int {
        val photo = db.evidenceById(evidenceId) ?: return 0
        db.evidence[db.evidence.indexOf(photo)] = photo.copy(syncStatus = syncStatus)
        return 1
    }
}

private class FakeTemplateDao : TemplateDao {

    override fun observeTemplatesWithItemCount(): Flow<List<TemplateWithItemCount>> = notUsed()

    override suspend fun getTemplateWithItemCount(templateId: String): TemplateWithItemCount? = notUsed()

    override suspend fun getItemsForTemplate(templateId: String): List<TemplateItemEntity> = notUsed()

    override suspend fun countTemplates(): Int = notUsed()

    override suspend fun insertTemplate(template: TemplateEntity) = notUsed()

    override suspend fun insertTemplateItems(items: List<TemplateItemEntity>) = notUsed()

    override suspend fun insertTemplates(templates: List<TemplateEntity>) = notUsed()

    override suspend fun deleteAllTemplates() = notUsed()
}

private fun notUsed(): Nothing {
    throw UnsupportedOperationException("Ningún test usa esta consulta de la base falsa")
}
