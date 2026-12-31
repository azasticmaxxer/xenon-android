package app.xenon.android.ui.components

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xenon.android.R
import app.xenon.android.data.PollData
import app.xenon.android.data.TickState
import app.xenon.android.ui.theme.LocalXenonColors
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Exact WhatsApp-style speech bubble shape with a subtle top-corner tail on the
 * first message of a sender group and clean rounded corners on grouped messages.
 */
class WhatsAppBubbleShape(
    private val isMine: Boolean,
    private val showTail: Boolean,
    private val cornerRadiusDp: Dp = 10.dp,
    private val tailWidthDp: Dp = 7.dp
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val r = with(density) { cornerRadiusDp.toPx() }.coerceAtMost(minOf(size.width, size.height) / 2f)
        val t = if (showTail) with(density) { tailWidthDp.toPx() } else 0f
        val path = Path().apply {
            if (isMine) {
                val bodyRight = size.width - t
                moveTo(r, 0f)
                if (showTail) {
                    // Top edge out into WhatsApp outgoing right tail
                    lineTo(size.width - 1.5f, 0f)
                    quadraticTo(size.width + 0.5f, 0f, size.width - 1.2f, 2.2f)
                    lineTo(bodyRight, t * 1.45f)
                } else {
                    lineTo(bodyRight - r, 0f)
                    quadraticTo(bodyRight, 0f, bodyRight, r)
                }
                lineTo(bodyRight, size.height - r)
                quadraticTo(bodyRight, size.height, bodyRight - r, size.height)
                lineTo(r, size.height)
                quadraticTo(0f, size.height, 0f, size.height - r)
                lineTo(0f, r)
                quadraticTo(0f, 0f, r, 0f)
            } else {
                val bodyLeft = t
                if (showTail) {
                    // WhatsApp incoming left tail
                    moveTo(1.5f, 0f)
                    lineTo(size.width - r, 0f)
                } else {
                    moveTo(bodyLeft + r, 0f)
                    lineTo(size.width - r, 0f)
                }
                quadraticTo(size.width, 0f, size.width, r)
                lineTo(size.width, size.height - r)
                quadraticTo(size.width, size.height, size.width - r, size.height)
                lineTo(bodyLeft + r, size.height)
                quadraticTo(bodyLeft, size.height, bodyLeft, size.height - r)
                if (showTail) {
                    lineTo(bodyLeft, t * 1.45f)
                    lineTo(1.2f, 2.2f)
                    quadraticTo(-0.5f, 0f, 1.5f, 0f)
                } else {
                    lineTo(bodyLeft, r)
                    quadraticTo(bodyLeft, 0f, bodyLeft + r, 0f)
                }
            }
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Tiny sibling speech-bubble tail triangle rendered cleanly alongside a convex
 * RoundedCornerShape so Android 7–9 HWUI (e.g. Android 8.1) never drops the bubble.
 */
@Composable
fun WhatsAppBubbleTail(
    isMine: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(width = 7.dp, height = 10.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (isMine) {
                moveTo(0f, 0f)
                lineTo(w, 0f)
                lineTo(0f, h)
            } else {
                moveTo(w, 0f)
                lineTo(0f, 0f)
                lineTo(w, h)
            }
            close()
        }
        drawPath(path = path, color = color)
    }
}

/**
 * Vector-drawn WhatsApp checkmarks matching exact overlapping proportions,
 * stroke weight, and read-blue color transition animation.
 */
@Composable
fun WhatsAppTicks(
    state: TickState,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 16.dp,
    overrideDefaultColor: Color? = null,
    overrideReadColor: Color? = null
) {
    val c = LocalXenonColors.current
    val isRead = state == TickState.READ
    val targetColor = if (isRead) (overrideReadColor ?: c.tickRead) else (overrideDefaultColor ?: c.tickDefault)
    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 280),
        label = "tickColor"
    )
    val scale by animateFloatAsState(
        targetValue = if (isRead) 1f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tickScale"
    )

    if (state == TickState.SENT) {
        Text(
            text = "not reached",
            color = (overrideDefaultColor ?: c.tickDefault).copy(alpha = 0.85f),
            fontSize = 9.5.sp,
            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            modifier = modifier
        )
        return
    }

    val width = sizeDp
    val height = sizeDp * 0.68f

    Canvas(
        modifier = modifier
            .size(width = width, height = height)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        val w = size.width
        val h = size.height
        val strokePx = (1.42.dp.toPx()).coerceAtLeast(1.8f)
        val stroke = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Left checkmark (full WhatsApp tick)
        val first = Path().apply {
            moveTo(w * 0.06f, h * 0.55f)
            lineTo(w * 0.27f, h * 0.82f)
            lineTo(w * 0.63f, h * 0.18f)
        }
        // Right parallel checkmark (shifted ~32% right, intersecting cleanly)
        val second = Path().apply {
            moveTo(w * 0.40f, h * 0.70f)
            lineTo(w * 0.52f, h * 0.82f)
            lineTo(w * 0.92f, h * 0.18f)
        }
        drawPath(first, color = animatedColor, style = stroke)
        drawPath(second, color = animatedColor, style = stroke)
    }
}

