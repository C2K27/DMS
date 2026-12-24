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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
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
import io.github.c2k27.dms.ui.theme.DmsActionPrimaryBg
import io.github.c2k27.dms.ui.theme.DmsActionPrimaryFg
import io.github.c2k27.dms.ui.theme.DmsAmber
import io.github.c2k27.dms.ui.theme.DmsAmberBg
import io.github.c2k27.dms.ui.theme.DmsBorder
import io.github.c2k27.dms.ui.theme.DmsBorderSubtle
import io.github.c2k27.dms.ui.theme.DmsCrimson
import io.github.c2k27.dms.ui.theme.DmsCrimsonBg
import io.github.c2k27.dms.ui.theme.DmsEmerald
import io.github.c2k27.dms.ui.theme.DmsEmeraldBg
import io.github.c2k27.dms.ui.theme.DmsHairline
import io.github.c2k27.dms.ui.theme.DmsPureBlack
import io.github.c2k27.dms.ui.theme.DmsSlateBg
import io.github.c2k27.dms.ui.theme.DmsSurface
import io.github.c2k27.dms.ui.theme.DmsSurfaceElevated
import io.github.c2k27.dms.ui.theme.DmsSurfaceFocused
import io.github.c2k27.dms.ui.theme.DmsSurfaceRecessed
import io.github.c2k27.dms.ui.theme.DmsTextMuted
import io.github.c2k27.dms.ui.theme.DmsTextPrimary
import io.github.c2k27.dms.ui.theme.DmsTextSecondary
import io.github.c2k27.dms.ui.theme.IbmPlexMonoFontFamily
import io.github.c2k27.dms.ui.theme.IbmPlexSansFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class BadgeTone {
    EMERALD, AMBER, CRIMSON, NEUTRAL
}

/**
 * Quiet tonal hardware panel with subtle surface lift, whisper-thin hairline stroke,
 * generous internal breathing room, and zero drop shadows or neon borders.
 */
@Composable
fun DmsCard(
    modifier: Modifier = Modifier,
    activeFocus: Boolean = false,
    borderColor: Color = DmsHairline,
    containerColor: Color = DmsSurface,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(14.dp)
    val resolvedSurface = if (activeFocus && containerColor == DmsSurface) DmsSurfaceFocused else containerColor
    val resolvedBorder = if (activeFocus && borderColor == DmsHairline) DmsBorderSubtle else borderColor

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(resolvedSurface)
            .border(width = 0.75.dp, color = resolvedBorder, shape = shape)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        content = content
    )
}

/**
 * Custom recessed input field color palette shared across DMS forms and dialogs.
 */
@Composable
fun dmsTextFieldColors(
    focusedBorderColor: Color = DmsActionPrimaryBg
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorderColor,
    unfocusedBorderColor = DmsBorderSubtle,
    disabledBorderColor = DmsHairline,
    focusedContainerColor = DmsSurfaceRecessed,
    unfocusedContainerColor = DmsSurfaceRecessed,
    disabledContainerColor = DmsSurfaceRecessed.copy(alpha = 0.6f),
    focusedTextColor = DmsTextPrimary,
    unfocusedTextColor = DmsTextPrimary,
    disabledTextColor = DmsTextMuted,
    focusedLabelColor = DmsTextSecondary,
    unfocusedLabelColor = DmsTextMuted,
    cursorColor = focusedBorderColor
)

/**
 * High-craft monochrome primary action button tailored for dark obsidian surfaces.
 */
