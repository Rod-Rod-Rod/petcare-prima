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

    @Test fun `las fechas cercanas se leen fácil`() {
        assertEquals("Hoy, 09:30", Fechas.cercana(hoy.atTime(9, 30), hoy))
        assertEquals("Mañana, 07:00", Fechas.cercana(hoy.plusDays(1).atTime(7, 0), hoy))
        assertEquals("mié 18 mar, 10:00", Fechas.cercana(hoy.plusDays(3).atTime(10, 0), hoy))
        assertEquals("5 ene 2027, 15:00", Fechas.cercana(LocalDateTime.of(2027, 1, 5, 15, 0), hoy))
    }

    @Test fun `las listas se agrupan por cercanía`() {
        val ahora = hoy.atTime(12, 0)
        fun grupo(f: LocalDateTime, hecho: Boolean = false) =
            Fechas.grupo(Evento(mascotaId = 1, tipo = Tipo.CITA, titulo = "x", fecha = f, hecho = hecho), ahora)
        assertEquals("Atrasado", grupo(hoy.atTime(9, 0)))
        assertEquals("Hoy", grupo(hoy.atTime(18, 0)))
        assertEquals("Mañana", grupo(hoy.plusDays(1).atTime(7, 0)))
        assertEquals("En los próximos días", grupo(hoy.plusDays(7).atTime(7, 0)))
        assertEquals("Más adelante", grupo(hoy.plusDays(8).atTime(7, 0)))
        assertEquals("Marzo 2026", grupo(hoy.atTime(9, 0), hecho = true))
    }

    @Test fun `lo que se repite salta las fechas perdidas`() {
        val f = LocalDateTime.of(2026, 1, 31, 8, 0)
        assertNull(Repetir.NUNCA.siguiente(f, f))
        assertEquals(LocalDateTime.of(2026, 2, 28, 8, 0), Repetir.MES.siguiente(f, f))
        assertEquals(LocalDateTime.of(2026, 3, 31, 8, 0), Repetir.MES.siguiente(f, LocalDateTime.of(2026, 3, 1, 0, 0)))
        assertEquals(LocalDateTime.of(2026, 2, 7, 8, 0), Repetir.SEMANA.siguiente(f, f))
    }

    @Test fun `la cita avisa una hora antes y lo hecho no se atrasa`() {
        val f = LocalDateTime.of(2026, 3, 1, 10, 0)
        val cita = Evento(mascotaId = 1, tipo = Tipo.CITA, titulo = "x", fecha = f)
        assertEquals(f.minusHours(1), cita.horaDeAviso())
        assertEquals(f.minusDays(1), cita.horaDeAviso(Anticipacion.DIA))
        assertEquals(f, cita.copy(tipo = Tipo.RECORDATORIO).horaDeAviso())
        assertTrue(cita.atrasado(f.plusMinutes(1)))
        assertFalse(cita.copy(hecho = true).atrasado(f.plusMinutes(1)))
    }
}
