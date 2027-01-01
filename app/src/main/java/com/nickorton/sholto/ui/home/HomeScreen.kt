package com.nickorton.sholto.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nickorton.sholto.R
import com.nickorton.sholto.ui.habit.HabitUiState
import com.nickorton.sholto.ui.theme.ChromeSurface
import com.nickorton.sholto.ui.theme.OnPhaseLight
import com.nickorton.sholto.ui.theme.PhaseGreen
import com.nickorton.sholto.ui.theme.PhaseRed
import com.nickorton.sholto.ui.theme.SegmentLabel
import com.nickorton.sholto.ui.theme.SholtoTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HOME_DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

/** The workout modes available on the home screen. */
enum class WorkoutMode {
    Timer,
    Caller,
    Combined,
}

/** Each mode with its label, in the order the mode selectors show them. */
val workoutModes =
    listOf(
        WorkoutMode.Timer to R.string.mode_timer,
        WorkoutMode.Caller to R.string.mode_caller,
        WorkoutMode.Combined to R.string.mode_combined,
    )

/**
 * Home: the app name, workout mode selector, active preset and summary of the
 * selected mode's settings, a settings gear in the top right, and a big START
 * button filling the lower half (or the right half in landscape).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    presetName: String,
    summary: String,
    onStart: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    mode: WorkoutMode = WorkoutMode.Timer,
    onModeChange: (WorkoutMode) -> Unit = {},
    habitState: HabitUiState? = null,
    onToggleToday: () -> Unit = {},
    onOpenHabits: () -> Unit = {},
) {
    Surface(modifier = modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(24.dp)) {
                val title: @Composable (Modifier) -> Unit = { m ->
                    Column(
                        modifier = m,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge,
                            fontWeight = FontWeight.Black,
                        )
                        val modes = workoutModes
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier.padding(vertical = 12.dp),
                        ) {
                            modes.forEachIndexed { index, (item, label) ->
                                SegmentedButton(
                                    selected = mode == item,
                                    onClick = { onModeChange(item) },
                                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                                ) {
                                    SegmentLabel(stringResource(label))
                                }
                            }
                        }
                        Text(
                            text = presetName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                val start: @Composable (Modifier) -> Unit = { m ->
                    Button(
                        onClick = onStart,
                        modifier = m,
                        shape = RoundedCornerShape(32.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PhaseGreen, contentColor = OnPhaseLight),
                    ) {
                        Text(stringResource(R.string.start), fontSize = 56.sp, fontWeight = FontWeight.Black)
                    }
                }
                val habitStrip: (@Composable (Modifier) -> Unit)? =
                    habitState?.takeIf { it.settings.enabled }?.let { h ->
                        { m ->
                            HabitStrip(
                                state = h,
                                onToggleToday = onToggleToday,
                                onOpenHabits = onOpenHabits,
                                modifier = m,
                            )
                        }
                    }
                if (maxWidth > maxHeight) {
                    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                            title(Modifier.fillMaxWidth().weight(1f))
                            if (habitStrip != null) {
                                habitStrip(Modifier.fillMaxWidth().padding(top = 8.dp))
                            }
                        }
                        // Clear the settings gear in the top-right corner.
                        start(Modifier.weight(1f).fillMaxHeight().padding(top = 40.dp))
                    }
                } else {
                    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        title(Modifier.weight(1.1f).fillMaxWidth())
                        if (habitStrip != null) {
                            habitStrip(Modifier.fillMaxWidth())
                        }
                        start(Modifier.weight(0.75f).fillMaxWidth())
                    }
                }
            }
            IconButton(
                onClick = onSettings,
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(48.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.settings),
                )
            }
        }
    }
}

@Composable
private fun HabitStrip(
    state: HabitUiState,
    onToggleToday: () -> Unit,
    onOpenHabits: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val streak = state.stats.currentStreak
    val headline =
        when {
            !state.isLinked -> stringResource(R.string.habit_title)
            streak == 0 -> stringResource(R.string.habit_streak_zero)
            else -> pluralStringResource(R.plurals.habit_streak_days, streak, streak)
        }
    val subline =
        if (!state.isLinked) {
            stringResource(R.string.habit_link_prompt)
        } else {
            "${stringResource(R.string.habit_subtitle)} · ${state.today.format(HOME_DATE_FORMAT)}"
        }

    Surface(
        onClick = onOpenHabits,
        shape = RoundedCornerShape(20.dp),
        color = ChromeSurface,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_flame),
                contentDescription = null,
                tint = if (state.isLinked && streak > 0) PhaseRed else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subline,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.isLinked) {
                if (state.todayDone) {
                    Button(
                        onClick = onToggleToday,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = PhaseGreen, contentColor = OnPhaseLight),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Text(stringResource(R.string.habit_today_done), style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    OutlinedButton(
                        onClick = onToggleToday,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp),
                    ) {
                        Text(stringResource(R.string.habit_today), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            IconButton(
                onClick = onOpenHabits,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_calendar),
                    contentDescription = stringResource(R.string.habit_open_calendar),
                )
            }
        }
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    SholtoTheme {
        HomeScreen(
            presetName = "Pro",
            summary = "3:00 × 12 · 1:00 rest",
            onStart = {},
            onSettings = {},
        )
    }
}
