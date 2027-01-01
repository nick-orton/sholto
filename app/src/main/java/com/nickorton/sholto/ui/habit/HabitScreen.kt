package com.nickorton.sholto.ui.habit

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nickorton.sholto.R
import com.nickorton.sholto.data.HabitStorageState
import com.nickorton.sholto.ui.theme.ChromeSurface
import com.nickorton.sholto.ui.theme.OnPhaseLight
import com.nickorton.sholto.ui.theme.PhaseGreen
import com.nickorton.sholto.ui.theme.PhaseRed
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH_FORMAT = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())
private val DAY_SHEET_FORMAT = DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.getDefault())
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())
private val WEEKDAYS = listOf("S", "M", "T", "W", "T", "F", "S")

/**
 * Full habit-tracking screen matching the approved design: summary stat cards,
 * year progress bar, interactive month calendar grid (Sunday-first), Day Editor
 * bottom sheet, and the CSV storage footer card.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitScreen(
    state: HabitUiState,
    onBack: () -> Unit,
    onSaveDay: (date: LocalDate, done: Boolean, note: String) -> Unit,
    onCreateFile: () -> Unit,
    onOpenFile: () -> Unit,
    onShareFile: (Uri) -> Unit,
    modifier: Modifier = Modifier,
) {
    var displayedMonthKey by rememberSaveable { mutableStateOf(YearMonth.from(state.today).toString()) }
    val displayedMonth = remember(displayedMonthKey) { YearMonth.parse(displayedMonthKey) }
    var editingDateIso by rememberSaveable { mutableStateOf<String?>(null) }
    val editingDate = remember(editingDateIso) { editingDateIso?.let(LocalDate::parse) }

    val stats = state.stats
    val doneDates = remember(state.storage) { state.log.doneDates() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.habit_title),
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.storage is HabitStorageState.Error) {
                ErrorBanner(error = state.storage, onOpenFile = onOpenFile)
            }

            if (state.storage is HabitStorageState.Unlinked) {
                UnlinkedCard(
                    onCreateFile = onCreateFile,
                    onOpenFile = onOpenFile,
                )
            }

            StatsRow(
                currentStreak = stats.currentStreak,
                longestStreak = stats.longestStreak,
                yearDone = stats.yearDone,
                yearDays = stats.yearDays,
                goalYear = stats.goalYear,
            )

            YearProgressBar(
                progress = stats.yearProgress,
                percent = stats.yearPercent,
                goalYear = stats.goalYear,
            )

            MonthCalendarCard(
                month = displayedMonth,
                today = state.today,
                doneDates = doneDates,
                interactive = state.storage is HabitStorageState.Loaded,
                onPrevMonth = { displayedMonthKey = displayedMonth.minusMonths(1).toString() },
                onNextMonth = { displayedMonthKey = displayedMonth.plusMonths(1).toString() },
                onDayClick = { date -> editingDateIso = date.toString() },
            )

            Text(
                text = stringResource(R.string.habit_tap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.storage !is HabitStorageState.Unlinked) {
                StorageFooterCard(
                    storage = state.storage,
                    onChangeFile = onOpenFile,
                    onShareFile = {
                        state.linkedFileUri?.let(onShareFile)
                    },
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }

    if (editingDate != null) {
        val existing = state.entryFor(editingDate)
        DayEditorSheet(
            date = editingDate,
            initialDone = existing?.done == true,
            initialNote = existing?.note.orEmpty(),
            onDismiss = { editingDateIso = null },
            onSave = { done, note ->
                onSaveDay(editingDate, done, note)
                editingDateIso = null
            },
        )
    }
}

@Composable
private fun ErrorBanner(
    error: HabitStorageState.Error,
    onOpenFile: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = PhaseRed.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, PhaseRed.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text =
                    if (error.isParseError) {
                        stringResource(R.string.habit_parse_error_banner, error.message)
                    } else {
                        stringResource(R.string.habit_io_error_banner, error.message)
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedButton(onClick = onOpenFile) {
                Text(stringResource(R.string.habit_change_file))
            }
        }
    }
}

@Composable
private fun UnlinkedCard(
    onCreateFile: () -> Unit,
    onOpenFile: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ChromeSurface,
        border = BorderStroke(1.dp, PhaseGreen.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = stringResource(R.string.habit_unlinked_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.habit_unlinked_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onCreateFile,
                    colors = ButtonDefaults.buttonColors(containerColor = PhaseGreen, contentColor = OnPhaseLight),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.habit_create_file), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenFile,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.habit_open_file), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun StatsRow(
    currentStreak: Int,
    longestStreak: Int,
    yearDone: Int,
    yearDays: Int,
    goalYear: Int,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatCard(
            value = currentStreak.toString(),
            label = stringResource(R.string.habit_current_streak),
            valueColor = PhaseGreen,
            modifier = Modifier.weight(1f),
        )
        StatCard(
            value = longestStreak.toString(),
            label = stringResource(R.string.habit_longest_streak),
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        StatCard(
            value = "$yearDone / $yearDays",
            label = stringResource(R.string.habit_year_goal, goalYear),
            valueColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatCard(
    value: String,
    label: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChromeSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun YearProgressBar(
    progress: Float,
    percent: Double,
    goalYear: Int,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LinearProgressIndicator(
            progress = { progress },
            color = PhaseGreen,
            trackColor = ChromeSurface,
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
        )
        Text(
            text = stringResource(R.string.habit_year_progress, percent, goalYear),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun MonthCalendarCard(
    month: YearMonth,
    today: LocalDate,
    doneDates: Set<LocalDate>,
    interactive: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onDayClick: (LocalDate) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ChromeSurface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(onClick = onPrevMonth) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_left),
                        contentDescription = stringResource(R.string.habit_prev_month),
                    )
                }
                Text(
                    text = month.format(MONTH_FORMAT),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                IconButton(onClick = onNextMonth) {
                    Icon(
                        painter = painterResource(R.drawable.ic_chevron_right),
                        contentDescription = stringResource(R.string.habit_next_month),
                    )
                }
            }

            Row(Modifier.fillMaxWidth()) {
                WEEKDAYS.forEach { day ->
                    Text(
                        text = day,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            val firstOfMonth = month.atDay(1)
            // Sunday = 0 .. Saturday = 6
            val leadingEmpty = firstOfMonth.dayOfWeek.value % 7
            val daysInMonth = month.lengthOfMonth()
            val totalCells = leadingEmpty + daysInMonth
            val rows = (totalCells + 6) / 7

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (row in 0 until rows) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNumber = cellIndex - leadingEmpty + 1
                            if (dayNumber in 1..daysInMonth) {
                                val date = month.atDay(dayNumber)
                                val isFuture = date.isAfter(today)
                                val isToday = date == today
                                val isDone = date in doneDates
                                CalendarDayCell(
                                    dayNumber = dayNumber,
                                    isDone = isDone,
                                    isToday = isToday,
                                    isFuture = isFuture,
                                    enabled = interactive && !isFuture,
                                    onClick = { onDayClick(date) },
                                    modifier = Modifier.weight(1f),
                                )
                            } else {
                                Spacer(Modifier.weight(1f).aspectRatio(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isDone: Boolean,
    isToday: Boolean,
    isFuture: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor =
        when {
            isDone -> PhaseGreen
            else -> Color.Transparent
        }
    val textColor =
        when {
            isDone -> OnPhaseLight
            isFuture -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.onSurface
        }
    val border =
        when {
            isToday -> BorderStroke(2.dp, Color.White)
            else -> null
        }

    val stateLabel =
        when {
            isDone -> stringResource(R.string.habit_done)
            isFuture -> ""
            else -> stringResource(R.string.habit_not_done)
        }
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(CircleShape)
                .then(if (border != null) Modifier.border(border, CircleShape) else Modifier)
                .background(bgColor)
                .clickable(enabled = enabled, onClick = onClick)
                .semantics {
                    contentDescription = "$dayNumber $stateLabel".trim()
                },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = dayNumber.toString(),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (isDone || isToday) FontWeight.Bold else FontWeight.Normal,
                color = textColor,
                lineHeight = 16.sp,
            )
            if (isDone) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    tint = OnPhaseLight,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

@Composable
private fun StorageFooterCard(
    storage: HabitStorageState,
    onChangeFile: () -> Unit,
    onShareFile: () -> Unit,
) {
    val fileName =
        when (storage) {
            is HabitStorageState.Loaded -> storage.fileName
            is HabitStorageState.Error -> storage.fileName ?: stringResource(R.string.habit_no_file)
            HabitStorageState.Unlinked -> stringResource(R.string.habit_no_file)
        }
    val subtitle =
        when (storage) {
            is HabitStorageState.Loaded -> {
                val saved = storage.lastSavedAtMs
                if (saved == null) {
                    stringResource(R.string.habit_linked_file)
                } else {
                    val elapsedMs = System.currentTimeMillis() - saved
                    if (elapsedMs < 60_000L) {
                        stringResource(R.string.habit_saved_just_now)
                    } else {
                        val timeStr = Instant.ofEpochMilli(saved).atZone(ZoneId.systemDefault()).format(TIME_FORMAT)
                        stringResource(R.string.habit_saved_at, timeStr)
                    }
                }
            }

            is HabitStorageState.Error -> {
                stringResource(R.string.habit_file_status_error)
            }

            HabitStorageState.Unlinked -> {
                stringResource(R.string.habit_no_file)
            }
        }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ChromeSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_description),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            OutlinedButton(
                onClick = onChangeFile,
                modifier = Modifier.height(36.dp),
                contentPadding =
                    androidx.compose.foundation.layout
                        .PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            ) {
                Text(stringResource(R.string.habit_change_file), style = MaterialTheme.typography.labelMedium)
            }
            if (storage is HabitStorageState.Loaded) {
                OutlinedButton(
                    onClick = onShareFile,
                    modifier = Modifier.height(36.dp),
                    contentPadding =
                        androidx.compose.foundation.layout
                            .PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                ) {
                    Text(stringResource(R.string.habit_share_file), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayEditorSheet(
    date: LocalDate,
    initialDone: Boolean,
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (done: Boolean, note: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var done by rememberSaveable(date) { mutableStateOf(initialDone) }
    var note by rememberSaveable(date) { mutableStateOf(initialNote) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ChromeSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = date.format(DAY_SHEET_FORMAT),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.habit_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.habit_close),
                    )
                }
            }

            Surface(
                onClick = { done = !done },
                shape = RoundedCornerShape(20.dp),
                color = if (done) PhaseGreen else Color.White.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth().height(64.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Spacer(Modifier.weight(1f))
                    if (done) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = OnPhaseLight,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = stringResource(if (done) R.string.habit_done else R.string.habit_not_done),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (done) OnPhaseLight else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.weight(1f))
                    Switch(
                        checked = done,
                        onCheckedChange = { done = it },
                        colors =
                            SwitchDefaults.colors(
                                checkedThumbColor = OnPhaseLight,
                                checkedTrackColor = Color.White.copy(alpha = 0.25f),
                            ),
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.habit_note_label)) },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = { onSave(done, note) },
                    colors = ButtonDefaults.buttonColors(containerColor = PhaseGreen, contentColor = OnPhaseLight),
                    modifier = Modifier.weight(1f).height(52.dp),
                ) {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
