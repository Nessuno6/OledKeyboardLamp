package com.oneui.oledkeyboardlamp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import com.oneui.oledkeyboardlamp.ui.theme.OneUi
import com.oneui.oledkeyboardlamp.ui.theme.OneUiDimens
import com.oneui.oledkeyboardlamp.ui.theme.OneUiShapes
import com.oneui.oledkeyboardlamp.ui.theme.RecoilKind
import com.oneui.oledkeyboardlamp.ui.theme.recoilClickable

@Composable
fun OneUiCardGroup(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(OneUiShapes.Card)
            .background(OneUi.colors.surface),
        content = content,
    )
}

@Composable
fun OneUiSectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = OneUi.type.sectionLabel,
        color = OneUi.colors.onSurfaceVariant,
        modifier = modifier.padding(start = 14.dp, top = 16.dp, bottom = 8.dp),
    )
}

@Composable
fun OneUiListRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    value: String? = null,
    valueColor: Color = OneUi.colors.accent,
    leadingIcon: Painter? = null,
    leadingCircleColor: Color? = null,
    showDivider: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val c = OneUi.colors
    Column(modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = if (summary != null || value != null) OneUiDimens.ListRowDouble else OneUiDimens.ListRowSingle)
                .then(
                    if (onClick != null) {
                        Modifier.recoilClickable(RecoilKind.List, RectangleShape, onClick = onClick)
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                if (leadingCircleColor != null) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(leadingCircleColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painter = leadingIcon,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                } else {
                    Icon(
                        painter = leadingIcon,
                        contentDescription = null,
                        tint = c.onSurface,
                        modifier = Modifier.size(OneUiDimens.IconSize),
                    )
                }
                Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = OneUi.type.listPrimary, color = c.onSurface)
                if (value != null) {
                    Text(value, style = OneUi.type.listSecondary, color = valueColor)
                }
                if (summary != null) {
                    Text(summary, style = OneUi.type.listSecondary, color = c.onSurfaceVariant)
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(
                    start = if (leadingIcon != null) 60.dp else 16.dp,
                    end = 16.dp,
                ),
                thickness = 0.5.dp,
                color = c.divider,
            )
        }
    }
}

@Composable
fun OneUiSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val c = OneUi.colors
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = c.onSurface,
            checkedTrackColor = c.accent,
            uncheckedThumbColor = c.onSurfaceVariant,
            uncheckedTrackColor = c.surfaceContainerHigh,
            uncheckedBorderColor = Color.Transparent,
            checkedBorderColor = Color.Transparent,
        ),
    )
}

@Composable
fun OneUiSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    showDivider: Boolean = true,
) {
    val c = OneUi.colors
    Column(modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = OneUi.type.listPrimary,
                    color = if (enabled) c.onSurface else c.onSurfaceTertiary,
                )
                Text(
                    text = valueLabel,
                    style = OneUi.type.chip,
                    color = if (enabled) c.accent else c.onSurfaceTertiary,
                )
            }
            if (summary != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = OneUi.type.listSecondary,
                    color = c.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(4.dp))
            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = onValueChange,
                valueRange = valueRange,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.surfaceContainerHigh,
                    disabledThumbColor = c.onSurfaceTertiary,
                    disabledActiveTrackColor = c.surfaceContainerHigh,
                ),
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                thickness = 0.5.dp,
                color = c.divider,
            )
        }
    }
}

@Composable
fun OneUiChip(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val c = OneUi.colors
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(CircleShape)
            .background(if (selected) c.selectedCapsule else Color.Transparent)
            .recoilClickable(RecoilKind.Button, CircleShape, onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = OneUi.type.chip,
            color = if (selected) c.onSurface else c.onSurfaceVariant,
        )
    }
}

@Composable
fun OneUiCapsuleButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = OneUi.colors
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(c.surfaceContainer)
            .recoilClickable(RecoilKind.Button, CircleShape, enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = OneUi.type.button,
            color = c.onSurface.copy(alpha = if (enabled) 1f else 0.4f),
        )
    }
}
