// Pruebas del motor con los juegos incluidos: arranque, botones, dos jugadores,
// estados (la base del juego a distancia), guardado en disco y sesión en vivo.
#include <chrono>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <filesystem>
#include <set>
#include <thread>

#include "arcadelia/ampliar.h"
#include "arcadelia/nucleo.h"
#include "arcadelia/sesion.h"
#include "libretro.h"

using namespace arcadelia;
static int fallos = 0;
#define COMPROBAR(c) do { if (!(c)) { std::printf("  FALLA línea %d: %s\n", __LINE__, #c); ++fallos; } } while (0)

static const uint16_t NADA[PUERTOS] = {};
static void avanzar(Nucleo& n, int cuadros, uint16_t j1 = 0, uint16_t j2 = 0) {
    const uint16_t b[PUERTOS] = {j1, j2, 0, 0};
    for (int i = 0; i < cuadros; ++i) n.cuadro(b);
}
static constexpr uint16_t bit(int id) { return static_cast<uint16_t>(1u << id); }
static size_t colores(const Imagen& i) {
    std::set<uint32_t> s;
    for (size_t p = 0; p + 3 < i.rgba.size(); p += 4)
        s.insert(i.rgba[p] | i.rgba[p + 1] << 8 | i.rgba[p + 2] << 16);
    return s.size();
}
static void foto(const Imagen& i, const std::string& ruta) {
    FILE* f = std::fopen(ruta.c_str(), "wb");
    std::fprintf(f, "P6\n%d %d\n255\n", i.ancho, i.alto);
    for (size_t p = 0; p < i.rgba.size(); p += 4) std::fwrite(&i.rgba[p], 1, 3, f);
    std::fclose(f);
}

