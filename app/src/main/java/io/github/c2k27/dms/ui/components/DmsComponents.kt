package io.github.c2k27.dms.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsAmberBg
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsBrandGradientBrush
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsCrimsonBg
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsEmeraldBg
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSlateBg
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BadgeTone {
    EMERALD, AMBER, CRIMSON, NEUTRAL
}

/**
 * Flat utilitarian rectangular card (8dp radius, 1dp border, zero elevation/shadow).
 * Uses subtle coral-indigo focus border only when [activeFocus] is true.
 */
@Composable
fun DmsCard(
    modifier: Modifier = Modifier,
    activeFocus: Boolean = false,
    borderColor: Color = DmsBorder,
    containerColor: Color = DmsSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(8.dp)
    val borderModifier = if (activeFocus) {
        Modifier.border(width = 1.dp, brush = DmsBrandGradientBrush, shape = shape)
    } else {
        Modifier.border(width = 1.dp, color = borderColor, shape = shape)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .then(borderModifier)
            .padding(14.dp),
        content = content
    )
}

@Composable
fun StatusBadge(
    text: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val (fg, bg) = when (tone) {
        BadgeTone.EMERALD -> DmsEmerald to DmsEmeraldBg
        BadgeTone.AMBER -> DmsAmber to DmsAmberBg
        BadgeTone.CRIMSON -> DmsCrimson to DmsCrimsonBg
        BadgeTone.NEUTRAL -> DmsTextSecondary to DmsSlateBg
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .border(1.dp, fg.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = fg,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title.uppercase(Locale.US),
            color = DmsTextSecondary,
            style = MaterialTheme.typography.labelMedium,
            letterSpacing = 1.1.sp
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                color = DmsTextMuted,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun DmsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentColor: Color = DmsEmerald
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) DmsTextPrimary else DmsTextMuted,
                style = MaterialTheme.typography.titleSmall
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = DmsPureBlack,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = DmsTextSecondary,
                uncheckedTrackColor = DmsSurfaceElevated,
                uncheckedBorderColor = DmsBorder
            )
        )
    }
}

@Composable
fun DmsKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = DmsTextPrimary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = DmsTextSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DmsNoticeBanner(
    icon: ImageVector,
    title: String,
    body: String,
    tone: BadgeTone,
    modifier: Modifier = Modifier
) {
    val (accent, bg) = when (tone) {
        BadgeTone.EMERALD -> DmsEmerald to DmsEmeraldBg
        BadgeTone.AMBER -> DmsAmber to DmsAmberBg
        BadgeTone.CRIMSON -> DmsCrimson to DmsCrimsonBg
        BadgeTone.NEUTRAL -> DmsTextSecondary to DmsSurfaceElevated
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = accent,
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = body,
                color = DmsTextPrimary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DmsPresetChipGrid(
    options: List<Pair<String, Long>>,
    selectedValue: Long,
    onSelect: (Long) -> Unit,
    onCustomClick: () -> Unit,
    isCustomSelected: Boolean,
    tagPrefix: String,
    modifier: Modifier = Modifier
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { (label, value) ->
            val selected = !isCustomSelected && selectedValue == value
            DmsChip(
                label = label,
                selected = selected,
                onClick = { onSelect(value) },
                testTag = "${tagPrefix}_$label"
            )
        }
        DmsChip(
            label = if (isCustomSelected) "Custom (${DmsFormatters.formatDurationMinutes(selectedValue)})" else "Custom",
            selected = isCustomSelected,
            onClick = onCustomClick,
            testTag = "${tagPrefix}_custom"
        )
    }
}

@Composable
fun DmsChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(6.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) DmsSurfaceElevated else DmsPureBlack,
        border = if (selected) {
            BorderStroke(1.dp, DmsBrandGradientBrush)
        } else {
            BorderStroke(1.dp, DmsBorder)
        },
        modifier = modifier
            .defaultMinSize(minHeight = 36.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) DmsTextPrimary else DmsTextSecondary,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun DmsDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(vertical = 8.dp),
        thickness = 1.dp,
        color = DmsBorder
    )
}

object DmsFormatters {
    private val utcTimeZone = java.util.TimeZone.getTimeZone("UTC")
    private val timestampFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
        timeZone = utcTimeZone
    }
    private val shortTimeFormat = SimpleDateFormat("MM-dd HH:mm:ss 'UTC'", Locale.US).apply {
        timeZone = utcTimeZone
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return "NEVER"
        return timestampFormat.format(Date(millis))
    }

    fun formatShortTimestamp(millis: Long): String {
        if (millis <= 0L) return "--"
        return shortTimeFormat.format(Date(millis))
    }

    fun formatCountdown(remainingMillis: Long): String {
        if (remainingMillis <= 0L) return "00:00:00"
        val totalSeconds = remainingMillis / 1000L
        val days = totalSeconds / 86_400L
        val hours = (totalSeconds % 86_400L) / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (days > 0L) {
            String.format(Locale.US, "%dd %02d:%02d:%02d", days, hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        }
    }

    fun formatDurationMinutes(minutes: Long): String {
        return when {
            minutes < 60L -> "${minutes}m"
            minutes < 1440L -> "${minutes / 60L}h"
            minutes < 10_080L -> "${minutes / 1440L}d"
            minutes < 43_200L -> "${minutes / 10_080L}w"
            minutes < 525_600L -> "${minutes / 43_200L}mo"
            else -> "${minutes / 525_600L}y"
        }
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
