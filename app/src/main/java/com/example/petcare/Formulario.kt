package com.example.petcare

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout
import com.google.android.material.snackbar.Snackbar
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.concurrent.thread

/** Lo común de los dos formularios: textos, listas, errores y borrar. */
abstract class Formulario : Pantalla() {
    protected val id by lazy { intent.getLongExtra("id", 0) }

    protected fun campo(vista: Int): EditText = findViewById(vista)
    protected fun texto(vista: Int): String = campo(vista).text.toString().trim()

    protected fun opciones(vista: Int, lista: List<String>) =
        findViewById<AutoCompleteTextView>(vista).setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, lista))

    /** Pone o quita el error de un campo. Devuelve true si el campo está bien. */
    protected fun revisar(caja: Int, error: String?): Boolean {
        findViewById<TextInputLayout>(caja).error = error
        return error == null
    }

    protected fun limpiarErrores(vararg pares: Pair<Int, Int>) =
        pares.forEach { (vista, caja) -> campo(vista).doAfterTextChanged { revisar(caja, null) } }

    protected fun elegirDia(inicial: LocalDate, tope: LocalDate? = null, listo: (LocalDate) -> Unit) =
        DatePickerDialog(this, { _, a, m, d -> listo(LocalDate.of(a, m + 1, d)) }, inicial.year, inicial.monthValue - 1, inicial.dayOfMonth).apply {
            if (tope != null) datePicker.maxDate = tope.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.show()

    protected fun botonBorrar(pregunta: String, detalle: String, borrar: () -> Unit) = findViewById<View>(R.id.btnBorrar).let { b ->
        b.isVisible = id != 0L
        b.setOnClickListener {
            MaterialAlertDialogBuilder(this).setTitle(pregunta).setMessage(detalle)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Borrar") { _, _ -> borrar(); finish() }.show()
        }
    }
}

class MascotaAct : Formulario() {
    private var foto: String? = null
    private val elegir = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { origen ->
        if (origen != null) thread {
            val nueva = Fotos.copiar(this, origen)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                if (nueva == null) Snackbar.make(findViewById(R.id.raiz), "No se pudo abrir esa foto", Snackbar.LENGTH_LONG).show()
                else verFoto(nueva)
            }
        }
    }

    private fun verFoto(nombre: String?) {
        foto = nombre
        findViewById<ImageView>(R.id.foto).ponerFoto(nombre, figura(texto(R.id.txtEspecie)))
        findViewById<TextView>(R.id.btnFoto).text = if (nombre == null) "Poner foto" else "Cambiar foto"
        findViewById<View>(R.id.btnQuitarFoto).isVisible = nombre != null
    }

    override fun onSaveInstanceState(estado: Bundle) {
        super.onSaveInstanceState(estado)
        estado.putString("foto", foto)
    }

    override fun onPostCreate(savedInstanceState: Bundle?) {
        super.onPostCreate(savedInstanceState)
        if (usuario != 0L) verFoto(foto)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        preparar(R.layout.activity_mascota, if (id == 0L) "Nueva mascota" else "Editar mascota")
        opciones(R.id.txtEspecie, ESPECIES)

        foto = savedInstanceState?.getString("foto")
        val pedirFoto = View.OnClickListener { elegir.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        findViewById<View>(R.id.foto).setOnClickListener(pedirFoto)
        findViewById<View>(R.id.btnFoto).setOnClickListener(pedirFoto)
        findViewById<View>(R.id.btnQuitarFoto).setOnClickListener { verFoto(null) }
        // Sin foto se ve el dibujo de la especie, así que cambia con ella
        campo(R.id.txtEspecie).doAfterTextChanged { if (foto == null) verFoto(null) }
        if (savedInstanceState == null && id != 0L) {
            val m = datos.mascota(usuario, id) ?: return finish()
            foto = m.foto
            campo(R.id.txtNombre).setText(m.nombre)
            findViewById<AutoCompleteTextView>(R.id.txtEspecie).setText(m.especie, false)
            campo(R.id.txtRaza).setText(m.raza)
            campo(R.id.txtNacimiento).setText(m.nacimiento?.let { Fechas.texto(it) })
            campo(R.id.txtPeso).setText(m.peso?.toBigDecimal()?.stripTrailingZeros()?.toPlainString())
            campo(R.id.txtNotas).setText(m.notas)
        }
        limpiarErrores(R.id.txtNombre to R.id.cajaNombre, R.id.txtEspecie to R.id.cajaEspecie, R.id.txtPeso to R.id.cajaPeso)
        campo(R.id.txtNacimiento).setOnClickListener {
            val hoy = LocalDate.now()
            elegirDia(Fechas.dia(texto(R.id.txtNacimiento)) ?: hoy, hoy) { campo(R.id.txtNacimiento).setText(Fechas.texto(it)) }
        }
        findViewById<View>(R.id.btnGuardar).setOnClickListener { guardar() }
        botonBorrar("¿Borrar esta mascota?", "También se borran sus citas, recordatorios e historial.") {
            datos.pendientes(usuario).filter { it.mascotaId == id }.forEach { Avisos.cancelar(this, it.id) }
            datos.borrarMascota(usuario, id)
        }
    }

    private fun guardar() {
        val peso = texto(R.id.txtPeso)
        val bien = listOf(
            revisar(R.id.cajaNombre, if (texto(R.id.txtNombre).isEmpty()) "Escribe el nombre" else null),
            revisar(R.id.cajaEspecie, if (texto(R.id.txtEspecie).isEmpty()) "Elige la especie" else null),
            revisar(R.id.cajaPeso, if (peso.isNotEmpty() && leerPeso(peso) == null) "Escribe un peso mayor que 0" else null)
        ).all { it }
        if (!bien) return
        datos.guardar(usuario, Mascota(id, texto(R.id.txtNombre), texto(R.id.txtEspecie), texto(R.id.txtRaza), Fechas.dia(texto(R.id.txtNacimiento)), leerPeso(peso), texto(R.id.txtNotas), foto))
        finish()
    }
}

