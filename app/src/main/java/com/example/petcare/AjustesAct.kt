package com.example.petcare

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputLayout
import kotlin.concurrent.thread

/** Preferencias de este teléfono. */
object Ajustes {
    private fun guardados(c: Context) = c.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    fun avisos(c: Context) = guardados(c).getBoolean("avisos", true)
    fun avisos(c: Context, si: Boolean) = guardados(c).edit().putBoolean("avisos", si).apply()
    fun anticipacion(c: Context) = Anticipacion.entries.firstOrNull { it.name == guardados(c).getString("anticipacion", null) } ?: Anticipacion.HORA
    fun anticipacion(c: Context, a: Anticipacion) = guardados(c).edit().putString("anticipacion", a.name).apply()
}

class AjustesAct : Pantalla() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!conSesion()) return
        preparar(R.layout.activity_ajustes, "Configuración")
    }

    override fun onResume() {
        super.onResume()
        if (usuario != 0L) mostrar()
    }

    private class Opcion(val icono: Int, val titulo: String, val detalle: String = "", val encendido: Boolean? = null, val alerta: Boolean = false, val alTocar: (() -> Unit)? = null)

    private fun mostrar() {
        val ejemplo = datos.esEjemplo(usuario)
        findViewById<LinearLayout>(R.id.opciones).removeAllViews()
        grupo(
            "Cuenta", listOfNotNull(
                Opcion(R.drawable.ic_cuenta, if (ejemplo) "Cuenta de ejemplo" else datos.nombreDe(usuario), contar(datos.mascotas(usuario).size, "mascota", "mascotas")),
                if (ejemplo) null else Opcion(R.drawable.ic_candado, "Cambiar contraseña") { cambiarClave() },
                Opcion(R.drawable.ic_salir, "Cerrar sesión") { salir() }
            )
        )
        val avisos = Ajustes.avisos(this)
        grupo(
            "Avisos", listOfNotNull(
                Opcion(R.drawable.ic_recordatorio, "Recibir avisos", "De citas y recordatorios", encendido = avisos) { cambiarAvisos { Ajustes.avisos(this, !avisos) } },
                if (avisos) Opcion(R.drawable.ic_reloj, "Avisar de las citas", Ajustes.anticipacion(this).texto) { elegirAnticipacion() } else null,
                Opcion(R.drawable.ic_telefono, "Permisos del teléfono", "Sonido y notificaciones de PetCare") {
                    startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
                }
            )
        )
        grupo(
            "Datos", listOf(
                Opcion(R.drawable.ic_info, "Privacidad", "Tus datos y fotos se quedan en este teléfono. Si borras la app, se pierden."),
                Opcion(R.drawable.ic_borrar, "Borrar cuenta", "Con sus mascotas, fotos e historial", alerta = true) { borrarCuenta() }
            )
        )
        grupo("Acerca de", listOf(Opcion(R.drawable.ic_huella, "PetCare", "Versión ${packageManager.getPackageInfo(packageName, 0).versionName}")))
    }

    private fun grupo(nombre: String, opciones: List<Opcion>) {
        val caja = findViewById<LinearLayout>(R.id.opciones)
        caja.addView((layoutInflater.inflate(R.layout.seccion, caja, false) as TextView).apply { text = nombre })
        opciones.forEachIndexed { i, o ->
            val v = layoutInflater.inflate(R.layout.ajuste, caja, false)
            val color = getColor(if (o.alerta) R.color.alerta else R.color.acento)
            v.setBackgroundResource(fondoDeGrupo(i == 0, i == opciones.lastIndex))
            v.findViewById<ImageView>(R.id.icono).apply { setImageResource(o.icono); imageTintList = ColorStateList.valueOf(color) }
            v.findViewById<TextView>(R.id.titulo).apply { text = o.titulo; if (o.alerta) setTextColor(color) }
            v.findViewById<TextView>(R.id.detalle).apply { text = o.detalle; isVisible = o.detalle.isNotEmpty() }
            v.findViewById<MaterialSwitch>(R.id.interruptor).apply {
                isVisible = o.encendido != null
                isChecked = o.encendido == true
                contentDescription = o.titulo
            }
            if (o.alTocar != null) v.setOnClickListener { o.alTocar.invoke() }
            caja.addView(v)
        }
    }

    /** Cambia un ajuste y vuelve a programar todo con él. */
    private fun cambiarAvisos(cambio: () -> Unit) {
        Avisos.cancelarTodos(this, usuario)
        cambio()
        Avisos.programarTodos(this, usuario)
        mostrar()
    }

    private fun elegirAnticipacion() {
        val opciones = Anticipacion.entries
        MaterialAlertDialogBuilder(this).setTitle("Avisar de las citas")
            .setSingleChoiceItems(opciones.map { it.texto }.toTypedArray(), opciones.indexOf(Ajustes.anticipacion(this))) { d, i ->
                cambiarAvisos { Ajustes.anticipacion(this, opciones[i]) }
                d.dismiss()
            }.setNegativeButton("Cancelar", null).show()
    }

    private fun cambiarClave() {
        val v = layoutInflater.inflate(R.layout.clave, null)
        val d = MaterialAlertDialogBuilder(this).setTitle("Cambiar contraseña").setView(v)
            .setNegativeButton("Cancelar", null).setPositiveButton("Guardar", null).show()
        // Se pone aquí para que el cuadro no se cierre cuando hay un error
        val guardar = d.getButton(AlertDialog.BUTTON_POSITIVE)
        guardar.setOnClickListener {
            val actual = v.findViewById<EditText>(R.id.txtActual).text.toString()
            val nueva = v.findViewById<EditText>(R.id.txtNueva).text.toString()
            v.findViewById<TextInputLayout>(R.id.cajaActual).error = null
            v.findViewById<TextInputLayout>(R.id.cajaNueva).error = errorDeClave(nueva)
            if (errorDeClave(nueva) != null) return@setOnClickListener
            guardar.isEnabled = false
            thread {
                val bien = datos.cambiarClave(usuario, actual, nueva)
                runOnUiThread {
                    if (isDestroyed) return@runOnUiThread
                    guardar.isEnabled = true
                    if (!bien) v.findViewById<TextInputLayout>(R.id.cajaActual).error = "No es tu contraseña actual"
                    else {
                        d.dismiss()
                        Snackbar.make(findViewById(R.id.raiz), "Contraseña cambiada", Snackbar.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun salir() {
        Avisos.cancelarTodos(this, usuario)
        Sesion.cerrar(this)
        startActivity(Intent(this, LoginAct::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    private fun borrarCuenta() {
        MaterialAlertDialogBuilder(this).setTitle("¿Borrar tu cuenta?")
            .setMessage("Se borran tus mascotas, fotos, citas e historial de este teléfono. No se puede deshacer.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Borrar") { _, _ ->
                Avisos.cancelarTodos(this, usuario)
                datos.borrarUsuario(usuario)
                Fotos.limpiar(this, datos.fotos())
                salir()
            }.show()
    }
}