int main(int argc, char** argv) {
    if (argc < 4) { std::puts("uso: pruebas <nucleo NES> <juegos incluidos> <ROMs de prueba> [carpeta de fotos]"); return 2; }
    const std::string lib = argv[1], roms = argv[2], pruebasRoms = argv[3], fotos = argc > 4 ? argv[4] : "";
    // Una carpeta temporal nueva, válida en Linux y en Windows.
    const auto carpetaTemporal = std::filesystem::temp_directory_path() /
        ("arcadelia-" + std::to_string(std::chrono::steady_clock::now().time_since_epoch().count()));
    std::filesystem::create_directories(carpetaTemporal);
    const std::string tmp = carpetaTemporal.string();

    for (const char* juego : {"thwaite", "croom"}) {
        std::printf("%s\n", juego);
        Nucleo n;
        COMPROBAR(n.abrir(lib, roms + "/" + juego + ".nes", tmp));
        if (!n.abierto()) { std::printf("  %s\n", n.error().c_str()); continue; }
        avanzar(n, 120);
        COMPROBAR(n.imagen().ancho == 256 && n.imagen().alto >= 224);
        COMPROBAR(colores(n.imagen()) > 1);
        if (!fotos.empty()) foto(n.imagen(), fotos + "/" + juego + ".ppm");
        COMPROBAR(!n.audio().empty());
        COMPROBAR(n.cuadrosPorSegundo() > 59 && n.cuadrosPorSegundo() < 61);

        // Start cambia la pantalla.
        const auto antes = n.estado();
        COMPROBAR(!antes.empty());
        for (int i = 0; i < 3; ++i) { avanzar(n, 5, bit(RETRO_DEVICE_ID_JOYPAD_START)); avanzar(n, 60); }
        const auto conStart = n.imagen().rgba;
        COMPROBAR(n.restaurar(antes));
        avanzar(n, 3 * 65);
        COMPROBAR(n.imagen().rgba != conStart);

        // Determinismo: mismo estado y mismos botones, mismo resultado.
        const auto punto = n.estado();
        auto jugar = [&] {
            for (int i = 0; i < 300; ++i)
                avanzar(n, 1, (i / 20) % 2 ? bit(RETRO_DEVICE_ID_JOYPAD_RIGHT) : bit(RETRO_DEVICE_ID_JOYPAD_A),
                        (i / 30) % 2 ? bit(RETRO_DEVICE_ID_JOYPAD_START) : bit(RETRO_DEVICE_ID_JOYPAD_DOWN));
            return n.estado();
        };
        const auto uno = jugar();
        const auto imagenUno = n.imagen().rgba;
        COMPROBAR(n.restaurar(punto));
        COMPROBAR(jugar() == uno);
        COMPROBAR(n.imagen().rgba == imagenUno);
        COMPROBAR(!n.restaurar(std::vector<uint8_t>(10, 1)));

        // Coste de guardar y restaurar (el rollback lo hará varias veces por cuadro).
        const auto t0 = std::chrono::steady_clock::now();
        for (int i = 0; i < 1000; ++i) n.restaurar(n.estado());
        const double us = std::chrono::duration<double, std::micro>(std::chrono::steady_clock::now() - t0).count() / 1000;
        std::printf("  estado: %zu bytes, guardar+restaurar %.1f us\n", n.estado().size(), us);
        COMPROBAR(us < 2000);
    }

    // Dos mandos: en Thwaite el menú elige 2 jugadores con abajo + Start.
    std::puts("dos jugadores");
    {
        Nucleo n;
        COMPROBAR(n.abrir(lib, roms + "/thwaite.nes", tmp));
        auto pulsar = [&](int id) { avanzar(n, 6, bit(id)); avanzar(n, 40); };
        avanzar(n, 90);
        pulsar(RETRO_DEVICE_ID_JOYPAD_START);
        if (!fotos.empty()) foto(n.imagen(), fotos + "/menu.ppm");
        pulsar(RETRO_DEVICE_ID_JOYPAD_DOWN);
        if (!fotos.empty()) foto(n.imagen(), fotos + "/menu2.ppm");
        pulsar(RETRO_DEVICE_ID_JOYPAD_START);
        for (int i = 0; i < 12; ++i) pulsar(RETRO_DEVICE_ID_JOYPAD_A);  // saltar el diálogo inicial
        avanzar(n, 200);
        if (!fotos.empty()) foto(n.imagen(), fotos + "/partida.ppm");
        const auto punto = n.estado();
        avanzar(n, 60);
        const auto quieto = n.imagen().rgba;
        n.restaurar(punto);
        avanzar(n, 60, 0, bit(RETRO_DEVICE_ID_JOYPAD_LEFT));
        COMPROBAR(n.imagen().rgba != quieto);  // el mando 2 mueve su mira
        if (!fotos.empty()) foto(n.imagen(), fotos + "/jugador2.ppm");
    }

    // Las demás consolas: abren, dibujan en su tamaño y guardan y cargan el estado.
    {
        const std::string nucleos = std::filesystem::u8path(lib).parent_path().u8string();
        const std::string ext = std::filesystem::u8path(lib).extension().u8string();
        // PC Engine no tiene un juego libre de prueba: uno en blanco basta para ver que el núcleo abre.
        const std::string vacio = tmp + "/vacio.pce";
        COMPROBAR(escribirArchivo(vacio, std::vector<uint8_t>(32768, 0xea)));
        // Para las de Atari, SNK y Bandai, igual: un cartucho en blanco con lo mínimo para arrancar.
        auto cartucho = [&](const char* nombre, std::vector<uint8_t> datos) {
            const std::string ruta = tmp + "/" + nombre;
            COMPROBAR(escribirArchivo(ruta, datos));
            return ruta;
        };
        std::vector<uint8_t> a26(4096, 0xea), a78(32768, 0xea), lnx(64 + 65536, 0), ngp(65536, 0), ws(65536, 0x90);
        a26[0] = 0x4c; a26[1] = 0x00; a26[2] = 0xf0; a26[0xffd] = 0xf0; a26[0xffc] = 0x00;
        a78[0x7ffc] = 0x00; a78[0x7ffd] = 0x80;
        std::memcpy(lnx.data(), "LYNX", 4); lnx[5] = 1; lnx[8] = 1;
        std::memcpy(ngp.data(), " LICENSED BY SNK CORPORATION", 28); ngp[0x1c] = 0x40; ngp[0x1e] = 0x20; ngp[0x40] = 0x1a;
        ws[0xfff0] = 0xea; ws[0xfff3] = 0x00; ws[0xfff4] = 0xf0;
        struct Consola { const char* nucleo; std::string juego; int ancho, alto, colores; };
        const Consola consolas[] = {
            {"gambatte", pruebasRoms + "/dmg-acid2.gb", 160, 144, 3},
            {"gambatte", pruebasRoms + "/cgb-acid2.gbc", 160, 144, 5},
            {"mgba", pruebasRoms + "/hello.gba", 240, 160, 2},
            {"mgba", pruebasRoms + "/stripes.gba", 240, 160, 2},
            {"pcefast", vacio, 0, 0, 0},
            {"stella", cartucho("vacio.a26", a26), 0, 0, 0},
            {"prosystem", cartucho("vacio.a78", a78), 0, 0, 0},
            {"handy", cartucho("vacio.lnx", lnx), 160, 102, 0},
            {"neopop", cartucho("vacio.ngp", ngp), 160, 152, 0},
            {"cygne", cartucho("vacio.ws", ws), 224, 144, 0},
        };
        for (const auto& c : consolas) {
            std::printf("%s con %s\n", c.nucleo, std::filesystem::u8path(c.juego).filename().u8string().c_str());
            Nucleo n;
            COMPROBAR(n.abrir(nucleos + "/lib" + c.nucleo + ext, c.juego, tmp));
            if (!n.abierto()) { std::printf("  %s\n", n.error().c_str()); continue; }
            avanzar(n, 90);
            const auto& i = n.imagen();
            std::printf("  %d x %d, aspecto %.2f, %zu colores, audio %.0f Hz\n",
                        i.ancho, i.alto, i.aspecto, colores(i), n.frecuenciaAudio());
            if (c.ancho) COMPROBAR(i.ancho == c.ancho && i.alto == c.alto);
            COMPROBAR(i.ancho > 0 && i.rgba.size() == size_t(i.ancho) * i.alto * 4);
            COMPROBAR(colores(i) >= size_t(c.colores));
            COMPROBAR(!n.audio().empty());
            if (!fotos.empty() && c.colores) foto(i, fotos + "/" + std::filesystem::u8path(c.juego).filename().u8string() + ".ppm");
            const auto estado = n.estado();
            COMPROBAR(!estado.empty());
            avanzar(n, 5);
            COMPROBAR(n.restaurar(estado));
        }
    }

    std::puts("más definición");
    {
        // Una diagonal de 2x2: al ampliar, el escalón se redondea sin inventar colores.
        const uint32_t n = 0xff000000u, b = 0xffffffffu;
        const uint32_t origen[] = {n, b, b,  b, n, b,  b, b, n};
        for (int factor : {2, 3}) {
            std::vector<uint8_t> d;
            ampliar(reinterpret_cast<const uint8_t*>(origen), 3, 3, factor, d);
            COMPROBAR(d.size() == size_t(9 * factor * factor * 4));
            std::set<uint32_t> usados;
            size_t negros = 0;
            for (size_t p = 0; p < d.size(); p += 4) {
                uint32_t c;
                std::memcpy(&c, &d[p], 4);
                usados.insert(c);
                negros += c == n;
            }
            COMPROBAR(usados.size() == 2);
            COMPROBAR(negros != size_t(3 * factor * factor));  // no es solo repetir píxeles
        }
    }

    std::puts("sesión en vivo");
    {
        Sesion s;
        COMPROBAR(s.abrir(lib, roms + "/thwaite.nes", tmp, false));
        Imagen img;
        uint64_t serie = 0;
        std::this_thread::sleep_for(std::chrono::seconds(1));
        COMPROBAR(s.imagen(img, serie));
        std::printf("  %llu cuadros en 1 s\n", static_cast<unsigned long long>(serie));
        COMPROBAR(serie > 50 && serie < 70);
        s.pausar(true);
        std::this_thread::sleep_for(std::chrono::milliseconds(100));
        s.imagen(img, serie);
        std::this_thread::sleep_for(std::chrono::milliseconds(200));
        COMPROBAR(!s.imagen(img, serie));
        COMPROBAR(s.guardar(tmp + "/a.estado"));
        COMPROBAR(s.cargar(tmp + "/a.estado"));
        COMPROBAR(!s.cargar(tmp + "/no-existe"));
        s.pausar(false);
    }
    {
        Sesion s;
        COMPROBAR(!s.abrir(lib, tmp + "/nada.nes", tmp, false));
        COMPROBAR(!s.error().empty());
        COMPROBAR(s.abrir(lib, roms + "/croom.nes", tmp, false));
    }

    std::printf(fallos ? "%d FALLOS\n" : "TODO BIEN\n", fallos);
    return fallos != 0;
}
