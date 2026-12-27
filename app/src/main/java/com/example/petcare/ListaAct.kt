package com.example.petcare

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ListView
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.snackbar.Snackbar
import java.time.LocalDate
import java.time.LocalDateTime

enum class Modo(val titulo: String, val vacio: String, val tipo: Tipo? = null) {
    MASCOTAS("Mascotas", "Todavía no hay mascotas."),
    CITAS("Citas", "No hay citas pendientes.", Tipo.CITA),
    RECORDATORIOS("Recordatorios", "No hay recordatorios pendientes.", Tipo.RECORDATORIO),
    HISTORIAL("Historial", "Aquí aparece lo que marques como hecho."),
}

class Fila(val titulo: String, val detalle: String, val alerta: Boolean = false, val accion: String? = null, val alTocar: () -> Unit, val alActuar: () -> Unit = {})

/** Una sola lista sirve para mascotas, citas, recordatorios e historial. */
class ListaAct : Pantalla() {
    private val modo by lazy { Modo.valueOf(intent.getStringExtra("modo") ?: Modo.MASCOTAS.name) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        preparar(R.layout.activity_lista, modo.titulo)
        findViewById<TextView>(R.id.vacio).text = modo.vacio
        findViewById<ListView>(R.id.lista).emptyView = findViewById(R.id.vacio)
        findViewById<Button>(R.id.btnAgregar).apply {
            isVisible = modo != Modo.HISTORIAL
            text = when (modo) {
                Modo.MASCOTAS -> "Agregar mascota"
                Modo.CITAS -> "Agregar cita"
                else -> "Agregar recordatorio"
            }
            setOnClickListener { agregar() }
        }
    }

    override fun onResume() {
        super.onResume()
        if (usuario != 0L) mostrar()
    }

    private fun agregar() {
        if (modo == Modo.MASCOTAS) return abrir(MascotaAct::class.java, 0)
        if (datos.mascotas(usuario).isEmpty()) return avisar("Primero agrega una mascota")
        abrir(EventoAct::class.java, 0)
    }

    private fun abrir(pantalla: Class<*>, id: Long) =
        startActivity(Intent(this, pantalla).putExtra("id", id).putExtra("tipo", (modo.tipo ?: Tipo.CITA).name))

    private fun avisar(texto: String) = Snackbar.make(findViewById(R.id.raiz), texto, Snackbar.LENGTH_LONG).show()

    private fun mostrar() {
        val filas = when (modo) {
            Modo.MASCOTAS -> datos.mascotas(usuario).map(::fila)
            Modo.HISTORIAL -> datos.historial(usuario).map(::fila)
            else -> datos.pendientes(usuario, modo.tipo).map(::fila)
        }
        val lista = findViewById<ListView>(R.id.lista)
        val posicion = lista.onSaveInstanceState()
        lista.adapter = object : ArrayAdapter<Fila>(this, R.layout.fila, filas) {
            override fun getView(i: Int, vieja: View?, padre: ViewGroup): View {
                val v = vieja ?: layoutInflater.inflate(R.layout.fila, padre, false)
                val f = filas[i]
                v.findViewById<TextView>(R.id.titulo).text = f.titulo
                v.findViewById<TextView>(R.id.detalle).apply {
                    text = f.detalle
                    setTextColor(getColor(if (f.alerta) R.color.alerta else R.color.parraf))
                }
                v.findViewById<Button>(R.id.accion).apply {
                    isVisible = f.accion != null
                    text = f.accion
                    contentDescription = "${f.accion}: ${f.titulo}"
                    setOnClickListener { f.alActuar() }
                }
                return v
            }
        }
        lista.setOnItemClickListener { _, _, i, _ -> filas[i].alTocar() }
        lista.onRestoreInstanceState(posicion)
    }

    private fun fila(m: Mascota) = Fila(
        m.nombre,
        listOfNotNull(
            m.especie, m.raza.ifEmpty { null }, m.nacimiento?.let { edad(it, LocalDate.now()) },
            m.peso?.let { "${it.toBigDecimal().stripTrailingZeros().toPlainString()} kg" }
        ).joinToString(" · "),
        alTocar = { abrir(MascotaAct::class.java, m.id) }
    )

    private fun fila(e: Evento): Fila {
        val atrasado = e.atrasado(LocalDateTime.now())
        return Fila(
            "${e.mascota}: ${e.titulo}",
            Fechas.texto(e.fecha) + (if (atrasado) " · Atrasado" else "") + (if (e.notas.isEmpty()) "" else "\n${e.notas}"),
            atrasado, if (e.hecho) "Reabrir" else "Hecho",
            alTocar = { abrir(EventoAct::class.java, e.id) },
            alActuar = {
                val nuevo = e.copy(hecho = !e.hecho)
                datos.guardar(usuario, nuevo)
                Avisos.programar(this, nuevo)
                mostrar()
                avisar(if (nuevo.hecho) "Pasó al historial" else "Volvió a pendientes")
            }
        )
    }
}
