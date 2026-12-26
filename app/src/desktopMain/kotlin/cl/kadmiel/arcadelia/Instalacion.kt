package cl.kadmiel.arcadelia

import cl.kadmiel.arcadelia.red.FalloVersion
import java.io.File

/**
 * Cómo llegó Arcadelia a este computador. Puesta con el instalador (MSI en Windows, .deb en
 * Linux) se actualiza con él; descomprimida en una carpeta, se reemplaza sola (ver Relevo).
 */
internal object Instalacion {
    private val windows = System.getProperty("os.name").startsWith("Windows")
    private val exe: File? = System.getProperty("jpackage.app-path")?.let(::File)?.takeIf { it.isFile }

    /** "msi", "deb" o vacío si es la carpeta descomprimida. */
    val tipo: String = when {
        exe == null -> ""
        windows -> System.getenv("LOCALAPPDATA")?.let { l ->
            if (exe.parentFile.canonicalPath.equals(File(l, "Arcadelia").canonicalPath, ignoreCase = true)) "msi" else ""
        }.orEmpty()
        exe.path.startsWith("/opt/arcadelia/") && File("/var/lib/dpkg/info/arcadelia.list").exists() -> "deb"
        else -> ""
    }

    /**
     * Instala el paquete descargado y deja encargado que se vuelva a abrir. Al volver sin fallar,
     * la app tiene que cerrarse. `aviso` es donde queda el motivo si el instalador falla después.
     */
    fun instalar(paquete: File, carpeta: File, aviso: File) {
        val programa = exe ?: throw FalloVersion("No se encontró el programa instalado")
        carpeta.mkdirs()
        if (tipo == "msi") windowsMsi(paquete, programa, carpeta, aviso) else linuxDeb(paquete, programa, carpeta)
    }

    private fun windowsMsi(paquete: File, programa: File, carpeta: File, aviso: File) {
        val motivo = File(carpeta, "motivo.txt").apply { writeText("El instalador no terminó. Sigues con la versión de antes") }
        val guion = File(carpeta, "instalar.cmd")
        // Las rutas van en variables: un guion .cmd no entiende tildes en su propio texto.
        guion.writeText(
            listOf(
                "@echo off",
                "ping -n 4 127.0.0.1 >nul",
                "start /wait \"\" msiexec /i \"%AR_PAQUETE%\" /passive /norestart",
                "if errorlevel 1 if not \"%errorlevel%\"==\"3010\" copy /y \"%AR_MOTIVO%\" \"%AR_AVISO%\" >nul",
                "start \"\" \"%AR_EXE%\"",
                "",
            ).joinToString("\r\n"),
        )
        lanzar(listOf("cmd", "/c", guion.path), carpeta, "AR_PAQUETE" to paquete.path, "AR_EXE" to programa.path, "AR_MOTIVO" to motivo.path, "AR_AVISO" to aviso.path)
    }

    /** Pide la clave con la ventana del sistema. */
    private fun linuxDeb(paquete: File, programa: File, carpeta: File) {
        val salida = runCatching {
            ProcessBuilder("pkexec", "apt-get", "install", "-y", paquete.path).inheritIO().start().waitFor()
        }.getOrDefault(127)
        when (salida) {
            0 -> lanzar(
                listOf("sh", "-c", "while kill -0 \"\$AR_PID\" 2>/dev/null; do sleep 0.2; done; exec \"\$AR_EXE\""),
                carpeta, "AR_PID" to ProcessHandle.current().pid().toString(), "AR_EXE" to programa.path,
            )
            126 -> throw FalloVersion("No se instaló: se necesita tu clave")
            else -> {
                runCatching { ProcessBuilder("xdg-open", paquete.path).start() }
                throw FalloVersion("Instálala con el programa que se abrió, o con: sudo apt install ${paquete.path}")
            }
        }
    }

    private fun lanzar(orden: List<String>, carpeta: File, vararg variables: Pair<String, String>) {
        ProcessBuilder(orden).directory(carpeta).apply {
            // Lo que el lanzador le deja a su propio proceso confunde a la versión nueva.
            environment().keys.removeAll { it.startsWith("_JPACKAGE") || it == "LD_LIBRARY_PATH" }
            environment().putAll(variables)
            redirectOutput(ProcessBuilder.Redirect.DISCARD)
            redirectError(ProcessBuilder.Redirect.DISCARD)
        }.start()
    }
}
