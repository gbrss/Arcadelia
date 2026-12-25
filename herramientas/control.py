"""Un control de mentira y una sala de mentira, para las pruebas automáticas."""
import socket, struct, threading, time


class Control:
    """Entra a una sala como lo haría un teléfono (por el canal fiable)."""

    def __init__(self, direccion, puerto, codigo, nombre="Robot"):
        self.s = socket.create_connection((direccion, puerto), 10)
        self.lock = threading.Lock()
        self.enviar(f"H {codigo} ficha-{nombre} {nombre}")
        self.respuesta = self.s.makefile().readline().split()
        self.vivo = True
        threading.Thread(target=self._latido, daemon=True).start()

    def enviar(self, texto):
        with self.lock:
            self.s.sendall((texto + "\n").encode())

    def _latido(self):
        while self.vivo:
            time.sleep(1)
            try:
                self.enviar("P 1")
                self.enviar("L 7")
            except OSError:
                return

    def pulsar(self, mascara, segundos=0.25):
        fin = time.time() + segundos
        while time.time() < fin:
            self.enviar(f"B {mascara}")
            time.sleep(0.05)
        self.enviar("B 0")

    def cerrar(self):
        self.vivo = False
        self.s.close()


class SalaFalsa:
    """Recibe a la app cuando actúa como control y anota los botones que manda."""

    def __init__(self, puerto):
        self.botones, self.saludo = [], None
        self.tcp = socket.socket()
        self.tcp.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        self.tcp.bind(("0.0.0.0", puerto))
        self.tcp.listen()
        self.udp = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        self.udp.bind(("0.0.0.0", puerto))
        threading.Thread(target=self._tcp, daemon=True).start()
        threading.Thread(target=self._udp, daemon=True).start()

    def _tcp(self):
        c, _ = self.tcp.accept()
        for linea in c.makefile():
            partes = linea.split()
            if partes[0] == "H":
                self.saludo = partes
                c.sendall(b"OK 1 1234\n")
            elif partes[0] == "P":
                c.sendall(f"R {partes[1]}\n".encode())
            elif partes[0] == "B":
                self.botones.append(int(partes[1]))

    def _udp(self):
        while True:
            datos, de = self.udp.recvfrom(64)
            if len(datos) != 13:
                continue
            _, tipo, _, _, mascara = struct.unpack(">2sBiiH", datos)
            if tipo == 2:
                self.udp.sendto(datos, de)
            elif tipo == 1:
                self.botones.append(mascara)
