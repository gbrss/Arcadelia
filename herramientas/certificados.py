"""Renueva los certificados raíz que la app lleva para los Android antiguos.

Son los de Mozilla (MPL 2.0), tomados del paquete certifi:  pip install -U certifi
"""
import re, sys

ruta = sys.argv[1] if len(sys.argv) > 1 else __import__("certifi").where()
pem = re.findall(r"-----BEGIN CERTIFICATE-----.*?-----END CERTIFICATE-----", open(ruta).read(), re.S)
assert len(pem) > 100
with open("app/src/androidMain/assets/certificados.pem", "w") as f:
    f.write("\n".join(pem) + "\n")
print(len(pem), "certificados")
