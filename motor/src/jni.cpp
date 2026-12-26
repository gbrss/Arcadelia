// Puente entre la app (Android, Windows y Linux) y el motor. Las llamadas llegan del hilo principal.
#include <jni.h>
#ifdef __ANDROID__
#include <android/bitmap.h>
#endif

#include <algorithm>
#include <cstring>

#include "arcadelia/ampliar.h"
#include "arcadelia/sesion.h"

using namespace arcadelia;

namespace {
Sesion sesion;
Imagen cuadro;
uint64_t serie = 0;

std::string texto(JNIEnv* env, jstring s) {
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string r = c ? c : "";
    if (c) env->ReleaseStringUTFChars(s, c);
    return r;
}
}  // namespace

#define JNI(tipo, nombre) extern "C" JNIEXPORT tipo JNICALL Java_cl_kadmiel_arcadelia_MotorNativo_##nombre

JNI(jboolean, abrir)(JNIEnv* env, jobject, jstring nucleo, jstring juego, jstring carpeta) {
    cuadro = Imagen{};
    return sesion.abrir(texto(env, nucleo), texto(env, juego), texto(env, carpeta));
}
JNI(void, cerrar)(JNIEnv*, jobject) { sesion.cerrar(); }
JNI(void, botones)(JNIEnv*, jobject, jint puerto, jint mascara) { sesion.botones(puerto, static_cast<uint16_t>(mascara)); }
JNI(void, pausar)(JNIEnv*, jobject, jboolean pausa) { sesion.pausar(pausa); }
JNI(void, reiniciar)(JNIEnv*, jobject) { sesion.reiniciar(); }
JNI(jboolean, guardar)(JNIEnv* env, jobject, jstring archivo) { return sesion.guardar(texto(env, archivo)); }
JNI(jboolean, cargar)(JNIEnv* env, jobject, jstring archivo) { return sesion.cargar(texto(env, archivo)); }

// Toma el último cuadro, ampliado si se pide más definición. Devuelve null si no hay uno nuevo.
namespace {
int factorPuesto = 1;
std::vector<uint8_t> ampliado;

const uint8_t* nuevoCuadro(int factor, int& ancho, int& alto) {
    factor = factor < 1 ? 1 : factor > 3 ? 3 : factor;
    if (factor != factorPuesto) { factorPuesto = factor; serie = 0; }  // en pausa también se redibuja
    if (!sesion.imagen(cuadro, serie)) return nullptr;
    ancho = std::min<int>(cuadro.ancho, 256);
    alto = std::min<int>(cuadro.alto, 240);
    const uint8_t* datos = cuadro.rgba.data();
    if (ancho != int(cuadro.ancho)) return nullptr;  // la NES no pasa de 256
    if (factor > 1) {
        arcadelia::ampliar(datos, ancho, alto, factor, ampliado);
        datos = ampliado.data();
        ancho *= factor;
        alto *= factor;
    }
    return datos;
}
}  // namespace

#ifdef __ANDROID__
// Copia el último cuadro en el mapa de bits (RGBA_8888). Devuelve false si no hay uno nuevo.
JNI(jboolean, imagen)(JNIEnv* env, jobject, jobject mapa, jint factor) {
    int ancho = 0, alto = 0;
    const uint8_t* datos = nuevoCuadro(factor, ancho, alto);
    if (!datos) return false;
    AndroidBitmapInfo info{};
    void* pixeles = nullptr;
    if (AndroidBitmap_getInfo(env, mapa, &info) != 0 || info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return false;
    if (AndroidBitmap_lockPixels(env, mapa, &pixeles) != 0) return false;
    const int filas = std::min<int>(alto, info.height);
    const size_t fila = 4u * std::min<int>(ancho, info.width);
    for (int y = 0; y < filas; ++y)
        std::memcpy(static_cast<uint8_t*>(pixeles) + y * info.stride, datos + size_t(y) * ancho * 4, fila);
    AndroidBitmap_unlockPixels(env, mapa);
    return true;
}
#else

// En el computador el cuadro se copia en un arreglo de bytes RGBA de (256 x factor) x (240 x factor).
JNI(jboolean, imagen)(JNIEnv* env, jobject, jbyteArray destino, jint factor) {
    int ancho = 0, alto = 0;
    const uint8_t* datos = nuevoCuadro(factor, ancho, alto);
    if (!datos) return false;
    const jsize cabe = env->GetArrayLength(destino);
    const int paso = 1024 * factorPuesto;
    for (int y = 0; y < alto && (y + 1) * paso <= cabe; ++y)
        env->SetByteArrayRegion(destino, y * paso, ancho * 4, reinterpret_cast<const jbyte*>(datos + size_t(y) * ancho * 4));
    return true;
}
#endif
