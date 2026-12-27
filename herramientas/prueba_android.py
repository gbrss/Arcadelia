"""Usa la app en un Android emulado como lo haría una persona y saca fotos de cada paso."""
import io, os, re, shutil, subprocess, sys, tempfile, time, traceback
from PIL import Image, ImageChops
from control import Control, SalaFalsa
from ficha_version import escribir, escribir_complementos, version_actual
from publicaciones import Publicaciones

APP = "cl.kadmiel.arcadelia.prueba"
apk, viejo, fotos = sys.argv[1:4]  # la app, la misma como si fuera antigua, y dónde dejar las fotos
os.makedirs(fotos, exist_ok=True)
informe = open(f"{fotos}/informe.txt", "w")
fallos = []


def adb(*a):
    return subprocess.run(["adb", *a], capture_output=True, timeout=300).stdout


def anotar(t):
    print(t, flush=True)
    informe.write(t + "\n")
    informe.flush()


def comprobar(bien, que):
    anotar(("bien  " if bien else "FALLA ") + que)
    if not bien:
        fallos.append(que)


def foto(nombre):
    anotar(f"foto {nombre}")
    # Algunos Android escriben un aviso antes de la imagen.
    datos = adb("exec-out", "screencap", "-p")
    inicio = datos.find(b"\x89PNG")
    if inicio < 0:
        raise RuntimeError(f"la captura no devolvió una imagen: {datos[:300]!r}")
    im = Image.open(io.BytesIO(datos[inicio:])).convert("RGB")
    im.save(f"{fotos}/{nombre}.png")
    return im


def buscar(texto, intentos=8):
    for _ in range(intentos):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        xml = adb("shell", "cat", "/sdcard/ui.xml").decode("utf8", "replace")
        m = re.search(r'text="%s"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"' % re.escape(texto), xml)
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            return (x1 + x2) // 2, (y1 + y2) // 2
        time.sleep(1)
    return None


def tocar(x, y, ms=120):
    adb("shell", "input", "swipe", str(x), str(y), str(x), str(y), str(ms))


def pulsar(texto, deslizar=False):
    p = buscar(texto, 3 if deslizar else 8)
    for _ in range(10 if deslizar and not p else 0):
        adb("shell", "input", "swipe", "360", "1200", "360", "700", "300")
        p = buscar(texto, 2)
        if p:
            break
    comprobar(p is not None, f"aparece «{texto}»")
    if p:
        tocar(*p)
        time.sleep(2)
    return p is not None


def subir():
    for _ in range(8):
        adb("shell", "input", "swipe", "360", "500", "360", "1400", "150")
    time.sleep(1)


def ir_al_inicio():
    """De la pantalla de una consola a la portada, y arriba del todo."""
    subir()
    if buscar("← Consolas", 2):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1.5)
        subir()


def viva(donde):
    comprobar(corriendo(), f"la app sigue abierta ({donde})")


def distinta(a, b, caja=None):
    if caja:
        a, b = a.crop(caja), b.crop(caja)
    return a.size != b.size or ImageChops.difference(a, b).getbbox() is not None


def corriendo():
    return APP.encode() in adb("shell", "ps") + adb("shell", "ps", "-A")


def esperar_android():
    """Los Android antiguos dicen que encendieron bastante antes de poder abrir apps."""
    for _ in range(60):
        ventana = adb("shell", "dumpsys", "window", "windows").decode("utf8", "replace")
        if re.search(r"mCurrentFocus=.*[Ll]auncher", ventana):
            break
        time.sleep(3)
    anotar("foco: " + "".join(re.findall(r"mCurrentFocus=.*", ventana)[:1]).strip())
    adb("shell", "wm", "density", "280")  # como un teléfono de verdad
    time.sleep(5)


