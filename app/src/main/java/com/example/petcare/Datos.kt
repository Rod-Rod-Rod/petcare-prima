package com.example.petcare

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.time.LocalDate
import java.time.LocalDateTime

/** Base de datos local. Todas las consultas piden el usuario, así nadie ve las mascotas de otra cuenta. */
class Datos(contexto: Context, archivo: String? = "petcare.db") : SQLiteOpenHelper(contexto, archivo, null, 2) {

    override fun onConfigure(db: SQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE usuarios (id INTEGER PRIMARY KEY, nombre TEXT NOT NULL UNIQUE, clave TEXT NOT NULL)")
        db.execSQL(
            """CREATE TABLE mascotas (id INTEGER PRIMARY KEY, usuario INTEGER NOT NULL REFERENCES usuarios(id) ON DELETE CASCADE,
               nombre TEXT NOT NULL, especie TEXT NOT NULL, raza TEXT NOT NULL, nacimiento TEXT, peso REAL, notas TEXT NOT NULL, foto TEXT)"""
        )
        db.execSQL(
            """CREATE TABLE eventos (id INTEGER PRIMARY KEY, mascota INTEGER NOT NULL REFERENCES mascotas(id) ON DELETE CASCADE,
               tipo TEXT NOT NULL, titulo TEXT NOT NULL, fecha TEXT NOT NULL, notas TEXT NOT NULL, hecho INTEGER NOT NULL,
               repetir TEXT NOT NULL DEFAULT 'NUNCA')"""
        )
        db.execSQL("CREATE INDEX eventos_por_fecha ON eventos(mascota, hecho, fecha)")
    }

    override fun onUpgrade(db: SQLiteDatabase, vieja: Int, nueva: Int) {
        if (vieja < 2) {
            db.execSQL("ALTER TABLE eventos ADD COLUMN repetir TEXT NOT NULL DEFAULT 'NUNCA'")
            db.execSQL("ALTER TABLE mascotas ADD COLUMN foto TEXT")
        }
    }

    // ---- Cuentas ----

    /** Devuelve el id de la cuenta nueva, o null si ese usuario ya existe. */
    fun crearUsuario(nombre: String, clave: String): Long? = insertarUsuario(nombre, Clave.resumir(clave))

    private fun insertarUsuario(nombre: String, resumen: String): Long? {
        val v = ContentValues().apply { put("nombre", nombre); put("clave", resumen) }
        return writableDatabase.insertWithOnConflict("usuarios", null, v, SQLiteDatabase.CONFLICT_IGNORE).takeIf { it > 0 }
    }

    fun entrar(nombre: String, clave: String): Long? =
        consultar("SELECT id, clave FROM usuarios WHERE nombre = ?", nombre) { it.getLong(0) to it.getString(1) }
            .firstOrNull()?.takeIf { (_, guardada) -> Clave.coincide(clave, guardada) }?.first

    fun nombreDe(usuario: Long): String = consultar("SELECT nombre FROM usuarios WHERE id = ?", usuario) { it.getString(0) }.firstOrNull().orEmpty()

    fun esEjemplo(usuario: Long) = nombreDe(usuario) == EJEMPLO

    /** Devuelve false si la contraseña actual no es correcta. */
    fun cambiarClave(usuario: Long, actual: String, nueva: String): Boolean {
        if (entrar(nombreDe(usuario), actual) != usuario) return false
        val v = ContentValues().apply { put("clave", Clave.resumir(nueva)) }
        return writableDatabase.update("usuarios", v, "id = ?", arrayOf("$usuario")) == 1
    }

    /** Se lleva también sus mascotas, citas e historial. */
    fun borrarUsuario(usuario: Long) { writableDatabase.delete("usuarios", "id = ?", arrayOf("$usuario")) }

    /** Cuenta de ejemplo. Su nombre no se puede registrar y no tiene contraseña, así que solo se abre con su botón. */
    fun entrarEjemplo(ahora: LocalDateTime): Long {
        consultar("SELECT id FROM usuarios WHERE nombre = ?", EJEMPLO) { it.getLong(0) }.firstOrNull()?.let { return it }
        return enBloque { checkNotNull(insertarUsuario(EJEMPLO, "")).also { cargarEjemplo(this, it, ahora) } }
    }

    /** Se guarda todo o no se guarda nada. */
    private fun <T> enBloque(hacer: () -> T): T {
        val db = writableDatabase
        db.beginTransaction()
        try {
            return hacer().also { db.setTransactionSuccessful() }
        } finally {
            db.endTransaction()
        }
    }

    // ---- Mascotas ----

    fun mascotas(usuario: Long): List<Mascota> =
        consultar("SELECT * FROM mascotas WHERE usuario = ? ORDER BY nombre COLLATE LOCALIZED", usuario, leer = ::leerMascota)

    fun mascota(usuario: Long, id: Long): Mascota? =
        consultar("SELECT * FROM mascotas WHERE usuario = ? AND id = ?", usuario, id, leer = ::leerMascota).firstOrNull()

