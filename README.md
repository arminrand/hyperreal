# Hyperreal

Reproductor de música para Android, oscuro, sin anuncios y sin rastreo. El fondo toma el color de la portada, se mueve como lámpara de lava y late con los graves de la canción.

## Funciones
- **10 fondos animados** (Lava, Respiro, Onda, Aurora, Órbita, Latido, Remolino, Burbujas, Barras, Destello) con el color de la portada y pulso al ritmo de la música
- **Pantalla Reproduciendo** con portada en punta y rueda de control
- **Reproductor en la pantalla de bloqueo** (opcional, en Ajustes)
- **Ajustes:** estilo de fondo, intensidad del pulso, velocidad, desenfoque y más
- **Formatos:** MP3, WAV, FLAC, OGG, OPUS, M4A/AAC, AMR, 3GP y lo que soporte tu teléfono (ALAC en Android 10+)
- **Biblioteca:** pestañas de Canciones, Álbumes, Artistas y Playlists, con portadas
- **Búsqueda** por canción, artista o álbum
- **Ordenar** por título, artista, álbum, recientes o duración
- **Playlists:** crear, renombrar, borrar, agregar canciones, subir/bajar, quitar, guardar la cola como playlist
- **Favoritos** con ♥ (botón central de la rueda, mini reproductor o menú)
- **Repetir** todo o una, y **aleatorio**
- **Cola:** ver, saltar, reordenar, quitar, “reproducir siguiente” y “agregar a la cola”
- **Ecualizador** con preajustes del sistema y refuerzo de graves
- **Temporizador para dormir** y **velocidad** de 0.5x a 2x
- Sigue sonando en **segundo plano**, con controles en la notificación, la pantalla de bloqueo y los audífonos Bluetooth
- Se pausa al desconectar los audífonos
- **Continúa donde te quedaste** al abrir la app otra vez
- **Abrir con…** desde el administrador de archivos, WhatsApp, etc., y botón para abrir archivos sueltos

## Obtener el APK sin instalar nada (GitHub)
1. Crea un repositorio en github.com y sube todo el contenido de esta carpeta (incluida `.github`).
2. En la pestaña **Actions** la compilación arranca sola (unos 5–8 minutos).
3. Al terminar en verde, abre la ejecución y descarga **MusicaLibre-apk** en “Artifacts”.
4. Descomprime, pasa el `.apk` al teléfono, ábrelo y permite “instalar apps de origen desconocido”.

## Con Android Studio
Abre la carpeta, espera a que sincronice y pulsa ▶ con el teléfono conectado.

## Notas
- Requiere Android 7.0 o superior. Las sombras en relieve se ven completas en Android 9+.
- El APK se firma con una clave de depuración. Si lo vuelves a compilar en GitHub, quizá tengas que
  desinstalar la versión anterior antes de instalar la nueva (tus playlists se borrarían).
- WMA y APE no los soporta Android de forma nativa.
