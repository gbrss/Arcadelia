package cl.kadmiel.arcadelia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import cl.kadmiel.arcadelia.red.Control
import cl.kadmiel.arcadelia.red.Jugador
import cl.kadmiel.arcadelia.red.Protocolo
import cl.kadmiel.arcadelia.red.Sala
import java.io.File
import java.util.UUID

/** La pantalla del teléfono cuando es control de otra. */
class ModoControl {
    var codigo by mutableStateOf("")
    var estado by mutableStateOf<Control.Estado?>(null)
    internal var enlace: Control? = null
}

/**
 * Todo lo que hace la app: qué juego está abierto, el menú, la sala, los botones que
 * llegan de cada lado y la navegación con joystick. Se usa solo desde el hilo principal.
 */
class Consola(private val p: Plataforma) {
    var juego by mutableStateOf<Juego?>(null)
        private set
    var menu by mutableStateOf(false)
        private set
    var elegida by mutableIntStateOf(0)
        private set
    /** La consola cuyos juegos se están viendo; null en la portada. */
    var abierta by mutableStateOf<String?>(null)
        private set
    /** En la portada, el 0 es el botón de opciones y después vienen las consolas. */
    var foco by mutableIntStateOf(1)
        private set
    /** Se está usando joystick, control remoto o teléfono: se marca lo elegido. */
    var navegando by mutableStateOf(p.esPantalla)
        private set
    var aviso by mutableStateOf<String?>(null)
    var conMando by mutableStateOf(false)
    var vibracion by mutableStateOf(p.preferencia("vibrar") != "no")
        private set
    private var cambios by mutableIntStateOf(0)

    var sala by mutableStateOf<Sala?>(null)
        private set
    var jugadores by mutableStateOf<List<Jugador>>(emptyList())
        private set
    var direcciones by mutableStateOf<List<String>>(emptyList())
        private set
    var control by mutableStateOf<ModoControl?>(null)
        private set

    /** Las versiones nuevas de la app. */
    val complemento = Complemento(p, avisar = { aviso = it })
    /** Carátulas y datos de los juegos propios. */
    val fichas = Fichas(p)
    init { Biblioteca.normalizarBios(p.carpetaJuegos) }  // una guardada con nombres antiguos
    /** Si ya está la BIOS de Neo Geo. */
    var hayBios by mutableStateOf(Biblioteca.bios(p.carpetaJuegos) != null)
        private set
    /** Por qué no se aceptó el último archivo, o qué tiene de raro la BIOS. */
    var notaArchivo by mutableStateOf(Biblioteca.dudaBios(p.carpetaJuegos))
        private set
    val novedad = Novedad(p, alAparecer = { if (abierta == null) foco++ }, avisar = { aviso = it }, mostrar = { ajustes.verVersion() }, libre = { juego == null && control == null })

    private var tactil = 0
    private var teclado = 0
    private val enJuego get() = control != null || (juego != null && !menu)
    private val mandos = MandosLocales(
        { enJuego }, ocupado = { n -> jugadores.any { it.numero == n + 1 } }, extras = { juego?.sistema?.extras ?: 0 },
    )
    /** Los juegos que agregó la persona. */
    var propios by mutableStateOf(listarPropios())
        private set
    /** El juego que se pidió quitar: hace falta pedirlo dos veces. */
    var porQuitar by mutableStateOf<String?>(null)
        private set
    /** El nombre del joystick que tiene cada puesto de jugador, o null. */
    var joysticks by mutableStateOf<List<String?>>(listOf(null, null))
        private set
    private var anterior = 0
    val ajustes = Ajustes(p, mandos, this)
    /** Start sigue apretado en el juego: si dura un segundo, abre el menú. */
    var startApretado by mutableStateOf(false)
        private set

    /** Sin botones táctiles: hay joystick, o el juego lo manejan los teléfonos de la sala. */
    val sinTactil get() = p.esPantalla || conMando || jugadores.isNotEmpty()

    init {
        if (p.esPantalla) abrirSala()
        novedad.iniciar()
    }

    private fun automatica(j: Juego) = File(p.carpeta, "${j.id}.auto")
    private fun manual(j: Juego) = File(p.carpeta, "${j.id}.estado")
    fun hayPartida(j: Juego) = cambios >= 0 && automatica(j).exists()

    // ---- Juegos propios ----

