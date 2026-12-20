package es.agendafisio

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.text.Normalizer

/** Un ejercicio de la galería: una imagen de la carpeta elegida. */
data class Ejercicio(
    val docId: String,
    val uri: Uri,
    val archivo: String,   // nombre del archivo, sin la extensión
    val nombre: String,    // el que se muestra: el que ella le ponga, o el del archivo
    val palabras: String,  // otras palabras para encontrarlo (las pone ella)
    val carpeta: String,   // subcarpeta donde está, vacío si está en la carpeta principal
) {
    val claves: List<String> = palabrasDe("$nombre $palabras $carpeta $archivo")
}

private val MARCAS = Regex("\\p{Mn}+")
private val NO_LETRAS = Regex("[^a-z0-9]+")

/** Minúsculas y sin tildes: "Ábdominal" -> "abdominal". */
fun normalizar(s: String): String =
    MARCAS.replace(Normalizer.normalize(s.lowercase(ES), Normalizer.Form.NFD), "")

fun palabrasDe(s: String): List<String> =
    normalizar(s).split(NO_LETRAS).filter { it.isNotEmpty() }

/** Cuántos cambios hacen falta para convertir a en b (una letra cambiada o dos letras cambiadas de sitio cuentan 1). */
private fun distancia(a: String, b: String): Int {
    val d = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) d[i][0] = i
    for (j in 0..b.length) d[0][j] = j
    for (i in 1..a.length) {
        for (j in 1..b.length) {
            val coste = if (a[i - 1] == b[j - 1]) 0 else 1
            var v = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + coste)
            if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                v = minOf(v, d[i - 2][j - 2] + 1)
            }
            d[i][j] = v
        }
    }
    return d[a.length][b.length]
}

/** ¿La palabra buscada q se parece a la palabra w de un ejercicio? Perdona faltas de ortografía. */
private fun coincide(q: String, w: String): Boolean {
    if (w.startsWith(q)) return true
    if (q.length >= 3 && w.contains(q)) return true
    val margen = when {
        q.length <= 3 -> 0
        q.length <= 6 -> 1
        else -> 2
    }
    if (margen == 0 || q[0] != w[0]) return false
    if (kotlin.math.abs(q.length - w.length) <= margen && distancia(q, w) <= margen) return true
    // Por si todavía se está escribiendo la palabra: se compara con su principio
    if (q.length >= 5 && w.length > q.length && distancia(q, w.substring(0, q.length)) <= margen) return true
    return false
}

object GaleriaDatos {
    private const val PREFS = "galeria"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** La carpeta elegida, o null si no hay ninguna o el móvil ya no deja leerla. */
    fun carpeta(ctx: Context): Uri? {
        val uri = prefs(ctx).getString("carpeta", null)?.let { Uri.parse(it) } ?: return null
        val sigueConPermiso = ctx.contentResolver.persistedUriPermissions.any { it.uri == uri }
        return if (sigueConPermiso) uri else null
    }

    fun guardarCarpeta(ctx: Context, uri: Uri) = prefs(ctx).edit().putString("carpeta", uri.toString()).apply()

    // Lo que ella añade a cada ejercicio (otro nombre, otras palabras), guardado por identificador de archivo.
    private fun extras(ctx: Context): JSONObject =
        try { JSONObject(prefs(ctx).getString("extras", "{}") ?: "{}") } catch (e: Exception) { JSONObject() }

    fun guardarExtra(ctx: Context, docId: String, nombre: String, palabras: String, archivo: String) {
        val todos = extras(ctx)
        val nombreFinal = if (nombre == archivo) "" else nombre
        if (nombreFinal.isBlank() && palabras.isBlank()) {
            todos.remove(docId)
        } else {
            todos.put(docId, JSONObject().put("n", nombreFinal).put("p", palabras))
        }
        prefs(ctx).edit().putString("extras", todos.toString()).apply()
    }