def abrir_app():
    # Si el sistema sigue ocupado puede ignorar el pedido: se insiste, como haría cualquiera.
    for intento in range(5):
        adb("shell", "am", "start", "-W", "-n", f"{APP}/cl.kadmiel.arcadelia.MainActivity")
        time.sleep(6)
        if corriendo():
            return
        anotar(f"Android no abrió la app (intento {intento + 1})")


def recorrido():
    adb("logcat", "-c")
    esperar_android()
    comprobar(b"Success" in adb("install", "-r", apk), "se instala")
    adb("shell", "settings", "put", "secure", "immersive_mode_confirmations", "confirmed")
    # Los emuladores recién encendidos muestran avisos de apps del sistema que tardan.
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    adb("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS")
    time.sleep(20)
    p = buscar("Wait", 1)
    if p:
        tocar(*p)
    abrir_app()
    foto("01-inicio")
    viva("inicio")

    pulsar("NES", deslizar=True)
    foto("01b-consola")
    if pulsar("Jugar aquí", deslizar=True):
        time.sleep(4)
        antes = foto("02-vertical")
        viva("juego en vertical")
        juego = (0, 110, 720, 600)
        time.sleep(1)
        comprobar(antes.getbbox() is not None, "se ve el juego")
        # Botón START táctil, calculado igual que en Disposicion.
        alto_imagen = 98 + min(720 / 1.219, 1600 * .58)
        libre = 1600 - alto_imagen
        for _ in range(2):
            tocar(int(720 * .61), int(alto_imagen + libre * .82), 200)
            time.sleep(1.5)
        despues = foto("03-tras-start")
        comprobar(distinta(antes, despues, juego), "el botón táctil cambia el juego")

        adb("shell", "input", "gamepad", "keyevent", "20")  # abajo en un joystick
        time.sleep(1)
        foto("04-joystick")

        tocar(51, 51)
        time.sleep(1.5)
        foto("05-menu")
        pulsar("Guardar partida")
        foto("06-guardada")
        tocar(51, 51)
        time.sleep(1.5)
        pulsar("Cargar partida")
        viva("guardar y cargar")

        adb("shell", "settings", "put", "system", "accelerometer_rotation", "0")
        adb("shell", "settings", "put", "system", "user_rotation", "1")
        time.sleep(4)
        tocar(800, 360)  # vuelve a mostrar los botones táctiles
        time.sleep(1)
        foto("07-horizontal")
        viva("al girar")

        adb("shell", "input", "keyevent", "KEYCODE_HOME")
        time.sleep(2)
        adb("shell", "am", "start", "-W", "-n", f"{APP}/cl.kadmiel.arcadelia.MainActivity")
        time.sleep(3)
        foto("08-al-volver")
        viva("al volver de otra app")
        comprobar(buscar("En pausa") is not None, "al volver queda en pausa")

        adb("shell", "settings", "put", "system", "user_rotation", "0")
        time.sleep(3)
        pulsar("Salir al inicio")
        comprobar(buscar("Continuar") is not None, "ofrece continuar")
        foto("09-inicio-con-partida")
        if pulsar("Continuar"):
            time.sleep(3)
            foto("10-continuada")
            viva("al continuar")
            tocar(51, 51)
            time.sleep(1.5)
            pulsar("Salir al inicio")

    menu_de_opciones()
    sala_con_control()
    como_control()
    juegos_propios()
    actualizacion()


def leer_pantalla(patron, intentos=8):
    for _ in range(intentos):
        for _ in range(4):
            adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
            m = re.search(patron, adb("shell", "cat", "/sdcard/ui.xml").decode("utf8", "replace"))
            if m:
                return m.group(1)
        adb("shell", "input", "swipe", "360", "1200", "360", "600", "300")
    return None


