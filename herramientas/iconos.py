"""Dibuja el ícono en todos los tamaños que piden Windows, Linux y los Android anteriores al 8."""
import os, re
from PIL import Image, ImageDraw

COLOR = {"c": "#FFF7E6", "w": "#2CC7D6", "k": "#0D1B3A", "a": "#FF6B61", "r": "#FFB35C"}
texto = open("app/src/commonMain/kotlin/cl/kadmiel/arcadelia/Cielo.kt", encoding="utf8").read()
HEROE = re.findall(r'"([.a-z]{12})"', texto[texto.index("HEROE = listOf("):texto.index("BICHO")])
FONDO = [(0x1B, 0x25, 0x59), (0x5D, 0x3A, 0x7D), (0xF0, 0x85, 0x61)]


def icono(n, margen=0.0):
    borde = round(n * margen)
    lado = n - 2 * borde
    fondo = Image.new("RGB", (1, lado))
    for y in range(lado):
        t = y / max(1, lado - 1) * 2
        a, b = FONDO[int(min(t, 1.999))], FONDO[int(min(t, 1.999)) + 1]
        fondo.putpixel((0, y), tuple(round(p + (q - p) * (t - int(min(t, 1.999)))) for p, q in zip(a, b)))
    fondo = fondo.resize((lado, lado))
    forma = Image.new("L", (lado * 4, lado * 4))
    ImageDraw.Draw(forma).rounded_rectangle((0, 0, lado * 4 - 1, lado * 4 - 1), lado * 4 * .22, 255)
    im = Image.new("RGBA", (n, n))
    im.paste(fondo, (borde, borde), forma.resize((lado, lado), Image.LANCZOS))
    px = max(1, round(lado * .70 / 12))  # píxeles enteros: siempre nítido
    x0, y0 = (n - 12 * px) // 2, (n - len(HEROE) * px) // 2
    d = ImageDraw.Draw(im)
    for j, fila in enumerate(HEROE):
        for i, c in enumerate(fila):
            if c in COLOR:
                d.rectangle((x0 + i * px, y0 + j * px, x0 + (i + 1) * px - 1, y0 + (j + 1) * px - 1), COLOR[c])
    return im


def guardar(im, ruta):
    os.makedirs(os.path.dirname(ruta), exist_ok=True)
    im.save(ruta)


assert len(HEROE) == 12
tamanos = [16, 24, 32, 48, 64, 128, 256]
for n in tamanos:
    guardar(icono(n), f"app/src/desktopMain/resources/iconos/{n}.png")
guardar(icono(512), "app/iconos/arcadelia.png")
icono(256).save("app/iconos/arcadelia.ico", sizes=[(n, n) for n in tamanos], append_images=[icono(n) for n in tamanos[:-1]])
for nombre, n in {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}.items():
    guardar(icono(n, .06), f"app/src/androidMain/res/mipmap-{nombre}/icono.png")
