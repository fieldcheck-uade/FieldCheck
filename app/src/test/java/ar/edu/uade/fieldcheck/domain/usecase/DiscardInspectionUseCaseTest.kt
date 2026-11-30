package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.domain.model.InspectionStatus
import ar.edu.uade.fieldcheck.fakes.FakeInspectionRepository
import ar.edu.uade.fieldcheck.fakes.createTestInspection
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscardInspectionUseCaseTest {

    private val repository = FakeInspectionRepository()
    private val useCase = DiscardInspectionUseCase(repository)

    @Test
    fun `an inspection in progress is discarded`() = runTest {
        val result = useCase(createTestInspection("in-progress", status = InspectionStatus.IN_PROGRESS))

        assertEquals(Resource.Success(Unit), result)
        assertEquals(listOf("in-progress"), repository.discardedInspectionIds)
    }

    @Test
    fun `a finished inspection is never discarded`() = runTest {
        val finished = createTestInspection("finished", status = InspectionStatus.FINISHED, finishedAt = 2_000L)

        val result = useCase(finished)

        assertEquals(Resource.Error(DiscardInspectionUseCase.FINISHED_MESSAGE), result)
        assertTrue(repository.discardedInspectionIds.isEmpty())
    }
}
