package com.example.petcare

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

val ESPECIES = listOf("Perro", "Gato", "Ave", "Conejo", "Pez", "Otra")

enum class Tipo { CITA, RECORDATORIO }

data class Mascota(
    val id: Long = 0,
    val nombre: String,
    val especie: String,
    val raza: String = "",
    val nacimiento: LocalDate? = null,
    val peso: Double? = null,
    val notas: String = "",
)

data class Evento(
    val id: Long = 0,
    val mascotaId: Long,
    val tipo: Tipo,
    val titulo: String,
    val fecha: LocalDateTime,
    val notas: String = "",
    val hecho: Boolean = false,
    val mascota: String = "",
) {
    fun atrasado(ahora: LocalDateTime) = !hecho && fecha < ahora

    /** Las citas avisan una hora antes; los recordatorios, a la hora exacta. */
    fun horaDeAviso(): LocalDateTime = if (tipo == Tipo.CITA) fecha.minusHours(1) else fecha
}

object Fechas {
    // "uuuu" con modo estricto rechaza fechas como 31/02/2026
    private val DIA = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val HORA = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT)

    fun texto(d: LocalDate): String = DIA.format(d)
    fun texto(d: LocalDateTime): String = HORA.format(d)
    fun dia(t: String): LocalDate? = intentar { LocalDate.parse(t.trim(), DIA) }
    fun diaYHora(t: String): LocalDateTime? = intentar { LocalDateTime.parse(t.trim(), HORA) }

    private fun <T> intentar(leer: () -> T): T? = try { leer() } catch (_: DateTimeParseException) { null }
}

fun edad(nacimiento: LocalDate, hoy: LocalDate): String {
    val p = Period.between(nacimiento, hoy)
    fun contar(n: Int, uno: String, varios: String) = "$n ${if (n == 1) uno else varios}"
    return when {
        p.years > 0 -> contar(p.years, "año", "años")
        p.months > 0 -> contar(p.months, "mes", "meses")
        else -> contar(p.days, "día", "días")
    }
}

/** Acepta coma o punto. Devuelve null si no es un peso posible. */
fun leerPeso(t: String): Double? = t.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 1000 }

fun errorDeUsuario(u: String): String? =
    if (Regex("[a-z0-9@._-]{3,60}").matches(u)) null else "Usa de 3 a 60 letras, números, punto, guion o @"

fun errorDeClave(c: String): String? = if (c.length >= 8) null else "Usa al menos 8 caracteres"
