package ir.behzaaad.deviceflow.agent.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// DeviceFlow brand family: calm teal on slate.
internal val BrandTeal = Color(0xFF0F766E)
internal val BrandAccent = Color(0xFF0D9488)

internal val LightColorScheme = lightColorScheme(
    primary = BrandTeal,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF043F3B),
    secondary = BrandAccent,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5F5F0),
    onSecondaryContainer = Color(0xFF043F3B),
    tertiary = Color(0xFF0E7490),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFCFFAFE),
    onTertiaryContainer = Color(0xFF083344),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EEF4),
    onSurfaceVariant = Color(0xFF475569),
    surfaceTint = BrandTeal,
    inverseSurface = Color(0xFF0F172A),
    inverseOnSurface = Color(0xFFF1F5F9),
    inversePrimary = Color(0xFF5EEAD4),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFCBD5E1),
    scrim = Color(0xFF0F172A),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE2E8F0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE9EFF5),
    surfaceContainerHighest = Color(0xFFE2E8F0),
)

internal val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF115E59),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFF67E8F9),
    onTertiary = Color(0xFF083344),
    tertiaryContainer = Color(0xFF155E75),
    onTertiaryContainer = Color(0xFFCFFAFE),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF111C2E),
    onSurface = Color(0xFFE8EEF6),
    surfaceVariant = Color(0xFF1A273B),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceTint = Color(0xFF5EEAD4),
    inverseSurface = Color(0xFFE2E8F0),
    inverseOnSurface = Color(0xFF0F172A),
    inversePrimary = BrandTeal,
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFF334155),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF1E2E46),
    surfaceDim = Color(0xFF0B1220),
    surfaceContainerLowest = Color(0xFF0B1220),
    surfaceContainerLow = Color(0xFF0E1828),
    surfaceContainer = Color(0xFF131F32),
    surfaceContainerHigh = Color(0xFF1A293E),
    surfaceContainerHighest = Color(0xFF22344D),
)

/** Extra semantic roles Material 3 does not provide out of the box. */
@Immutable
data class DeviceFlowColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val neutralContainer: Color,
    val onNeutralContainer: Color,
)

internal val LightDeviceFlowColors = DeviceFlowColors(
    success = Color(0xFF166534),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF14532D),
    warning = Color(0xFF92400E),
    onWarning = Color(0xFFFFFFFF),
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    neutralContainer = Color(0xFFE2E8F0),
    onNeutralContainer = Color(0xFF334155),
)

internal val DarkDeviceFlowColors = DeviceFlowColors(
    success = Color(0xFF4ADE80),
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF14532D),
    onSuccessContainer = Color(0xFFDCFCE7),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF78350F),
    onWarningContainer = Color(0xFFFEF3C7),
    neutralContainer = Color(0xFF1E293B),
    onNeutralContainer = Color(0xFFCBD5E1),
)