    private fun listarPropios() = Biblioteca.listar(p.carpetaJuegos).map(Biblioteca::juego)

    /** Por si se copiaron archivos a la carpeta mientras la app estaba abierta. */
    fun revisarPropios() {
        propios = listarPropios()
        hayBios = Biblioteca.bios(p.carpetaJuegos) != null
    }

    // ---- Consolas ----

    /** Los juegos de una consola: primero los incluidos y después los de la persona. */
    fun juegosDe(consola: String) = (JUEGOS + propios).filter { it.sistema.nombre == consola }

    fun abrirConsola(nombre: String) {
        abierta = nombre
        porQuitar = null
        foco = 1
    }

    fun cerrarConsola() {
        val antes = abierta ?: return
        abierta = null
        porQuitar = null
        foco = elementos().indexOfFirst { it.first.startsWith("consola:") && Sistema.valueOf(it.first.substringAfter(':')).nombre == antes }
            .coerceAtLeast(0)
    }

    fun agregarJuegos() {
        val hay = p.elegirJuegos { elegidos ->
            val puestos = mutableListOf<File>()
            var fallo: String? = null
            for ((nombre, abrir) in elegidos) {
                try { puestos += abrir().use { Biblioteca.agregar(p.carpetaJuegos, nombre, it) } }
                catch (e: Exception) { fallo = e.message }
            }
            revisarPropios()
            val bios = puestos.count { it.name == Sistema.NEOGEO.bios }
            val donde = puestos.filter { it.name != Sistema.NEOGEO.bios }.mapNotNull { Sistema.de(it.name)?.nombre }.distinct()
                .singleOrNull()?.let { " en $it" }.orEmpty()
            val juegos = puestos.size - bios
            notaArchivo = fallo ?: Biblioteca.dudaBios(p.carpetaJuegos)
            aviso = when {
                bios > 0 && juegos == 0 -> "BIOS de Neo Geo agregada"
                juegos == 1 -> "Juego agregado$donde"
                juegos > 1 -> "$juegos juegos agregados$donde"
                else -> fallo ?: "Ese archivo no es un juego de las consolas disponibles"
            }
        }
        if (!hay) aviso = "Este equipo no tiene selector de archivos. Copia los juegos a la carpeta que se indica"
    }

    fun quitar(j: Juego) {
        val archivo = j.archivo ?: return
        if (porQuitar != j.id) { porQuitar = j.id; return }
        porQuitar = null
        File(archivo).delete()
        fichas.olvidar(j)
        automatica(j).delete()
        manual(j).delete()
        revisarPropios()
        foco = foco.coerceIn(0, elementos().lastIndex)
        aviso = "${j.nombre} se quitó"
    }

    // ---- Juego ----

    fun jugar(j: Juego, continuar: Boolean) {
        porQuitar = null
        if (j.sistema.complemento && !complemento.instalado) {
            aviso = "Falta el complemento de ${j.sistema.nombre}: descárgalo más abajo"
            return
        }
        if (j.sistema.bios != null && Biblioteca.bios(p.carpetaJuegos) == null) {
            aviso = "Falta la BIOS de ${j.sistema.nombre}: agrégala con «Agregar BIOS»"
            return
        }
        // Este núcleo busca la BIOS donde se guardan las partidas, no junto al juego.
        if (j.sistema == Sistema.NEOGEO_NEO) {
            val copiada = runCatching {
                p.carpeta.mkdirs()
                Biblioteca.bios(p.carpetaJuegos)!!.copyTo(File(p.carpeta, Biblioteca.BIOS), overwrite = true)
            }
            if (copiada.isFailure) { aviso = "No se pudo preparar la BIOS"; return }
        }
        val nucleo = if (j.sistema.complemento) complemento.archivo.path else null
        if (!p.motor.abrir(j.archivo ?: p.archivoDelJuego(j.id), p.carpeta.path, j.sistema, nucleo)) {
            aviso = j.sistema.bios?.let { Biblioteca.dudaBios(p.carpetaJuegos) } ?: "No se pudo abrir el juego"
            return
        }
        if (continuar) p.motor.cargar(automatica(j).path)
        juego = j
        sala?.extras = j.sistema.extras
        menu = false
        tactil = 0
        p.inmersivo(true)
        entradas()
    }

    private fun salirDelJuego() {
        val j = juego ?: return
        p.motor.guardar(automatica(j).path)
        p.motor.cerrar()
        juego = null
        sala?.extras = 0
        menu = false
        cambios++
        p.inmersivo(false)
    }

