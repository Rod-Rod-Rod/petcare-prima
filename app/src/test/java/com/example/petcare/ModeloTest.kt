package com.example.petcare

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ModeloTest {
    private val hoy = LocalDate.of(2026, 3, 15)

    @Test fun `la edad usa años, meses o días`() {
        assertEquals("4 años", edad(LocalDate.of(2021, 12, 1), hoy))
        assertEquals("1 año", edad(LocalDate.of(2025, 3, 15), hoy))
        assertEquals("11 meses", edad(LocalDate.of(2025, 3, 16), hoy))
        assertEquals("0 días", edad(hoy, hoy))
    }

    @Test fun `las fechas imposibles se rechazan`() {
        assertEquals(LocalDate.of(2028, 2, 29), Fechas.dia("29/02/2028"))
        assertNull(Fechas.dia("31/02/2026"))
        assertNull(Fechas.dia(""))
        val f = LocalDateTime.of(2026, 1, 5, 9, 30)
        assertEquals(f, Fechas.diaYHora(Fechas.texto(f)))
    }

    @Test fun `el peso acepta coma y rechaza lo imposible`() {
        assertEquals(4.5, leerPeso("4,5")!!, 0.0)
        listOf("0", "-1", "abc", "5000", "NaN", "").forEach { assertNull(it, leerPeso(it)) }
    }

    @Test fun `la contraseña se guarda resumida y con sal`() {
        val a = Clave.resumir("secreta123")
        assertFalse(a.contains("secreta123"))
        assertNotEquals(a, Clave.resumir("secreta123"))
        assertTrue(Clave.coincide("secreta123", a))
        assertFalse(Clave.coincide("Secreta123", a))
        assertFalse(Clave.coincide("", ""))
    }

    @Test fun `valida usuario y contraseña`() {
        assertNull(errorDeUsuario("ana@correo.com"))
        listOf("ab", "(ejemplo)", "con espacio").forEach { assertNotNull(it, errorDeUsuario(it)) }
        assertNotNull(errorDeClave("1234567"))
    }

    @Test fun `la cita avisa una hora antes y lo hecho no se atrasa`() {
        val f = LocalDateTime.of(2026, 3, 1, 10, 0)
        val cita = Evento(mascotaId = 1, tipo = Tipo.CITA, titulo = "x", fecha = f)
        assertEquals(f.minusHours(1), cita.horaDeAviso())
        assertEquals(f, cita.copy(tipo = Tipo.RECORDATORIO).horaDeAviso())
        assertTrue(cita.atrasado(f.plusMinutes(1)))
        assertFalse(cita.copy(hecho = true).atrasado(f.plusMinutes(1)))
    }
}
