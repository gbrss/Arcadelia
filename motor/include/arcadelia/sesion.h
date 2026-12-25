// Una partida en vivo: marca el ritmo en su propio hilo, hace sonar el audio
// y guarda el progreso. La usan igual Android, Windows y Linux.
#pragma once
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <thread>

#include "arcadelia/nucleo.h"

namespace arcadelia {

class Sonido;

class Sesion {
public:
    Sesion();
    ~Sesion();

    bool abrir(const std::string& biblioteca, const std::string& juego, const std::string& carpeta, bool conSonido = true);
    void cerrar();
    std::string error();

    void botones(int puerto, uint16_t mascara) {
        if (puerto >= 0 && puerto < PUERTOS) botones_[puerto].store(mascara, std::memory_order_relaxed);
    }
    void pausar(bool pausa) { pausa_.store(pausa); }
    void reiniciar();

    bool guardar(const std::string& archivo);
    bool cargar(const std::string& archivo);

    // Copia el último cuadro si es distinto de `serie`. Devuelve false si no hay nada nuevo.
    bool imagen(Imagen& destino, uint64_t& serie);

private:
    void bucle();

    Nucleo nucleo_;
    std::unique_ptr<Sonido> sonido_;
    std::thread hilo_;
    std::mutex nucleoMutex_, imagenMutex_;
    std::atomic<bool> activo_{false}, pausa_{false};
    std::atomic<uint16_t> botones_[PUERTOS] = {};
    Imagen ultima_;
    uint64_t serie_ = 0;
    std::string pila_;
};

bool escribirArchivo(const std::string& ruta, const std::vector<uint8_t>& datos);
std::vector<uint8_t> leerArchivo(const std::string& ruta);

}  // namespace arcadelia
