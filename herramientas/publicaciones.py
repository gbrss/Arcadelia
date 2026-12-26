"""Una página de versiones de mentira, igual a la de GitHub, para probar la actualización."""
import http.server, os, threading, time


class Publicaciones:
    def __init__(self, carpeta, puerto, cortar_primera=False):
        self.carpeta, self.cortar, self.pedidos = carpeta, cortar_primera, []
        yo = self

        class Manejador(http.server.BaseHTTPRequestHandler):
            def do_GET(self):
                rango = self.headers.get("Range")
                yo.pedidos.append((self.path, rango))
                ruta = os.path.join(yo.carpeta, os.path.basename(self.path))
                if not os.path.exists(ruta):
                    return self.send_error(404)
                datos = open(ruta, "rb").read()
                desde = int(rango[6:-1]) if rango else 0
                self.send_response(206 if rango else 200)
                if rango:
                    self.send_header("Content-Range", f"bytes {desde}-{len(datos) - 1}/{len(datos)}")
                self.send_header("Content-Length", str(len(datos) - desde))
                self.end_headers()
                hasta = len(datos)
                if yo.cortar and len(datos) > 1_000_000:
                    yo.cortar = False
                    hasta = len(datos) // 2  # va lenta y se corta a la mitad
                    for i in range(desde, hasta, hasta // 40):
                        self.wfile.write(datos[i:min(i + hasta // 40, hasta)])
                        time.sleep(0.15)
                    desde = hasta
                self.wfile.write(datos[desde:hasta])
                self.close_connection = True

            def log_message(self, *a):
                pass

        self.servidor = http.server.ThreadingHTTPServer(("0.0.0.0", puerto), Manejador)
        threading.Thread(target=self.servidor.serve_forever, daemon=True).start()
