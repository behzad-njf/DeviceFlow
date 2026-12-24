package ir.behzaaad.deviceflow.agent.ui.security

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.security.LauncherVisibility
import ir.behzaaad.deviceflow.agent.ui.components.BannerTone
import ir.behzaaad.deviceflow.agent.ui.components.ConfirmDialog
import ir.behzaaad.deviceflow.agent.ui.components.DangerOutlinedButton
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.DfTopBar
import ir.behzaaad.deviceflow.agent.ui.components.InfoBanner
import ir.behzaaad.deviceflow.agent.ui.components.PrimaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SecondaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SectionCard
import ir.behzaaad.deviceflow.agent.ui.components.StatusBadge
import ir.behzaaad.deviceflow.agent.ui.components.StatusTone
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme

private enum class SecurityConfirmAction { HideLauncher, ClearPasscode }

@Composable
fun SecuritySettingsScreen(
    onLocked: () -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { AgentPreferences(context) }
    var launcherHidden by remember { mutableStateOf(prefs.launcherHidden) }
    var passcodeSet by remember { mutableStateOf(prefs.passcodeSet) }
    var dialerCode by remember { mutableStateOf(prefs.dialerCode) }
    var dialerDraft by rememberSaveable { mutableStateOf(prefs.dialerCode) }
    var currentPin by rememberSaveable { mutableStateOf("") }
    var newPin by rememberSaveable { mutableStateOf("") }
    var confirmPin by rememberSaveable { mutableStateOf("") }
    var passcodeVisible by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmAction by remember { mutableStateOf<SecurityConfirmAction?>(null) }

    fun clearFeedback() {
        error = null
        message = null
    }

    fun refresh() {
        launcherHidden = prefs.launcherHidden
        passcodeSet = prefs.passcodeSet
        dialerCode = prefs.dialerCode
        dialerDraft = prefs.dialerCode
    }

    fun hideLauncher() {
        clearFeedback()
        prefs.launcherHidden = true
        LauncherVisibility.setHidden(context, true)
        refresh()
        message = context.getString(
            R.string.security_launcher_hidden_msg,
            prefs.dialerCode,
        )
    }

    fun showLauncher() {
        clearFeedback()
        prefs.launcherHidden = false
        LauncherVisibility.setHidden(context, false)
        refresh()
        message = context.getString(R.string.security_launcher_shown_msg)
    }

    fun saveDialerCode() {
        clearFeedback()
        if (!prefs.setDialerCode(dialerDraft)) {
            error = context.getString(R.string.security_dialer_invalid)
            return
        }
        dialerCode = prefs.dialerCode
        dialerDraft = dialerCode
        message = context.getString(R.string.security_dialer_saved, dialerCode)
    }

    fun submitPasscode() {
        clearFeedback()
        if (passcodeSet && !prefs.verifyPasscode(currentPin)) {
            error = context.getString(R.string.lock_wrong)
            return
        }
        if (newPin != confirmPin) {
            error = context.getString(R.string.security_pin_mismatch)
            return
        }
        if (!prefs.setPasscode(newPin)) {
            error = context.getString(R.string.security_pin_invalid)
            return
        }
        currentPin = ""
        newPin = ""
        confirmPin = ""
        refresh()
        message = context.getString(R.string.security_pin_saved)
        onLocked()
    }

    fun lockNow() {
        clearFeedback()
        prefs.lockUi()
        onLocked()
    }

    fun requestClearPasscode() {
        clearFeedback()
        if (!prefs.verifyPasscode(currentPin)) {
            error = context.getString(R.string.lock_wrong)
            return
        }
        confirmAction = SecurityConfirmAction.ClearPasscode
    }

    fun clearPasscode() {
        clearFeedback()
        prefs.clearPasscode()
        currentPin = ""
        newPin = ""
        confirmPin = ""
        refresh()
        message = context.getString(R.string.security_pin_cleared)
    }

    BackHandler(onBack = onBack)

    Box(modifier = Modifier.fillMaxSize()) {
        SecurityContent(
            launcherHidden = launcherHidden,
            passcodeSet = passcodeSet,
            dialerCode = dialerCode,
            dialerDraft = dialerDraft,
            onDialerDraftChange = { dialerDraft = it },
            currentPin = currentPin,
            onCurrentPinChange = { currentPin = it },
            newPin = newPin,
            onNewPinChange = { newPin = it },
            confirmPin = confirmPin,
            onConfirmPinChange = { confirmPin = it },
            passcodeVisible = passcodeVisible,
            onTogglePasscodeVisible = { passcodeVisible = !passcodeVisible },
            message = message,
            error = error,
            onBack = onBack,
            onSaveDialer = { saveDialerCode() },
            onShowLauncher = { showLauncher() },
            onRequestHideLauncher = { confirmAction = SecurityConfirmAction.HideLauncher },
            onSubmitPasscode = { submitPasscode() },
            onLockNow = { lockNow() },
            onRequestClearPasscode = { requestClearPasscode() },
        )

        when (confirmAction) {
            SecurityConfirmAction.HideLauncher -> ConfirmDialog(
                title = stringResource(R.string.security_confirm_hide_title),
                message = stringResource(R.string.security_confirm_hide_body, prefs.dialerCode),
                confirmLabel = stringResource(R.string.security_confirm_hide_action),
                onConfirm = {
                    confirmAction = null
                    hideLauncher()
                },
                onDismiss = { confirmAction = null },
                destructive = true,
                icon = DfIcons.Apps,
            )
            SecurityConfirmAction.ClearPasscode -> ConfirmDialog(
                title = stringResource(R.string.security_confirm_clear_title),
                message = stringResource(R.string.security_confirm_clear_body),
                confirmLabel = stringResource(R.string.security_confirm_clear_action),
                onConfirm = {
                    confirmAction = null
                    clearPasscode()
                },
                onDismiss = { confirmAction = null },
                destructive = true,
                icon = DfIcons.Key,
            )
            null -> Unit
        }
    }
}