    private fun quitarExtension(nombre: String): String {
        val punto = nombre.lastIndexOf('.')
        if (punto <= 0) return nombre
        val ext = nombre.substring(punto + 1).lowercase()
        return if (ext in setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp")) nombre.substring(0, punto) else nombre
    }

    /** Lee todas las imágenes de la carpeta (y de sus subcarpetas) ordenadas por nombre. */
    fun escanear(ctx: Context, arbol: Uri): List<Ejercicio> {
        val extras = extras(ctx)
        val res = ArrayList<Ejercicio>()

        fun recorrer(docId: String, ruta: String, nivel: Int) {
            if (res.size >= 5000) return
            val hijos = DocumentsContract.buildChildDocumentsUriUsingTree(arbol, docId)
            val columnas = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
            )
            val subcarpetas = ArrayList<Pair<String, String>>()
            try {
                ctx.contentResolver.query(hijos, columnas, null, null, null)?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getString(0) ?: continue
                        val nombre = c.getString(1) ?: continue
                        val mime = c.getString(2) ?: ""
                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (nivel < 3) subcarpetas.add(Pair(id, nombre))
                        } else if (mime.startsWith("image/")) {
                            val archivo = quitarExtension(nombre).replace('_', ' ').trim()
                            val extra = extras.optJSONObject(id)
                            val propio = extra?.optString("n").orEmpty()
                            res.add(
                                Ejercicio(
                                    docId = id,
                                    uri = DocumentsContract.buildDocumentUriUsingTree(arbol, id),
                                    archivo = archivo,
                                    nombre = propio.ifBlank { archivo },
                                    palabras = extra?.optString("p").orEmpty(),
                                    carpeta = ruta,
                                ),
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                // Si una carpeta no se puede leer, se sigue con las demás
            }
            for ((id, nombre) in subcarpetas) {
                recorrer(id, if (ruta.isEmpty()) nombre else "$ruta / $nombre", nivel + 1)
            }
        }

        recorrer(DocumentsContract.getTreeDocumentId(arbol), "", 0)
        return res.sortedBy { normalizar(it.nombre) }
    }

    /** Copia una imagen dentro de la carpeta elegida con el nombre dado. Devuelve el identificador del nuevo archivo o null si falla. */
    fun copiar(ctx: Context, arbol: Uri, origen: Uri, nombre: String): String? {
        return try {
            val resolver = ctx.contentResolver
            val padre = DocumentsContract.buildDocumentUriUsingTree(arbol, DocumentsContract.getTreeDocumentId(arbol))
            val mime = resolver.getType(origen) ?: "image/jpeg"
            val limpio = nombre.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifEmpty { "ejercicio" }
            val destino = DocumentsContract.createDocument(resolver, padre, mime, limpio) ?: return null
            val entrada = resolver.openInputStream(origen)
            val salida = resolver.openOutputStream(destino)
            if (entrada == null || salida == null) {
                entrada?.close(); salida?.close()
                return null
            }
            entrada.use { i -> salida.use { o -> i.copyTo(o) } }
            DocumentsContract.getDocumentId(destino)
        } catch (e: Exception) {
            null
        }
    }

    /** Filtra los ejercicios por lo escrito: sin tildes, sin mayúsculas y perdonando faltas. */
    fun buscar(lista: List<Ejercicio>, consulta: String): List<Ejercicio> {
        val palabras = palabrasDe(consulta)
        if (palabras.isEmpty()) return lista
        val completa = normalizar(consulta).trim()
        return lista
            .filter { e -> palabras.all { q -> e.claves.any { w -> coincide(q, w) } } }
            .sortedBy { if (normalizar(it.nombre).contains(completa)) 0 else 1 }
    }
}

/** Lo que la galería recuerda mientras se cambia entre Agenda y Galería. */
class EstadoGaleria(private val ctx: Context) {
    var carpeta by mutableStateOf(GaleriaDatos.carpeta(ctx))
    var ejercicios by mutableStateOf<List<Ejercicio>>(emptyList())
    var cargando by mutableStateOf(false)
    var busqueda by mutableStateOf("")
    var abierto by mutableStateOf<Ejercicio?>(null)

