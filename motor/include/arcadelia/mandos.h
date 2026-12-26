// Joysticks conectados a un computador (USB o Bluetooth), leídos con SDL.
#pragma once
#include <cstdint>
#include <string>
#include <vector>

struct SDL_Gamepad;
struct SDL_Joystick;

namespace arcadelia {

// Los mismos bits de libretro para lo común. Los cuatro botones de la derecha van por
// su posición, y la app decide qué es cada uno según esté en el juego o en el menú.
enum : uint32_t {
    MANDO_SELECT = 1u << 2,
    MANDO_START = 1u << 3,
    MANDO_ARRIBA = 1u << 4,
    MANDO_ABAJO = 1u << 5,
    MANDO_IZQUIERDA = 1u << 6,
    MANDO_DERECHA = 1u << 7,
    MANDO_SUR = 1u << 16,
    MANDO_ESTE = 1u << 17,
    MANDO_OESTE = 1u << 18,
    MANDO_NORTE = 1u << 19,
    MANDO_MENU = 1u << 21,
};

struct Mando {
    int id = 0;
    uint32_t botones = 0;
    bool a_al_este = false;  // como los de Nintendo: la A está a la derecha
    std::string nombre;
};

// Todo se llama desde un mismo hilo.
class Mandos {
public:
    ~Mandos() { cerrar(); }
    bool abrir();
    void cerrar();
    // Espera unos milisegundos y devuelve cómo está cada uno.
    const std::vector<Mando>& leer();
    // Lo último que se leyó.
    const std::vector<Mando>& estado() const { return estado_; }

private:
    // Uno de los dos: si SDL sabe qué botón es cuál, o si solo los numera.
    struct Abierto {
        uint32_t id;
        SDL_Gamepad* conocido;
        SDL_Joystick* generico;
    };
    void revisar();
    std::vector<Abierto> abiertos_;
    std::vector<Mando> estado_;
    bool listo_ = false;
};

}  // namespace arcadelia
