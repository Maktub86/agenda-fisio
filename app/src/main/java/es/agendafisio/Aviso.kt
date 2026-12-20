package es.agendafisio

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Aviso diario al fisioterapeuta: "mañana tienes N citas, manda los recordatorios". */
object Aviso {
    private const val CANAL = "recordatorios"

    fun programar(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val min = Ajustes.horaAviso(ctx)
        var cuando = LocalDate.now().atTime(min / 60, min % 60)
        if (!cuando.isAfter(LocalDateTime.now())) cuando = cuando.plusDays(1)
        val ms = cuando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pendiente(ctx))
    }

    private fun pendiente(ctx: Context) = PendingIntent.getBroadcast(
        ctx, 1, Intent(ctx, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun crearCanal(ctx: Context) {
        val canal = NotificationChannel(CANAL, "Recordatorios de mañana", NotificationManager.IMPORTANCE_DEFAULT)
        canal.description = "Aviso para mandar los WhatsApp a los pacientes del día siguiente"
        ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(canal)
    }

    fun avisarSiHaceFalta(ctx: Context) {
        val manana = LocalDate.now().plusDays(1)
        val citas = Agenda.delDia(ctx, manana)
        val pendientes = citas.count { !it.recordado }
        if (pendientes == 0) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        crearCanal(ctx)
        val abrir = PendingIntent.getActivity(
            ctx, 2,
            Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_FECHA, manana.toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val titulo = if (pendientes == 1) "1 recordatorio por enviar" else "$pendientes recordatorios por enviar"
        val texto = "Mañana: " + citas.filter { !it.recordado }.joinToString(", ") { it.hora + " " + it.nombre }
        val n = NotificationCompat.Builder(ctx, CANAL)
            .setSmallIcon(R.drawable.ic_notificacion)
            .setContentTitle(titulo)
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(10, n) } catch (e: SecurityException) { }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Aviso.avisarSiHaceFalta(ctx)
        Aviso.programar(ctx)
        Agenda.refrescarWidget(ctx)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Aviso.programar(ctx)
        Agenda.refrescarWidget(ctx)
    }
}
