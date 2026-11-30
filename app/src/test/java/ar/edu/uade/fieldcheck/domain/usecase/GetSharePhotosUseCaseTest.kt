package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.domain.model.ItemResultValue
import ar.edu.uade.fieldcheck.fakes.FakePhotoStorage
import ar.edu.uade.fieldcheck.fakes.createTestDetail
import ar.edu.uade.fieldcheck.fakes.createTestEvidence
import ar.edu.uade.fieldcheck.fakes.createTestItemResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GetSharePhotosUseCaseTest {

    private val storage = FakePhotoStorage()
    private val useCase = GetSharePhotosUseCase(storage)

    @Test
    fun `only the photos of not complies items are attached, in the order of the summary`() = runTest {
        val detail = createTestDetail(
            items = listOf(
                createTestItemResult(
                    position = 2,
                    result = ItemResultValue.NOT_COMPLIES,
                    evidence = listOf(createTestEvidence(clientUuid = "c", filePath = "/files/evidence/c.jpg")),
                ),
                createTestItemResult(
                    position = 0,
                    result = ItemResultValue.COMPLIES,
                    evidence = listOf(createTestEvidence(clientUuid = "x", filePath = "/files/evidence/cumple.jpg")),
                ),
                createTestItemResult(
                    position = 1,
                    result = ItemResultValue.NOT_COMPLIES,
                    evidence = listOf(
                        createTestEvidence(clientUuid = "a", filePath = "/files/evidence/a.jpg"),
                        createTestEvidence(clientUuid = "b", filePath = "/files/evidence/b.jpg"),
                    ),
                ),
            ),
        )

        val uris = useCase(detail)

        val fileNames = uris.map { uri -> uri.substringAfterLast('/') }
        assertEquals(listOf("a.jpg", "b.jpg", "c.jpg"), fileNames)
    }

    @Test
    fun `photos whose file is gone are skipped`() = runTest {
        storage.missingFilePaths.add("/files/evidence/borrada.jpg")
        val detail = createTestDetail(
            items = listOf(
                createTestItemResult(
                    position = 0,
                    result = ItemResultValue.NOT_COMPLIES,
                    evidence = listOf(
                        createTestEvidence(clientUuid = "a", filePath = "/files/evidence/borrada.jpg"),
                        createTestEvidence(clientUuid = "b", filePath = "/files/evidence/marcada.jpg").copy(isFileMissing = true),
                        createTestEvidence(clientUuid = "c", filePath = "/files/evidence/ok.jpg"),
                    ),
                ),
            ),
        )

        val uris = useCase(detail)

        assertEquals(listOf("ok.jpg"), uris.map { uri -> uri.substringAfterLast('/') })
    }

    @Test
    fun `without not complies photos nothing is attached`() = runTest {
        val detail = createTestDetail(items = listOf(createTestItemResult(position = 0, result = ItemResultValue.NOT_COMPLIES, note = "Sin tapa")))

        assertTrue(useCase(detail).isEmpty())
    }
}