    suspend fun recargar() {
        val c = carpeta
        if (c == null) {
            ejercicios = emptyList()
            return
        }
        cargando = true
        try {
            ejercicios = withContext(Dispatchers.IO) { GaleriaDatos.escanear(ctx, c) }
        } finally {
            cargando = false
        }
    }
}

@Composable
fun PantallaGaleria(estado: EstadoGaleria, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val alcance = rememberCoroutineScope()
    var pendientes by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val elegirCarpeta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            } catch (e: Exception) {
                // Si el móvil no permite recordar la carpeta, se vuelve a pedir la próxima vez
            }
            GaleriaDatos.guardarCarpeta(ctx, uri)
            estado.ejercicios = emptyList()
            estado.carpeta = uri
        }
    }
    val elegirImagenes = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) pendientes = uris
    }

    // Cada vez que se abre la galería (o se cambia de carpeta) se vuelve a leer la carpeta
    LaunchedEffect(estado.carpeta) { estado.recargar() }

    val carpeta = estado.carpeta
    if (carpeta == null) {
        Column(
            modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("Tu galería de ejercicios", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(
                "Elige la carpeta del móvil donde guardas (o vas a guardar) las imágenes de tus ejercicios. " +
                    "El nombre de cada imagen será el nombre del ejercicio.",
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "Mejor una carpeta propia, por ejemplo \"Ejercicios\". En el selector puedes crearla con \"Crear carpeta\". " +
                    "El móvil no deja elegir directamente Descargas ni la carpeta principal.",
                textAlign = TextAlign.Center, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = { elegirCarpeta.launch(null) }) { Text("Elegir carpeta") }
        }
    } else {
        val lista = remember(estado.ejercicios, estado.busqueda) { GaleriaDatos.buscar(estado.ejercicios, estado.busqueda) }
        Column(modifier.fillMaxSize()) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)) {
                OutlinedTextField(
                    value = estado.busqueda,
                    onValueChange = { estado.busqueda = it },
                    placeholder = { Text("Buscar ejercicio…") },
                    leadingIcon = { Icon(Icons.Filled.Search, null) },
                    trailingIcon = {
                        if (estado.busqueda.isNotEmpty()) {
                            IconButton(onClick = { estado.busqueda = "" }) { Icon(Icons.Filled.Close, "Borrar lo escrito") }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(onClick = { elegirImagenes.launch("image/*") }) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Añadir ejercicios")
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { alcance.launch { estado.recargar() } }) { Icon(Icons.Filled.Refresh, "Actualizar") }
                    TextButton(onClick = { elegirCarpeta.launch(null) }) { Text("Cambiar carpeta") }
                }
            }
            if (lista.isEmpty()) {
                val mensaje = when {
                    estado.cargando && estado.ejercicios.isEmpty() -> "Cargando…"
                    estado.ejercicios.isEmpty() ->
                        "Esta carpeta todavía no tiene imágenes.\nPulsa \"Añadir ejercicios\" o guarda imágenes en la carpeta con el nombre del ejercicio."
                    else -> "No hay ningún ejercicio que se parezca a \"${estado.busqueda.trim()}\"."
                }
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(mensaje, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(lista, key = { it.docId }) { e ->
                        Column(Modifier.clickable { estado.abierto = e }) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp))) {
                                AsyncImage(
                                    model = e.uri,
                                    contentDescription = e.nombre,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Text(
                                e.nombre,
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }

    estado.abierto?.let { e ->
        DialogoEjercicio(
            ejercicio = e,
            alCerrar = { estado.abierto = null },
            alGuardar = { nombre, palabras ->
                GaleriaDatos.guardarExtra(ctx, e.docId, nombre, palabras, e.archivo)
                estado.abierto = null
                alcance.launch { estado.recargar() }
            },
        )
    }

    val siguiente = pendientes.firstOrNull()
    if (siguiente != null && carpeta != null) {
        DialogoNuevoEjercicio(
            imagen = siguiente,
            total = pendientes.size,
            alSaltar = { pendientes = pendientes.drop(1) },
            alCancelar = { pendientes = emptyList() },
            alGuardar = { nombre, palabras ->
                val id = withContext(Dispatchers.IO) { GaleriaDatos.copiar(ctx, carpeta, siguiente, nombre) }
                if (id != null) {
                    if (palabras.isNotBlank()) GaleriaDatos.guardarExtra(ctx, id, "", palabras, nombre)
                    estado.recargar()
                } else {
                    android.widget.Toast.makeText(ctx, "No se ha podido guardar la imagen en la carpeta", android.widget.Toast.LENGTH_LONG).show()
                }
                pendientes = pendientes.drop(1)
            },
        )
    }
}

@Composable
fun DialogoEjercicio(ejercicio: Ejercicio, alCerrar: () -> Unit, alGuardar: (String, String) -> Unit) {
    var nombre by remember(ejercicio.docId) { mutableStateOf(ejercicio.nombre) }
    var palabras by remember(ejercicio.docId) { mutableStateOf(ejercicio.palabras) }
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(ejercicio.nombre, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = ejercicio.uri,
                    contentDescription = ejercicio.nombre,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(260.dp),
                )
                if (ejercicio.carpeta.isNotEmpty()) {
                    Text("Carpeta: " + ejercicio.carpeta, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre del ejercicio") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    palabras, { palabras = it },
                    label = { Text("Otras palabras para encontrarlo") },
                    supportingText = { Text("Por ejemplo: cuello, cervical") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(enabled = nombre.isNotBlank(), onClick = { alGuardar(nombre.trim(), palabras.trim()) }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text("Cerrar") } },
    )
}

@Composable
fun DialogoNuevoEjercicio(
    imagen: Uri,
    total: Int,
    alSaltar: () -> Unit,
    alCancelar: () -> Unit,
    alGuardar: suspend (String, String) -> Unit,
) {
    val alcance = rememberCoroutineScope()
    var nombre by remember(imagen) { mutableStateOf("") }
    var palabras by remember(imagen) { mutableStateOf("") }
    var guardando by remember(imagen) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!guardando) alCancelar() },
        title = { Text(if (total > 1) "Nuevo ejercicio ($total por añadir)" else "Nuevo ejercicio") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AsyncImage(
                    model = imagen,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(220.dp),
                )
                OutlinedTextField(nombre, { nombre = it }, label = { Text("Nombre del ejercicio") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    palabras, { palabras = it },
                    label = { Text("Otras palabras (opcional)") },
                    supportingText = { Text("Por ejemplo: cuello, cervical") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = nombre.isNotBlank() && !guardando,
                onClick = {
                    guardando = true
                    alcance.launch { alGuardar(nombre.trim(), palabras.trim()) }
                },
            ) { Text(if (guardando) "Guardando…" else "Guardar") }
        },
        dismissButton = {
            Row {
                TextButton(enabled = !guardando, onClick = alSaltar) { Text(if (total > 1) "Saltar esta" else "Cancelar") }
                if (total > 1) TextButton(enabled = !guardando, onClick = alCancelar) { Text("Parar") }
            }
        },
    )
}
