package ir.behzaaad.deviceflow.agent.ui.pairing

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import ir.behzaaad.deviceflow.agent.BuildConfig
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.data.DeviceFlowApi
import ir.behzaaad.deviceflow.agent.device.DeviceHealth
import ir.behzaaad.deviceflow.agent.service.AgentService
import ir.behzaaad.deviceflow.agent.ui.components.AppCard
import ir.behzaaad.deviceflow.agent.ui.components.BrandMark
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.InfoBanner
import ir.behzaaad.deviceflow.agent.ui.components.BannerTone
import ir.behzaaad.deviceflow.agent.ui.components.PrimaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SecondaryButton
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun PairingScreen(
    canRequestPermissions: Boolean = true,
    onPaired: () -> Unit = {},
    onOpenPermissions: () -> Unit = {},
    onOpenHelp: () -> Unit = {},
) {
    val context = LocalContext.current
    val prefs = remember { AgentPreferences(context) }
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var serverUrl by rememberSaveable {
        mutableStateOf(
            prefs.serverUrl.removeSuffix("/api/v1")
                .ifBlank { AgentPreferences.DEFAULT_SERVER_URL.removeSuffix("/api/v1") },
        )
    }
    var pairingCode by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { }

    LaunchedEffect(canRequestPermissions) {
        if (!canRequestPermissions) return@LaunchedEffect
        val needed = buildList {
            add(Manifest.permission.SEND_SMS)
            add(Manifest.permission.RECEIVE_SMS)
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.READ_PHONE_STATE)
            add(Manifest.permission.READ_PHONE_NUMBERS)
            add(Manifest.permission.CALL_PHONE)
            add(Manifest.permission.READ_CONTACTS)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.filter {
            androidx.core.content.ContextCompat.checkSelfPermission(context, it) !=
                PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    val canSubmit = !busy && serverUrl.isNotBlank() && pairingCode.isNotBlank()

    val submitPairing: () -> Unit = {
        if (!busy && pairingCode.isNotBlank() && serverUrl.isNotBlank()) {
            focusManager.clearFocus()
            busy = true
            error = null
            scope.launch {
                try {
                    val apiBase = normalizeApiBase(serverUrl)
                    if (!BuildConfig.DEBUG && apiBase.startsWith("http://")) {
                        error = context.getString(R.string.pairing_https_required)
                    } else {
                        prefs.serverUrl = apiBase
                        val api = DeviceFlowApi(apiBase)
                        val snapshot = DeviceHealth.snapshot(context)
                        val info = JSONObject()
                            .put("agent_version", BuildConfig.VERSION_NAME)
                            .put("model", Build.MODEL)
                            .put("manufacturer", Build.MANUFACTURER)
                            .put("android_version", Build.VERSION.RELEASE)
                            .put("sims", snapshot.toHeartbeatExtras().getJSONArray("sims"))
                            .put("capabilities", JSONArray(AgentService.AGENT_CAPABILITIES))
                        val result = withContext(Dispatchers.IO) {
                            api.pair(pairingCode.trim(), info)
                        }
                        prefs.deviceToken = result.getString("device_token")
                        prefs.deviceId = result.getString("device_id")
                        prefs.deviceName = result.optString("name")
                        AgentService.start(context)
                        onPaired()
                    }
                } catch (ex: Exception) {
                    error = context.getString(
                        R.string.pairing_failed,
                        ex.message ?: context.getString(R.string.pairing_unknown_error),
                    )
                } finally {
                    busy = false
                }
            }
        }
    }

    PairingContent(
        serverUrl = serverUrl,
        onServerUrlChange = {
            serverUrl = it
            error = null
        },
        pairingCode = pairingCode,
        onPairingCodeChange = {
            pairingCode = it
            error = null
        },
        busy = busy,
        error = error,
        canSubmit = canSubmit,
        showHttpsNote = !BuildConfig.DEBUG,
        versionName = BuildConfig.VERSION_NAME,
        onPair = submitPairing,
        onOpenPermissions = onOpenPermissions,
        onOpenHelp = onOpenHelp,
    )
}

@Composable
private fun PairingContent(
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    pairingCode: String,
    onPairingCodeChange: (String) -> Unit,
    busy: Boolean,
    error: String?,
    canSubmit: Boolean,
    showHttpsNote: Boolean,
    versionName: String,
    onPair: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenHelp: () -> Unit,
) {
    val codeFocusRequester = remember { FocusRequester() }
    val httpsRequired = stringResource(R.string.pairing_https_required)
    val serverIsError = error == httpsRequired

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            )
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(top = 24.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrandMark(size = 68.dp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.pairing_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.pairing_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                InfoBanner(
                    message = stringResource(R.string.pairing_step_hint),
                    tone = BannerTone.Info,
                    icon = DfIcons.FlowMark,
                )

                AppCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = onServerUrlChange,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(stringResource(R.string.server_url)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = DfIcons.Link,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            supportingText = {
                                Text(stringResource(R.string.pairing_server_url_hint))
                            },
                            isError = serverIsError,
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            enabled = !busy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { codeFocusRequester.requestFocus() },
                            ),
                        )
                        OutlinedTextField(
                            value = pairingCode,
                            onValueChange = onPairingCodeChange,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(codeFocusRequester),
                            label = { Text(stringResource(R.string.pairing_code)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = DfIcons.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            supportingText = {
                                Text(stringResource(R.string.pairing_code_hint))
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            enabled = !busy,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Text,
                                imeAction = ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { if (canSubmit) onPair() },
                            ),
                        )

                        AnimatedVisibility(
                            visible = error != null,
                            enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                            exit = fadeOut(tween(120)) + shrinkVertically(tween(150)),
                        ) {
                            val currentError = error
                            if (currentError != null) {
                                InfoBanner(
                                    message = currentError,
                                    tone = BannerTone.Error,
                                    icon = Icons.Filled.Warning,
                                )
                            }
                        }

                        PrimaryButton(
                            onClick = onPair,
                            enabled = canSubmit,
                            loading = busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (busy) {
                                    stringResource(R.string.pairing_in_progress)
                                } else {
                                    stringResource(R.string.pair_action)
                                },
                            )
                        }

                        if (showHttpsNote) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp),
                                )
                                Spacer(Modifier.size(6.dp))
                                Text(
                                    text = stringResource(R.string.pairing_security_note),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SecondaryButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = DfIcons.ShieldCheck,
                    ) {
                        Text(stringResource(R.string.nav_permissions))
                    }
                    SecondaryButton(
                        onClick = onOpenHelp,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = DfIcons.Book,
                    ) {
                        Text(stringResource(R.string.nav_help))
                    }
                }

                Text(
                    text = stringResource(R.string.pairing_version, versionName),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun normalizeApiBase(raw: String): String {
    val trimmed = raw.trim().trimEnd('/')
    return if (trimmed.endsWith("/api/v1")) trimmed else "$trimmed/api/v1"
}

@Preview(name = "Pairing light", showBackground = true)
@Composable
private fun PairingPreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        PairingContent(
            serverUrl = "https://sms.example.com",
            onServerUrlChange = {},
            pairingCode = "",
            onPairingCodeChange = {},
            busy = false,
            error = null,
            canSubmit = false,
            showHttpsNote = true,
            versionName = BuildConfig.VERSION_NAME,
            onPair = {},
            onOpenPermissions = {},
            onOpenHelp = {},
        )
    }
}

@Preview(name = "Pairing dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun PairingPreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        val errorText = stringResource(R.string.pairing_failed, stringResource(R.string.pairing_https_required))
        PairingContent(
            serverUrl = "http://sms.example.com",
            onServerUrlChange = {},
            pairingCode = "482913",
            onPairingCodeChange = {},
            busy = false,
            error = errorText,
            canSubmit = true,
            showHttpsNote = true,
            versionName = BuildConfig.VERSION_NAME,
            onPair = {},
            onOpenPermissions = {},
            onOpenHelp = {},
        )
    }
}