    fun abrirMenu() {
        if (juego == null || menu) return
        menu = true
        elegida = 0
        p.motor.pausar(true)
    }

    private fun cerrarMenu() {
        menu = false
        p.motor.pausar(false)
        entradas()
    }

    fun alternarVibracion() {
        vibracion = !vibracion
        p.recordar("vibrar", if (vibracion) "si" else "no")
    }

    fun alternarMenu() { if (ajustes.abierto) ajustes.cerrar() else if (menu) cerrarMenu() else abrirMenu() }

    /** La app deja de verse: queda en pausa y con la partida guardada. */
    fun alOcultar() {
        val j = juego ?: return
        abrirMenu()
        p.motor.guardar(automatica(j).path)
    }

    /** El botón "atrás". Devuelve false si no queda nada que cerrar. */
    fun atras(): Boolean {
        when {
            ajustes.abierto -> ajustes.volver()
            control != null -> salirDeControl()
            juego == null -> if (abierta != null) cerrarConsola() else return false
            else -> alternarMenu()
        }
        return true
    }

    fun terminar() {
        control?.enlace?.cerrar()
        sala?.cerrar()
        juego?.let {
            p.motor.guardar(automatica(it).path)  // para continuar al volver
            p.motor.cerrar()
        }
    }

    fun opciones(): List<OpcionMenu> {
        val j = juego ?: return emptyList()
        return listOfNotNull(
            OpcionMenu("Seguir jugando") { cerrarMenu() },
            OpcionMenu("Guardar partida") {
                aviso = if (p.motor.guardar(manual(j).path)) "Partida guardada" else "No se pudo guardar"
                cambios++
                cerrarMenu()
            },
            OpcionMenu("Cargar partida", activa = cambios >= 0 && manual(j).exists()) {
                aviso = if (p.motor.cargar(manual(j).path)) "Partida cargada" else "No se pudo cargar"
                cerrarMenu()
            },
            OpcionMenu("Reiniciar juego") { p.motor.reiniciar(); cerrarMenu() },
            OpcionMenu("Opciones") { ajustes.abrir() },
            OpcionMenu("Salir al inicio") { salirDelJuego() },
        )
    }

    /** Lo que se puede elegir en la pantalla a la vista, en el orden en que se recorre con el joystick. */
    fun elementos(): List<Pair<String, () -> Unit>> = buildList {
        val consola = abierta
        if (consola == null) {
            add("opciones" to { ajustes.abrir() })
            if (novedad.nueva != null) add("actualizar" to { novedad.seguir() })
            Sistema.consolas.forEach { s -> add("consola:${s.name}" to { abrirConsola(s.nombre) }) }
            add("agregar" to { agregarJuegos() })
            // Con jugadores dentro, desde un control no se puede cerrar la sala por accidente.
            if (jugadores.isEmpty()) {
                if (!p.esPantalla) add("sala" to { alternarSala() })
                if (p.puedeSerControl) add("control" to { entrarComoControl() })
            }
            if (novedad.disponible) add("buscar" to { novedad.buscarOMostrar() })
        } else {
            add("volver" to { cerrarConsola() })
            juegosDe(consola).forEach { j ->
                if (hayPartida(j)) add("continuar:${j.id}" to { jugar(j, true) })
                add("jugar:${j.id}" to { jugar(j, false) })
                if (j.propio) add("quitar:${j.id}" to { quitar(j) })
            }
            add("agregar" to { agregarJuegos() })
            if (consola == Sistema.NEOGEO.nombre) {
                if (!complemento.instalado && complemento.disponible) add("complemento" to { complemento.descargar() })
                add("licencia" to { complemento.verLicencia = !complemento.verLicencia })
                add("bios" to { agregarJuegos() })
            }
        }
    }

    // ---- Botones ----

    fun tocado(mascara: Int) {
        if (vibracion && mascara and tactil.inv() != 0) p.vibrar()
        tactil = mascara
        entradas()
    }

    /** Teclado del computador: siempre es el jugador 1. */
    fun teclado(mascara: Int) {
        teclado = mascara
        entradas()
    }

    // ---- Joysticks de este equipo ----

