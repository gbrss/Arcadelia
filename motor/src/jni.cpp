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
int sinVer = 0;

std::string texto(JNIEnv* env, jstring s) {
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string r = c ? c : "";
    if (c) env->ReleaseStringUTFChars(s, c);
    return r;
}
}  // namespace

#define JNI(tipo, nombre) extern "C" JNIEXPORT tipo JNICALL Java_cl_kadmiel_arcadelia_MotorNativo_##nombre

// `recorte` son las líneas que no se ven arriba y abajo (la NES dibuja 8 de más por lado).
JNI(jboolean, abrir)(JNIEnv* env, jobject, jstring nucleo, jstring juego, jstring carpeta, jint recorte) {
    cuadro = Imagen{};
    serie = 0;
    sinVer = recorte > 0 ? recorte : 0;
    return sesion.abrir(texto(env, nucleo), texto(env, juego), texto(env, carpeta));
}
JNI(jboolean, sirve)(JNIEnv* env, jobject, jstring nucleo) { return Nucleo::sirve(texto(env, nucleo)); }
JNI(void, cerrar)(JNIEnv*, jobject) { sesion.cerrar(); }
JNI(void, botones)(JNIEnv*, jobject, jint puerto, jint mascara) { sesion.botones(puerto, static_cast<uint16_t>(mascara)); }
JNI(void, pausar)(JNIEnv*, jobject, jboolean pausa) { sesion.pausar(pausa); }
JNI(void, reiniciar)(JNIEnv*, jobject) { sesion.reiniciar(); }
JNI(jboolean, guardar)(JNIEnv* env, jobject, jstring archivo) { return sesion.guardar(texto(env, archivo)); }
JNI(jboolean, cargar)(JNIEnv* env, jobject, jstring archivo) { return sesion.cargar(texto(env, archivo)); }

// El último cuadro, sin lo que no se ve y ampliado si se pide más definición.
namespace {
int factorPuesto = 1;
std::vector<uint8_t> ampliado;
const uint8_t* listo = nullptr;
int anchoListo = 0, altoListo = 0;
}  // namespace

// Prepara el último cuadro y devuelve su tamaño (ancho * 65536 + alto), o 0 si no hay uno nuevo.
JNI(jint, cuadro)(JNIEnv*, jobject, jint factor) {
    factor = factor < 1 ? 1 : factor > 3 ? 3 : factor;
    if (factor != factorPuesto) { factorPuesto = factor; serie = 0; }  // en pausa también se redibuja
    if (!sesion.imagen(cuadro, serie)) return 0;
    const int ancho = cuadro.ancho;
    int alto = cuadro.alto;
    const uint8_t* datos = cuadro.rgba.data();
    if (alto > sinVer * 2 && alto >= 224) {
        datos += size_t(sinVer) * ancho * 4;
        alto -= sinVer * 2;
    }
    if (ancho <= 0 || alto <= 0 || ancho > 1024 || alto > 1024) return 0;
    if (factor > 1) {
        arcadelia::ampliar(datos, ancho, alto, factor, ampliado);
        datos = ampliado.data();
    }
    listo = datos;
    anchoListo = ancho * factor;
    altoListo = alto * factor;
    return anchoListo * 65536 + altoListo;
}

#ifdef __ANDROID__
// Copia el cuadro preparado en un mapa de bits (RGBA_8888) de ese mismo tamaño.
JNI(jboolean, copiar)(JNIEnv* env, jobject, jobject mapa) {
    AndroidBitmapInfo info{};
    void* pixeles = nullptr;
    if (!listo || AndroidBitmap_getInfo(env, mapa, &info) != 0 || info.format != ANDROID_BITMAP_FORMAT_RGBA_8888) return false;
    if (int(info.width) != anchoListo || int(info.height) != altoListo) return false;
    if (AndroidBitmap_lockPixels(env, mapa, &pixeles) != 0) return false;
    const size_t fila = 4u * anchoListo;
    for (int y = 0; y < altoListo; ++y)
        std::memcpy(static_cast<uint8_t*>(pixeles) + y * info.stride, listo + size_t(y) * fila, fila);
    AndroidBitmap_unlockPixels(env, mapa);
    return true;
}
#else
// En el computador el cuadro se copia en un arreglo de bytes RGBA justo de ese tamaño.
JNI(jboolean, copiar)(JNIEnv* env, jobject, jbyteArray destino) {
    const jsize cabe = anchoListo * altoListo * 4;
    if (!listo || env->GetArrayLength(destino) != cabe) return false;
    env->SetByteArrayRegion(destino, 0, cabe, reinterpret_cast<const jbyte*>(listo));
    return true;
}
#endif
