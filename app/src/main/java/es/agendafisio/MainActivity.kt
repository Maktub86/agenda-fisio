package es.agendafisio

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_FECHA = "fecha"
        const val EXTRA_NUEVA = "nueva"
    }

    private var fechaPedida by mutableStateOf<LocalDate?>(null)
    private var nuevaPedida by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Aviso.crearCanal(this)
        Aviso.programar(this)
        leer(intent)
        setContent {
            Tema {
                Pantalla(
                    fechaPedida = fechaPedida,
                    nuevaPedida = nuevaPedida,
                    alUsarPeticion = { fechaPedida = null; nuevaPedida = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        leer(intent)
    }

    private fun leer(i: Intent?) {
        i?.getStringExtra(EXTRA_FECHA)?.let { s -> runCatching { LocalDate.parse(s) }.getOrNull()?.let { fechaPedida = it } }
        if (i?.getBooleanExtra(EXTRA_NUEVA, false) == true) nuevaPedida = true
    }

    override fun onResume() {
        super.onResume()
        Agenda.refrescarWidget(this)
    }
}

private val Verde = Color(0xFF00695C)

@Composable
fun Tema(content: @Composable () -> Unit) {
    val colores = if (isSystemInDarkTheme())
        darkColorScheme(primary = Color(0xFF80CBC4), onPrimary = Color(0xFF00332C), secondary = Color(0xFFFFAB91), primaryContainer = Color(0xFF004D40), onPrimaryContainer = Color(0xFFB2DFDB))
    else
        lightColorScheme(primary = Verde, onPrimary = Color.White, secondary = Color(0xFFE64A19), primaryContainer = Color(0xFFB2DFDB), onPrimaryContainer = Color(0xFF00201C))
    MaterialTheme(colorScheme = colores, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pantalla(fechaPedida: LocalDate?, nuevaPedida: Boolean, alUsarPeticion: () -> Unit) {
    val ctx = LocalContext.current
    var citas by remember { mutableStateOf(Agenda.todas(ctx)) }
    var dia by remember { mutableStateOf(LocalDate.now()) }
    var mes by remember { mutableStateOf(YearMonth.now()) }
    var editando by remember { mutableStateOf<Cita?>(null) }
    var creando by remember { mutableStateOf(false) }
    var ajustes by remember { mutableStateOf(false) }
    var pestana by remember { mutableStateOf(0) } // 0 = Agenda, 1 = Galería
    val galeria = remember { EstadoGaleria(ctx) }
    val recargar = { citas = Agenda.todas(ctx) }

    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    LaunchedEffect(fechaPedida, nuevaPedida) {
        if (fechaPedida != null) { dia = fechaPedida; mes = YearMonth.from(fechaPedida) }
        if (nuevaPedida) creando = true
        if (fechaPedida != null || nuevaPedida) { pestana = 0; alUsarPeticion(); recargar() }
    }

    val delDia = citas.filter { it.fecha == dia }
    val porDia = citas.groupingBy { it.fecha }.eachCount()
    val manana = LocalDate.now().plusDays(1)
    val pendientesManana = citas.count { it.fecha == manana && !it.recordado }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (pestana == 0) "Agenda Fisio" else "Galería de ejercicios", fontWeight = FontWeight.SemiBold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                actions = {
                    if (pestana == 0) {
                        TextButton(onClick = { dia = LocalDate.now(); mes = YearMonth.now() }) { Text("Hoy") }
                        IconButton(onClick = { ajustes = true }) { Icon(Icons.Filled.Settings, "Ajustes") }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = pestana == 0,
                    onClick = { pestana = 0 },
                    icon = { Icon(Icons.Filled.DateRange, null) },
                    label = { Text("Agenda") },
                )
                NavigationBarItem(
                    selected = pestana == 1,
                    onClick = { pestana = 1 },
                    icon = { Icon(painterResource(R.drawable.ic_galeria), null) },
                    label = { Text("Galería") },
                )
            }
        },
        floatingActionButton = {
            if (pestana == 0) {
                ExtendedFloatingActionButton(
                    onClick = { creando = true },
                    icon = { Icon(Icons.Filled.Add, null) },
                    text = { Text("Nueva cita") },
                )
            }
        },
    ) { pad ->
        if (pestana == 1) PantallaGaleria(galeria, Modifier.padding(pad)) else LazyColumn(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (pendientesManana > 0 && dia != manana) {
                item {
                    Card(
                        onClick = { dia = manana; mes = YearMonth.from(manana) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f)),
                    ) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Notifications, null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Mañana: $pendientesManana " + (if (pendientesManana == 1) "recordatorio" else "recordatorios") + " por enviar",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            item {
                Calendario(
                    mes = mes, seleccionado = dia, porDia = porDia,
                    alCambiarMes = { mes = it },
                    alElegir = { dia = it },
                )
            }
            item {
                Column(Modifier.padding(top = 6.dp)) {
                    Text(nombreDia(dia), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        fechaLarga(dia).replaceFirstChar { it.titlecase(ES) } + " · " +
                            when (delDia.size) { 0 -> "sin citas"; 1 -> "1 cita"; else -> "${delDia.size} citas" },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (delDia.isEmpty()) {
                item {
                    OutlinedButton(onClick = { creando = true }, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Añadir la primera cita de este día")
                    }
                }
            }
            items(delDia, key = { it.id }) { c ->
                FilaCita(
                    cita = c,
                    alEditar = { editando = c },
                    alRecordar = {
                        if (WhatsApp.abrir(ctx, c)) { Agenda.guardar(ctx, c.copy(recordado = true)); recargar() }
                    },
                    alMarcar = { Agenda.guardar(ctx, c.copy(recordado = it)); recargar() },
                )
            }
        }
    }

    if (creando || editando != null) {
        DialogoCita(
            fecha = editando?.fecha ?: dia,
            cita = editando,
            alCerrar = { creando = false; editando = null },
            alGuardar = { Agenda.guardar(ctx, it); creando = false; editando = null; recargar() },
            alBorrar = { Agenda.borrar(ctx, it.id); editando = null; recargar() },
        )
    }
    if (ajustes) DialogoAjustes(alCerrar = { ajustes = false; Aviso.programar(ctx) })
}

@Composable
fun Calendario(
    mes: YearMonth,
    seleccionado: LocalDate,
    porDia: Map<LocalDate, Int>,
    alCambiarMes: (YearMonth) -> Unit,
    alElegir: (LocalDate) -> Unit,
) {
    val hoy = LocalDate.now()
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { alCambiarMes(mes.minusMonths(1)) }) { Icon(Icons.Filled.KeyboardArrowLeft, "Mes anterior") }
                Text(
                    mes.month.getDisplayName(TextStyle.FULL_STANDALONE, ES).replaceFirstChar { it.titlecase(ES) } + " " + mes.year,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { alCambiarMes(mes.plusMonths(1)) }) { Icon(Icons.Filled.KeyboardArrowRight, "Mes siguiente") }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("L", "M", "X", "J", "V", "S", "D").forEach {
                    Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(4.dp))
            val primero = mes.atDay(1)
            val hueco = primero.dayOfWeek.value - 1 // lunes = 0
            val semanas = (hueco + mes.lengthOfMonth() + 6) / 7
            for (s in 0 until semanas) {
                Row(Modifier.fillMaxWidth()) {
                    for (d in 0 until 7) {
                        val n = s * 7 + d - hueco + 1
                        Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                            if (n in 1..mes.lengthOfMonth()) {
                                val fecha = mes.atDay(n)
                                val sel = fecha == seleccionado
                                val cuantas = porDia[fecha] ?: 0
                                val fondo = if (sel) MaterialTheme.colorScheme.primary else Color.Transparent
                                Column(
                                    Modifier.fillMaxSize().background(fondo, CircleShape)
                                        .then(if (fecha == hoy && !sel) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                                        .clickable { alElegir(fecha) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        "$n",
                                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = if (cuantas > 0 || fecha == hoy) FontWeight.Bold else FontWeight.Normal,
                                        fontSize = 15.sp,
                                    )
                                    if (cuantas > 0) {
                                        Text(
                                            if (cuantas > 9) "9+" else "$cuantas",
                                            fontSize = 10.sp, lineHeight = 11.sp,
                                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.secondary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilaCita(cita: Cita, alEditar: () -> Unit, alRecordar: () -> Unit, alMarcar: (Boolean) -> Unit) {
    val pasada = cita.fecha.isBefore(LocalDate.now())
    Card(onClick = alEditar, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(10.dp)) {
                Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        cita.hora,
                        color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    )
                    Text(
                        "hasta " + cita.horaFin,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f), fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(cita.nombre, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                val detalle = listOf(cita.telefono, cita.nota).filter { it.isNotBlank() }.joinToString(" · ")
                if (detalle.isNotEmpty()) Text(detalle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (!pasada) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = cita.recordado, onCheckedChange = alMarcar, modifier = Modifier.size(36.dp))
                        Text(if (cita.recordado) "Recordado" else "Sin recordar", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (!pasada && cita.telefono.isNotBlank()) {
                FilledTonalButton(onClick = alRecordar, contentPadding = PaddingValues(horizontal = 12.dp)) {
                    Icon(if (cita.recordado) Icons.Filled.Check else Icons.Filled.Send, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoCita(fecha: LocalDate, cita: Cita?, alCerrar: () -> Unit, alGuardar: (Cita) -> Unit, alBorrar: (Cita) -> Unit) {
    val inicio = cita?.minutos ?: (10 * 60)
    val ctx = LocalContext.current
    var minutos by remember { mutableStateOf(inicio) }
    var duracion by remember { mutableStateOf(cita?.duracion ?: Ajustes.ultimaDuracion(ctx)) }
    var nombre by remember { mutableStateOf(cita?.nombre ?: "") }
    var telefono by remember { mutableStateOf(cita?.telefono ?: "") }
    var nota by remember { mutableStateOf(cita?.nota ?: "") }
    var eligiendoHora by remember { mutableStateOf(cita == null) }
    var confirmarBorrar by remember { mutableStateOf(false) }

    if (eligiendoHora) {
        val estado = rememberTimePickerState(initialHour = minutos / 60, initialMinute = minutos % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { eligiendoHora = false },
            title = { Text("Hora de la cita") },
            text = { TimePicker(state = estado) },
            confirmButton = { TextButton(onClick = { minutos = estado.hour * 60 + estado.minute; eligiendoHora = false }) { Text("Aceptar") } },
            dismissButton = { TextButton(onClick = { eligiendoHora = false }) { Text("Cancelar") } },
        )
        return
    }
    if (confirmarBorrar && cita != null) {
        AlertDialog(
            onDismissRequest = { confirmarBorrar = false },
            title = { Text("¿Borrar la cita?") },
            text = { Text("${cita.rango} · ${cita.nombre}. No se puede deshacer.") },
            confirmButton = { TextButton(onClick = { alBorrar(cita) }) { Text("Borrar") } },
            dismissButton = { TextButton(onClick = { confirmarBorrar = false }) { Text("Cancelar") } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(if (cita == null) "Nueva cita" else "Editar cita") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(nombreDia(fecha) + " · " + fechaLarga(fecha), color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { eligiendoHora = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Hora: " + rangoTexto(minutos, duracion), fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Duración", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FilterChip(selected = duracion == 30, onClick = { duracion = 30 }, label = { Text("30 min") })
                    FilterChip(selected = duracion == 60, onClick = { duracion = 60 }, label = { Text("1 hora") })
                }
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Paciente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    telefono, { telefono = it }, label = { Text("Móvil (WhatsApp)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(nota, { nota = it }, label = { Text("Nota (opcional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (cita != null) {
                    TextButton(onClick = { confirmarBorrar = true }) { Text("Borrar cita", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank(),
                onClick = {
                    Ajustes.setUltimaDuracion(ctx, duracion)
                    alGuardar(
                        Cita(
                            id = cita?.id ?: Agenda.nuevoId(), fecha = fecha, minutos = minutos,
                            nombre = nombre.trim(), telefono = telefono.trim(), nota = nota.trim(),
                            recordado = (cita?.recordado ?: false) && cita?.minutos == minutos,
                            duracion = duracion,
                        ),
                    )
                },
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialogoAjustes(alCerrar: () -> Unit) {
    val ctx = LocalContext.current
    var aviso by remember { mutableStateOf(Ajustes.horaAviso(ctx)) }
    var consulta by remember { mutableStateOf(Ajustes.consulta(ctx)) }
    var mensaje by remember { mutableStateOf(Ajustes.mensaje(ctx)) }
    var eligiendo by remember { mutableStateOf(false) }

    if (eligiendo) {
        val estado = rememberTimePickerState(initialHour = aviso / 60, initialMinute = aviso % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { eligiendo = false },
            title = { Text("Hora del aviso") },
            text = { TimePicker(state = estado) },
            confirmButton = { TextButton(onClick = { aviso = estado.hour * 60 + estado.minute; eligiendo = false }) { Text("Aceptar") } },
            dismissButton = { TextButton(onClick = { eligiendo = false }) { Text("Cancelar") } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text("Ajustes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cada día a esta hora te aviso si mañana hay recordatorios por enviar.", fontSize = 14.sp)
                OutlinedButton(onClick = { eligiendo = true }, modifier = Modifier.fillMaxWidth()) { Text("Aviso a las " + horaTexto(aviso)) }
                OutlinedTextField(consulta, { consulta = it }, label = { Text("Nombre de la consulta") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(mensaje, { mensaje = it }, label = { Text("Mensaje de WhatsApp") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Text("Se cambian solos: {nombre} {cuando} {hora} {consulta}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { mensaje = Ajustes.MENSAJE_POR_DEFECTO }) { Text("Restaurar mensaje") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                Ajustes.setHoraAviso(ctx, aviso); Ajustes.setConsulta(ctx, consulta.trim()); Ajustes.setMensaje(ctx, mensaje.trim())
                alCerrar()
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cancelar") } },
    )
}
