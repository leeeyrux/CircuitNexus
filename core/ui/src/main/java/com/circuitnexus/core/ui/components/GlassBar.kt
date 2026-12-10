package com.circuitnexus.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.ui.theme.CircuitColors
import com.circuitnexus.core.ui.theme.PillShape

data class GlassTab(val label: String, val icon: ImageVector)

// Barra flotante tipo píldora, estilo ReSukiSU/BakaSU.
// Fase 0: superficie translúcida + borde. La refracción real de cristal
// líquido (Miuix + RuntimeShader) llega en Fase 2/6.
@Composable
fun GlassBar(
    tabs: List<GlassTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(PillShape)
            .background(CircuitColors.Surface.copy(alpha = 0.92f))
            .border(1.dp, CircuitColors.Outline, PillShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            Column(
                modifier = Modifier
                    .clip(PillShape)
                    .background(
                        if (selected) CircuitColors.SurfaceAlt
                        else Color.Transparent
                    )
                    .clickable { onSelect(index) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    tint = if (selected) CircuitColors.OnSurface
                    else CircuitColors.OnSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = tab.label,
                    color = if (selected) CircuitColors.OnSurface
                    else CircuitColors.OnSurfaceVariant,
                    fontSize = 10.sp
                )
            }
        }
    }
}
