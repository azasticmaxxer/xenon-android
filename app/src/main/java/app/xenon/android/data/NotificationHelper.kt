package app.xenon.android.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import app.xenon.android.MainActivity
import app.xenon.android.R

object NotificationHelper {
    const val CHANNEL_MESSAGES = "xenon_messages"
    const val CHANNEL_SILENT = "xenon_messages_silent"
    const val EXTRA_OPEN_CHAT_ID = "open_chat_id"
    const val KEY_TEXT_REPLY = "key_text_reply"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_MESSAGES,
                "Xenon Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming direct messages and Global Chat alerts"
                enableVibration(true)
            }
            val silent = NotificationChannel(
                CHANNEL_SILENT,
                "Xenon Messages (Silent)",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Messages from chats with sound turned off"
                setSound(null, null)
                enableVibration(false)
            }
            manager.createNotificationChannel(channel)
            manager.createNotificationChannel(silent)
        }
    }

    fun showIncomingMessage(
        context: Context,
        chatId: String,
        title: String,
        body: String,
        playSound: Boolean = true,
        vibrate: Boolean = true
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        ensureChannel(context)
        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(context, chatId.hashCode(), tapIntent, piFlags)

        val remoteInput = RemoteInput.Builder(KEY_TEXT_REPLY)
            .setLabel("Reply")
            .build()
        val replyIntent = Intent(context, NotificationReplyReceiver::class.java).apply {
            putExtra(EXTRA_OPEN_CHAT_ID, chatId)
        }
        val replyFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            chatId.hashCode() + 101,
            replyIntent,
            replyFlags
        )
        val replyAction = NotificationCompat.Action.Builder(
            android.R.drawable.ic_menu_send,
            "Reply",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(true)
            .build()

        val channelId = if (playSound) CHANNEL_MESSAGES else CHANNEL_SILENT
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(if (playSound) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .addAction(replyAction)
        if (!playSound) builder.setSilent(true)
        if (!vibrate) builder.setVibrate(longArrayOf(0L))

        runCatching {
            NotificationManagerCompat.from(context).notify(chatId.hashCode(), builder.build())
        }
    }
}
