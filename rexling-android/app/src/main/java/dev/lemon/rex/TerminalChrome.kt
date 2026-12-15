package dev.lemon.rex

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chrisbanes.haze.HazeState
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

internal enum class ChromeIcon {
    SPLIT,
    SPLIT_RIGHT,
    SPLIT_BELOW,
    SEARCH,
    CHEVRON,
    SESSIONS,
    COPY,
    LINK,
    OPEN_EXTERNAL,
    MORE,
    ADD,
    KEYBOARD,
    HIDE_KEYBOARD,
    LEFT,
    RIGHT,
    UP,
    DOWN,
    TAB,
    CLOSE,
    ESCAPE,
    CONTROL,
    ALT,
    SHIFT,
    POINTER,
    EYE,
    BACKSPACE,
    ARROWS,
    ENTER,
    SEND,
    SETTINGS,
    PASTE,
    IMAGE,
    FILE,
    SERVER,
    PORT_FORWARD,
    REFRESH,
    SUN,
    MOON,
    EDIT,
    UNPLUG,
    DELETE,
    QR,
    FLOAT,
    MINIMIZE,
    RESIZE,
    CHECK,
    PLAY,
    STOP,
    MOVE,
    WAFFLE,
    GRID_2X2,
    ZOOM,
    UNZOOM,
    CHEVRONS_DOWN,
    FILTER,
    HOME,
}

