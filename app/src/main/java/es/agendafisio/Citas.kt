package es.agendafisio

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

val ES: Locale = Locale("es", "ES")

data class Cita(
    val id: Long,
    val fecha: LocalDate,
    val minutos: Int,          // minutos desde medianoche: 17:30 -> 1050
    val nombre: String,
    val telefono: String,
    val nota: String = "",
    val recordado: Boolean = false,
    val duracion: Int = 60,    // minutos que dura la cita (30 o 60)
) {
    val hora: String get() = horaTexto(minutos)
    val horaFin: String get() = horaTexto((minutos + duracion) % (24 * 60))
    val rango: String get() = rangoTexto(minutos, duracion)

    fun toJson(): JSONObject = JSONObject()
        .put("id", id).put("fecha", fecha.toString()).put("min", minutos)
        .put("nombre", nombre).put("tel", telefono).put("nota", nota).put("rec", recordado)
        .put("dur", duracion)

    companion object {
        fun fromJson(o: JSONObject) = Cita(
            id = o.getLong("id"),
            fecha = LocalDate.parse(o.getString("fecha")),
            minutos = o.getInt("min"),
            nombre = o.optString("nombre"),
            telefono = o.optString("tel"),
            nota = o.optString("nota"),
            recordado = o.optBoolean("rec"),
            duracion = o.optInt("dur", 60), // las citas antiguas no tenían duración: 1 hora
        )
    }
}

fun horaTexto(min: Int) = "%d:%02d".format(min / 60, min % 60)

/** "17:30–18:00" */
fun rangoTexto(inicio: Int, duracion: Int) =
    horaTexto(inicio) + "–" + horaTexto((inicio + duracion) % (24 * 60))

fun nombreDia(fecha: LocalDate): String {
    val hoy = LocalDate.now()
    return when (fecha) {
        hoy -> "Hoy"
        hoy.plusDays(1) -> "Mañana"
        hoy.minusDays(1) -> "Ayer"
        else -> fechaLarga(fecha).replaceFirstChar { it.titlecase(ES) }
    }
}

/** "lunes 21 de diciembre" */
fun fechaLarga(fecha: LocalDate): String =
    fecha.dayOfWeek.getDisplayName(TextStyle.FULL, ES) + " " + fecha.dayOfMonth + " de " +
        fecha.month.getDisplayName(TextStyle.FULL_STANDALONE, ES)

/** Todas las citas, guardadas en el propio móvil. Siempre ordenadas por día y hora. */
object Agenda {
    private const val PREFS = "agenda"
    private const val KEY = "citas"

    fun todas(ctx: Context): List<Cita> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (e: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            try { Cita.fromJson(arr.getJSONObject(i)) } catch (e: Exception) { null }
        }.sortedWith(compareBy({ it.fecha }, { it.minutos }, { it.nombre }))
    }

    fun delDia(ctx: Context, fecha: LocalDate) = todas(ctx).filter { it.fecha == fecha }

    fun guardar(ctx: Context, cita: Cita) {
        val resto = todas(ctx).filter { it.id != cita.id }
        escribir(ctx, resto + cita)
    }

    fun borrar(ctx: Context, id: Long) = escribir(ctx, todas(ctx).filter { it.id != id })

    fun nuevoId(): Long = System.currentTimeMillis()

    private fun escribir(ctx: Context, lista: List<Cita>) {
        val arr = JSONArray()
        lista.sortedWith(compareBy({ it.fecha }, { it.minutos })).forEach { arr.put(it.toJson()) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
        refrescarWidget(ctx)
    }

    fun refrescarWidget(ctx: Context) {
        val mgr = AppWidgetManager.getInstance(ctx)
        val ids = mgr.getAppWidgetIds(ComponentName(ctx, AgendaWidget::class.java))
        if (ids.isNotEmpty()) {
            ctx.sendBroadcast(Intent(ctx, AgendaWidget::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            })
        }
    }
}

/** Ajustes: hora del aviso diario, nombre de la consulta y texto del mensaje. */
object Ajustes {
    private const val PREFS = "ajustes"
    const val MENSAJE_POR_DEFECTO =
        "Hola {nombre}, le recordamos que tiene cita de fisioterapia {cuando} a las {hora}. " +
            "Si no puede venir, por favor avísenos. ¡Gracias! {consulta}"

    fun horaAviso(ctx: Context) = prefs(ctx).getInt("horaAviso", 19 * 60)
    fun setHoraAviso(ctx: Context, min: Int) = prefs(ctx).edit().putInt("horaAviso", min).apply()
    fun consulta(ctx: Context) = prefs(ctx).getString("consulta", "") ?: ""
    fun setConsulta(ctx: Context, v: String) = prefs(ctx).edit().putString("consulta", v).apply()
    fun mensaje(ctx: Context) = prefs(ctx).getString("mensaje", MENSAJE_POR_DEFECTO) ?: MENSAJE_POR_DEFECTO
    fun setMensaje(ctx: Context, v: String) = prefs(ctx).edit().putString("mensaje", v).apply()
    /** La última duración elegida (30 o 60), para proponerla en la siguiente cita. */
    fun ultimaDuracion(ctx: Context) = prefs(ctx).getInt("ultimaDuracion", 60)
    fun setUltimaDuracion(ctx: Context, v: Int) = prefs(ctx).edit().putInt("ultimaDuracion", v).apply()

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

val FORMATO_DIA: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d", ES)
