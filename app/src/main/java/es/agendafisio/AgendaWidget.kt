package es.agendafisio

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import java.time.LocalDate
import java.time.LocalTime

/** Widget: las citas del día (a partir de las 18:00, las de mañana) ordenadas por hora. */
class AgendaWidget : AppWidgetProvider() {

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        ids.forEach { pintar(ctx, mgr, it) }
        mgr.notifyAppWidgetViewDataChanged(ids, R.id.lista)
    }

    companion object {
        fun diaMostrado(): LocalDate =
            if (LocalTime.now().hour >= 18) LocalDate.now().plusDays(1) else LocalDate.now()

        fun pintar(ctx: Context, mgr: AppWidgetManager, id: Int) {
            val dia = diaMostrado()
            val citas = Agenda.delDia(ctx, dia)
            val v = RemoteViews(ctx.packageName, R.layout.widget_agenda)

            v.setTextViewText(R.id.titulo, nombreDia(dia) + " · " + FORMATO_DIA.format(dia))
            v.setTextViewText(
                R.id.resumen,
                when {
                    citas.isEmpty() -> "Sin citas"
                    dia != LocalDate.now() && citas.any { !it.recordado } ->
                        "${citas.size} citas · ${citas.count { !it.recordado }} por recordar"
                    citas.size == 1 -> "1 cita"
                    else -> "${citas.size} citas"
                },
            )

            val abrir = PendingIntent.getActivity(
                ctx, 100,
                Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_FECHA, dia.toString()),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.cabecera, abrir)

            val nueva = PendingIntent.getActivity(
                ctx, 101,
                Intent(ctx, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_FECHA, dia.toString())
                    .putExtra(MainActivity.EXTRA_NUEVA, true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            v.setOnClickPendingIntent(R.id.boton_nueva, nueva)

            val servicio = Intent(ctx, WidgetListService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                data = Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            v.setRemoteAdapter(R.id.lista, servicio)
            v.setEmptyView(R.id.lista, R.id.vacio)
            // Pulsar una cita abre la app en ese día
            v.setPendingIntentTemplate(
                R.id.lista,
                PendingIntent.getActivity(
                    ctx, 102, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
                ),
            )
            mgr.updateAppWidget(id, v)
        }
    }
}

class WidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Fabrica(applicationContext)

    private class Fabrica(val ctx: Context) : RemoteViewsFactory {
        private var citas: List<Cita> = emptyList()
        override fun onCreate() {}
        override fun onDataSetChanged() { citas = Agenda.delDia(ctx, AgendaWidget.diaMostrado()) }
        override fun onDestroy() {}
        override fun getCount() = citas.size
        override fun getViewAt(position: Int): RemoteViews {
            val c = citas.getOrNull(position) ?: return RemoteViews(ctx.packageName, R.layout.widget_fila)
            val v = RemoteViews(ctx.packageName, R.layout.widget_fila)
            v.setTextViewText(R.id.fila_hora, c.rango)
            v.setTextViewText(R.id.fila_nombre, c.nombre)
            v.setTextViewText(
                R.id.fila_estado,
                if (c.fecha == LocalDate.now()) "" else if (c.recordado) "✓ Recordado" else "Por recordar",
            )
            v.setOnClickFillInIntent(R.id.fila, Intent().putExtra(MainActivity.EXTRA_FECHA, c.fecha.toString()))
            return v
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = citas.getOrNull(position)?.id ?: position.toLong()
        override fun hasStableIds() = true
    }
}