def menu_de_opciones():
    """Se abre con un toque, sus páginas entran y el botón atrás las cierra una a una."""
    ir_al_inicio()
    comprobar(pulsar("Opciones"), "se abre el menú de opciones")
    time.sleep(1)
    foto("10b-opciones")
    comprobar(pulsar("Ayuda para conectar teléfonos"), "entra a la ayuda")
    time.sleep(1)
    foto("10c-ayuda")
    comprobar(buscar("El segundo teléfono") is not None, "muestra los consejos")
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1)
    pulsar("Controles")
    time.sleep(1)
    foto("10d-controles")
    comprobar(buscar("Mantener Start abre el menú") is not None, "muestra los controles")
    for _ in range(2):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)
    comprobar(buscar("Consolas") is not None, "atrás vuelve al inicio")
    viva("opciones")
    graficos()


def graficos():
    """La mayor calidad con efecto de televisor: el motor agranda la imagen y el juego sigue bien."""
    pulsar("Opciones")
    pulsar("Gráficos")
    for fila, veces in (("Calidad", 3), ("Efecto de pantalla", 2)):
        for _ in range(veces):
            pulsar(fila, deslizar=True)
    comprobar(buscar("Máxima definición") is not None and buscar("Televisor de tubo") is not None, "guarda lo elegido en Gráficos")
    foto("10e-graficos")
    for _ in range(2):
        adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1)
    pulsar("NES", deslizar=True)
    if pulsar("Continuar", deslizar=True):
        time.sleep(4)
        im = foto("10f-juego-con-graficos")
        comprobar(im.crop((0, 110, 720, 600)).getbbox() is not None, "el juego se ve en máxima definición")
        viva("con gráficos")
        tocar(51, 51)
        time.sleep(1.5)
        pulsar("Salir al inicio")


def sala_con_control():
    """La app abre una sala y un control entra desde fuera."""
    ir_al_inicio()
    if not pulsar("Crear sala", deslizar=True):
        return
    for _ in range(10):
        adb("shell", "input", "swipe", "360", "500", "360", "1400", "150")
    time.sleep(2)
    codigo = leer_pantalla(r'text="Código (\d{4})"')
    comprobar(codigo is not None, "la sala muestra su código")
    foto("11-sala")
    if not codigo:
        return
    adb("forward", "tcp:47801", "tcp:47801")
    c = Control("127.0.0.1", 47801, codigo)
    comprobar(c.respuesta[:2] == ["OK", "1"], f"un control entra a la sala ({c.respuesta})")
    time.sleep(2)
    antes = foto("12-jugador-dentro")
    c.pulsar(32)  # abajo y arriba: queda marcada la primera consola
    c.pulsar(16)
    c.pulsar(256)
    time.sleep(2)
    c.pulsar(256)  # y dentro, el primer juego
    time.sleep(4)
    juego = foto("13-juego-con-control")
    comprobar(distinta(antes, juego), "la pantalla cambia al pulsar A")
    comprobar(buscar("Thwaite", 3) is not None, "el control de la sala abre el primer juego")
    c.enviar("M")
    time.sleep(1.5)
    foto("14-menu-desde-el-control")
    comprobar(buscar("En pausa") is not None, "el control abre el menú")
    pulsar("Salir al inicio")
    c.cerrar()
    viva("sala")


def como_control():
    """La app es el control de una sala que está fuera del teléfono."""
    falsa = SalaFalsa(47850)
    adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW",
        "-d", "'arcadelia://sala?h=10.0.2.2&p=47850&c=1234'", APP)
    time.sleep(6)
    foto("15-como-control")
    comprobar(falsa.saludo is not None and falsa.saludo[1] == "1234", "la app se conecta como control")
    tocar(598, 669, 900)  # botón A, según Disposicion en vertical
    time.sleep(1)
    comprobar(256 in falsa.botones, "el botón A llega a la sala")
    comprobar(falsa.botones[-1:] == [0], "al soltar llega el cero")
    viva("como control")


