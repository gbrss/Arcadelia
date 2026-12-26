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

// Espera un momento y deja [id, botones, estilo, crudo bajo, crudo alto] de cada joystick.
// Devuelve cuántos hay. En el estilo, 1 es la A a la derecha y 2 es que no se pudo abrir.
JNI(jint, leer)(JNIEnv* env, jobject, jintArray destino) {
    const auto& todos = mandos.leer();
    const jsize caben = env->GetArrayLength(destino) / 5;
    jsize n = 0;
    for (const auto& m : todos) {
        if (n == caben) break;
        const jint datos[] = {m.id, static_cast<jint>(m.botones), (m.a_al_este ? 1 : 0) | (m.fallo.empty() ? 0 : 2),
                              static_cast<jint>(static_cast<uint32_t>(m.crudo)), static_cast<jint>(static_cast<uint32_t>(m.crudo >> 32))};
        env->SetIntArrayRegion(destino, n * 5, 5, datos);
        ++n;
    }
    return n;
}

JNI(jint, serie)(JNIEnv*, jobject) { return mandos.serie(); }

// En bytes UTF-8: los nombres vienen del fabricante y pueden traer cualquier cosa.
// dato: 0 nombre, 1 modelo, 2 fallo, 3 diagnóstico de todos, 4 recorrido de los ejes de todos.
JNI(jbyteArray, texto)(JNIEnv* env, jobject, jint cual, jint dato) {
    const auto& todos = mandos.estado();
    std::string s;
    if (dato == 3) s = mandos.diagnostico();
    else if (dato == 4) s = mandos.recorridos();
    else if (cual >= 0 && size_t(cual) < todos.size())
        s = dato == 0 ? todos[cual].nombre : dato == 1 ? todos[cual].modelo : todos[cual].fallo;
    jbyteArray r = env->NewByteArray(static_cast<jsize>(s.size()));
    if (r) env->SetByteArrayRegion(r, 0, static_cast<jsize>(s.size()), reinterpret_cast<const jbyte*>(s.data()));
    return r;
}
