"""Abre la app de computador, entra a su sala como un teléfono y juega. Saca fotos."""
import os, re, shutil, subprocess, sys, threading, time, traceback
from PIL import Image, ImageChops
import zxingcpp
from control import Control

programa, fotos = sys.argv[1], sys.argv[2]
os.makedirs(fotos, exist_ok=True)
salida, fallos = [], []


def comprobar(bien, que):
    print(("bien  " if bien else "FALLA ") + que, flush=True)
    if not bien:
        fallos.append(que)


def foto(nombre):
    ruta = f"{fotos}/{nombre}.png"
    subprocess.run(["import", "-window", "root", ruta], check=True)
    return Image.open(ruta).convert("RGB")


def distinta(a, b):
    return ImageChops.difference(a, b).getbbox() is not None


def abrir():
    p = subprocess.Popen([programa], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
                         env={**os.environ, "SKIKO_RENDER_API": "SOFTWARE"})
    threading.Thread(target=lambda: salida.extend(iter(p.stdout.readline, "")), daemon=True).start()
    return p


def esperar_sala():
    for _ in range(60):
        sala = re.search(r"Sala: (http://[\d.]+:(\d+)/\?c=(\d{4}))", "".join(salida))
        if sala or app.poll() is not None:
            return sala
        time.sleep(1)


app = abrir()
try:
    sala = esperar_sala()
    comprobar(sala is not None, "la app abre su sala")
    url, puerto, codigo = sala.group(1), int(sala.group(2)), sala.group(3)
    time.sleep(8)
    inicio = foto("01-inicio")
    leido = [r.text for r in zxingcpp.read_barcodes(inicio)]
    comprobar(url in leido, f"el QR en pantalla dice la dirección de la sala ({leido})")

    c = Control("127.0.0.1", puerto, codigo, "Robot")
    comprobar(c.respuesta[:2] == ["OK", "1"], f"el control entra ({c.respuesta})")
    time.sleep(3)
    foto("02-jugador-dentro")
    # Gráficos: la mayor calidad que pasa por el motor y el efecto de televisor.
    for b in (16, 256, 32, 256, 256, 256, 32, 256, 256):
        c.pulsar(b)
        time.sleep(0.8)
    foto("02b-graficos")
    preferencias = open(os.path.expanduser("~/.arcadelia/preferencias"), encoding="utf8", errors="replace").read()
    comprobar("calidad=ALTA" in preferencias and "efecto=TUBO" in preferencias, "guarda lo elegido en Gráficos")
    for b in (1, 1, 32):  # atrás, atrás y de vuelta al primer juego
        c.pulsar(b)
        time.sleep(0.8)
    c.pulsar(256)  # A: entra a NES
    time.sleep(2)
    c.pulsar(256)  # y abre el primer juego
    time.sleep(4)
    juego = foto("03-juego")
    comprobar(distinta(inicio, juego), "el control abre un juego")
    for _ in range(2):
        c.pulsar(8)
        time.sleep(1.5)
    jugando = foto("04-tras-start")
    comprobar(distinta(juego, jugando), "el control mueve el juego")
    c.enviar("M")
    time.sleep(1.5)
    foto("05-menu")
    c.cerrar()
    comprobar(app.poll() is None, "la app sigue abierta")

    # Un juego propio de otra consola: se deja en su carpeta y se abre desde el inicio.
    app.kill()
    app.wait()
    mios = os.path.expanduser("~/.arcadelia/mis-juegos")
    os.makedirs(mios, exist_ok=True)
    shutil.copy("motor/pruebas/roms/hello.gba", f"{mios}/Hola mundo (prueba).gba")
    salida.clear()
    app = abrir()
    sala = esperar_sala()
    comprobar(sala is not None, "la app vuelve a abrir")
    time.sleep(8)
    con_propio = foto("06-con-juego-propio")
    c = Control("127.0.0.1", int(sala.group(2)), sala.group(3), "Robot")
    for _ in range(3):  # la cuarta consola es Game Boy Advance
        c.pulsar(128)
        time.sleep(0.8)
    c.pulsar(256)
    time.sleep(2)
    foto("07-juego-propio-elegido")
    c.pulsar(256)
    time.sleep(4)
    propio = foto("08-juego-propio")
    comprobar(distinta(con_propio, propio), "abre el juego propio de Game Boy Advance")
    c.cerrar()
    comprobar(app.poll() is None, "la app sigue abierta con otra consola")
    os.remove(f"{mios}/Hola mundo (prueba).gba")  # las pruebas que siguen parten sin juegos propios

    # Carátulas y datos de verdad. Dependen de sitios ajenos: se anotan, pero no detienen la publicación.
    app.kill()
    app.wait()
    for nombre in ("Super Mario Bros. (World).nes", "Metal Slug - Super Vehicle-001.neo"):
        with open(f"{mios}/{nombre}", "wb") as f:
            f.write(b"prueba")
    salida.clear()
    app = abrir()
    sala = esperar_sala()
    time.sleep(8)
    c = Control("127.0.0.1", int(sala.group(2)), sala.group(3), "Robot")
    fichas = os.path.expanduser("~/.arcadelia/fichas")
    for numero, (derechas, archivo) in enumerate(((0, "propio-Super Mario Bros. (World).nes"), (10, "propio-Metal Slug - Super Vehicle-001.neo"))):
        for _ in range(derechas):
            c.pulsar(128)
            time.sleep(0.8)
        c.pulsar(256)
        ficha = f"{fichas}/{archivo}.ficha"
        for _ in range(60):
            if os.path.exists(ficha):
                break
            time.sleep(1)
        time.sleep(4)
        if numero == 0:
            c.pulsar(64)  # hasta el final de la lista, donde está el juego propio
            for _ in range(3):
                c.pulsar(16)
                time.sleep(0.8)
        foto(f"09-ficha-{numero}")
        print("FICHA", archivo, open(ficha, encoding="latin-1").read() if os.path.exists(ficha) else "no llegó")
        print("CARATULA", os.path.exists(f"{fichas}/{archivo}.png"))
        c.pulsar(1)  # B: vuelve a las consolas
        time.sleep(1.5)
        if numero == 0:
            c.pulsar(64)  # deja marcada la primera consola
            c.pulsar(128)
            time.sleep(1)
    c.cerrar()
    for nombre in ("Super Mario Bros. (World).nes", "Metal Slug - Super Vehicle-001.neo"):
        os.remove(f"{mios}/{nombre}")
except Exception:
    print(traceback.format_exc())
    fallos.append("la prueba se interrumpió")
finally:
    app.kill()
    print("".join(salida[-60:]))
print(f"{len(fallos)} fallos")
sys.exit(1 if fallos else 0)
