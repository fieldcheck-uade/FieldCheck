package ar.edu.uade.fieldcheck.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import ar.edu.uade.fieldcheck.domain.model.GeoPoint
import ar.edu.uade.fieldcheck.domain.repository.LocationProvider
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * [LocationProvider] con el FusedLocationProviderClient de Google Play Services.
 *
 * Pide una sola ubicación por foto (RNF09) y acepta una lectura reciente (de hasta un minuto)
 * para no hacer esperar al usuario: si sacó otra foto hace poco en el mismo lugar, la respuesta
 * es inmediata. Si no hay permiso o falla, devuelve `null` y la foto se guarda sin ubicación.
 */
@Singleton
class FusedLocationProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : LocationProvider {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    override fun hasPermission(): Boolean {
        return isGranted(Manifest.permission.ACCESS_FINE_LOCATION) ||
            isGranted(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    override suspend fun getCurrentLocation(): GeoPoint? {
        if (!hasPermission()) {
            return null
        }
        // Por si Play Services no responde: la foto no puede quedar esperando para siempre.
        return withTimeoutOrNull(TIMEOUT_MILLIS) {
            requestSingleLocation()
        }
    }

    // El permiso se verifica en getCurrentLocation() antes de llegar acá.
    @SuppressLint("MissingPermission")
    private suspend fun requestSingleLocation(): GeoPoint? {
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setMaxUpdateAgeMillis(MAX_AGE_MILLIS)
            .setDurationMillis(TIMEOUT_MILLIS)
            .build()
        val cancellation = CancellationTokenSource()

        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { cancellation.cancel() }
            try {
                client.getCurrentLocation(request, cancellation.token)
                    .addOnSuccessListener { location ->
                        if (continuation.isActive) {
                            val point = location?.let { GeoPoint(it.latitude, it.longitude) }
                            continuation.resume(point)
                        }
                    }
                    .addOnFailureListener {
                        if (continuation.isActive) {
                            continuation.resume(null)
                        }
                    }
            } catch (exception: SecurityException) {
                // El usuario quitó el permiso justo entre la verificación y el pedido.
                continuation.resume(null)
            }
        }
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        /** Tiempo máximo para conseguir la ubicación de una foto. */
        const val TIMEOUT_MILLIS = 8_000L

        /** Una ubicación de hace menos de un minuto sigue sirviendo para la misma recorrida. */
        const val MAX_AGE_MILLIS = 60_000L
    }
}
