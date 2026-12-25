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
| 📱 Android y Android TV | **[⬇ Arcadelia-Android.apk](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Android.apk)** · Android 8 o superior |
| 🪟 Windows 10 u 11 | **[⬇ Arcadelia-Windows.zip](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Windows.zip)** · descomprime y abre `Arcadelia.exe` |
| 🐧 Linux | **[⬇ Arcadelia-Linux.tar.gz](https://github.com/gbrss/Arcadelia/releases/latest/download/Arcadelia-Linux.tar.gz)** · ejecuta `Arcadelia/bin/Arcadelia` |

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
| 🕹️ **Joystick Bluetooth** | Directo a la pantalla, o conectado al teléfono, que reenvía los botones. Al conectarlo, los botones táctiles se ocultan |
| 🔗 **Conexión simple** | La app encuentra la pantalla en tu Wi-Fi, o escaneas un código QR |
| 🌍 **Control web** | Para invitados y iPhone, sin instalar nada |
| ⚡ **Baja latencia** | La app envía los botones por UDP y muestra el retraso medido |
| 🔎 **Catálogo libre** (pronto) | Busca juegos de distribución libre y descárgalos con un toque |
| 📂 **Tus juegos** (pronto) | Cárgalos desde el teléfono, un USB o una carpeta. La app reconoce la consola |
| 👥 **Comunidad** (pronto) | Perfil, amigos conectados, salas públicas o privadas y chat |
| 🔒 **Sin cuenta en casa** | La cuenta de Google solo se pide para la comunidad y las salas en línea |

Las primeras consolas serán NES, SNES, Mega Drive, Game Boy y Game Boy Advance.

## 🚀 Cómo se usa

**Solo con el teléfono**

1. Abre Arcadelia y toca **Jugar aquí**.
2. Juega con los botones táctiles, o enciende tu joystick Bluetooth.

**En una TV o un PC**

1. Abre Arcadelia en la pantalla: aparece un código QR.
2. En cada teléfono, conectado al mismo Wi-Fi, escanéalo con la cámara. O abre la app y toca **Conectar a una sala**.
3. Elige el juego con la cruz y **A**. El botón **Pausa** abre el menú.

¿No hay TV? En un teléfono o tableta toca **Crear sala** y los demás se conectan a él.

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

## ⚖️ Juegos y derechos

Arcadelia no incluye, enlaza ni descarga juegos comerciales ni BIOS. El catálogo solo admite juegos cuya licencia permita distribuirlos. Cada persona es responsable de los archivos que carga.

## 📄 Licencia

Copyright © 2026 [Kadmiel Software](https://kadmiel.cl). Arcadelia es software libre bajo la [GPL-3.0](LICENSE): puedes usarlo, estudiarlo, modificarlo y compartirlo, manteniendo la misma licencia. Cada núcleo de emulación conserva la suya.

La portada usa la tipografía [Saira](https://github.com/Omnibus-Type/Saira) ([OFL](docs/portada/LICENCIA-Saira.txt)). Sus gráficos son propios.

## 🔧 Compilar

```sh
git clone --recurse-submodules https://github.com/gbrss/Arcadelia
./gradlew :app:assemblePrueba                 # APK (necesita el SDK y el NDK de Android)
cmake -S motor -B build/motor && cmake --build build/motor && ctest --test-dir build/motor   # motor y sus pruebas
```

Los juegos incluidos se compilan desde su código fuente con `herramientas/juegos.sh` (necesita cc65).

Incluye [FCEUmm](https://github.com/libretro/libretro-fceumm) (GPL-2.0 o posterior), [miniaudio](https://miniaud.io) y los juegos [Thwaite](https://github.com/pinobatch/thwaite-nes) y [Concentration Room](https://github.com/pinobatch/croom-nes) de Damian Yerrick (GPL-3.0).
