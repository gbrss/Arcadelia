"""Una Arcadelia antigua se actualiza sola en Windows o Linux, como lo haría una persona.

Uso: prueba_actualizar_pc.py CARPETA_DE_LA_APP PAQUETE FOTOS
Prueba también una descarga que se corta y una versión nueva que no funciona.
"""
import glob, os, re, shutil, socket, subprocess, sys, tempfile, threading, time, traceback, zipfile
import psutil
from control import Control
from ficha_version import escribir, version_actual
from publicaciones import Publicaciones

app, paquete, fotos = map(os.path.abspath, sys.argv[1:4])
os.makedirs(fotos, exist_ok=True)
sys.stdout.reconfigure(encoding="utf8", errors="replace")
WINDOWS = os.name == "nt"
VERSION = version_actual()
BASE = os.path.join(os.environ["APPDATA"], "Arcadelia") if WINDOWS else os.path.expanduser("~/.arcadelia")
LANZADOR = "Arcadelia.exe" if WINDOWS else "bin/Arcadelia"
CFG = "app/Arcadelia.cfg" if WINDOWS else "lib/app/Arcadelia.cfg"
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


def leer(ruta):
    return open(ruta, encoding="utf8", errors="replace").read()


def procesos(carpeta):
    """Los programas abiertos desde esa carpeta."""
    r, base = [], os.path.realpath(carpeta).lower() + os.sep
    for p in psutil.process_iter(["exe"]):
        if p.info["exe"] and os.path.realpath(p.info["exe"]).lower().startswith(base):
            r.append(p)
    return r


def sala_responde():
    with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
        s.settimeout(1)
        try:
            s.sendto(b"ARCA?1", ("127.0.0.1", 47800))
            return s.recv(200).startswith(b"ARCA!1")
        except OSError:
            return False


def puesta(raiz, puerto):
    """Deja una copia que se cree antigua y que busca versiones en este equipo."""
    os.makedirs(os.path.dirname(raiz))
    shutil.copytree(app, raiz, symlinks=True)
    cfg = os.path.join(raiz, CFG)
    texto = leer(cfg)
    nuevo = re.sub(r"(-Darcadelia\.version=)\S+", r"\g<1>0.0.9", texto)
    nuevo = re.sub(r"(-Darcadelia\.fuente=)\S+", rf"\g<1>http://127.0.0.1:{puerto}", nuevo)
    comprobar("version=0.0.9" in nuevo and f"127.0.0.1:{puerto}" in nuevo, "la copia antigua queda preparada")
    open(cfg, "w", encoding="utf8", newline="").write(nuevo)


def abrir(raiz):
    salida = []
    p = subprocess.Popen([os.path.join(raiz, LANZADOR)], stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                         cwd=raiz, env={**os.environ, "SKIKO_RENDER_API": "SOFTWARE"})

    def seguir():
        for linea in iter(p.stdout.readline, b""):
            salida.append(linea.decode("utf8", "replace"))
    threading.Thread(target=seguir, daemon=True).start()
    texto = lambda: "".join(salida)
    sala = esperar(lambda: re.search(r"Sala: http://[\d.]+:(\d+)/\?c=(\d{4})", texto()), 60)
    comprobar(bool(sala), "la versión antigua abre")
    comprobar(bool(esperar(lambda: "hay una nueva, " + VERSION in texto(), 30)), "encuentra la versión nueva")
    if not sala:
        raise RuntimeError(texto())
    c = Control("127.0.0.1", int(sala.group(1)), sala.group(2))
    comprobar(c.respuesta[:2] == ["OK", "1"], "entra un control")
    time.sleep(2)
    c.pulsar(16)  # arriba, desde la primera consola: la tarjeta de actualización
    time.sleep(1)
    return p, c, texto


def cerrar_todo(raiz):
    for p in procesos(raiz) + procesos(BASE):
        try:
            p.kill()
        except psutil.Error:
            pass
    time.sleep(1)


