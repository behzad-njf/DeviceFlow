package ir.behzaaad.deviceflow.agent.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.behzaaad.deviceflow.agent.ui.theme.deviceFlowColors

enum class StatusTone { Success, Warning, Error, Info, Neutral }

/** Compact pill used for connection, sync, permission, and security states. */
@Composable
fun StatusBadge(
    label: String,
    tone: StatusTone,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.deviceFlowColors
    val targetContainer = when (tone) {
        StatusTone.Success -> extended.successContainer
        StatusTone.Warning -> extended.warningContainer
        StatusTone.Error -> scheme.errorContainer
        StatusTone.Info -> scheme.primaryContainer
        StatusTone.Neutral -> extended.neutralContainer
    }
    val targetContent = when (tone) {
        StatusTone.Success -> extended.onSuccessContainer
        StatusTone.Warning -> extended.onWarningContainer
        StatusTone.Error -> scheme.onErrorContainer
        StatusTone.Info -> scheme.onPrimaryContainer
        StatusTone.Neutral -> extended.onNeutralContainer
    }
    val container by animateColorAsState(targetContainer, tween(180), label = "badgeContainer")
    val content by animateColorAsState(targetContent, tween(180), label = "badgeContent")
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(content),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = content,
        )
    }
}
