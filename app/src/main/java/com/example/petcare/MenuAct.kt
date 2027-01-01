package com.example.petcare

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible

class MenuAct : ConFilas() {
    private val permiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        preparar(R.layout.activity_menu)
        findViewById<View>(R.id.btnPrimera).setOnClickListener { startActivity(Intent(this, MascotaAct::class.java)) }
        findViewById<View>(R.id.btnAjustes).setOnClickListener { startActivity(Intent(this, AjustesAct::class.java)) }
        if (savedInstanceState == null && Build.VERSION.SDK_INT >= 33) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun cuadro(id: Int, modo: Modo, icono: Int, detalle: String) = findViewById<View>(id).run {
        findViewById<ImageView>(R.id.icono).setImageResource(icono)
        findViewById<TextView>(R.id.titulo).text = modo.titulo
        findViewById<TextView>(R.id.detalle).text = detalle
        setOnClickListener { abrirLista(modo) }
    }

    override fun mostrar() {
        val pendientes = datos.pendientes(usuario)
        val lista = datos.mascotas(usuario)
        val mascotas = lista.size
        Fotos.limpiar(this, datos.fotos())
        fun contar(tipo: Tipo) = contar(pendientes.count { it.tipo == tipo }, "pendiente", "pendientes")
        cuadro(R.id.btnMascotas, Modo.MASCOTAS, R.drawable.ic_huella, contar(mascotas, "registrada", "registradas"))
        cuadro(R.id.btnCitas, Modo.CITAS, R.drawable.ic_cita, contar(Tipo.CITA))
        cuadro(R.id.btnRecordatorios, Modo.RECORDATORIOS, R.drawable.ic_recordatorio, contar(Tipo.RECORDATORIO))
        cuadro(R.id.btnHistorial, Modo.HISTORIAL, R.drawable.ic_historial, contar(datos.historial(usuario).size, "hecho", "hechos"))

        val tira = findViewById<LinearLayout>(R.id.tira)
        tira.removeAllViews()
        fun burbuja(nombre: String, foto: String?, dibujo: Int, alTocar: () -> Unit) {
            val v = layoutInflater.inflate(R.layout.burbuja, tira, false)
            v.findViewById<TextView>(R.id.titulo).text = nombre
            v.findViewById<ImageView>(R.id.icono).ponerFoto(foto, dibujo)
            v.setOnClickListener { alTocar() }
            tira.addView(v)
        }
        lista.forEach { m -> burbuja(m.nombre, m.foto, figura(m.especie)) { abrirLista(Modo.FICHA, m.id) } }
        if (mascotas > 0) burbuja("Agregar", null, R.drawable.ic_mas) { startActivity(Intent(this, MascotaAct::class.java)) }
        findViewById<View>(R.id.btnPrimera).isVisible = mascotas == 0
        findViewById<TextView>(R.id.lblProximas).text = when {
            pendientes.isNotEmpty() -> "Lo próximo"
            mascotas == 0 -> "Agrega tu primera mascota"
            else -> "No hay nada pendiente"
        }
        val caja = findViewById<LinearLayout>(R.id.proximas)
        caja.removeAllViews()
        // Lo que toca primero va en grande; lo siguiente, en filas normales
        val filas = pendientes.take(4).map { fila(it) }
        filas.forEachIndexed { i, f ->
            val v = layoutInflater.inflate(if (i == 0) R.layout.destacada else R.layout.fila, caja, false)
            (v.layoutParams as ViewGroup.MarginLayoutParams).topMargin = if (i > 1) 0 else dp(8)
            pintar(v, f, primera = i <= 1, ultima = i == filas.lastIndex)
            v.setOnClickListener { f.alTocar?.invoke() }
            caja.addView(v)
        }
    }
}
