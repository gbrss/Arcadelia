#include "sonido.h"

#include <algorithm>
#include <atomic>
#include <vector>

#define MA_NO_DECODING
#define MA_NO_ENCODING
#define MA_NO_GENERATION
#define MA_NO_RESOURCE_MANAGER
#define MA_NO_NODE_GRAPH
#define MA_NO_ENGINE
#define MINIAUDIO_IMPLEMENTATION
#include "miniaudio.h"

namespace arcadelia {

struct Sonido::Interno {
    static constexpr size_t N = 1 << 14;  // cuadros estéreo
    ma_device equipo{};
    std::vector<int16_t> anillo = std::vector<int16_t>(N * 2);
    std::atomic<size_t> leido{0}, escrito{0};
    static constexpr ma_uint32 SALIDA = 48000;  // la que todos los equipos tienen
    size_t objetivo = SALIDA / 20;  // 50 ms
    double razon = 1.0;             // cuadros del juego por cada cuadro del equipo
    double fase = 0.0;
    int16_t previo[2] = {};

    static void pedir(ma_device* d, void* salida, const void*, ma_uint32 n) {
        auto* s = static_cast<Interno*>(d->pUserData);
        auto* o = static_cast<int16_t*>(salida);
        size_t l = s->leido.load(std::memory_order_relaxed);
        const size_t e = s->escrito.load(std::memory_order_acquire);
        for (ma_uint32 i = 0; i < n; ++i) {
            if (l != e) {
                o[i * 2] = s->anillo[(l % N) * 2];
                o[i * 2 + 1] = s->anillo[(l % N) * 2 + 1];
                ++l;
            } else {
                o[i * 2] = o[i * 2 + 1] = 0;
            }
        }
        s->leido.store(l, std::memory_order_release);
    }
};

std::unique_ptr<Sonido> Sonido::abrir(double frecuencia) {
    std::unique_ptr<Sonido> s(new Sonido());
    s->i_ = new Interno();
    ma_device_config c = ma_device_config_init(ma_device_type_playback);
    c.playback.format = ma_format_s16;
    c.playback.channels = 2;
    // Cada consola suena a su ritmo (32 a 65 kHz); pedirle al equipo uno raro tumbaba el
    // audio de Android 6, así que se convierte aquí y se abre siempre a 48 kHz.
    c.sampleRate = Interno::SALIDA;
    s->i_->razon = frecuencia / Interno::SALIDA;
    c.performanceProfile = ma_performance_profile_low_latency;
    c.dataCallback = Interno::pedir;
    c.pUserData = s->i_;
    c.aaudio.usage = ma_aaudio_usage_game;
    if (ma_device_init(nullptr, &c, &s->i_->equipo) != MA_SUCCESS) {
        delete s->i_;
        s->i_ = nullptr;
        return nullptr;
    }
    ma_device_start(&s->i_->equipo);
    return s;
}

Sonido::~Sonido() {
    if (!i_) return;
    ma_device_uninit(&i_->equipo);
    delete i_;
}

void Sonido::pausar(bool pausa) {
    if (pausa) ma_device_stop(&i_->equipo); else ma_device_start(&i_->equipo);
}

void Sonido::escribir(const int16_t* a, size_t n) {
    Interno& s = *i_;
    size_t e = s.escrito.load(std::memory_order_relaxed);
    const size_t l = s.leido.load(std::memory_order_acquire);
    const size_t lleno = e - l;
    // Hasta ±0,5 %: no se percibe en el tono.
    const double desvio = std::clamp((static_cast<double>(lleno) - s.objetivo) / s.objetivo, -1.0, 1.0);
    const double paso = s.razon * (1.0 + desvio * 0.005);
    size_t libres = Interno::N - lleno;
    while (s.fase < n && libres > 0) {
        const size_t j = static_cast<size_t>(s.fase);
        const double t = s.fase - j;
        for (int c = 0; c < 2; ++c) {
            const int antes = j == 0 ? s.previo[c] : a[(j - 1) * 2 + c];
            s.anillo[(e % Interno::N) * 2 + c] = static_cast<int16_t>(antes + (a[j * 2 + c] - antes) * t);
        }
        ++e;
        --libres;
        s.fase += paso;
    }
    s.fase = std::max(0.0, s.fase - n);
    if (n) { s.previo[0] = a[(n - 1) * 2]; s.previo[1] = a[(n - 1) * 2 + 1]; }
    s.escrito.store(e, std::memory_order_release);
}

}  // namespace arcadelia
