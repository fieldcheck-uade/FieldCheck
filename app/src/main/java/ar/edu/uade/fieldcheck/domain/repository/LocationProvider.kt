package ar.edu.uade.fieldcheck.domain.repository

import ar.edu.uade.fieldcheck.domain.model.GeoPoint

/**
 * Ubicación del teléfono para geoetiquetar las fotos de evidencia.
 *
 * Es una interfaz del dominio (igual que [NetworkMonitor]) para que los casos de uso y los
 * ViewModels se prueben con una ubicación falsa. La implementación real usa Google Play Services.
 *
 * La ubicación es opcional: si no hay permiso, el GPS está apagado o tarda demasiado,
 * la foto se guarda igual, sin coordenadas.
 */
interface LocationProvider {

    /** Verdadero si el usuario dio permiso de ubicación, aunque sea aproximada. */
    fun hasPermission(): Boolean

    /**
     * Una sola lectura de la ubicación actual (RNF09: nada de seguimiento continuo).
     *
     * @return la ubicación, o `null` si no hay permiso o no se pudo obtener a tiempo.
     */
    suspend fun getCurrentLocation(): GeoPoint?
}
