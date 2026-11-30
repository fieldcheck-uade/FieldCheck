package ar.edu.uade.fieldcheck.presentation.common.format

import java.util.Locale

/**
 * Texto de las coordenadas de una foto, por ejemplo "-34.60372, -58.38159".
 *
 * Cinco decimales son alrededor de un metro: más precisión que la del GPS no aporta.
 * Se usa siempre punto decimal (Locale.ROOT), el formato que entienden los mapas
 * si el usuario copia las coordenadas.
 */
object CoordinatesFormatter {

    fun format(latitude: Double, longitude: Double): String {
        return String.format(Locale.ROOT, "%.5f, %.5f", latitude, longitude)
    }
}
