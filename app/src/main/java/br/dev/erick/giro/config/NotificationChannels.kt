package br.dev.erick.giro.config

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context

object NotificationChannels {
    const val RECORDING = "recording"

    fun create(context: Context) {
        val channel = NotificationChannel(RECORDING, "Gravação", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Mostra o rolê ou a arrancada enquanto o Giro grava"
            setShowBadge(false)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
}
