// Abrir archivos con nombres en UTF-8 también en Windows (usuarios con tildes o eñes).
#pragma once
#include <cstdio>
#include <string>

#ifdef _WIN32
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <windows.h>
#endif

namespace arcadelia {

#ifdef _WIN32
inline std::wstring ancho(const std::string& s) {
    const int n = MultiByteToWideChar(CP_UTF8, 0, s.c_str(), -1, nullptr, 0);
    if (n <= 1) return std::wstring();
    std::wstring r(static_cast<size_t>(n), L'\0');
    MultiByteToWideChar(CP_UTF8, 0, s.c_str(), -1, &r[0], n);
    r.resize(static_cast<size_t>(n - 1));
    return r;
}
inline FILE* abrirArchivo(const std::string& ruta, const char* modo) {
    return _wfopen(ancho(ruta).c_str(), ancho(modo).c_str());
}
// En Windows rename no pisa un archivo que ya existe.
inline bool reemplazar(const std::string& de, const std::string& a) {
    return MoveFileExW(ancho(de).c_str(), ancho(a).c_str(), MOVEFILE_REPLACE_EXISTING) != 0;
}
#else
inline FILE* abrirArchivo(const std::string& ruta, const char* modo) { return std::fopen(ruta.c_str(), modo); }
inline bool reemplazar(const std::string& de, const std::string& a) { return std::rename(de.c_str(), a.c_str()) == 0; }
#endif

}  // namespace arcadelia
