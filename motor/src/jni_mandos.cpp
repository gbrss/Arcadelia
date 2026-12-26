// Los joysticks del computador, para la app. Un solo hilo de la app llama a todo esto.
#include <jni.h>

#include "arcadelia/mandos.h"

using namespace arcadelia;

namespace {
// No se destruye nunca: al cerrar la app, el hilo que lee puede seguir dentro.
Mandos& mandos = *new Mandos;
}

#define JNI(tipo, nombre) extern "C" JNIEXPORT tipo JNICALL Java_cl_kadmiel_arcadelia_MandosNativo_##nombre

JNI(jboolean, abrir)(JNIEnv*, jobject) { return mandos.abrir(); }

// Espera un momento y deja [id, botones, estilo] de cada joystick. Devuelve cuántos hay.
JNI(jint, leer)(JNIEnv* env, jobject, jintArray destino) {
    const auto& todos = mandos.leer();
    const jsize caben = env->GetArrayLength(destino) / 3;
    jsize n = 0;
    for (const auto& m : todos) {
        if (n == caben) break;
        const jint datos[] = {m.id, static_cast<jint>(m.botones), m.a_al_este ? 1 : 0};
        env->SetIntArrayRegion(destino, n * 3, 3, datos);
        ++n;
    }
    return n;
}

// En bytes UTF-8: los nombres vienen del fabricante y pueden traer cualquier cosa.
JNI(jbyteArray, nombre)(JNIEnv* env, jobject, jint cual) {
    const auto& todos = mandos.estado();
    const std::string s = cual >= 0 && size_t(cual) < todos.size() ? todos[cual].nombre : "";
    jbyteArray r = env->NewByteArray(static_cast<jsize>(s.size()));
    if (r) env->SetByteArrayRegion(r, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
    return r;
}
