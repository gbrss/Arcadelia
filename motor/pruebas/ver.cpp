#define SDL_MAIN_HANDLED
#include <SDL3/SDL.h>
#include <cstdio>
#include "arcadelia/mandos.h"
int main() {
    SDL_SetLogPriorities(SDL_LOG_PRIORITY_VERBOSE);
    arcadelia::Mandos m; std::printf("abrir %d %s\n", m.abrir(), SDL_GetError());
    size_t n = 99; uint32_t b = 0; const Uint64 fin = SDL_GetTicks() + 12000;
    while (SDL_GetTicks() < fin) {
        auto& e = m.leer();
        if (e.size() != n) { n = e.size(); int c = 0; SDL_JoystickID* ids = SDL_GetJoysticks(&c);
            std::printf("abiertos %zu, SDL ve %d, error: %s\n", n, c, SDL_GetError());
            for (int i = 0; i < c; ++i) { std::printf("  %s %04x:%04x conocido=%d ruta=%s\n", SDL_GetJoystickNameForID(ids[i]), SDL_GetJoystickVendorForID(ids[i]), SDL_GetJoystickProductForID(ids[i]), SDL_IsGamepad(ids[i]), SDL_GetJoystickPathForID(ids[i]));
                if (char* mp = SDL_GetGamepadMappingForID(ids[i])) std::printf("  mapa %s\n", mp); }
            std::fflush(stdout); }
        if (n && e[0].botones != b) { b = e[0].botones; std::printf("botones %x\n", b); std::fflush(stdout); }
    }
}