    fun conectado(id: Int, nombre: String, aAlEste: Boolean, modelo: String, fallo: String?) {
        mandos.conectar(id, nombre, aAlEste, modelo = modelo, fallo = fallo, asignacion = ajustes.guardada(modelo))
        aviso = if (fallo == null) "$nombre conectado: aprieta un botón para jugar" else "$nombre no responde. Revisa Opciones, Controles"
        anotar(if (fallo == null) "$nombre conectado" else "$nombre falla: $fallo")
        ajustes.pulso++
    }

    /** Lo que tiene apretado un joystick: interpretado, con los bits de [Fisico], y tal cual. */
    fun apretado(id: Int, botones: Int, crudo: Set<Int>, nombre: String = "Joystick", modelo: String = nombre, juega: Boolean = true) {
        if (mandos.mando(id) == null) mandos.conectar(id, nombre, juega = juega, modelo = modelo, asignacion = ajustes.guardada(modelo))
        val cambio = mandos.apretar(id, botones, crudo)
        if (cambio == MandosLocales.Cambio.TOMA_PUESTO) {
            puestosCambiaron()
            anotar("${mandos.nombre(id)} es el jugador ${mandos.puesto(id) + 1}")
            if (control == null) aviso = "${mandos.nombre(id)} es el jugador ${mandos.puesto(id) + 1}"
        } else if (cambio == MandosLocales.Cambio.SIN_PUESTO && enJuego) aviso = "Ya hay dos jugadores"
        val menuAntes = id in conMenu
        val pide = mandos.pideMenu(id)
        if (pide) conMenu.add(id) else conMenu.remove(id)
        val pantallaAntes = id in conPantalla
        val pantalla = p.tieneVentana && mandos.pidePantalla(id)
        if (pantalla) conPantalla.add(id) else conPantalla.remove(id)
        if (ajustes.captura) ajustes.recibir(id)
        else {
            if (ajustes.abierto) ajustes.pulso++
            if (pide && !menuAntes) alternarMenu()
            if (pantalla && !pantallaAntes) p.pantallaCompleta()
        }
        entradas()
    }

    fun desconectado(id: Int) {
        val nombre = mandos.mando(id)?.nombre ?: return
        conMenu.remove(id)
        conPantalla.remove(id)
        if (mandos.olvidar(id)) {
            puestosCambiaron()
            aviso = "$nombre se desconectó"
            abrirMenu()  // pausa hasta que vuelva
        }
        anotar("$nombre se desconectó")
        if (ajustes.captura) ajustes.volver()
        ajustes.pulso++
        entradas()
    }

    private fun anotar(que: String) { println("Joystick: $que"); System.out.flush() }

    /** La app perdió el foco: nadie avisará cuando se suelten los botones. */
    fun soltarJoysticks() {
        mandos.soltarTodo()
        conMenu.clear()
        conPantalla.clear()
        entradas()
    }

    private val conMenu = mutableSetOf<Int>()
    private val conPantalla = mutableSetOf<Int>()

    fun puestosCambiaron() {
        joysticks = mandos.jugadores()
        sala?.reservados = mandos.reservados()
    }

    private fun entradas() {
        control?.let { it.enlace?.botones(tactil or teclado or mandos.mascara(0)); return }
        val s = sala
        val uno = tactil or teclado or mandos.mascara(0) or (s?.botones(0) ?: 0)
        val dos = mandos.mascara(1) or (s?.botones(1) ?: 0)
        val todos = uno or dos or mandos.sinPuesto()
        val nuevos = todos and anterior.inv()
        anterior = todos
        startApretado = juego != null && !menu && todos and Boton.START != 0
        if (ajustes.captura) return
        if (juego != null && !menu) {
            val (primero, segundo) = repartir(uno, dos, ajustes.startDeTodos)
            p.motor.botones(0, primero)
            p.motor.botones(1, segundo)
            // Start y Select juntos abren el menú en joysticks sin botón propio.
            val ambos = Boton.START or Boton.SELECT
            if (todos and ambos == ambos && nuevos and ambos != 0) abrirMenu()
        } else if (nuevos != 0) navegar(nuevos)
    }

