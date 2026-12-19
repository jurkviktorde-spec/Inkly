package com.inkly.keyboard.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inkly.keyboard.R
import com.inkly.keyboard.stats.Speed
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    setupStatus: () -> SetupStatus,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    viewModel: MainViewModel = viewModel(),
) {
    val stats by viewModel.stats.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val statsEnabled by viewModel.statsEnabled.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val deletedMessage = stringResource(R.string.deleted)

    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { SetupCard(setupStatus(), onOpenImeSettings, onShowImePicker) }
            item { StatsCard(stats, period, viewModel::setPeriod) }
            item { WeekChartCard(stats.lastWeek) }
            item { TopWordsCard(stats) }
            item {
                PrivacyCard(
                    statsEnabled = statsEnabled,
                    onStatsEnabledChange = viewModel::setStatsEnabled,
                    onDelete = {
                        viewModel.deleteAll()
                        scope.launch { snackbar.showSnackbar(deletedMessage) }
                    },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun SetupCard(status: SetupStatus, onOpenImeSettings: () -> Unit, onShowImePicker: () -> Unit) {
    var tryText by rememberSaveable { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(stringResource(R.string.setup_title))
            Text(
                stringResource(
                    when (status) {
                        SetupStatus.NOT_ENABLED -> R.string.setup_not_enabled
                        SetupStatus.ENABLED -> R.string.setup_enabled_not_selected
                        SetupStatus.READY -> R.string.setup_done
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            if (status != SetupStatus.READY) {
                val enableFirst = status == SetupStatus.NOT_ENABLED
                if (enableFirst) {
                    Button(onClick = onOpenImeSettings, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.setup_step_enable))
                    }
                    OutlinedButton(onClick = onShowImePicker, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.setup_step_select))
                    }
                } else {
                    Button(onClick = onShowImePicker, Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.setup_step_select))
                    }
                }
            }
            OutlinedTextField(
                value = tryText,
                onValueChange = { tryText = it },
                label = { Text(stringResource(R.string.try_it_here)) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun StatsCard(stats: StatsUiState, period: Period, onPeriod: (Period) -> Unit) {
    val t = stats.totals
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(stringResource(R.string.stats_title))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Period.TODAY to R.string.period_today,
                    Period.WEEK to R.string.period_week,
                    Period.ALL to R.string.period_all,
                ).forEach { (p, label) ->
                    FilterChip(selected = p == period, onClick = { onPeriod(p) }, label = { Text(stringResource(label)) })
                }
            }
            if (t.sessions == 0) {
                Text(stringResource(R.string.no_data), style = MaterialTheme.typography.bodyMedium)
            } else {
                val tiles = listOf(
                    R.string.stat_wpm to Speed.wpm(t.chars, t.activeMs).roundToInt().toString(),
                    R.string.stat_best_wpm to (stats.bestWpm?.roundToInt()?.toString() ?: "—"),
                    R.string.stat_cpm to Speed.cpm(t.chars, t.activeMs).roundToInt().toString(),
                    R.string.stat_active_time to formatDuration(t.activeMs),
                    R.string.stat_chars to t.chars.toString(),
                    R.string.stat_words to t.words.toString(),
                    R.string.stat_backspaces to t.backspaces.toString(),
                    R.string.stat_error_rate to "${(Speed.correctionRate(t.chars, t.backspaces) * 100).roundToInt()}%",
                    R.string.stat_sessions to t.sessions.toString(),
                )
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (label, value) -> StatTile(stringResource(label), value, Modifier.weight(1f)) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun WeekChartCard(days: List<DayBar>) {
    if (days.isEmpty()) return
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val max = (days.maxOf { it.chars }).coerceAtLeast(1)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(stringResource(R.string.chart_title))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                days.forEach { day ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (day.chars > 0) day.chars.toString() else "",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                        )
                        Canvas(Modifier.fillMaxWidth().height(96.dp)) {
                            val radius = CornerRadius(6.dp.toPx())
                            drawRoundRect(trackColor, cornerRadius = radius)
                            val h = size.height * day.chars / max
                            if (h > 0f) {
                                drawRoundRect(
                                    barColor,
                                    topLeft = Offset(0f, size.height - h),
                                    size = Size(size.width, h),
                                    cornerRadius = radius,
                                )
                            }
                        }
                        Text(
                            day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopWordsCard(stats: StatsUiState) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(stringResource(R.string.top_words_title))
            if (stats.topWords.isEmpty()) {
                Text(stringResource(R.string.no_data), style = MaterialTheme.typography.bodyMedium)
            }
            val max = stats.topWords.firstOrNull()?.count?.coerceAtLeast(1) ?: 1
            stats.topWords.forEachIndexed { i, w ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}.", Modifier.width(28.dp), style = MaterialTheme.typography.bodySmall)
                    Text(w.word, Modifier.width(110.dp), maxLines = 1)
                    LinearProgressIndicator(
                        progress = { w.count.toFloat() / max },
                        modifier = Modifier.weight(1f).height(6.dp),
                        drawStopIndicator = {},
                    )
                    Text(w.count.toString(), Modifier.width(48.dp), textAlign = TextAlign.End)
                }
            }
        }
    }
}

@Composable
private fun PrivacyCard(
    statsEnabled: Boolean,
    onStatsEnabledChange: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var confirm by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(stringResource(R.string.privacy_title))
            Text(stringResource(R.string.privacy_text), style = MaterialTheme.typography.bodyMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.collect_stats), Modifier.weight(1f))
                Switch(checked = statsEnabled, onCheckedChange = onStatsEnabledChange)
            }
            Box(Modifier.fillMaxWidth()) {
                Button(
                    onClick = { confirm = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.delete_data)) }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_text)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; onDelete() }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return when {
        h > 0 -> "%d:%02d:%02d".format(h, m, s)
        else -> "%d:%02d".format(m, s)
    }
}
