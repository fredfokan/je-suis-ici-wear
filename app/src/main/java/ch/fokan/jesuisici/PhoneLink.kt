package ch.fokan.jesuisici

import android.content.Context
import com.google.android.gms.wearable.MessageClient
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/** Envoi de la position à l'appli « Je suis ici » du téléphone (Wearable Data Layer). */
object PhoneLink {
    private const val PATH_SPOT = "/jesuisici/spot"
    private const val PATH_ACK = "/jesuisici/ack"

    enum class Result { Sent, NoNotif, NoPhone, NoAnswer, Error }

    suspend fun send(ctx: Context, spot: Spot): Result = runCatching {
        val nodes = Wearable.getNodeClient(ctx).connectedNodes.await()
        if (nodes.isEmpty()) return Result.NoPhone
        val ack = CompletableDeferred<String>()
        val listener = MessageClient.OnMessageReceivedListener { ev ->
            if (ev.path == PATH_ACK) ack.complete(String(ev.data))
        }
        val client = Wearable.getMessageClient(ctx)
        client.addListener(listener).await()
        try {
            val payload = "${spot.lat};${spot.lon};${spot.accuracy ?: ""};${spot.time}".toByteArray()
            nodes.forEach { client.sendMessage(it.id, PATH_SPOT, payload).await() }
            when (withTimeoutOrNull(10_000) { ack.await() }) {
                "ok" -> Result.Sent
                "nonotif" -> Result.NoNotif
                else -> Result.NoAnswer
            }
        } finally {
            client.removeListener(listener)
        }
    }.getOrElse { Result.Error }
}
