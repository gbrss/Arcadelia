#include "arcadelia/sesion.h"

#include <chrono>
#include <cstdio>

#ifdef __ANDROID__
#include <sys/resource.h>
#include <unistd.h>
#endif

#include "sonido.h"

namespace arcadelia {

bool escribirArchivo(const std::string& ruta, const std::vector<uint8_t>& datos) {
    // Primero a un archivo aparte: si la app se cierra a medias, el anterior queda intacto.
    const std::string temporal = ruta + ".tmp";
    FILE* f = std::fopen(temporal.c_str(), "wb");
    if (!f) return false;
    bool bien = std::fwrite(datos.data(), 1, datos.size(), f) == datos.size();
    bien = std::fclose(f) == 0 && bien;
    return bien && std::rename(temporal.c_str(), ruta.c_str()) == 0;
}

std::vector<uint8_t> leerArchivo(const std::string& ruta) {
    std::vector<uint8_t> datos;
    if (FILE* f = std::fopen(ruta.c_str(), "rb")) {
        uint8_t bloque[65536];
        for (size_t n; (n = std::fread(bloque, 1, sizeof(bloque), f)) > 0 && datos.size() < (64u << 20);)
            datos.insert(datos.end(), bloque, bloque + n);
        std::fclose(f);
    }
    return datos;
}

Sesion::Sesion() = default;
Sesion::~Sesion() { cerrar(); }

bool Sesion::abrir(const std::string& biblioteca, const std::string& juego, const std::string& carpeta, bool conSonido) {
    cerrar();
    std::lock_guard<std::mutex> g(nucleoMutex_);
    if (!nucleo_.abrir(biblioteca, juego, carpeta)) return false;
    const auto corte = juego.find_last_of('/');
    std::string nombre = juego.substr(corte == std::string::npos ? 0 : corte + 1);
    pila_ = carpeta + "/" + nombre + ".sav";
    nucleo_.cargarMemoriaDePila(leerArchivo(pila_));
    if (conSonido) sonido_ = Sonido::abrir(nucleo_.frecuenciaAudio());  // sin audio se juega igual
    for (auto& b : botones_) b.store(0);
    pausa_.store(false);
    activo_.store(true);
    hilo_ = std::thread(&Sesion::bucle, this);
    return true;
}

void Sesion::cerrar() {
    activo_.store(false);
    if (hilo_.joinable()) hilo_.join();
    std::lock_guard<std::mutex> g(nucleoMutex_);
    if (nucleo_.abierto()) {
        const auto pila = nucleo_.memoriaDePila();
        if (!pila.empty()) escribirArchivo(pila_, pila);
    }
    sonido_.reset();
    nucleo_.cerrar();
    std::lock_guard<std::mutex> gi(imagenMutex_);
    ultima_ = Imagen{};
}

std::string Sesion::error() {
    std::lock_guard<std::mutex> g(nucleoMutex_);
    return nucleo_.error();
}

void Sesion::pausar(bool pausa) {
    pausa_.store(pausa);
    if (sonido_) sonido_->pausar(pausa);  // en segundo plano no se gasta batería
}

void Sesion::reiniciar() {
    std::lock_guard<std::mutex> g(nucleoMutex_);
    nucleo_.reiniciar();
}

bool Sesion::guardar(const std::string& archivo) {
    std::vector<uint8_t> datos;
    {
        std::lock_guard<std::mutex> g(nucleoMutex_);
        datos = nucleo_.estado();
    }
    return !datos.empty() && escribirArchivo(archivo, datos);
}

bool Sesion::cargar(const std::string& archivo) {
    const auto datos = leerArchivo(archivo);
    std::lock_guard<std::mutex> g(nucleoMutex_);
    return nucleo_.restaurar(datos);
}

bool Sesion::imagen(Imagen& destino, uint64_t& serie) {
    std::lock_guard<std::mutex> g(imagenMutex_);
    if (serie == serie_ || ultima_.rgba.empty()) return false;
    destino = ultima_;
    serie = serie_;
    return true;
}

void Sesion::bucle() {
    using reloj = std::chrono::steady_clock;
    const auto periodo = std::chrono::duration_cast<reloj::duration>(
        std::chrono::duration<double>(1.0 / nucleo_.cuadrosPorSegundo()));
    auto siguiente = reloj::now();
#ifdef __ANDROID__
    setpriority(PRIO_PROCESS, gettid(), -10);  // que la emulación no se atrase
#endif
    while (activo_.load()) {
        if (!pausa_.load()) {
            std::lock_guard<std::mutex> g(nucleoMutex_);
            uint16_t b[PUERTOS];
            for (int i = 0; i < PUERTOS; ++i) b[i] = botones_[i].load(std::memory_order_relaxed);
            nucleo_.cuadro(b);
            auto& audio = nucleo_.audio();
            if (sonido_) sonido_->escribir(audio.data(), audio.size() / 2);
            audio.clear();
            std::lock_guard<std::mutex> gi(imagenMutex_);
            ultima_ = nucleo_.imagen();
            ++serie_;
        }
        siguiente += periodo;
        const auto ahora = reloj::now();
        // Tras una interrupción larga no se intenta recuperar lo perdido.
        if (ahora - siguiente > periodo * 6) siguiente = ahora;
        std::this_thread::sleep_until(siguiente);
    }
}

}  // namespace arcadelia
