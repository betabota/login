package ma.motioncoach.ai.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import ma.motioncoach.ai.R
import ma.motioncoach.ai.analysis.ExerciseType
import ma.motioncoach.ai.analysis.Fault
import ma.motioncoach.ai.data.FaultCodec
import ma.motioncoach.ai.data.SessionEntity
import ma.motioncoach.ai.ui.SummaryViewModel
import ma.motioncoach.ai.ui.components.Bullet
import ma.motioncoach.ai.ui.components.SectionCard
import ma.motioncoach.ai.ui.components.StatRow
import ma.motioncoach.ai.ui.formatDuration
import ma.motioncoach.ai.ui.label
import ma.motioncoach.ai.ui.problem
import ma.motioncoach.ai.ui.theme.Amber
import ma.motioncoach.ai.ui.theme.Coral
import ma.motioncoach.ai.ui.theme.Mint

@Composable
fun SummaryScreen(vm: SummaryViewModel, onDone: () -> Unit) {
    val data by vm.data.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val d = data
    if (d == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val s = d.session
    val na = stringResource(R.string.not_available)
    val deg: (Float?) -> String = { v -> v?.let { "%.0f°".format(it) } ?: na }
    val ms: (Long?) -> String = { v -> v?.let { "$it ms" } ?: na }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.summary_title), style = MaterialTheme.typography.titleLarge)
                Text(ExerciseType.valueOf(s.exercise).label(), color = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = {
                scope.launch {
                    val csv = vm.csv()
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "YA Coach — séance ${s.id}")
                        putExtra(Intent.EXTRA_TEXT, csv)
                    }
                    context.startActivity(Intent.createChooser(send, null))
                }
            }) { Icon(Icons.Filled.Share, stringResource(R.string.summary_export)) }
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard(title = stringResource(R.string.summary_objective)) {
                StatRow(stringResource(R.string.summary_reps), s.reps.toString(), Mint)
                StatRow(stringResource(R.string.summary_partial), s.partialReps.toString())
                StatRow(stringResource(R.string.summary_duration), formatDuration(s.durationMs))
                StatRow(stringResource(R.string.summary_corrections), s.correctionsCount.toString())
                StatRow(stringResource(R.string.summary_avg_depth), deg(s.avgMinAngle))
                StatRow(stringResource(R.string.summary_best_depth), deg(s.bestMinAngle))
                StatRow(stringResource(R.string.summary_avg_descent), ms(s.avgDescentMs))
                StatRow(stringResource(R.string.summary_avg_rep), ms(s.avgRepDurationMs))
            }
            SectionCard(title = stringResource(R.string.summary_errors)) {
                val faults = FaultCodec.decode(s.faultCounts).entries.sortedByDescending { it.value }
                if (faults.isEmpty()) Text(stringResource(R.string.summary_no_errors))
                faults.forEach { (k, v) ->
                    val f = runCatching { Fault.valueOf(k) }.getOrNull() ?: return@forEach
                    Bullet("${f.problem()} × $v", Coral)
                }
            }
            SectionCard(title = stringResource(R.string.summary_heuristic)) {
                StatRow(stringResource(R.string.summary_score), s.techniqueScore?.let { "$it / 100" } ?: na, Amber)
                Text(stringResource(R.string.summary_heuristic_note), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SectionCard(title = stringResource(R.string.summary_comparison)) {
                val p = d.previous
                if (p == null) Text(stringResource(R.string.summary_no_previous))
                else Comparison(s, p)
            }
            if (d.reps.isNotEmpty()) {
                SectionCard(title = stringResource(R.string.summary_reps_table)) {
                    d.reps.forEach { r ->
                        val faultText = r.faults.split(",").filter { it.isNotBlank() }
                            .mapNotNull { runCatching { Fault.valueOf(it) }.getOrNull() }
                        Text(
                            stringResource(R.string.summary_rep_row, r.repIndex, r.minAngle, r.descentMs.toInt()),
                            color = if (faultText.isEmpty()) Mint else MaterialTheme.colorScheme.onSurface,
                        )
                        faultText.forEach { Text("   • " + it.problem(), color = Coral, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }
            SectionCard(title = stringResource(R.string.summary_perf)) {
                StatRow(stringResource(R.string.summary_latency), s.avgLatencyMs?.let { "%.0f ms".format(it) } ?: na)
                StatRow(stringResource(R.string.summary_fps), s.avgFps?.let { "%.1f img/s".format(it) } ?: na)
                StatRow(stringResource(R.string.summary_confidence), s.avgConfidence?.let { "%.0f %%".format(it * 100) } ?: na)
                Text("${s.model} · ${s.delegate}", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Button(onClick = onDone, Modifier.fillMaxWidth().padding(20.dp).height(52.dp)) {
            Text(stringResource(R.string.summary_done))
        }
    }
}

@Composable
private fun Comparison(s: SessionEntity, p: SessionEntity) {
    fun delta(a: Number?, b: Number?, unit: String, lowerIsBetter: Boolean = false): Pair<String, androidx.compose.ui.graphics.Color> {
        if (a == null || b == null) return "—" to Amber
        val d = a.toDouble() - b.toDouble()
        val better = if (lowerIsBetter) d < 0 else d > 0
        val sign = if (d > 0) "+" else ""
        return "$sign${"%.0f".format(d)}$unit" to if (d == 0.0) Amber else if (better) Mint else Coral
    }
    val reps = delta(s.reps, p.reps, "")
    val depth = delta(s.avgMinAngle, p.avgMinAngle, "°", lowerIsBetter = true)
    val corr = delta(s.correctionsCount, p.correctionsCount, "", lowerIsBetter = true)
    StatRow(stringResource(R.string.summary_reps), reps.first, reps.second)
    StatRow(stringResource(R.string.summary_avg_depth), depth.first, depth.second)
    StatRow(stringResource(R.string.summary_corrections), corr.first, corr.second)
}
