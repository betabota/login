package ma.motioncoach.ai.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.ui.ExerciseCatalog
import ma.motioncoach.ai.ui.components.Bullet
import ma.motioncoach.ai.ui.components.SectionCard
import ma.motioncoach.ai.ui.theme.Coral

@Composable
fun LibraryScreen(onOpen: (ExerciseType) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.library_title), style = MaterialTheme.typography.headlineMedium)
        ExerciseCatalog.all.forEach { ex ->
            SectionCard(Modifier.clickable { onOpen(ex.type) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(ex.icon, null, tint = MaterialTheme.colorScheme.primary) }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(ex.name), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(ex.muscles),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, null)
                }
            }
        }
    }
}

@Composable
fun ExerciseDetailScreen(type: ExerciseType, onBack: () -> Unit, onStart: () -> Unit) {
    val ex = ExerciseCatalog.of(type)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Text(stringResource(ex.name), style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = stringResource(R.string.exercise_description)) { Text(stringResource(ex.description)) }
            SectionCard(title = stringResource(R.string.exercise_muscles)) { Text(stringResource(ex.muscles)) }
            SectionCard(title = stringResource(R.string.exercise_start_position)) { Text(stringResource(ex.startPosition)) }
            SectionCard(title = stringResource(R.string.exercise_cues)) {
                stringArrayResource(ex.cues).forEach { Bullet(it) }
            }
            SectionCard(title = stringResource(R.string.exercise_errors)) {
                stringArrayResource(ex.errors).forEach { Bullet(it, Coral) }
            }
            SectionCard(title = stringResource(R.string.exercise_camera)) {
                Row {
                    Icon(Icons.Filled.Videocam, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(ex.camera))
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Button(onClick = onStart, Modifier.fillMaxWidth().padding(20.dp).height(54.dp)) {
            Icon(Icons.Filled.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.exercise_start))
        }
    }
}
