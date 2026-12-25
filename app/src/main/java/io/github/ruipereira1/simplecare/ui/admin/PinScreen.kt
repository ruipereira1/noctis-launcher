package io.github.ruipereira1.simplecare.ui.admin

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.ruipereira1.simplecare.R
import io.github.ruipereira1.simplecare.domain.PinRules
import io.github.ruipereira1.simplecare.ui.BigButton
import io.github.ruipereira1.simplecare.ui.LauncherViewModel
import io.github.ruipereira1.simplecare.ui.Page
import io.github.ruipereira1.simplecare.ui.PinError
import io.github.ruipereira1.simplecare.ui.PinStage
import io.github.ruipereira1.simplecare.ui.PinState
import kotlinx.coroutines.delay

@Composable
fun PinScreen(state: PinState, viewModel: LauncherViewModel) {
    val title = when (state.stage) {
        PinStage.ENTER -> R.string.pin_enter
        PinStage.CREATE -> R.string.pin_create
        PinStage.CONFIRM -> R.string.pin_confirm
        PinStage.SHOW_RECOVERY, PinStage.ENTER_RECOVERY -> R.string.recovery_title
    }
    Page(stringResource(title), viewModel::back, showBack = state.stage != PinStage.SHOW_RECOVERY) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.stage) {
                PinStage.SHOW_RECOVERY -> ShowRecovery(state.recoveryCode, viewModel::recoverySaved)
                PinStage.ENTER_RECOVERY -> EnterRecovery(state, viewModel::submitRecovery)
                else -> PinPad(state, viewModel)
            }
        }
    }
}

@Composable
private fun PinPad(state: PinState, viewModel: LauncherViewModel) {
    val waitSeconds by produceState(0L, state.lockedUntil) {
        while (true) {
            val left = state.lockedUntil - SystemClock.elapsedRealtime()
            value = if (left > 0) (left + 999) / 1000 else 0
            if (left <= 0) break
            delay(500)
        }
    }
    val enabled = waitSeconds == 0L && !state.busy

    if (state.stage == PinStage.CREATE) Hint(stringResource(R.string.pin_create_hint))
    Dots(state.digits.length)
    Message(state.error, waitSeconds)

    listOf("123", "456", "789").forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { digit -> Key(digit.toString(), enabled, Modifier.weight(1f)) { viewModel.addDigit(digit) } }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f))
        Key("0", enabled, Modifier.weight(1f)) { viewModel.addDigit('0') }
        Key(stringResource(R.string.erase), enabled, Modifier.weight(1f), small = true, onClick = viewModel::eraseDigit)
    }
    if (state.stage == PinStage.ENTER) {
        TextButton(onClick = viewModel::forgotPin, enabled = !state.busy) {
            Text(stringResource(R.string.pin_forgot), fontSize = 18.sp)
        }
    }
}

@Composable
private fun Key(
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    small: Boolean = false,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        color = if (enabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,
        shadowElevation = 1.dp,
        modifier = modifier.height(76.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, fontSize = if (small) 17.sp else 30.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun Dots(count: Int) {
    val description = stringResource(R.string.pin_digits, count)
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
    ) {
        repeat(PinRules.LENGTH) { index ->
            val base = Modifier.size(20.dp).clip(CircleShape)
            Box(if (index < count) base.background(color) else base.border(2.dp, color, CircleShape))
        }
    }
}

@Composable
private fun Message(error: PinError?, waitSeconds: Long) {
    val text = when {
        waitSeconds > 0 -> stringResource(R.string.pin_locked, waitSeconds.toInt())
        error == PinError.WRONG -> stringResource(R.string.pin_wrong)
        error == PinError.WEAK -> stringResource(R.string.pin_weak)
        error == PinError.MISMATCH -> stringResource(R.string.pin_mismatch)
        error == PinError.RECOVERY_WRONG -> stringResource(R.string.recovery_wrong)
        else -> ""
    }
    Text(
        text = text,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier.fillMaxWidth().heightIn(min = 24.dp).semantics { liveRegion = LiveRegionMode.Polite },
    )
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 18.sp, lineHeight = 25.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ShowRecovery(code: String, onSaved: () -> Unit) {
    Hint(stringResource(R.string.recovery_show_hint))
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
        Text(
            text = code,
            fontSize = 26.sp,
            lineHeight = 34.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 8.dp),
        )
    }
    BigButton(stringResource(R.string.recovery_saved), onSaved)
}

@Composable
private fun EnterRecovery(state: PinState, onSubmit: (String) -> Unit) {
    var code by remember { mutableStateOf("") }
    Hint(stringResource(R.string.recovery_enter_hint))
    OutlinedTextField(
        value = code,
        onValueChange = { code = it.take(20) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    Message(state.error, 0)
    BigButton(
        text = stringResource(R.string.recovery_continue),
        onClick = { onSubmit(code) },
        enabled = code.isNotBlank() && !state.busy,
    )
}
