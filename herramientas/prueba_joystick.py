"""Juega en la app de computador con controles de Xbox y PlayStation simulados a nivel de sistema.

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


def cambio(a, b):
    """Qué parte de la pantalla cambió. El cielo del inicio se mueve siempre un poco."""
    d = ImageChops.difference(a, b).convert("L").point(lambda v: 255 if v > 40 else 0)
    return d.histogram()[255] / (d.width * d.height)


def distinta(a, b):
    return cambio(a, b) > 0.02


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


def raton(x, y, pulsar=None):
    """Mueve el ratón de verdad. pulsar: True lo aprieta, False lo suelta."""
    if WINDOWS:
        import ctypes
        from ctypes import wintypes
        u, p = ctypes.windll.user32, wintypes.POINT()
        ancho, alto = u.GetSystemMetrics(0), u.GetSystemMetrics(1)
        u.GetCursorPos(ctypes.byref(p))
        # En varios pasos, como una mano: un salto único puede no avisarle nada a la ventana.
        for n in range(1, 9):
            px, py = p.x + (x - p.x) * n // 8, p.y + (y - p.y) * n // 8
            u.mouse_event(0x8001, px * 65535 // (ancho - 1), py * 65535 // (alto - 1), 0, 0)
            time.sleep(0.03)
        if pulsar is not None:
            u.mouse_event(2 if pulsar else 4, 0, 0, 0, 0)
        u.GetCursorPos(ctypes.byref(p))
        print(f"ratón pedido {x},{y}: queda en {p.x},{p.y}; ventana {ventana()}; pantalla {ancho}x{alto}", flush=True)
    else:
        subprocess.run(["xdotool", "mousemove", str(x), str(y)], check=True)
        if pulsar is not None:
            subprocess.run(["xdotool", "mousedown" if pulsar else "mouseup", "1"], check=True)
    time.sleep(0.3)


def ventana():
    """Posición y tamaño de la ventana: (x, y, ancho, alto)."""
    if WINDOWS:
        import ctypes
        from ctypes import wintypes
        u, r = ctypes.windll.user32, wintypes.RECT()
        u.GetWindowRect(u.FindWindowW(None, "Arcadelia"), ctypes.byref(r))
        return r.left, r.top, r.right - r.left, r.bottom - r.top
    v = subprocess.run(["xdotool", "search", "--onlyvisible", "--name", "^Arcadelia$"],
                       capture_output=True, text=True, check=True).stdout.split()[-1]
    g = subprocess.run(["xdotool", "getwindowgeometry", "--shell", v], capture_output=True, text=True, check=True).stdout
    d = dict(linea.split("=") for linea in g.split())
    return tuple(int(d[k]) for k in ("X", "Y", "WIDTH", "HEIGHT"))


class Xbox:
    def __init__(self):
        self.m, b = vg.VX360Gamepad(), vg.XUSB_BUTTON
        self.botones = {"sur": b.XUSB_GAMEPAD_A, "este": b.XUSB_GAMEPAD_B, "start": b.XUSB_GAMEPAD_START,
                        "select": b.XUSB_GAMEPAD_BACK, "l1": b.XUSB_GAMEPAD_LEFT_SHOULDER,
                        "oeste": b.XUSB_GAMEPAD_X, "norte": b.XUSB_GAMEPAD_Y, "l3": b.XUSB_GAMEPAD_LEFT_THUMB, "r3": b.XUSB_GAMEPAD_RIGHT_THUMB, "r1": b.XUSB_GAMEPAD_RIGHT_SHOULDER, "abajo": b.XUSB_GAMEPAD_DPAD_DOWN,
                        "arriba": b.XUSB_GAMEPAD_DPAD_UP, "izquierda": b.XUSB_GAMEPAD_DPAD_LEFT, "derecha": b.XUSB_GAMEPAD_DPAD_RIGHT}
        self.hacia_abajo = -1.0

    def boton(self, cual, baja):
        (self.m.press_button if baja else self.m.release_button)(self.botones[cual])


class Play4:
    def __init__(self):
        self.m, b = vg.VDS4Gamepad(), vg.DS4_BUTTONS
        self.botones = {"sur": b.DS4_BUTTON_CROSS, "este": b.DS4_BUTTON_CIRCLE, "start": b.DS4_BUTTON_OPTIONS,
                        "select": b.DS4_BUTTON_SHARE, "l1": b.DS4_BUTTON_SHOULDER_LEFT, "r1": b.DS4_BUTTON_SHOULDER_RIGHT,
                        "oeste": b.DS4_BUTTON_SQUARE, "norte": b.DS4_BUTTON_TRIANGLE, "l3": b.DS4_BUTTON_THUMB_LEFT, "r3": b.DS4_BUTTON_THUMB_RIGHT}
        self.hacia_abajo = 1.0

    def boton(self, cual, baja):
        d = vg.DS4_DPAD_DIRECTIONS
        cruz = {"arriba": d.DS4_BUTTON_DPAD_NORTH, "abajo": d.DS4_BUTTON_DPAD_SOUTH,
                "izquierda": d.DS4_BUTTON_DPAD_WEST, "derecha": d.DS4_BUTTON_DPAD_EAST}
        if cual in cruz:
            self.m.directional_pad(cruz[cual] if baja else d.DS4_BUTTON_DPAD_NONE)
        else:
            (self.m.press_button if baja else self.m.release_button)(self.botones[cual])


def pulsar(mando, *botones, espera=1.0):
    for baja in (True, False):
        for b in botones:
            mando.boton(b, baja)
        mando.m.update()
        time.sleep(0.12)
    time.sleep(espera)


def mantener(mando, boton, segundos):
    mando.boton(boton, True)
    mando.m.update()
    time.sleep(segundos)
    mando.boton(boton, False)
    mando.m.update()
    time.sleep(1)


def palanca(mando, x, y):
    for a, b in ((x, y * mando.hacia_abajo), (0.0, 0.0)):
        mando.m.left_joystick_float(a, b)
        mando.m.update()
        time.sleep(0.25)
    time.sleep(0.6)


app = subprocess.Popen([programa], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                       env={**os.environ, "SKIKO_RENDER_API": "SOFTWARE"})
threading.Thread(target=lambda: salida.extend(l.decode("utf8", "replace") for l in iter(app.stdout.readline, b"")), daemon=True).start()
try:
    comprobar(esperar(lambda: "Sala: http" in texto(), 60), "la app abre")
    sala = re.search(r"Sala: http://[\d.]+:(\d+)/\?c=(\d{4})", texto())
    time.sleep(6)
    al_frente()
    inicio = foto("01-inicio")

    uno = Play4() if WINDOWS else Xbox()  # el Windows de las pruebas es Server, sin controlador de Xbox
    comprobar(esperar(lambda: " conectado" in texto()), "descubre el joystick al conectarlo")
    time.sleep(1)
    foto("02-conectado")
    pulsar(uno, "sur", espera=1.5)  # abajo: confirma la consola NES
    pulsar(uno, "sur", espera=0.7)  # y dentro, el primer juego
    comprobar(esperar(lambda: "es el jugador 1" in texto(), 5), "al apretar es el jugador 1")
    time.sleep(3)
    juego = foto("03-juego")
    comprobar(distinta(inicio, juego), "abre un juego")
    pulsar(uno, "start", espera=2)
    jugando = foto("04-jugando")
    comprobar(distinta(juego, jugando), "Start mueve el juego")

    c = Control("127.0.0.1", int(sala.group(1)), sala.group(2), "Robot")
    comprobar(c.respuesta[:2] == ["OK", "2"], f"un teléfono entra como jugador 2 ({c.respuesta})")
    time.sleep(3)
    titulo = foto("04b-titulo")
    c.pulsar(8)  # el juego solo mira el Start del primer mando
    time.sleep(2)
    comprobar(distinta(titulo, foto("04c-start-del-dos")), "Start del jugador 2 también mueve el juego")

    antes = foto("05-antes-del-menu")
    pulsar(uno, "start", "select")
    menu = foto("06-menu")
    comprobar(distinta(antes, menu), "Start y Select juntos abren el menú")
    palanca(uno, 1.0, 0.0)  # «Guardar partida» está al lado
    foto("07-menu-al-lado")
    pulsar(uno, "sur")  # Guardar partida
    foto("08-guardada")
    carpeta = os.path.join(os.environ["APPDATA"], "Arcadelia") if WINDOWS else os.path.expanduser("~/.arcadelia")
    comprobar(os.path.exists(os.path.join(carpeta, "partidas", "thwaite.estado")), "la palanca elige y A confirma: guarda la partida")

    dos = Play4()
    comprobar(esperar(lambda: texto().count(" conectado") == 2), "descubre un segundo joystick")
    c.cerrar()
    time.sleep(2)
    pulsar(dos, "este")  # cierra el menú que se abrió al salir el teléfono
    comprobar(esperar(lambda: "es el jugador 2" in texto(), 5), "toma el puesto que dejó el teléfono")
    foto("09-dos-joysticks")

    antes = foto("10-antes-de-desconectar")
    del uno
    gc.collect()
    comprobar(esperar(lambda: "se desconect" in texto()), "nota que se desconectó")
    time.sleep(1)
    comprobar(distinta(antes, foto("11-desconectado")), "queda en pausa")
    palanca(dos, 1.0, 0.0)
    for _ in range(2):  # dos filas más abajo, «Salir al inicio»
        pulsar(dos, "abajo", espera=0.3)
    pulsar(dos, "sur", espera=2)
    foto("12-al-inicio")
    comprobar(os.path.exists(os.path.join(carpeta, "partidas", "thwaite.auto")), "la cruz baja por el menú y sale al inicio")

    # Opciones: probar el joystick y asignar sus botones.
    def preferencias():
        return open(os.path.join(carpeta, "preferencias"), encoding="utf8", errors="replace").read()
    pulsar(dos, "este", espera=1.5)  # de los juegos de NES vuelve a las consolas
    inicio = foto("13-inicio")
    pulsar(dos, "arriba", espera=0.5)
    pulsar(dos, "sur")
    opciones = foto("14-opciones")
    abre = cambio(inicio, opciones)
    comprobar(abre > 0.12, f"abre Opciones con el joystick ({abre:.3f})")
    pulsar(dos, "sur")
    foto("15-controles")
    pulsar(dos, "sur")
    foto("16-joystick")
    pulsar(dos, "abajo", espera=0.5)
    pulsar(dos, "sur")
    dos.boton("este", True)
    dos.m.update()
    time.sleep(1)
    foto("17-probando")
    dos.boton("este", False)
    dos.m.update()
    time.sleep(0.5)
    mantener(dos, "este", 2.6)  # mantener cualquiera sale de la prueba
    foto("18-despues-de-probar")
    pulsar(dos, "abajo", espera=0.5)
    pulsar(dos, "sur")
    for n, b in enumerate(["arriba", "abajo", "izquierda", "derecha", "este", "este", "sur", "oeste", "norte", "r3", "l3", "select", "start", "l1", "r1"]):
        if n == 5:
            foto("19-asignando")
        pulsar(dos, b, espera=0.5)  # el segundo «este» se rechaza: ya es A
    time.sleep(1)
    foto("20-asignado")
    guardado = re.search(r"mando.*?=(.*)", preferencias())
    comprobar(guardado is not None and all(d in guardado.group(1) for d in ("ARRIBA", "DERECHA", "A\\=", "B\\=", "START", "MENU", "PANTALLA")), f"guarda la asignación ({guardado and guardado.group(0)})")
    for _ in range(3):
        pulsar(dos, "sur", espera=0.6)  # ahora es B: vuelve
    de_vuelta = cambio(inicio, foto("21-de-vuelta"))
    comprobar(de_vuelta < 0.12, f"B vuelve al inicio ({de_vuelta:.3f})")
    palanca(dos, 0.0, 1.0)  # la cruz quedó asignada a mano y la palanca igual mueve
    pulsar(dos, "este", espera=2)  # ahora es A: entra a NES
    pulsar(dos, "este", espera=3)  # y continúa la partida
    juego = foto("22-juega-con-lo-asignado")
    comprobar(distinta(inicio, juego) and distinta(opciones, juego), "la palanca baja y A abre el juego")
    mantener(dos, "start", 1.4)
    menu = foto("23-start-mantenido")
    comprobar(distinta(juego, menu), "mantener Start abre el menú")
    pulsar(dos, "l1")
    comprobar(distinta(menu, foto("24-boton-de-menu")), "el botón asignado cierra el menú")
    completa = foto("25-completa")
    pulsar(dos, "r1", espera=3)
    comprobar('completa=no' in preferencias() and cambio(completa, foto("26-en-ventana")) > 0.05, "R saca la pantalla completa")
    pulsar(dos, "r1", espera=3)
    comprobar('completa=si' in preferencias() and cambio(completa, foto("27-completa-otra-vez")) < 0.3, "R la vuelve a poner")

    # El ratón: el botón de la esquina saca la pantalla completa, y la ventana se arrastra.
    x, y, ancho, alto = ventana()
    for lado, nombre in ((x + 40, "28-esquina-izquierda"), (x + ancho - 40, "29-esquina-derecha")):
        raton(x + ancho // 2, y + alto // 2)
        antes = foto(nombre + "-antes")
        raton(lado, y + 40)
        time.sleep(1)
        x0 = x + 16 if "izquierda" in nombre else x + ancho - 254
        sitio = (x0, y + 74, x0 + 238, y + 114)  # donde va el botón
        comprobar(cambio(antes.crop(sitio), foto(nombre).crop(sitio)) > 0.04, f"aparece el botón para salir de pantalla completa ({nombre})")
    raton(x + ancho - 130, y + 94)
    raton(x + ancho - 130, y + 94, True)
    raton(x + ancho - 130, y + 94, False)
    time.sleep(3)
    comprobar('completa=no' in preferencias(), "el botón de la esquina saca la pantalla completa")
    pantalla = (ancho, alto)  # la de la pantalla completa
    x, y, ancho, alto = ventana()
    comprobar(ancho <= pantalla[0] * 0.8 and alto <= pantalla[1] * 0.8, f"la ventana queda restaurada, no maximizada ({ancho}x{alto})")
    comprobar(abs(x + ancho / 2 - pantalla[0] / 2) < 30 and abs(y + alto / 2 - pantalla[1] / 2) < 60, f"la ventana queda centrada ({x},{y})")
    agarre = (x + ancho // 2, y + 18)
    raton(*agarre)
    raton(*agarre, True)
    for paso in range(1, 7):
        raton(agarre[0] - paso * 10, agarre[1] + paso * 8)
    raton(agarre[0] - 60, agarre[1] + 48, False)
    time.sleep(2)
    nx, ny = ventana()[:2]
    foto("30-movida")
    comprobar(abs(nx - (x - 60)) < 12 and abs(ny - (y + 48)) < 12, f"la ventana se arrastra desde su barra ({x},{y} a {nx},{ny})")
    raton(nx + ancho // 2, ny + 300)
    pulsar(dos, "r1", espera=3)  # como estaba, para la siguiente vuelta
    comprobar('completa=si' in preferencias(), "vuelve a pantalla completa")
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