    private fun navegar(nuevos: Int) {
        navegando = true
        if (ajustes.abierto) return ajustes.navegar(nuevos)
        val mueve = nuevos and (Fisico.CRUZ or Boton.SELECT) != 0
        val aceptar = nuevos and (Boton.A or Boton.START) != 0
        if (menu) {
            val o = opciones()
            if (mueve) elegida = recorrer(o.indices.map { it / columnasMenu }, o.map { it.activa }, elegida, nuevos)
            else if (aceptar) o[elegida].accion()
            else if (nuevos and Boton.B != 0) cerrarMenu()
        } else if (juego == null) {
            val e = elementos()
            val aqui = foco.coerceIn(0, e.lastIndex)
            if (mueve) foco = recorrer(filas(e.map { it.first }), e.map { true }, aqui, nuevos)
            else if (aceptar) e[aqui].second()
            else if (nuevos and Boton.B != 0) cerrarConsola()
        }
    }

    /** Las fichas de los juegos van lado a lado (pantalla ancha) o una bajo la otra. */
    var juegosEnFila = false
    /** En cuántas columnas se ven las tarjetas de las consolas. */
    var columnasConsolas = 2
    /** En cuántas columnas se ve el menú de pausa. */
    var columnasMenu = 1

    private fun filas(claves: List<String>): List<Int> {
        var consola = 0
        val vistas = claves.map { k ->
            when {
                k.startsWith("consola:") -> "consolas ${consola++ / columnasConsolas}"
                ':' !in k -> k
                juegosEnFila && JUEGOS.any { it.id == k.substringAfter(':') } -> "juegos"
                else -> k.substringAfter(':')  // «Continuar» y «Desde cero» están juntos
            }
        }
        return vistas.map { vistas.indexOf(it) }
    }

    // ---- Sala ----

    fun alternarSala() { if (sala == null) abrirSala() else cerrarSala() }

    private fun abrirSala() {
        lateinit var nueva: Sala
        nueva = Sala(
            p.nombreEquipo,
            alCambiar = { p.enPrincipal { if (sala === nueva) salaCambio() } },
            alPedirMenu = { p.enPrincipal { if (sala === nueva) alternarMenu() } },
        )
        if (!nueva.abrir()) { aviso = "No se pudo abrir la sala en esta red"; return }
        p.redVisible(true)
        nueva.reservados = mandos.reservados()
        nueva.extras = juego?.sistema?.extras ?: 0
        sala = nueva
        actualizarDirecciones()
    }

    private fun cerrarSala() {
        sala?.cerrar()
        sala = null
        jugadores = emptyList()
        p.redVisible(false)
        entradas()
    }

    fun actualizarDirecciones() {
        direcciones = Protocolo.direcciones()
        val s = sala ?: return
        // Queda también en la consola del computador, por si el QR no se puede escanear.
        direcciones.firstOrNull()?.let { println("Sala: http://$it:${s.puerto}/?c=${s.codigo}"); System.out.flush() }
    }

    private fun salaCambio() {
        val s = sala ?: return
        val ahora = s.jugadores()
        val antes = jugadores
        jugadores = ahora
        ahora.firstOrNull { n -> antes.none { it.numero == n.numero } }
            ?.let { aviso = "${it.nombre} entró como jugador ${it.numero}" }
        antes.firstOrNull { v -> ahora.none { it.numero == v.numero } }?.let {
            aviso = "${it.nombre} salió de la sala"
            if (juego != null) abrirMenu()
        }
        entradas()
    }

    // ---- Este equipo como control de otro ----

    fun entrarComoControl() {
        if (sala != null) cerrarSala()
        control = ModoControl()
        tactil = 0
    }

    fun conectar(direccion: String, puerto: Int, codigo: String) {
        val m = control ?: ModoControl().also { control = it }
        m.enlace?.cerrar()
        m.codigo = codigo
        val ficha = p.preferencia("ficha") ?: UUID.randomUUID().toString().take(12).also { p.recordar("ficha", it) }
        lateinit var nuevo: Control
        nuevo = Control(direccion, puerto, codigo, ficha, p.nombreEquipo) { e ->
            p.enPrincipal {
                if (control === m && m.enlace === nuevo) {
                    val entra = m.estado !is Control.Estado.Dentro && e is Control.Estado.Dentro
                    m.estado = e
                    if (entra) p.inmersivo(true)
                    if (e is Control.Estado.Fuera) p.inmersivo(false)
                }
            }
        }
        m.enlace = nuevo
    }

    fun pedirMenuRemoto() { control?.enlace?.menu() }

    fun salirDeControl() {
        control?.enlace?.cerrar()
        control = null
        tactil = 0
        p.inmersivo(false)
    }
}
