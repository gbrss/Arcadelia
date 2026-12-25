"""Usa la app en un Android emulado como lo haría una persona y saca fotos de cada paso."""
import io, os, re, subprocess, sys, time, traceback
from PIL import Image, ImageChops

APP = "cl.kadmiel.arcadelia.prueba"
apk, fotos = sys.argv[1], sys.argv[2]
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
    for _ in range(3 if deslizar and not p else 0):
        adb("shell", "input", "swipe", "360", "1200", "360", "700", "300")
        p = buscar(texto, 2)
        if p:
            break
    comprobar(p is not None, f"aparece «{texto}»")
    if p:
        tocar(*p)
        time.sleep(2)
    return p is not None


def viva(donde):
    comprobar(adb("shell", "pidof", APP).strip() != b"", f"la app sigue abierta ({donde})")


def distinta(a, b, caja=None):
    if caja:
        a, b = a.crop(caja), b.crop(caja)
    return a.size != b.size or ImageChops.difference(a, b).getbbox() is not None


def recorrido():
    adb("logcat", "-c")
    comprobar(b"Success" in adb("install", "-r", apk), "se instala")
    adb("shell", "wm", "density", "280")  # como un teléfono de verdad
    adb("shell", "settings", "put", "secure", "immersive_mode_confirmations", "confirmed")
    # Los emuladores recién encendidos muestran avisos de apps del sistema que tardan.
    adb("shell", "settings", "put", "global", "hide_error_dialogs", "1")
    adb("shell", "am", "broadcast", "-a", "android.intent.action.CLOSE_SYSTEM_DIALOGS")
    time.sleep(20)
    p = buscar("Wait", 1)
    if p:
        tocar(*p)
    adb("shell", "am", "start", "-W", "-n", f"{APP}/cl.kadmiel.arcadelia.MainActivity")
    time.sleep(6)
    foto("01-inicio")
    viva("inicio")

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
