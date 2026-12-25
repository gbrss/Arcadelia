// Puente entre la app (Android, Windows y Linux) y el motor. Las llamadas llegan del hilo principal.
#include <jni.h>
#ifdef __ANDROID__
#include <android/bitmap.h>
#endif

#include <algorithm>
#include <cstring>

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

#ifdef __ANDROID__
// Copia el último cuadro en el mapa de bits (RGBA_8888). Devuelve false si no hay uno nuevo.
JNI(jboolean, imagen)(JNIEnv* env, jobject, jobject mapa) {
    if (!sesion.imagen(cuadro, serie)) return false;
    AndroidBitmapInfo info{};
    void* pixeles = nullptr;
    if (AndroidBitmap_getInfo(env, mapa, &info) != 0 || info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return false;
    if (AndroidBitmap_lockPixels(env, mapa, &pixeles) != 0) return false;
    const int alto = std::min<int>(cuadro.alto, info.height);
    const size_t fila = 4u * std::min<int>(cuadro.ancho, info.width);
    for (int y = 0; y < alto; ++y)
        std::memcpy(static_cast<uint8_t*>(pixeles) + y * info.stride, cuadro.rgba.data() + size_t(y) * cuadro.ancho * 4, fila);
    AndroidBitmap_unlockPixels(env, mapa);
    return true;
}
#else

// En el computador el cuadro se copia en un arreglo de bytes RGBA de 256 x 240.
JNI(jboolean, imagen)(JNIEnv* env, jobject, jbyteArray destino) {
    if (!sesion.imagen(cuadro, serie)) return false;
    const jsize cabe = env->GetArrayLength(destino);
    const int alto = std::min<int>(cuadro.alto, 240);
    const int fila = 4 * std::min<int>(cuadro.ancho, 256);
    for (int y = 0; y < alto && (y + 1) * 1024 <= cabe; ++y)
        env->SetByteArrayRegion(destino, y * 1024, fila,
                                reinterpret_cast<const jbyte*>(cuadro.rgba.data() + size_t(y) * cuadro.ancho * 4));
    return true;
}
#endif
