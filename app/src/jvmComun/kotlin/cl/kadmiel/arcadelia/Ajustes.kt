package cl.kadmiel.arcadelia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Qué hacer cuando un teléfono no logra entrar a la sala. Se muestra en Opciones y al fallar la conexión. */
val CONSEJOS = listOf(
    "Misma red" to "La pantalla y los teléfonos tienen que estar en el mismo Wi-Fi.",
    "Sin Wi-Fi en casa" to "Comparte internet desde un Android (zona Wi-Fi) y conecta ahí la TV o el PC. Ese mismo teléfono puede ser un control. Jugar casi no gasta datos.",
    "En Windows" to "Marca la red como privada y permite Arcadelia cuando el firewall pregunte. Si la red queda como pública, puede bloquear a los teléfonos.",
    "El segundo teléfono" to "Algunos Android no dejan que los equipos conectados a su zona Wi-Fi se vean entre sí: entra el que comparte y el otro no. Prueba compartiendo desde el otro teléfono, o usa un Wi-Fi normal.",
)

/** Una línea del menú de opciones. Sin acción es solo texto. */
class Fila(val texto: String, val valor: String? = null, val entra: Boolean = false, val accion: (() -> Unit)? = null)

/** El menú de opciones: sus páginas, lo elegido y la asignación de botones. Solo desde el hilo principal. */
class Ajustes(private val p: Plataforma, private val mandos: MandosLocales, private val c: Consola) {
    sealed class Pagina(val titulo: String) {
        object Principal : Pagina("Opciones")
        object Controles : Pagina("Controles")
        object Graficos : Pagina("Gráficos")
        class Joystick(val id: Int, nombre: String) : Pagina(nombre)
        /** Los botones se iluminan y no mueven el menú. */
        class Probar(val id: Int) : Pagina("Prueba los botones")
        class Asignar(val id: Int, val destinos: List<Destino>, val desde: Asignacion) : Pagina("Asignar botones")
        /** La versión nueva, con su botón para descargarla e instalarla. */
        object Version : Pagina("Actualización")
        object Ayuda : Pagina("Si un teléfono no logra entrar")
    }

    private val paginas = mutableStateListOf<Pagina>()
    private val focos = mutableListOf<Int>()
    val pagina get() = paginas.lastOrNull()
    val abierto get() = paginas.isNotEmpty()
    /** Los botones del joystick son para probar o asignar, no para moverse. */
    val captura get() = pagina.let { it is Pagina.Probar || it is Pagina.Asignar }
    var foco by mutableIntStateOf(0)
        private set
    /** Sube cuando cambia algo de los joysticks, para volver a dibujar. */
    var pulso by mutableIntStateOf(0)

    var menuConStart by mutableStateOf(p.preferencia("menuConStart") != "no")
        private set
    /** Start y Select del jugador 2 también son del 1: casi ningún juego de NES mira los del segundo mando. */
    var startDeTodos by mutableStateOf(p.preferencia("startDeTodos") != "no")
        private set
    var enSegundoPlano by mutableStateOf(p.preferencia("segundoPlano") == "si")
        private set

    var graficos by mutableStateOf(leerGraficos())
        private set

    private fun leerGraficos() = cl.kadmiel.arcadelia.Graficos(
        Calidad.entries.firstOrNull { it.name == p.preferencia("calidad") } ?: Calidad.ORIGINAL,
        Efecto.entries.firstOrNull { it.name == p.preferencia("efecto") } ?: Efecto.NINGUNO,
        Aspecto.entries.firstOrNull { it.name == p.preferencia("aspecto") } ?: Aspecto.CONSOLA,
        p.preferencia("exacto") == "si",
    )

    private fun cambiar(g: cl.kadmiel.arcadelia.Graficos) {
        graficos = g
        p.recordar("calidad", g.calidad.name)
        p.recordar("efecto", g.efecto.name)
        p.recordar("aspecto", g.aspecto.name)
        recordar("exacto", g.exacto)
    }

    private fun <T> siguiente(lista: List<T>, actual: T) = lista[(lista.indexOf(actual) + 1) % lista.size]

    /** Los botones que aquí tienen sentido: sin ventana no hay pantalla completa que poner o sacar. */
    private val destinos get() = Destino.entries.filter { p.tieneVentana || it != Destino.PANTALLA }

    private fun siNo(b: Boolean) = if (b) "Sí" else "No"
    private fun recordar(clave: String, b: Boolean) = p.recordar(clave, if (b) "si" else "no")

    fun abrir() { if (!abierto) entrar(Pagina.Principal) }
    fun verVersion() { if (pagina !is Pagina.Version) entrar(Pagina.Version) }
    fun cerrar() { paginas.clear(); focos.clear(); foco = 0 }

