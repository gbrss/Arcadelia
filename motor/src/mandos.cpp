#include "arcadelia/mandos.h"

#define SDL_MAIN_HANDLED  // el programa es de Java, no de SDL
#include <SDL3/SDL.h>
#include <SDL3/SDL_main.h>

#include <algorithm>
#include <cstdlib>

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

void cerrar_uno(SDL_Gamepad* conocido, SDL_Joystick* generico) {
    if (conocido) SDL_CloseGamepad(conocido);
    if (generico) SDL_CloseJoystick(generico);
}

uint64_t leer_crudo(SDL_Joystick* j) {
    uint64_t m = 0;
    for (int i = 0, n = std::min(SDL_GetNumJoystickButtons(j), 32); i < n; ++i)
        if (SDL_GetJoystickButton(j, i)) m |= uint64_t(1) << i;
    for (int i = 0, n = std::min(SDL_GetNumJoystickAxes(j), 8); i < n; ++i) {
        // Un gatillo descansa en un extremo, no al centro.
        Sint16 reposo = 0;
        if (!SDL_GetJoystickAxisInitialState(j, i, &reposo) || std::abs(int(reposo)) < 32767) reposo = 0;
        const int v = SDL_GetJoystickAxis(j, i) - reposo;
        if (v < -CENTRO) m |= uint64_t(1) << (32 + i * 2);
        if (v > CENTRO) m |= uint64_t(1) << (33 + i * 2);
    }
    for (int i = 0, n = std::min(SDL_GetNumJoystickHats(j), 2); i < n; ++i)
        m |= uint64_t(SDL_GetJoystickHat(j, i) & 0xf) << (48 + i * 4);
    return m;
}

std::string describir(SDL_JoystickID id, SDL_Joystick* j, const std::string& fallo) {
    char t[256];
    SDL_snprintf(t, sizeof t, "%s [%04x:%04x v%04x] %s", SDL_GetJoystickNameForID(id) ? SDL_GetJoystickNameForID(id) : "?",
                 SDL_GetJoystickVendorForID(id), SDL_GetJoystickProductForID(id), SDL_GetJoystickProductVersionForID(id),
                 SDL_IsGamepad(id) ? "conocido" : "generico");
    std::string s = t;
    if (j) {
        SDL_snprintf(t, sizeof t, ", %d botones, %d ejes, %d cruces", SDL_GetNumJoystickButtons(j), SDL_GetNumJoystickAxes(j), SDL_GetNumJoystickHats(j));
        s += t;
    }
    if (!fallo.empty()) s += "\n  fallo: " + fallo;
    if (const char* r = SDL_GetJoystickPathForID(id)) s += std::string("\n  ruta: ") + r;
    if (char* m = SDL_GetGamepadMappingForID(id)) { s += std::string("\n  mapa: ") + m; SDL_free(m); }
    return s + "\n";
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
    for (auto& a : abiertos_) cerrar_uno(a.conocido, a.generico);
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
        cerrar_uno(a.conocido, a.generico);
        abiertos_.erase(abiertos_.begin() + i);
        estado_.erase(estado_.begin() + i);
    }
    diagnostico_.clear();
    for (int i = 0; i < n; ++i) {
        const SDL_JoystickID id = ids[i];
        const auto ya = std::find_if(abiertos_.begin(), abiertos_.end(), [&](const Abierto& a) { return a.id == id; });
        const bool nuevo = ya == abiertos_.end();
        const size_t donde = nuevo ? abiertos_.size() : size_t(ya - abiertos_.begin());
        Abierto a = nuevo ? Abierto{id, nullptr, nullptr} : *ya;
        Mando m = nuevo ? Mando{} : estado_[donde];
        SDL_Joystick* j = a.conocido ? SDL_GetGamepadJoystick(a.conocido) : a.generico;
        if (!j) {
            m.id = static_cast<int>(id);
            if (const char* s = SDL_GetJoystickNameForID(id)) m.nombre = s;
            char guid[33];
            SDL_GUIDToString(SDL_GetJoystickGUIDForID(id), guid, sizeof guid);
            m.modelo = guid;
            SDL_ClearError();
            if (SDL_IsGamepad(id)) a.conocido = SDL_OpenGamepad(id);
            // Si falla como mando conocido, todavía puede servir con los botones asignados a mano.
            if (!a.conocido) a.generico = SDL_OpenJoystick(id);
            j = a.conocido ? SDL_GetGamepadJoystick(a.conocido) : a.generico;
            m.fallo = j ? "" : (*SDL_GetError() ? SDL_GetError() : "no se pudo abrir");
            if (a.conocido) {
                m.a_al_este = SDL_GetGamepadButtonLabel(a.conocido, SDL_GAMEPAD_BUTTON_EAST) == SDL_GAMEPAD_BUTTON_LABEL_A;
                if (const char* s = SDL_GetGamepadName(a.conocido)) m.nombre = s;
            } else if (j && SDL_GetNumJoystickButtons(j) < 2) {
                // Algunos teclados y ratones se anuncian como joystick.
                diagnostico_ += describir(id, j, "ignorado");
                SDL_CloseJoystick(a.generico);
                continue;
            }
        }
        diagnostico_ += describir(id, j, m.fallo);
        if (nuevo) { abiertos_.push_back(a); estado_.push_back(m); }
        else { abiertos_[donde] = a; estado_[donde] = m; }
    }
    SDL_free(ids);
    ++serie_;
}

const std::vector<Mando>& Mandos::leer() {
    if (!listo_) return estado_;
    SDL_Delay(4);
    SDL_Event e;
    bool cambio = serie_ == 0;
    while (SDL_PollEvent(&e)) cambio |= e.type == SDL_EVENT_JOYSTICK_ADDED || e.type == SDL_EVENT_JOYSTICK_REMOVED;
    // Uno que no abrió puede estar ocupado por otro programa: se insiste cada tanto.
    const bool falta = std::any_of(estado_.begin(), estado_.end(), [](const Mando& m) { return !m.fallo.empty(); });
    if (falta && SDL_GetTicks() > reintento_) { cambio = true; reintento_ = SDL_GetTicks() + 3000; }
    if (cambio) revisar();
    for (size_t i = 0; i < abiertos_.size(); ++i) {
        const auto& a = abiertos_[i];
        estado_[i].botones = a.conocido ? leer_conocido(a.conocido) : a.generico ? leer_generico(a.generico) : 0;
        SDL_Joystick* j = a.conocido ? SDL_GetGamepadJoystick(a.conocido) : a.generico;
        estado_[i].crudo = j ? leer_crudo(j) : 0;
    }
    return estado_;
}

}  // namespace arcadelia
