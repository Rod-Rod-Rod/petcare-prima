package com.example.petcare

import android.view.View
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.TextView
import android.content.Intent
import android.content.res.ColorStateList
import androidx.core.view.isVisible
import com.google.android.material.snackbar.Snackbar
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class Fila(
    val titulo: String, val detalle: String = "", val icono: Int = 0, val foto: String? = null, val portada: Mascota? = null, val alerta: Boolean = false,
    val notas: String = "", val cuando: String = "", val pronto: Boolean = false, val hecho: Boolean? = null, val alActuar: () -> Unit = {}, val alTocar: (() -> Unit)? = null
) {
    val esSeccion get() = alTocar == null
}

fun figura(especie: String) = when (especie) {
    "Perro" -> R.drawable.ic_perro
    "Gato" -> R.drawable.ic_gato
    "Ave" -> R.drawable.ic_ave
    "Conejo" -> R.drawable.ic_conejo
    "Pez" -> R.drawable.ic_pez
    else -> R.drawable.ic_huella
}

/** Las filas de un grupo comparten una sola tarjeta: redonda arriba y abajo, recta en medio. */
fun fondoDeGrupo(primera: Boolean, ultima: Boolean) = when {
    primera && ultima -> R.drawable.tarjeta
    primera -> R.drawable.tarjeta_arriba
    ultima -> R.drawable.tarjeta_abajo
    else -> R.drawable.tarjeta_medio
}

/** Lo común del menú y las listas: mostrar citas y recordatorios, y marcarlos como hechos. */
abstract class ConFilas : Pantalla() {
    protected abstract fun mostrar()

    override fun onResume() {
        super.onResume()
        if (usuario != 0L) mostrar()
    }

    protected fun pintar(v: View, f: Fila, primera: Boolean = true, ultima: Boolean = true) {
        v.findViewById<TextView>(R.id.titulo).text = f.titulo
        if (f.esSeccion) return
        // La tarjeta destacada no tiene línea ni cambia de color
        val linea = v.findViewById<View>(R.id.linea)
        if (linea != null) {
            v.setBackgroundResource(fondoDeGrupo(primera, ultima))
            linea.visibility = if (primera) View.INVISIBLE else View.VISIBLE
        }
        v.findViewById<ImageView>(R.id.icono).ponerFoto(f.foto, f.icono)
        v.findViewById<TextView>(R.id.detalle).apply { text = f.detalle; isVisible = f.detalle.isNotEmpty() }
        v.findViewById<TextView>(R.id.notas).apply { text = f.notas; isVisible = f.notas.isNotEmpty() }
        v.findViewById<TextView>(R.id.cuando).apply {
            text = f.cuando
            isVisible = f.cuando.isNotEmpty()
            if (linea != null) setTextColor(getColor(if (f.alerta) R.color.alerta else if (f.pronto) R.color.acento else R.color.text))
        }
        v.findViewById<View>(R.id.accion).apply {
            isVisible = f.hecho != null
            contentDescription = (if (f.hecho == true) "Regresar a pendientes: " else "Marcar como hecho: ") + f.titulo
            setOnClickListener { f.alActuar() }
            if (this is ImageButton) {
                setImageResource(if (f.hecho == true) R.drawable.ic_hecho else R.drawable.ic_circulo_vacio)
                imageTintList = ColorStateList.valueOf(getColor(R.color.acento))
            }
        }
    }

    protected fun abrirEvento(tipo: Tipo, id: Long = 0, mascota: Long = 0) =
        startActivity(Intent(this, EventoAct::class.java).putExtra("id", id).putExtra("tipo", tipo.name).putExtra("mascota", mascota))

    protected fun abrirLista(modo: Modo, mascota: Long = 0) =
        startActivity(Intent(this, ListaAct::class.java).putExtra("modo", modo.name).putExtra("mascota", mascota))

    protected fun avisar(texto: String, deshacer: (() -> Unit)? = null) =
        Snackbar.make(findViewById(R.id.raiz), texto, Snackbar.LENGTH_LONG).apply {
            if (deshacer != null) setAction("Deshacer") { deshacer(); mostrar() }
        }.show()

    protected fun peso(m: Mascota) = m.peso?.let { "${it.toBigDecimal().stripTrailingZeros().toPlainString()} kg" }

    protected fun datosDe(m: Mascota) = listOfNotNull(
        m.especie, m.raza.ifEmpty { null }, m.nacimiento?.let { edad(it, LocalDate.now()) }, peso(m)
    ).joinToString(" · ")

    protected fun fila(e: Evento, conNombre: Boolean = true): Fila {
        val ahora = LocalDateTime.now()
        val atrasado = e.atrasado(ahora)
        val renglones = listOfNotNull(
            if (conNombre) e.mascota else null, e.repetir.takeIf { it != Repetir.NUNCA }?.texto
        ).joinToString(" · ")
        return Fila(
            e.titulo, renglones,
            if (conNombre) figura(e.especie) else if (e.tipo == Tipo.CITA) R.drawable.ic_cita else R.drawable.ic_recordatorio,
            if (conNombre) e.foto else null, null, atrasado, e.notas,
            cuando = (if (atrasado) "Atrasado: " else "") + Fechas.cercana(e.fecha, ahora.toLocalDate()),
            pronto = !e.hecho && ChronoUnit.DAYS.between(ahora.toLocalDate(), e.fecha.toLocalDate()) <= 1,
            hecho = e.hecho, alActuar = { if (e.hecho) reabrir(e) else terminar(e) }
        ) { abrirEvento(e.tipo, e.id) }
    }

    private fun terminar(e: Evento) {
        val siguiente = datos.marcarHecho(usuario, e, LocalDateTime.now())?.let { datos.evento(usuario, it) }
        Avisos.cancelar(this, e.id)
        siguiente?.let { Avisos.programar(this, it) }
        mostrar()
        avisar(if (siguiente == null) "Pasó al historial" else "Hecho. Sigue: ${Fechas.cercana(siguiente.fecha, LocalDate.now())}") {
            siguiente?.let { Avisos.cancelar(this, it.id); datos.borrarEvento(usuario, it.id) }
            datos.guardar(usuario, e)
            Avisos.programar(this, e)
        }
    }

    private fun reabrir(e: Evento) {
        val abierto = e.copy(hecho = false)
        datos.guardar(usuario, abierto)
        Avisos.programar(this, abierto)
        mostrar()
        avisar("Volvió a pendientes") {
            datos.guardar(usuario, e)
            Avisos.cancelar(this, e.id)
        }
    }
}