@Composable
fun DmsPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = DmsActionPrimaryBg,
            contentColor = DmsActionPrimaryFg,
            disabledContainerColor = DmsSurfaceElevated,
            disabledContentColor = DmsTextMuted
        ),
        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
        modifier = taggedModifier.defaultMinSize(minHeight = 48.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            fontFamily = IbmPlexSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Quiet secondary hairline button sitting on a dark anodized elevated surface.
 */
@Composable
fun DmsSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentTextColor: Color = DmsTextPrimary,
    borderColor: Color = DmsBorderSubtle,
    testTag: String? = null
) {
    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        border = BorderStroke(1.dp, if (enabled) borderColor else DmsHairline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = DmsSurfaceElevated,
            contentColor = accentTextColor,
            disabledContainerColor = DmsSurface,
            disabledContentColor = DmsTextMuted
        ),
        modifier = taggedModifier.defaultMinSize(minHeight = 48.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(7.dp))
        }
        Text(
            text = text,
            fontFamily = IbmPlexSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Restrained destructive button using desaturated crimson surface and hairline stroke.
 */
@Composable
fun DmsDestructiveButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    filled: Boolean = false,
    testTag: String? = null
) {
    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier
    if (filled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = DmsCrimson,
                contentColor = DmsTextPrimary,
                disabledContainerColor = DmsSurfaceElevated,
                disabledContentColor = DmsTextMuted
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp, 0.dp, 0.dp, 0.dp),
            modifier = taggedModifier.defaultMinSize(minHeight = 48.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(
                text = text,
                fontFamily = IbmPlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            border = BorderStroke(1.dp, if (enabled) DmsCrimson.copy(alpha = 0.45f) else DmsHairline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = DmsCrimsonBg,
                contentColor = DmsCrimson,
                disabledContainerColor = DmsSurface,
                disabledContentColor = DmsTextMuted
            ),
            modifier = taggedModifier.defaultMinSize(minHeight = 48.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(7.dp))
            }
            Text(
                text = text,
                fontFamily = IbmPlexSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Pill status indicator with a crisp solid dot and calm tabular mono text.
 */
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
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(0.75.dp, fg.copy(alpha = 0.30f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(fg)
        )
        Text(
            text = text,
            color = fg,
            fontFamily = IbmPlexMonoFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.5.sp,
            letterSpacing = 0.6.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Editorial section heading with deliberate vertical rhythm and quiet mono metadata.
 */
@Composable
fun SectionHeader(
    title: String,
    trailing: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = DmsTextPrimary,
            style = MaterialTheme.typography.titleMedium
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing.uppercase(Locale.US),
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
            .defaultMinSize(minHeight = 56.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (enabled) DmsTextPrimary else DmsTextMuted,
                style = MaterialTheme.typography.titleSmall
            )
            if (subtitle.isNotBlank()) {
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    color = DmsTextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = DmsPureBlack,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = DmsTextSecondary,
                uncheckedTrackColor = DmsSurfaceRecessed,
                uncheckedBorderColor = DmsBorderSubtle,
                disabledUncheckedBorderColor = DmsHairline,
                disabledUncheckedTrackColor = DmsSurfaceRecessed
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
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = DmsTextSecondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            color = valueColor,
            fontFamily = IbmPlexMonoFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Left-accented editorial hardware notice strip replacing heavy full-border alert boxes.
 */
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
        BadgeTone.NEUTRAL -> DmsTextSecondary to DmsSurface
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.75.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(accent.copy(alpha = 0.85f))
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accent,
                modifier = Modifier
                    .padding(top = 1.dp)
                    .size(17.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = accent,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = body,
                    color = DmsTextPrimary.copy(alpha = 0.90f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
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
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
    val shape = RoundedCornerShape(999.dp)
    Surface(
        onClick = onClick,
        shape = shape,
        color = if (selected) DmsActionPrimaryBg else DmsSurfaceRecessed,
        border = if (selected) {
            BorderStroke(1.dp, DmsActionPrimaryBg)
        } else {
            BorderStroke(0.75.dp, DmsBorderSubtle)
        },
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) DmsActionPrimaryFg else DmsTextSecondary,
                fontFamily = IbmPlexMonoFontFamily,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
fun DmsDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.padding(vertical = 6.dp),
        thickness = 0.75.dp,
        color = DmsHairline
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
