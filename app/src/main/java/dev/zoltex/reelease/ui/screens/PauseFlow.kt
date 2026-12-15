package dev.zoltex.reelease.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.zoltex.reelease.R
import dev.zoltex.reelease.data.Formats
import dev.zoltex.reelease.data.SECONDS_PER_REEL
import dev.zoltex.reelease.pause.PauseController
import dev.zoltex.reelease.ui.components.ButtonStyle
import dev.zoltex.reelease.ui.components.OneLine
import dev.zoltex.reelease.ui.components.ReeleaseButton
import dev.zoltex.reelease.ui.components.Sheet
import dev.zoltex.reelease.ui.components.SheetActions
import dev.zoltex.reelease.ui.components.SheetBody
import dev.zoltex.reelease.ui.components.Title
import dev.zoltex.reelease.ui.components.pressable
import dev.zoltex.reelease.ui.theme.Palette
import dev.zoltex.reelease.ui.theme.sans
import dev.zoltex.reelease.ui.theme.serif
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val REASON_MAX = 200

@Composable
fun SheetScrim(onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onBack)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Palette.Scrim)
            .pointerInput(Unit) { detectTapGestures {} }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Sheet(Modifier.verticalScroll(rememberScrollState()), content = content)
    }
}

@Composable
fun PauseFlow(
    streakDays: Int,
    authenticate: (onResult: (Boolean) -> Unit) -> Unit,
    onClose: () -> Unit,
    onConfirm: (minutes: Int, reason: String) -> Unit,
) {
    var step by rememberSaveable { mutableIntStateOf(7) }
    var reason by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableIntStateOf(PauseController.durations.first()) }
    SheetScrim(onBack = onClose) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
            label = "pause-step",
        ) { current ->
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (current) {
                    7 -> SureStep(streakDays, onClose) { step = 8 }
                    8 -> ReasonStep(reason, { reason = it }, onClose) { step = 9 }
                    9 -> DurationStep(minutes, { minutes = it }, onClose) { step = 10 }
                    else -> LastChanceStep(reason.trim(), minutes, authenticate, onClose) { onConfirm(minutes, reason.trim()) }
                }
            }
        }
    }
}

@Composable
private fun SureStep(streakDays: Int, onKeep: () -> Unit, onDisable: () -> Unit) {
    Title(stringResource(R.string.pause_sure_title), size = 28)
    SheetBody(pluralStringResource(R.plurals.pause_sure_body, streakDays, streakDays))
    SheetActions {
        ReeleaseButton(stringResource(R.string.pause_sure_keep), onKeep)
        ReeleaseButton(stringResource(R.string.pause_sure_disable), onDisable, style = ButtonStyle.Link)
    }
}

@Composable
private fun ReasonStep(reason: String, onReason: (String) -> Unit, onCancel: () -> Unit, onContinue: () -> Unit) {
    val length = reason.trim().length
    val ready = length >= PauseController.MIN_REASON_LENGTH
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(18.dp)
    Title(stringResource(R.string.pause_why_title), size = 28)
    val state = rememberTextFieldState(reason)
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect(onReason)
    }
    BasicTextField(
        state = state,
        inputTransformation = InputTransformation.maxLengthTrim(REASON_MAX),
        textStyle = sans(16, FontWeight.SemiBold, lineHeight = 1.5f),
        cursorBrush = SolidColor(Palette.Cream),
        interactionSource = interaction,
        modifier = Modifier.fillMaxWidth(),
        decorator = TextFieldDecorator { field ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp)
                    .clip(shape)
                    .background(Palette.Bg)
                    .border(1.dp, if (focused) Palette.TextSoft else Palette.Line, shape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (state.text.isEmpty()) {
                    Text(stringResource(R.string.pause_why_hint), style = sans(16, FontWeight.SemiBold, Palette.Placeholder, lineHeight = 1.5f))
                }
                field()
            }
        },
    )
    Text(
        stringResource(R.string.pause_why_counter, minOf(length, PauseController.MIN_REASON_LENGTH), PauseController.MIN_REASON_LENGTH),
        Modifier.fillMaxWidth(),
        style = sans(13, FontWeight.SemiBold, Palette.TextSecondary),
        textAlign = TextAlign.End,
    )
    SheetActions {
        ReeleaseButton(
            stringResource(R.string.action_continue),
            onContinue,
            style = if (ready) ButtonStyle.Primary else ButtonStyle.Quiet,
            enabled = ready,
        )
        ReeleaseButton(stringResource(R.string.action_cancel), onCancel, style = ButtonStyle.Link)
    }
}