    fun guardar(usuario: Long, m: Mascota): Long {
        val v = ContentValues().apply {
            put("usuario", usuario); put("nombre", m.nombre); put("especie", m.especie); put("raza", m.raza)
            put("nacimiento", m.nacimiento?.toString()); put("peso", m.peso); put("notas", m.notas); put("foto", m.foto)
        }
        if (m.id == 0L) return writableDatabase.insertOrThrow("mascotas", null, v)
        writableDatabase.update("mascotas", v, "id = ? AND usuario = ?", arrayOf("${m.id}", "$usuario"))
        return m.id
    }

    fun borrarMascota(usuario: Long, id: Long) {
        writableDatabase.delete("mascotas", "id = ? AND usuario = ?", arrayOf("$id", "$usuario"))
    }

    /** Las fotos que usa alguna mascota de cualquier cuenta. */
    fun fotos(): Set<String> = consultar("SELECT foto FROM mascotas WHERE foto IS NOT NULL") { it.getString(0) }.toSet()

    // ---- Citas y recordatorios ----

    fun pendientes(usuario: Long, tipo: Tipo? = null): List<Evento> =
        eventos(usuario, "e.hecho = 0" + (tipo?.let { " AND e.tipo = '$it'" } ?: ""), "ASC")

    fun historial(usuario: Long): List<Evento> = eventos(usuario, "e.hecho = 1", "DESC")

    /** Pasa el evento al historial. Si se repite, crea el siguiente y devuelve su id. */
    fun marcarHecho(usuario: Long, e: Evento, ahora: LocalDateTime): Long? = enBloque {
        guardar(usuario, e.copy(hecho = true, repetir = Repetir.NUNCA))
        e.repetir.siguiente(e.fecha, ahora)?.let { guardar(usuario, e.copy(id = 0, fecha = it)) }
    }

    fun evento(usuario: Long, id: Long): Evento? = eventos(usuario, "e.id = $id", "ASC").firstOrNull()

    private fun eventos(usuario: Long, filtro: String, orden: String) = consultar(
        "SELECT e.*, m.nombre AS de, m.especie AS especie, m.foto AS foto FROM eventos e JOIN mascotas m ON m.id = e.mascota WHERE m.usuario = ? AND $filtro ORDER BY e.fecha $orden, e.id",
        usuario, leer = ::leerEvento
    )

    fun guardar(usuario: Long, e: Evento): Long {
        requireNotNull(mascota(usuario, e.mascotaId)) { "La mascota no es de esta cuenta" }
        val v = ContentValues().apply {
            put("mascota", e.mascotaId); put("tipo", e.tipo.name); put("titulo", e.titulo)
            put("fecha", FORMATO.format(e.fecha)); put("notas", e.notas); put("hecho", if (e.hecho) 1 else 0)
            put("repetir", e.repetir.name)
        }
        if (e.id == 0L) return writableDatabase.insertOrThrow("eventos", null, v)
        checkNotNull(evento(usuario, e.id)) { "El registro no es de esta cuenta" }
        writableDatabase.update("eventos", v, "id = ?", arrayOf("${e.id}"))
        return e.id
    }

    fun borrarEvento(usuario: Long, id: Long) {
        writableDatabase.delete("eventos", "id = ? AND mascota IN (SELECT id FROM mascotas WHERE usuario = ?)", arrayOf("$id", "$usuario"))
    }

    // ---- Lectura ----

    private fun <T> consultar(sql: String, vararg valores: Any, leer: (Cursor) -> T): List<T> =
        readableDatabase.rawQuery(sql, valores.map { it.toString() }.toTypedArray()).use { c ->
            buildList { while (c.moveToNext()) add(leer(c)) }
        }

    private fun Cursor.texto(columna: String): String? = getString(getColumnIndexOrThrow(columna))
    private fun Cursor.numero(columna: String): Long = getLong(getColumnIndexOrThrow(columna))

    private fun leerMascota(c: Cursor) = Mascota(
        c.numero("id"), c.texto("nombre")!!, c.texto("especie")!!, c.texto("raza")!!,
        c.texto("nacimiento")?.let(LocalDate::parse), c.texto("peso")?.toDouble(), c.texto("notas")!!, c.texto("foto")
    )

    private fun leerEvento(c: Cursor) = Evento(
        c.numero("id"), c.numero("mascota"), Tipo.valueOf(c.texto("tipo")!!), c.texto("titulo")!!,
        LocalDateTime.parse(c.texto("fecha")!!), c.texto("notas")!!, c.numero("hecho") == 1L,
        Repetir.valueOf(c.texto("repetir")!!), c.texto("de")!!, c.texto("especie")!!, c.texto("foto")
    )

    companion object {
        private const val EJEMPLO = "(ejemplo)"

        // Siempre con el mismo largo, para que ordenar el texto ordene las fechas
        private val FORMATO = java.time.format.DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm")

        @Volatile private var unica: Datos? = null
        fun de(c: Context): Datos = unica ?: synchronized(this) { unica ?: Datos(c.applicationContext).also { unica = it } }
        internal fun cerrar() { unica?.close(); unica = null }
    }
}
