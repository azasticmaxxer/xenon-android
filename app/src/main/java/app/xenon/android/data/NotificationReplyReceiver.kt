package app.xenon.android.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class NotificationReplyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val chatId = intent.getStringExtra(NotificationHelper.EXTRA_OPEN_CHAT_ID) ?: return
        val replyBundle = RemoteInput.getResultsFromIntent(intent) ?: return
        val replyText = replyBundle.getCharSequence(NotificationHelper.KEY_TEXT_REPLY)?.toString()?.trim()
        if (replyText.isNullOrBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val store = PrefsStore(context.applicationContext)
                val client = SupabaseClient()
                var session = store.loadSession() ?: return@launch
                if (System.currentTimeMillis() / 1000L >= session.expiresAtEpochSec - 60) {
                    val refreshed = client.refreshSession(session.refreshToken).getOrNull()
                    if (refreshed != null) {
                        session = refreshed
                        store.saveSession(refreshed)
                    }
                }
                val receiverId = if (chatId == "global") null else chatId
                client.insertMessage(
                    token = session.accessToken,
                    senderId = session.userId,
                    receiverId = receiverId,
                    content = replyText,
                    replyToId = null,
                    mediaUrl = null,
                    mediaType = null
                )
                runCatching {
                    NotificationManagerCompat.from(context).cancel(chatId.hashCode())
                }
            } catch (_: Exception) {
            } finally {
                pendingResult.finish()
            }
        }
    }
}
