package com.example.petcare

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime

@RunWith(AndroidJUnit4::class)
class DatosTest {
    // Sin archivo: la base vive en memoria y no toca los datos reales
    private val datos = Datos(InstrumentationRegistry.getInstrumentation().targetContext, null)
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