/**
 * Smooth 3-dot staggered WhatsApp typing indicator.
 */
@Composable
fun TypingDotsIndicator(
    color: Color = LocalXenonColors.current.textMuted,
    dotSize: Dp = 6.dp
) {
    val transition = rememberInfiniteTransition(label = "typing")
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        for (i in 0..2) {
            val offsetY by transition.animateFloat(
                initialValue = 0f,
                targetValue = -5f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, delayMillis = i * 140, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$i"
            )
            val alpha by transition.animateFloat(
                initialValue = 0.4f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 480, delayMillis = i * 140, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dotAlpha$i"
            )
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        translationY = offsetY
                        this.alpha = alpha
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun WhatsAppDefaultAvatar(modifier: Modifier = Modifier) {
    val c = LocalXenonColors.current
    val bgColor = if (c.isDark) Color(0xFF62727B) else Color(0xFFCFD8DC)
    val fgColor = if (c.isDark) Color(0xFFDCE4E8) else Color(0xFFFFFFFF)
    Canvas(modifier = modifier.clip(CircleShape).background(bgColor)) {
        val w = size.width
        val h = size.height
        // Head
        drawCircle(
            color = fgColor,
            radius = w * 0.19f,
            center = Offset(w * 0.5f, h * 0.37f)
        )
        // Shoulders
        drawOval(
            color = fgColor,
            topLeft = Offset(w * 0.14f, h * 0.60f),
            size = androidx.compose.ui.geometry.Size(w * 0.72f, h * 0.58f)
        )
    }
}

@Composable
fun UserAvatar(
    avatarUrl: String?,
    size: Dp,
    showOnlineDot: Boolean = false,
    isGlobal: Boolean = false,
    isAi: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = LocalXenonColors.current
    Box(modifier = modifier.size(size)) {
        if (isAi) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            colors = listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6), Color(0xFF06B6D4))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = "Xenon AI",
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.54f)
                )
            }
        } else if (isGlobal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(c.accent.copy(alpha = if (c.isDark) 0.22f else 0.14f))
                    .border(1.dp, c.accent.copy(alpha = 0.3f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Public,
                    contentDescription = "Global Chat",
                    tint = c.accent,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
        } else if (!avatarUrl.isNullOrBlank()) {
            Box(modifier = Modifier.fillMaxSize().clip(CircleShape)) {
                WhatsAppDefaultAvatar(modifier = Modifier.fillMaxSize())
                AsyncImage(
                    model = avatarUrl,
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            WhatsAppDefaultAvatar(modifier = Modifier.fillMaxSize())
        }

        if (showOnlineDot) {
            val dotPulse = rememberInfiniteTransition(label = "onlineDot")
            val dotScale by dotPulse.animateFloat(
                initialValue = 0.92f,
                targetValue = 1.10f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "onlineDotScale"
            )
            Box(
                modifier = Modifier
                    .size((size * 0.27f).coerceAtLeast(10.dp))
                    .align(Alignment.BottomEnd)
                    .graphicsLayer {
                        scaleX = dotScale
                        scaleY = dotScale
                    }
                    .clip(CircleShape)
                    .background(c.bgPanel)
                    .padding(1.8.dp)
                    .clip(CircleShape)
                    .background(c.accent)
            )
        }
    }
}

private val XenonFormatRegex = Regex(
    """((?:https?://)?(?:www\.)?[-a-zA-Z0-9@:%._+~#=]{1,256}\.[a-zA-Z0-9()]{2,6}\b(?:[-a-zA-Z0-9()@:%_+.~#?&/=]*)|`[^`\n]+`|\*[^*\n]+\*|_[^_\n]+_|~[^~\n]+~)""",
    RegexOption.IGNORE_CASE
)

@Composable
fun LinkifiedMessageText(
    text: String,
    color: Color,
    linkColor: Color,
    fontSizeSp: Float = 14.5f
) {
    val context = LocalContext.current
    val annotated = remember(text, color, linkColor) {
        buildAnnotatedString {
            var cursor = 0
            for (match in XenonFormatRegex.findAll(text)) {
                val range = match.range
                if (range.first > cursor) {
                    append(text.substring(cursor, range.first))
                }
                val raw = match.value
                val start = length
                when {
                    raw.startsWith("`") && raw.endsWith("`") && raw.length > 2 -> {
                        append(raw.substring(1, raw.length - 1))
                        addStyle(
                            SpanStyle(
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                background = Color(0x28000000)
                            ),
                            start,
                            length
                        )
                    }
                    raw.startsWith("*") && raw.endsWith("*") && raw.length > 2 -> {
                        append(raw.substring(1, raw.length - 1))
                        addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                    }
                    raw.startsWith("_") && raw.endsWith("_") && raw.length > 2 -> {
                        append(raw.substring(1, raw.length - 1))
                        addStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic), start, length)
                    }
                    raw.startsWith("~") && raw.endsWith("~") && raw.length > 2 -> {
                        append(raw.substring(1, raw.length - 1))
                        addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, length)
                    }
                    raw.contains(".") -> {
                        val url = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw else "https://$raw"
                        append(raw)
                        addStyle(
                            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                            start,
                            length
                        )
                        addStringAnnotation("URL", url, start, length)
                    }
                    else -> append(raw)
                }
                cursor = range.last + 1
            }
            if (cursor < text.length) append(text.substring(cursor))
        }
    }
    @Suppress("DEPRECATION")
    ClickableText(
        text = annotated,
        style = TextStyle(color = color, fontSize = fontSizeSp.sp, lineHeight = (fontSizeSp + 5f).sp),
        onClick = { offset ->
            annotated.getStringAnnotations("URL", offset, offset).firstOrNull()?.let { ann ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ann.item)))
                }
            }
        }
    )
}

