package ar.edu.uade.fieldcheck.data.repository

import ar.edu.uade.fieldcheck.data.remote.ApiKeyInterceptor
import ar.edu.uade.fieldcheck.data.remote.FieldCheckRemoteDataSource
import ar.edu.uade.fieldcheck.di.NetworkModule
import ar.edu.uade.fieldcheck.domain.model.SyncResult
import ar.edu.uade.fieldcheck.fakes.FakeDatabase
import ar.edu.uade.fieldcheck.fakes.givenEvidence
import ar.edu.uade.fieldcheck.fakes.givenInspection
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.TimeUnit

/**
 * Subida de una inspección con [SyncRepositoryImpl]: base falsa en memoria + servidor HTTP falso.
 *
 * Cubre lo que no se ve desde el caso de uso: el orden de los envíos (datos y después fotos)
 * y qué pasa con cada foto según su estado y si su archivo sigue en el teléfono.
 */
class SyncRepositoryImplTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    private lateinit var server: MockWebServer
    private lateinit var repository: SyncRepositoryImpl
    private val db = FakeDatabase()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()

        val json = NetworkModule.createJson()
        val client = OkHttpClient.Builder()
            .readTimeout(1, TimeUnit.SECONDS)
            .addInterceptor(ApiKeyInterceptor("test-key"))
            .build()
        val api = NetworkModule.createApi(server.url("/").toString(), client, json)
        repository = SyncRepositoryImpl(
            inspectionDao = db.inspectionDao,
            evidenceDao = db.evidenceDao,
            remoteDataSource = FieldCheckRemoteDataSource(api, json),
        )
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun `uploads the inspection and then each pending photo`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("NOT_COMPLIES"))
        val photo = db.givenEvidence(itemResultId = 1L, filePath = existingPhotoPath())
        enqueueSuccess(times = 2)

        val result = repository.uploadInspection("inspection-1")

        assertEquals(SyncResult.Success, result)
        assertEquals("/inspections", server.takeRequest().url.encodedPath)
        assertEquals("/inspections/inspection-1/evidence", server.takeRequest().url.encodedPath)
        assertEquals("SYNCED", db.evidenceById(photo.clientUuid)!!.syncStatus)
    }

    @Test
    fun `a photo whose file is gone does not block the inspection`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("NOT_COMPLIES", "NOT_COMPLIES"))
        val lost = db.givenEvidence(itemResultId = 1L, filePath = "/no/existe/foto.jpg")
        val kept = db.givenEvidence(itemResultId = 2L, filePath = existingPhotoPath())
        enqueueSuccess(times = 2)

        val result = repository.uploadInspection("inspection-1")

        // Antes quedaba en "Error" para siempre: la inspección finalizada no se puede editar
        // para sacar la foto, así que "Reintentar" fallaba siempre igual.
        assertEquals(SyncResult.Success, result)
        assertEquals("MISSING", db.evidenceById(lost.clientUuid)!!.syncStatus)
        assertEquals("SYNCED", db.evidenceById(kept.clientUuid)!!.syncStatus)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun `photos already uploaded or already missing are not sent again`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("NOT_COMPLIES"))
        db.givenEvidence(itemResultId = 1L, filePath = existingPhotoPath(), syncStatus = "SYNCED")
        db.givenEvidence(itemResultId = 1L, filePath = "/no/existe/foto.jpg", syncStatus = "MISSING")
        enqueueSuccess(times = 1)

        val result = repository.uploadInspection("inspection-1")

        assertEquals(SyncResult.Success, result)
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `a photo that fails with a server error stops the upload to retry later`() = runTest {
        db.givenInspection(status = "FINISHED", results = listOf("NOT_COMPLIES"))
        val photo = db.givenEvidence(itemResultId = 1L, filePath = existingPhotoPath())
        enqueueSuccess(times = 1)
        server.enqueue(MockResponse.Builder().code(503).build())

        val result = repository.uploadInspection("inspection-1")

        assertTrue(result is SyncResult.TransientError)
        assertEquals("PENDING", db.evidenceById(photo.clientUuid)!!.syncStatus)
    }

    private fun existingPhotoPath(): String {
        val file = temporaryFolder.newFile()
        file.writeBytes(byteArrayOf(1, 2, 3))
        return file.absolutePath
    }

    private fun enqueueSuccess(times: Int) {
        repeat(times) {
            server.enqueue(MockResponse.Builder().code(201).body("{}").build())
        }
    }
}
