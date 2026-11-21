package modeMagerID.i3arc.net.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    padding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = ModeTheme.colors
    val shape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 10.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.12f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(shape)
            .background(c.surface)
            .background(c.glassSurface)
            .background(
                Brush.verticalGradient(
                    colors = listOf(c.glassHighlight, Color.Transparent),
                    endY = 180f
                )
            )
            .border(1.dp, c.glassBorder, shape)
    ) {
        Column(modifier = Modifier.padding(padding), content = content)
    }
}

@Composable
fun SectionTitle(text: String) {
    val c = ModeTheme.colors
    Text(
        text = text,
        color = c.textPrimary,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
fun LineDivider() {
    val c = ModeTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(c.border)
    )
}

@Composable
fun StatusDot(color: Color) {
    Box(
        modifier = Modifier
            .size(8.dp)
            .background(color, CircleShape)
    )
}

@Composable
fun StatusPill(text: String, color: Color) {
    val c = ModeTheme.colors
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(c.glassSurfaceAlt)
            .border(1.dp, c.glassBorder, shape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusDot(color)
        Spacer(Modifier.width(8.dp))
        Text(text = text, color = c.textPrimary, fontSize = 12.sp)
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
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        StatusDot(if (ok) c.success else c.error)
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (ok) okText else offText,
            color = c.textPrimary,
            fontSize = 14.sp
        )
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onChange: (Boolean) -> Unit
) {
    val c = ModeTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = c.textPrimary, fontSize = 15.sp)
            if (subtitle != null) {
                Text(text = subtitle, color = c.textSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF101210),
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textSecondary,
                uncheckedTrackColor = c.surface2,
                uncheckedBorderColor = c.border
            )
        )
    }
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
    val c = ModeTheme.colors
    var text by remember { mutableStateOf(initial) }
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
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number
        ),
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = c.glassSurfaceAlt,
            focusedContainerColor = c.glassSurfaceAlt,
            disabledContainerColor = Color.Transparent,
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            disabledTextColor = c.textSecondary,
            cursorColor = c.accent,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.border,
            disabledBorderColor = c.border,
            focusedLabelColor = c.accent,
            unfocusedLabelColor = c.textSecondary,
            disabledLabelColor = c.textSecondary
        ),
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
    val c = ModeTheme.colors
    var text by remember { mutableStateOf(initial) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val filtered = raw.take(120)
            text = filtered
            onTextChange(filtered)
        },
        label = { Text(label) },
        enabled = enabled,
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = c.glassSurfaceAlt,
            focusedContainerColor = c.glassSurfaceAlt,
            disabledContainerColor = Color.Transparent,
            focusedTextColor = c.textPrimary,
            unfocusedTextColor = c.textPrimary,
            disabledTextColor = c.textSecondary,
            cursorColor = c.accent,
            focusedBorderColor = c.accent,
            unfocusedBorderColor = c.border,
            disabledBorderColor = c.border,
            focusedLabelColor = c.accent,
            unfocusedLabelColor = c.textSecondary,
            disabledLabelColor = c.textSecondary
        ),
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
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
                fontSize = 12.sp
            )
        } else {
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatRupiah(minPrice) + " sampai " + formatRupiah(maxPrice) + " (batas termasuk)",
                color = c.textSecondary,
                fontSize = 12.sp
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
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.shadow(
            elevation = if (enabled) 8.dp else 0.dp,
            shape = RoundedCornerShape(20.dp),
            ambientColor = (containerColor ?: c.accent).copy(alpha = 0.25f),
            spotColor = (containerColor ?: c.accent).copy(alpha = 0.35f)
        ),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor ?: c.accent,
            contentColor = contentColor ?: Color(0xFF101210),
            disabledContainerColor = c.glassSurfaceAlt,
            disabledContentColor = c.textSecondary
        )
    ) {
        Text(text = text, fontWeight = FontWeight.Bold)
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
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, c.glassBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.glassSurfaceAlt,
            contentColor = c.textPrimary,
            disabledContentColor = c.textSecondary
        )
    ) {
        Text(text = text)
    }
}
