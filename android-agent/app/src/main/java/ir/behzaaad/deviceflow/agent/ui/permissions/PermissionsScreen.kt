package ir.behzaaad.deviceflow.agent.ui.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.ui.components.AppCard
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.DfTopBar
import ir.behzaaad.deviceflow.agent.ui.components.PermissionRow
import ir.behzaaad.deviceflow.agent.ui.components.PrimaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SecondaryButton
import ir.behzaaad.deviceflow.agent.ui.components.SectionHeader
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme
import ir.behzaaad.deviceflow.agent.ussd.UssdAccessibilityService

enum class PermissionCategory { CoreSms, DeviceInfo, Optional }

data class RuntimePermissionItem(
    val permission: String?,
    val titleRes: Int,
    val whyRes: Int,
    val special: SpecialAction? = null,
    val deniedRes: Int? = null,
    val category: PermissionCategory = PermissionCategory.CoreSms,
)

enum class SpecialAction {
    AccessibilityUssd,
}

private fun runtimeItems(): List<RuntimePermissionItem> = buildList {
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.SEND_SMS,
            titleRes = R.string.perm_sms_send_title,
            whyRes = R.string.perm_sms_send_why,
            deniedRes = R.string.perm_sms_send_denied,
            category = PermissionCategory.CoreSms,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.RECEIVE_SMS,
            titleRes = R.string.perm_sms_receive_title,
            whyRes = R.string.perm_sms_receive_why,
            deniedRes = R.string.perm_sms_receive_denied,
            category = PermissionCategory.CoreSms,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.READ_SMS,
            titleRes = R.string.perm_sms_read_title,
            whyRes = R.string.perm_sms_read_why,
            deniedRes = R.string.perm_sms_read_denied,
            category = PermissionCategory.CoreSms,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.READ_PHONE_STATE,
            titleRes = R.string.perm_phone_state_title,
            whyRes = R.string.perm_phone_state_why,
            deniedRes = R.string.perm_phone_state_denied,
            category = PermissionCategory.DeviceInfo,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.READ_PHONE_NUMBERS,
            titleRes = R.string.perm_phone_numbers_title,
            whyRes = R.string.perm_phone_numbers_why,
            deniedRes = R.string.perm_phone_numbers_denied,
            category = PermissionCategory.DeviceInfo,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.CALL_PHONE,
            titleRes = R.string.perm_call_phone_title,
            whyRes = R.string.perm_call_phone_why,
            deniedRes = R.string.perm_call_phone_denied,
            category = PermissionCategory.DeviceInfo,
        ),
    )
    if (Build.VERSION.SDK_INT >= 33) {
        add(
            RuntimePermissionItem(
                permission = Manifest.permission.POST_NOTIFICATIONS,
                titleRes = R.string.perm_notifications_title,
                whyRes = R.string.perm_notifications_why,
                deniedRes = R.string.perm_notifications_denied,
                category = PermissionCategory.DeviceInfo,
            ),
        )
    }
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.READ_CALL_LOG,
            titleRes = R.string.perm_call_log_title,
            whyRes = R.string.perm_call_log_why,
            deniedRes = R.string.perm_call_log_denied,
            category = PermissionCategory.Optional,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.READ_CONTACTS,
            titleRes = R.string.perm_contacts_title,
            whyRes = R.string.perm_contacts_why,
            deniedRes = R.string.perm_contacts_denied,
            category = PermissionCategory.Optional,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = Manifest.permission.ACCESS_FINE_LOCATION,
            titleRes = R.string.perm_location_title,
            whyRes = R.string.perm_location_why,
            deniedRes = R.string.perm_location_denied,
            category = PermissionCategory.Optional,
        ),
    )
    add(
        RuntimePermissionItem(
            permission = null,
            titleRes = R.string.perm_ussd_a11y_title,
            whyRes = R.string.perm_ussd_a11y_why,
            special = SpecialAction.AccessibilityUssd,
            deniedRes = R.string.perm_ussd_a11y_denied,
            category = PermissionCategory.Optional,
        ),
    )
}

@Composable
fun PermissionsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var refreshKey by remember { mutableIntStateOf(0) }
    val items = remember { runtimeItems() }

    val singleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { refreshKey++ }

    val multiLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { refreshKey++ }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(onBack = onBack)

    val grantedStates = remember(refreshKey) {
        items.map { item ->
            when {
                item.special == SpecialAction.AccessibilityUssd ->
                    UssdAccessibilityService.isEnabled(context)
                item.permission != null ->
                    ContextCompat.checkSelfPermission(context, item.permission) ==
                        PackageManager.PERMISSION_GRANTED
                else -> false
            }
        }
    }
    val missingRuntime = remember(refreshKey) {
        items.mapNotNull { it.permission }.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
    }

    PermissionsContent(
        items = items,
        grantedStates = grantedStates,
        onBack = onBack,
        onGrantAll = {
            if (missingRuntime.isNotEmpty()) {
                multiLauncher.launch(missingRuntime.toTypedArray())
            }
        },
        onOpenAppSettings = { openAppSettings(context) },
        onGrant = { permission -> singleLauncher.launch(permission) },
        onOpenSettings = { openAppSettings(context) },
        onOpenAccessibility = { UssdAccessibilityService.openSettings(context) },
    )
}