@Composable
private fun DurationStep(minutes: Int, onMinutes: (Int) -> Unit, onCancel: () -> Unit, onContinue: () -> Unit) {
    val context = LocalContext.current
    Title(stringResource(R.string.pause_duration_title), size = 28)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PauseController.durations.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { option ->
                    val on = option == minutes
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(64.dp)
                            .clip(shape)
                            .background(if (on) Palette.SurfaceActive else Palette.Bg)
                            .border(1.dp, if (on) Palette.Cream else Palette.Line, shape)
                            .pressable(role = Role.RadioButton) { onMinutes(option) },
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        OneLine(Formats.pauseLength(context, option), serif(20), 20)
                        OneLine(
                            pluralStringResource(R.plurals.pause_duration_reels, option * 60 / SECONDS_PER_REEL, option * 60 / SECONDS_PER_REEL),
                            sans(13, FontWeight.SemiBold, Palette.TextSecondary),
                            13,
                            Modifier.padding(top = 1.dp),
                        )
                    }
                }
            }
        }
    }
    SheetActions {
        ReeleaseButton(stringResource(R.string.action_continue), onContinue, style = ButtonStyle.Quiet)
        ReeleaseButton(stringResource(R.string.action_cancel), onCancel, style = ButtonStyle.Link)
    }
}

@Composable
private fun LastChanceStep(
    reason: String,
    minutes: Int,
    authenticate: (onResult: (Boolean) -> Unit) -> Unit,
    onKeep: () -> Unit,
    onConfirm: () -> Unit,
) {
    Title(stringResource(R.string.pause_last_title), size = 28)
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(2.dp).fillMaxHeight().background(Palette.TextSoft))
        Text(
            stringResource(R.string.pause_last_quote, reason),
            Modifier.padding(start = 14.dp, top = 2.dp, bottom = 2.dp),
            style = serif(17, FontWeight.Medium, lineHeight = 1.35f),
        )
    }
    SheetBody(pluralStringResource(R.plurals.pause_last_body, minutes, minutes))
    SheetActions {
        ReeleaseButton(stringResource(R.string.pause_last_keep), onKeep)
        HoldButton(authenticate, onConfirm)
    }
}

@Composable
private fun HoldButton(authenticate: (onResult: (Boolean) -> Unit) -> Unit, onComplete: () -> Unit) {
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var held by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(18.dp)
    LaunchedEffect(held) {
        if (!held) return@LaunchedEffect
        authenticate { confirmed ->
            if (confirmed) {
                done = true
            } else {
                held = false
                scope.launch { progress.snapTo(0f) }
            }
        }
    }
    LaunchedEffect(done) {
        if (done) {
            delay(700)
            onComplete()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(shape)
            .background(Palette.Bg)
            .border(1.dp, Palette.Line, shape)
            .semantics { role = Role.Button }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown().consume()
                    if (held || done) return@awaitEachGesture
                    val fill: Job = scope.launch {
                        progress.animateTo(1f, tween(durationMillis = 5000, easing = LinearEasing))
                        held = true
                    }
                    do {
                        val event = awaitPointerEvent()
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    if (!held) {
                        fill.cancel()
                        scope.launch { progress.snapTo(0f) }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .fillMaxWidth(progress.value)
                .background(Palette.HoldFill),
        )
        OneLine(
            stringResource(if (done) R.string.pause_last_done else R.string.pause_last_hold),
            sans(14, FontWeight.Bold, Palette.TextSecondary),
            14,
            Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
fun NotificationAskSheet(onAllow: () -> Unit, onLater: () -> Unit) {
    SheetScrim(onBack = onLater) {
        Title(stringResource(R.string.notify_ask_title), size = 28)
        SheetBody(stringResource(R.string.notify_ask_body))
        SheetActions {
            ReeleaseButton(stringResource(R.string.notify_ask_allow), onAllow)
            ReeleaseButton(stringResource(R.string.notify_ask_later), onLater, style = ButtonStyle.Link)
        }
    }
}
