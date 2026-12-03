package ma.motioncoach.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.ui.HistoryViewModel
import ma.motioncoach.ai.ui.components.LineChart
import ma.motioncoach.ai.ui.components.SectionCard
import ma.motioncoach.ai.ui.label
import ma.motioncoach.ai.ui.theme.Coral
import ma.motioncoach.ai.ui.theme.Sky

@Composable
fun HistoryScreen(vm: HistoryViewModel, onOpenSession: (Long) -> Unit) {
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf<ExerciseType?>(null) }
    var toDelete by remember { mutableStateOf<Long?>(null) }
    val shown = sessions.filter { filter == null || it.exercise == filter!!.name }
    val chronological = shown.reversed()

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text(stringResource(R.string.history_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 20.dp)) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filter == null, onClick = { filter = null }, label = { Text(stringResource(R.string.history_all)) })
                ExerciseType.entries.forEach { t ->
                    FilterChip(selected = filter == t, onClick = { filter = t }, label = { Text(t.label(), maxLines = 1) })
                }
            }
        }
        if (shown.isEmpty()) {
            item { Text(stringResource(R.string.history_empty), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            item {
                SectionCard(title = stringResource(R.string.history_chart_reps)) {
                    LineChart(chronological.map { it.reps.toFloat() })
                }
            }
            val depth = chronological.mapNotNull { it.avgMinAngle }
            if (filter != null && depth.isNotEmpty()) {
                item {
                    SectionCard(title = stringResource(R.string.history_chart_depth)) { LineChart(depth, color = Sky) }
                }
            }
            items(shown, key = { it.id }) { s ->
                SessionRow(s, trailing = {
                    IconButton(onClick = { toDelete = s.id }) {
                        Icon(Icons.Filled.DeleteOutline, stringResource(R.string.delete), tint = Coral)
                    }
                }) { onOpenSession(s.id) }
            }
        }
        item { Text("", Modifier.padding(8.dp)) }
    }

    toDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            text = { Text(stringResource(R.string.history_delete_one)) },
            confirmButton = { TextButton(onClick = { vm.delete(id); toDelete = null }) { Text(stringResource(R.string.delete), color = Coral) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
