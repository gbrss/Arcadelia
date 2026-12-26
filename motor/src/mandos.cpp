#include "arcadelia/mandos.h"

#define SDL_MAIN_HANDLED  // el programa es de Java, no de SDL
#include <SDL3/SDL.h>
#include <SDL3/SDL_main.h>

#include <algorithm>

namespace arcadelia {

namespace {
constexpr int CENTRO = 16000;  // media palanca: menos que eso es descanso

uint32_t cruz(int x, int y) {
    return (x < -CENTRO ? MANDO_IZQUIERDA : 0u) | (x > CENTRO ? MANDO_DERECHA : 0u) |
           (y < -CENTRO ? MANDO_ARRIBA : 0u) | (y > CENTRO ? MANDO_ABAJO : 0u);
}

uint32_t leer_conocido(SDL_Gamepad* g) {
    struct { SDL_GamepadButton boton; uint32_t bit; } const tabla[] = {
        {SDL_GAMEPAD_BUTTON_SOUTH, MANDO_SUR}, {SDL_GAMEPAD_BUTTON_EAST, MANDO_ESTE},
        {SDL_GAMEPAD_BUTTON_WEST, MANDO_OESTE}, {SDL_GAMEPAD_BUTTON_NORTH, MANDO_NORTE},
        {SDL_GAMEPAD_BUTTON_BACK, MANDO_SELECT}, {SDL_GAMEPAD_BUTTON_START, MANDO_START},
        {SDL_GAMEPAD_BUTTON_GUIDE, MANDO_MENU}, {SDL_GAMEPAD_BUTTON_LEFT_STICK, MANDO_MENU},
        {SDL_GAMEPAD_BUTTON_DPAD_UP, MANDO_ARRIBA}, {SDL_GAMEPAD_BUTTON_DPAD_DOWN, MANDO_ABAJO},
        {SDL_GAMEPAD_BUTTON_DPAD_LEFT, MANDO_IZQUIERDA}, {SDL_GAMEPAD_BUTTON_DPAD_RIGHT, MANDO_DERECHA},
    };
    uint32_t m = 0;
    for (auto& t : tabla) if (SDL_GetGamepadButton(g, t.boton)) m |= t.bit;
    return m | cruz(SDL_GetGamepadAxis(g, SDL_GAMEPAD_AXIS_LEFTX), SDL_GetGamepadAxis(g, SDL_GAMEPAD_AXIS_LEFTY));
}

// Un joystick que SDL no conoce: el orden de botones más común en los USB genéricos.
uint32_t leer_generico(SDL_Joystick* j) {
    static const uint32_t botones[] = {MANDO_SUR, MANDO_ESTE, MANDO_OESTE, MANDO_NORTE};
    uint32_t m = 0;
    const int n = SDL_GetNumJoystickButtons(j);
    for (int i = 0; i < std::min(n, 4); ++i) if (SDL_GetJoystickButton(j, i)) m |= botones[i];
    const int select = n >= 10 ? 8 : n >= 8 ? 6 : 4;
    if (n > select && SDL_GetJoystickButton(j, select)) m |= MANDO_SELECT;
    if (n > select + 1 && SDL_GetJoystickButton(j, select + 1)) m |= MANDO_START;
    if (SDL_GetNumJoystickHats(j) > 0) {
        const Uint8 h = SDL_GetJoystickHat(j, 0);
        if (h & SDL_HAT_UP) m |= MANDO_ARRIBA;
        if (h & SDL_HAT_DOWN) m |= MANDO_ABAJO;
        if (h & SDL_HAT_LEFT) m |= MANDO_IZQUIERDA;
        if (h & SDL_HAT_RIGHT) m |= MANDO_DERECHA;
    }
    if (SDL_GetNumJoystickAxes(j) >= 2) m |= cruz(SDL_GetJoystickAxis(j, 0), SDL_GetJoystickAxis(j, 1));
    return m;
}
}  // namespace

bool Mandos::abrir() {
    // La ventana es de la app y no de SDL: sin esto, SDL cree que siempre está en segundo plano.
    SDL_SetHint(SDL_HINT_JOYSTICK_ALLOW_BACKGROUND_EVENTS, "1");
    SDL_SetHint(SDL_HINT_JOYSTICK_THREAD, "1");
    // Ctrl+C y el cierre del sistema los sigue manejando Java.
    SDL_SetHint(SDL_HINT_NO_SIGNAL_HANDLERS, "1");
    SDL_SetMainReady();
    listo_ = SDL_Init(SDL_INIT_GAMEPAD);
    return listo_;
}

void Mandos::cerrar() {
    if (!listo_) return;
    for (auto& a : abiertos_) a.conocido ? SDL_CloseGamepad(a.conocido) : SDL_CloseJoystick(a.generico);
    abiertos_.clear();
    estado_.clear();
    SDL_Quit();
    listo_ = false;
}

void Mandos::revisar() {
    int n = 0;
    SDL_JoystickID* ids = SDL_GetJoysticks(&n);
    if (!ids) return;
    for (size_t i = abiertos_.size(); i-- > 0;) {
        if (std::find(ids, ids + n, abiertos_[i].id) != ids + n) continue;
        auto& a = abiertos_[i];
        a.conocido ? SDL_CloseGamepad(a.conocido) : SDL_CloseJoystick(a.generico);
        abiertos_.erase(abiertos_.begin() + i);
        estado_.erase(estado_.begin() + i);
    }
    for (int i = 0; i < n; ++i) {
        const SDL_JoystickID id = ids[i];
        if (std::any_of(abiertos_.begin(), abiertos_.end(), [&](const Abierto& a) { return a.id == id; })) continue;
        Abierto a{id, nullptr, nullptr};
        Mando m;
        m.id = static_cast<int>(id);
        if (SDL_IsGamepad(id)) {
            if (!(a.conocido = SDL_OpenGamepad(id))) continue;
            m.a_al_este = SDL_GetGamepadButtonLabel(a.conocido, SDL_GAMEPAD_BUTTON_EAST) == SDL_GAMEPAD_BUTTON_LABEL_A;
            if (const char* s = SDL_GetGamepadName(a.conocido)) m.nombre = s;
        } else {
            if (!(a.generico = SDL_OpenJoystick(id))) continue;
            // Algunos teclados y ratones se anuncian como joystick.
            if (SDL_GetNumJoystickButtons(a.generico) < 2 ||
                (SDL_GetNumJoystickAxes(a.generico) < 2 && SDL_GetNumJoystickHats(a.generico) < 1)) {
                SDL_CloseJoystick(a.generico);
                continue;
            }
            if (const char* s = SDL_GetJoystickName(a.generico)) m.nombre = s;
        }
        abiertos_.push_back(a);
        estado_.push_back(m);
    }
    SDL_free(ids);
}

const std::vector<Mando>& Mandos::leer() {
    if (!listo_) return estado_;
    SDL_Delay(4);
    SDL_Event e;
    bool cambio = estado_.empty();
    while (SDL_PollEvent(&e)) cambio |= e.type == SDL_EVENT_JOYSTICK_ADDED || e.type == SDL_EVENT_JOYSTICK_REMOVED;
    if (cambio) revisar();
    for (size_t i = 0; i < abiertos_.size(); ++i)
        estado_[i].botones = abiertos_[i].conocido ? leer_conocido(abiertos_[i].conocido) : leer_generico(abiertos_[i].generico);
    return estado_;
}

}  // namespace arcadelia
