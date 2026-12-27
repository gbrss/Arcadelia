"""Escribe version.properties: lo que lee la app para saber si hay una versión nueva.

Uso: ficha_version.py VERSION NOVEDADES.md CARPETA   (la carpeta con los paquetes)
"""
import hashlib, os, re, sys

PAQUETES = {"Android": "Arcadelia-Android.apk", "Windows": "Arcadelia-Windows.zip", "Linux": "Arcadelia-Linux.tar.gz",
            # Para quien la instaló: se actualiza con el mismo instalador.
            "Windows-msi": "Arcadelia-Windows.msi", "Linux-deb": "Arcadelia-Linux.deb"}


def escribir(version, novedades, carpeta):
    """El resumen es el primer párrafo de las novedades."""
    texto = open(novedades, encoding="utf8").read()
    titulo = re.search(r"^## Arcadelia (\S+?):", texto, re.M).group(1)
    if titulo != version:
        raise SystemExit(f"Las novedades hablan de {titulo} y la versión es {version}")
    parrafo = next(p for p in texto.split("\n\n") if p.strip() and not p.startswith("#"))
    lineas = [f"version={version}", "resumen=" + " ".join(parrafo.replace("*", "").replace("`", "").split())]
    for sistema, nombre in PAQUETES.items():
        ruta = os.path.join(carpeta, nombre)
        if os.path.exists(ruta):
            datos = open(ruta, "rb").read()
            lineas.append(f"{sistema}={nombre} {len(datos)} {hashlib.sha256(datos).hexdigest()}")
            if sistema == "Android":
                minimo = re.search(r"minSdk = (\d+)", open("app/build.gradle.kts", encoding="utf8").read()).group(1)
                lineas.append(f"Android.minimo={minimo}")
    with open(os.path.join(carpeta, "version.properties"), "w", encoding="utf8", newline="\n") as f:
        f.write("\n".join(lineas) + "\n")
    return lineas


def escribir_complementos(version, carpeta):
    """complementos.properties: lo que la app puede descargar aparte, con su tamaño y huella."""
    lineas = [f"version={version}"]
    for nombre in sorted(os.listdir(carpeta)):
        m = re.fullmatch(r"fbneo-(.+)\.(so|dll)", nombre)
        if m:
            datos = open(os.path.join(carpeta, nombre), "rb").read()
            lineas.append(f"NeoGeo-{m.group(1)}={nombre} {len(datos)} {hashlib.sha256(datos).hexdigest()}")
    with open(os.path.join(carpeta, "complementos.properties"), "w", encoding="utf8", newline="\n") as f:
        f.write("\n".join(lineas) + "\n")
    return lineas


def version_actual():
    return re.search(r"^arcadelia\.version=(\S+)", open("gradle.properties", encoding="utf8").read(), re.M).group(1)


if __name__ == "__main__":
    lineas = escribir(*sys.argv[1:4])
    print("\n".join(lineas))
    if len(lineas) != 8:
        raise SystemExit("Falta algún paquete")
    complementos = escribir_complementos(*sys.argv[1::2])  # la versión y la carpeta
    print("\n".join(complementos))
    if len(complementos) != 6:
        raise SystemExit("Falta algún complemento")