    private fun entrar(q: Pagina) {
        focos.add(foco)
        paginas.add(q)
        foco = primera()
    }

    fun volver() {
        if (!abierto) return
        paginas.removeAt(paginas.lastIndex)
        foco = focos.removeAt(focos.lastIndex)
        mandos.retener()
    }

    private fun primera() = filas().indexOfFirst { it.accion != null }.coerceAtLeast(0)

    fun filas(): List<Fila> {
        pulso
        return when (val q = pagina) {
            is Pagina.Principal -> buildList {
                val n = mandos.todos().size
                add(Fila("Controles", if (n == 0) "Sin joystick" else if (n == 1) "1 joystick" else "$n joysticks", true) { entrar(Pagina.Controles) })
                add(Fila("Gráficos", graficos.calidad.nombre, true) { entrar(Pagina.Graficos) })
                p.enPantallaCompleta?.let { add(Fila("Pantalla completa", siNo(it)) { p.pantallaCompleta() }) }
                if (p.puedeSerControl) add(Fila("Vibración", siNo(c.vibracion)) { c.alternarVibracion() })
                add(Fila("Ayuda para conectar teléfonos", entra = true) { entrar(Pagina.Ayuda) })
                if (c.novedad.disponible) {
                    val nueva = c.novedad.nueva
                    if (nueva != null) add(Fila("Actualizar a la versión ${nueva.version}", "Tienes la ${p.version}", true) { verVersion() })
                    else add(Fila("Buscar actualizaciones", if (c.novedad.buscando) "Buscando…" else "Versión ${p.version}") { c.novedad.buscarOMostrar() })
                }
                add(Fila("Volver") { volver() })
            }
            is Pagina.Graficos -> buildList {
                val g = graficos
                add(Fila("Calidad", g.calidad.nombre) { cambiar(g.copy(calidad = siguiente(Calidad.entries, g.calidad))) })
                add(Fila("Efecto de pantalla", g.efecto.nombre) { cambiar(g.copy(efecto = siguiente(Efecto.entries, g.efecto))) })
                add(Fila("Relación de aspecto", g.aspecto.nombre) { cambiar(g.copy(aspecto = siguiente(Aspecto.entries, g.aspecto))) })
                add(Fila("Resolución", if (g.exacto) "Píxeles exactos" else "Ajustada a la pantalla") { cambiar(g.copy(exacto = !g.exacto)) })
                p.enPantallaCompleta?.let { add(Fila("Pantalla completa", siNo(it)) { p.pantallaCompleta() }) }
                add(Fila("Volver") { volver() })
            }
            // La primera es el botón de la tarjeta, que se dibuja aparte.
            is Pagina.Version -> listOf(Fila("Actualizar") { c.novedad.seguir() }, Fila("Volver") { volver() })
            is Pagina.Controles -> buildList {
                val todos = mandos.todos()
                if (todos.isEmpty()) add(Fila("No se detecta ningún joystick. Conéctalo por USB o Bluetooth y aparecerá aquí."))
                todos.forEach { m -> add(Fila(m.nombre, situacion(m), true) { entrar(Pagina.Joystick(m.id, m.nombre)) }) }
                add(Fila("Mantener Start abre el menú", siNo(menuConStart)) { menuConStart = !menuConStart; recordar("menuConStart", menuConStart) })
                add(Fila("Start y Select también del jugador 2", siNo(startDeTodos)) { startDeTodos = !startDeTodos; recordar("startDeTodos", startDeTodos) })
                if (p.tieneVentana) add(Fila("Usar el joystick con otra ventana al frente", siNo(enSegundoPlano)) {
                    enSegundoPlano = !enSegundoPlano
                    recordar("segundoPlano", enSegundoPlano)
                })
                if (p.tieneVentana) add(Fila("Teclado: flechas, X es A, Z es B, Enter es Start, Mayúscula es Select y Esc abre el menú."))
                add(Fila("Copiar datos para pedir ayuda") { p.copiar(p.diagnostico()); c.aviso = "Copiado: pégalo donde quieras" })
                add(Fila("Volver") { volver() })
            }
            is Pagina.Joystick -> {
                val m = mandos.mando(q.id)
                if (m == null) listOf(Fila("Se desconectó."), Fila("Volver") { volver() })
                else buildList {
                    if (m.fallo != null) {
                        add(Fila("El sistema no deja usarlo. Cierra otros programas que lo ocupen, o desconéctalo y vuelve a conectarlo.\n${m.fallo}"))
                    }
                    add(Fila("Jugador", situacion(m)) { mandos.rotarPuesto(m.id); c.puestosCambiaron(); pulso++ })
                    add(Fila("Probar los botones", entra = true) { entrar(Pagina.Probar(m.id)) })
                    add(Fila("Asignar todos los botones", entra = true) { asignar(m, destinos, Asignacion(palanca = m.asignacion.palanca)) })
                    add(Fila("Palanca analógica", if (m.asignacion.palanca) "Mueve como la cruz" else "Desactivada") {
                        guardar(m.modelo, m.asignacion.copy(palanca = !m.asignacion.palanca))
                    })
                    destinos.forEach { d ->
                        add(Fila(d.nombre, m.asignacion.codigos[d]?.let(p::nombreEntrada) ?: "Automático") { asignar(m, listOf(d), m.asignacion) })
                    }
                    if (m.asignacion != Asignacion()) add(Fila("Volver a lo automático") { guardar(m.modelo, Asignacion()) })
                    add(Fila("Volver") { volver() })
                }
            }
            else -> listOf(Fila("Volver") { volver() })
        }
    }

