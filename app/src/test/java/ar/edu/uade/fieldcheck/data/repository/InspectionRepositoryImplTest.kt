package ar.edu.uade.fieldcheck.data.repository

import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.domain.model.GeoPoint
import ar.edu.uade.fieldcheck.domain.model.ItemResultValue
import ar.edu.uade.fieldcheck.fakes.FakeDatabase
import ar.edu.uade.fieldcheck.fakes.FakePhotoStorage
import ar.edu.uade.fieldcheck.fakes.givenEvidence
import ar.edu.uade.fieldcheck.fakes.givenInspection
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Escrituras de [InspectionRepositoryImpl] contra una base falsa en memoria.
 *
 * Verifica la regla R6 (una inspección finalizada es de solo lectura) en la capa de Data:
 * no alcanza con que la pantalla deshabilite los botones.
 */
class InspectionRepositoryImplTest {

    private val db = FakeDatabase()
    private val photoStorage = FakePhotoStorage()
    private val repository = InspectionRepositoryImpl(
        inspectionDao = db.inspectionDao,
        templateDao = db.templateDao,
        evidenceDao = db.evidenceDao,
        photoStorage = photoStorage,
    )

    @Test
    fun `saving a note keeps the result that is stored`() = runTest {
        db.givenInspection(results = listOf("NOT_COMPLIES"))

        val result = repository.saveItemNote(itemResultId = 1L, note = "Matafuego vencido", now = 3_000L)

        assertEquals(Resource.Success(Unit), result)
        val item = db.itemById(1L)!!
        assertEquals("NOT_COMPLIES", item.result)
        assertEquals("Matafuego vencido", item.note)
    }

    @Test
    fun `an inspection in progress can be changed`() = runTest {
        db.givenInspection(results = listOf(null))

        val result = repository.saveItemResult(1L, ItemResultValue.COMPLIES, note = null, now = 3_000L)

        assertEquals(Resource.Success(Unit), result)
        assertEquals("COMPLIES", db.itemById(1L)!!.result)
    }

    @Test
    fun `a finished inspection rejects result and note changes`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("COMPLIES"))

        val resultChange = repository.saveItemResult(1L, ItemResultValue.NOT_COMPLIES, note = null, now = 3_000L)
        val noteChange = repository.saveItemNote(1L, note = "Cambio tardío", now = 3_000L)

        assertTrue(resultChange is Resource.Error)
        assertTrue(noteChange is Resource.Error)
        assertEquals("La inspección ya está finalizada y no se puede modificar.", (resultChange as Resource.Error).message)
        val item = db.itemById(1L)!!
        assertEquals("COMPLIES", item.result)
        assertEquals(null, item.note)
    }

    @Test
    fun `a finished inspection rejects adding and deleting photos`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("NOT_COMPLIES"))
        val photo = db.givenEvidence(itemResultId = 1L, filePath = "/files/evidence/a.jpg")

        val added = repository.addEvidence(1L, "/files/evidence/b.jpg", capturedAt = 3_000L, location = null)
        val deleted = repository.deleteEvidence(photo.clientUuid)

        assertTrue(added is Resource.Error)
        assertTrue(deleted is Resource.Error)
        assertEquals(listOf(photo), db.evidence)
        assertTrue(photoStorage.deletedFilePaths.isEmpty())
    }

    @Test
    fun `a photo is saved with the place where it was taken`() = runTest {
        db.givenInspection(results = listOf("NOT_COMPLIES"))

        val result = repository.addEvidence(1L, "/files/evidence/a.jpg", capturedAt = 3_000L, location = GeoPoint(-34.6, -58.4))

        assertEquals(Resource.Success(Unit), result)
        val photo = db.evidence.single()
        assertEquals(-34.6, photo.latitude!!, 0.0)
        assertEquals(-58.4, photo.longitude!!, 0.0)
        assertEquals("PENDING", photo.syncStatus)
    }

    @Test
    fun `a missing item is reported as not found`() = runTest {
        val result = repository.saveItemNote(itemResultId = 99L, note = "Algo", now = 3_000L)

        assertEquals(Resource.Error("No encontramos el ítem."), result)
    }

    @Test
    fun `discarding an inspection in progress removes its items, photos and photo files`() = runTest {
        db.givenInspection(clientUuid = "to-discard", results = listOf("NOT_COMPLIES", null))
        db.givenEvidence(itemResultId = 1L, filePath = "/files/evidence/a.jpg")
        db.givenEvidence(itemResultId = 2L, filePath = "/files/evidence/b.jpg")
        db.givenInspection(clientUuid = "other", results = listOf(null))

        val result = repository.discardInspection("to-discard")

        assertEquals(Resource.Success(Unit), result)
        assertEquals(setOf("other"), db.inspections.keys)
        assertTrue(db.items.all { item -> item.inspectionId == "other" })
        assertTrue(db.evidence.isEmpty())
        assertEquals(listOf("/files/evidence/a.jpg", "/files/evidence/b.jpg"), photoStorage.deletedFilePaths)
    }

    @Test
    fun `a finished inspection cannot be discarded and its photos stay`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("NOT_COMPLIES"))
        db.givenEvidence(itemResultId = 1L, filePath = "/files/evidence/a.jpg")

        val result = repository.discardInspection("inspection-1")

        assertTrue(result is Resource.Error)
        assertEquals(1, db.inspections.size)
        assertEquals(1, db.evidence.size)
        assertTrue(photoStorage.deletedFilePaths.isEmpty())
    }
}
