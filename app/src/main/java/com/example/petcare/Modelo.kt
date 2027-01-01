package com.example.petcare

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

val ESPECIES = listOf("Perro", "Gato", "Ave", "Conejo", "Pez", "Otra")

enum class Tipo { CITA, RECORDATORIO }

enum class Anticipacion(val texto: String, val minutos: Long) {
    CUARTO("15 minutos antes", 15), HORA("1 hora antes", 60), TRES_HORAS("3 horas antes", 180), DIA("1 día antes", 1440)
}

enum class Repetir(val texto: String, private val sumar: (LocalDateTime, Long) -> LocalDateTime) {
    NUNCA("No se repite", { f, _ -> f }),
    DIA("Cada día", LocalDateTime::plusDays),
    SEMANA("Cada semana", LocalDateTime::plusWeeks),
    MES("Cada mes", LocalDateTime::plusMonths),
    ANIO("Cada año", LocalDateTime::plusYears);

    /** La próxima fecha que todavía no pasó. Si se atrasó varias veces, se salta las perdidas. */
    fun siguiente(fecha: LocalDateTime, ahora: LocalDateTime): LocalDateTime? =
        if (this == NUNCA) null else generateSequence(1L) { it + 1 }.map { sumar(fecha, it) }.first { it > ahora }
}

data class Mascota(
    val id: Long = 0,
    val nombre: String,
    val especie: String,
    val raza: String = "",
    val nacimiento: LocalDate? = null,
    val peso: Double? = null,
    val notas: String = "",
    val foto: String? = null,
)

data class Evento(
    val id: Long = 0,
    val mascotaId: Long,
    val tipo: Tipo,
    val titulo: String,
    val fecha: LocalDateTime,
    val notas: String = "",
    val hecho: Boolean = false,
    val repetir: Repetir = Repetir.NUNCA,
    val mascota: String = "",
    val especie: String = "",
    val foto: String? = null,
) {
    fun atrasado(ahora: LocalDateTime) = !hecho && fecha < ahora

    /** Las citas avisan con anticipación; los recordatorios, a la hora exacta. */
    fun horaDeAviso(a: Anticipacion = Anticipacion.HORA): LocalDateTime = if (tipo == Tipo.CITA) fecha.minusMinutes(a.minutos) else fecha
}

object Fechas {
    // "uuuu" con modo estricto rechaza fechas como 31/02/2026
    private val DIA = DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val HORA = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm").withResolverStyle(ResolverStyle.STRICT)

    private val CERCA = DateTimeFormatter.ofPattern("EEE d MMM", Locale.forLanguageTag("es"))
    private val LEJOS = DateTimeFormatter.ofPattern("d MMM uuuu", Locale.forLanguageTag("es"))
    private val RELOJ = DateTimeFormatter.ofPattern("HH:mm")

    /** "Hoy, 10:00", "Mañana, 07:00" o "mié 30 dic, 10:00". */
    fun cercana(f: LocalDateTime, hoy: LocalDate): String {
        val dia = when (ChronoUnit.DAYS.between(hoy, f.toLocalDate())) {
            0L -> "Hoy"
            1L -> "Mañana"
            -1L -> "Ayer"
            else -> (if (ChronoUnit.DAYS.between(hoy, f.toLocalDate()) in -180..180) CERCA else LEJOS).format(f).replace(".", "")
        }
        return "$dia, ${RELOJ.format(f)}"
    }

    private val MES = DateTimeFormatter.ofPattern("LLLL uuuu", Locale.forLanguageTag("es"))

    /** El grupo de la lista al que pertenece: lo hecho va por mes y lo pendiente por cercanía. */
    fun grupo(e: Evento, ahora: LocalDateTime): String {
        if (e.hecho) return MES.format(e.fecha).replaceFirstChar { it.uppercase() }
        if (e.atrasado(ahora)) return "Atrasado"
        return when (ChronoUnit.DAYS.between(ahora.toLocalDate(), e.fecha.toLocalDate())) {
            0L -> "Hoy"
            1L -> "Mañana"
            in 2L..7L -> "En los próximos días"
            else -> "Más adelante"
        }
    }

    fun texto(d: LocalDate): String = DIA.format(d)
    fun texto(d: LocalDateTime): String = HORA.format(d)
    fun dia(t: String): LocalDate? = intentar { LocalDate.parse(t.trim(), DIA) }
    fun diaYHora(t: String): LocalDateTime? = intentar { LocalDateTime.parse(t.trim(), HORA) }

    private fun <T> intentar(leer: () -> T): T? = try { leer() } catch (_: DateTimeParseException) { null }
}

fun contar(n: Int, uno: String, varios: String) = "$n ${if (n == 1) uno else varios}"

fun edad(nacimiento: LocalDate, hoy: LocalDate): String {
    val p = Period.between(nacimiento, hoy)
    return when {
        p.years > 0 -> contar(p.years, "año", "años")
        p.months > 0 -> contar(p.months, "mes", "meses")
        else -> contar(p.days, "día", "días")
    }
}

/** Acepta coma o punto. Devuelve null si no es un peso posible. */
fun leerPeso(t: String): Double? = t.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 && it <= 1000 }

fun errorDeUsuario(u: String): String? =
    if (Regex("[a-z0-9@._-]{3,60}").matches(u)) null else "Usa de 3 a 60 letras, números o . - _ @"

fun errorDeClave(c: String): String? = if (c.length >= 8) null else "Usa al menos 8 caracteres"
