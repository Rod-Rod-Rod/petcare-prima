package com.example.petcare

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar

object Sesion {
    private fun guardada(c: Context) = c.getSharedPreferences("sesion", Context.MODE_PRIVATE)
    fun usuario(c: Context): Long = guardada(c).getLong("usuario", 0)
    fun abrir(c: Context, usuario: Long) = guardada(c).edit().putLong("usuario", usuario).apply()
    fun cerrar(c: Context) = guardada(c).edit().clear().apply()
}

/** Base de todas las pantallas: barras del sistema, título con flecha y cuenta abierta. */
abstract class Pantalla : AppCompatActivity() {
    protected val datos by lazy { Datos.de(this) }
    protected val usuario by lazy { Sesion.usuario(this) }

    protected fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()

    protected fun preparar(diseno: Int, titulo: String? = null) {
        val claro = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(claro, claro)
        setContentView(diseno)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById<View>(R.id.raiz)) { v, insets ->
            val b = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            WindowInsetsCompat.CONSUMED
        }
        if (titulo != null) findViewById<MaterialToolbar>(R.id.barra).apply {
            title = titulo
            setNavigationOnClickListener { finish() }
        }
    }

    /** Sin cuenta abierta no se muestra nada: regresa al inicio de sesión. */
    protected fun conSesion(): Boolean {
        if (usuario != 0L) return true
        startActivity(Intent(this, LoginAct::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
        return false
    }
}
