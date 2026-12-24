package ir.behzaaad.deviceflow.agent.ui.lock

import android.animation.ValueAnimator
import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.ui.components.BannerTone
import ir.behzaaad.deviceflow.agent.ui.components.BrandMark
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.InfoBanner
import ir.behzaaad.deviceflow.agent.ui.components.PinKeypad
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val MAX_PIN = 8

@Composable
fun LockScreen(
    prefs: AgentPreferences,
    onUnlocked: () -> Unit,
) {
    var pin by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()

    fun shakeAndClear() {
        error = true
        pin = ""
        scope.launch {
            shake.snapTo(0f)
            if (!ValueAnimator.areAnimatorsEnabled()) return@launch
            listOf(12f, -12f, 8f, -8f, 0f).forEach { target ->
                shake.animateTo(target, tween(40))
            }
        }
    }

    fun tryUnlock() {
        if (pin.length < 4) return
        if (prefs.verifyPasscode(pin)) {
            prefs.unlockUi()
            onUnlocked()
        } else {
            shakeAndClear()
        }
    }

    LockContent(
        pinLength = pin.length,
        error = error,
        shakeX = shake.value,
        onDigit = { digit ->
            if (pin.length < MAX_PIN) {
                error = false
                pin += digit
            }
        },
        onBackspace = {
            if (pin.isNotEmpty()) {
                pin = pin.dropLast(1)
                error = false
            }
        },
        onOk = { tryUnlock() },
    )
}

@Composable
private fun LockContent(
    pinLength: Int,
    error: Boolean,
    shakeX: Float,
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onOk: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    BrandMark(size = 56.dp)
                    Spacer(Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = stringResource(R.string.lock_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.lock_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    val dotsDescription = stringResource(R.string.lock_dots_cd, pinLength)
                    Row(
                        modifier = Modifier
                            .padding(top = 22.dp)
                            .offset { IntOffset(shakeX.roundToInt(), 0) }
                            .semantics { contentDescription = dotsDescription },
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(MAX_PIN) { index ->
                            val filled = index < pinLength
                            val target = when {
                                error -> MaterialTheme.colorScheme.error
                                filled -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.outlineVariant
                            }
                            val dotColor by animateColorAsState(
                                targetValue = target,
                                animationSpec = tween(140),
                                label = "lockDot",
                            )
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                        }
                    }

                    val hintColor by animateColorAsState(
                        targetValue = if (error) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(140),
                        label = "lockHintColor",
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .heightIn(min = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(
                                if (error) R.string.lock_wrong else R.string.lock_enter_hint,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = hintColor,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PinKeypad(
                        onDigit = onDigit,
                        onBackspace = onBackspace,
                        onOk = onOk,
                        okEnabled = pinLength in 4..MAX_PIN,
                    )
                    InfoBanner(
                        message = stringResource(R.string.lock_agent_running),
                        tone = BannerTone.Neutral,
                        icon = DfIcons.ShieldCheck,
                        modifier = Modifier.widthIn(max = 360.dp),
                    )
                }
            }
        }
    }
}

@Preview(name = "Lock light", showBackground = true)
@Composable
private fun LockPreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        LockContent(
            pinLength = 4,
            error = false,
            shakeX = 0f,
            onDigit = {},
            onBackspace = {},
            onOk = {},
        )
    }
}

@Preview(name = "Lock dark error", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun LockPreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        LockContent(
            pinLength = 0,
            error = true,
            shakeX = 0f,
            onDigit = {},
            onBackspace = {},
            onOk = {},
        )
    }
}
