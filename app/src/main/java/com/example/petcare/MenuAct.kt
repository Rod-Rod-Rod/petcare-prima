package com.example.petcare

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts

class MenuAct : Pantalla() {
    private val permiso = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        preparar(R.layout.activity_menu)
        mapOf(
            R.id.btnMascotas to Modo.MASCOTAS, R.id.btnCitas to Modo.CITAS,
            R.id.btnRecordatorios to Modo.RECORDATORIOS, R.id.btnHistorial to Modo.HISTORIAL
        ).forEach { (id, modo) ->
            findViewById<View>(id).setOnClickListener { startActivity(Intent(this, ListaAct::class.java).putExtra("modo", modo.name)) }
        }
        findViewById<View>(R.id.btnSalir).setOnClickListener {
            Avisos.cancelarTodos(this, usuario)
            Sesion.cerrar(this)
            startActivity(Intent(this, LoginAct::class.java))
            finish()
        }
        if (savedInstanceState == null) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onResume() {
        super.onResume()
        if (usuario == 0L) return
        val proximos = datos.pendientes(usuario).take(3)
        findViewById<TextView>(R.id.lblProximas).text = when {
            proximos.isNotEmpty() -> proximos.joinToString("\n\n") { "${it.mascota}: ${it.titulo}\n${Fechas.texto(it.fecha)}" }
            datos.mascotas(usuario).isEmpty() -> "Agrega tu primera mascota para empezar."
            else -> "No hay nada pendiente."
        }
    }
}
