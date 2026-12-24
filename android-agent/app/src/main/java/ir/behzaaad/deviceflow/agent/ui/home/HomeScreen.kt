package ir.behzaaad.deviceflow.agent.ui.home

import android.content.res.Configuration
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ir.behzaaad.deviceflow.agent.BuildConfig
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.data.AgentPreferences
import ir.behzaaad.deviceflow.agent.service.AgentService
import ir.behzaaad.deviceflow.agent.ui.components.AppCard
import ir.behzaaad.deviceflow.agent.ui.components.BrandMark
import ir.behzaaad.deviceflow.agent.ui.components.ConfirmDialog
import ir.behzaaad.deviceflow.agent.ui.components.DangerOutlinedButton
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.InfoBanner
import ir.behzaaad.deviceflow.agent.ui.components.PrimaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SecondaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SectionCard
import ir.behzaaad.deviceflow.agent.ui.components.SectionHeader
import ir.behzaaad.deviceflow.agent.ui.components.SettingsRow
import ir.behzaaad.deviceflow.agent.ui.components.StatCard
import ir.behzaaad.deviceflow.agent.ui.components.StatusBadge
import ir.behzaaad.deviceflow.agent.ui.components.StatusTone
import ir.behzaaad.deviceflow.agent.ui.components.BannerTone
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme
import ir.behzaaad.deviceflow.agent.ui.theme.deviceFlowColors