def se_actualiza(tmp):
    print("— Se actualiza, aunque la descarga se corte una vez")
    carpeta = os.path.join(tmp, "publicado")
    os.makedirs(carpeta)
    shutil.copy(paquete, carpeta)
    escribir(VERSION, "docs/NOVEDADES.md", carpeta)
    fuente = Publicaciones(carpeta, 8765, cortar_primera=True)
    raiz = os.path.join(tmp, "Juegos de Ñuñoa", "Arcadelia")  # espacios y letras con tilde
    puesta(raiz, 8765)
    open(os.path.join(raiz, "mis notas.txt"), "w", encoding="utf8").write("mías")
    os.makedirs(os.path.join(BASE, "partidas"), exist_ok=True)
    partida = os.path.join(BASE, "partidas", "prueba.estado")
    open(partida, "w").write("mi partida")

    p, c, texto = abrir(raiz)
    foto("actualizar-1-aviso")
    # Desde el botón del pie, que es donde se busca: tiene que aparecer cómo instalarla.
    # A la izquierda de la tarjeta están las opciones y, dando la vuelta, el botón del pie.
    for b in (64, 64, 256):
        c.pulsar(b)
        time.sleep(1)
    foto("actualizar-1a-pantalla")
    c.pulsar(256)
    time.sleep(4)
    foto("actualizar-1b-descargando")
    comprobar(bool(esperar(lambda: "La descarga se cort" in texto(), 60)), "avisa que la descarga se cortó")
    time.sleep(1)
    foto("actualizar-2-cortada")
    c.pulsar(256)
    comprobar(bool(esperar(lambda: any(r for _, r in fuente.pedidos), 20)), f"pide solo lo que falta ({fuente.pedidos})")
    listo = lambda: glob.glob(os.path.join(glob.escape(BASE), "version", VERSION + "-*")) and not glob.glob(os.path.join(glob.escape(BASE), "version", "*.parte"))
    comprobar(bool(esperar(listo, 60)), "termina la descarga")
    time.sleep(2)
    foto("actualizar-3-lista")
    comprobar(p.poll() is None, "no se reinicia sin permiso")
    c.pulsar(256)
    # Mientras cambia, la ventana de «Actualizando».
    esperar(lambda: p.poll() is not None, 90, 0.2)
    foto("actualizar-4-cambiando")
    if not comprobar(p.poll() is not None, "la versión antigua se cierra"):
        print(texto()[-3000:])
    c.cerrar()
    comprobar(bool(esperar(lambda: "version=" + VERSION in leer(os.path.join(raiz, CFG)) if os.path.exists(os.path.join(raiz, CFG)) else False, 90)), "queda la versión nueva en la misma carpeta")
    comprobar(bool(esperar(lambda: procesos(raiz), 60)), "se vuelve a abrir desde su carpeta")
    comprobar(bool(esperar(sala_responde, 60)), "la versión nueva abre su sala")
    pref = os.path.join(BASE, "preferencias")
    comprobar(bool(esperar(lambda: "version=" + VERSION in leer(pref), 20)), "la app sabe que cambió de versión")
    foto("actualizar-5-nueva")
    comprobar(bool(esperar(lambda: not os.path.exists(os.path.join(raiz, ".anterior")) and not os.path.exists(os.path.join(BASE, "version", "nueva")), 60)), "borra lo que ya no sirve")
    comprobar(leer(partida) == "mi partida", "las partidas siguen")
    comprobar(leer(os.path.join(raiz, "mis notas.txt")) == "mías", "no toca otros archivos de la carpeta")
    comprobar(sorted(f for f in os.listdir(raiz) if f != "mis notas.txt") == sorted(os.listdir(app)), f"no sobra nada ({os.listdir(raiz)})")
    comprobar(bool(procesos(raiz)), "sigue abierta")
    print("  carpeta de versión:", os.listdir(os.path.join(BASE, "version")) if os.path.exists(os.path.join(BASE, "version")) else [])
    os.remove(partida)
    cerrar_todo(raiz)


def version_rota(tmp):
    print("— La versión nueva no funciona en este equipo")
    carpeta = os.path.join(tmp, "roto")
    copia = os.path.join(tmp, "rota", "Arcadelia")
    os.makedirs(carpeta)
    shutil.copytree(app, copia, symlinks=True)
    motor = glob.glob(os.path.join(glob.escape(copia), "**", "libarcadelia.*"), recursive=True)
    comprobar(len(motor) == 1, f"se daña el motor ({motor})")
    open(motor[0], "wb").write(b"esto no es un motor")
    destino = os.path.join(carpeta, os.path.basename(paquete))
    if WINDOWS:
        with zipfile.ZipFile(destino, "w", zipfile.ZIP_DEFLATED, compresslevel=1) as z:
            for d, _, archivos in os.walk(copia):
                for a in archivos:
                    r = os.path.join(d, a)
                    z.write(r, os.path.relpath(r, os.path.dirname(copia)))
    else:
        subprocess.run(["tar", "czf", destino, "-C", os.path.dirname(copia), "Arcadelia"], check=True)
    escribir(VERSION, "docs/NOVEDADES.md", carpeta)
    Publicaciones(carpeta, 8766)
    raiz = os.path.join(tmp, "otra", "Arcadelia")
    puesta(raiz, 8766)
    antes = leer(os.path.join(raiz, CFG))
    p, c, texto = abrir(raiz)
    c.pulsar(256)
    time.sleep(15)
    c.pulsar(256)
    comprobar(bool(esperar(lambda: "no se pudo abrir" in texto(), 120)), "se da cuenta y lo explica")
    time.sleep(1)
    foto("actualizar-6-version-rota")
    comprobar(p.poll() is None and leer(os.path.join(raiz, CFG)) == antes, "sigue abierta la versión de antes, intacta")
    c.pulsar(32)
    c.pulsar(256)
    time.sleep(2)
    c.pulsar(256)
    time.sleep(3)
    foto("actualizar-7-se-puede-jugar")
    c.cerrar()
    cerrar_todo(raiz)


tmp = tempfile.mkdtemp()
for prueba in (se_actualiza, version_rota):
    shutil.rmtree(os.path.join(BASE, "version"), ignore_errors=True)
    try:
        prueba(tmp)
    except Exception:
        print(traceback.format_exc())
        fallos.append(f"{prueba.__name__} se interrumpió")
        foto(f"actualizar-fallo-{prueba.__name__}")
        cerrar_todo(tmp)
print(f"{len(fallos)} fallos")
sys.stdout.flush()
os._exit(1 if fallos else 0)
