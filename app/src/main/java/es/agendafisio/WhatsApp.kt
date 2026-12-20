package es.agendafisio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import java.net.URLEncoder
import java.time.LocalDate

object WhatsApp {

    /** Deja solo cifras y añade el prefijo de España (34) a un móvil de 9 cifras. */
    fun numero(telefono: String): String {
        var n = telefono.filter { it.isDigit() }
        if (n.startsWith("00")) n = n.drop(2)
        if (n.length == 9) n = "34$n"
        return n
    }

    fun texto(ctx: Context, cita: Cita): String {
        val hoy = LocalDate.now()
        val cuando = when (cita.fecha) {
            hoy -> "hoy"
            hoy.plusDays(1) -> "mañana, " + fechaLarga(cita.fecha) + ","
            else -> "el " + fechaLarga(cita.fecha)
        }
        val nombre = cita.nombre.trim().split(" ").firstOrNull().orEmpty()
        return Ajustes.mensaje(ctx)
            .replace("{nombre}", nombre)
            .replace("{cuando}", cuando)
            .replace("{hora}", cita.hora)
            .replace("{consulta}", Ajustes.consulta(ctx))
            .trim()
    }

    /** Abre WhatsApp con el chat del paciente y el mensaje ya escrito. Solo falta pulsar enviar. */
    fun abrir(ctx: Context, cita: Cita): Boolean {
        val num = numero(cita.telefono)
        if (num.length < 9) {
            Toast.makeText(ctx, "Esta cita no tiene un móvil válido", Toast.LENGTH_LONG).show()
            return false
        }
        val url = "https://wa.me/$num?text=" + URLEncoder.encode(texto(ctx, cita), "UTF-8").replace("+", "%20")
        return try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: Exception) {
            Toast.makeText(ctx, "No se ha podido abrir WhatsApp", Toast.LENGTH_LONG).show()
            false
        }
    }
}
