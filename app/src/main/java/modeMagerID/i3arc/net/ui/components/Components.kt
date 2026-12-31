package modeMagerID.i3arc.net.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.ui.theme.ModeTheme

fun groupThousands(value: Int): String {
    val digits = value.toString()
    val sb = StringBuilder()
    digits.reversed().forEachIndexed { i, ch ->
        if (i > 0 && i % 3 == 0) sb.append('.')
        sb.append(ch)
    }
    return sb.reverse().toString()
}

fun formatRupiah(value: Int): String = "Rp" + groupThousands(value)

fun formatMeters(value: Int): String = groupThousands(value) + " m"

private val OnAccent = Color(0xFF071311)
private val CardShape = RoundedCornerShape(20.dp)
private val ControlShape = RoundedCornerShape(14.dp)

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = ModeTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(c.surface)
            .border(1.dp, c.border, CardShape)
            .padding(padding),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, info: String? = null) {
    val c = ModeTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = text,
            color = c.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (!info.isNullOrBlank()) {
            Spacer(Modifier.width(6.dp))
            InfoBadge(title = text, message = info)
        }
    }
}

@Composable
fun InfoBadge(title: String, message: String) {
    val c = ModeTheme.colors
    var open by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(c.surface2)
            .border(1.dp, c.border, CircleShape)
            .clickable { open = true },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "i",
            color = c.textSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }

    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            containerColor = c.surface,
            titleContentColor = c.textPrimary,
            textContentColor = c.textSecondary,
            shape = CardShape,
            title = {
                Text(
                    text = title,
                    color = c.textPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = message,
                    color = c.textSecondary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { open = false }) {
                    Text("Mengerti", color = c.accent, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }
}

@Composable
fun LineDivider() {
    val c = ModeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(c.border.copy(alpha = 0.65f))
    )
}

