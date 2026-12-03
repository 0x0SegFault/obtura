package app.obtura.ui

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.obtura.R
import kotlin.random.Random
import app.obtura.ui.theme.Typewriter
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithCache
import app.obtura.ui.theme.BoxShape
import app.obtura.ui.theme.LocalPrint

/**
 * Card for every content block, in old print style: an ink frame with a hard offset shadow,
 * and a condensed title in capitals over a ruled line.
 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val print = LocalPrint.current
    Surface(
        modifier = modifier.fillMaxWidth().inkShadow(print.shadow).padding(end = SHADOW, bottom = SHADOW),
        shape = BoxShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(2.dp, print.ink),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (icon != null) {
                            IconBadge(icon, MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(title.uppercase(), style = MaterialTheme.typography.titleMedium)
                    }
                    HorizontalDivider(thickness = 2.dp, color = print.ink)
                }
            }
            content()
        }
    }
}

private val SHADOW = 5.dp

/** Hard shadow drawn down and right of the element, as in old print layouts. Leaves room with padding after it. */
fun Modifier.inkShadow(color: Color, offset: Dp = SHADOW): Modifier = drawBehind {
    val o = offset.toPx()
    drawRect(color, Offset(o, o), Size(size.width - o, size.height - o))
}

/** Small square badge with an icon, framed in the accent colour. */
@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).clip(BoxShape).background(tint.copy(alpha = 0.12f)).border(1.5.dp, tint, BoxShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.55f))
    }
}

/** Faint ink specks on the page, like newsprint. Drawn once per size. */
fun Modifier.paperGrain(color: Color): Modifier = drawWithCache {
    val rnd = Random(7)
    val n = (size.width * size.height / 700f).toInt().coerceAtMost(6000)
    val points = List(n) { Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height) }
    onDrawBehind { drawPoints(points, PointMode.Points, color, strokeWidth = 1.7f) }
}

/**
 * A frame of 35 mm film around [content]: black base, sprocket holes above and below,
 * and the frame number printed on the edge in amber, as on a contact sheet.
 */
@Composable
fun FilmFrame(number: Int?, content: @Composable () -> Unit) {
    val hole = MaterialTheme.colorScheme.background
    Box(
        Modifier.background(Color(0xFF1A1714)).drawBehind {
            val w = 5.dp.toPx(); val h = 4.dp.toPx(); val step = 10.dp.toPx(); val m = 3.dp.toPx()
            var x = step / 2 - w / 2
            while (x + w < size.width) {
                drawRoundRect(hole, Offset(x, m), Size(w, h), CornerRadius(1.5f))
                drawRoundRect(hole, Offset(x, size.height - m - h), Size(w, h), CornerRadius(1.5f))
                x += step
            }
        }.padding(horizontal = 6.dp, vertical = 12.dp),
    ) {
        content()
        if (number != null) Text("▸$number", Modifier.align(Alignment.BottomEnd).offset(y = 11.dp).background(Color(0xFF1A1714)).padding(horizontal = 2.dp),
            color = Color(0xFFFFB23E),
            fontFamily = Typewriter, fontWeight = FontWeight.Bold, fontSize = 8.sp, lineHeight = 8.sp)
    }
}

/** A rubber stamp: capitals in a frame, slightly turned. */
@Composable
fun Stamp(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier.rotate(-7f).border(2.dp, color, BoxShape).padding(horizontal = 6.dp, vertical = 1.dp),
        color = color, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, letterSpacing = 0.1.em,
    )
}

@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Single-choice row of chips: the chosen one is filled, like a stamped box. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            FilterChip(
                selected = selected == i,
                onClick = { onSelect(i) },
                label = { Text(label) },
                shape = BoxShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accent,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true, selected = selected == i,
                    borderColor = MaterialTheme.colorScheme.outline,
                    selectedBorderColor = LocalPrint.current.ink, selectedBorderWidth = 1.5.dp,
                ),
            )
        }
    }
}

/** "- value +" stepper. */
@Composable
fun Stepper(label: String, canMinus: Boolean, canPlus: Boolean, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FilledTonalIconButton(onClick = onMinus, enabled = canMinus, shape = BoxShape) {
            Icon(Icons.Filled.Remove, stringResource(R.string.decrease))
        }
        Text(label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.widthIn(min = 96.dp), textAlign = TextAlign.Center)
        FilledTonalIconButton(onClick = onPlus, enabled = canPlus, shape = BoxShape) {
            Icon(Icons.Filled.Add, stringResource(R.string.increase))
        }
    }
}

@Composable
fun Divider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

@Composable
private fun RowStart(icon: ImageVector?, title: String, subtitle: String?, modifier: Modifier, danger: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            IconBadge(icon, if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(14.dp))
        }
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge,
                color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) Hint(subtitle)
        }
    }
}

@Composable
fun SwitchRow(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Switch) { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowStart(icon, title, subtitle, Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
fun ClickRow(icon: ImageVector?, title: String, subtitle: String?, danger: Boolean = false, onClick: () -> Unit) {
    RowStart(icon, title, subtitle,
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick), danger)
}

@Composable
fun ConfirmDialog(title: String, text: String, confirm: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Asks for a backup password; when [confirmTwice] the password must be typed twice and be 8+ characters. */
@Composable
fun PasswordDialog(title: String, confirmTwice: Boolean, onDone: (CharArray) -> Unit, onDismiss: () -> Unit) {
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    val tooShort = confirmTwice && pw.length < 8
    val mismatch = confirmTwice && pw != pw2
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (confirmTwice) Text(stringResource(R.string.backup_password_explain))
                OutlinedTextField(
                    value = pw, onValueChange = { pw = it },
                    label = { Text(stringResource(R.string.password)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    supportingText = if (confirmTwice && pw.isNotEmpty() && tooShort) {
                        { Text(stringResource(R.string.password_too_short)) }
                    } else null,
                )
                if (confirmTwice) {
                    OutlinedTextField(
                        value = pw2, onValueChange = { pw2 = it },
                        label = { Text(stringResource(R.string.password_repeat)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = pw2.isNotEmpty() && mismatch,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = pw.isNotEmpty() && !tooShort && !mismatch, onClick = { onDone(pw.toCharArray()); onDismiss() }) {
                Text(stringResource(R.string.ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
