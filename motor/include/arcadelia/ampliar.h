// Más definición para los juegos de píxeles: cada píxel se vuelve 2x2 o 3x3 siguiendo
// los bordes (Scale2x y Scale3x), sin mezclar colores ni emborronar.
#pragma once
#include <cstdint>
#include <cstring>
#include <vector>

namespace arcadelia {

// `origen` es RGBA de ancho x alto; `destino` queda de (ancho*factor) x (alto*factor).
inline void ampliar(const uint8_t* origen, int ancho, int alto, int factor, std::vector<uint8_t>& destino) {
    destino.resize(size_t(ancho) * alto * factor * factor * 4);
    auto leer = [&](int x, int y) {
        x = x < 0 ? 0 : x >= ancho ? ancho - 1 : x;
        y = y < 0 ? 0 : y >= alto ? alto - 1 : y;
        uint32_t c;
        std::memcpy(&c, origen + (size_t(y) * ancho + x) * 4, 4);
        return c;
    };
    const size_t paso = size_t(ancho) * factor;
    for (int y = 0; y < alto; ++y) {
        for (int x = 0; x < ancho; ++x) {
            const uint32_t a = leer(x - 1, y - 1), b = leer(x, y - 1), c = leer(x + 1, y - 1);
            const uint32_t d = leer(x - 1, y), e = leer(x, y), f = leer(x + 1, y);
            const uint32_t g = leer(x - 1, y + 1), h = leer(x, y + 1), i = leer(x + 1, y + 1);
            uint32_t s[9] = {e, e, e, e, e, e, e, e, e};
            if (factor == 2) {
                if (b != h && d != f) {
                    s[0] = d == b ? d : e;
                    s[1] = b == f ? f : e;
                    s[2] = d == h ? d : e;
                    s[3] = h == f ? f : e;
                }
            } else if (factor == 3 && b != h && d != f) {
                s[0] = d == b ? d : e;
                s[1] = (d == b && e != c) || (b == f && e != a) ? b : e;
                s[2] = b == f ? f : e;
                s[3] = (d == b && e != g) || (d == h && e != a) ? d : e;
                s[5] = (b == f && e != i) || (h == f && e != c) ? f : e;
                s[6] = d == h ? d : e;
                s[7] = (d == h && e != i) || (h == f && e != g) ? h : e;
                s[8] = h == f ? f : e;
            }
            for (int v = 0; v < factor; ++v)
                std::memcpy(destino.data() + ((size_t(y) * factor + v) * paso + size_t(x) * factor) * 4, s + v * factor, size_t(factor) * 4);
        }
    }
}

}  // namespace arcadelia