@Composable
fun StatusDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
fun StatusPill(text: String, color: Color) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(color)
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            color = color,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun StatusChip(label: String, ok: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val c = ModeTheme.colors
    val dot = if (ok) c.success else c.error
    val borderCol = if (ok) c.border else c.error.copy(alpha = 0.45f)
    val mod = modifier
        .clip(ControlShape)
        .background(c.surface2)
        .border(1.dp, borderCol, ControlShape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(horizontal = 10.dp, vertical = 8.dp)
    Row(
        modifier = mod,
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(dot)
        Spacer(Modifier.width(7.dp))
        Text(
            text = label,
            color = c.textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun StatusLine(label: String, ok: Boolean, okText: String, offText: String) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = c.textSecondary,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        StatusDot(if (ok) c.success else c.error)
        Spacer(Modifier.width(7.dp))
        Text(
            text = if (ok) okText else offText,
            color = c.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun CyberpunkSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = ModeTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val trackBg by animateColorAsState(
        targetValue = when {
            !enabled -> c.surface2.copy(alpha = 0.45f)
            checked -> c.accent.copy(alpha = 0.25f)
            else -> c.surface2
        },
        animationSpec = tween(160),
        label = "switchTrackBg"
    )
    val borderCol by animateColorAsState(
        targetValue = when {
            !enabled -> c.border.copy(alpha = 0.55f)
            checked -> c.accent.copy(alpha = 0.65f)
            else -> c.border
        },
        animationSpec = tween(160),
        label = "switchBorder"
    )
    val thumbBg by animateColorAsState(
        targetValue = when {
            !enabled -> c.textSecondary.copy(alpha = 0.35f)
            checked -> c.accent
            else -> c.textSecondary
        },
        animationSpec = tween(160),
        label = "switchThumb"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 23.dp else 3.dp,
        animationSpec = tween(160),
        label = "switchOffset"
    )

    Box(
        modifier = modifier
            .width(48.dp)
            .height(28.dp)
            .clip(CircleShape)
            .background(trackBg)
            .border(1.dp, borderCol, CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(thumbBg)
        )
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    badge: String? = null,
    info: String? = null,
    enabled: Boolean = true
) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    color = if (enabled) c.textPrimary else c.textSecondary.copy(alpha = 0.45f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (!info.isNullOrBlank()) {
                    Spacer(Modifier.width(6.dp))
                    InfoBadge(title = title, message = info)
                }
                if (!badge.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = badge,
                        color = if (enabled) c.accent else c.textSecondary.copy(alpha = 0.45f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(
                                if (enabled) c.accent.copy(alpha = 0.14f)
                                else c.surface2.copy(alpha = 0.6f)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    color = if (enabled) c.textSecondary else c.textSecondary.copy(alpha = 0.4f),
                    fontSize = 12.sp
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        CyberpunkSwitch(
            checked = checked,
            onCheckedChange = onChange,
            enabled = enabled
        )
    }
}

@Composable
fun ToggleDropdownRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    options: List<String>,
    selectedIndex: Int,
    onSelectOption: (Int) -> Unit,
    info: String? = null
) {
    val c = ModeTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.getOrElse(selectedIndex) { options.firstOrNull() ?: "" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!info.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                InfoBadge(title = title, message = info)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface2)
                    .border(
                        1.dp,
                        if (checked) c.accent.copy(alpha = 0.45f) else c.border,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { expanded = true }
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    color = if (checked) c.accent else c.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Pilih mode",
                    tint = if (checked) c.accent else c.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(c.surface)
            ) {
                options.forEachIndexed { idx, label ->
                    val isSelected = idx == selectedIndex
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                color = if (isSelected) c.accent else c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectOption(idx)
                        }
                    )
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        CyberpunkSwitch(
            checked = checked,
            onCheckedChange = onChange
        )
    }
}

@Composable
fun DropdownRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelectOption: (Int) -> Unit,
    info: String? = null
) {
    val c = ModeTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.getOrElse(selectedIndex) { options.firstOrNull() ?: "" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = c.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!info.isNullOrBlank()) {
                Spacer(Modifier.width(6.dp))
                InfoBadge(title = title, message = info)
            }
        }
        Spacer(Modifier.width(8.dp))
        Box {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(c.surface2)
                    .border(
                        1.dp,
                        if (selectedIndex > 0) c.accent.copy(alpha = 0.45f) else c.border,
                        RoundedCornerShape(10.dp)
                    )
                    .clickable { expanded = true }
                    .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    color = if (selectedIndex > 0) c.accent else c.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Pilih mode",
                    tint = if (selectedIndex > 0) c.accent else c.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.background(c.surface)
            ) {
                options.forEachIndexed { idx, label ->
                    val isSelected = idx == selectedIndex
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = label,
                                color = if (isSelected) c.accent else c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        onClick = {
                            expanded = false
                            onSelectOption(idx)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SegmentedControl(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ModeTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(ControlShape)
            .background(c.surface2)
            .border(1.dp, c.border, ControlShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (sel) c.accent else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (sel) OnAccent else c.textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun fieldColors() = ModeTheme.colors.let { c ->
    OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = c.surface2,
        focusedContainerColor = c.surface2,
        disabledContainerColor = c.surface2.copy(alpha = 0.4f),
        focusedTextColor = c.textPrimary,
        unfocusedTextColor = c.textPrimary,
        disabledTextColor = c.textSecondary.copy(alpha = 0.45f),
        cursorColor = c.cyan,
        focusedBorderColor = c.cyan,
        unfocusedBorderColor = c.border,
        disabledBorderColor = c.border.copy(alpha = 0.45f),
        focusedLabelColor = c.cyan,
        unfocusedLabelColor = c.textSecondary,
        disabledLabelColor = c.textSecondary.copy(alpha = 0.45f)
    )
}

@Composable
fun NumberField(
    label: String,
    initial: String,
    enabled: Boolean,
    decimal: Boolean,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onTextChange: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    LaunchedEffect(initial) {
        if (text != initial && initial.isNotEmpty()) {
            val curNum = text.replace(',', '.').toDoubleOrNull()
            val initNum = initial.replace(',', '.').toDoubleOrNull()
            if (curNum != initNum) text = initial
        }
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = if (decimal) {
                raw.filter { it.isDigit() || it == '.' || it == ',' }.take(4)
            } else {
                raw.filter { it.isDigit() }.take(7)
            }
            text = filtered
            onTextChange(filtered)
        },
        label = { Text(label, fontSize = 12.sp) },
        enabled = enabled,
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        shape = ControlShape,
        colors = fieldColors(),
        modifier = modifier
    )
}

@Composable
fun KeywordField(
    label: String,
    initial: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onTextChange: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    LaunchedEffect(initial) {
        if (text != initial) text = initial
    }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = raw.take(120)
            text = filtered
            onTextChange(filtered)
        },
        label = { Text(label, fontSize = 12.sp) },
        enabled = enabled,
        singleLine = true,
        shape = ControlShape,
        colors = fieldColors(),
        modifier = modifier
    )
}

@Composable
fun PriceRangeInput(
    enabled: Boolean,
    minPrice: Int,
    maxPrice: Int,
    onMinChange: (Int) -> Unit,
    onMaxChange: (Int) -> Unit
) {
    val c = ModeTheme.colors
    val invalid = minPrice > maxPrice
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NumberField(
                label = "Minimum (Rp)",
                initial = minPrice.toString(),
                enabled = enabled,
                decimal = false,
                isError = invalid,
                modifier = Modifier.weight(1f),
                onTextChange = { onMinChange(it.toIntOrNull() ?: 0) }
            )
            NumberField(
                label = "Maksimum (Rp)",
                initial = maxPrice.toString(),
                enabled = enabled,
                decimal = false,
                isError = invalid,
                modifier = Modifier.weight(1f),
                onTextChange = { onMaxChange(it.toIntOrNull() ?: 0) }
            )
        }
        if (invalid) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Harga minimum tidak boleh melebihi maksimum",
                color = c.error,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null,
    contentColor: Color? = null
) {
    val c = ModeTheme.colors
    val bg by animateColorAsState(containerColor ?: c.accent, tween(130), label = "btnBg")
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = ControlShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = contentColor ?: OnAccent,
            disabledContainerColor = c.surface2,
            disabledContentColor = c.textSecondary
        )
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            maxLines = 1
        )
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = ModeTheme.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = ControlShape,
        border = BorderStroke(1.dp, c.border),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            contentColor = c.accent,
            disabledContainerColor = Color.Transparent,
            disabledContentColor = c.textSecondary
        )
    ) {
        Text(
            text = text,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp,
            maxLines = 1
        )
    }
}

