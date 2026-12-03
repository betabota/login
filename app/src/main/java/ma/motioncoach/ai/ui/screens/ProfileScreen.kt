package ma.motioncoach.ai.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ma.motioncoach.ai.BuildConfig
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.UserLevel
import ma.motioncoach.ai.data.ProfileEntity
import ma.motioncoach.ai.ui.ProfileViewModel
import ma.motioncoach.ai.ui.components.SectionCard
import ma.motioncoach.ai.ui.label
import ma.motioncoach.ai.ui.theme.Coral

@Composable
fun ProfileScreen(vm: ProfileViewModel) {
    val profile by vm.profile.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var level by remember { mutableStateOf(UserLevel.BEGINNER) }
    var voice by remember { mutableStateOf(false) }
    var gpu by remember { mutableStateOf(false) }
    var full by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(profile) {
        profile?.let {
            name = it.name; level = UserLevel.valueOf(it.level)
            voice = it.voiceFeedback; gpu = it.useGpu; full = it.useFullModel
        }
    }
    val savedMsg = stringResource(R.string.profile_saved)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(stringResource(R.string.profile_title), style = MaterialTheme.typography.headlineMedium)
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(30) },
            label = { Text(stringResource(R.string.profile_name)) },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )
        Text(stringResource(R.string.profile_level), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            UserLevel.entries.forEach { l ->
                FilterChip(selected = level == l, onClick = { level = l }, label = { Text(l.label()) })
            }
        }
        SectionCard(title = stringResource(R.string.profile_settings)) {
            SwitchRow(stringResource(R.string.profile_voice), voice) { voice = it }
            SwitchRow(stringResource(R.string.profile_gpu), gpu) { gpu = it }
            SwitchRow(stringResource(R.string.profile_full_model), full) { full = it }
        }
        Button(
            onClick = {
                vm.save(
                    ProfileEntity(
                        name = name.ifBlank { "Athlète" }, level = level.name, voiceFeedback = voice,
                        useGpu = gpu, useFullModel = full, createdAt = profile?.createdAt ?: System.currentTimeMillis(),
                    ),
                )
                Toast.makeText(context, savedMsg, Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text(stringResource(R.string.profile_save)) }

        Text(
            stringResource(R.string.profile_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.profile_delete_all), color = Coral)
        }
        SectionCard(title = stringResource(R.string.about_title)) {
            Text(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.about_author))
            Text(stringResource(R.string.about_context), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.about_tech), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.home_disclaimer), color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall)
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.profile_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteAll(); confirmDelete = false
                    name = ""; level = UserLevel.BEGINNER; voice = false; gpu = false; full = false
                }) { Text(stringResource(R.string.delete), color = Coral) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
