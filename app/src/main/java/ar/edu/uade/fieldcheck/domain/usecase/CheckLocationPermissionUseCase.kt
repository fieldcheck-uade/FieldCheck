package ar.edu.uade.fieldcheck.domain.usecase

import ar.edu.uade.fieldcheck.domain.repository.LocationProvider
import javax.inject.Inject

/**
 * Caso de uso: saber si ya hay permiso de ubicación para geoetiquetar las fotos.
 *
 * Lo usa P3 antes de abrir la cámara: si no hay permiso, lo pide una vez. La regla de cuándo
 * pedirlo queda en el ViewModel; el pedido en sí lo hace la pantalla, porque necesita Android.
 */
class CheckLocationPermissionUseCase @Inject constructor(
    private val locationProvider: LocationProvider,
) {

    operator fun invoke(): Boolean {
        return locationProvider.hasPermission()
    }
}
