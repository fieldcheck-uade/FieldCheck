package ar.edu.uade.fieldcheck.presentation.history.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ar.edu.uade.fieldcheck.R
import ar.edu.uade.fieldcheck.domain.model.Inspection
import ar.edu.uade.fieldcheck.presentation.common.components.SyncChip
import ar.edu.uade.fieldcheck.presentation.common.format.RelativeDateFormatter
import java.time.ZoneId

/**
 * Tarjeta del historial (docs/pantallas.md, componente `InspectionCard`; Figma 3:2).
 *
 * - Título: el sitio. Subtítulo: "Plantilla · Hoy, 10:05".
 * - En curso: "7 de 20 ítems" en color primario sobre una barra de progreso de 6 dp.
 * - Finalizada: el estado de sincronización con [SyncChip].
 * Toda la tarjeta es tocable.
 * - En curso, si se pasa [onDiscardClick], un botón ⋮ abre el menú con "Descartar inspección".
 *
 * @param nowMillis "ahora", para decidir si la fecha es "Hoy" o "Ayer".
 *   Se recibe como parámetro para que los previews muestren siempre lo mismo.
 */
@Composable
fun InspectionCard(
    inspection: Inspection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDiscardClick: (() -> Unit)? = null,
    nowMillis: Long = System.currentTimeMillis(),
) {
    val subtitle = stringResource(
        R.string.history_card_subtitle,
        inspection.templateName,
        formatCardDate(inspection, nowMillis),
    )

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = inspection.siteName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                if (onDiscardClick != null && !inspection.isFinished()) {
                    InspectionCardMenu(siteName = inspection.siteName, onDiscardClick = onDiscardClick)
                }
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (inspection.isFinished()) {
                SyncChip(
                    syncStatus = inspection.syncStatus,
                    modifier = Modifier.padding(top = 8.dp),
                )
            } else {
                InspectionProgress(
                    completedItems = inspection.completedItems,
                    totalItems = inspection.totalItems,
                )
            }
        }
    }
}

/** Botón ⋮ con el menú de la tarjeta. Hoy tiene una sola opción: descartar. */
@Composable
private fun InspectionCardMenu(
    siteName: String,
    onDiscardClick: () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }

    Box {
        IconButton(
            onClick = { isMenuOpen = true },
            // El botón queda en la esquina de la tarjeta sin agrandar la fila del título.
            modifier = Modifier.offset(x = 12.dp, y = (-8).dp),
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = stringResource(R.string.history_card_menu, siteName),
            )
        }
        DropdownMenu(
            expanded = isMenuOpen,
            onDismissRequest = { isMenuOpen = false },
        ) {
            DropdownMenuItem(
                text = { Text(text = stringResource(R.string.history_discard_action)) },
                leadingIcon = { Icon(imageVector = Icons.Outlined.Delete, contentDescription = null) },
                onClick = {
                    isMenuOpen = false
                    onDiscardClick()
                },
            )
        }
    }
}

@Composable
private fun InspectionProgress(
    completedItems: Int,
    totalItems: Int,
) {
    val progress: Float
    if (totalItems == 0) {
        progress = 0f
    } else {
        progress = completedItems.toFloat() / totalItems.toFloat()
    }

    Column(
        modifier = Modifier.padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = pluralStringResource(R.plurals.history_progress, totalItems, completedItems, totalItems),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainer,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** En curso se muestra cuándo empezó; finalizada, cuándo terminó. */
private fun formatCardDate(inspection: Inspection, nowMillis: Long): String {
    val dateToShow: Long
    val finishedAt = inspection.finishedAt
    if (inspection.isFinished() && finishedAt != null) {
        dateToShow = finishedAt
    } else {
        dateToShow = inspection.startedAt
    }

    return RelativeDateFormatter.format(
        epochMillis = dateToShow,
        nowMillis = nowMillis,
        zoneId = ZoneId.systemDefault(),
    )
}
