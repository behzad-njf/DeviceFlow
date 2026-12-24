package ir.behzaaad.deviceflow.agent.ui.help

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.behzaaad.deviceflow.agent.R
import ir.behzaaad.deviceflow.agent.ui.components.AppCard
import ir.behzaaad.deviceflow.agent.ui.components.DfIcons
import ir.behzaaad.deviceflow.agent.ui.components.DfTopBar
import ir.behzaaad.deviceflow.agent.ui.components.SettingsRow
import ir.behzaaad.deviceflow.agent.ui.theme.DeviceFlowTheme

enum class HelpTopic {
    GettingStarted,
    KeepOnline,
    DualSim,
    Security,
    Troubleshooting,
}

@Composable
fun HelpScreen(
    onOpenTopic: (HelpTopic) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    HelpContent(
        onOpenTopic = onOpenTopic,
        onBack = onBack,
    )
}

@Composable
private fun HelpContent(
    onOpenTopic: (HelpTopic) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        DfTopBar(
            title = stringResource(R.string.help_title),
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
                text = stringResource(R.string.help_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppCard(contentPadding = PaddingValues(vertical = 4.dp)) {
                HelpTopic.entries.forEachIndexed { index, topic ->
                    SettingsRow(
                        icon = topicIcon(topic),
                        title = stringResource(topicTitle(topic)),
                        subtitle = stringResource(topicBlurb(topic)),
                        onClick = { onOpenTopic(topic) },
                    )
                    if (index != HelpTopic.entries.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HelpTopicScreen(
    topic: HelpTopic,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    HelpTopicContent(
        topic = topic,
        onBack = onBack,
    )
}

@Composable
private fun HelpTopicContent(
    topic: HelpTopic,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        DfTopBar(
            title = stringResource(R.string.help_title),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = topicIcon(topic),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(topicTitle(topic)),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = stringResource(topicBlurb(topic)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            AppCard {
                SelectionContainer {
                    Text(
                        text = stringResource(topicBody(topic)),
                        style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

private fun topicTitle(topic: HelpTopic): Int = when (topic) {
    HelpTopic.GettingStarted -> R.string.help_started_title
    HelpTopic.KeepOnline -> R.string.help_online_title
    HelpTopic.DualSim -> R.string.help_dualsim_title
    HelpTopic.Security -> R.string.help_security_title
    HelpTopic.Troubleshooting -> R.string.help_trouble_title
}

private fun topicBlurb(topic: HelpTopic): Int = when (topic) {
    HelpTopic.GettingStarted -> R.string.help_started_blurb
    HelpTopic.KeepOnline -> R.string.help_online_blurb
    HelpTopic.DualSim -> R.string.help_dualsim_blurb
    HelpTopic.Security -> R.string.help_security_blurb
    HelpTopic.Troubleshooting -> R.string.help_trouble_blurb
}

private fun topicBody(topic: HelpTopic): Int = when (topic) {
    HelpTopic.GettingStarted -> R.string.help_started_body
    HelpTopic.KeepOnline -> R.string.help_online_body
    HelpTopic.DualSim -> R.string.help_dualsim_body
    HelpTopic.Security -> R.string.help_security_body
    HelpTopic.Troubleshooting -> R.string.help_trouble_body
}

private fun topicIcon(topic: HelpTopic): ImageVector = when (topic) {
    HelpTopic.GettingStarted -> DfIcons.Book
    HelpTopic.KeepOnline -> DfIcons.Battery
    HelpTopic.DualSim -> Icons.Filled.Phone
    HelpTopic.Security -> DfIcons.ShieldCheck
    HelpTopic.Troubleshooting -> Icons.Filled.Build
}

@Preview(name = "Help light", showBackground = true)
@Composable
private fun HelpPreviewLight() {
    DeviceFlowTheme(darkTheme = false) {
        HelpContent(onOpenTopic = {}, onBack = {})
    }
}

@Preview(
    name = "Help topic dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun HelpTopicPreviewDark() {
    DeviceFlowTheme(darkTheme = true) {
        HelpTopicContent(topic = HelpTopic.KeepOnline, onBack = {})
    }
}
