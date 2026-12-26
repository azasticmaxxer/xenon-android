package app.xenon.android.ui.components

import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.xenon.android.R
import app.xenon.android.data.PollData
import app.xenon.android.ui.theme.LocalXenonColors
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun UserAvatar(
    avatarUrl: String?,
    size: Dp,
    showOnlineDot: Boolean = false,
    isGlobal: Boolean = false,
    modifier: Modifier = Modifier
) {
    val c = LocalXenonColors.current
    Box(modifier = modifier.size(size)) {
        if (isGlobal) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(c.bgInput),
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
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Avatar",
                placeholder = painterResource(R.drawable.xenon_logo),
                error = painterResource(R.drawable.xenon_logo),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(c.bgInput)
            )
        } else {
            Image(
                painter = painterResource(R.drawable.xenon_logo),
                contentDescription = "Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(c.bgInput)
            )
        }

        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .size(size * 0.27f)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(c.bgPanel)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(c.accent)
            )
        }
    }
}

@Composable
fun GoogleGIcon(size: Dp = 18.dp) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sx = w / 24f
        val sy = h / 24f

        // Blue
        drawPath(
            Path().apply {
                moveTo(23.745f * sx, 12.27f * sy)
                cubicTo(23.745f * sx, 11.57f * sy, 23.685f * sx, 10.87f * sy, 23.555f * sx, 10.2f * sy)
                lineTo(12f * sx, 10.2f * sy)
                lineTo(12f * sx, 14.71f * sy)
                lineTo(18.6f * sx, 14.71f * sy)
                cubicTo(18.31f * sx, 16.23f * sy, 17.46f * sx, 17.53f * sy, 16.2f * sx, 18.39f * sy)
                lineTo(16.2f * sx, 21.44f * sy)
                lineTo(20.08f * sx, 21.44f * sy)
                cubicTo(22.35f * sx, 19.35f * sy, 23.745f * sx, 16.27f * sy, 23.745f * sx, 12.27f * sy)
                close()
            },
            color = Color(0xFF4285F4)
        )
        // Green
        drawPath(
            Path().apply {
                moveTo(12f * sx, 24f * sy)
                cubicTo(15.24f * sx, 24f * sy, 17.95f * sx, 22.92f * sy, 19.93f * sx, 21.09f * sy)
                lineTo(16.05f * sx, 18.04f * sy)
                cubicTo(14.97f * sx, 18.76f * sy, 13.6f * sx, 19.2f * sy, 12f * sx, 19.2f * sy)
                cubicTo(8.88f * sx, 19.2f * sy, 6.23f * sx, 17.09f * sy, 5.28f * sx, 14.24f * sy)
                lineTo(1.29f * sx, 14.24f * sy)
                lineTo(1.29f * sx, 17.38f * sy)
                cubicTo(3.26f * sx, 21.3f * sy, 7.31f * sx, 24f * sy, 12f * sx, 24f * sy)
                close()
            },
            color = Color(0xFF34A853)
        )
        // Yellow
        drawPath(
            Path().apply {
                moveTo(5.28f * sx, 14.24f * sy)
                cubicTo(5.04f * sx, 13.52f * sy, 4.9f * sx, 12.75f * sy, 4.9f * sx, 12f * sy)
                cubicTo(4.9f * sx, 11.25f * sy, 5.04f * sx, 10.48f * sy, 5.28f * sx, 9.76f * sy)
                lineTo(5.28f * sx, 6.62f * sy)
                lineTo(1.29f * sx, 6.62f * sy)
                cubicTo(0.47f * sx, 8.24f * sy, 0f * sx, 10.06f * sy, 0f * sx, 12f * sy)
                cubicTo(0f * sx, 13.94f * sy, 0.47f * sx, 15.76f * sy, 1.29f * sx, 17.38f * sy)
                lineTo(5.28f * sx, 14.24f * sy)
                close()
            },
            color = Color(0xFFFBBC05)
        )
        // Red
        drawPath(
            Path().apply {
                moveTo(12f * sx, 4.75f * sy)
                cubicTo(13.77f * sx, 4.75f * sy, 15.35f * sx, 5.36f * sy, 16.6f * sx, 6.55f * sy)
                lineTo(20.02f * sx, 3.13f * sy)
                cubicTo(17.95f * sx, 1.19f * sy, 15.24f * sx, 0f * sy, 12f * sx, 0f * sy)
                cubicTo(7.31f * sx, 0f * sy, 3.26f * sx, 2.7f * sy, 1.29f * sx, 6.62f * sy)
                lineTo(5.28f * sx, 9.76f * sy)
                cubicTo(6.23f * sx, 6.91f * sy, 8.88f * sx, 4.75f * sy, 12f * sx, 4.75f * sy)
                close()
            },
            color = Color(0xFFEA4335)
        )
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
                                background = Color(0x33000000)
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
        style = TextStyle(color = color, fontSize = fontSizeSp.sp, lineHeight = (fontSizeSp + 5.5f).sp),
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
    Column(modifier = Modifier.widthIn(min = 210.dp, max = 280.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = poll.question,
            color = c.textPrimary,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.Bold
        )
        poll.options.forEachIndexed { idx, option ->
            val voters = reactions["opt_$idx"].orEmpty()
            val voted = currentUserId in voters
            val pct = if (totalVotes > 0) (voters.size * 100f / totalVotes).toInt() else 0
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(c.quoteBg)
                    .border(
                        width = 1.dp,
                        color = if (voted) c.accent else c.border,
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable { onVote(idx) }
            ) {
                if (pct > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(pct / 100f)
                            .matchParentSize()
                            .background(Color(0x4200A884))
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = option,
                        color = c.textPrimary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "${voters.size} ($pct%)",
                        color = c.textSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
        }
    }
}

@Composable
fun VoicePlayerBubble(url: String) {
    val c = LocalXenonColors.current
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var durationLabel by remember { mutableStateOf("Voice") }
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
                progress = mp.currentPosition.toFloat() / mp.duration
                val secs = mp.currentPosition / 1000
                durationLabel = String.format(Locale.US, "%d:%02d", secs / 60, secs % 60)
            }
            delay(150)
        }
    }

    Row(
        modifier = Modifier
            .width(235.dp)
            .padding(top = 4.dp),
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
                                runCatching { it.playbackParams = it.playbackParams.setSpeed(speed) }
                                it.start()
                                isPlaying = true
                            }
                            setOnCompletionListener {
                                isPlaying = false
                                progress = 0f
                                durationLabel = "Voice"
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
            LinearProgressIndicator(
                progress = { progress },
                color = c.accent,
                trackColor = c.quoteBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.height(3.dp))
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
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(c.bgHeader)
                .border(1.dp, c.accent, RoundedCornerShape(999.dp))
                .padding(horizontal = 18.dp, vertical = 9.dp)
        ) {
            Text(text = message.orEmpty(), color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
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
