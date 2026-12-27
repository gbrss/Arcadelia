// Un núcleo libretro cargado y un juego en marcha. Sin hilos ni plataforma:
// todo lo que hace depende solo del estado y de los botones, que es lo que
// después necesitará el juego a distancia (rollback).
#pragma once
#include <cstddef>
#include <cstdint>
#include <string>
#include <vector>

namespace arcadelia {

constexpr int PUERTOS = 4;

struct Imagen {
    int ancho = 0, alto = 0;
    float aspecto = 4.0f / 3.0f;
    std::vector<uint8_t> rgba;  // ancho * alto * 4
};

class Nucleo {
public:
    /** Si ese archivo es un núcleo que este equipo puede cargar. */
    static bool sirve(const std::string& rutaNucleo);

    Nucleo() = default;
    ~Nucleo() { cerrar(); }
    Nucleo(const Nucleo&) = delete;
    Nucleo& operator=(const Nucleo&) = delete;

    // libretro usa funciones globales: solo puede haber un Nucleo abierto a la vez.
    bool abrir(const std::string& biblioteca, const std::string& juego, const std::string& carpeta);
    void cerrar();
    bool abierto() const { return abierto_; }
    const std::string& error() const { return error_; }

    // Avanza un cuadro. Cada máscara usa los identificadores RETRO_DEVICE_ID_JOYPAD_*.
    void cuadro(const uint16_t (&botones)[PUERTOS]);
    void reiniciar();

    const Imagen& imagen() const { return imagen_; }
    std::vector<int16_t>& audio() { return audio_; }  // estéreo intercalado, el llamador lo vacía
    double cuadrosPorSegundo() const { return fps_; }
    double frecuenciaAudio() const { return hz_; }

    std::vector<uint8_t> estado() const;
    bool restaurar(const std::vector<uint8_t>& datos);

    std::vector<uint8_t> memoriaDePila() const;  // partidas guardadas por el propio juego
    void cargarMemoriaDePila(const std::vector<uint8_t>& datos);

    // Usados por las funciones globales de libretro.
    bool entorno(unsigned orden, void* datos);
    void recibirVideo(const void* datos, unsigned ancho, unsigned alto, size_t paso);
    void recibirAudio(const int16_t* datos, size_t cuadros);
    int16_t leerBoton(unsigned puerto, unsigned dispositivo, unsigned id) const;

private:
    struct Funciones;
    Funciones* f_ = nullptr;
    void* biblioteca_ = nullptr;
    bool abierto_ = false, iniciado_ = false;
    int formato_ = 0;
    double fps_ = 60.0, hz_ = 48000.0;
    uint16_t botones_[PUERTOS] = {};
    bool unBoton_ = false;  // Atari 2600: un solo botón, así que A también dispara
    Imagen imagen_;
    std::vector<int16_t> audio_;
    std::vector<uint8_t> datosJuego_;
    std::string error_, carpeta_;
};

}  // namespace arcadelia