def juegos_propios():
    """Juegos de otras consolas copiados a la carpeta de la app: aparecen en el inicio y se abren."""
    if adb("shell", "getprop", "ro.build.version.sdk").strip() == b"30":
        # Android 11 no deja que la app vea lo que «adb push» deja en su carpeta.
        anotar("juegos copiados: no se pueden simular en este Android")
        return
    destino = f"/sdcard/Android/data/{APP}/files/juegos"
    adb("shell", "am", "force-stop", APP)
    adb("shell", "mkdir", "-p", destino)
    for origen, nombre, titulo in (("dmg-acid2.gb", "cara.gb", "cara"), ("hello.gba", "hola.gba", "hola")):
        adb("shell", "rm", "-f", f"{destino}/*")
        adb("push", f"motor/pruebas/roms/{origen}", f"{destino}/{nombre}")
        adb("shell", "am", "force-stop", APP)
        abrir_app()
        pulsar("Game Boy" if nombre.endswith(".gb") else "Game Boy Advance", deslizar=True)
        p = buscar(titulo, 2)
        for _ in range(8):
            if p:
                break
            adb("shell", "input", "swipe", "360", "1200", "360", "500", "300")
            p = buscar(titulo, 1)
        comprobar(p is not None, f"el juego copiado aparece ({nombre})")
        foto(f"15b-mis-juegos-{titulo}")
        if p and pulsar("Jugar", deslizar=True):
            time.sleep(4)
            im = foto(f"15c-juego-{titulo}")
            comprobar(len(set(im.crop((0, 110, 720, 600)).getdata())) > 1, f"se ve el juego de {nombre.split('.')[1].upper()}")
            viva(nombre)
            tocar(51, 51)
            time.sleep(1.5)
            pulsar("Salir al inicio")
    # Carátula y datos de verdad (con los certificados de este Android). Dependen de sitios ajenos.
    metal = "Metal Slug - Super Vehicle-001.neo"
    local = os.path.join(tempfile.mkdtemp(), "metal.neo")
    open(local, "wb").write(b"prueba")
    adb("shell", "rm", "-f", f"{destino}/*")
    adb("push", local, f"{destino}/metal.neo")
    adb("shell", "mv", f"{destino}/metal.neo", f"'{destino}/{metal}'")
    adb("shell", "am", "force-stop", APP)
    abrir_app()
    pulsar("Neo Geo", deslizar=True)
    time.sleep(25)
    foto("15d-ficha")
    anotar(f"ficha: {'con datos' if any('nazca' in t for t in textos()) else 'sin datos'}")
    ir_al_inicio()
    adb("shell", "rm", "-f", f"{destino}/*")