@Composable
internal fun ChromeSymbol(
    icon: ChromeIcon,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Canvas(modifier.size(19.dp)) {
        val u = size.minDimension / 24f
        val width = 1.65f * u
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x1 * u, y1 * u), Offset(x2 * u, y2 * u), width, StrokeCap.Round)
        fun box(x: Float, y: Float, w: Float, h: Float, radius: Float = 2f) =
            drawRoundRect(
                color,
                Offset(x * u, y * u),
                Size(w * u, h * u),
                CornerRadius(radius * u),
                style = Stroke(width),
            )
        fun arrow(dx: Float, dy: Float) {
            val x = 12f
            val y = 12f
            line(x - dx * 6, y - dy * 6, x + dx * 6, y + dy * 6)
            line(x + dx * 6, y + dy * 6, x + dx * 2 - dy * 4, y + dy * 2 + dx * 4)
            line(x + dx * 6, y + dy * 6, x + dx * 2 + dy * 4, y + dy * 2 - dx * 4)
        }
        when (icon) {
            ChromeIcon.PLAY -> {
                drawPath(
                    Path().apply {
                        moveTo(8f * u, 5f * u)
                        lineTo(19f * u, 12f * u)
                        lineTo(8f * u, 19f * u)
                        close()
                    },
                    color,
                    style = Stroke(width, join = StrokeJoin.Round),
                )
            }
            ChromeIcon.STOP -> {
                box(6f, 6f, 12f, 12f, 1.5f)
            }
            ChromeIcon.CHECK -> {
                line(5f, 12f, 10f, 17f)
                line(10f, 17f, 20f, 6f)
            }
            ChromeIcon.FLOAT -> {
                box(3f, 7f, 14f, 14f)
                box(10f, 3f, 11f, 10f)
            }
            ChromeIcon.MINIMIZE -> line(5f, 12f, 19f, 12f)
            ChromeIcon.RESIZE -> {
                line(6f, 18f, 18f, 6f)
                line(12f, 18f, 18f, 12f)
            }
            ChromeIcon.SPLIT -> {
                box(3f, 4f, 18f, 16f)
                line(12f, 4f, 12f, 20f)
            }
            ChromeIcon.SPLIT_RIGHT,
            ChromeIcon.SPLIT_BELOW -> {
                val right = icon == ChromeIcon.SPLIT_RIGHT
                val fillOrigin = if (right) Offset(12f * u, 5f * u) else Offset(4f * u, 12f * u)
                val fillSize = if (right) Size(8f * u, 14f * u) else Size(16f * u, 7f * u)
                drawRoundRect(
                    color.copy(alpha = color.alpha * .23f),
                    fillOrigin,
                    fillSize,
                    CornerRadius(u),
                )
                box(3f, 4f, 18f, 16f)
                if (right) line(12f, 4f, 12f, 20f) else line(3f, 12f, 21f, 12f)
            }
            ChromeIcon.MOVE -> {
                line(4f, 12f, 20f, 12f)
                line(12f, 4f, 12f, 20f)
                line(4f, 12f, 7f, 9f)
                line(4f, 12f, 7f, 15f)
                line(20f, 12f, 17f, 9f)
                line(20f, 12f, 17f, 15f)
                line(12f, 4f, 9f, 7f)
                line(12f, 4f, 15f, 7f)
                line(12f, 20f, 9f, 17f)
                line(12f, 20f, 15f, 17f)
            }
            ChromeIcon.WAFFLE -> {
                // A bento (waffle) menu grip: a 3×3 grid of rounded tiles.
                for (row in 0..2) {
                    for (col in 0..2) {
                        drawRoundRect(
                            color,
                            Offset((4.5f + col * 5.5f) * u, (4.5f + row * 5.5f) * u),
                            Size(4f * u, 4f * u),
                            CornerRadius(1.2f * u),
                        )
                    }
                }
            }
            ChromeIcon.GRID_2X2 -> {
                for (row in 0..1) {
                    for (col in 0..1) {
                        box(4f + col * 9.5f, 4f + row * 9.5f, 6.5f, 6.5f, 1.5f)
                    }
                }
            }
            ChromeIcon.ZOOM -> {
                line(13f, 11f, 20f, 4f)
                line(15f, 4f, 20f, 4f)
                line(20f, 4f, 20f, 9f)
                line(11f, 13f, 4f, 20f)
                line(4f, 15f, 4f, 20f)
                line(4f, 20f, 9f, 20f)
            }
            ChromeIcon.UNZOOM -> {
                line(20f, 4f, 13f, 11f)
                line(13f, 6f, 13f, 11f)
                line(13f, 11f, 18f, 11f)
                line(4f, 20f, 11f, 13f)
                line(6f, 13f, 11f, 13f)
                line(11f, 13f, 11f, 18f)
            }
            ChromeIcon.SEARCH -> {
                drawCircle(color, 6f * u, Offset(10f * u, 10f * u), style = Stroke(width))
                line(15f, 15f, 21f, 21f)
            }
            ChromeIcon.FILTER -> {
                val funnel =
                    Path().apply {
                        moveTo(3.5f * u, 5f * u)
                        lineTo(20.5f * u, 5f * u)
                        lineTo(14f * u, 12.5f * u)
                        lineTo(14f * u, 19f * u)
                        lineTo(10f * u, 17f * u)
                        lineTo(10f * u, 12.5f * u)
                        close()
                    }
                drawPath(funnel, color, style = Stroke(width, join = StrokeJoin.Round))
            }
            ChromeIcon.HOME -> {
                val roof =
                    Path().apply {
                        moveTo(3.5f * u, 11f * u)
                        lineTo(12f * u, 4f * u)
                        lineTo(20.5f * u, 11f * u)
                    }
                drawPath(
                    roof,
                    color,
                    style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val walls =
                    Path().apply {
                        moveTo(6f * u, 9.5f * u)
                        lineTo(6f * u, 19.5f * u)
                        lineTo(18f * u, 19.5f * u)
                        lineTo(18f * u, 9.5f * u)
                    }
                drawPath(
                    walls,
                    color,
                    style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            ChromeIcon.CHEVRON -> {
                line(7f, 10f, 12f, 15f)
                line(12f, 15f, 17f, 10f)
            }
            ChromeIcon.CHEVRONS_DOWN -> {
                line(7f, 6f, 12f, 11f)
                line(12f, 11f, 17f, 6f)
                line(7f, 13f, 12f, 18f)
                line(12f, 18f, 17f, 13f)
            }
            ChromeIcon.SESSIONS -> {
                box(4f, 8f, 13f, 12f)
                line(8f, 4f, 20f, 4f)
                line(20f, 4f, 20f, 16f)
                line(7f, 12f, 11f, 12f)
                line(7f, 16f, 13f, 16f)
            }
            ChromeIcon.COPY -> {
                box(8f, 8f, 12f, 12f)
                line(15f, 4f, 4f, 4f)
                line(4f, 4f, 4f, 15f)
            }
            ChromeIcon.LINK -> {
                drawLine(
                    color,
                    Offset(8f * u, 16f * u),
                    Offset(16f * u, 8f * u),
                    width,
                    StrokeCap.Round,
                )
                drawPath(
                    Path().apply {
                        moveTo(9f * u, 8f * u)
                        lineTo(13f * u, 4f * u)
                        quadraticBezierTo(16f * u, 1f * u, 20f * u, 4f * u)
                        quadraticBezierTo(23f * u, 8f * u, 20f * u, 11f * u)
                        lineTo(16f * u, 15f * u)
                        moveTo(8f * u, 9f * u)
                        lineTo(4f * u, 13f * u)
                        quadraticBezierTo(1f * u, 16f * u, 4f * u, 20f * u)
                        quadraticBezierTo(8f * u, 23f * u, 11f * u, 20f * u)
                        lineTo(15f * u, 16f * u)
                    },
                    color,
                    style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            ChromeIcon.OPEN_EXTERNAL -> {
                line(19f, 12f, 19f, 20f)
                line(19f, 20f, 4f, 20f)
                line(4f, 20f, 4f, 5f)
                line(4f, 5f, 12f, 5f)
                line(11f, 13f, 21f, 3f)
                line(15f, 3f, 21f, 3f)
                line(21f, 3f, 21f, 9f)
            }
            ChromeIcon.PASTE -> {
                box(6f, 5f, 14f, 16f)
                box(9f, 3f, 6f, 4f, 1f)
                line(10f, 12f, 16f, 12f)
                line(10f, 16f, 15f, 16f)
            }
            ChromeIcon.EDIT -> {
                val pencil =
                    Path().apply {
                        moveTo(4f * u, 16f * u)
                        lineTo(16f * u, 4f * u)
                        lineTo(20f * u, 8f * u)
                        lineTo(8f * u, 20f * u)
                        lineTo(4f * u, 20f * u)
                        close()
                    }
                drawPath(pencil, color, style = Stroke(width))
                line(14f, 6f, 18f, 10f)
            }
            ChromeIcon.UNPLUG -> {
                box(7f, 7f, 10f, 7f)
                line(9f, 3f, 9f, 7f)
                line(15f, 3f, 15f, 7f)
                line(12f, 14f, 12f, 20f)
                line(12f, 20f, 18f, 20f)
                line(3f, 3f, 21f, 21f)
            }
            ChromeIcon.DELETE -> {
                box(7f, 8f, 10f, 13f, 1f)
                line(5f, 6f, 19f, 6f)
                box(9f, 3f, 6f, 3f, 1f)
                line(10f, 11f, 10f, 17f)
                line(14f, 11f, 14f, 17f)
            }
            ChromeIcon.FILE -> {
                line(6f, 3f, 14f, 3f)
                line(14f, 3f, 19f, 8f)
                line(19f, 8f, 19f, 21f)
                line(19f, 21f, 6f, 21f)
                line(6f, 21f, 6f, 3f)
                line(14f, 3f, 14f, 8f)
                line(14f, 8f, 19f, 8f)
                line(9f, 15f, 16f, 15f)
                line(13f, 12f, 16f, 15f)
                line(13f, 18f, 16f, 15f)
            }
            ChromeIcon.QR -> {
                box(3f, 3f, 7f, 7f, 1f)
                drawRect(color, Offset(5.5f * u, 5.5f * u), Size(2f * u, 2f * u))
                box(14f, 3f, 7f, 7f, 1f)
                drawRect(color, Offset(16.5f * u, 5.5f * u), Size(2f * u, 2f * u))
                box(3f, 14f, 7f, 7f, 1f)
                drawRect(color, Offset(5.5f * u, 16.5f * u), Size(2f * u, 2f * u))
                line(14f, 14f, 18f, 14f)
                line(14f, 18f, 14f, 21f)
                line(18f, 18f, 21f, 18f)
                drawRect(color, Offset(17.5f * u, 13.5f * u), Size(3f * u, 3f * u))
            }
            ChromeIcon.IMAGE -> {
                box(3f, 4f, 18f, 16f)
                drawCircle(color, 1.4f * u, Offset(16f * u, 8f * u))
                line(3f, 17f, 8f, 12f)
                line(8f, 12f, 12f, 16f)
                line(12f, 16f, 15f, 13f)
                line(15f, 13f, 21f, 18f)
            }
            ChromeIcon.SERVER -> {
                for (y in listOf(4f, 14f)) {
                    box(4f, y, 16f, 6f, 1.5f)
                    drawCircle(color, .8f * u, Offset(7f * u, (y + 3f) * u))
                    line(11f, y + 3f, 17f, y + 3f)
                }
            }
            ChromeIcon.PORT_FORWARD -> {
                val route =
                    Path().apply {
                        moveTo(7f * u, 6f * u)
                        lineTo(7f * u, 9f * u)
                        cubicTo(7f * u, 12f * u, 9f * u, 14f * u, 12f * u, 16f * u)
                        moveTo(17f * u, 6f * u)
                        lineTo(17f * u, 9f * u)
                        cubicTo(17f * u, 12f * u, 15f * u, 14f * u, 12f * u, 16f * u)
                    }
                drawPath(
                    route,
                    color,
                    style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                line(12f, 16f, 12f, 21f)
                line(4f, 5f, 7f, 2f)
                line(7f, 2f, 10f, 5f)
                line(14f, 5f, 17f, 2f)
                line(17f, 2f, 20f, 5f)
                line(9f, 18f, 12f, 21f)
                line(12f, 21f, 15f, 18f)
            }
            ChromeIcon.REFRESH -> {
                drawArc(
                    color,
                    50f,
                    270f,
                    false,
                    Offset(4f * u, 4f * u),
                    Size(16f * u, 16f * u),
                    style = Stroke(width),
                )
                line(18f, 7f, 13f, 7f)
                line(18f, 7f, 18f, 2f)
            }
            ChromeIcon.SETTINGS -> {
                val gear =
                    Path().apply {
                        repeat(32) { i ->
                            val angle = -PI / 2 + i * PI / 16
                            val r = if (i % 4 == 0 || i % 4 == 3) 9.5f else 7.8f
                            val x = (12f + cos(angle).toFloat() * r) * u
                            val y = (12f + sin(angle).toFloat() * r) * u
                            if (i == 0) moveTo(x, y) else lineTo(x, y)
                        }
                        close()
                    }
                drawPath(gear, color, style = Stroke(width))
                drawCircle(color, 3f * u, Offset(12f * u, 12f * u), style = Stroke(width))
            }
            ChromeIcon.SUN -> {
                drawCircle(color, 4f * u, Offset(12f * u, 12f * u), style = Stroke(width))
                repeat(8) { i ->
                    val angle = i * PI / 4
                    val x = cos(angle).toFloat()
                    val y = sin(angle).toFloat()
                    line(12f + x * 7.5f, 12f + y * 7.5f, 12f + x * 10f, 12f + y * 10f)
                }
            }
            ChromeIcon.MOON -> {
                val moon =
                    Path().apply {
                        moveTo(20.5f * u, 13.8f * u)
                        cubicTo(18.8f * u, 20.8f * u, 10.5f * u, 23f * u, 5.6f * u, 17.9f * u)
                        cubicTo(.7f * u, 12.8f * u, 3.2f * u, 4.6f * u, 10.3f * u, 3f * u)
                        cubicTo(7.1f * u, 9.3f * u, 13.7f * u, 16.4f * u, 20.5f * u, 13.8f * u)
                        close()
                    }
                drawPath(moon, color, style = Stroke(width))
            }
            ChromeIcon.MORE -> {
                for (y in listOf(5f, 12f, 19f)) drawCircle(color, 1.4f * u, Offset(12f * u, y * u))
            }
            ChromeIcon.CLOSE -> {
                line(6f, 6f, 18f, 18f)
                line(6f, 18f, 18f, 6f)
            }
            ChromeIcon.ADD -> {
                line(5f, 12f, 19f, 12f)
                line(12f, 5f, 12f, 19f)
            }
            ChromeIcon.LEFT -> arrow(-1f, 0f)
            ChromeIcon.RIGHT -> arrow(1f, 0f)
            ChromeIcon.UP -> arrow(0f, -1f)
            ChromeIcon.DOWN -> arrow(0f, 1f)
            ChromeIcon.ARROWS -> {
                val center = Offset(12f * u, 12f * u)
                drawCircle(color, 10.5f * u, center, style = Stroke(width))
                drawCircle(color, 4.25f * u, center)
                val directions =
                    Path().apply {
                        moveTo(12f * u, 3.2f * u)
                        lineTo(10f * u, 6.2f * u)
                        lineTo(14f * u, 6.2f * u)
                        close()
                        moveTo(20.8f * u, 12f * u)
                        lineTo(17.8f * u, 10f * u)
                        lineTo(17.8f * u, 14f * u)
                        close()
                        moveTo(12f * u, 20.8f * u)
                        lineTo(10f * u, 17.8f * u)
                        lineTo(14f * u, 17.8f * u)
                        close()
                        moveTo(3.2f * u, 12f * u)
                        lineTo(6.2f * u, 10f * u)
                        lineTo(6.2f * u, 14f * u)
                        close()
                    }
                drawPath(directions, color)
            }
            ChromeIcon.ENTER -> {
                line(20f, 5f, 20f, 12f)
                line(20f, 12f, 4f, 12f)
                line(4f, 12f, 9f, 7f)
                line(4f, 12f, 9f, 17f)
            }
            ChromeIcon.SEND -> {
                line(21f, 3f, 3f, 10f)
                line(3f, 10f, 10f, 14f)
                line(10f, 14f, 14f, 21f)
                line(14f, 21f, 21f, 3f)
                line(10f, 14f, 21f, 3f)
            }
            ChromeIcon.ESCAPE -> {
                drawArc(
                    color,
                    -90f,
                    270f,
                    false,
                    Offset(4f * u, 4f * u),
                    Size(16f * u, 16f * u),
                    style = Stroke(width),
                )
                line(4f, 4f, 12f, 12f)
                line(4f, 4f, 4f, 9f)
                line(4f, 4f, 9f, 4f)
            }
            ChromeIcon.EYE -> {
                val eye =
                    Path().apply {
                        moveTo(2f * u, 12f * u)
                        cubicTo(7f * u, 4f * u, 17f * u, 4f * u, 22f * u, 12f * u)
                        cubicTo(17f * u, 20f * u, 7f * u, 20f * u, 2f * u, 12f * u)
                        close()
                    }
                drawPath(eye, color, style = Stroke(width))
                drawCircle(color, 3f * u, Offset(12f * u, 12f * u), style = Stroke(width))
            }
            ChromeIcon.BACKSPACE -> {
                line(9f, 5f, 21f, 5f)
                line(21f, 5f, 21f, 19f)
                line(21f, 19f, 9f, 19f)
                line(9f, 19f, 2f, 12f)
                line(2f, 12f, 9f, 5f)
                line(12f, 9f, 17f, 15f)
                line(17f, 9f, 12f, 15f)
            }
            ChromeIcon.POINTER -> {
                line(5f, 3f, 5f, 20f)
                line(5f, 20f, 10f, 15f)
                line(10f, 15f, 14f, 22f)
                line(14f, 22f, 17f, 20f)
                line(17f, 20f, 13f, 13f)
                line(13f, 13f, 20f, 13f)
                line(20f, 13f, 5f, 3f)
            }
            ChromeIcon.CONTROL -> {
                line(6f, 15f, 12f, 9f)
                line(12f, 9f, 18f, 15f)
            }
            ChromeIcon.ALT -> {
                line(3f, 6f, 8f, 6f)
                line(8f, 6f, 15f, 18f)
                line(15f, 18f, 21f, 18f)
                line(14f, 6f, 21f, 6f)
            }
            ChromeIcon.SHIFT -> {
                line(12f, 3f, 3f, 12f)
                line(3f, 12f, 8f, 12f)
                line(8f, 12f, 8f, 21f)
                line(8f, 21f, 16f, 21f)
                line(16f, 21f, 16f, 12f)
                line(16f, 12f, 21f, 12f)
                line(21f, 12f, 12f, 3f)
            }
            ChromeIcon.TAB -> {
                line(4f, 12f, 17f, 12f)
                line(12f, 7f, 17f, 12f)
                line(12f, 17f, 17f, 12f)
                line(20f, 6f, 20f, 18f)
            }
            ChromeIcon.KEYBOARD,
            ChromeIcon.HIDE_KEYBOARD -> {
                box(2f, 4f, 20f, 14f)
                for (x in listOf(6f, 10f, 14f, 18f)) {
                    line(x, 8f, x + .2f, 8f)
                    line(x, 11f, x + .2f, 11f)
                }
                line(8f, 14f, 16f, 14f)
                if (icon == ChromeIcon.HIDE_KEYBOARD) {
                    line(9f, 21f, 12f, 23f)
                    line(12f, 23f, 15f, 21f)
                }
            }
        }
    }
}

@Composable
internal fun ScrollToLatestButton(
    hazeState: dev.chrisbanes.haze.HazeState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val description = stringResource(R.string.a11y_scroll_to_latest)
    Box(
        modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick).semantics {
            contentDescription = description
        },
        contentAlignment = Alignment.Center,
    ) {
        TransferNoticeSurface(
            Modifier.size(36.dp)
                .shadow(4.dp, CircleShape, clip = false)
                .background(scheme.surface, CircleShape)
                .border(.5.dp, scheme.outlineVariant, CircleShape),
            hazeState,
            container = scheme.surface,
            title = null,
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                ChromeSymbol(ChromeIcon.CHEVRONS_DOWN, color = scheme.primary)
            }
        }
    }
}

internal val LocalChromeButtonWidth = compositionLocalOf { 36.dp }

internal data class SidebarNewTab(val enabled: Boolean, val onClick: () -> Unit)

internal val LocalSidebarNewTab = compositionLocalOf<SidebarNewTab?> { null }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ChromeButton(
    icon: ChromeIcon,
    description: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    readable: Boolean = enabled,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .size(LocalChromeButtonWidth.current, 36.dp)
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onLongClickLabel =
                    if (onLongClick != null) stringResource(R.string.a11y_paste_clipboard)
                    else null,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        ChromeSymbol(
            icon,
            color =
                if (readable) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal val HeaderIconSlotWidth = 59.dp

internal enum class CompactHeaderMode(@androidx.annotation.StringRes val labelRes: Int) {
    NEVER(R.string.compact_header_never),
    ALWAYS(R.string.compact_header_always),
    WITH_KEYBOARD(R.string.compact_header_with_keyboard),
}

@Composable
private fun SessionHeaderRow(
    modifier: Modifier,
    cutout: IntRect?,
    menu: @Composable () -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    Layout(
        contents =
            listOf(
                {
                    Row(
                        Modifier.fillMaxWidth().clipToBounds(),
                        verticalAlignment = Alignment.CenterVertically,
                        content = content,
                    )
                },
                { Box(Modifier.padding(end = 9.dp)) { menu() } },
            ),
        modifier = modifier.fillMaxWidth(),
    ) { children, constraints ->
        val width = constraints.maxWidth
        val menuButton = children[1].single().measure(constraints.copy(minWidth = 0, minHeight = 0))
        val trailingMenuStart = width - menuButton.width
        var menuStart = trailingMenuStart
        var bodyStart = 0
        var bodyEnd = trailingMenuStart
        var top = 0
        if (cutout != null) {
            val gap = 4.dp.roundToPx()
            val start =
                (if (layoutDirection == LayoutDirection.Ltr) cutout.left
                else width - cutout.right) - gap
            val end =
                (if (layoutDirection == LayoutDirection.Ltr) cutout.right
                else width - cutout.left) + gap
            val before = start.coerceIn(0, width)
            val after = end.coerceIn(0, width)
            if (menuStart < after) menuStart = before - menuButton.width
            val leadingWidth = minOf(before, menuStart)
            val trailingWidth = menuStart - after
            if (maxOf(leadingWidth, trailingWidth) < 96.dp.roundToPx()) {
                // A wide notch may leave neither side enough room for the heading and menu.
                menuStart = trailingMenuStart
                top = cutout.bottom
            } else if (leadingWidth >= trailingWidth) {
                bodyEnd = leadingWidth
            } else {
                bodyStart = after
                bodyEnd = menuStart
            }
        }
        val body =
            children[0]
                .single()
                .measure(
                    constraints.copy(
                        minWidth = bodyEnd - bodyStart,
                        maxWidth = bodyEnd - bodyStart,
                        minHeight = 0,
                    ),
                )
        val barHeight = maxOf(body.height, menuButton.height)
        val height =
            maxOf(top + barHeight, cutout?.bottom ?: 0)
                .coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(width, height) {
            body.placeRelative(bodyStart, top + (height - top - body.height) / 2)
            menuButton.placeRelative(menuStart, top + (height - top - menuButton.height) / 2)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SessionHeader(
    sessions: List<SessionItem>,
    selectedId: String,
    connected: Boolean,
    enabled: Boolean,
    programs: List<ProgramIdentity>,
    paneIndex: Int,
    onSessions: () -> Unit,
    onSelect: (String) -> Unit,
    onLast: () -> Unit,
    title: String = "",
    working: Boolean = false,
    isPaneWorking: (Int) -> Boolean = { if (it == paneIndex) working else false },
    expanded: Boolean = false,
    serverIcons: Map<String, ServerIcon> = emptyMap(),
    progress: TerminalProgress? = null,
    collapseForIme: WindowInsets? = null,
    onHeaderHeightSaved: (Int) -> Unit = {},
    headerHaze: HazeState? = null,
    onHeaderOverlap: ((Int) -> Unit)? = null,
    iconSlotWidth: androidx.compose.ui.unit.Dp = HeaderIconSlotWidth,
    topCutout: IntRect? = null,
    alwaysCompact: Boolean = false,
    directory: String = "",
    modifier: Modifier = Modifier,
    showBottomDivider: Boolean = true,
    onHome: (() -> Unit)? = null,
    homeBackLabel: String = "",
    menu: @Composable () -> Unit,
) {
    val program = programs.getOrNull(paneIndex) ?: ProgramIdentity.Terminal
    val paneTitle = title.ifBlank { program.title }
    val scheme = MaterialTheme.colorScheme
    val connectionStatus =
        stringResource(
            if (connected) R.string.a11y_state_connected else R.string.a11y_state_disconnected,
        )
    val connectionTint = if (connected) scheme.primary else scheme.outline
    val openSessionDrawerLabel = stringResource(R.string.a11y_open_session_drawer)
    val anyWorking = working || programs.indices.any(isPaneWorking) || progress?.busy == true
    val programIconDescription = stringResource(R.string.a11y_session_program_icon)
    val programStateDescription =
        stringResource(if (anyWorking) R.string.a11y_state_working else R.string.a11y_state_idle)
    val nextSessionLabel = stringResource(R.string.a11y_next_session)
    val previousSessionLabel = stringResource(R.string.a11y_previous_session)
    val sessionStripDescription = stringResource(R.string.a11y_session_strip)
    val marquee = rememberRainbowMarquee(anyWorking)
    val titleHeight = with(LocalDensity.current) { SettingsType.paneTitle.lineHeight.toDp() }
    val sessionHeight = maxOf(17.dp, with(LocalDensity.current) { 14.sp.toDp() })
    val lineStyle =
        androidx.compose.ui.text.TextStyle(
            platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle =
                LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )
    val headingStyle =
        lineStyle
            .merge(SettingsType.paneTitle)
            .copy(fontWeight = FontWeight.Bold, letterSpacing = 0.sp)
    val contextStyle =
        lineStyle.copy(
            fontSize = 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.sp,
            color = scheme.onSurfaceVariant,
        )
    val titleBaseline =
        rememberTextMeasurer()
            .measure(
                "Ag",
                style = androidx.compose.material3.LocalTextStyle.current.merge(headingStyle),
                maxLines = 1,
            )
            .firstBaseline
            .roundToInt()
    val selectedIndex = sessions.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
    val looping = sessions.size > 1
    val sessionIds = sessions.map { it.id }
    val pager =
        key(sessionIds) {
            rememberPagerState(
                initialPage = selectedIndex + if (looping) 1 else 0,
                pageCount = { if (looping) sessions.size + 2 else 1 },
            )
        }
    fun logicalPage(page: Int) = if (looping) Math.floorMod(page - 1, sessions.size) else 0
    val latestSelected by rememberUpdatedState(selectedId)
    val latestSelect by rememberUpdatedState(onSelect)
    val iconSwipeDistance = with(LocalDensity.current) { 18.dp.toPx() }
    val iconTravel = with(LocalDensity.current) { 12.dp.toPx() }
    val iconScope = rememberCoroutineScope()
    val iconSettle = remember { Animatable(0f) }
    var iconDragging by remember { mutableStateOf(false) }
    var iconDragY by remember { mutableFloatStateOf(0f) }
    var iconAnimation by remember { mutableStateOf<Job?>(null) }
    fun settleIcon() {
        val start = iconDragY
        iconAnimation?.cancel()
        iconAnimation = iconScope.launch {
            iconSettle.snapTo(start)
            iconDragging = false
            iconSettle.animateTo(0f, spring(dampingRatio = .82f, stiffness = 500f))
        }
    }
    LaunchedEffect(enabled) {
        if (!enabled) {
            iconAnimation?.cancel()
            iconDragging = false
            iconDragY = 0f
            iconSettle.snapTo(0f)
        }
    }
    fun selectNeighbour(step: Int): Boolean {
        val current = sessions.indexOfFirst { it.id == latestSelected }
        if (!enabled || sessions.size < 2 || current < 0) return false
        latestSelect(sessions[Math.floorMod(current + step, sessions.size)].id)
        return true
    }
    LaunchedEffect(selectedId, sessionIds) {
        if (sessions.isNotEmpty() && !pager.isScrollInProgress) {
            val destination = selectedIndex + if (looping) 1 else 0
            if (looping && (pager.currentPage == 0 || pager.currentPage == sessions.size + 1))
                pager.scrollToPage(destination)
            else if (logicalPage(pager.currentPage) != selectedIndex)
                pager.animateScrollToPage(destination)
        }
    }
    LaunchedEffect(pager, sessions, enabled) {
        // Sentinel pages let either edge wrap naturally. Rebase invisibly after
        // settling; distinct logical indices prevent a duplicate navigation.
        snapshotFlow { pager.settledPage }
            .map { logicalPage(it) }
            .distinctUntilChanged()
            .drop(1)
            .collect { index ->
                if (looping && (pager.settledPage == 0 || pager.settledPage == sessions.size + 1))
                    pager.scrollToPage(index + 1)
                if (enabled && sessions.getOrNull(index)?.id != latestSelected)
                    sessions.getOrNull(index)?.let { latestSelect(it.id) }
            }
    }
    val full: @Composable () -> Unit = {
        SessionHeaderRow(
            Modifier.heightIn(min = 44.dp),
            topCutout,
            { if (!expanded) menu() },
        ) {
            if (!expanded && onHome != null) {
                ChromeButton(
                    ChromeIcon.LEFT,
                    homeBackLabel,
                    onClick = onHome,
                )
            }
            if (!expanded) {
                Box(
                    Modifier.width(iconSlotWidth)
                        .height(36.dp)
                        .clipToBounds()
                        .semantics(mergeDescendants = true) {
                            contentDescription = programIconDescription
                            stateDescription = programStateDescription
                            if (enabled && looping)
                                customActions =
                                    listOf(
                                        CustomAccessibilityAction(nextSessionLabel) {
                                            selectNeighbour(1)
                                        },
                                        CustomAccessibilityAction(previousSessionLabel) {
                                            selectNeighbour(-1)
                                        },
                                    )
                        }
                        .pointerInput(enabled, sessionIds, selectedId) {
                            if (enabled && looping) {
                                var distance = Offset.Zero
                                detectDragGestures(
                                    onDragStart = {
                                        distance = Offset.Zero
                                        iconAnimation?.cancel()
                                        iconDragY = iconSettle.value
                                        iconDragging = true
                                    },
                                    onDragCancel = {
                                        distance = Offset.Zero
                                        settleIcon()
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        distance += amount
                                        iconDragY = distance.y.coerceIn(-iconTravel, iconTravel)
                                    },
                                    onDragEnd = {
                                        settleIcon()
                                        if (
                                            abs(distance.y) >= iconSwipeDistance &&
                                                abs(distance.y) > abs(distance.x) * 1.5f
                                        )
                                            selectNeighbour(if (distance.y < 0) 1 else -1)
                                    },
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.offset(x = 2.dp).graphicsLayer {
                            val y = if (iconDragging) iconDragY else iconSettle.value
                            val progress = (abs(y) / iconTravel).coerceIn(0f, 1f)
                            translationY = y
                            scaleX = 1f - .06f * progress
                            scaleY = scaleX
                            alpha = 1f - .25f * progress
                        },
                    ) {
                        ProgramStack(
                            programs,
                            paneIndex,
                            framed = true,
                            fixedSlot = true,
                            marquee = marquee,
                            isPaneWorking = isPaneWorking,
                            progress = progress,
                        )
                    }
                }
                Spacer(Modifier.width(9.dp))
            }
            Column(
                Modifier.weight(1f)
                    .padding(top = 4.dp, bottom = 4.dp, start = if (expanded) 9.dp else 0.dp)
                    .then(
                        if (expanded) Modifier
                        else
                            Modifier.combinedClickable(
                                role = Role.Button,
                                onClickLabel = openSessionDrawerLabel,
                                onLongClick = onLast,
                                onClick = onSessions,
                            ),
                    ),
                verticalArrangement = Arrangement.Center,
            ) {
                if (!expanded) {
                    Text(
                        paneTitle,
                        style = headingStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier =
                            Modifier.fillMaxWidth().height(titleHeight).layout {
                                measurable,
                                constraints ->
                                // Fallback/emoji metrics must not move the ordinary title text.
                                val text =
                                    measurable.measure(
                                        constraints.copy(
                                            minHeight = 0,
                                            maxHeight = Constraints.Infinity,
                                        ),
                                    )
                                layout(
                                    text.width,
                                    constraints.maxHeight,
                                    mapOf(FirstBaseline to titleBaseline),
                                ) {
                                    text.placeRelative(0, titleBaseline - text[FirstBaseline])
                                }
                            },
                    )
                }
                BoxWithConstraints(
                    Modifier.fillMaxWidth().height(if (expanded) 42.dp else sessionHeight),
                ) {
                    val pageWidth = if (expanded) 160.dp else maxWidth.coerceAtLeast(40.dp)
                    val pagePadding =
                        if (expanded) ((maxWidth - pageWidth) / 2).coerceAtLeast(0.dp) else 0.dp
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        HorizontalPager(
                            pager,
                            Modifier.fillMaxWidth()
                                .height(if (expanded) 32.dp else sessionHeight)
                                .semantics { contentDescription = sessionStripDescription },
                            userScrollEnabled = enabled && sessions.size > 1,
                            pageSize = PageSize.Fixed(pageWidth),
                            contentPadding = PaddingValues(horizontal = pagePadding),
                            pageSpacing = 6.dp,
                            key = { "$it:${sessions.getOrNull(logicalPage(it))?.id.orEmpty()}" },
                        ) { page ->
                            val item = sessions.getOrNull(logicalPage(page))
                            val active = item?.id == selectedId
                            val sessionActionLabel =
                                if (active || item == null)
                                    stringResource(R.string.a11y_switch_session)
                                else stringResource(R.string.a11y_session_label, item.label)
                            Row(
                                Modifier.requiredWidth(pageWidth)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(19.dp))
                                    .border(
                                        1.dp,
                                        if (expanded && active)
                                            MaterialTheme.colorScheme.primary.copy(alpha = .5f)
                                        else Color.Transparent,
                                        RoundedCornerShape(19.dp),
                                    )
                                    .padding(horizontal = if (expanded) 9.dp else 0.dp)
                                    .graphicsLayer {
                                        alpha = if (active || sessions.isEmpty()) 1f else .38f
                                    }
                                    .then(
                                        if (expanded || (!active && item != null))
                                            Modifier.combinedClickable(
                                                onClick = {
                                                    if (active || item == null) onSessions()
                                                    else onSelect(item.id)
                                                },
                                                onLongClick = onLast,
                                            )
                                        else Modifier,
                                    )
                                    .semantics { contentDescription = sessionActionLabel },
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement =
                                    Arrangement.spacedBy(if (expanded) 6.dp else 4.dp),
                            ) {
                                val serverIcon = serverIcons[item?.id] ?: ServerIcon.GLOBE
                                ServerGlyph(
                                    serverIcon,
                                    Modifier.size(if (expanded) 14.dp else 12.dp).semantics {
                                        contentDescription = serverIcon.label
                                        if (active || item == null)
                                            stateDescription = connectionStatus
                                    },
                                    color =
                                        if (active || item == null) connectionTint
                                        else scheme.onSurfaceVariant,
                                )
                                val style =
                                    if (expanded)
                                        contextStyle.copy(
                                            fontSize = 12.sp,
                                            lineHeight = 16.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = scheme.onSurface,
                                        )
                                    else contextStyle
                                HeaderContextLine(
                                    item?.label
                                        ?: stringResource(
                                            if (connected) R.string.sessions else R.string.connect,
                                        ),
                                    directory = directory.takeIf { active && !expanded }.orEmpty(),
                                    style = style,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                        }
                        if (expanded && sessions.size > 1)
                            PositionDots(
                                logicalPage(pager.currentPage),
                                sessions.size,
                                Modifier.height(5.dp),
                            )
                    }
                }
            }
        }
    }
    val compact: @Composable () -> Unit = {
        val frost =
            headerHaze?.let {
                Modifier.paneFrost(
                    it,
                    androidx.compose.ui.graphics.RectangleShape,
                    edge = false,
                    opacity = .66f,
                    blur = 16.dp,
                )
            } ?: Modifier
        SessionHeaderRow(frost.testTag("Compact session header"), topCutout, menu) {
            if (onHome != null) {
                ChromeButton(
                    ChromeIcon.LEFT,
                    homeBackLabel,
                    onClick = onHome,
                )
            }
            val session = sessions.getOrNull(selectedIndex)?.label.orEmpty()
            val serverIcon = serverIcons[selectedId] ?: ServerIcon.GLOBE
            Row(
                Modifier.weight(1f)
                    .heightIn(min = 36.dp)
                    .padding(start = 9.dp)
                    .combinedClickable(
                        role = Role.Button,
                        onClickLabel = openSessionDrawerLabel,
                        onLongClick = onLast,
                        onClick = onSessions,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (anyWorking) {
                    CompactWorkingIndicator(
                        marquee = marquee,
                        description = programStateDescription,
                    )
                } else {
                    ServerGlyph(
                        serverIcon,
                        Modifier.size(14.dp).semantics {
                            contentDescription = serverIcon.label
                            stateDescription = connectionStatus
                        },
                        color = connectionTint,
                    )
                }
                HeaderContextLine(
                    session,
                    directory,
                    contextStyle,
                    Modifier.weight(1f),
                    title = paneTitle,
                    titleStyle = headingStyle,
                )
            }
        }
    }
    val divider = scheme.outlineVariant.copy(alpha = .65f)
    Box(
        modifier
            .fillMaxWidth()
            .then(
                if (showBottomDivider)
                    Modifier.drawWithContent {
                        drawContent()
                        val stroke = .5.dp.toPx()
                        val y = size.height - stroke / 2
                        drawLine(
                            divider,
                            Offset(0f, y),
                            Offset(size.width, y),
                            strokeWidth = stroke,
                        )
                    }
                else Modifier,
            ),
    ) {
        when {
            expanded -> full()
            collapseForIme != null ->
                KeyboardCollapsingHeader(
                    collapseForIme,
                    WindowInsets.navigationBars,
                    onHeaderHeightSaved,
                    onHeaderOverlap,
                    if (alwaysCompact) null else full,
                    compact,
                )
            alwaysCompact -> compact()
            else -> full()
        }
    }
}

@Composable
private fun CompactWorkingIndicator(
    marquee: RainbowMarquee?,
    description: String,
    modifier: Modifier = Modifier,
) {
    val staticMarquee = remember { RainbowMarquee(mutableStateOf(0f), mutableStateOf(0f)) }
    val activeMarquee = marquee ?: staticMarquee
    Canvas(
        modifier.size(14.dp).testTag("Compact header working indicator").semantics {
            contentDescription = description
        },
    ) {
        drawRainbowDot(activeMarquee)
    }
}

// Share one clock across tabs and Activity rows. Only active lifecycle collectors keep it running.
private val workingPhase by lazy {
    flow {
            val start = SystemClock.uptimeMillis()
            while (true) {
                emit(((SystemClock.uptimeMillis() - start) % 1200L) / 1200f)
                delay(50L)
            }
        }
        .stateIn(
            CoroutineScope(Dispatchers.Main.immediate),
            SharingStarted.WhileSubscribed(replayExpirationMillis = 0L),
            0f,
        )
}

/** Call only for visible busy programs. Read the phase during drawing. */
@Composable
internal fun rememberWorkingPhase(working: Boolean): State<Float> {
    if (!working) return remember { mutableFloatStateOf(0f) }
    // A static mid-phase renders a solid bar when animations are disabled.
    if (!LocalMotionEnabled.current) return remember { mutableFloatStateOf(.5f) }
    return workingPhase.collectAsStateWithLifecycle()
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun TerminalControlButton(controlled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val label =
        stringResource(
            if (controlled) R.string.a11y_release_terminal_control
            else R.string.a11y_take_terminal_control,
        )
    androidx.compose.material3.TooltipBox(
        positionProvider =
            androidx.compose.material3.TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip {
                Text(
                    stringResource(
                        if (controlled) R.string.a11y_release_control
                        else R.string.a11y_take_control,
                    ),
                )
            }
        },
        state = androidx.compose.material3.rememberTooltipState(),
    ) {
        Box(
            Modifier.size(32.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(
                    1.dp,
                    if (enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(16.dp),
                )
                .background(
                    if (controlled) MaterialTheme.colorScheme.primary else Color.Transparent,
                )
                .semantics {
                    contentDescription = label
                    selected = controlled
                }
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            ChromeSymbol(
                ChromeIcon.POINTER,
                Modifier.size(16.dp),
                when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                    controlled -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.primary
                },
            )
        }
    }
}

@Composable
internal fun PositionDots(index: Int, count: Int, modifier: Modifier = Modifier) {
    val first = (index - 3).coerceIn(0, (count - 7).coerceAtLeast(0))
    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(minOf(count, 7)) { offset ->
            val active = first + offset == index
            Box(
                Modifier.size(if (active) 15.dp else 5.dp, 5.dp)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        RoundedCornerShape(3.dp),
                    ),
            )
        }
    }
}

/**
 * A floating tab bar keeps one length along the bottom, so its tabs scroll inside; a floating side
 * rail hugs its tabs instead.
 */
internal val FloatingTabBarWidth = 360.dp
internal val FloatingTabBarHeight = 52.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TerminalTabs(
    windows: List<WindowItem>,
    selectedId: String,
    enabled: Boolean,
    onSelect: (String) -> Unit,
    panePrograms: (WindowItem) -> List<ProgramIdentity>,
    selectedPane: (WindowItem) -> Int,
    paneTitle: (WindowItem, Int) -> String = { _, _ -> "" },
    isPaneWorking: (WindowItem, Int) -> Boolean = { _, _ -> false },
    paneWorking: (WindowItem) -> Boolean = { w -> w.blocks.indices.any { isPaneWorking(w, it) } },
    onClose: (WindowItem) -> Unit = {},
    onMove: (String, String?) -> Boolean = { _, _ -> false },
    reorderKey: String = "",
    animateWorking: Boolean = true,
    contentReady: Boolean = true,
    floating: Boolean = false,
    hazeState: HazeState? = null,
    handle: (@Composable () -> Unit)? = null,
    paneProgress: (WindowItem) -> TerminalProgress? = { null },
    tabAttention: (WindowItem) -> Int = { 0 },
    onFanToggle: ((String) -> Unit)? = null,
    onFanDismiss: () -> Unit = {},
    onFanAnchorBounds: (Rect) -> Unit = {},
    onFanBarBounds: (Rect) -> Unit = {},
    onFanAnchorGone: (String) -> Unit = {},
    onMenuOpenChange: (Boolean) -> Unit = {},
    onNewTab: (() -> Unit)? = null,
    showTopDivider: Boolean = true,
    actions: @Composable () -> Unit,
) {
    val newTab =
        if (!floating && currentTabWidth().first != TabWidthClass.NARROW) onNewTab else null
    val markerHeight = 3.dp
    val markerBottom = 5.dp
    val markerSpace = markerHeight + markerBottom
    val newTabLabel = stringResource(R.string.label_new_tab)
    val newTabButton: @Composable () -> Unit = {
        newTab?.let { onClick ->
            Box(
                Modifier.fillMaxHeight().padding(bottom = markerHeight),
                contentAlignment = Alignment.Center,
            ) {
                ChromeButton(ChromeIcon.ADD, newTabLabel, enabled = enabled, onClick = onClick)
            }
        }
    }
    val currentOnMenuOpenChange by rememberUpdatedState(onMenuOpenChange)
    DisposableEffect(floating) { onDispose { if (floating) currentOnMenuOpenChange(false) } }
    // A floating bar is a fixed-length rounded card over the terminal, so its tabs scroll inside
    // it.
    val barShape = RexTokens.shape.tabCell
    val barHeight = if (floating) FloatingTabBarHeight else 45.dp
    val divider = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f)
    val barModifier =
        if (floating)
            Modifier.fillMaxWidth()
                .height(barHeight)
                .shadow(3.dp, barShape, clip = false)
                .then(
                    if (hazeState == null)
                        Modifier.clip(barShape).background(MaterialTheme.colorScheme.surface)
                    else Modifier.paneFrost(hazeState, barShape),
                )
                .onGloballyPositioned { onFanBarBounds(it.boundsInRoot()) }
                .testTag("Floating tab bar")
                .padding(horizontal = 6.dp)
        else
            Modifier.fillMaxWidth()
                .height(barHeight)
                .then(
                    if (showTopDivider)
                        Modifier.drawWithContent {
                            drawContent()
                            val stroke = .5.dp.toPx()
                            drawLine(
                                divider,
                                Offset(0f, stroke / 2),
                                Offset(size.width, stroke / 2),
                                strokeWidth = stroke,
                            )
                        }
                    else Modifier,
                )
                .padding(start = 11.dp, end = 6.dp)
    var revealed by remember(reorderKey) { mutableStateOf(false) }
    LaunchedEffect(reorderKey, contentReady) { if (contentReady) revealed = true }
    if (!contentReady && !revealed) {
        // Reserve the dock's normal bounds so first-load metadata cannot resize the terminal.
        Row(barModifier, verticalAlignment = Alignment.CenterVertically) {
            handle?.invoke()
            newTabButton()
            Spacer(Modifier.weight(1f).fillMaxHeight())
            actions()
        }
        return
    }
    val list = rememberLazyListState()
    val tabsDescription = stringResource(R.string.a11y_tabs)
    val context = androidx.compose.ui.platform.LocalContext.current
    val marquee =
        rememberRainbowMarquee(
            animateWorking && windows.any { paneWorking(it) || paneProgress(it)?.busy == true },
        )
    val drag = remember(reorderKey) { TabDrag() }
    var menuId by remember(reorderKey) { mutableStateOf<String?>(null) }
    val ids = windows.map { it.id }
    val currentWindows by rememberUpdatedState(windows)
    val move by rememberUpdatedState(onMove)
    val haptic = LocalHapticFeedback.current
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val edge = with(LocalDensity.current) { 36.dp.toPx() }
    val speed = with(LocalDensity.current) { 420.dp.toPx() }
    val index = windows.indexOfFirst { it.id == selectedId }
    val measurer = rememberTextMeasurer()
    val textDensity = LocalDensity.current
    val labels = windows.mapIndexed { i, w ->
        val pane = selectedPane(w)
        val program = panePrograms(w).getOrNull(pane) ?: ProgramIdentity.Loading
        program.tabTitle(
            w.label,
            w.blocks.getOrNull(pane)?.label.orEmpty(),
            i + 1,
            paneTitle(w, pane),
        )
    }
    val contentWidths =
        remember(labels, index, measurer, textDensity) {
            val chrome =
                with(textDensity) { 36.dp.roundToPx() + 2 * 6.dp.roundToPx() + 2.dp.roundToPx() }
            labels.mapIndexed { i, title ->
                val style =
                    androidx.compose.ui.text.TextStyle(
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        letterSpacing = 0.sp,
                        fontWeight = if (i == index) FontWeight.Bold else FontWeight.Normal,
                        platformStyle =
                            androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
                    )
                (chrome +
                    measurer.measure(title, style, maxLines = 1, softWrap = false).size.width) /
                    textDensity.density
            }
        }
    // Remote changes cancel a local gesture; animated titles do not.
    LaunchedEffect(ids, enabled) {
        drag.cancel()
        menuId = null
    }
    LaunchedEffect(floating, drag.id, menuId) {
        if (floating && (drag.id != null || menuId != null)) onFanDismiss()
        currentOnMenuOpenChange(floating && menuId != null)
    }
    LaunchedEffect(drag.id) {
        var previous = withFrameNanos { it }
        while (drag.id != null) {
            val now = withFrameNanos { it }
            val dt = ((now - previous) / 1_000_000_000f).coerceAtMost(.05f)
            previous = now
            if (!drag.moved) continue
            val end = list.layoutInfo.viewportEndOffset.toFloat()
            val velocity =
                when {
                    drag.pointer < edge -> -((edge - drag.pointer) / edge).coerceIn(0f, 1f)
                    drag.pointer > end - edge ->
                        ((drag.pointer - end + edge) / edge).coerceIn(0f, 1f)
                    else -> 0f
                }
            if (velocity != 0f) {
                list.scrollBy(velocity * speed * dt)
                drag.cross(velocity, list)
            }
        }
    }
    Row(barModifier, verticalAlignment = Alignment.CenterVertically) {
        handle?.invoke()
        newTabButton()
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()) {
            val density = LocalDensity.current.density
            val widths =
                remember(maxWidth, contentWidths, index, density) {
                    tabWidths(maxWidth.value, contentWidths, index, density)
                }
            LaunchedEffect(selectedId, reorderKey, index, widths, maxWidth) {
                if (index >= 0 && drag.id == null) list.animateScrollToItem(index)
            }
            LazyRow(
                Modifier.fillMaxSize()
                    .clipToBounds()
                    .semantics { contentDescription = tabsDescription }
                    .pointerInput(enabled, reorderKey, ids, sign) {
                        if (enabled)
                            detectTabDrag(
                                start = { point ->
                                    val x = if (sign > 0) point.x else size.width - point.x
                                    val started = drag.start(currentWindows.map { it.id }, list, x)
                                    if (started) {
                                        menuId = null
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    started
                                },
                                move = { amount ->
                                    drag.move(amount.x * sign, viewConfiguration.touchSlop, list)
                                },
                                cancel = { drag.cancel() },
                                end = {
                                    val id = drag.id
                                    if (id != null) {
                                        if (drag.changed()) {
                                            val i = drag.order.indexOf(id)
                                            move(id, drag.order.getOrNull(i + 1))
                                        } else if (!drag.moved) menuId = id
                                    }
                                    drag.cancel()
                                },
                            )
                    },
                state = list,
                userScrollEnabled = drag.id == null,
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TAB_GAP_DP.dp),
            ) {
                val displayed =
                    if (drag.id == null) windows
                    else drag.order.mapNotNull { id -> windows.firstOrNull { it.id == id } }
                itemsIndexed(displayed, key = { _, w -> w.id }) { i, w ->
                    val windowIndex = windows.indexOfFirst { it.id == w.id }
                    fun moveBy(delta: Int): Boolean {
                        val target = windowIndex + delta
                        if (target !in windows.indices) return false
                        val reordered =
                            ids.toMutableList().apply {
                                removeAt(windowIndex)
                                add(target, w.id)
                            }
                        return onMove(w.id, reordered.getOrNull(target + 1))
                    }
                    val leftLabel =
                        if (sign > 0) stringResource(R.string.move_left)
                        else stringResource(R.string.move_right)
                    val rightLabel =
                        if (sign > 0) stringResource(R.string.move_right)
                        else stringResource(R.string.move_left)
                    val active = w.id == selectedId
                    val allocation = widths[windowIndex]
                    val width = allocation.width.dp
                    val showTitle = allocation.showTitle
                    val unread = tabAttention(w)
                    val progress = paneProgress(w)
                    val indicatorColor = terminalProgressColor(progress)
                    val busy = paneWorking(w) || progress?.busy == true
                    val breathe =
                        active &&
                            animateWorking &&
                            if (progress != null) progress.busy && progress.percent == null
                            else busy
                    val workPhase = rememberWorkingPhase(breathe)
                    val programs = panePrograms(w)
                    val pane = selectedPane(w)
                    val program = programs.getOrNull(pane) ?: ProgramIdentity.Loading
                    val title =
                        program.tabTitle(
                            w.label,
                            w.blocks.getOrNull(pane)?.label.orEmpty(),
                            i + 1,
                            paneTitle(w, pane),
                        )
                    val iconInset = (36.dp - programStackPaintedWidth(programs.size)) / 2
                    val tabOptionsLabel = stringResource(R.string.a11y_tab_options)
                    val tabContentDescription =
                        stringResource(R.string.a11y_tab_item, title, program.label) +
                            (progress?.let { ", ${terminalProgressDescription(it)}" }
                                ?: if (busy) ", ${stringResource(R.string.a11y_state_working)}"
                                else "")
                    Box(
                        Modifier.animateItem(
                                fadeInSpec = null,
                                fadeOutSpec = null,
                                placementSpec =
                                    if (drag.id == w.id) null
                                    else androidx.compose.animation.core.spring(),
                            )
                            .zIndex(if (drag.id == w.id) 1f else 0f)
                            .graphicsLayer { translationX = drag.translation(w.id, list) * sign },
                    ) {
                        if (floating && active) {
                            DisposableEffect(w.id) { onDispose { onFanAnchorGone(w.id) } }
                        }
                        val layoutDirection = LocalLayoutDirection.current
                        Column(
                            Modifier.height(45.dp)
                                .width(width)
                                .then(
                                    if (floating && active)
                                        Modifier.onGloballyPositioned {
                                            onFanAnchorBounds(it.boundsInRoot())
                                        }
                                    else Modifier,
                                )
                                .drawWithContent {
                                    drawContent()
                                    if (active) {
                                        val end = 5.dp.toPx()
                                        // A label makes the slot's invisible leading padding
                                        // asymmetric.
                                        val start = end + if (showTitle) iconInset.toPx() else 0f
                                        val bar =
                                            Size(
                                                (size.width - start - end).coerceAtLeast(0f),
                                                markerHeight.toPx(),
                                            )
                                        val origin =
                                            Offset(
                                                if (layoutDirection == LayoutDirection.Ltr) start
                                                else end,
                                                size.height - bar.height - markerBottom.toPx(),
                                            )
                                        val brightness =
                                            if (breathe) workingBarBrightness(workPhase.value)
                                            else 1f
                                        drawTabMarker(
                                            indicatorColor,
                                            origin,
                                            bar,
                                            progress?.percent,
                                            brightness,
                                        )
                                    }
                                }
                                .clipToBounds()
                                .background(
                                    if (drag.id == w.id && drag.moved)
                                        MaterialTheme.colorScheme.surfaceVariant
                                    else Color.Transparent,
                                )
                                .semantics(mergeDescendants = true) {
                                    contentDescription = tabContentDescription
                                }
                                .semantics {
                                    selected = active
                                    if (unread > 0)
                                        stateDescription =
                                            context.getString(
                                                R.string.a11y_activity_new_items,
                                                unread,
                                            )
                                    if (enabled) {
                                        onLongClick(tabOptionsLabel) {
                                            menuId = w.id
                                            true
                                        }
                                        customActions = buildList {
                                            if (windowIndex > 0)
                                                add(
                                                    CustomAccessibilityAction(leftLabel) {
                                                        moveBy(-1)
                                                    },
                                                )
                                            if (windowIndex < windows.lastIndex)
                                                add(
                                                    CustomAccessibilityAction(rightLabel) {
                                                        moveBy(1)
                                                    },
                                                )
                                        }
                                    }
                                }
                                .clickable(
                                    enabled = enabled,
                                    role = Role.Tab,
                                    onClick = {
                                        if (
                                            floating &&
                                                active &&
                                                w.blocks.size > 1 &&
                                                onFanToggle != null
                                        ) {
                                            onFanToggle(w.id)
                                        } else {
                                            if (floating) onFanDismiss()
                                            onSelect(w.id)
                                        }
                                    },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Row(
                                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement =
                                    Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally),
                            ) {
                                Box(Modifier.semantics { testTag = "Tab program icon ${w.id}" }) {
                                    ProgramStack(
                                        programs,
                                        pane,
                                        fixedSlot = true,
                                        marquee = marquee,
                                        isPaneWorking = {
                                            isPaneWorking(w, it) ||
                                                (it == pane && progress?.busy == true)
                                        },
                                        progress = progress,
                                    )
                                    if (unread > 0) {
                                        Box(
                                            Modifier.offset(x = 32.dp - iconInset, y = (-.5).dp)
                                                .size(8.dp)
                                                .border(
                                                    1.5.dp,
                                                    MaterialTheme.colorScheme.background,
                                                    androidx.compose.foundation.shape.CircleShape,
                                                )
                                                .background(
                                                    MaterialTheme.colorScheme.primary,
                                                    androidx.compose.foundation.shape.CircleShape,
                                                )
                                                .semantics { testTag = "Tab unread dot ${w.id}" },
                                        )
                                    }
                                }
                                if (showTitle)
                                    Text(
                                        title,
                                        Modifier.weight(1f, fill = false),
                                        fontSize = 12.sp,
                                        lineHeight = 18.sp,
                                        style =
                                            androidx.compose.ui.text.TextStyle(
                                                platformStyle =
                                                    androidx.compose.ui.text.PlatformTextStyle(
                                                        includeFontPadding = false,
                                                    ),
                                            ),
                                        fontWeight =
                                            if (active) FontWeight.Bold else FontWeight.Normal,
                                        color =
                                            if (active) MaterialTheme.colorScheme.onSurface
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        letterSpacing = 0.sp,
                                    )
                            }
                            Spacer(Modifier.height(markerSpace))
                        }
                        androidx.compose.material3.DropdownMenu(
                            menuId == w.id,
                            { menuId = null },
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                        ) {
                            TerminalMenuItem(
                                leftLabel,
                                ChromeIcon.LEFT,
                                enabled = enabled && windowIndex > 0,
                                onClick = {
                                    menuId = null
                                    moveBy(-1)
                                },
                            )
                            TerminalMenuItem(
                                rightLabel,
                                ChromeIcon.RIGHT,
                                enabled = enabled && windowIndex < windows.lastIndex,
                                onClick = {
                                    menuId = null
                                    moveBy(1)
                                },
                            )
                            TerminalMenuItem(
                                stringResource(R.string.close_tab),
                                ChromeIcon.CLOSE,
                                enabled = enabled,
                                onClick = {
                                    menuId = null
                                    onClose(w)
                                },
                            )
                        }
                    }
                }
            }
        }
        actions()
    }
}

internal val activityButtonDiameter = 41.dp

@Composable
internal fun TerminalActions(
    enabled: Boolean,
    activityEnabled: Boolean,
    onActivity: () -> Unit,
    onSwitcher: () -> Unit,
    attentionCount: Int = 0,
    keyboardLabel: String = "",
    onKeyboard: (() -> Unit)? = null,
    vertical: Boolean = false,
    @Suppress("UNUSED_PARAMETER") sideRail: Boolean = false,
    keyboard: (@Composable () -> Unit)? = null,
) {
    val activityDescription = stringResource(R.string.activity)
    val activityState =
        if (attentionCount > 0) stringResource(R.string.a11y_activity_new_items, attentionCount)
        else stringResource(R.string.a11y_activity_all_seen)
    val renderedKeyboard: (@Composable () -> Unit)? =
        keyboard
            ?: onKeyboard?.let { click ->
                { ChromeButton(ChromeIcon.KEYBOARD, keyboardLabel, enabled, onClick = click) }
            }
    val sidebarNewTab = if (!vertical) LocalSidebarNewTab.current else null
    val newTabButton: (@Composable () -> Unit)? = sidebarNewTab?.let { action ->
        {
            ChromeButton(
                ChromeIcon.ADD,
                stringResource(R.string.label_new_tab),
                enabled = action.enabled,
                readable = activityEnabled,
                onClick = action.onClick,
            )
        }
    }
    // The icon-only side rail stacks these actions.
    @Composable
    fun Group(content: @Composable () -> Unit) =
        if (vertical)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                content()
            }
        else
            BoxWithConstraints {
                val buttonCount =
                    1 +
                        (if (renderedKeyboard != null) 1 else 0) +
                        (if (newTabButton != null) 1 else 0)
                val (buttonWidth, spacing) =
                    if (constraints.hasBoundedWidth)
                        with(LocalDensity.current) {
                            val availableForSmall =
                                (constraints.maxWidth - activityButtonDiameter.roundToPx())
                                    .coerceAtLeast(0)
                            val widthPx =
                                (availableForSmall / buttonCount).coerceIn(
                                    24.dp.roundToPx(),
                                    36.dp.roundToPx(),
                                )
                            val gapPx =
                                ((constraints.maxWidth -
                                        widthPx * buttonCount -
                                        activityButtonDiameter.roundToPx()) / buttonCount)
                                    .coerceIn(0, 4.dp.roundToPx())
                            widthPx.toDp() to gapPx.toDp()
                        }
                    else 36.dp to 4.dp
                CompositionLocalProvider(LocalChromeButtonWidth provides buttonWidth) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(spacing),
                    ) {
                        content()
                    }
                }
            }
    val switcherButton: @Composable () -> Unit = {
        ChromeButton(
            ChromeIcon.SPLIT,
            stringResource(R.string.a11y_tabs_and_panes),
            enabled,
            readable = activityEnabled,
            onClick = onSwitcher,
        )
    }
    val activityButton: @Composable () -> Unit = {
        Box(
            Modifier.size(activityButtonDiameter).testTag("Activity button surface"),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.matchParentSize()
                    .clip(RoundedCornerShape(23.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            Box(
                Modifier.size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = activityEnabled, role = Role.Button, onClick = onActivity)
                    .semantics {
                        contentDescription = activityDescription
                        stateDescription = activityState
                    },
                contentAlignment = Alignment.Center,
            ) {
                ChromeSymbol(
                    ChromeIcon.EYE,
                    color =
                        tintOver(
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.surfaceVariant,
                            if (activityEnabled) .85f else .3f,
                        ),
                )
            }
            // Badge the eye glyph, rather than the corner of its larger touch target.
            if (attentionCount > 0)
                Box(
                    Modifier.align(Alignment.Center)
                        .offset(x = 7.dp, y = (-4).dp)
                        .size(9.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(5.dp),
                        )
                        .padding(1.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                        .semantics { testTag = "Activity unread dot" },
                )
        }
    }
    Group {
        if (!vertical) renderedKeyboard?.invoke()
        newTabButton?.invoke()
        switcherButton()
        activityButton()
        if (vertical) renderedKeyboard?.invoke()
    }
}

@Composable
internal fun TerminalKeyboardButton(
    controlled: Boolean,
    enabled: Boolean,
    keyboardVisible: Boolean,
    readable: Boolean = enabled,
    inputKey: String = "",
    onPaste: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val keyboardDescription =
        stringResource(
            when {
                !controlled -> R.string.a11y_take_control_and_show_keyboard
                keyboardVisible -> R.string.a11y_hide_keyboard
                else -> R.string.a11y_show_keyboard
            },
        )
    key(inputKey) {
        ChromeButton(
            if (keyboardVisible) ChromeIcon.HIDE_KEYBOARD else ChromeIcon.KEYBOARD,
            keyboardDescription,
            enabled,
            readable = readable,
            onLongClick = if (controlled && enabled) onPaste else null,
            onClick = onClick,
        )
    }
}

internal val KeyboardBarKeyGap = 4.dp
internal val KeyboardBarMinKeyWidth = 42.dp
internal val KeyboardBarFadingEdgeWidth = 20.dp
internal val KeyboardBarDividerHeight = 22.dp

internal fun keyboardBarKeyWidth(
    viewportWidth: Dp,
    keyCount: Int,
    minKeyWidth: Dp = KeyboardBarMinKeyWidth,
    gap: Dp = KeyboardBarKeyGap,
): Dp {
    if (keyCount <= 0) return minKeyWidth
    val even = (viewportWidth - gap * (keyCount - 1).coerceAtLeast(0)) / keyCount
    return maxOf(minKeyWidth, even)
}

internal fun keyboardBarFadingEdgeStrengths(
    scrollValue: Int,
    maxScrollValue: Int,
    fadeWidthPx: Float,
): Pair<Float, Float> {
    if (maxScrollValue <= 0 || fadeWidthPx <= 0f) return 0f to 0f
    val start = (scrollValue / fadeWidthPx).coerceIn(0f, 1f)
    val end = ((maxScrollValue - scrollValue) / fadeWidthPx).coerceIn(0f, 1f)
    return start to end
}

private fun Modifier.horizontalFadingEdge(
    scrollState: ScrollState,
    fadeWidth: Dp = KeyboardBarFadingEdgeWidth,
): Modifier =
    this.graphicsLayer {
            compositingStrategy =
                if (scrollState.maxValue > 0) CompositingStrategy.Offscreen
                else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            val fadePx = minOf(fadeWidth.toPx(), size.width / 2f)
            val (startStrength, endStrength) =
                keyboardBarFadingEdgeStrengths(scrollState.value, scrollState.maxValue, fadePx)
            val rtl = layoutDirection == LayoutDirection.Rtl
            val leftStrength = if (rtl) endStrength else startStrength
            val rightStrength = if (rtl) startStrength else endStrength
            if (leftStrength > 0f && fadePx > 0f) {
                drawRect(
                    brush =
                        Brush.horizontalGradient(
                            colors =
                                listOf(Color.Black.copy(alpha = 1f - leftStrength), Color.Black),
                            startX = 0f,
                            endX = fadePx,
                        ),
                    topLeft = Offset.Zero,
                    size = Size(fadePx, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
            if (rightStrength > 0f && fadePx > 0f) {
                val startX = size.width - fadePx
                drawRect(
                    brush =
                        Brush.horizontalGradient(
                            colors =
                                listOf(Color.Black, Color.Black.copy(alpha = 1f - rightStrength)),
                            startX = startX,
                            endX = size.width,
                        ),
                    topLeft = Offset(startX, 0f),
                    size = Size(fadePx, size.height),
                    blendMode = BlendMode.DstIn,
                )
            }
        }

@Composable
private fun KeyboardBarVerticalDivider(tag: String) {
    val thickness = with(LocalDensity.current) { 1f.toDp() }
    Box(
        Modifier.padding(horizontal = 4.dp)
            .width(thickness)
            .height(KeyboardBarDividerHeight)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
            .testTag(tag),
    )
}

@Composable
private fun KeyboardFnButton(
    enabled: Boolean,
    readable: Boolean,
    expanded: Boolean,
    showDescription: String,
    hideDescription: String,
    stateDescription: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val ink =
        if (expanded) tintOver(scheme.onPrimary, scheme.primary, if (readable) 1f else .38f)
        else if (readable) scheme.onSurface else scheme.onSurfaceVariant
    Box(
        Modifier.size(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (expanded) scheme.primary else Color.Transparent)
            .semantics(mergeDescendants = true) {
                contentDescription = if (expanded) hideDescription else showDescription
                this.stateDescription = stateDescription
                selected = expanded
            }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ChromeSymbol(ChromeIcon.GRID_2X2, color = ink)
    }
}

@Composable
internal fun KeyboardBar(
    controlled: Boolean,
    enabled: Boolean,
    control: Boolean,
    alt: Boolean,
    shift: Boolean,
    keyboardVisible: Boolean,
    onControl: () -> Unit,
    onAlt: () -> Unit,
    onShift: () -> Unit,
    onShiftPress: () -> Unit,
    onShiftRelease: (Boolean) -> Unit,
    onKey: (String) -> Unit,
    readable: Boolean = enabled,
    onControlShortcut: (String) -> Unit = {},
    inputKey: String = "",
    shortcutGesture: ControlShortcutGesture = ControlShortcutGesture.HOLD,
    arrowJoystickEnabled: Boolean = true,
    onPaste: (() -> Unit)? = null,
    onPrompt: ((Int) -> Unit)? = null,
    toolbarKeys: List<ToolbarKey> = ToolbarLayout.defaults,
    controlItems: List<ControlShortcut> = ControlShortcutConfig.defaults,
    showTopDivider: Boolean = true,
    enterAction: ToolbarEnterAction = ToolbarEnterAction.ENTER,
    onEnter: (ToolbarEnterAction) -> Unit = { onKey("enter") },
    onKeyboard: (() -> Unit)?,
) {
    val toolbar = ToolbarLayout.normalize(toolbarKeys)
    var expanded by remember { mutableStateOf(false) }
    val showExtraKeys = stringResource(R.string.a11y_show_extra_keys)
    val hideExtraKeys = stringResource(R.string.a11y_hide_extra_keys)
    val extraKeysState =
        stringResource(
            if (expanded) R.string.a11y_state_expanded else R.string.a11y_state_collapsed,
        )
    val terminalKeysDescription = stringResource(R.string.a11y_terminal_keys)
    val pasteKeyDescription = stringResource(R.string.a11y_paste_key)
    val tabKeyDescription = stringResource(R.string.a11y_tab_key)
    val keyScroll = rememberScrollState(initial = 0)
    LaunchedEffect(keyboardVisible) {
        if (!keyboardVisible) {
            expanded = false
            keyScroll.scrollTo(0)
        }
    }
    Column(Modifier.fillMaxWidth()) {
        Spacer(
            Modifier.fillMaxWidth()
                .height(1.dp)
                .then(
                    if (showTopDivider)
                        Modifier.background(
                            tintOver(
                                MaterialTheme.colorScheme.outline,
                                MaterialTheme.colorScheme.surface,
                                .4f,
                            ),
                        )
                    else Modifier,
                ),
        )
        Row(
            Modifier.fillMaxWidth().height(45.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            KeyboardFnButton(
                enabled = enabled,
                readable = readable,
                expanded = expanded,
                showDescription = showExtraKeys,
                hideDescription = hideExtraKeys,
                stateDescription = extraKeysState,
            ) {
                expanded = !expanded
            }
            if (toolbar.isEmpty()) {
                Spacer(Modifier.weight(1f).fillMaxHeight())
            } else {
                KeyboardBarVerticalDivider("Keyboard bar leading divider")
                BoxWithConstraints(
                    Modifier.weight(1f)
                        .fillMaxHeight()
                        .horizontalFadingEdge(keyScroll)
                        .testTag("Terminal keys viewport"),
                ) {
                    val visibleWidth = maxWidth
                    val minGroupWidth =
                        KeyboardBarMinKeyWidth * toolbar.size +
                            KeyboardBarKeyGap * (toolbar.size - 1).coerceAtLeast(0)
                    val fitsViewport = minGroupWidth <= visibleWidth
                    LaunchedEffect(fitsViewport) {
                        if (fitsViewport && keyScroll.value != 0) keyScroll.scrollTo(0)
                    }

                    @Composable
                    fun renderKeys(keyModifier: () -> Modifier) {
                        toolbar.forEach { item ->
                            key(item.id) {
                                val modifier = keyModifier()
                                when (item) {
                                    ToolbarKey.CONTROL ->
                                        ControlDockKey(
                                            controlled,
                                            control,
                                            readable,
                                            modifier,
                                            onControl,
                                            onControlShortcut,
                                            shortcutGesture,
                                            controlItems,
                                            inputKey,
                                        )
                                    ToolbarKey.ALT ->
                                        DockKey(
                                            "alt",
                                            controlled,
                                            alt,
                                            description = "Alt",
                                            modifier = modifier,
                                            icon = ChromeIcon.ALT,
                                            readable = readable,
                                            onClick = onAlt,
                                        )
                                    ToolbarKey.SHIFT ->
                                        ShiftDockKey(
                                            controlled,
                                            shift,
                                            modifier,
                                            onShift,
                                            onShiftPress,
                                            onShiftRelease,
                                            readable = readable,
                                        )
                                    ToolbarKey.ARROWS ->
                                        ArrowJoystickDockKey(
                                            controlled,
                                            modifier,
                                            onKey,
                                            readable,
                                            inputKey,
                                            keyboardVisible,
                                            arrowJoystickEnabled,
                                            onPrompt,
                                        )
                                    ToolbarKey.PASTE ->
                                        DockKey(
                                            "paste",
                                            controlled && onPaste != null,
                                            description = pasteKeyDescription,
                                            modifier = modifier,
                                            icon = ChromeIcon.PASTE,
                                            readable = readable,
                                        ) {
                                            onPaste?.invoke()
                                        }
                                    ToolbarKey.ENTER -> {
                                        val enterLabel = stringResource(enterAction.labelRes)
                                        DockKey(
                                            enterLabel,
                                            controlled,
                                            description = enterLabel,
                                            modifier = modifier,
                                            icon = enterAction.icon,
                                            readable = readable,
                                        ) {
                                            onEnter(enterAction)
                                        }
                                    }
                                    else ->
                                        DockKey(
                                            item.label,
                                            controlled,
                                            description =
                                                if (item == ToolbarKey.TAB) tabKeyDescription
                                                else item.label,
                                            modifier = modifier,
                                            icon = item.icon,
                                            readable = readable,
                                            repeat =
                                                item in
                                                    listOf(
                                                        ToolbarKey.BACKSPACE,
                                                        ToolbarKey.DELETE,
                                                        ToolbarKey.UP,
                                                        ToolbarKey.DOWN,
                                                        ToolbarKey.LEFT,
                                                        ToolbarKey.RIGHT,
                                                    ),
                                            inputKey = inputKey,
                                        ) {
                                            if (item.controlLetter.isNotBlank())
                                                onControlShortcut(item.controlLetter)
                                            else onKey(item.terminal)
                                        }
                                }
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxSize()
                            .systemGestureExclusion()
                            .horizontalScroll(keyScroll)
                            .semantics { contentDescription = terminalKeysDescription },
                        horizontalArrangement = Arrangement.spacedBy(KeyboardBarKeyGap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (fitsViewport) {
                            Row(
                                Modifier.width(visibleWidth).fillMaxHeight(),
                                horizontalArrangement = Arrangement.spacedBy(KeyboardBarKeyGap),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                renderKeys { Modifier.weight(1f) }
                            }
                        } else {
                            renderKeys { Modifier.width(KeyboardBarMinKeyWidth) }
                        }
                    }
                }
                if (onKeyboard != null) {
                    KeyboardBarVerticalDivider("Keyboard bar trailing divider")
                }
            }
            if (onKeyboard != null)
                TerminalKeyboardButton(
                    controlled,
                    enabled,
                    keyboardVisible,
                    readable,
                    inputKey,
                    onPaste,
                    onKeyboard,
                )
        }
        if (expanded) {
            val extra =
                listOf(
                    (1..6).map { "F$it" to "f$it" },
                    (7..12).map { "F$it" to "f$it" },
                    listOf(
                        stringResource(R.string.key_home) to "home",
                        stringResource(R.string.key_page_up) to "pageup",
                        stringResource(R.string.key_page_down) to "pagedown",
                        stringResource(R.string.key_end) to "end",
                        stringResource(R.string.key_insert) to "insert",
                        stringResource(R.string.key_delete) to "delete",
                        stringResource(R.string.key_backspace) to "backspace",
                    ),
                )
            for (row in extra) Row(
                Modifier.fillMaxWidth()
                    .height(43.dp)
                    .padding(horizontal = 8.dp)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for ((label, key) in row) DockKey(
                    label,
                    controlled,
                    description =
                        if (key.startsWith("f")) stringResource(R.string.a11y_function_key, label)
                        else label,
                    modifier = Modifier.weight(1f),
                    readable = readable,
                    icon = if (key == "backspace") ChromeIcon.BACKSPACE else null,
                    repeat = key in listOf("delete", "backspace"),
                    inputKey = inputKey,
                ) {
                    onKey(key)
                }
            }
        }
    }
}

@Composable
private fun DockKey(
    label: String,
    enabled: Boolean,
    active: Boolean = false,
    description: String = label,
    modifier: Modifier = Modifier.width(if (label == "ctrl") 47.dp else 40.dp),
    icon: ChromeIcon? = null,
    readable: Boolean = enabled,
    repeat: Boolean = false,
    inputKey: String = "",
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .semantics(mergeDescendants = true) {
                contentDescription = description
                selected = active
            }
            .then(
                if (repeat) Modifier.repeatKey(enabled, inputKey, onKey = onClick)
                else
                    Modifier.clickable(enabled = enabled, role = Role.Button) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    },
            ),
        contentAlignment = Alignment.Center,
    ) {
        val color =
            tintOver(
                if (active) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                if (readable) 1f else .38f,
            )
        if (icon != null) ChromeSymbol(icon, Modifier.size(20.dp), color)
        else
            Text(
                label,
                fontFamily = MonoUi,
                fontSize = 11.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                color = color,
                letterSpacing = 0.sp,
            )
    }
}

@Composable
private fun ShiftDockKey(
    enabled: Boolean,
    active: Boolean,
    modifier: Modifier,
    onToggle: () -> Unit,
    onPress: () -> Unit,
    onRelease: (Boolean) -> Unit,
    readable: Boolean = enabled,
) {
    val press by rememberUpdatedState(onPress)
    val release by rememberUpdatedState(onRelease)
    val shiftDescription = stringResource(R.string.a11y_shift_key)
    val shiftStateDescription =
        stringResource(if (active) R.string.a11y_state_on else R.string.a11y_state_off)
    Box(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .semantics {
                contentDescription = shiftDescription
                selected = active
                role = Role.Button
                stateDescription = shiftStateDescription
                if (enabled)
                    onClick {
                        onToggle()
                        true
                    }
                else disabled()
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown()
                    press()
                    var cancelled = true
                    try {
                        while (true) {
                            val change =
                                awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                                    ?: break
                            if (change.isConsumed) break
                            if (!change.pressed) {
                                cancelled =
                                    change.position.x !in 0f..size.width.toFloat() ||
                                        change.position.y !in 0f..size.height.toFloat()
                                if (!cancelled) change.consume()
                                break
                            }
                        }
                    } finally {
                        release(cancelled)
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        ChromeSymbol(
            ChromeIcon.SHIFT,
            Modifier.size(20.dp),
            tintOver(
                if (active) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
                if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                if (readable) 1f else .38f,
            ),
        )
    }
}
