package com.example.petcare

import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DatosTest {
    // Sin archivo: la base vive en memoria y no toca los datos reales
    private val datos = Datos(ApplicationProvider.getApplicationContext(), null)
    private val ahora = LocalDateTime.of(2026, 3, 15, 12, 0)

    @After fun cerrar() = datos.close()

    @Test fun cuentas() {
        val ana = datos.crearUsuario("ana", "secreta123")
        assertNotNull(ana)
        assertNull(datos.crearUsuario("ana", "otraclave1"))
        assertEquals(ana, datos.entrar("ana", "secreta123"))
        assertNull(datos.entrar("ana", "mala"))
        assertNull(datos.entrar("nadie", "secreta123"))
    }

    @Test fun cambiarClaveYBorrarCuenta() {
        val ana = datos.crearUsuario("ana", "secreta123")!!
        val beto = datos.crearUsuario("beto", "secreta123")!!
        datos.guardar(ana, Mascota(nombre = "Luna", especie = "Perro"))
        datos.guardar(beto, Mascota(nombre = "Rex", especie = "Perro"))
        assertFalse(datos.cambiarClave(ana, "mala", "nueva12345"))
        assertTrue(datos.cambiarClave(ana, "secreta123", "nueva12345"))
        assertNull(datos.entrar("ana", "secreta123"))
        assertEquals(ana, datos.entrar("ana", "nueva12345"))
        datos.borrarUsuario(ana)
        assertNull(datos.entrar("ana", "nueva12345"))
        assertTrue(datos.mascotas(ana).isEmpty())
        assertEquals(1, datos.mascotas(beto).size)
    }

    @Test fun cadaCuentaVeSoloLoSuyo() {
        val ana = datos.crearUsuario("ana", "secreta123")!!
        val beto = datos.crearUsuario("beto", "secreta123")!!
        val luna = datos.guardar(ana, Mascota(nombre = "Luna", especie = "Perro"))
        val cita = datos.guardar(ana, Evento(mascotaId = luna, tipo = Tipo.CITA, titulo = "Vacuna", fecha = ahora))
        assertTrue(datos.mascotas(beto).isEmpty())
        assertNull(datos.evento(beto, cita))
        datos.borrarMascota(beto, luna)
        datos.borrarEvento(beto, cita)
        assertEquals(1, datos.pendientes(ana).size)
        assertThrows(IllegalArgumentException::class.java) {
            datos.guardar(beto, Evento(mascotaId = luna, tipo = Tipo.CITA, titulo = "x", fecha = ahora))
        }
    }

    @Test fun hechoPasaAlHistorialYBorrarMascotaBorraTodo() {
        val ana = datos.crearUsuario("ana", "secreta123")!!
        val luna = datos.guardar(ana, Mascota(nombre = "Luna", especie = "Perro", peso = 27.5))
        assertEquals(27.5, datos.mascota(ana, luna)!!.peso!!, 0.0)
        val id = datos.guardar(ana, Evento(mascotaId = luna, tipo = Tipo.CITA, titulo = "Vacuna", fecha = ahora))
        datos.guardar(ana, datos.evento(ana, id)!!.copy(hecho = true))
        assertTrue(datos.pendientes(ana).isEmpty())
        assertEquals(1, datos.historial(ana).size)
        datos.borrarMascota(ana, luna)
        assertTrue(datos.historial(ana).isEmpty())
    }

    @Test fun loQueSeRepiteCreaElSiguiente() {
        val ana = datos.crearUsuario("ana", "secreta123")!!
        val luna = datos.guardar(ana, Mascota(nombre = "Luna", especie = "Perro"))
        val id = datos.guardar(ana, Evento(mascotaId = luna, tipo = Tipo.RECORDATORIO, titulo = "Pastilla", fecha = ahora, repetir = Repetir.SEMANA))
        val nuevo = datos.marcarHecho(ana, datos.evento(ana, id)!!, ahora)!!
        assertEquals(listOf(nuevo), datos.pendientes(ana).map { it.id })
        assertEquals(ahora.plusWeeks(1), datos.evento(ana, nuevo)!!.fecha)
        assertEquals(Repetir.SEMANA, datos.evento(ana, nuevo)!!.repetir)
        assertEquals(Repetir.NUNCA, datos.historial(ana).single().repetir)
    }

    @Test fun actualizarConservaLosDatos() {
        val c = ApplicationProvider.getApplicationContext<Context>()
        c.openOrCreateDatabase("vieja.db", Context.MODE_PRIVATE, null).use { db ->
            db.execSQL("CREATE TABLE usuarios (id INTEGER PRIMARY KEY, nombre TEXT NOT NULL UNIQUE, clave TEXT NOT NULL)")
            db.execSQL("CREATE TABLE mascotas (id INTEGER PRIMARY KEY, usuario INTEGER NOT NULL, nombre TEXT NOT NULL, especie TEXT NOT NULL, raza TEXT NOT NULL, nacimiento TEXT, peso REAL, notas TEXT NOT NULL)")
            db.execSQL("CREATE TABLE eventos (id INTEGER PRIMARY KEY, mascota INTEGER NOT NULL, tipo TEXT NOT NULL, titulo TEXT NOT NULL, fecha TEXT NOT NULL, notas TEXT NOT NULL, hecho INTEGER NOT NULL)")
            db.execSQL("INSERT INTO usuarios VALUES (1, 'ana', 'x')")
            db.execSQL("INSERT INTO mascotas VALUES (1, 1, 'Luna', 'Perro', '', NULL, NULL, '')")
            db.execSQL("INSERT INTO eventos VALUES (1, 1, 'CITA', 'Vacuna', '2026-03-15T12:00', '', 0)")
            db.version = 1
        }
        Datos(c, "vieja.db").use {
            val e = it.pendientes(1).single()
            assertEquals("Vacuna", e.titulo)
            assertEquals(Repetir.NUNCA, e.repetir)
        }
    }

    @Test fun ejemploSeCreaUnaVezYOrdenado() {
        val id = datos.entrarEjemplo(ahora)
        assertEquals(id, datos.entrarEjemplo(ahora))
        assertEquals(3, datos.mascotas(id).size)
        val p = datos.pendientes(id)
        assertEquals(p.sortedBy { it.fecha }, p)
        assertTrue(p.none { it.atrasado(ahora) })
        assertNull(datos.entrar("(ejemplo)", ""))
    }
}
