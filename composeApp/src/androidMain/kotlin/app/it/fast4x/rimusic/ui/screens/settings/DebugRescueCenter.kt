package app.it.fast4x.rimusic.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import app.kreate.android.R
import app.it.fast4x.rimusic.colorPalette
import app.it.fast4x.rimusic.typography
import app.kreate.android.me.knighthat.component.export.ExportDatabaseDialog
import app.kreate.android.me.knighthat.utils.Toaster
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile

@Composable
fun DebugRescueCenterLauncher() {
    val context = LocalContext.current
    var showDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        Card(
            modifier = Modifier
                .clip(RoundedCornerShape(22.dp))
                .clickable { showDialog = true },
            colors = CardDefaults.cardColors(
                containerColor = colorPalette().background2.copy(alpha = 0.88f)
            ),
            shape = RoundedCornerShape(22.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colorPalette().accent.copy(alpha = 0.24f),
                                colorPalette().background1.copy(alpha = 0.94f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = colorPalette().textSecondary.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colorPalette().accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.rescue),
                        contentDescription = null,
                        tint = colorPalette().accent,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = stringResource(R.string.rescue_center),
                        style = typography().m,
                        color = colorPalette().text
                    )
                    Text(
                        text = stringResource(R.string.rescue_center_summary_enabled),
                        style = typography().xs,
                        color = colorPalette().textSecondary
                    )
                }
            }
        }
    }

    if (showDialog) {
        DebugRescueCenterDialog(
            onDismiss = { showDialog = false },
            context = context
        )
    }
}

