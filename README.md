<p align="center">
  <img src="docs/portada.webp" alt="Mi PC: tu ordenador y sus dos pantallas, en el móvil" width="100%">
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-11%2B-ECE7DC?style=flat-square&labelColor=0B0B0A&logo=android&logoColor=ECE7DC" alt="Android 11 o posterior">
  <img src="https://img.shields.io/badge/imagen-1080p%20a%2060%20FPS-FF5A36?style=flat-square&labelColor=0B0B0A" alt="Hasta 1080p a 60 FPS">
  <img src="https://img.shields.io/badge/motor-Moonlight%2012.2-ECE7DC?style=flat-square&labelColor=0B0B0A" alt="Motor de Moonlight 12.2">
  <a href="LICENSE.txt"><img src="https://img.shields.io/badge/licencia-GPL--3.0-ECE7DC?style=flat-square&labelColor=0B0B0A" alt="Licencia GPL-3.0"></a>
</p>

**Abres la app y ya estás dentro de tu ordenador.** Mi PC enciende Tailscale si hace falta, elige la calidad según tu red y te enseña la pantalla. Un toque cambia de monitor.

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

## Cómo funciona

<img src="docs/esquema.webp" alt="El móvil se comunica con Sunshine, en el ordenador, a través de Tailscale" width="100%">

[Sunshine](https://github.com/LizardByte/Sunshine) captura la pantalla en el ordenador. [Tailscale](https://tailscale.com) une los dos aparatos por una red privada, también fuera de casa y sin abrir puertos del router. Mi PC recibe la imagen con el motor de [Moonlight](https://github.com/moonlight-stream/moonlight-android), que va dentro de la app.

## Instalación

**En el ordenador (Windows)**

1. Instala [Sunshine](https://github.com/LizardByte/Sunshine/releases) y crea tu usuario en `https://localhost:47990`.
2. Instala [Tailscale](https://tailscale.com/download) e inicia sesión.

**En el móvil**

1. Instala Tailscale con la misma cuenta y acepta el permiso de VPN la primera vez.
2. Compila e instala Mi PC, como se explica abajo.
3. Escribe la dirección de Tailscale de tu ordenador. La app te dará un PIN: ponlo en la pestaña **PIN** de Sunshine.

Solo se hace una vez. Después, basta con abrir la app.

> [!IMPORTANT]
> Quien pueda entrar en Sunshine controla tu ordenador. Usa una contraseña larga y no abras sus puertos en el router.

### Compilar

Necesitas Android Studio, el SDK 37 y el NDK `28.2.13676358`.

```bash
git clone --recursive https://github.com/Manolilloo/mi-pc.git
cd mi-pc
./gradlew assembleNonRootRelease
```

El APK queda en `app/build/outputs/apk/nonRoot/release/`. Se firma con la clave de pruebas de tu equipo, pensada para uso personal.

Si quieres que la dirección venga ya puesta, añade `mipc.pc=tu-direccion` a `local.properties`. Ese archivo no se sube a git.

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

Lo propio está en [`app/src/main/java/app/mipc`](app/src/main/java/app/mipc). El resto es Moonlight Android 12.2, con su historial completo y pequeños cambios en `Game`, `NvConnection`, `NvHTTP`, `MoonBridge` y `simplejni.c`.

## Créditos y licencia

Mi PC existe gracias al trabajo de [Cameron Gutman y el equipo de Moonlight](https://github.com/moonlight-stream/moonlight-android) y al de [LizardByte](https://github.com/LizardByte/Sunshine) con Sunshine. Es un proyecto personal, sin relación oficial con ellos ni con Tailscale.

Se publica bajo la [GPL-3.0](LICENSE.txt), la misma licencia que Moonlight. Usa la letra [Archivo](docs/licencias/Archivo-OFL.txt) (OFL) y los [Material Symbols](docs/licencias/Material-Symbols-Apache-2.0.txt) de Google (Apache 2.0).
