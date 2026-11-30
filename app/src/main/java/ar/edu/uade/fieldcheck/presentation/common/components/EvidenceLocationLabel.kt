package ar.edu.uade.fieldcheck.presentation.common.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ar.edu.uade.fieldcheck.R
import ar.edu.uade.fieldcheck.domain.model.Evidence
import ar.edu.uade.fieldcheck.presentation.common.format.CoordinatesFormatter

/**
 * Dónde se sacó la foto, debajo de la foto a pantalla completa: ícono de ubicación + coordenadas.
 * No dibuja nada si la foto no tiene ubicación (permiso rechazado o sin señal de GPS).
 *
 * @param color el visor de P5 tiene fondo oscuro fijo y el de P3 sigue el tema; por eso se recibe.
 */
@Composable
fun EvidenceLocationLabel(
    evidence: Evidence,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val latitude = evidence.latitude
    val longitude = evidence.longitude
    if (latitude == null || longitude == null) {
        return
    }

    val coordinates = CoordinatesFormatter.format(latitude, longitude)
    val description = stringResource(R.string.evidence_location_description, coordinates)

    Row(
        modifier = modifier.semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Filled.Place,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = coordinates,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
        )
    }
}
