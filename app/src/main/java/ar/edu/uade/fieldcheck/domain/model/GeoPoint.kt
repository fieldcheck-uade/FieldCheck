package ar.edu.uade.fieldcheck.domain.model

/**
 * Lugar donde se sacó una foto, en grados decimales (como los usa el GPS).
 *
 * Es un modelo propio y no `android.location.Location` para que el dominio siga sin depender
 * de Android y se pueda testear en la JVM.
 */
data class GeoPoint(
    val latitude: Double,
    val longitude: Double,
)
