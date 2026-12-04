package app.obtura.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.obtura.R
import app.obtura.ui.theme.LocalPrint
import app.obtura.ui.theme.Oswald
import app.obtura.ui.theme.Typewriter
import kotlin.math.cos
import kotlin.math.sin

/** One line: the name on the left, settings on the right, over a thick and a thin rule. */
@Composable
fun Header(onSettings: () -> Unit) {
    val ink = LocalPrint.current.ink
    Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
            Iris(Modifier.size(22.dp), open = 1f, turn = 0f)
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.app_name).uppercase(), Modifier.weight(1f), fontFamily = Oswald,
                fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 0.18.em)
            IconButton(onClick = onSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.settings)) }
        }
        HorizontalDivider(thickness = 2.dp, color = ink)
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(thickness = 1.dp, color = ink)
    }
}

/** Tabs inside a screen, as printed section heads: capitals, the chosen one underlined. */
@Composable
fun SubTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val ink = LocalPrint.current.ink
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Column(
                Modifier.width(IntrinsicSize.Max).selectable(on, role = Role.Tab) { onSelect(i) }.padding(top = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(label.uppercase(), fontFamily = Oswald, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 15.sp, letterSpacing = 0.08.em,
                    color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.height(3.dp).fillMaxWidth().background(if (on) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent))
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), thickness = 1.dp, color = ink.copy(alpha = 0.3f))
}

class NavItem(val label: String, val icon: ImageVector)

/** Slim bottom bar: icon and label side by side, a rule on top, the chosen one in ink with a bar. */
@Composable
fun NavBar(items: List<NavItem>, selected: Int, onSelect: (Int) -> Unit) {
    val ink = LocalPrint.current.ink
    Column(Modifier.background(MaterialTheme.colorScheme.background).navigationBarsPadding()) {
        HorizontalDivider(thickness = 2.dp, color = ink)
        Row(Modifier.fillMaxWidth().height(52.dp)) {
            items.forEachIndexed { i, item ->
                val on = i == selected
                val color = if (on) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f).fillMaxSize().selectable(on, role = Role.Tab) { onSelect(i) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.height(3.dp).fillMaxWidth(0.5f).background(if (on) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent))
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(item.icon, null, Modifier.size(20.dp), tint = color)
                        Spacer(Modifier.size(6.dp))
                        Text(item.label.uppercase(), color = color, fontFamily = Oswald, fontSize = 13.sp, letterSpacing = 0.06.em,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** The Obtura iris: a ring and six blades around an opening. [open] 0 = closed, 1 = as in the icon. */
@Composable
fun Iris(modifier: Modifier, open: Float, turn: Float, stroke: Float = 0.06f) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val r = size.minDimension / 2
        val c = Offset(size.width / 2, size.height / 2)
        val w = r * stroke * 1.5f
        drawCircle(color, r - w / 2, c, style = Stroke(w))
        // Hexagon opening (0.4 of the ring in the icon) and the blade edges from its corners.
        val h = r * (0.06f + 0.34f * open)
        rotate(turn, c) {
            val corners = (0 until 6).map { k ->
                val a = Math.toRadians(30.0 + 60.0 * k)
                Offset(c.x + h * cos(a).toFloat(), c.y + h * sin(a).toFloat())
            }
            drawPath(Path().apply { corners.forEachIndexed { k, p -> if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }; close() },
                color, style = Stroke(w * 0.7f, join = StrokeJoin.Round))
            corners.forEachIndexed { k, p ->
                // Each blade edge goes on from a corner, in the direction of the side that ends there, out to the ring.
                val prev = corners[(k + 5) % 6]
                val dx = p.x - prev.x; val dy = p.y - prev.y
                val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
                val ux = dx / len; val uy = dy / len
                val px = p.x - c.x; val py = p.y - c.y
                val reach = r * 0.92f
                val b = ux * px + uy * py
                val t = -b + kotlin.math.sqrt((b * b - (px * px + py * py - reach * reach)).coerceAtLeast(0f))
                drawLine(color, p, Offset(p.x + ux * t, p.y + uy * t), w * 0.7f, StrokeCap.Round)
            }
        }
    }
}

/**
 * Opening screen, once per start: the iris opens, the name appears, then it fades into the app.
 * Tap to skip. With animations off in Android, it is shown only briefly.
 */
@Composable
fun Splash(onDone: () -> Unit) {
    val open = remember { Animatable(0f) }
    val title = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        open.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        title.animateTo(1f, tween(450))
        kotlinx.coroutines.delay(350)
        fade.animateTo(0f, tween(350))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().alpha(fade.value).background(MaterialTheme.colorScheme.background)
            .clickable(onClickLabel = stringResource(R.string.skip)) { onDone() },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Iris(Modifier.size(132.dp), open = open.value, turn = (1f - open.value) * 60f)
            Spacer(Modifier.height(28.dp))
            Text(stringResource(R.string.app_name).uppercase(), Modifier.alpha(title.value), fontFamily = Oswald,
                fontWeight = FontWeight.Bold, fontSize = 44.sp, letterSpacing = (0.1f + 0.2f * title.value).em)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.splash_tagline).uppercase(), Modifier.alpha(title.value), fontFamily = Typewriter,
                fontSize = 12.sp, letterSpacing = 0.08.em, textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
