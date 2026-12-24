package ir.behzaaad.deviceflow.agent.ui.battery

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.DfTopBar
import ir.behzaaad.deviceflow.agent.ui.components.PrimaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SecondaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SectionCard
import ir.behzaaad.deviceflow.agent.ui.components.StatusBadge
import ir.behzaaad.deviceflow.agent.ui.components.StatusTone
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme
import ir.behzaaad.deviceflow.agent.ui.theme.deviceFlowColors

@Composable
fun BatteryOptimizationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var unrestricted by remember { mutableStateOf(isIgnoringBatteryOptimizations(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                unrestricted = isIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)

    BatteryContent(
        unrestricted = unrestricted,
        onBack = onBack,
        onRequestUnrestricted = { requestIgnoreBatteryOptimizations(context) },
        onOpenBatterySettings = { openBatterySettings(context) },
        onOpenAppSettings = { openAppDetails(context) },
        onOpenAutostart = { openAutostartSettings(context) },
    )
}

@Composable
private fun BatteryContent(
    unrestricted: Boolean,
    onBack: () -> Unit,
    onRequestUnrestricted: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAutostart: () -> Unit,
) {
    val extended = MaterialTheme.deviceFlowColors
    val iconContainer by animateColorAsState(
        targetValue = if (unrestricted) extended.successContainer else extended.warningContainer,
        animationSpec = tween(200),
        label = "batteryIconContainer",
    )
    val iconTint by animateColorAsState(
        targetValue = if (unrestricted) extended.onSuccessContainer else extended.onWarningContainer,
        animationSpec = tween(200),
        label = "batteryIconTint",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        DfTopBar(
            title = stringResource(R.string.battery_title),
            onBack = onBack,
        )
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
                text = stringResource(R.string.battery_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SectionCard(
                title = stringResource(R.string.battery_status_title),
                icon = DfIcons.Battery,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(iconContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = DfIcons.Battery,
                            contentDescription = null,
                            tint = iconTint,
                            modifier = Modifier.size(23.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StatusBadge(
                            label = if (unrestricted) {
                                stringResource(R.string.battery_unrestricted)
                            } else {
                                stringResource(R.string.battery_restricted)
                            },
                            tone = if (unrestricted) StatusTone.Success else StatusTone.Warning,
                        )
                        Text(
                            text = if (unrestricted) {
                                stringResource(R.string.battery_status_unrestricted_desc)
                            } else {
                                stringResource(R.string.battery_status_restricted_desc)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SectionCard(
                title = stringResource(R.string.battery_why_title),
                icon = Icons.Filled.Info,
            ) {
                Text(
                    text = stringResource(R.string.battery_why_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            SectionCard(
                title = stringResource(R.string.battery_keep_running_title),
                icon = DfIcons.Power,
            ) {
                if (!unrestricted) {
                    PrimaryButton(
                        onClick = onRequestUnrestricted,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = DfIcons.Battery,
                    ) {
                        Text(stringResource(R.string.battery_request))
                    }
                }
                SecondaryButton(
                    onClick = onOpenBatterySettings,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = Icons.Filled.Settings,
                ) {
                    Text(stringResource(R.string.battery_open_settings))
                }
                SecondaryButton(
                    onClick = onOpenAppSettings,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = DfIcons.Apps,
                ) {
                    Text(stringResource(R.string.open_app_settings))
                }
            }

            SectionCard(
                title = stringResource(R.string.battery_oem_title),
                icon = Icons.Filled.Info,
            ) {
                Text(
                    text = stringResource(R.string.battery_oem_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            SectionCard(
                title = stringResource(R.string.battery_autostart_title),
                icon = DfIcons.Restart,
            ) {
                Text(
                    text = stringResource(R.string.battery_autostart_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                SecondaryButton(
                    onClick = onOpenAutostart,
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = DfIcons.Restart,
                ) {
                    Text(stringResource(R.string.battery_autostart_open))
                }
            }
        }
    }
}

private fun isIgnoringBatteryOptimizations(context: Context): Boolean {
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    return pm.isIgnoringBatteryOptimizations(context.packageName)
}

private fun requestIgnoreBatteryOptimizations(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        openBatterySettings(context)
    }
}

private fun openBatterySettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        openAppDetails(context)
    }
}

private fun openAppDetails(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

/** Opens the maker's autostart page when known, otherwise the app settings page. */
private fun openAutostartSettings(context: Context) {
    for (component in autostartComponents()) {
        try {
            val intent =
                Intent().setComponent(component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
            // Try the next known page for this maker.
        }
    }
    openAppDetails(context)
}

private fun autostartComponents(): List<ComponentName> {
    val maker = Build.MANUFACTURER.lowercase()
    val components =
        when {
            listOf("xiaomi", "redmi", "poco").any { maker.contains(it) } ->
                listOf(
                    ComponentName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.autostart.AutoStartManagementActivity",
                    ),
                )
            listOf("huawei", "honor").any { maker.contains(it) } ->
                listOf(
                    ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
                    ),
                    ComponentName(
                        "com.huawei.systemmanager",
                        "com.huawei.systemmanager.optimize.process.ProtectActivity",
                    ),
                )
            maker.contains("samsung") ->
                listOf(
                    ComponentName(
                        "com.samsung.android.lool",
                        "com.samsung.android.sm.battery.ui.BatteryActivity",
                    ),
                    ComponentName(
                        "com.samsung.android.lool",
                        "com.samsung.android.sm.ui.battery.BatteryActivity",
                    ),
                )
            listOf("oppo", "realme", "oneplus").any { maker.contains(it) } ->
                listOf(
                    ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.permission.startup.StartupAppListActivity",
                    ),
                    ComponentName(
                        "com.coloros.safecenter",
                        "com.coloros.safecenter.startupapp.StartupAppListActivity",
                    ),
                    ComponentName(
                        "com.oppo.safe",
                        "com.oppo.safe.permission.startup.StartupAppListActivity",
                    ),
                )
            listOf("vivo", "iqoo").any { maker.contains(it) } ->
                listOf(
                    ComponentName(
                        "com.vivo.permissionmanager",
                        "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
                    ),
                    ComponentName(
                        "com.iqoo.secure",
                        "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
                    ),
                )
            else -> emptyList()
        }
    return components
}

@Preview(name = "Battery restricted light", showBackground = true)
@Composable
private fun BatteryPreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        BatteryContent(
            unrestricted = false,
            onBack = {},
            onRequestUnrestricted = {},
            onOpenBatterySettings = {},
            onOpenAppSettings = {},
            onOpenAutostart = {},
        )
    }
}

@Preview(
    name = "Battery unrestricted dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun BatteryPreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        BatteryContent(
            unrestricted = true,
            onBack = {},
            onRequestUnrestricted = {},
            onOpenBatterySettings = {},
            onOpenAppSettings = {},
            onOpenAutostart = {},
        )
    }
}