def textos():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    xml = adb("shell", "cat", "/sdcard/ui.xml").decode("utf8", "replace")
    r = {}
    for t, *b in re.findall(r'text="([^"]+)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml):
        x1, y1, x2, y2 = map(int, b)
        r.setdefault(t.lower(), ((x1 + x2) // 2, (y1 + y2) // 2))
    return r


def actualizacion():
    """Una versión antigua encuentra la nueva, la descarga y se actualiza sin perder las partidas."""
    version = version_actual()
    carpeta = tempfile.mkdtemp()
    shutil.copy(apk, f"{carpeta}/Arcadelia-Android.apk")
    escribir(version, "docs/NOVEDADES.md", carpeta)
    shutil.copy("complementos-listos/fbneo-Android-x86_64.so", carpeta)
    escribir_complementos(version, carpeta)
    fuente = Publicaciones(carpeta, 8765)

    adb("uninstall", APP)
    comprobar(b"Success" in adb("install", viejo), "se instala la versión antigua")
    abrir_app()
    comprobar(buscar(f"Nueva versión {version}", 15) is not None, "avisa que hay una versión nueva")
    foto("16-hay-version-nueva")
    # El complemento de Neo Geo: se descarga, se comprueba y este Android lo carga.
    pulsar("Neo Geo", deslizar=True)
    pulsar("Descargar complemento", deslizar=True)
    comprobar(leer_pantalla(r'text="[^"]*(Complemento instalado)"', 6) is not None, "descarga y carga el complemento de Neo Geo")
    foto("16b-complemento")
    ir_al_inicio()
    pulsar("NES", deslizar=True)
    pulsar("Jugar aquí", deslizar=True)  # deja una partida guardada
    time.sleep(3)
    adb("shell", "input", "keyevent", "KEYCODE_BACK")
    time.sleep(1.5)
    pulsar("Salir al inicio")
    ir_al_inicio()
    boton = next((p for t, p in textos().items() if t.startswith("actualizar (")), None)
    comprobar(boton is not None, "ofrece actualizar")
    if not boton:
        return
    tocar(*boton)

    # Desde aquí manda Android: pide el permiso la primera vez y confirma la instalación.
    pasos, listo, nada = [], False, 0
    for _ in range(50):
        t = textos()
        paso = next((o for o in ("open", "ok", "update", "install", "next", "allow from this source",
                                 "unknown sources", "settings") if o in t), None)
        nada = 0 if paso else nada + 1
        if nada >= 3 and "instalar" in t:  # Android 6: tras dar el permiso se vuelve a la app
            paso, nada = "instalar", 0
        elif nada >= 3 and pasos[-1:] == ["settings"]:  # la opción está más abajo en Ajustes
            adb("shell", "input", "swipe", "360", "1200", "360", "600", "300")
        if paso and (pasos[-1:] != [paso] or paso == "next"):
            pasos.append(paso)
            foto(f"{16 + len(pasos)}-{paso.split()[0]}")
            tocar(*t[paso])
            if paso == "open":
                listo = True
                break
            if paso.startswith("allow") or paso == "ok":
                # Android 15 muestra la confirmación de inmediato; los anteriores, al volver atrás.
                time.sleep(4)
                if not {"update", "install"} & set(textos()):
                    adb("shell", "input", "keyevent", "KEYCODE_BACK")
        time.sleep(1.5)
    anotar(f"pasos en Android: {pasos}; pedidos: {fuente.pedidos}")
    comprobar(listo, "Android instala la actualización")
    if not listo:
        foto("30-atascada")
    time.sleep(6)
    puesta = re.search(r"versionName=(\S+)", adb("shell", "dumpsys", "package", APP).decode())
    comprobar(puesta is not None and puesta.group(1) == version, f"queda la versión {version}")
    viva("ya actualizada")
    foto("31-actualizada")
    pulsar("NES", deslizar=True)
    comprobar(buscar("Continuar", 3) is not None or leer_pantalla(r'text="(Continuar)"', 3) is not None, "la partida sigue ahí")
    comprobar(buscar(f"Nueva versión {version}", 1) is None, "ya no ofrece actualizar")
    dijo = re.findall(r"Versión \S+: .*", adb("logcat", "-d", "-s", "System.out").decode("utf8", "replace"))
    anotar("la app dijo: " + " | ".join(dijo[-3:]))
    # Los Android antiguos traen certificados viejos: hay que ver que lleguen a GitHub de verdad.
    comprobar(any(re.search(rf"{re.escape(version)}: (al día|hay una nueva)", d) for d in dijo), "la app busca versiones en GitHub")


try:
    recorrido()
except Exception:
    # Que quede escrito en qué paso se cortó.
    anotar(traceback.format_exc())
    fallos.append("la prueba se interrumpió")

registro = adb("logcat", "-d").decode("utf8", "replace")
graves = [l for l in registro.splitlines() if re.search(r"FATAL|Fatal signal|AndroidRuntime|Abort message|UnsatisfiedLink", l)]
open(f"{fotos}/registro.txt", "w").write("\n".join(graves + ["---"] + [l for l in registro.splitlines() if "arcadelia" in l.lower()][-200:]))
comprobar(not any(re.search(r"FATAL EXCEPTION|Fatal signal", l) for l in graves), "sin caídas en el registro")
anotar(f"{len(fallos)} fallos")
sys.exit(1 if fallos else 0)
