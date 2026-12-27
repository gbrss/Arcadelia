<div align="center">

<img src="docs/portada.png" alt="Arcadelia: un juego en el televisor, dos teléfonos como control y otro teléfono que es pantalla y control a la vez" width="100%">

# Arcadelia

**Una consola retro libre para Android TV, Windows, Linux y teléfonos Android.**<br>
La pantalla es la que tengas a mano. El control es tu teléfono o tu joystick.

![Estado](https://img.shields.io/badge/estado-etapa_2_para_probar-ffb35c?style=for-the-badge)
[![Licencia GPL-3.0](https://img.shields.io/badge/licencia-GPL--3.0-2cc7d6?style=for-the-badge)](LICENSE)

![Android](https://img.shields.io/badge/Android-teléfono_y_TV-ff6b61?logo=android&logoColor=white)
![Windows](https://img.shields.io/badge/Windows-10_u_11-1c7fa8)
![Linux](https://img.shields.io/badge/Linux-Debian_y_Ubuntu-97497d?logo=linux&logoColor=white)

[Formas de jugar](#-formas-de-jugar) · [Características](#-características) · [Cómo se usa](#-cómo-se-usa) · [En línea](#-en-línea) · [Hoja de ruta](#-hoja-de-ruta) · [Arquitectura](#-arquitectura) · [Licencia](#-licencia)

</div>

---

> **En desarrollo.** Hoy puedes jugar en el teléfono o abrir una sala en una TV o un PC. El catálogo, el juego a distancia y la comunidad llegan en las próximas etapas.

## 📥 Descargar

| Equipo | Descarga |
| --- | --- |
| 📱 Android y Android TV | **[⬇ Arcadelia-Android.apk](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Android.apk)** · Android 6 o superior |
| 🪟 Windows 10 u 11 | **[⬇ Instalador (.msi)](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Windows.msi)** · [sin instalar (.zip)](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Windows.zip) |
| 🐧 Linux | **[⬇ Paquete .deb](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Linux.deb)** para Debian, Ubuntu y Mint · [sin instalar (.tar.gz)](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Linux.tar.gz) · Ubuntu 22.04, Debian 12, Mint 21 o posterior |

Se descarga una sola vez: desde la versión 0.2.1, **las siguientes llegan dentro de la app**.

En Windows puede aparecer un aviso porque la app aún no está firmada: **Más información** → **Ejecutar de todas formas**. Cuando pregunte por la red, permite las redes privadas para que entren los teléfonos.

<div align="center"><img src="docs/capturas.png" width="860" alt="Arcadelia en un teléfono: inicio, juego y menú de pausa"></div>

## 🎮 Formas de jugar

| | Pantalla | Control |
| --- | --- | --- |
| 📱 **Solo con el teléfono** | Tu teléfono | Botones táctiles en la misma pantalla, o un joystick Bluetooth |
| 📺 **En la sala** | Android TV, Windows o Linux | Cada jugador con su teléfono o su joystick |
| 🌐 **A distancia** | Cada amigo en la suya: TV, PC o teléfono | El de cada uno |

Es la misma app en todas partes. En un TV o PC se abre como pantalla. En un teléfono, eliges **Jugar aquí** o **Usar como control**.

## ✨ Características

| | |
| --- | --- |
| 📱 **El teléfono es una consola** | En vertical, el juego va arriba y los botones abajo. En horizontal, el juego ocupa la pantalla y los botones quedan encima |
| 🕹️ **Joystick USB o Bluetooth** | En Android, Windows y Linux: Xbox, PlayStation, Nintendo y muchos genéricos, sin configurar. Directo a la pantalla, o conectado al teléfono, que reenvía los botones. Al conectarlo, los botones táctiles se ocultan |
| 🖼️ **Gráficos a tu medida** | Alta definición, efectos de televisor o de consola portátil, relación de aspecto y píxeles exactos |
| 🖥️ **Pantalla completa** | En el PC abre así; con F11 o el botón R del joystick vuelves a la ventana |
| 🎛️ **Botones a tu gusto** | Prueba el joystick en vivo y asigna cada botón. Se recuerda para cada modelo |
| 🔗 **Conexión simple** | La app encuentra la pantalla en tu Wi-Fi, o escaneas un código QR |
| 🌍 **Control web** | Para invitados y iPhone, sin instalar nada |
| ⚡ **Baja latencia** | La app envía los botones por UDP y muestra el retraso medido |
| 🔎 **Catálogo libre** (pronto) | Busca juegos de distribución libre y descárgalos con un toque |
| 📂 **Tus juegos** | Cárgalos con «Agregar juegos» o cópialos a su carpeta, sueltos o en .zip. La app reconoce la consola |
| 👥 **Comunidad** (pronto) | Perfil, amigos conectados, salas públicas o privadas y chat |
| 🔄 **Se actualiza sola** | Avisa en el inicio, descarga, comprueba el archivo y se instala. Tus partidas se conservan |
| 🔒 **Sin cuenta en casa** | La cuenta de Google solo se pide para la comunidad y las salas en línea |

Ya funcionan NES, Game Boy, Game Boy Color, Game Boy Advance, PC Engine, Atari 2600, 7800 y Lynx, Neo Geo Pocket, WonderSwan y [Neo Geo](#-neo-geo). Vienen en camino Super Nintendo, Mega Drive, Master System, Game Gear, PlayStation, Nintendo 64 y GameCube.

## 🚀 Cómo se usa

**Solo con el teléfono**

1. Abre Arcadelia y toca **Jugar aquí**.
2. Juega con los botones táctiles, o enciende tu joystick Bluetooth.

**En una TV o un PC**

1. Abre Arcadelia en la pantalla: aparece un código QR.
2. En cada teléfono, conectado al mismo Wi-Fi, escanéalo con la cámara. O abre la app y toca **Conectar a una sala**.
3. Elige el juego con la cruz y **A**. El botón **Pausa** abre el menú.

¿Tienes un joystick? Conéctalo a la pantalla por USB o Bluetooth y aprieta un botón: tomas el primer puesto libre, y el otro puede ser un teléfono. La palanca analógica mueve igual que la cruz. **Start y Select juntos**, o Start apretado un segundo, abren el menú, y los dos sirven desde cualquier jugador. Si algún botón no responde como esperas, entra a **Opciones → Controles**: ahí puedes probarlo y asignar cada botón. En un PC también sirve el teclado: flechas, X, Z, Enter y Mayúscula.

¿No hay TV? En un teléfono o tableta toca **Crear sala** y los demás se conectan a él.

**Si un teléfono no logra entrar** (también en Opciones → Ayuda para conectar teléfonos)

- **Sin Wi-Fi en casa:** comparte internet desde un Android (zona Wi-Fi) y conecta ahí la TV o el PC. Ese mismo teléfono puede ser un control. Jugar casi no gasta datos: los botones no pasan por internet.
- **Windows:** marca la red como privada y permite Arcadelia cuando el firewall pregunte. Si la red queda como pública, puede bloquear a los teléfonos.
- **Segundo teléfono:** algunos Android no dejan que los equipos conectados a su zona Wi-Fi se vean entre sí. Entra el que comparte y el otro no. Prueba compartiendo desde el otro teléfono, o usa un Wi-Fi normal.

**Actualizar**

1. Cuando hay una versión nueva, aparece en el inicio. Elige **Actualizar**.
2. En Android, confirma la instalación. La primera vez hay que permitir instalar desde Arcadelia.
3. En Windows y Linux, elige **Reiniciar y actualizar**. Si la versión nueva no abre en tu equipo, sigues con la que tenías.

## 🖼️ Carátulas y datos

Cada consola tiene su tarjeta y, dentro, sus juegos con carátula, año, género, jugadores, autor y descripción.

- Los datos vienen de [libretro-database](https://github.com/libretro/libretro-database) (CC BY-SA 4.0) y las descripciones de [Wikipedia en español](https://es.wikipedia.org) (CC BY-SA 4.0).
- Las carátulas se descargan del [servidor de miniaturas de libretro](https://thumbnails.libretro.com). Pertenecen a sus editores, por eso no vienen en Arcadelia.
- Para buscarlos se envía el nombre del juego a esos sitios. Todo queda guardado en tu equipo, y algunos juegos no tendrán carátula o descripción.

## 🕹️ Neo Geo

Los juegos de Neo Geo se juegan de dos formas, según su archivo:

| Archivo | Núcleo | ¿Viene incluido? |
| --- | --- | --- |
| `.neo` | [Geolith](https://github.com/libretro/geolith-libretro), software libre (BSD-3) | Sí |
| `.zip` (conjunto de ROM) | [FinalBurn Neo](https://github.com/libretro/FBNeo) | No: se descarga desde la tarjeta de Neo Geo |

FinalBurn Neo no es software libre: su [licencia](app/src/commonMain/composeResources/files/FBNeo-licencia.txt) permite usarlo y compartirlo sin costo, pero prohíbe venderlo o ganar dinero con él.

En los dos casos hace falta la **BIOS** de la consola, que es de SNK y Arcadelia no trae. Agrégala en un .zip **con cualquier nombre**; las que usan los nombres antiguos (`ng-lo.rom`, `neo-geo.rom`, `ng-sfix.rom`, `ng-sm1.rom`) se convierten solas. Los juegos .neo usan la recreativa europea, así que necesitan `sp-s2.sp1`, `000-lo.lo`, `sfix.sfix` y `sm1.sm1`. **Select** pone una ficha y **Start** comienza.

Dónde conseguir la BIOS:

- **Desde tu propia consola o placa (MVS o AES):** se leen sus chips de BIOS con un programador de memorias y se juntan en un `neogeo.zip`, con los nombres que usa FinalBurn Neo.
- **Desde una edición oficial para PC:** algunas ediciones de clásicos de Neo Geo publicadas por SNK y vendidas sin DRM han traído los juegos en .zip junto con `neogeo.zip`. No todas lo hacen ni en todas sus versiones, así que confírmalo antes de comprar.

Los juegos en .zip van sin descomprimir y con su nombre original, porque así se reconocen. Si FinalBurn Neo muestra una pantalla de archivos faltantes, el .zip o la BIOS son de otra versión del conjunto de ROM.

## 🌐 En línea

*Llega en las etapas 4 y 5.*

- **Solo viajan los botones, no el video.** Cada pantalla ejecuta el mismo juego.
- **Conexión directa y cifrada** entre los jugadores por WebRTC. Si no es posible, pasa por un servidor intermedio.
- **Rollback:** tus botones responden al instante. Los del otro jugador se predicen y, si hace falta, se corrigen.
- **Mismo juego en ambos lados:** el catálogo descarga la misma versión. Con un juego propio, cada jugador necesita su copia; la app compara su huella y nunca envía el archivo.
- **Comunidad cuidada:** se puede bloquear y reportar usuarios, y no se permite compartir ROMs.

## 🗺️ Hoja de ruta

- [x] **1. El teléfono como consola:** un juego libre de NES, botones táctiles y joystick Bluetooth
- [ ] **2. La sala:** pantalla en Windows, Linux y Android TV, teléfonos como control, QR, control web y medición de latencia
- [ ] **3. Los juegos:** catálogo libre, juegos propios y más consolas
- [ ] **4. A distancia:** salas privadas por enlace, con rollback
- [ ] **5. Comunidad:** cuenta de Google, perfiles, amigos, salas públicas y chat

## 🧩 Arquitectura

| Parte | Tecnología |
| --- | --- |
| **Motor** | C++17: carga los núcleos libretro y maneja video, audio, controles y sincronización |
| **Joysticks en PC** | SDL 3, compilada solo con esa parte |
| **Interfaz** | Kotlin y Compose Multiplatform, con el mismo código en Android, Windows y Linux |
| **Control web** | HTML y JavaScript, servido por la propia pantalla |
| **Salas** | Cloudflare Workers y Durable Objects |
| **Comunidad** | Cloudflare D1 con Drizzle, y R2 para imágenes |

```text
Teléfono o joystick ──UDP──▶ Pantalla ◀──WebRTC, solo botones──▶ Pantalla del amigo
                             (motor)                              (motor)
                                └────── sala en Cloudflare ──────────┘
```

Cuando el teléfono es la consola, el control y el motor están en el mismo equipo y los botones no pasan por la red.

**Versiones nuevas.** Cada publicación incluye un `version.properties` con el tamaño y la huella SHA-256 de cada paquete. La app lo consulta por HTTPS en GitHub y solo instala si la descarga coincide. En Windows y Linux, la versión nueva se abre primero desde una carpeta aparte y después reemplaza a la anterior, con vuelta atrás si algo falla. La versión se cambia en `gradle.properties`. Los Android anteriores al 10 usan la lista de certificados raíz de Mozilla incluida en la app, porque la suya ya no reconoce a GitHub.

## ⚖️ Juegos y derechos

Arcadelia no incluye, enlaza ni descarga juegos comerciales ni BIOS. El catálogo solo admite juegos cuya licencia permita distribuirlos. Cada persona es responsable de los archivos que carga.

## 📄 Licencia

Copyright © 2026 [Kadmiel Software](https://kadmiel.cl). Arcadelia es software libre bajo la [GPL-3.0](LICENSE): puedes usarlo, estudiarlo, modificarlo y compartirlo, manteniendo la misma licencia. Cada núcleo de emulación conserva la suya.

La portada usa la tipografía [Saira](https://github.com/Omnibus-Type/Saira) ([OFL](docs/portada/LICENCIA-Saira.txt)). Sus gráficos son propios.

## 🔧 Compilar

```sh
git clone --recurse-submodules https://github.com/gbrss/Arcadelia
./gradlew :app:assemblePrueba                 # APK (necesita el SDK y el NDK de Android)
sudo apt install libudev-dev libdbus-1-dev    # solo en Linux, para los joysticks
cmake -S motor -B build/motor && cmake --build build/motor && ctest --test-dir build/motor   # motor y sus pruebas
```

Los juegos incluidos se compilan desde su código fuente con `herramientas/juegos.sh` (necesita cc65).

Los certificados raíz vienen de [certifi](https://github.com/certifi/python-certifi) (MPL-2.0).

Incluye los núcleos [FCEUmm](https://github.com/libretro/libretro-fceumm) (GPL-2.0 o posterior), [Gambatte](https://github.com/libretro/gambatte-libretro) (GPL-2.0), [mGBA](https://github.com/libretro/mgba) (MPL-2.0) [Beetle PCE Fast](https://github.com/libretro/beetle-pce-fast-libretro), [Stella 2014](https://github.com/libretro/stella2014-libretro), [ProSystem](https://github.com/libretro/prosystem-libretro), [Beetle NeoPop](https://github.com/libretro/beetle-ngp-libretro) y [Beetle Cygne](https://github.com/libretro/beetle-wswan-libretro) (GPL-2.0), [Geolith](https://github.com/libretro/geolith-libretro) (BSD-3) y [Handy](https://github.com/libretro/libretro-handy) (zlib); como complemento aparte, [FinalBurn Neo](https://github.com/libretro/FBNeo/tree/463c546b4d200d5c6b56139b1dd04a1cfea9ed4e) (licencia no comercial), compilado sin cambios con `herramientas/complementos.sh`; [miniaudio](https://miniaud.io), [SDL](https://libsdl.org) (zlib) y los juegos [Thwaite](https://github.com/pinobatch/thwaite-nes) y [Concentration Room](https://github.com/pinobatch/croom-nes) de Damian Yerrick (GPL-3.0).