@Composable
private fun PermissionsContent(
    items: List<RuntimePermissionItem>,
    grantedStates: List<Boolean>,
    onBack: () -> Unit,
    onGrantAll: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onGrant: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAccessibility: () -> Unit,
) {
    val grantedCount = grantedStates.count { it }
    val total = items.size
    val missingRuntimeCount = items.indices.count { index ->
        items[index].permission != null && grantedStates.getOrElse(index) { false }.not()
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        DfTopBar(
            title = stringResource(R.string.permissions_title),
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
                text = stringResource(R.string.permissions_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            AppCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = DfIcons.ShieldCheck,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.permissions_progress,
                                    grantedCount,
                                    total,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (grantedCount == total) {
                                    stringResource(R.string.permissions_all_granted)
                                } else {
                                    stringResource(R.string.permissions_progress_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { if (total == 0) 0f else grantedCount.toFloat() / total },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    )
                    PrimaryButton(
                        onClick = onGrantAll,
                        enabled = missingRuntimeCount > 0,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = Icons.Filled.Check,
                    ) {
                        Text(stringResource(R.string.permissions_grant_all))
                    }
                    SecondaryButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier.fillMaxWidth(),
                        leadingIcon = Icons.Filled.Settings,
                    ) {
                        Text(stringResource(R.string.open_app_settings))
                    }
                }
            }

            PermissionCategory.entries.forEach { category ->
                val entries = items.mapIndexedNotNull { index, item ->
                    if (item.category == category) index to item else null
                }
                if (entries.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            title = stringResource(categoryTitle(category)),
                            subtitle = stringResource(categorySubtitle(category)),
                        )
                        AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                            entries.forEachIndexed { position, (index, item) ->
                                PermissionRow(
                                    title = stringResource(item.titleRes),
                                    description = stringResource(item.whyRes),
                                    granted = grantedStates.getOrElse(index) { false },
                                    deniedLabel = stringResource(R.string.perm_label_if_denied),
                                    deniedText = item.deniedRes?.let { stringResource(it) },
                                    hint = if (item.special == SpecialAction.AccessibilityUssd) {
                                        stringResource(R.string.ussd_accessibility_hint)
                                    } else {
                                        null
                                    },
                                    action = if (item.special == SpecialAction.AccessibilityUssd) {
                                        {
                                            SecondaryButton(
                                                onClick = onOpenAccessibility,
                                                modifier = Modifier.fillMaxWidth(),
                                                leadingIcon = Icons.Filled.Settings,
                                            ) {
                                                Text(stringResource(R.string.open_ussd_accessibility))
                                            }
                                        }
                                    } else {
                                        val permission = item.permission
                                        if (permission != null) {
                                            {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(IntrinsicSize.Min),
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                ) {
                                                    PrimaryButton(
                                                        onClick = { onGrant(permission) },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight(),
                                                        contentPadding = PaddingValues(
                                                            horizontal = 12.dp,
                                                            vertical = 10.dp,
                                                        ),
                                                    ) {
                                                        Text(stringResource(R.string.perm_grant))
                                                    }
                                                    SecondaryButton(
                                                        onClick = onOpenSettings,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .fillMaxHeight(),
                                                        contentPadding = PaddingValues(
                                                            horizontal = 12.dp,
                                                            vertical = 10.dp,
                                                        ),
                                                    ) {
                                                        Text(stringResource(R.string.perm_settings))
                                                    }
                                                }
                                            }
                                        } else {
                                            null
                                        }
                                    },
                                )
                                if (position != entries.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun categoryTitle(category: PermissionCategory): Int = when (category) {
    PermissionCategory.CoreSms -> R.string.perm_group_core_title
    PermissionCategory.DeviceInfo -> R.string.perm_group_device_title
    PermissionCategory.Optional -> R.string.perm_group_optional_title
}

private fun categorySubtitle(category: PermissionCategory): Int = when (category) {
    PermissionCategory.CoreSms -> R.string.perm_group_core_subtitle
    PermissionCategory.DeviceInfo -> R.string.perm_group_device_subtitle
    PermissionCategory.Optional -> R.string.perm_group_optional_subtitle
}

private fun openAppSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.parse("package:${context.packageName}")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}

@Preview(name = "Permissions light", showBackground = true)
@Composable
private fun PermissionsPreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        PermissionsContent(
            items = runtimeItems(),
            grantedStates = runtimeItems().mapIndexed { index, _ -> index < 5 },
            onBack = {},
            onGrantAll = {},
            onOpenAppSettings = {},
            onGrant = {},
            onOpenSettings = {},
            onOpenAccessibility = {},
        )
    }
}

@Preview(
    name = "Permissions dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun PermissionsPreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        PermissionsContent(
            items = runtimeItems(),
            grantedStates = runtimeItems().map { true },
            onBack = {},
            onGrantAll = {},
            onOpenAppSettings = {},
            onGrant = {},
            onOpenSettings = {},
            onOpenAccessibility = {},
        )
    }
}
