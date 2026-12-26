"""Juega en la app de computador con controles de Xbox simulados a nivel de sistema.

Uso: prueba_joystick.py PROGRAMA FOTOS
La app no sabe que son simulados: en Linux los crea uinput y en Windows el controlador ViGEm.
"""
import gc, os, re, subprocess, sys, threading, time, traceback
import vgamepad as vg
from PIL import Image, ImageChops
from control import Control

programa, fotos = map(os.path.abspath, sys.argv[1:3])
os.makedirs(fotos, exist_ok=True)
sys.stdout.reconfigure(encoding="utf8", errors="replace")
WINDOWS = os.name == "nt"
B = vg.XUSB_BUTTON
salida, fallos = [], []


def comprobar(bien, que):
    print(("bien  " if bien else "FALLA ") + que, flush=True)
    if not bien:
        fallos.append(que)
    return bien


def texto():
    return "".join(salida)


def esperar(que, segundos=15):
    fin = time.time() + segundos
    while time.time() < fin:
        if que():
            return True
        time.sleep(0.2)
    return bool(que())


def foto(nombre):
    ruta = f"{fotos}/joystick-{nombre}.png"
    if WINDOWS:
        from PIL import ImageGrab
        ImageGrab.grab().save(ruta)
    else:
        subprocess.run(["import", "-window", "root", ruta], check=True)
    # Sin la barra de tareas ni el reloj.
    im = Image.open(ruta).convert("RGB")
    return im.crop((0, 0, im.width, im.height - 60))


def distinta(a, b):
    """Cambió una parte apreciable de la pantalla, no solo una animación pequeña."""
    d = ImageChops.difference(a, b).convert("L").point(lambda v: 255 if v > 40 else 0)
    return d.histogram()[255] / (d.width * d.height) > 0.02


def al_frente():
    if not WINDOWS:
        return
    import ctypes
    u = ctypes.windll.user32
    v = u.FindWindowW(None, "Arcadelia")
    u.keybd_event(0x12, 0, 0, 0)  # Windows solo deja pasar al frente tras una tecla
    u.SetForegroundWindow(v)
    u.keybd_event(0x12, 0, 2, 0)
    time.sleep(1)
    comprobar(v != 0 and u.GetForegroundWindow() == v, "la ventana queda al frente")


def pulsar(mando, *botones, espera=1.0):
    for b in botones:
        mando.press_button(b)
    mando.update()
    time.sleep(0.12)
    for b in botones:
        mando.release_button(b)
    mando.update()
    time.sleep(espera)


app = subprocess.Popen([programa], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                       env={**os.environ, "SKIKO_RENDER_API": "SOFTWARE"})
threading.Thread(target=lambda: salida.extend(l.decode("utf8", "replace") for l in iter(app.stdout.readline, b"")), daemon=True).start()
try:
    comprobar(esperar(lambda: "Sala: http" in texto(), 60), "la app abre")
    sala = re.search(r"Sala: http://[\d.]+:(\d+)/\?c=(\d{4})", texto())
    time.sleep(6)
    al_frente()
    inicio = foto("01-inicio")

    uno = vg.VX360Gamepad()
    comprobar(esperar(lambda: " conectado" in texto()), "descubre el joystick al conectarlo")
    time.sleep(1)
    foto("02-conectado")
    pulsar(uno, B.XUSB_GAMEPAD_A, espera=0.7)  # abajo: confirma
    comprobar(esperar(lambda: "es el jugador 1" in texto(), 5), "al apretar es el jugador 1")
    time.sleep(3)
    juego = foto("03-juego")
    comprobar(distinta(inicio, juego), "abre un juego")
    pulsar(uno, B.XUSB_GAMEPAD_START, espera=2)
    pulsar(uno, B.XUSB_GAMEPAD_START, espera=2)
    jugando = foto("04-jugando")
    comprobar(distinta(juego, jugando), "Start mueve el juego")

    c = Control("127.0.0.1", int(sala.group(1)), sala.group(2), "Robot")
    comprobar(c.respuesta[:2] == ["OK", "2"], f"un teléfono entra como jugador 2 ({c.respuesta})")
    time.sleep(3)

    antes = foto("05-antes-del-menu")
    pulsar(uno, B.XUSB_GAMEPAD_START, B.XUSB_GAMEPAD_BACK)
    menu = foto("06-menu")
    comprobar(distinta(antes, menu), "Start y Select juntos abren el menú")
    uno.left_joystick_float(0, -1.0)  # abajo con la palanca
    uno.update()
    time.sleep(0.2)
    uno.left_joystick_float(0, 0)
    uno.update()
    time.sleep(0.8)
    foto("07-menu-abajo")
    pulsar(uno, B.XUSB_GAMEPAD_A)  # Guardar partida
    foto("08-guardada")
    carpeta = os.path.join(os.environ["APPDATA"], "Arcadelia") if WINDOWS else os.path.expanduser("~/.arcadelia")
    comprobar(os.path.exists(os.path.join(carpeta, "partidas", "thwaite.estado")), "la palanca baja y A elige: guarda la partida")

    dos = vg.VX360Gamepad()
    comprobar(esperar(lambda: texto().count(" conectado") == 2), "descubre un segundo joystick")
    c.cerrar()
    time.sleep(2)
    pulsar(dos, B.XUSB_GAMEPAD_B)  # cierra el menú que se abrió al salir el teléfono
    comprobar(esperar(lambda: "es el jugador 2" in texto(), 5), "toma el puesto que dejó el teléfono")
    foto("09-dos-joysticks")

    antes = foto("10-antes-de-desconectar")
    del uno
    gc.collect()
    comprobar(esperar(lambda: "se desconect" in texto()), "nota que se desconectó")
    time.sleep(1)
    comprobar(distinta(antes, foto("11-desconectado")), "queda en pausa")
    for _ in range(5):
        pulsar(dos, B.XUSB_GAMEPAD_DPAD_DOWN, espera=0.3)
    pulsar(dos, B.XUSB_GAMEPAD_A, espera=2)
    foto("12-al-inicio")
    comprobar(app.poll() is None, "la app sigue abierta")
except Exception:
    print(traceback.format_exc())
    fallos.append("la prueba se interrumpió")
    try:
        foto("fallo")
    except Exception:
        pass
finally:
    if WINDOWS:
        subprocess.run(["taskkill", "/F", "/T", "/PID", str(app.pid)], capture_output=True)
    else:
        app.kill()
    time.sleep(1)
    print(texto()[-3000:])
print(f"{len(fallos)} fallos", flush=True)
os._exit(1 if fallos else 0)
