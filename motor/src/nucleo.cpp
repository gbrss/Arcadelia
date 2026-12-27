#include "arcadelia/nucleo.h"

#ifdef _WIN32
#include "archivos.h"
#else
#include <dlfcn.h>
#endif

#include <cstdarg>
#include <cstdio>
#include <cstring>
#include <type_traits>

#include "libretro.h"

namespace arcadelia {
namespace {

Nucleo* actual = nullptr;

bool entornoGlobal(unsigned orden, void* datos) { return actual && actual->entorno(orden, datos); }
void videoGlobal(const void* d, unsigned a, unsigned h, size_t p) { if (actual) actual->recibirVideo(d, a, h, p); }
void audioGlobal(int16_t i, int16_t d) {
    const int16_t par[2] = {i, d};
    if (actual) actual->recibirAudio(par, 1);
}
size_t audioLoteGlobal(const int16_t* d, size_t n) {
    if (actual) actual->recibirAudio(d, n);
    return n;
}
void sondeoGlobal() {}
int16_t botonGlobal(unsigned puerto, unsigned disp, unsigned, unsigned id) {
    return actual ? actual->leerBoton(puerto, disp, id) : 0;
}
void registroGlobal(enum retro_log_level, const char*, ...) {}

#ifdef _WIN32
void* abrirBiblioteca(const std::string& ruta) { return reinterpret_cast<void*>(LoadLibraryW(ancho(ruta).c_str())); }
void* simbolo(void* b, const char* n) { return reinterpret_cast<void*>(GetProcAddress(static_cast<HMODULE>(b), n)); }
void cerrarBiblioteca(void* b) { FreeLibrary(static_cast<HMODULE>(b)); }
std::string falloBiblioteca() { return "error " + std::to_string(GetLastError()) + " de Windows"; }
#else
void* abrirBiblioteca(const std::string& ruta) { return dlopen(ruta.c_str(), RTLD_NOW | RTLD_LOCAL); }
void* simbolo(void* b, const char* n) { return dlsym(b, n); }
void cerrarBiblioteca(void* b) { dlclose(b); }
std::string falloBiblioteca() { const char* e = dlerror(); return e ? e : ""; }
#endif

// El juego completo en memoria, con un tope que ningún cartucho alcanza.
std::vector<uint8_t> leerJuego(const std::string& ruta) {
#ifdef _WIN32
    FILE* f = _wfopen(ancho(ruta).c_str(), L"rb");
#else
    FILE* f = std::fopen(ruta.c_str(), "rb");
#endif
    if (!f) return {};
    std::vector<uint8_t> datos;
    uint8_t trozo[1 << 16];
    size_t n;
    while (datos.size() <= (128u << 20) && (n = std::fread(trozo, 1, sizeof(trozo), f)) > 0)
        datos.insert(datos.end(), trozo, trozo + n);
    std::fclose(f);
    if (datos.size() > (128u << 20)) datos.clear();
    return datos;
}

}  // namespace

struct Nucleo::Funciones {
    decltype(&retro_set_environment) set_environment;
    decltype(&retro_set_video_refresh) set_video_refresh;
    decltype(&retro_set_audio_sample) set_audio_sample;
    decltype(&retro_set_audio_sample_batch) set_audio_sample_batch;
    decltype(&retro_set_input_poll) set_input_poll;
    decltype(&retro_set_input_state) set_input_state;
    decltype(&retro_set_controller_port_device) set_controller_port_device;
    decltype(&retro_init) init;
    decltype(&retro_deinit) deinit;
    decltype(&retro_get_system_info) get_system_info;
    decltype(&retro_get_system_av_info) get_system_av_info;
    decltype(&retro_load_game) load_game;
    decltype(&retro_unload_game) unload_game;
    decltype(&retro_run) run;
    decltype(&retro_reset) reset;
    decltype(&retro_serialize_size) serialize_size;
    decltype(&retro_serialize) serialize;
    decltype(&retro_unserialize) unserialize;
    decltype(&retro_get_memory_data) get_memory_data;
    decltype(&retro_get_memory_size) get_memory_size;
};

bool Nucleo::sirve(const std::string& rutaNucleo) {
    void* b = abrirBiblioteca(rutaNucleo);
    if (!b) return false;
    const bool si = simbolo(b, "retro_run") && simbolo(b, "retro_load_game");
    cerrarBiblioteca(b);
    return si;
}

bool Nucleo::abrir(const std::string& biblioteca, const std::string& juego, const std::string& carpeta) {
    cerrar();
    if (actual) { error_ = "Ya hay un juego abierto"; return false; }
    biblioteca_ = abrirBiblioteca(biblioteca);
    if (!biblioteca_) { error_ = "No se pudo cargar el núcleo: " + falloBiblioteca(); return false; }

    f_ = new Funciones{};
    bool completo = true;
    auto buscar = [&](auto& destino, const char* nombre) {
        destino = reinterpret_cast<std::remove_reference_t<decltype(destino)>>(simbolo(biblioteca_, nombre));
        completo = completo && destino;
    };
#define BUSCAR(n) buscar(f_->n, "retro_" #n)
    BUSCAR(set_environment); BUSCAR(set_video_refresh); BUSCAR(set_audio_sample);
    BUSCAR(set_audio_sample_batch); BUSCAR(set_input_poll); BUSCAR(set_input_state);
    BUSCAR(set_controller_port_device); BUSCAR(init); BUSCAR(deinit);
    BUSCAR(get_system_info); BUSCAR(get_system_av_info); BUSCAR(load_game); BUSCAR(unload_game); BUSCAR(run);
    BUSCAR(reset); BUSCAR(serialize_size); BUSCAR(serialize); BUSCAR(unserialize);
    BUSCAR(get_memory_data); BUSCAR(get_memory_size);
#undef BUSCAR
    if (!completo) { error_ = "El archivo no es un núcleo libretro"; cerrar(); return false; }

    carpeta_ = carpeta;
    formato_ = RETRO_PIXEL_FORMAT_0RGB1555;
    actual = this;
    f_->set_environment(entornoGlobal);
    f_->init();
    iniciado_ = true;
    f_->set_video_refresh(videoGlobal);
    f_->set_audio_sample(audioGlobal);
    f_->set_audio_sample_batch(audioLoteGlobal);
    f_->set_input_poll(sondeoGlobal);
    f_->set_input_state(botonGlobal);

    retro_game_info info{};
    info.path = juego.c_str();
    // Algunos núcleos abren el archivo ellos; a los demás hay que darles el contenido.
    retro_system_info sistema{};
    f_->get_system_info(&sistema);
    unBoton_ = sistema.library_name && std::strncmp(sistema.library_name, "Stella", 6) == 0;
    if (!sistema.need_fullpath) {
        datosJuego_ = leerJuego(juego);
        if (datosJuego_.empty()) { error_ = "No se pudo leer el juego"; cerrar(); return false; }
        info.data = datosJuego_.data();
        info.size = datosJuego_.size();
    }
    if (!f_->load_game(&info)) { error_ = "El núcleo no pudo abrir el juego"; cerrar(); return false; }
    abierto_ = true;
    for (unsigned p = 0; p < 2; ++p) f_->set_controller_port_device(p, RETRO_DEVICE_JOYPAD);

    retro_system_av_info av{};
    f_->get_system_av_info(&av);
    fps_ = av.timing.fps > 1 ? av.timing.fps : 60.0;
    hz_ = av.timing.sample_rate > 1 ? av.timing.sample_rate : 48000.0;
    if (av.geometry.aspect_ratio > 0) imagen_.aspecto = av.geometry.aspect_ratio;
    else if (av.geometry.base_height > 0) imagen_.aspecto = float(av.geometry.base_width) / av.geometry.base_height;
    return true;
}

void Nucleo::cerrar() {
    if (f_ && abierto_) f_->unload_game();
    if (f_ && iniciado_) f_->deinit();
    abierto_ = iniciado_ = false;
    delete f_;
    f_ = nullptr;
    if (biblioteca_) cerrarBiblioteca(biblioteca_);
    biblioteca_ = nullptr;
    if (actual == this) actual = nullptr;
    imagen_ = Imagen{};
    audio_.clear();
    datosJuego_.clear();
}

void Nucleo::cuadro(const uint16_t (&botones)[PUERTOS]) {
    if (!abierto_) return;
    std::memcpy(botones_, botones, sizeof(botones_));
    if (unBoton_) for (auto& b : botones_) b |= (b >> RETRO_DEVICE_ID_JOYPAD_A) & 1;  // B es el bit 0
    f_->run();
}

void Nucleo::reiniciar() { if (abierto_) f_->reset(); }

std::vector<uint8_t> Nucleo::estado() const {
    if (!abierto_) return {};
    std::vector<uint8_t> datos(f_->serialize_size());
    if (datos.empty() || !f_->serialize(datos.data(), datos.size())) return {};
    return datos;
}

bool Nucleo::restaurar(const std::vector<uint8_t>& datos) {
    if (!abierto_ || datos.empty() || datos.size() != f_->serialize_size()) return false;
    return f_->unserialize(datos.data(), datos.size());
}

std::vector<uint8_t> Nucleo::memoriaDePila() const {
    if (!abierto_) return {};
    auto* p = static_cast<uint8_t*>(f_->get_memory_data(RETRO_MEMORY_SAVE_RAM));
    size_t n = f_->get_memory_size(RETRO_MEMORY_SAVE_RAM);
    return p ? std::vector<uint8_t>(p, p + n) : std::vector<uint8_t>{};
}

void Nucleo::cargarMemoriaDePila(const std::vector<uint8_t>& datos) {
    if (!abierto_) return;
    auto* p = static_cast<uint8_t*>(f_->get_memory_data(RETRO_MEMORY_SAVE_RAM));
    if (p && datos.size() == f_->get_memory_size(RETRO_MEMORY_SAVE_RAM)) std::memcpy(p, datos.data(), datos.size());
}

bool Nucleo::entorno(unsigned orden, void* datos) {
    switch (orden) {
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            int f = *static_cast<const retro_pixel_format*>(datos);
            if (f != RETRO_PIXEL_FORMAT_0RGB1555 && f != RETRO_PIXEL_FORMAT_RGB565 && f != RETRO_PIXEL_FORMAT_XRGB8888) return false;
            formato_ = f;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_CAN_DUPE: *static_cast<bool*>(datos) = true; return true;
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            *static_cast<const char**>(datos) = carpeta_.c_str();
            return true;
        // Geolith parte como consola de casa: se le pide la recreativa (MVS), cuya BIOS es neogeo.zip.
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto* v = static_cast<retro_variable*>(datos);
            if (!v->key) return false;
            if (std::strcmp(v->key, "geolith_system_type") == 0) v->value = "mvs";
            else if (std::strcmp(v->key, "geolith_region") == 0) v->value = "eu";
            else return false;
            return true;
        }
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            static_cast<retro_log_callback*>(datos)->log = registroGlobal;
            return true;
        case RETRO_ENVIRONMENT_SET_GEOMETRY: {
            const float a = static_cast<const retro_game_geometry*>(datos)->aspect_ratio;
            if (a > 0) imagen_.aspecto = a;
            return true;
        }
        default: return false;
    }
}

