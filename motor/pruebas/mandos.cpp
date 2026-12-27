// Prueba la lectura de joysticks con unos simulados por SDL.
#define SDL_MAIN_HANDLED
#include <SDL3/SDL.h>

#include <cstdio>

#include "arcadelia/mandos.h"

using namespace arcadelia;
static int fallos = 0;
static void comprobar(bool bien, const char* que) {
    std::printf("%s %s\n", bien ? "bien " : "FALLA", que);
    if (!bien) ++fallos;
}

static SDL_JoystickID conectar(SDL_JoystickType tipo, const char* nombre, int botones, int ejes, int cruces) {
    SDL_VirtualJoystickDesc d;
    SDL_INIT_INTERFACE(&d);
    d.type = static_cast<Uint16>(tipo);
    d.name = nombre;
    d.nbuttons = botones;
    d.naxes = ejes;
    d.nhats = cruces;
    return SDL_AttachVirtualJoystick(&d);
}

int main() {
    Mandos m;
    comprobar(m.abrir(), "SDL abre los joysticks");
    for (auto& r : m.leer()) std::printf("ya conectado: %s\n", r.nombre.c_str());
    const size_t base = m.leer().size();
    auto leer = [&]() -> const std::vector<Mando>& { m.leer(); m.leer(); return m.leer(); };

    const auto a = conectar(SDL_JOYSTICK_TYPE_GAMEPAD, "Mando de prueba", SDL_GAMEPAD_BUTTON_COUNT, SDL_GAMEPAD_AXIS_COUNT, 0);
    comprobar(leer().size() == base + 1 && m.leer().back().nombre == "Mando de prueba", "aparece al conectarlo");
    comprobar(m.leer().back().botones == 0, "en reposo no aprieta nada");
    SDL_Joystick* ja = SDL_OpenJoystick(a);
    struct { int boton; uint32_t bit; } const tabla[] = {
        {SDL_GAMEPAD_BUTTON_SOUTH, MANDO_SUR}, {SDL_GAMEPAD_BUTTON_EAST, MANDO_ESTE},
        {SDL_GAMEPAD_BUTTON_WEST, MANDO_OESTE}, {SDL_GAMEPAD_BUTTON_NORTH, MANDO_NORTE},
        {SDL_GAMEPAD_BUTTON_START, MANDO_START}, {SDL_GAMEPAD_BUTTON_BACK, MANDO_SELECT},
        {SDL_GAMEPAD_BUTTON_GUIDE, MANDO_MENU}, {SDL_GAMEPAD_BUTTON_LEFT_STICK, MANDO_MENU},
        {SDL_GAMEPAD_BUTTON_RIGHT_SHOULDER, MANDO_PANTALLA | MANDO_R}, {SDL_GAMEPAD_BUTTON_LEFT_SHOULDER, MANDO_L},
        {SDL_GAMEPAD_BUTTON_DPAD_UP, MANDO_ARRIBA}, {SDL_GAMEPAD_BUTTON_DPAD_DOWN, MANDO_ABAJO},
        {SDL_GAMEPAD_BUTTON_DPAD_LEFT, MANDO_IZQUIERDA}, {SDL_GAMEPAD_BUTTON_DPAD_RIGHT, MANDO_DERECHA},
    };
    bool todos = true;
    for (auto& t : tabla) {
        SDL_SetJoystickVirtualButton(ja, t.boton, true);
        todos &= leer().back().botones == t.bit;
        SDL_SetJoystickVirtualButton(ja, t.boton, false);
        todos &= leer().back().botones == 0;
    }
    comprobar(todos, "cada botón da su bit y se suelta");
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTX, -32000);
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTY, 32000);
    comprobar(leer().back().botones == (MANDO_PALANCA_IZQUIERDA | MANDO_PALANCA_ABAJO), "la palanca da ocho direcciones, aparte de la cruz");
    comprobar(m.leer().back().crudo == ((1ull << 32) | (1ull << 35)), "los ejes sin interpretar");
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTX, 6000);
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTY, -6000);
    comprobar(leer().back().botones == 0, "una palanca algo corrida no mueve nada");
    comprobar(m.recorridos().find("1 de -32000 a 6000, 2 de -6000 a 32000") != std::string::npos, "anota hasta dónde llega cada eje");
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTY, 0);
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTX, 13000);
    comprobar(leer().back().botones == 0, "a medio camino todavía no cuenta");
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTX, 20000);
    comprobar(leer().back().botones == MANDO_PALANCA_DERECHA, "inclinada cuenta");
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTX, 13000);
    SDL_SetJoystickVirtualButton(ja, SDL_GAMEPAD_BUTTON_DPAD_UP, true);
    comprobar(leer().back().botones == (MANDO_PALANCA_DERECHA | MANDO_ARRIBA), "no parpadea en el borde, y convive con la cruz");
    SDL_SetJoystickVirtualButton(ja, SDL_GAMEPAD_BUTTON_DPAD_UP, false);
    SDL_SetJoystickVirtualAxis(ja, SDL_GAMEPAD_AXIS_LEFTX, 0);
    comprobar(leer().back().botones == 0, "al centro se suelta");

    const auto b = conectar(SDL_JOYSTICK_TYPE_ARCADE_STICK, "Generico USB", 10, 2, 1);
    comprobar(leer().size() == base + 2, "un segundo joystick, de otro tipo");
    std::printf("SDL %s el genérico\n", SDL_IsGamepad(b) ? "conoce" : "no conoce");
    SDL_Joystick* jb = SDL_OpenJoystick(b);
    SDL_SetJoystickVirtualButton(jb, 1, true);
    SDL_SetJoystickVirtualButton(jb, 9, true);
    SDL_SetJoystickVirtualHat(jb, 0, SDL_HAT_RIGHTUP);
    if (!SDL_IsGamepad(b))
        comprobar(leer().back().botones == (MANDO_ESTE | MANDO_START | MANDO_ARRIBA | MANDO_DERECHA), "el genérico también se entiende");
    comprobar(m.leer()[base].botones == 0, "no se mezclan entre ellos");
    comprobar(m.leer().back().crudo == ((1ull << 1) | (1ull << 9) | (3ull << 48)), "los botones sin interpretar");
    comprobar(m.leer().back().modelo.size() == 32 && m.leer().back().modelo != m.leer()[base].modelo, "cada modelo se distingue");
    std::printf("%s", m.diagnostico().c_str());

    const auto c = conectar(SDL_JOYSTICK_TYPE_THROTTLE, "Otra cosa", 1, 0, 0);
    comprobar(leer().size() == base + 2, "ignora lo que no es un joystick");

    SDL_CloseJoystick(ja);
    SDL_DetachVirtualJoystick(a);
    comprobar(leer().size() == base + 1 && m.leer()[base].nombre == "Generico USB", "al desconectar uno queda el otro");
    SDL_CloseJoystick(jb);
    SDL_DetachVirtualJoystick(b);
    SDL_DetachVirtualJoystick(c);
    comprobar(leer().size() == base, "sin joysticks");
    m.cerrar();
    std::printf("%d fallos\n", fallos);
    return fallos ? 1 : 0;
}
