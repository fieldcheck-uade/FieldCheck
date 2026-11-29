package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.fakes.FakeInspectionRepository
import ar.edu.uade.fieldcheck.fakes.SavedNote
import ar.edu.uade.fieldcheck.fakes.createTestClock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveItemNoteUseCaseTest {

    private val repository = FakeInspectionRepository()
    private val useCase = SaveItemNoteUseCase(repository, createTestClock(7_000L))

    @Test
    fun `saves only the note with the current time`() = runTest {
        val result = useCase(itemResultId = 3L, note = "Falta señalización")

        assertEquals(Resource.Success(Unit), result)
        assertEquals(listOf(SavedNote(3L, "Falta señalización", 7_000L)), repository.savedNotes)
        assertTrue(repository.savedItemResults.isEmpty())
    }

    @Test
    fun `a blank note is saved as null`() = runTest {
        useCase(itemResultId = 3L, note = "  \n ")

        assertEquals(null, repository.savedNotes.single().note)
    }
}