class EventoAct : Formulario() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        val evento = if (id == 0L) null else datos.evento(usuario, id) ?: return finish()
        val tipo = evento?.tipo ?: Tipo.valueOf(intent.getStringExtra("tipo") ?: Tipo.CITA.name)
        val esCita = tipo == Tipo.CITA
        preparar(R.layout.activity_evento, when { evento != null && esCita -> "Editar cita"; evento != null -> "Editar recordatorio"; esCita -> "Nueva cita"; else -> "Nuevo recordatorio" })

        // Dos mascotas pueden llamarse igual, así que se guarda la elegida por posición
        val mascotas = datos.mascotas(usuario)
        val nombres = mascotas.mapIndexed { i, m -> if (mascotas.count { it.nombre == m.nombre } > 1) "${m.nombre} (${i + 1})" else m.nombre }
        opciones(R.id.txtMascota, nombres)
        opciones(R.id.txtRepetir, Repetir.entries.map { it.texto })
        findViewById<View>(R.id.cajaRepetir).isVisible = !esCita

        if (savedInstanceState == null) {
            val elegida = if (mascotas.size == 1) 0 else {
                val deQuien = evento?.mascotaId ?: intent.getLongExtra("mascota", 0)
                mascotas.indexOfFirst { it.id == deQuien }
            }
            findViewById<AutoCompleteTextView>(R.id.txtRepetir).setText((evento?.repetir ?: Repetir.NUNCA).texto, false)
            if (elegida >= 0) findViewById<AutoCompleteTextView>(R.id.txtMascota).setText(nombres[elegida], false)
            if (evento != null) {
                campo(R.id.txtTitulo).setText(evento.titulo)
                campo(R.id.txtFecha).setText(Fechas.texto(evento.fecha))
                campo(R.id.txtNotas).setText(evento.notas)
            }
        }
        limpiarErrores(R.id.txtMascota to R.id.cajaMascota, R.id.txtTitulo to R.id.cajaTitulo, R.id.txtFecha to R.id.cajaFecha)
        campo(R.id.txtFecha).setOnClickListener {
            val actual = Fechas.diaYHora(texto(R.id.txtFecha)) ?: LocalDateTime.now().plusHours(1).withMinute(0)
            elegirDia(actual.toLocalDate()) { dia ->
                TimePickerDialog(this, { _, h, m -> campo(R.id.txtFecha).setText(Fechas.texto(dia.atTime(h, m))) }, actual.hour, actual.minute, true).show()
            }
        }
        findViewById<View>(R.id.btnGuardar).setOnClickListener {
            val mascota = mascotas.getOrNull(nombres.indexOf(texto(R.id.txtMascota)))
            val fecha = Fechas.diaYHora(texto(R.id.txtFecha))
            val bien = listOf(
                revisar(R.id.cajaMascota, if (mascota == null) "Elige la mascota" else null),
                revisar(R.id.cajaTitulo, if (texto(R.id.txtTitulo).isEmpty()) "Escribe el motivo" else null),
                revisar(R.id.cajaFecha, if (fecha == null) "Elige la fecha y la hora" else null)
            ).all { it }
            if (!bien) return@setOnClickListener
            val nuevo = Evento(id, mascota!!.id, tipo, texto(R.id.txtTitulo), fecha!!, texto(R.id.txtNotas), evento?.hecho ?: false,
                Repetir.entries.firstOrNull { it.texto == texto(R.id.txtRepetir) } ?: Repetir.NUNCA)
            Avisos.programar(this, nuevo.copy(id = datos.guardar(usuario, nuevo)))
            finish()
        }
        botonBorrar(if (esCita) "¿Borrar esta cita?" else "¿Borrar este recordatorio?", "No se puede deshacer.") {
            Avisos.cancelar(this, id)
            datos.borrarEvento(usuario, id)
        }
    }
}
