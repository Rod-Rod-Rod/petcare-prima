package com.example.petcare

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

/** Programa una notificación por cada cita o recordatorio pendiente de la cuenta abierta. */
object Avisos {
    private const val CANAL = "recordatorios"

    fun programar(c: Context, e: Evento) {
        val alarmas = c.getSystemService(AlarmManager::class.java)
        val hora = e.horaDeAviso(Ajustes.anticipacion(c))
        if (!Ajustes.avisos(c) || e.hecho || hora <= LocalDateTime.now()) return cancelar(c, e.id)
        alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, hora.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), intento(c, e.id))
    }

    fun cancelar(c: Context, id: Long) = c.getSystemService(AlarmManager::class.java).cancel(intento(c, id))

    fun programarTodos(c: Context, usuario: Long) = Datos.de(c).pendientes(usuario).forEach { programar(c, it) }

    fun cancelarTodos(c: Context, usuario: Long) = Datos.de(c).pendientes(usuario).forEach { cancelar(c, it.id) }

    private fun intento(c: Context, id: Long) = PendingIntent.getBroadcast(
        c, id.toInt(), Intent(c, AvisoReceptor::class.java).putExtra("id", id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun mostrar(c: Context, e: Evento) {
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val avisos = c.getSystemService(NotificationManager::class.java)
        avisos.createNotificationChannel(NotificationChannel(CANAL, "Citas y recordatorios", NotificationManager.IMPORTANCE_DEFAULT))
        val abrir = PendingIntent.getActivity(c, 0, Intent(c, LoginAct::class.java), PendingIntent.FLAG_IMMUTABLE)
        avisos.notify(
            e.id.toInt(),
            Notification.Builder(c, CANAL).setSmallIcon(R.drawable.ic_huella).setContentTitle("${e.mascota}: ${e.titulo}")
                .setContentText(Fechas.texto(e.fecha)).setContentIntent(abrir).setAutoCancel(true).build()
        )
    }
}

class AvisoReceptor : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val usuario = Sesion.usuario(c)
        if (usuario == 0L) return
        // Las alarmas se pierden al reiniciar el teléfono o actualizar la app
        if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) return Avisos.programarTodos(c, usuario)
        Datos.de(c).evento(usuario, i.getLongExtra("id", 0))?.takeIf { !it.hecho }?.let { Avisos.mostrar(c, it) }
    }
}
