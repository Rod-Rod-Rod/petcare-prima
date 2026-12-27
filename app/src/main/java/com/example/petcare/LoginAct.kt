package com.example.petcare

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.textfield.TextInputLayout
import java.time.LocalDateTime
import kotlin.concurrent.thread

class LoginAct : Pantalla() {
    private val txtUser by lazy { findViewById<EditText>(R.id.txtUser) }
    private val txtPassword by lazy { findViewById<EditText>(R.id.txtPassword) }
    private val cajaUser by lazy { findViewById<TextInputLayout>(R.id.cajaUser) }
    private val cajaPassword by lazy { findViewById<TextInputLayout>(R.id.cajaPassword) }
    private val botones by lazy { listOf(R.id.btnLogin, R.id.btnNewUser, R.id.btnEjemplo).map { findViewById<Button>(it) } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (usuario != 0L) return abrirMenu(usuario)
        preparar(R.layout.activity_login)

        txtUser.doAfterTextChanged { cajaUser.error = null }
        txtPassword.doAfterTextChanged { cajaPassword.error = null }
        botones[0].setOnClickListener {
            enviar("Usuario o contraseña incorrectos", cajaPassword) { nombre, clave -> datos.entrar(nombre, clave) }
        }
        botones[1].setOnClickListener {
            cajaUser.error = errorDeUsuario(nombre())
            cajaPassword.error = errorDeClave(txtPassword.text.toString())
            if (cajaUser.error == null && cajaPassword.error == null) {
                enviar("Ese usuario ya existe", cajaUser) { nombre, clave -> datos.crearUsuario(nombre, clave) }
            }
        }
        botones[2].setOnClickListener { abrirMenu(datos.entrarEjemplo(LocalDateTime.now())) }
    }

    private fun nombre() = txtUser.text.toString().trim().lowercase()

    /** Revisar la contraseña es lento a propósito, así que se hace fuera del hilo de la pantalla. */
    private fun enviar(error: String, caja: TextInputLayout, accion: (String, String) -> Long?) {
        val nombre = nombre()
        val clave = txtPassword.text.toString()
        botones.forEach { it.isEnabled = false }
        thread {
            val id = accion(nombre, clave)
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                botones.forEach { it.isEnabled = true }
                if (id == null) caja.error = error else abrirMenu(id)
            }
        }
    }

    private fun abrirMenu(id: Long) {
        Sesion.abrir(this, id)
        Avisos.programarTodos(this, id)
        startActivity(Intent(this, MenuAct::class.java))
        finish()
    }
}