@Composable
fun PollBubbleContent(
    poll: PollData,
    reactions: Map<String, List<String>>,
    currentUserId: String,
    onVote: (Int) -> Unit
) {
    val c = LocalXenonColors.current
    val totalVotes = remember(reactions, poll) {
        poll.options.indices.sumOf { reactions["opt_$it"]?.size ?: 0 }
    }
    Column(modifier = Modifier.widthIn(min = 215.dp, max = 278.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = poll.question,
            color = c.textPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 19.sp
        )
        Text(
            text = if (totalVotes == 1) "1 vote" else "$totalVotes votes",
            color = c.msgMeta,
            fontSize = 11.sp
        )
        poll.options.forEachIndexed { idx, option ->
            val voters = reactions["opt_$idx"].orEmpty()
            val voted = currentUserId in voters
            val targetFraction = if (totalVotes > 0) (voters.size.toFloat() / totalVotes.toFloat()).coerceIn(0f, 1f) else 0f
            val animFraction by animateFloatAsState(
                targetValue = targetFraction,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
                label = "pollBar$idx"
            )
            val pct = (targetFraction * 100f).toInt()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onVote(idx) }
                    .padding(vertical = 2.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(if (voted) c.accent else Color.Transparent)
                            .border(1.5.dp, if (voted) c.accent else c.textMuted, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (voted) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                    Text(
                        text = option,
                        color = c.textPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = if (voted) FontWeight.Medium else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${voters.size} ($pct%)",
                        color = c.msgMeta,
                        fontSize = 11.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(c.quoteBg)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animFraction)
                            .clip(RoundedCornerShape(3.dp))
                            .background(c.accent)
                    )
                }
            }
        }
    }
}

private val StaticWaveHeights = listOf(
    0.32f, 0.55f, 0.80f, 0.42f, 0.68f, 0.94f, 0.50f, 0.72f, 0.36f, 0.85f,
    0.62f, 0.44f, 0.90f, 0.58f, 0.76f, 0.34f, 0.64f, 0.88f, 0.48f, 0.70f,
    0.38f, 0.60f, 0.78f, 0.40f
)