@Composable
fun DebugRescueCenterDialog(
    context: Context,
    onDismiss: () -> Unit
) {
    val exportDbDialog = ExportDatabaseDialog(context)
    var refreshToken by remember { mutableIntStateOf(0) }
    var report by remember { mutableStateOf(RescueLogReport(emptyList())) }
    var selectedDate by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(refreshToken) {
        isLoading = report.days.isEmpty()
        val loadedReport = try {
            withContext(Dispatchers.IO) { loadRescueLogReport(context) }
                .also { loadFailed = false }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            loadFailed = true
            RescueLogReport(emptyList())
        }
        report = loadedReport
        if (loadedReport.days.none { it.date == selectedDate }) {
            selectedDate = loadedReport.days.firstOrNull()?.date
        }
        isLoading = false
    }

    val selectedDay = report.days.firstOrNull { it.date == selectedDate }
    val horizontalScroll = rememberScrollState()

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = colorPalette().background1.copy(alpha = 0.96f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 18.dp)
        ) {
            val contentScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScroll(contentScroll)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                colorPalette().accent.copy(alpha = 0.12f),
                                colorPalette().background1.copy(alpha = 0.98f),
                                colorPalette().background0.copy(alpha = 0.98f)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(colorPalette().accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.rescue),
                            contentDescription = null,
                            tint = colorPalette().accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.rescue_center), style = typography().l, color = colorPalette().text)
                        Text(
                            stringResource(R.string.rescue_center_sorted_by_day),
                            style = typography().xs,
                            color = colorPalette().textSecondary
                        )
                    }
                    RescueActionChip(
                        label = stringResource(R.string.refresh),
                        color = colorPalette().accent,
                        modifier = Modifier,
                        onClick = { refreshToken++ }
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                RescueActionChip(
                    label = stringResource(R.string.rescue_center_clear_logs),
                    color = Color(0xFFE57373),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { confirmClear = true }
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (isLoading) {
                    Text("Loading logs...", style = typography().s, color = colorPalette().textSecondary)
                    return@Column
                }

                if (report.days.isEmpty()) {
                    Text(
                        if (loadFailed) "Could not read the logs. Try clearing them." else "No debug or crash logs found yet.",
                        style = typography().s,
                        color = colorPalette().textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        RescueActionChip(
                            label = "Backup DB",
                            color = colorPalette().accent,
                            icon = R.drawable.export_outline,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = exportDbDialog::export
                        )
                        RescueActionChip(
                            label = "Open GitHub",
                            color = Color(0xFF24292F),
                            icon = R.drawable.github_logo,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { openGithubIssues(context) }
                        )
                    }
                    return@Column
                }

                selectedDay?.let { day ->
                    RescueQuickActions(
                        context = context,
                        exportDbDialog = exportDbDialog,
                        day = day
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(horizontalScroll),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.days.forEach { day ->
                        val isSelected = selectedDate == day.date
                        RescueDateChip(
                            day = day,
                            selected = isSelected,
                            onClick = { selectedDate = day.date }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                selectedDay?.let { day ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RescueMetricCard("Playback", day.playbackErrorLines.size, Color(0xFFE57373), Modifier.weight(1f))
                        RescueMetricCard("Crashes", day.crashEntries.size, Color(0xFFFFB74D), Modifier.weight(1f))
                        RescueMetricCard("Other", day.otherErrorLines.size, colorPalette().accent, Modifier.weight(1f))
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    day.primaryCrashSummary?.let { summary ->
                        RescueIssueCard("Latest crash", summary, Color(0xFFFFB74D))
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    day.latestPlaybackIssue?.let { summary ->
                        RescueIssueCard("Playback diagnosis", summary, Color(0xFFE57373))
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                    day.latestOtherIssue?.let { summary ->
                        RescueIssueCard("Other issue", summary, colorPalette().accent)
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(colorPalette().background2.copy(alpha = 0.8f))
                            .border(1.dp, colorPalette().textSecondary.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val linesToShow = day.displayLines
                        if (linesToShow.isEmpty()) {
                            item {
                                Text(
                                    "Nothing critical was captured for this day yet.",
                                    style = typography().s,
                                    color = colorPalette().textSecondary
                                )
                            }
                        } else {
                            items(linesToShow) { entry ->
                                Text(
                                    text = entry,
                                    style = typography().xs,
                                    color = entryColor(entry)
                                )
                            }
                        }
                    }


                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.rescue_center_clear_logs)) },
            text = { Text(stringResource(R.string.rescue_center_clear_logs_confirmation)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    scope.launch {
                        val cleared = withContext(Dispatchers.IO) {
                            runCatching { clearRescueLogFiles(context) }.isSuccess
                        }
                        if (cleared) {
                            report = RescueLogReport(emptyList())
                            selectedDate = null
                            refreshToken++
                        } else {
                            Toaster.e("Couldn't clear rescue logs")
                        }
                    }
                }) { Text(stringResource(R.string.clear)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun RescueQuickActions(
    context: Context,
    exportDbDialog: ExportDatabaseDialog,
    day: RescueLogDay
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        RescueActionChip(
            label = "Backup DB",
            color = colorPalette().accent,
            icon = R.drawable.export_outline,
            modifier = Modifier.fillMaxWidth(),
            onClick = exportDbDialog::export
        )
        RescueActionChip(
            label = "Export ${day.date}",
            color = colorPalette().accent,
            modifier = Modifier.fillMaxWidth(),
            onClick = { exportDayLog(context, day) }
        )
        RescueActionChip(
            label = "GitHub Issue",
            color = Color(0xFF24292F),
            icon = R.drawable.github_logo,
            modifier = Modifier.fillMaxWidth(),
            onClick = { openGithubIssues(context) }
        )
    }
}

@Composable
private fun RescueDateChip(
    day: RescueLogDay,
    selected: Boolean,
    onClick: () -> Unit
) {
    val background = if (selected) {
        colorPalette().accent.copy(alpha = 0.18f)
    } else {
        colorPalette().background2.copy(alpha = 0.72f)
    }
    val border = if (selected) colorPalette().accent else colorPalette().textSecondary.copy(alpha = 0.18f)

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(day.date, style = typography().s, color = colorPalette().text)
        Text(
            "${day.playbackErrorLines.size} playback • ${day.crashEntries.size} crashes • ${day.otherErrorLines.size} other",
            style = typography().xs,
            color = colorPalette().textSecondary
        )
    }
}

@Composable
private fun RescueMetricCard(
    title: String,
    value: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(title, style = typography().xs, color = colorPalette().textSecondary)
        Text(value.toString(), style = typography().m, color = color)
    }
}

@Composable
private fun RescueIssueCard(label: String, issue: RescueIssueSummary, color: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(color.copy(alpha = 0.12f))
            .border(1.dp, color.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(label, style = typography().xs, color = colorPalette().textSecondary)
        Text(issue.title, style = typography().s, color = colorPalette().text)
        issue.cause?.let { Text("Cause: $it", style = typography().xs, color = color) }
        issue.fileHint?.let { Text("Source: $it", style = typography().xs, color = color) }
        if (issue.fileHint == null) {
            issue.component?.let { Text("Component: $it (source line unavailable)", style = typography().xs, color = color) }
        }
    }
}

@Composable
private fun RescueActionChip(
    label: String,
    color: Color,
    icon: Int? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(color.copy(alpha = 0.16f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        icon?.let {
            Icon(
                painter = painterResource(it),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(label, style = typography().xs, color = Color.White)
    }
}

private data class RescueLogReport(val days: List<RescueLogDay>)

private data class RescueLogDay(
    val date: String,
    val errorLines: List<String>,
    val playbackErrorLines: List<String>,
    val otherErrorLines: List<String>,
    val playbackSignalLines: List<String>,
    val crashEntries: List<String>,
    val runtimeLines: List<String>
) {
    val primaryCrashSummary: RescueIssueSummary?
        get() = crashEntries.lastOrNull()?.let(::extractCrashSummary)

    val latestPlaybackIssue: RescueIssueSummary?
        get() = (playbackErrorLines.lastOrNull { it.contains(" ERROR:", true) }
            ?: playbackErrorLines.lastOrNull())?.let(::extractRuntimeSummary)

    val latestOtherIssue: RescueIssueSummary?
        get() = (otherErrorLines.lastOrNull { it.contains(" ERROR:", true) }
            ?: otherErrorLines.lastOrNull())?.let(::extractRuntimeSummary)

    val displayLines: List<String>
        get() = buildList {
            // Keep Compose responsive even when a failure emits a very large stack.
            // Export retains the complete captured entries for debugging.
            val recent = (errorLines + playbackErrorLines + playbackSignalLines)
                .distinct()
                .takeLast(40)
            addAll(recent.map { it.take(3_000) })
            addAll(crashEntries.takeLast(3).map { it.take(4_000) })
            if (isEmpty()) addAll(runtimeLines.takeLast(20).map { it.take(3_000) })
        }
}

private data class RescueIssueSummary(
    val title: String,
    val fileHint: String?,
    val component: String? = null,
    val cause: String? = null,
)

private fun loadRescueLogReport(context: Context): RescueLogReport {
    val logsDir = context.filesDir.resolve("logs")
    val runtimeFile = File(logsDir, "Cubic-Music_log.txt")
    val crashFile = File(logsDir, "Cubic-Music_crash_log.txt")

    val runtimeGroups = linkedMapOf<String, MutableList<String>>()
    val crashGroups = linkedMapOf<String, MutableList<String>>()

    if (runtimeFile.exists()) {
        var currentDay: String? = null
        readRecentLogText(runtimeFile, 1024 * 1024).lineSequence().forEach { line ->
            val date = line.extractLogDate()
            if (date != null) {
                currentDay = date
                runtimeGroups.getOrPut(date) { mutableListOf() }.add(line)
            } else {
                // Timber writes throwable stack traces on following lines. Keep them
                // attached to the preceding event instead of dropping the root cause.
                val previousDay = currentDay ?: return@forEach
                val entries = runtimeGroups[previousDay] ?: return@forEach
                if (entries.isNotEmpty() && entries.last().length < 8_000) {
                    entries[entries.lastIndex] = entries.last() + "\n" + line.take(2_000)
                }
            }
        }
    }

    if (crashFile.exists()) {
        splitCrashBlocks(readRecentLogText(crashFile, 256 * 1024)).forEach { block ->
            val date = block.extractLogDate() ?: return@forEach
            crashGroups.getOrPut(date) { mutableListOf() }.add(block.trim())
        }
    }

    val allDates = (runtimeGroups.keys + crashGroups.keys).distinct().sortedDescending()
    return RescueLogReport(
        days = allDates.map { date ->
            val runtimeLines = runtimeGroups[date].orEmpty()
            RescueLogDay(
                date = date,
                errorLines = runtimeLines.filter(::isErrorLine).takeLast(80),
                playbackErrorLines = runtimeLines.filter(::isPlaybackFailureLine).takeLast(60),
                otherErrorLines = runtimeLines.filter { isErrorLine(it) && !isPlaybackFailureLine(it) }.takeLast(60),
                playbackSignalLines = runtimeLines.filter(::isPlaybackSignalLine).takeLast(60),
                crashEntries = crashGroups[date].orEmpty().takeLast(20),
                runtimeLines = runtimeLines.takeLast(40)
            )
        }
    )
}

private fun readRecentLogText(file: File, maxBytes: Int): String = RandomAccessFile(file, "r").use { input ->
    val length = input.length()
    val start = (length - maxBytes).coerceAtLeast(0L)
    input.seek(start)
    val bytes = ByteArray((length - start).toInt())
    input.readFully(bytes)
    val text = bytes.toString(Charsets.UTF_8)
    if (start == 0L) text else text.substringAfter('\n', "")
}

private fun clearRescueLogFiles(context: Context) {
    val logsDir = context.filesDir.resolve("logs")
    listOf("Cubic-Music_log.txt", "Cubic-Music_crash_log.txt").forEach { name ->
        File(logsDir, name).takeIf(File::exists)?.writeText("")
    }
}

private fun exportDayLog(context: Context, day: RescueLogDay) {
    runCatching {
        val exportFile = File(context.cacheDir, "cubic-rescue-${day.date}.txt").apply {
            writeText(
                buildString {
                    appendLine(context.getString(R.string.cubic_music_rescue_center))
                    appendLine("Date: ${day.date}")
                    appendLine()
                    appendLine("Diagnostic summary:")
                    appendIssueSummary("Latest crash", day.primaryCrashSummary)
                    appendIssueSummary("Playback diagnosis", day.latestPlaybackIssue)
                    appendIssueSummary("Other issue", day.latestOtherIssue)
                    appendLine()
                    appendLine("Playback failures:")
                    if (day.playbackErrorLines.isEmpty()) appendLine("None")
                    day.playbackErrorLines.forEach(::appendLine)
                    appendLine()
                    appendLine("Errors:")
                    if (day.errorLines.isEmpty()) appendLine("None")
                    day.errorLines.forEach(::appendLine)
                    appendLine()
                    appendLine("Playback signals:")
                    if (day.playbackSignalLines.isEmpty()) appendLine("None")
                    day.playbackSignalLines.forEach(::appendLine)
                    appendLine()
                    appendLine("Crash entries:")
                    if (day.crashEntries.isEmpty()) appendLine("None")
                    day.crashEntries.forEach {
                        appendLine(it)
                        appendLine()
                    }
                }
            )
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.provider",
            exportFile
        )

        context.startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Cubic Music rescue log ${day.date}")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Export rescue log"
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toaster.e("Couldn't export the selected log day")
    }
}

private fun StringBuilder.appendIssueSummary(label: String, issue: RescueIssueSummary?) {
    appendLine("$label: ${issue?.title ?: "None"}")
    issue ?: return
    issue.cause?.let { appendLine("Cause: $it") }
    issue.fileHint?.let { appendLine("Source: $it") }
        ?: issue.component?.let { appendLine("Component: $it (source line unavailable)") }
}

private fun openGithubIssues(context: Context) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/cybruGhost/Cubic-Music/issues/new"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toaster.e("Couldn't open GitHub issues")
    }
}

private fun String.extractLogDate(): String? {
    return takeIf { length >= 10 && substring(0, 10).matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
        ?.substring(0, 10)
}

private fun splitCrashBlocks(content: String): List<String> {
    if (content.isBlank()) return emptyList()
    val blocks = mutableListOf<String>()
    val current = StringBuilder()
    content.lineSequence().forEach { line ->
        val startsNewBlock = line.extractLogDate() != null && current.isNotEmpty()
        if (startsNewBlock) {
            blocks += current.toString()
            current.clear()
        }
        current.appendLine(line)
    }
    if (current.isNotEmpty()) blocks += current.toString()
    return blocks
}

private val sourceLocationPattern = Regex("""\(([^()\s]+\.(?:kt|java)):(\d+)\)""")

private fun extractCrashSummary(block: String): RescueIssueSummary {
    val lines = block.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
    val title = lines.firstOrNull(::isThrowableDescription)
        ?: lines.firstOrNull { it.startsWith("FATAL EXCEPTION", ignoreCase = true) }
        ?: "Unknown crash"
    return RescueIssueSummary(
        title = title,
        fileHint = extractSourceLocation(lines),
        cause = deepestCauseDescription(lines)?.takeUnless { it == title },
    )
}

private fun extractRuntimeSummary(entry: String): RescueIssueSummary {
    val lines = entry.lineSequence().map(String::trim).filter(String::isNotBlank).toList()
    val header = lines.firstOrNull().orEmpty()
    val afterPriority = listOf(" ERROR: ", " WARN: ", " ASSERT: ")
        .firstNotNullOfOrNull { separator ->
            header.substringAfter(separator, "").takeIf(String::isNotBlank)
        } ?: header
    val component = afterPriority.substringBefore(" - ").takeIf { " - " in afterPriority }
    val title = afterPriority.substringAfter(" - ", afterPriority).take(240)
    return RescueIssueSummary(
        title = title,
        component = component,
        fileHint = extractSourceLocation(lines),
        cause = deepestCauseDescription(lines),
    )
}

private fun isThrowableDescription(line: String): Boolean {
    val description = line.removePrefix("Caused by:").trim()
    return !description.contains("FATAL EXCEPTION:", ignoreCase = true) &&
        !description.startsWith("at ") &&
        (description.contains("Exception:") || description.contains("Error:") ||
            description.endsWith("Exception") || description.endsWith("Error"))
}

private fun deepestCauseDescription(lines: List<String>): String? =
    lines.lastOrNull { it.startsWith("Caused by:") }
        ?.removePrefix("Caused by:")?.trim()?.take(240)

private fun extractSourceLocation(lines: List<String>): String? {
    // A wrapper exception often points at Media3. The deepest cause's first app frame is
    // usually the most useful source location; fall back to the first Cubic frame overall.
    val deepestCauseIndex = lines.indexOfLast { it.startsWith("Caused by:") }
    val preferred = if (deepestCauseIndex >= 0) lines.drop(deepestCauseIndex) else lines
    fun ownSource(candidate: List<String>): String? = candidate.firstNotNullOfOrNull { line ->
        if (!line.startsWith("at app.it.fast4x.") &&
            !line.startsWith("at app.kreate.") &&
            !line.startsWith("at app.cubic.") &&
            !line.startsWith("at it.fast4x.")) return@firstNotNullOfOrNull null
        sourceLocationPattern.find(line)?.let { "${it.groupValues[1]}:${it.groupValues[2]}" }
    }
    return ownSource(preferred) ?: ownSource(lines)
}

private fun isErrorLine(line: String): Boolean {
    return line.contains(" ERROR:", true) ||
        line.contains(" WARN:", true) ||
        line.contains("PlaybackException", true) ||
        line.contains("failed", true)
}

private fun isPlaybackFailureLine(line: String): Boolean {
    val header = line.substringBefore('\n')
    return isErrorLine(header) && (
        header.contains("onPlayerError", true) ||
            header.contains("Playback error shown", true) ||
            header.contains("Innertube playback failed", true) ||
            header.contains("Stream resolution failed", true) ||
            header.contains("Online radio stream failed", true) ||
            header.contains("no playable clients", true) ||
            header.contains("outcome=FAILED", true) ||
            header.contains("Source error", true)
        )
}

private fun isPlaybackSignalLine(line: String): Boolean {
    return line.contains("onAudioFocusChange", true) ||
        line.contains("Audio focus", true) ||
        line.contains("onTaskRemoved", true) ||
        line.contains("onDestroy called", true) ||
        line.contains("restartForegroundOrStop", true) ||
        line.contains("Media data removed", true) ||
        line.contains("Media player removed", true) ||
        line.contains("notification removed", true)
}

private fun entryColor(entry: String): Color {
    return when {
        entry.contains("ERROR", true) || entry.contains("failed", true) || entry.contains("Exception", true) -> Color(0xFFE57373)
        entry.contains("WARN", true) || entry.contains("LOST", true) -> Color(0xFFFFB74D)
        entry.contains("Audio focus", true) || entry.contains("onTaskRemoved", true) -> Color(0xFF4DD0E1)
        else -> Color(0xFFECEFF1)
    }
}
