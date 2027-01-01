package com.example.petcare

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import androidx.core.view.isVisible
import java.time.LocalDate
import java.time.LocalDateTime

enum class Modo(val titulo: String, val vacio: String = "", val agregar: String? = null, val tipo: Tipo? = null) {
    MASCOTAS("Mascotas", "Todavía no hay mascotas.", "Agregar mascota"),
    CITAS("Citas", "No hay citas pendientes.", "Agregar cita", Tipo.CITA),
    RECORDATORIOS("Recordatorios", "No hay recordatorios pendientes.", "Agregar recordatorio", Tipo.RECORDATORIO),
    HISTORIAL("Historial", "Aquí aparece lo que marques como hecho."),
    FICHA("", agregar = "Agregar cita", tipo = Tipo.CITA),
}

/** Una sola lista sirve para mascotas, citas, recordatorios, historial y la ficha de una mascota. */
class ListaAct : ConFilas() {
    private val modo by lazy { Modo.valueOf(intent.getStringExtra("modo") ?: Modo.MASCOTAS.name) }
    private val mascota by lazy { intent.getLongExtra("mascota", 0) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        preparar(R.layout.activity_lista, modo.titulo)
        findViewById<TextView>(R.id.vacio).text = modo.vacio
        findViewById<ListView>(R.id.lista).emptyView = findViewById(R.id.vacio)
        findViewById<Button>(R.id.btnAgregar).apply {
            isVisible = modo.agregar != null
            text = modo.agregar
            setOnClickListener { agregar() }
        }
        findViewById<Button>(R.id.btnAgregarOtro).apply {
            isVisible = modo == Modo.FICHA
            setOnClickListener { abrirEvento(Tipo.RECORDATORIO, mascota = mascota) }
        }
    }

    private fun agregar() = when {
        modo == Modo.MASCOTAS -> editar(0)
        datos.mascotas(usuario).isEmpty() -> avisar("Primero agrega una mascota")
        else -> abrirEvento(modo.tipo!!, mascota = mascota)
    }

    private fun editar(id: Long) = startActivity(Intent(this, MascotaAct::class.java).putExtra("id", id))

    override fun mostrar() {
        val filas = when (modo) {
            Modo.MASCOTAS -> {
                val pendientes = datos.pendientes(usuario)
                val hoy = LocalDate.now()
                datos.mascotas(usuario).map { m ->
                    val sigue = pendientes.firstOrNull { it.mascotaId == m.id }?.let { "${Fechas.cercana(it.fecha, hoy)} · ${it.titulo}" }
                    Fila(m.nombre, datosDe(m), figura(m.especie), m.foto, notas = sigue ?: "Nada pendiente") { abrirLista(Modo.FICHA, m.id) }
                }
            }
            Modo.HISTORIAL -> porGrupos(datos.historial(usuario))
            Modo.FICHA -> ficha(datos.mascota(usuario, mascota) ?: return finish())
            else -> porGrupos(datos.pendientes(usuario, modo.tipo))
        }
        val lista = findViewById<ListView>(R.id.lista)
        val posicion = lista.onSaveInstanceState()
        lista.adapter = object : ArrayAdapter<Fila>(this, 0, filas) {
            override fun getViewTypeCount() = 3
            override fun getItemViewType(i: Int) = when { filas[i].portada != null -> 2; filas[i].esSeccion -> 1; else -> 0 }
            override fun areAllItemsEnabled() = false
            override fun isEnabled(i: Int) = !filas[i].esSeccion
            override fun getView(i: Int, vieja: View?, padre: ViewGroup): View =
                (vieja ?: layoutInflater.inflate(listOf(R.layout.fila, R.layout.seccion, R.layout.portada)[getItemViewType(i)], padre, false))
                    .also { v ->
                        // El primer grupo ya tiene el espacio de la lista
                        if (filas[i].esSeccion) v.setPadding(0, if (i == 0) 0 else dp(24), 0, dp(8))
                        filas[i].portada?.let { portada(v, it) } ?: pintar(v, filas[i], empieza(i), i == filas.lastIndex || filas[i + 1].esSeccion)
                    }

            private fun empieza(i: Int) = i == 0 || filas[i - 1].esSeccion || filas[i - 1].portada != null
        }
        lista.setOnItemClickListener { _, _, i, _ -> filas[i].alTocar?.invoke() }
        lista.onRestoreInstanceState(posicion)
    }

    private fun porGrupos(eventos: List<Evento>): List<Fila> {
        val ahora = LocalDateTime.now()
        return eventos.groupBy { Fechas.grupo(it, ahora) }.flatMap { (grupo, suyos) -> listOf(Fila(grupo)) + suyos.map { fila(it) } }
    }

    private fun portada(v: View, m: Mascota) {
        v.findViewById<ImageView>(R.id.icono).apply {
            ponerFoto(m.foto, figura(m.especie), 1200)
            contentDescription = if (m.foto == null) "Agregar foto de ${m.nombre}" else "Foto de ${m.nombre}"
        }
        v.findViewById<TextView>(R.id.titulo).text = m.nombre
        fun dato(caja: Int, valor: Int, texto: String?) {
            v.findViewById<View>(caja).isVisible = texto != null
            v.findViewById<TextView>(valor).text = texto
        }
        dato(R.id.raza, R.id.razaValor, m.raza.ifEmpty { m.especie })
        dato(R.id.edad, R.id.edadValor, m.nacimiento?.let { edad(it, LocalDate.now()) })
        dato(R.id.peso, R.id.pesoValor, peso(m))
        v.findViewById<TextView>(R.id.detalle).apply { text = m.notas; isVisible = m.notas.isNotEmpty() }
        v.findViewById<Button>(R.id.accion).apply {
            text = if (m.foto == null) "Poner foto" else "Editar"
            setOnClickListener { editar(m.id) }
        }
    }

    private fun ficha(m: Mascota): List<Fila> {
        val pendientes = datos.pendientes(usuario).filter { it.mascotaId == m.id }
        val hechos = datos.historial(usuario).filter { it.mascotaId == m.id }
        return buildList {
            add(Fila(m.nombre, portada = m) { editar(m.id) })
            add(Fila(if (pendientes.isEmpty()) "Nada pendiente" else "Próximo"))
            addAll(pendientes.map { fila(it, conNombre = false) })
            if (hechos.isNotEmpty()) add(Fila("Historial"))
            addAll(hechos.map { fila(it, conNombre = false) })
        }
    }
}
