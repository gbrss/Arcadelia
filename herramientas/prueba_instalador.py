"""Instala Arcadelia con el instalador (MSI o .deb) y comprueba que se actualiza con él.

Uso: prueba_instalador.py INSTALADOR_ANTIGUO INSTALADOR_NUEVO FOTOS
El antiguo se arma como versión 0.0.9, que busca versiones en http://127.0.0.1:8765.
"""
import glob, os, re, shutil, socket, subprocess, sys, tempfile, threading, time, traceback
import psutil
from control import Control
from ficha_version import PAQUETES, escribir, version_actual
from publicaciones import Publicaciones

viejo, nuevo, fotos = map(os.path.abspath, sys.argv[1:4])
os.makedirs(fotos, exist_ok=True)
sys.stdout.reconfigure(encoding="utf8", errors="replace")
WINDOWS = os.name == "nt"
VERSION = version_actual()
if WINDOWS:
    BASE = os.path.join(os.environ["APPDATA"], "Arcadelia")
    RAIZ = os.path.join(os.environ["LOCALAPPDATA"], "Arcadelia")
    LANZADOR, CFG = os.path.join(RAIZ, "Arcadelia.exe"), os.path.join(RAIZ, "app", "Arcadelia.cfg")
else:
    BASE = os.path.expanduser("~/.arcadelia")
    RAIZ = "/opt/arcadelia"
    LANZADOR, CFG = RAIZ + "/bin/Arcadelia", RAIZ + "/lib/app/Arcadelia.cfg"
fallos = []


def comprobar(bien, que):
    print(("bien  " if bien else "FALLA ") + que, flush=True)
    if not bien:
        fallos.append(que)
    return bien


def esperar(que, segundos, cada=0.5):
    fin = time.time() + segundos
    while time.time() < fin:
        r = que()
        if r:
            return r
        time.sleep(cada)
    return que()


def foto(nombre):
    ruta = f"{fotos}/{nombre}.png"
    try:
        if WINDOWS:
            from PIL import ImageGrab
            ImageGrab.grab().save(ruta)
        else:
            subprocess.run(["import", "-window", "root", ruta], check=True)
    except Exception as e:
        print("sin foto:", e)


def version_puesta():
    try:
        return re.search(r"-Darcadelia\.version=(\S+)", open(CFG, encoding="utf8").read()).group(1)
    except (OSError, AttributeError):
        return None


def abiertos():
    base, r = os.path.realpath(RAIZ).lower() + os.sep, []
    for n in psutil.pids():
        # Un Process nuevo cada vez: psutil recuerda el programa, y el que la vuelve a abrir
        # parte siendo «sh» y después pasa a ser Arcadelia con el mismo número.
        try:
            p = psutil.Process(n)
            if os.path.realpath(p.exe()).lower().startswith(base):
                r.append(p)
        except (psutil.Error, OSError):
            pass
    return r


def sala_responde():
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
        s.settimeout(1)
        try:
            s.sendto(b"ARCA?1", ("127.0.0.1", 47800))
            return s.recv(200).startswith(b"ARCA!1")
        except OSError:
            return False


def probar():
    if WINDOWS:
        r = subprocess.run(["msiexec", "/i", viejo, "/qn", "/norestart"])
    else:
        r = subprocess.run(["sudo", "apt-get", "install", "-y", "-qq", viejo])
    comprobar(r.returncode == 0, f"el instalador instala ({r.returncode})")
    comprobar(os.path.isfile(LANZADOR) and version_puesta() == "0.0.9", f"queda en {RAIZ}")
    if WINDOWS:
        menu = glob.glob(os.path.join(os.environ["APPDATA"], "Microsoft", "Windows", "Start Menu", "**", "Arcadelia*.lnk"), recursive=True)
        comprobar(bool(menu), "queda en el menú Inicio")
    else:
        # El sistema elige entre sus dos carpetas de aplicaciones.
        menu = glob.glob("/usr/share/applications/*rcadelia*.desktop") + glob.glob("/usr/local/share/applications/*rcadelia*.desktop")
        comprobar(bool(menu), f"queda en el menú de aplicaciones ({menu})")

    carpeta = tempfile.mkdtemp()
    shutil.copy(nuevo, os.path.join(carpeta, PAQUETES["Windows-msi" if WINDOWS else "Linux-deb"]))
    escribir(VERSION, "docs/NOVEDADES.md", carpeta)
    Publicaciones(carpeta, 8765)
    os.makedirs(os.path.join(BASE, "partidas"), exist_ok=True)
    partida = os.path.join(BASE, "partidas", "prueba.estado")
    open(partida, "w").write("mi partida")

    salida = []
    p = subprocess.Popen([LANZADOR], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                         env={**os.environ, "SKIKO_RENDER_API": "SOFTWARE"})
    threading.Thread(target=lambda: salida.extend(l.decode("utf8", "replace") for l in iter(p.stdout.readline, b"")), daemon=True).start()
    texto = lambda: "".join(salida)
    sala = esperar(lambda: re.search(r"Sala: http://[\d.]+:(\d+)/\?c=(\d{4})", texto()), 60)
    comprobar(bool(sala), "la versión instalada abre")
    comprobar(bool(esperar(lambda: "hay una nueva, " + VERSION in texto(), 30)), "encuentra la versión nueva")
    c = Control("127.0.0.1", int(sala.group(1)), sala.group(2))
    time.sleep(2)
    c.pulsar(16)  # arriba: la tarjeta de actualización
    time.sleep(1)
    foto("instalada-1-aviso")
    c.pulsar(256)
    listo = lambda: glob.glob(os.path.join(glob.escape(BASE), "version", VERSION + "-*")) and not glob.glob(os.path.join(glob.escape(BASE), "version", "*.parte"))
    comprobar(bool(esperar(listo, 90)), "termina la descarga")
    time.sleep(2)
    foto("instalada-2-lista")
    try:
        c.pulsar(256)
    except OSError:
        pass  # la app ya se cerró para instalar, con el botón todavía apretado
    if not comprobar(bool(esperar(lambda: p.poll() is not None, 120, 0.2)), "la versión antigua se cierra"):
        print(texto()[-3000:])
    c.cerrar()
    foto("instalada-3-instalando")
    comprobar(bool(esperar(lambda: version_puesta() == VERSION, 180)), f"el instalador deja la versión nueva ({version_puesta()})")
    comprobar(bool(esperar(abiertos, 90)), "se vuelve a abrir sola")
    comprobar(bool(esperar(sala_responde, 60)), "la versión nueva abre su sala")
    time.sleep(3)
    foto("instalada-4-nueva")
    comprobar(open(partida).read() == "mi partida", "las partidas siguen")
    os.remove(partida)


try:
    probar()
except Exception:
    print(traceback.format_exc())
    fallos.append("la prueba se interrumpió")
    foto("instalada-fallo")
for x in abiertos():
    try:
        x.kill()
    except psutil.Error:
        pass
print(f"{len(fallos)} fallos")
sys.stdout.flush()
os._exit(1 if fallos else 0)
