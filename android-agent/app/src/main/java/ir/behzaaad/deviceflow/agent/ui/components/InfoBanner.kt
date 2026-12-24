package ir.behzaaad.deviceflow.agent.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.behzaaad.deviceflow.agent.ui.theme.deviceFlowColors

enum class BannerTone { Neutral, Info, Success, Warning, Error }

@Composable
fun InfoBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    tone: BannerTone = BannerTone.Neutral,
    icon: ImageVector = Icons.Filled.Info,
) {
    val scheme = MaterialTheme.colorScheme
    val extended = MaterialTheme.deviceFlowColors
    val container = when (tone) {
        BannerTone.Info -> scheme.primaryContainer
        BannerTone.Success -> extended.successContainer
        BannerTone.Warning -> extended.warningContainer
        BannerTone.Error -> scheme.errorContainer
        BannerTone.Neutral -> extended.neutralContainer
    }
    val content = when (tone) {
        BannerTone.Info -> scheme.onPrimaryContainer
        BannerTone.Success -> extended.onSuccessContainer
        BannerTone.Warning -> extended.onWarningContainer
        BannerTone.Error -> scheme.onErrorContainer
        BannerTone.Neutral -> extended.onNeutralContainer
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = content,
                    )
                }
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = content,
                )
            }
        }
    }
}
