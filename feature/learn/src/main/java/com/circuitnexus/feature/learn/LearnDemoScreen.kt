package com.circuitnexus.feature.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.circuitnexus.core.strings.R as StringsR
import com.circuitnexus.core.ui.components.CircuitCard
import com.circuitnexus.core.ui.components.InfoRow
import com.circuitnexus.core.ui.theme.CircuitColors

// Pantalla de aprender (pestaña Aprender).
// Fase 1: tarjetas de demostración de Fase 0.
// Las lecciones y tutoriales de verdad llegan en la Fase 5.
// Todos los textos vienen de core:strings (stringResource).
@Composable
fun LearnDemoScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 20.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(StringsR.string.learn_title),
            color = CircuitColors.OnSurface,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold
        )

        CircuitCard(
            title = stringResource(StringsR.string.learn_title),
            icon = Icons.Filled.School
        ) {
            InfoRow(
                stringResource(StringsR.string.learn_what_is_circuit),
                stringResource(StringsR.string.learn_lesson_number, 1)
            )
            InfoRow(
                stringResource(StringsR.string.learn_ohms_law),
                stringResource(StringsR.string.learn_lesson_number, 2)
            )
        }
        CircuitCard(title = stringResource(StringsR.string.learn_lessons_title)) {
            Text(
                text = stringResource(StringsR.string.learn_lessons_body),
                color = CircuitColors.OnSurfaceVariant,
                fontSize = 14.sp
            )
        }
    }
}