@Composable
private fun SecurityContent(
    launcherHidden: Boolean,
    passcodeSet: Boolean,
    dialerCode: String,
    dialerDraft: String,
    onDialerDraftChange: (String) -> Unit,
    currentPin: String,
    onCurrentPinChange: (String) -> Unit,
    newPin: String,
    onNewPinChange: (String) -> Unit,
    confirmPin: String,
    onConfirmPinChange: (String) -> Unit,
    passcodeVisible: Boolean,
    onTogglePasscodeVisible: () -> Unit,
    message: String?,
    error: String?,
    onBack: () -> Unit,
    onSaveDialer: () -> Unit,
    onShowLauncher: () -> Unit,
    onRequestHideLauncher: () -> Unit,
    onSubmitPasscode: () -> Unit,
    onLockNow: () -> Unit,
    onRequestClearPasscode: () -> Unit,
) {
    val feedbackText = error ?: message
    val feedbackIsError = error != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        DfTopBar(
            title = stringResource(R.string.security_title),
            onBack = onBack,
        )

        AnimatedVisibility(
            visible = feedbackText != null,
            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(150)),
        ) {
            if (feedbackText != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 8.dp),
                ) {
                    InfoBanner(
                        message = feedbackText,
                        tone = if (feedbackIsError) BannerTone.Error else BannerTone.Success,
                        icon = if (feedbackIsError) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.security_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionCard(
                title = stringResource(R.string.security_launcher_title),
                icon = DfIcons.Apps,
            ) {
                Row(
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StatusBadge(
                        label = if (launcherHidden) {
                            stringResource(R.string.security_launcher_hidden)
                        } else {
                            stringResource(R.string.security_launcher_visible)
                        },
                        tone = if (launcherHidden) StatusTone.Info else StatusTone.Neutral,
                    )
                }
                Text(
                    text = stringResource(R.string.security_dialer_hint, dialerCode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = dialerDraft,
                    onValueChange = { value ->
                        if (value.length <= 8 && value.all(Char::isDigit)) {
                            onDialerDraftChange(value)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    label = { Text(stringResource(R.string.security_dialer_code_label)) },
                    leadingIcon = {
                        Icon(
                            imageVector = DfIcons.Dialpad,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    supportingText = {
                        Text(
                            stringResource(
                                R.string.security_dialer_format,
                                dialerDraft.ifBlank { dialerCode },
                            ),
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (dialerDraft != dialerCode && dialerDraft.length in 3..8) {
                                onSaveDialer()
                            }
                        },
                    ),
                )
                SecondaryButton(
                    onClick = onSaveDialer,
                    enabled = dialerDraft != dialerCode && dialerDraft.length in 3..8,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.Filled.Check,
                ) {
                    Text(stringResource(R.string.security_dialer_save))
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 2.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                )
                if (launcherHidden) {
                    PrimaryButton(
                        onClick = onShowLauncher,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = Icons.Filled.Check,
                    ) {
                        Text(stringResource(R.string.security_show_launcher))
                    }
                } else {
                    DangerOutlinedButton(
                        onClick = onRequestHideLauncher,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = DfIcons.VisibilityOff,
                    ) {
                        Text(stringResource(R.string.security_hide_launcher))
                    }
                }
            }

            SectionCard(
                title = stringResource(R.string.security_passcode_title),
                icon = DfIcons.Key,
            ) {
                StatusBadge(
                    label = if (passcodeSet) {
                        stringResource(R.string.security_passcode_on)
                    } else {
                        stringResource(R.string.security_passcode_off)
                    },
                    tone = if (passcodeSet) StatusTone.Success else StatusTone.Neutral,
                )
                Text(
                    text = stringResource(R.string.security_passcode_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (passcodeSet) {
                    PasswordField(
                        value = currentPin,
                        onValueChange = onCurrentPinChange,
                        label = stringResource(R.string.security_current_passcode),
                        visible = passcodeVisible,
                        onToggleVisible = onTogglePasscodeVisible,
                        imeAction = ImeAction.Next,
                    )
                }
                PasswordField(
                    value = newPin,
                    onValueChange = onNewPinChange,
                    label = stringResource(R.string.security_new_passcode),
                    visible = passcodeVisible,
                    onToggleVisible = onTogglePasscodeVisible,
                    imeAction = ImeAction.Next,
                )
                PasswordField(
                    value = confirmPin,
                    onValueChange = onConfirmPinChange,
                    label = stringResource(R.string.security_confirm_passcode),
                    visible = passcodeVisible,
                    onToggleVisible = onTogglePasscodeVisible,
                    imeAction = ImeAction.Done,
                    onDone = onSubmitPasscode,
                )
                PrimaryButton(
                    onClick = onSubmitPasscode,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.Filled.Lock,
                ) {
                    Text(
                        stringResource(
                            if (passcodeSet) {
                                R.string.security_change_passcode
                            } else {
                                R.string.security_set_passcode
                            },
                        ),
                    )
                }
                if (passcodeSet) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                    SecondaryButton(
                        onClick = onLockNow,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = Icons.Filled.Lock,
                    ) {
                        Text(stringResource(R.string.security_lock_now))
                    }
                    DangerOutlinedButton(
                        onClick = onRequestClearPasscode,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = Icons.Filled.Delete,
                    ) {
                        Text(stringResource(R.string.security_clear_passcode))
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisible: () -> Unit,
    modifier: Modifier = Modifier,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            if (input.length <= 8 && input.all(Char::isDigit)) {
                onValueChange(input)
            }
        },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = DfIcons.Key,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingIcon = {
            IconButton(onClick = onToggleVisible) {
                Icon(
                    imageVector = if (visible) DfIcons.VisibilityOff else DfIcons.Visibility,
                    contentDescription = stringResource(
                        if (visible) R.string.security_hide_passcode else R.string.security_show_passcode,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        visualTransformation = if (visible) {
            VisualTransformation.None
        } else {
            PasswordVisualTransformation()
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onDone?.invoke() },
        ),
    )
}

@Preview(name = "Security light", showBackground = true)
@Composable
private fun SecurityPreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        SecurityContent(
            launcherHidden = false,
            passcodeSet = false,
            dialerCode = AgentPreferences.DEFAULT_DIALER_CODE,
            dialerDraft = AgentPreferences.DEFAULT_DIALER_CODE,
            onDialerDraftChange = {},
            currentPin = "",
            onCurrentPinChange = {},
            newPin = "",
            onNewPinChange = {},
            confirmPin = "",
            onConfirmPinChange = {},
            passcodeVisible = false,
            onTogglePasscodeVisible = {},
            message = null,
            error = null,
            onBack = {},
            onSaveDialer = {},
            onShowLauncher = {},
            onRequestHideLauncher = {},
            onSubmitPasscode = {},
            onLockNow = {},
            onRequestClearPasscode = {},
        )
    }
}

@Preview(
    name = "Security dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun SecurityPreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        SecurityContent(
            launcherHidden = true,
            passcodeSet = true,
            dialerCode = AgentPreferences.DEFAULT_DIALER_CODE,
            dialerDraft = AgentPreferences.DEFAULT_DIALER_CODE,
            onDialerDraftChange = {},
            currentPin = "",
            onCurrentPinChange = {},
            newPin = "",
            onNewPinChange = {},
            confirmPin = "",
            onConfirmPinChange = {},
            passcodeVisible = false,
            onTogglePasscodeVisible = {},
            message = null,
            error = null,
            onBack = {},
            onSaveDialer = {},
            onShowLauncher = {},
            onRequestHideLauncher = {},
            onSubmitPasscode = {},
            onLockNow = {},
            onRequestClearPasscode = {},
        )
    }
}
