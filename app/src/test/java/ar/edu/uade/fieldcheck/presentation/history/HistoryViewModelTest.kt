package ar.edu.uade.fieldcheck.presentation.history

import app.cash.turbine.test
import ar.edu.uade.fieldcheck.core.model.Resource
import ar.edu.uade.fieldcheck.core.model.UiState
import ar.edu.uade.fieldcheck.domain.model.InspectionHistory
import ar.edu.uade.fieldcheck.domain.model.InspectionStatus
import ar.edu.uade.fieldcheck.domain.usecase.DiscardInspectionUseCase
import ar.edu.uade.fieldcheck.domain.usecase.GetInspectionHistoryUseCase
import ar.edu.uade.fieldcheck.domain.usecase.ObserveConnectivityUseCase
import ar.edu.uade.fieldcheck.fakes.FakeInspectionRepository
import ar.edu.uade.fieldcheck.fakes.FakeNetworkMonitor
import ar.edu.uade.fieldcheck.fakes.createTestInspection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModelTest {

    /**
     * `viewModelScope` usa el hilo principal de Android, que no existe en un test de JVM.
     * Lo reemplazamos por un dispatcher de test antes de cada prueba.
     */
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `shows the history when the repository has inspections`() = runTest {
        val inspection = createTestInspection("abc", status = InspectionStatus.IN_PROGRESS)
        val repository = FakeInspectionRepository(Resource.Success(listOf(inspection)))

        val viewModel = createViewModel(repository)

        val expected = UiState.Success(InspectionHistory(inProgress = listOf(inspection), finished = emptyList()))
        assertEquals(expected, viewModel.uiState.value)
    }

    @Test
    fun `shows the error message when the repository fails`() = runTest {
        val repository = FakeInspectionRepository(Resource.Error("No pudimos leer las inspecciones guardadas."))

        val viewModel = createViewModel(repository)

        assertEquals(UiState.Error("No pudimos leer las inspecciones guardadas."), viewModel.uiState.value)
    }

    @Test
    fun `updates the screen by itself when the saved data changes`() = runTest {
        val repository = FakeInspectionRepository(Resource.Success(emptyList()))
        val viewModel = createViewModel(repository)

        val newInspection = createTestInspection("new")
        repository.emit(Resource.Success(listOf(newInspection)))

        val expected = UiState.Success(InspectionHistory(inProgress = listOf(newInspection), finished = emptyList()))
        assertEquals(expected, viewModel.uiState.value)
    }

    @Test
    fun `retry reads the history again after an error`() = runTest {
        val repository = FakeInspectionRepository(Resource.Error("Falla"))
        val viewModel = createViewModel(repository)

        repository.emit(Resource.Success(emptyList()))
        viewModel.loadHistory()

        val expected = UiState.Success(InspectionHistory(inProgress = emptyList(), finished = emptyList()))
        assertEquals(expected, viewModel.uiState.value)
    }

    @Test
    fun `starts online so the banner does not flash`() = runTest {
        val viewModel = createViewModel(FakeInspectionRepository())

        assertTrue(viewModel.isOnline.value)
    }

    @Test
    fun `reports offline and back online when the connection changes`() = runTest {
        val networkMonitor = FakeNetworkMonitor(initiallyOnline = true)
        val viewModel = createViewModel(FakeInspectionRepository(), networkMonitor)

        networkMonitor.setOnline(false)
        assertFalse(viewModel.isOnline.value)

        networkMonitor.setOnline(true)
        assertTrue(viewModel.isOnline.value)
    }

    // --- Descartar una inspección en curso ---

    @Test
    fun `discarding asks for confirmation and removes the inspection after confirming`() = runTest {
        val inProgress = createTestInspection("in-progress", status = InspectionStatus.IN_PROGRESS)
        val repository = FakeInspectionRepository(Resource.Success(listOf(inProgress)))
        val viewModel = createViewModel(repository)

        viewModel.onDiscardClick(inProgress)
        assertEquals(inProgress, viewModel.inspectionPendingDiscard.value)
        assertTrue(repository.discardedInspectionIds.isEmpty())

        viewModel.events.test {
            viewModel.onConfirmDiscard()
            assertEquals(HistoryEvent.InspectionDiscarded, awaitItem())
        }
        assertNull(viewModel.inspectionPendingDiscard.value)
        assertEquals(listOf("in-progress"), repository.discardedInspectionIds)
        val state = viewModel.uiState.value as UiState.Success
        assertTrue(state.data.isEmpty())
    }

    @Test
    fun `cancelling the dialog keeps the inspection`() = runTest {
        val inProgress = createTestInspection("in-progress", status = InspectionStatus.IN_PROGRESS)
        val repository = FakeInspectionRepository(Resource.Success(listOf(inProgress)))
        val viewModel = createViewModel(repository)

        viewModel.onDiscardClick(inProgress)
        viewModel.onDismissDiscard()
        viewModel.onConfirmDiscard()

        assertNull(viewModel.inspectionPendingDiscard.value)
        assertTrue(repository.discardedInspectionIds.isEmpty())
    }

    @Test
    fun `a finished inspection does not open the discard dialog`() = runTest {
        val finished = createTestInspection("finished", status = InspectionStatus.FINISHED, finishedAt = 2_000L)
        val viewModel = createViewModel(FakeInspectionRepository(Resource.Success(listOf(finished))))

        viewModel.onDiscardClick(finished)

        assertNull(viewModel.inspectionPendingDiscard.value)
    }

    @Test
    fun `a failed discard is reported to the user`() = runTest {
        val inProgress = createTestInspection("in-progress", status = InspectionStatus.IN_PROGRESS)
        val repository = FakeInspectionRepository(Resource.Success(listOf(inProgress)))
        repository.writeResult = Resource.Error("No pudimos descartar la inspección. Intentá de nuevo.")
        val viewModel = createViewModel(repository)

        viewModel.onDiscardClick(inProgress)
        viewModel.events.test {
            viewModel.onConfirmDiscard()
            assertEquals(HistoryEvent.ShowError("No pudimos descartar la inspección. Intentá de nuevo."), awaitItem())
        }
    }

    private fun createViewModel(
        repository: FakeInspectionRepository,
        networkMonitor: FakeNetworkMonitor = FakeNetworkMonitor(),
    ): HistoryViewModel {
        val getInspectionHistory = GetInspectionHistoryUseCase(repository)
        val observeConnectivity = ObserveConnectivityUseCase(networkMonitor)
        return HistoryViewModel(getInspectionHistory, observeConnectivity, DiscardInspectionUseCase(repository))
    }
}
