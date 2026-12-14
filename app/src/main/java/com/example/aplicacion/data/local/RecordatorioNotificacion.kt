package com.example.aplicacion.data.local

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
import androidx.core.content.ContextCompat
import com.example.aplicacion.MainActivity
import com.example.aplicacion.R

/** Canal y notificación local del recordatorio diario. */
object RecordatorioNotificacion {

    const val CANAL = "recordatorio_diario"
    const val ID = 2301

    fun crearCanal(context: Context) {
        val gestor = context.getSystemService(NotificationManager::class.java) ?: return
        val canal = NotificationChannel(
            CANAL,
            context.getString(R.string.recordatorio_canal_nombre),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.recordatorio_canal_descripcion)
        }
        gestor.createNotificationChannel(canal)
    }

    /** Comprueba permiso y ajustes del sistema, incluido un canal bloqueado. */
    fun puedeMostrar(context: Context): Boolean {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
        val gestor = context.getSystemService(NotificationManager::class.java) ?: return false
        val canal = gestor.getNotificationChannel(CANAL) ?: return true
        return canal.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun mostrar(context: Context) {
        if (!puedeMostrar(context)) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        crearCanal(context)
        val abrirApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendiente = PendingIntent.getActivity(
            context,
            0,
            abrirApp,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val texto = context.getString(R.string.recordatorio_texto)
        val notificacion = NotificationCompat.Builder(context, CANAL)
            .setSmallIcon(R.drawable.ic_recordatorio)
            .setContentTitle(context.getString(R.string.recordatorio_titulo))
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(pendiente)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(ID, notificacion)
    }

    fun cancelar(context: Context) {
        NotificationManagerCompat.from(context).cancel(ID)
    }
}
