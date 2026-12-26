<p align="center">
  <img src="docs/portada.webp" alt="Moni: tu ordenador y sus dos pantallas, en el móvil" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-11%2B-ECE7DC?style=flat-square&labelColor=0B0B0A&logo=android&logoColor=ECE7DC" alt="Android 11 o posterior">
  <img src="https://img.shields.io/badge/imagen-1080p%20a%2060%20FPS-FF5A36?style=flat-square&labelColor=0B0B0A" alt="Hasta 1080p a 60 FPS">
  <img src="https://img.shields.io/badge/motor-Moonlight%2012.2-ECE7DC?style=flat-square&labelColor=0B0B0A" alt="Motor de Moonlight 12.2">
  <a href="LICENSE.txt"><img src="https://img.shields.io/badge/licencia-GPL--3.0-ECE7DC?style=flat-square&labelColor=0B0B0A" alt="Licencia GPL-3.0"></a>
</p>

<p align="center">
  <a href="https://github.com/Manolilloo/moni/releases/latest/download/Moni.apk"><img src="https://img.shields.io/badge/Descargar%20para%20Android-FF5A36?style=for-the-badge&logo=android&logoColor=0B0B0A" alt="Descargar para Android" height="44"></a>
  &nbsp;
  <a href="docs/GUIA.md"><img src="https://img.shields.io/badge/Gu%C3%ADa%20paso%20a%20paso-0B0B0A?style=for-the-badge" alt="Guía paso a paso" height="44"></a>
</p>

**Abres la app y ya estás dentro de tu ordenador.** Moni enciende Tailscale si hace falta, elige la calidad según tu red y te enseña la pantalla. Un toque cambia de monitor.

<p align="center">
  <img src="docs/demo.webp" alt="La app cambia de la pantalla 1 a la 2, vuelve y abre el panel de teclas" width="92%">
</p>

## Qué puedes hacer

<img src="docs/vistas.webp" alt="Pantalla de inicio, panel de teclas y barra para escribir" width="100%">

| | |
|:--|:--|
| **Ver las dos pantallas** | Están colocadas como en la mesa, una encima de la otra. Toca la que quieras. |
| **Tocar o mover el ratón** | Pulsa directamente donde quieres hacer clic, o usa el móvil como panel táctil. |
| **Escribir de verdad** | Usas tu teclado de siempre, con tildes, ñ y sugerencias. Lo escrito aparece en el PC. |
| **12 atajos a mano** | Copiar, pegar, deshacer, menú Inicio, cambiar de ventana, Administrador de tareas y más. |
| **Ampliar con dos dedos** | Acércate a lo que quieras leer. **Entero** vuelve a la vista completa. |
| **Olvidarte de la red** | La calidad baja sola si la conexión empeora, y la app se reconecta si se corta. |
| **Pasarlo a la tele** | Un botón abre el panel del móvil para enviar la pantalla a tu televisión. |
| **Estar al día** | Busca versiones nuevas una vez al día, las descarga por wifi y se actualiza cuando no la usas. [Cómo activarlo](docs/GUIA.md#actualizar-moni). |

## Cómo funciona

<img src="docs/esquema.webp" alt="El móvil se comunica con Sunshine, en el ordenador, a través de Tailscale" width="100%">

[Sunshine](https://github.com/LizardByte/Sunshine) captura la pantalla en el ordenador. [Tailscale](https://tailscale.com) une los dos aparatos por una red privada, también fuera de casa y sin abrir puertos del router. Moni recibe la imagen con el motor de [Moonlight](https://github.com/moonlight-stream/moonlight-android), que va dentro de la app.

## Empezar

**[Sigue la guía paso a paso](docs/GUIA.md)**, pensada para quien no ha hecho nada parecido. En resumen:

1. **En el ordenador**, instala Sunshine y Tailscale. Es una línea para copiar y pegar.
2. **En el móvil**, [descarga Moni](https://github.com/Manolilloo/moni/releases/latest/download/Moni.apk) y ábrela.
3. **La app te lleva de la mano** hasta que veas tu ordenador.

Solo se hace una vez. Después, basta con abrir la app.

> [!IMPORTANT]
> Quien pueda entrar en Sunshine controla tu ordenador. Usa una contraseña larga y no abras sus puertos en el router.

### Compilarla tú

Solo si quieres tocar el código. Necesitas Android Studio, el SDK 37 y el NDK `28.2.13676358`.

```bash
git clone --recursive https://github.com/Manolilloo/moni.git
cd moni
./gradlew assembleNonRootRelease
```

El APK queda en `app/build/outputs/apk/nonRoot/release/`. Se firma con la clave de pruebas de tu equipo, pensada para uso personal, y no se actualiza sola.

Si quieres que la dirección venga ya puesta, añade `moni.pc=tu-direccion` a `local.properties`. Ese archivo no se sube a git.

## Calidad

En **Automática**, la app mide la red y elige. También puedes fijar una.

| Modo | Imagen | Datos |
|:--|:--|--:|
| **Alta** | 1080p a 60 FPS | 20 Mb/s |
| **Media** | 720p a 60 FPS | 8 Mb/s |
| **Ahorro** | 720p a 30 FPS | 4 Mb/s |
| **Mínima** | 720p a 30 FPS | 2 Mb/s |

## Bueno saberlo

- Está hecha para **Windows con dos pantallas**, la 2 colocada encima de la 1.
- El ordenador tiene que estar encendido: la app no lo despierta.
- Se ha probado con Tailscale y un solo modelo de móvil.
- El wifi de 5 GHz se nota mucho frente al de 2,4 GHz.
- Las imágenes son capturas de la app real con un escritorio de ejemplo. La animación está montada con ellas.

## El código

Lo propio está en [`app/src/main/java/app/moni`](app/src/main/java/app/moni). El resto es Moonlight Android 12.2, con su historial completo y pequeños cambios en `Game`, `NvConnection`, `NvHTTP`, `MoonBridge` y `simplejni.c`.

## Apoyar el proyecto

Moni es un proyecto personal. Si te ahorra algún paseo hasta el ordenador, puedes [invitarme a un café](https://ko-fi.com/manolilloo). También está en la app, junto al estado de tu PC: solo abre esa página en el navegador, y nada cambia si no lo usas.

## Créditos y licencia

Moni existe gracias al trabajo de [Cameron Gutman y el equipo de Moonlight](https://github.com/moonlight-stream/moonlight-android) y al de [LizardByte](https://github.com/LizardByte/Sunshine) con Sunshine. Es un proyecto personal, sin relación oficial con ellos ni con Tailscale.

Se publica bajo la [GPL-3.0](LICENSE.txt), la misma licencia que Moonlight. Usa la letra [Archivo](docs/licencias/Archivo-OFL.txt) (OFL) y los [Material Symbols](docs/licencias/Material-Symbols-Apache-2.0.txt) de Google (Apache 2.0).