void Nucleo::recibirVideo(const void* datos, unsigned ancho, unsigned alto, size_t paso) {
    if (!datos) return;  // cuadro repetido
    imagen_.ancho = static_cast<int>(ancho);
    imagen_.alto = static_cast<int>(alto);
    imagen_.rgba.resize(static_cast<size_t>(ancho) * alto * 4);
    uint8_t* d = imagen_.rgba.data();
    for (unsigned y = 0; y < alto; ++y) {
        const uint8_t* fila = static_cast<const uint8_t*>(datos) + y * paso;
        for (unsigned x = 0; x < ancho; ++x, d += 4) {
            if (formato_ == RETRO_PIXEL_FORMAT_XRGB8888) {
                uint32_t v;
                std::memcpy(&v, fila + x * 4, 4);
                d[0] = (v >> 16) & 255; d[1] = (v >> 8) & 255; d[2] = v & 255;
            } else if (formato_ == RETRO_PIXEL_FORMAT_0RGB1555) {
                uint16_t v;
                std::memcpy(&v, fila + x * 2, 2);
                const int r = (v >> 10) & 31, g = (v >> 5) & 31, b = v & 31;
                d[0] = (r << 3) | (r >> 2); d[1] = (g << 3) | (g >> 2); d[2] = (b << 3) | (b >> 2);
            } else {
                uint16_t v;
                std::memcpy(&v, fila + x * 2, 2);
                const int r = v >> 11, g = (v >> 5) & 63, b = v & 31;
                d[0] = (r << 3) | (r >> 2); d[1] = (g << 2) | (g >> 4); d[2] = (b << 3) | (b >> 2);
            }
            d[3] = 255;
        }
    }
}

void Nucleo::recibirAudio(const int16_t* datos, size_t cuadros) {
    if (audio_.size() < 1u << 18) audio_.insert(audio_.end(), datos, datos + cuadros * 2);
}

int16_t Nucleo::leerBoton(unsigned puerto, unsigned dispositivo, unsigned id) const {
    if (puerto >= PUERTOS || (dispositivo & RETRO_DEVICE_MASK) != RETRO_DEVICE_JOYPAD) return 0;
    if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(botones_[puerto]);
    return id < 16 ? (botones_[puerto] >> id) & 1 : 0;
}

}  // namespace arcadelia
