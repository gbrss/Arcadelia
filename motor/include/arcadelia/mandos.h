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
    // La palanca va aparte de la cruz: así asignar una a mano no apaga la otra.
    MANDO_PALANCA_ARRIBA = 1u << 22,
    MANDO_PALANCA_ABAJO = 1u << 23,
    MANDO_PALANCA_IZQUIERDA = 1u << 24,
    MANDO_PALANCA_DERECHA = 1u << 25,
    MANDO_PANTALLA = 1u << 26,  // pone y saca la pantalla completa
    MANDO_L = 1u << 27,  // los botones de arriba, para las consolas que los tienen
    MANDO_R = 1u << 28,
};

struct Mando {
    int id = 0;
    uint32_t botones = 0;
    bool a_al_este = false;  // como los de Nintendo: la A está a la derecha
    // Lo mismo sin interpretar, para poder asignar botones a mano:
    // bits 0-31 botones, 32-47 ejes (- y + de cada uno), 48-55 cruces (arriba, derecha, abajo, izquierda).
    uint64_t crudo = 0;
    std::string nombre;
    std::string modelo;  // igual para dos joysticks iguales
    std::string fallo;   // por qué no se pudo abrir, o vacío
};

// Todo se llama desde un mismo hilo.
class Mandos {
public:
    ~Mandos() { cerrar(); }
    bool abrir();
    void cerrar();
    // Espera unos milisegundos y devuelve cómo está cada uno.
    const std::vector<Mando>& leer();
    // Cambia cada vez que se conecta, se desconecta o falla alguno.
    int serie() const { return serie_; }
    // Lo que ve SDL, en texto, para pedir ayuda.
    const std::string& diagnostico() const { return diagnostico_; }
    // Hasta dónde se ha movido cada eje, para saber si una palanca responde.
    std::string recorridos() const;
    // Lo último que se leyó.
    const std::vector<Mando>& estado() const { return estado_; }

private:
    // Uno de los dos: si SDL sabe qué botón es cuál, o si solo los numera. Ninguno si no abrió.
    struct Abierto {
        uint32_t id;
        SDL_Gamepad* conocido;
        SDL_Joystick* generico;
        bool palanca;  // está inclinada
        int16_t minimo[8], maximo[8];
    };
    void revisar();
    std::vector<Abierto> abiertos_;
    std::vector<Mando> estado_;
    std::string diagnostico_;
    int serie_ = 0;
    uint64_t reintento_ = 0;
    bool listo_ = false;
};

}  // namespace arcadelia
