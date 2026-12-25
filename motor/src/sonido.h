#pragma once
#include <cstddef>
#include <cstdint>
#include <memory>

namespace arcadelia {

// Salida de audio con un colchón corto. Ajusta levemente la velocidad de
// reproducción para que el colchón no se vacíe ni crezca (y no suenen cortes).
class Sonido {
public:
    static std::unique_ptr<Sonido> abrir(double frecuencia);
    ~Sonido();
    void escribir(const int16_t* estereo, size_t cuadros);
    void pausar(bool pausa);

private:
    Sonido() = default;
    struct Interno;
    Interno* i_ = nullptr;
};

}  // namespace arcadelia
