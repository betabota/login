package ma.motioncoach.ai.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.data.SessionEntity
import ma.motioncoach.ai.ui.HomeViewModel
import ma.motioncoach.ai.ui.components.SectionCard
import ma.motioncoach.ai.ui.formatDuration
import ma.motioncoach.ai.ui.label
import ma.motioncoach.ai.analysis.UserLevel
import java.text.DateFormat
import java.util.Date

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    onQuickStart: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenSession: (Long) -> Unit,
) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            profile?.let { stringResource(R.string.home_greeting, it.name) } ?: stringResource(R.string.home_greeting_anonymous),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(stringResource(R.string.home_subtitle), color = MaterialTheme.colorScheme.onSurfaceVariant)
        profile?.let {
            Text(UserLevel.valueOf(it.level).label(), color = MaterialTheme.colorScheme.primary)
        }

        Card(
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.home_quick_start), style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimary)
                Text(stringResource(R.string.home_quick_start_desc), color = MaterialTheme.colorScheme.onPrimary)
                Button(
                    onClick = onQuickStart,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.exercise_start))
                }
            }
        }

        if (profile == null) {
            SectionCard(Modifier.clickable(onClick = onOpenProfile)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.PersonAdd, null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.home_create_profile), Modifier.weight(1f))
                    Icon(Icons.Filled.ChevronRight, null)
                }
            }
        }

        Text(stringResource(R.string.home_recent), style = MaterialTheme.typography.titleLarge)
        if (recent.isEmpty()) {
            Text(stringResource(R.string.home_no_session), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            recent.forEach { SessionRow(it) { onOpenSession(it.id) } }
        }
        Text(
            stringResource(R.string.home_disclaimer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun SessionRow(session: SessionEntity, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    SectionCard(Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(ExerciseType.valueOf(session.exercise).label(), style = MaterialTheme.typography.titleMedium)
                Text(
                    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(session.startedAt)) +
                        " · " + formatDuration(session.durationMs),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Text(
                stringResource(R.string.history_reps_short, session.reps),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            trailing()
            Icon(Icons.Filled.ChevronRight, null, Modifier.size(20.dp))
        }
    }
}
