package modeMagerID.i3arc.net.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch
import modeMagerID.i3arc.net.ui.theme.ModeTheme

@Composable
fun SplashScreen() {
    val c = ModeTheme.colors

    val scaleAnim = remember { Animatable(0.76f) }
    val alphaAnim = remember { Animatable(0f) }
    val bootProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            alphaAnim.animateTo(1f, animationSpec = tween(260, easing = FastOutSlowInEasing))
        }
        launch {
            scaleAnim.animateTo(1f, animationSpec = tween(380, easing = FastOutSlowInEasing))
        }
        launch {
            bootProgress.animateTo(1f, animationSpec = tween(1050, easing = LinearEasing))
        }
    }

    val infinite = rememberInfiniteTransition(label = "logoAnim")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "outerAngle"
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "innerAngle"
    )
    val scanRatio by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scanRatio"
    )
    val cursorAlpha by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 0.15f,
        animationSpec = infiniteRepeatable(tween(360, easing = LinearEasing), RepeatMode.Reverse),
        label = "cursorAlpha"
    )

    val brandTitle = "MODEMAGER"
    val visibleChars = (bootProgress.value * brandTitle.length).toInt().coerceIn(1, brandTitle.length)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    alpha = alphaAnim.value
                }
                .clip(RoundedCornerShape(10.dp))
                .background(c.surface)
                .border(1.dp, c.border, RoundedCornerShape(10.dp))
                .padding(horizontal = 28.dp, vertical = 22.dp)
        ) {
            Box(
                modifier = Modifier.size(96.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val outerRadius = size.minDimension * 0.45f
                    val innerRadius = size.minDimension * 0.34f
                    val hexRadius = size.minDimension * 0.25f

                    rotate(outerAngle, pivot = center) {
                        val arcRect = Size(outerRadius * 2f, outerRadius * 2f)
                        val topLeft = Offset(center.x - outerRadius, center.y - outerRadius)
                        for (i in 0 until 4) {
                            drawArc(
                                color = c.cyan.copy(alpha = 0.78f),
                                startAngle = i * 90f + 12f,
                                sweepAngle = 58f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcRect,
                                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Square)
                            )
                        }
                    }

                    rotate(innerAngle, pivot = center) {
                        val arcRect = Size(innerRadius * 2f, innerRadius * 2f)
                        val topLeft = Offset(center.x - innerRadius, center.y - innerRadius)
                        drawArc(
                            color = c.accent.copy(alpha = 0.85f),
                            startAngle = 20f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRect,
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Square)
                        )
                        drawArc(
                            color = c.accent.copy(alpha = 0.85f),
                            startAngle = 200f,
                            sweepAngle = 130f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcRect,
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Square)
                        )
                    }

                    val hexPath = Path()
                    for (i in 0 until 6) {
                        val rad = Math.toRadians((60.0 * i) - 30.0)
                        val px = center.x + (hexRadius * cos(rad)).toFloat()
                        val py = center.y + (hexRadius * sin(rad)).toFloat()
                        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
                    }
                    hexPath.close()
                    drawPath(path = hexPath, color = c.surface2)
                    drawPath(
                        path = hexPath,
                        color = c.accent,
                        style = Stroke(width = 1.6.dp.toPx())
                    )

                    val scanY = center.y - outerRadius + (outerRadius * 2f * scanRatio)
                    drawLine(
                        color = c.cyan.copy(alpha = 0.65f),
                        start = Offset(center.x - outerRadius * 0.85f, scanY),
                        end = Offset(center.x + outerRadius * 0.85f, scanY),
                        strokeWidth = 1.4.dp.toPx()
                    )
                }

                Text(
                    text = ">_",
                    color = c.accent,
                    fontSize = 18.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = brandTitle.substring(0, visibleChars),
                    color = c.accent,
                    fontSize = 24.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Spacer(Modifier.width(3.dp))
                Box(
                    modifier = Modifier
                        .width(9.dp)
                        .height(20.dp)
                        .graphicsLayer { alpha = cursorAlpha }
                        .background(c.cyan)
                )
            }

            Spacer(Modifier.height(4.dp))

            Text(
                text = "INDRIVE_TERM // RADAR_INIT",
                color = c.cyan,
                fontSize = 10.5.sp,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.8.sp
            )

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .width(170.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.surface2)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(bootProgress.value)
                        .height(3.dp)
                        .background(c.accent)
                )
            }
        }
    }
}
