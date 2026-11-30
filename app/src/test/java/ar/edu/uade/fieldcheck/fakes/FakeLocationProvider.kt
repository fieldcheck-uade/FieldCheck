package ar.edu.uade.fieldcheck.fakes

import ar.edu.uade.fieldcheck.domain.model.GeoPoint
import ar.edu.uade.fieldcheck.domain.repository.LocationProvider

/**
 * Ubicación falsa para tests: no usa GPS ni Play Services.
 *
 * Por defecto hay permiso y no hay ubicación (como con el GPS apagado), así los tests que no
 * hablan de ubicación no cambian. Cada test ajusta [permissionGranted] y [location].
 */
class FakeLocationProvider(
    var permissionGranted: Boolean = true,
    var location: GeoPoint? = null,
) : LocationProvider {

    var locationRequests = 0
        private set

    override fun hasPermission(): Boolean {
        return permissionGranted
    }

    override suspend fun getCurrentLocation(): GeoPoint? {
        locationRequests++
        if (!permissionGranted) {
            return null
        }
        return location
    }
}
