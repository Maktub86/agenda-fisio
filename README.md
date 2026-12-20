# Agenda Fisio

App de Android para organizar las citas de una consulta de fisioterapia.

## Qué hace

- **Calendario mensual**: pulsas un día y ves sus citas, **ordenadas por hora** automáticamente. Cada día muestra cuántas citas tiene.
- **Nueva cita**: botón *Nueva cita* → eliges la hora, la duración (**30 min o 1 hora**), el nombre del paciente, su móvil y una nota opcional. Cada cita muestra la hora de inicio y la de fin. Las citas antiguas se quedan en 1 hora.
- **Recordatorio por WhatsApp**: en cada cita hay un botón *WhatsApp* que abre el chat del paciente con el mensaje ya escrito. Solo hay que pulsar enviar. La cita queda marcada como *Recordado*.
- **Aviso al fisio**: cada día a las 19:00 (se puede cambiar) llega una notificación si mañana hay recordatorios sin enviar. Al tocarla se abre el día de mañana.
- **Widget** para la pantalla de inicio: citas de hoy (desde las 18:00, las de mañana), con botón **+** para añadir.
- **Ajustes** (rueda dentada): hora del aviso, nombre de la consulta y texto del mensaje.
- **Galería de ejercicios** (pestaña de abajo): tu propio banco de imágenes de ejercicios.
  - La primera vez eliges una carpeta del móvil (mejor una propia, por ejemplo *Ejercicios*). El nombre de cada imagen es el nombre del ejercicio. Las subcarpetas también se leen y su nombre sirve para buscar.
  - **Añadir ejercicios**: eliges imágenes del móvil, les pones nombre (y, si quieres, otras palabras para encontrarlas) y se copian a la carpeta. También puedes dejar imágenes en la carpeta con otra app y pulsar *Actualizar*.
  - **Buscador**: no distingue mayúsculas ni tildes y perdona faltas de ortografía ("puenet" encuentra "puente").
  - Tocando un ejercicio lo ves grande y puedes cambiarle el nombre que se muestra y las palabras de búsqueda (el archivo no se modifica).

Mensaje por defecto:

> Hola Ana, le recordamos que tiene cita de fisioterapia mañana, lunes 21 de diciembre, a las 17:30. Si no puede venir, por favor avísenos. ¡Gracias!

Los datos se guardan solo en el móvil (no hay servidor).

## Instalarla en un móvil

1. Ve a **Releases** (columna derecha de este repositorio) y descarga `AgendaFisio.apk` de la última versión.
2. Ábrelo en el móvil. Android pedirá permitir *instalar apps de origen desconocido* para el navegador o el gestor de archivos: acéptalo.
3. Abre **Agenda Fisio** y permite las notificaciones.
4. Widget: mantén pulsada la pantalla de inicio → *Widgets* → *Agenda Fisio*.

Para actualizar, instala el APK nuevo encima: las citas se conservan.

Requiere Android 8.0 o superior.

## Compilación

Cada cambio en `main` lo compila GitHub Actions (`.github/workflows/build.yml`) y publica el APK en Releases. La firma usa los secretos `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD` y `KEY_ALIAS`.