@Composable
fun VoicePlayerBubble(url: String) {
    val c = LocalXenonColors.current
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var durationLabel by remember { mutableStateOf("0:00") }
    var speed by remember { mutableFloatStateOf(1f) }
    val playerHolder = remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(url) {
        onDispose {
            runCatching {
                playerHolder.value?.stop()
                playerHolder.value?.release()
                playerHolder.value = null
            }
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val mp = playerHolder.value
            if (mp != null && mp.duration > 0) {
                progress = (mp.currentPosition.toFloat() / mp.duration).coerceIn(0f, 1f)
                val secs = mp.currentPosition / 1000
                durationLabel = String.format(Locale.US, "%d:%02d", secs / 60, secs % 60)
            }
            delay(120)
        }
    }

    Row(
        modifier = Modifier
            .width(244.dp)
            .padding(top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = {
                val existing = playerHolder.value
                if (isPlaying && existing != null) {
                    runCatching { existing.pause() }
                    isPlaying = false
                } else if (existing != null) {
                    runCatching {
                        existing.playbackParams = existing.playbackParams.setSpeed(speed)
                        existing.start()
                    }
                    isPlaying = true
                } else {
                    runCatching {
                        val mp = MediaPlayer().apply {
                            setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .build()
                            )
                            setDataSource(url)
                            setOnPreparedListener {
                                val totalSecs = (it.duration / 1000).coerceAtLeast(0)
                                durationLabel = String.format(Locale.US, "%d:%02d", totalSecs / 60, totalSecs % 60)
                                runCatching { it.playbackParams = it.playbackParams.setSpeed(speed) }
                                it.start()
                                isPlaying = true
                            }
                            setOnCompletionListener {
                                isPlaying = false
                                progress = 0f
                            }
                            prepareAsync()
                        }
                        playerHolder.value = mp
                    }
                }
            },
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(c.accent)
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = "Play voice message",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            val activeColor = c.tickRead
            val inactiveColor = c.msgMeta.copy(alpha = 0.35f)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
            ) {
                val count = StaticWaveHeights.size
                val barW = 2.6.dp.toPx()
                val gap = (size.width - count * barW) / (count - 1).coerceAtLeast(1)
                for (i in 0 until count) {
                    val frac = i.toFloat() / count.toFloat()
                    val h = (size.height * StaticWaveHeights[i]).coerceAtLeast(3.dp.toPx())
                    val x = i * (barW + gap)
                    val y = (size.height - h) / 2f
                    drawRoundRect(
                        color = if (frac <= progress) activeColor else inactiveColor,
                        topLeft = Offset(x, y),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(text = durationLabel, color = c.msgMeta, fontSize = 10.5.sp)
        }
        Spacer(Modifier.width(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(c.quoteBg)
                .clickable {
                    speed = when (speed) {
                        1f -> 1.5f
                        1.5f -> 2f
                        else -> 1f
                    }
                    playerHolder.value?.let { mp ->
                        if (isPlaying) runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
                    }
                }
                .padding(horizontal = 7.dp, vertical = 3.dp)
        ) {
            Text(
                text = if (speed == 1.5f) "1.5x" else "${speed.toInt()}x",
                color = c.textSecondary,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ToastBanner(message: String?, modifier: Modifier = Modifier) {
    val c = LocalXenonColors.current
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .shadow(6.dp, RoundedCornerShape(999.dp), ambientColor = c.bubbleShadow, spotColor = c.bubbleShadow)
                .clip(RoundedCornerShape(999.dp))
                .background(c.bgHeader)
                .border(1.dp, c.accent.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                .padding(horizontal = 18.dp, vertical = 9.dp)
        ) {
            Text(text = message.orEmpty(), color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

fun formatTimeShort(ms: Long): String {
    if (ms <= 0L) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
}

fun formatDateChip(ms: Long): String {
    if (ms <= 0L) return "TODAY"
    val cal = Calendar.getInstance().apply { timeInMillis = ms }
    val today = Calendar.getInstance()
    val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        cal.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) -> "TODAY"
        cal.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR) -> "YESTERDAY"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(ms)).uppercase(Locale.getDefault())
    }
}

/**
 * Cached WhatsApp-style subtle doodle wallpaper drawn with vector strokes
 * (chat bubbles, hearts, stars, crescents, music notes, envelopes, lightning).
 */
@Composable
fun WhatsAppDoodleWallpaper(
    color: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val tile = 92.dp.toPx()
        val stroke = Stroke(width = 1.25.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val cols = (size.width / tile).toInt() + 1
        val rows = (size.height / tile).toInt() + 1

        for (r in 0..rows) {
            for (col in 0..cols) {
                val ox = col * tile + (if (r % 2 == 1) tile * 0.45f else 0f)
                val oy = r * tile
                val variant = (r * 3 + col * 5) % 4

                // Tiny chat bubble
                val bx = ox + 14.dp.toPx()
                val by = oy + 16.dp.toPx()
                val bubble = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            left = bx,
                            top = by,
                            right = bx + 18.dp.toPx(),
                            bottom = by + 13.dp.toPx(),
                            cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                        )
                    )
                }
                drawPath(bubble, color = color, style = stroke)

                // Small 4-point sparkle
                val sx = ox + 58.dp.toPx()
                val sy = oy + 20.dp.toPx()
                val sr = 6.dp.toPx()
                val star = Path().apply {
                    moveTo(sx, sy - sr)
                    quadraticTo(sx, sy, sx + sr, sy)
                    quadraticTo(sx, sy, sx, sy + sr)
                    quadraticTo(sx, sy, sx - sr, sy)
                    quadraticTo(sx, sy, sx, sy - sr)
                    close()
                }
                drawPath(star, color = color, style = stroke)

                // Subtle alternate icon per cell
                val lx = ox + 28.dp.toPx()
                val ly = oy + 58.dp.toPx()
                when (variant) {
                    0 -> {
                        // Heart
                        val h = 7.dp.toPx()
                        val heart = Path().apply {
                            moveTo(lx, ly + h * 0.85f)
                            quadraticTo(lx - h * 1.4f, ly - h * 0.1f, lx - h * 0.5f, ly - h * 0.7f)
                            quadraticTo(lx, ly - h * 0.9f, lx, ly - h * 0.2f)
                            quadraticTo(lx, ly - h * 0.9f, lx + h * 0.5f, ly - h * 0.7f)
                            quadraticTo(lx + h * 1.4f, ly - h * 0.1f, lx, ly + h * 0.85f)
                            close()
                        }
                        drawPath(heart, color = color, style = stroke)
                    }
                    1 -> {
                        // Crescent / circle ring
                        drawCircle(color = color, radius = 6.dp.toPx(), center = Offset(lx, ly), style = stroke)
                        drawCircle(color = color, radius = 2.dp.toPx(), center = Offset(lx + 11.dp.toPx(), ly - 6.dp.toPx()))
                    }
                    2 -> {
                        // Envelope
                        val ew = 16.dp.toPx()
                        val eh = 11.dp.toPx()
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(lx - ew / 2f, ly - eh / 2f),
                            size = Size(ew, eh),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            style = stroke
                        )
                        val flap = Path().apply {
                            moveTo(lx - ew / 2f, ly - eh / 2f)
                            lineTo(lx, ly + 1.dp.toPx())
                            lineTo(lx + ew / 2f, ly - eh / 2f)
                        }
                        drawPath(flap, color = color, style = stroke)
                    }
                    else -> {
                        // Paper plane / send arrow
                        val plane = Path().apply {
                            moveTo(lx - 8.dp.toPx(), ly - 3.dp.toPx())
                            lineTo(lx + 9.dp.toPx(), ly - 7.dp.toPx())
                            lineTo(lx + 1.dp.toPx(), ly + 8.dp.toPx())
                            lineTo(lx - 1.dp.toPx(), ly + 1.dp.toPx())
                            close()
                        }
                        drawPath(plane, color = color, style = stroke)
                    }
                }

                // Micro dot accents
                drawCircle(color = color, radius = 1.6.dp.toPx(), center = Offset(ox + 72.dp.toPx(), oy + 56.dp.toPx()))
                drawCircle(color = color, radius = 1.3.dp.toPx(), center = Offset(ox + 44.dp.toPx(), oy + 78.dp.toPx()))
            }
        }
    }
}