@Composable
fun CompactMoneyField(
    label: String,
    value: Int,
    onValue: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    NumberField(
        label = label,
        initial = value.toString(),
        enabled = enabled,
        decimal = false,
        isError = false,
        modifier = modifier,
        onTextChange = { onValue(it.toIntOrNull() ?: 0) }
    )
}

@Composable
fun CompactMetersField(
    label: String,
    meters: Int,
    onMeters: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    NumberField(
        label = label,
        initial = meters.toString(),
        enabled = enabled,
        decimal = false,
        isError = false,
        modifier = modifier.fillMaxWidth(),
        onTextChange = { onMeters(it.toIntOrNull() ?: 0) }
    )
}

@Composable
fun CompactDecimalField(
    label: String,
    value: Double,
    onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    NumberField(
        label = label,
        initial = String.format(java.util.Locale.US, "%.2f", value),
        enabled = enabled,
        decimal = true,
        isError = false,
        modifier = modifier.fillMaxWidth(),
        onTextChange = { raw ->
            val v = raw.replace(',', '.').toDoubleOrNull()
            if (v != null) onValue(v.coerceIn(0.0, 5.0))
        }
    )
}

@Composable
fun CompactIntField(
    label: String,
    value: Int,
    onValue: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    NumberField(
        label = label,
        initial = value.toString(),
        enabled = enabled,
        decimal = false,
        isError = false,
        modifier = modifier.fillMaxWidth(),
        onTextChange = { raw ->
            val v = raw.toIntOrNull()
            if (v != null) onValue(v.coerceAtLeast(0))
            else if (raw.isEmpty()) onValue(0)
        }
    )
}