    private fun situacion(m: MandosLocales.Mando) = when {
        m.fallo != null -> "No responde"
        !m.activo -> "Desactivado"
        mandos.puesto(m.id) >= 0 -> "Jugador ${mandos.puesto(m.id) + 1}"
        else -> "Aprieta un botón"
    }

    fun navegar(nuevos: Int) {
        val f = filas()
        val aqui = foco.coerceIn(0, f.lastIndex)
        when {
            nuevos and (Fisico.CRUZ or Boton.SELECT) != 0 -> foco = recorrer(f.indices.toList(), f.map { it.accion != null }, aqui, nuevos)
            nuevos and (Boton.A or Boton.START) != 0 -> f[aqui].accion?.invoke()
            nuevos and Boton.B != 0 -> volver()
        }
    }

    fun elegir(i: Int) { foco = i; filas().getOrNull(i)?.accion?.invoke() }

    /** Lo que muestra el dibujo del mando. */
    fun iluminados(id: Int): Int { pulso; return mandos.enPrueba(id) }
    fun crudo(id: Int): Set<Int> { pulso; return mandos.mando(id)?.crudo.orEmpty() }
    fun conectado(id: Int): Boolean { pulso; return mandos.mando(id) != null }

    // ---- Asignar ----

    /** Cuál se está preguntando. */
    var paso by mutableIntStateOf(0)
        private set
    private var borrador = Asignacion()
    private var ignorados = emptySet<Int>()
    private var antes = 0

    private fun asignar(m: MandosLocales.Mando, destinos: List<Destino>, desde: Asignacion) {
        paso = 0
        borrador = desde
        ignorados = m.crudo  // el botón con que se llegó aquí
        antes = m.botones
        entrar(Pagina.Asignar(m.id, destinos, desde))
    }

    /** Un joystick cambió mientras se prueba o se asigna. */
    fun recibir(id: Int) {
        pulso++
        val q = pagina as? Pagina.Asignar ?: return
        val m = mandos.mando(id)?.takeIf { it.id == q.id } ?: return
        antes = antes and m.botones  // lo que ya venía apretado, hasta soltarlo
        ignorados = ignorados intersect m.crudo
        val nuevo = (m.crudo - ignorados).firstOrNull() ?: return
        ignorados = m.crudo
        var significaba = m.botones and antes.inv()
        antes = m.botones
        // Una palanca en diagonal no dice cuál de sus dos direcciones se quiso asignar.
        if (Integer.bitCount(significaba and Fisico.PALANCA) > 1) significaba = significaba and Fisico.PALANCA.inv()
        val usado = borrador.codigos.entries.firstOrNull { it.value == nuevo }?.key
        if (usado != null && usado in q.destinos.take(paso)) {
            c.aviso = "Ese botón ya es ${usado.nombre}"
            return
        }
        borrador = borrador.con(q.destinos[paso], nuevo, significaba)
        siguiente(q, m)
    }

    /** Deja este como lo reconoce el sistema. */
    fun saltar() {
        val q = pagina as? Pagina.Asignar ?: return
        siguiente(q, mandos.mando(q.id) ?: return volver())
    }

    private fun siguiente(q: Pagina.Asignar, m: MandosLocales.Mando) {
        if (paso < q.destinos.lastIndex) { paso++; return }
        guardar(m.modelo, borrador)
        c.aviso = "Botones guardados"
        volver()
    }

    private fun guardar(modelo: String, a: Asignacion) {
        mandos.asignar(modelo, a)
        p.recordar(clave(modelo), a.escrita())
        mandos.retener()
        foco = foco.coerceIn(0, filas().lastIndex)
        pulso++
    }

    fun guardada(modelo: String) = Asignacion.leer(p.preferencia(clave(modelo)))
    private fun clave(modelo: String) = "mando:$modelo"
}
