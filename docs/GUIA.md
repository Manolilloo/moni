# Guía para empezar

No hace falta saber de informática. Se hace **una sola vez**; después, abres la app y ya está.

**Necesitas** un ordenador con Windows 10 u 11 y un móvil con Android 11 o posterior. Todo es gratis.

> Moni no funciona sola: usa dos programas en el ordenador.
> **Sunshine** envía la imagen de tu pantalla. **Tailscale** crea un camino privado hasta tu móvil.

## 1. En el ordenador: instala los dos programas

1. Haz clic derecho en el botón **Inicio** de Windows y elige **Terminal** o **PowerShell**.
2. Copia esta línea, pégala allí y pulsa Intro:

   ```powershell
   winget install -e --id LizardByte.Sunshine; winget install -e --id Tailscale.Tailscale
   ```

3. Si te pide aceptar las condiciones o dar permiso, acepta.

<details>
<summary><b>¿Da error o prefieres hacerlo a mano?</b></summary>

Descarga e instala los dos desde sus páginas oficiales:

- [Sunshine](https://github.com/LizardByte/Sunshine/releases/latest): el instalador para Windows, en el apartado **Assets**.
- [Tailscale](https://tailscale.com/download/windows)

</details>

## 2. En el ordenador: configúralos

**Tailscale**

1. Ábrelo desde el menú Inicio.
2. Inicia sesión con Google, Microsoft u otra cuenta. **Recuerda cuál usas**, porque el móvil necesita la misma.

**Sunshine**

1. Abre **<https://localhost:47990>** en el navegador del ordenador.
2. El navegador dirá que la conexión no es privada. En esta dirección es normal, porque es tu propio ordenador. Pulsa **Configuración avanzada** y después **Continuar**.
3. Crea un usuario y una contraseña. **Que sea larga**: quien entre aquí puede controlar tu ordenador.

Deja esa página abierta, porque la usarás en el paso 4.

## 3. En el móvil: instala Moni

1. Abre esta página en el móvil y descarga la app:

   **[⬇ Descargar Moni](https://github.com/Manolilloo/moni/releases/latest/download/Moni.apk)**

2. Abre el archivo descargado. Android te pedirá permiso para instalar apps desde el navegador: acéptalo.
3. Puede avisarte de que no conoce la app. Pasa porque no está en Play Store.

## 4. En el móvil: sigue los pasos de la app

<img src="guia.webp" alt="Los tres pasos de la app y la pantalla con el PIN" width="100%">

1. **Prepara tu ordenador.** Ya lo has hecho. Pulsa **Ya está, siguiente**.
2. **Conecta este móvil.** Instala Tailscale, entra con **la misma cuenta** que en el ordenador y acepta el permiso de VPN.
3. **Busca tu ordenador.** En Tailscale, toca el nombre de tu ordenador y copia el número que empieza por `100.` Vuelve a Moni, pulsa **Pegar** y después **Conectar**.
4. **Escribe el PIN.** El móvil te enseña cuatro cifras. En la página de Sunshine del ordenador, entra en **PIN**, escríbelas, pon el nombre que quieras y envíalo.

**Listo.** Verás tu ordenador en el móvil. Desde ahora solo tienes que abrir Moni.

## Cómo se usa

| Quiero… | Hago esto |
|:--|:--|
| Hacer clic | Toco la pantalla |
| Cambiar de pantalla | Toco **1** o **2** |
| Escribir | Toco primero en el PC donde va el texto y después **Escribir**. **Poner** lo escribe; **Intro** lo escribe y lo envía |
| Copiar, pegar, cerrar… | Toco **Teclas** |
| Ver algo más grande | Separo dos dedos |
| Usar el móvil como panel táctil | Toco **Tocar** |
| Que vaya más fluido | Bajo la **Calidad** |
| Verlo en la tele | Toco **Tele**, elijo la mía y vuelvo atrás |
| Terminar | Toco **Salir** |

## Verlo en la tele

**Tele** abre el panel de tu móvil para enviar la pantalla. Elige tu tele y vuelve atrás: Moni se conecta otra vez y lo que veas en el móvil saldrá también en la tele.

- La tele y el móvil tienen que estar en el mismo wifi y ser compatibles: con Google Cast en la mayoría de móviles y con Smart View en los Samsung.
- Si la opción de enviar no se activa, enciende el wifi. Si sigue igual, apaga la zona wifi y el ahorro de batería.
- En las LG, abre antes la app **Compartir pantalla** de la tele.
- Va con algo de retraso. Sirve para ver cosas, no para jugar.
- Para dejar de enviarla, usa el aviso del móvil o los ajustes rápidos.

## Actualizar Moni

Desde la versión 1.2, Moni se actualiza sola. Solo necesita tu permiso una vez:

1. Cuando haya una versión nueva, verás **Actualizar a Moni…** encima de **Conectar**. Tócalo.
2. Elige **Permitir** en la pantalla que se abre y vuelve atrás.

A partir de ahí busca versiones nuevas una vez al día, las descarga por wifi y las instala cuando no la estás usando. Si prefieres dejarlo listo ya, el permiso está en los ajustes de Android, dentro de la app Moni, en **Instalar aplicaciones desconocidas**.

- **Google Play Protect** puede pedirte que analices la app. Pasa porque no está en Play Store: elige **Analizar app**.
- **En Android 11** hay que confirmar cada actualización.
- Para buscar versiones, Moni solo pregunta a GitHub cuál es la última.

## Si algo falla

| Qué pasa | Qué hacer |
|:--|:--|
| **«No encuentro tu ordenador»** | Mira que esté encendido y no suspendido, y que Tailscale esté conectado en los dos con la misma cuenta. Después revisa el número en **Cambiar de PC**. |
| **No se abre la página de Sunshine** | Busca **Sunshine** en el menú Inicio y ábrelo. Si sigue igual, reinicia el ordenador. |
| **El PIN no vale** | Caduca a los 5 minutos. La app te da otro sola; usa siempre el que se vea en ese momento. |
| **«Tu PC ya está esperando otro PIN»** | Espera 5 minutos y pulsa **Conectar**. |
| **Va a tirones** | Usa el wifi de 5 GHz o acércate al router. También puedes bajar la **Calidad**. |
| **Fuera de casa no conecta** | El ordenador no puede estar suspendido. Cámbialo en Configuración → Sistema → Inicio/apagado. |

¿Sigue sin ir? [Cuéntalo aquí](https://github.com/Manolilloo/moni/issues/new) con el mensaje exacto que te sale. No publiques tu contraseña ni tu dirección.

## Cómo quitarlo todo

- **En el móvil:** desinstala Moni y Tailscale.
- **En el ordenador:** en Configuración → Aplicaciones, desinstala Sunshine y Tailscale.