@Composable
fun HomeScreen(
    onOpenPermissions: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenSecurity: () -> Unit,
    onLockNow: () -> Unit,
    onUnpair: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { AgentPreferences(context) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var tick by remember { mutableLongStateOf(0L) }
    var serviceRunning by remember { mutableStateOf(AgentService.isRunning()) }
    var passcodeSet by remember { mutableStateOf(prefs.passcodeSet) }
    var showUnpairDialog by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                tick = SystemClock.elapsedRealtime()
                serviceRunning = AgentService.isRunning()
                passcodeSet = prefs.passcodeSet
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val now = remember(tick) { System.currentTimeMillis() }
    val hbAgeMs = now - prefs.lastHeartbeatAtMs
    val syncedRecently = prefs.lastHeartbeatOk && prefs.lastHeartbeatAtMs > 0 && hbAgeMs < 20_000
    val online = serviceRunning && syncedRecently
    val lastSyncAt = prefs.lastHeartbeatAtMs
    val lastSyncText = if (lastSyncAt <= 0L) {
        stringResource(R.string.home_last_sync_never)
    } else {
        DateUtils.getRelativeTimeSpanString(
            lastSyncAt,
            now,
            DateUtils.SECOND_IN_MILLIS,
            DateUtils.FORMAT_ABBREV_RELATIVE,
        ).toString()
    }
    val syncError = if (!prefs.lastHeartbeatOk && prefs.lastSyncError.isNotBlank()) {
        prefs.lastSyncError
    } else {
        null
    }

    Box(modifier = Modifier.fillMaxSize()) {
        HomeContent(
            deviceName = prefs.deviceName,
            versionName = BuildConfig.VERSION_NAME,
            online = online,
            serviceRunning = serviceRunning,
            syncedRecently = syncedRecently,
            sentCount = prefs.smsSentCount,
            failedCount = prefs.smsFailedCount,
            receivedCount = prefs.smsReceivedCount,
            lastSyncText = lastSyncText,
            lastSyncError = syncError,
            passcodeSet = passcodeSet,
            onLockClick = {
                if (prefs.passcodeSet) {
                    prefs.lockUi()
                    onLockNow()
                } else {
                    onOpenSecurity()
                }
            },
            onToggleService = {
                if (serviceRunning) {
                    AgentService.stop(context)
                    serviceRunning = false
                } else {
                    AgentService.start(context)
                    serviceRunning = true
                }
            },
            onRefresh = {
                tick = SystemClock.elapsedRealtime()
                serviceRunning = AgentService.isRunning()
                passcodeSet = prefs.passcodeSet
            },
            onOpenSecurity = onOpenSecurity,
            onOpenPermissions = onOpenPermissions,
            onOpenBattery = onOpenBattery,
            onOpenHelp = onOpenHelp,
            onUnpairClick = { showUnpairDialog = true },
        )

        if (showUnpairDialog) {
            ConfirmDialog(
                title = stringResource(R.string.unpair_confirm_title),
                message = stringResource(R.string.unpair_confirm_body),
                confirmLabel = stringResource(R.string.unpair),
                onConfirm = {
                    showUnpairDialog = false
                    AgentService.stop(context)
                    prefs.clearPairing()
                    onUnpair()
                },
                onDismiss = { showUnpairDialog = false },
                destructive = true,
                icon = DfIcons.Power,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeContent(
    deviceName: String?,
    versionName: String,
    online: Boolean,
    serviceRunning: Boolean,
    syncedRecently: Boolean,
    sentCount: Int,
    failedCount: Int,
    receivedCount: Int,
    lastSyncText: String,
    lastSyncError: String?,
    passcodeSet: Boolean,
    onLockClick: () -> Unit,
    onToggleService: () -> Unit,
    onRefresh: () -> Unit,
    onOpenSecurity: () -> Unit,
    onOpenPermissions: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenHelp: () -> Unit,
    onUnpairClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.deviceFlowColors

    val overallLabelRes = when {
        online -> R.string.status_online
        serviceRunning -> R.string.status_service_on
        else -> R.string.status_offline
    }
    val overallTone = when {
        online -> StatusTone.Success
        serviceRunning -> StatusTone.Warning
        else -> StatusTone.Error
    }
    val statusDescRes = when {
        online -> R.string.home_status_online_desc
        serviceRunning -> R.string.home_status_service_desc
        else -> R.string.home_status_offline_desc
    }
    val statusIcon: ImageVector = when {
        online -> DfIcons.Wifi
        serviceRunning -> DfIcons.Sync
        else -> DfIcons.Power
    }
    val statusIconContainer by animateColorAsState(
        targetValue = when {
            online -> extended.successContainer
            serviceRunning -> extended.warningContainer
            else -> scheme.errorContainer
        },
        animationSpec = tween(200),
        label = "statusIconContainer",
    )
    val statusIconTint by animateColorAsState(
        targetValue = when {
            online -> extended.onSuccessContainer
            serviceRunning -> extended.onWarningContainer
            else -> scheme.onErrorContainer
        },
        animationSpec = tween(200),
        label = "statusIconTint",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BrandMark(size = 44.dp)
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = deviceName ?: stringResource(R.string.home_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.home_subtitle, versionName),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                FilledTonalIconButton(
                    onClick = onLockClick,
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = if (passcodeSet) {
                            scheme.primaryContainer
                        } else {
                            scheme.surfaceContainerHigh
                        },
                        contentColor = if (passcodeSet) {
                            scheme.onPrimaryContainer
                        } else {
                            scheme.onSurfaceVariant
                        },
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = stringResource(
                            if (passcodeSet) R.string.home_lock_cd else R.string.home_lock_setup_cd,
                        ),
                    )
                }
            }

            AppCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(statusIconContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = null,
                            tint = statusIconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            StatusBadge(
                                label = stringResource(overallLabelRes),
                                tone = overallTone,
                            )
                            StatusBadge(
                                label = if (syncedRecently) {
                                    stringResource(R.string.status_synced)
                                } else {
                                    stringResource(R.string.status_not_synced)
                                },
                                tone = if (syncedRecently) StatusTone.Success else StatusTone.Warning,
                            )
                        }
                        Text(
                            text = stringResource(statusDescRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StatCard(
                    title = stringResource(R.string.stat_sent),
                    value = sentCount.toString(),
                    icon = Icons.AutoMirrored.Filled.Send,
                    iconContainer = scheme.primaryContainer,
                    iconTint = scheme.onPrimaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StatCard(
                    title = stringResource(R.string.stat_failed),
                    value = failedCount.toString(),
                    icon = Icons.Filled.Warning,
                    iconContainer = extended.warningContainer,
                    iconTint = extended.onWarningContainer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                StatCard(
                    title = stringResource(R.string.stat_received),
                    value = receivedCount.toString(),
                    icon = DfIcons.Inbox,
                    iconContainer = scheme.secondaryContainer,
                    iconTint = scheme.onSecondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            SectionCard(
                title = stringResource(R.string.home_service_title),
                icon = DfIcons.Power,
            ) {
                Text(
                    text = stringResource(
                        if (serviceRunning) {
                            R.string.home_service_running
                        } else {
                            R.string.home_service_stopped
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = DfIcons.Sync,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = stringResource(R.string.home_last_sync, lastSyncText),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(
                    visible = lastSyncError != null,
                    enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                    exit = fadeOut(tween(120)) + shrinkVertically(tween(150)),
                ) {
                    if (lastSyncError != null) {
                        InfoBanner(
                            title = stringResource(R.string.home_sync_error_title),
                            message = lastSyncError,
                            tone = BannerTone.Error,
                            icon = Icons.Filled.Warning,
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (serviceRunning) {
                        SecondaryButton(
                            onClick = onToggleService,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            leadingIcon = DfIcons.Stop,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(stringResource(R.string.stop_agent))
                        }
                    } else {
                        PrimaryButton(
                            onClick = onToggleService,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            leadingIcon = Icons.Filled.PlayArrow,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(stringResource(R.string.start_agent))
                        }
                    }
                    SecondaryButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        leadingIcon = Icons.Filled.Refresh,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Text(stringResource(R.string.refresh_status))
                    }
                }
            }

            SectionHeader(title = stringResource(R.string.home_setup_title))
            AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                SettingsRow(
                    icon = DfIcons.ShieldCheck,
                    title = stringResource(R.string.nav_security),
                    subtitle = stringResource(R.string.home_security_desc),
                    onClick = onOpenSecurity,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = scheme.outlineVariant.copy(alpha = 0.5f),
                )
                SettingsRow(
                    icon = DfIcons.Apps,
                    title = stringResource(R.string.nav_permissions),
                    subtitle = stringResource(R.string.home_permissions_desc),
                    onClick = onOpenPermissions,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = scheme.outlineVariant.copy(alpha = 0.5f),
                )
                SettingsRow(
                    icon = DfIcons.Battery,
                    title = stringResource(R.string.nav_battery),
                    subtitle = stringResource(R.string.home_battery_desc),
                    onClick = onOpenBattery,
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    color = scheme.outlineVariant.copy(alpha = 0.5f),
                )
                SettingsRow(
                    icon = DfIcons.Book,
                    title = stringResource(R.string.nav_help),
                    subtitle = stringResource(R.string.home_help_desc),
                    onClick = onOpenHelp,
                )
            }

            AppCard(
                border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.35f)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(scheme.errorContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = DfIcons.Power,
                                contentDescription = null,
                                tint = scheme.onErrorContainer,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_unpair_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.home_unpair_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                    DangerOutlinedButton(
                        onClick = onUnpairClick,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = DfIcons.Power,
                    ) {
                        Text(stringResource(R.string.unpair))
                    }
                }
            }
        }
    }
}

@Preview(name = "Home online light", showBackground = true)
@Composable
private fun HomePreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        HomeContent(
            deviceName = null,
            versionName = BuildConfig.VERSION_NAME,
            online = true,
            serviceRunning = true,
            syncedRecently = true,
            sentCount = 128,
            failedCount = 2,
            receivedCount = 64,
            lastSyncText = stringResource(R.string.home_last_sync_never),
            lastSyncError = null,
            passcodeSet = true,
            onLockClick = {},
            onToggleService = {},
            onRefresh = {},
            onOpenSecurity = {},
            onOpenPermissions = {},
            onOpenBattery = {},
            onOpenHelp = {},
            onUnpairClick = {},
        )
    }
}

@Preview(
    name = "Home offline dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HomePreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        HomeContent(
            deviceName = null,
            versionName = BuildConfig.VERSION_NAME,
            online = false,
            serviceRunning = false,
            syncedRecently = false,
            sentCount = 0,
            failedCount = 0,
            receivedCount = 0,
            lastSyncText = stringResource(R.string.home_last_sync_never),
            lastSyncError = stringResource(R.string.home_status_offline_desc),
            passcodeSet = false,
            onLockClick = {},
            onToggleService = {},
            onRefresh = {},
            onOpenSecurity = {},
            onOpenPermissions = {},
            onOpenBattery = {},
            onOpenHelp = {},
            onUnpairClick = {},
        )
    }
}
