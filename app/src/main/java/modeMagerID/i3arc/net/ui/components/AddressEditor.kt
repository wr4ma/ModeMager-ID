package modeMagerID.i3arc.net.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import modeMagerID.i3arc.net.data.AddressTemplates
import modeMagerID.i3arc.net.ui.theme.ModeTheme

/**
 * Editor daftar kata kunci alamat (Whitelist / Blacklist) dengan dropdown template wilayah.
 * Memilih template menambahkan kata kunci wilayah itu ke isian, tanpa menghapus yang sudah ada.
 */
@Composable
fun AddressListEditor(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = ModeTheme.colors
    var menuOpen by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.surface2)
                    .clickable { menuOpen = true }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tambah template wilayah",
                    color = c.textPrimary,
                    fontSize = 14.sp,
                    modifier = Modifier.weight(1f)
                )
                Text(text = "▾", color = c.textSecondary, fontSize = 16.sp)
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                modifier = Modifier.background(c.surface2)
            ) {
                AddressTemplates.all.forEach { template ->
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = template.name,
                                    color = c.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = template.keywords.size.toString() + " kata kunci",
                                    color = c.textSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        },
                        onClick = {
                            onValueChange(AddressTemplates.merge(value, template))
                            menuOpen = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.take(4000)) },
            label = { Text(label) },
            minLines = 2,
            maxLines = 6,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors(),
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = AddressTemplates.count(value).toString() + " kata kunci",
                color = c.textSecondary,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onValueChange("") }, enabled = value.isNotEmpty()) {
                Text(
                    text = "Kosongkan",
                    color = if (value.isNotEmpty()) c.error else c.textSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun AddressTemplatePickerDialog(
    title: String,
    subtitle: String,
    currentRaw: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val c = ModeTheme.colors
    var draft by remember { mutableStateOf(currentRaw) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        titleContentColor = c.textPrimary,
        textContentColor = c.textSecondary,
        title = {
            Column {
                Text(
                    text = ">_ ${title.uppercase()}",
                    color = c.accent,
                    fontSize = 14.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    fontSize = 11.sp
                )
            }
        },
        text = {
            AddressListEditor(
                label = "Kata kunci tujuan (pisah koma)",
                value = draft,
                onValueChange = { draft = it }
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text(
                    text = "SIMPAN",
                    color = c.accent,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "BATAL",
                    color = c.textSecondary,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                )
            }
        }
    )
}
