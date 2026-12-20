# Agenda Fisio

App de Android para organizar las citas de una consulta de fisioterapia.

## Qué hace

- **Calendario mensual**: pulsas un día y ves sus citas, **ordenadas por hora** automáticamente. Cada día muestra cuántas citas tiene.
- **Nueva cita**: botón *Nueva cita* → eliges la hora, el nombre del paciente, su móvil y una nota opcional.
- **Recordatorio por WhatsApp**: en cada cita hay un botón *WhatsApp* que abre el chat del paciente con el mensaje ya escrito. Solo hay que pulsar enviar. La cita queda marcada como *Recordado*.
- **Aviso al fisio**: cada día a las 19:00 (se puede cambiar) llega una notificación si mañana hay recordatorios sin enviar. Al tocarla se abre el día de mañana.
- **Widget** para la pantalla de inicio: citas de hoy (desde las 18:00, las de mañana), con botón **+** para añadir.
- **Ajustes** (rueda dentada): hora del aviso, nombre de la consulta y texto del mensaje.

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
