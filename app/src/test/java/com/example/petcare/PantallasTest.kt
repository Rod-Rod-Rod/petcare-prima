package com.example.petcare

import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.AutoCompleteTextView
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.children
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.android.material.textfield.TextInputLayout
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "es-w360dp-h740dp-xhdpi")
class PantallasTest {
    private val app = ApplicationProvider.getApplicationContext<Context>()

    @Before fun entrar() = Sesion.abrir(app, Datos.de(app).entrarEjemplo(LocalDateTime.now()))

    // Cada prueba tiene su propia base: se cierra la que quedó abierta
    @After fun cerrar() = Datos.cerrar()

    private fun <T : Activity> abrir(pantalla: Class<T>, vararg extras: Pair<String, Any>): T {
        val i = Intent(app, pantalla)
        extras.forEach { (k, v) -> if (v is Long) i.putExtra(k, v) else i.putExtra(k, v.toString()) }
        return Robolectric.buildActivity(pantalla, i).setup().get().also { ShadowLooper.idleMainLooper() }
    }

    /** Guarda una foto de la pantalla si se corre con -Dfotos=carpeta */
    private fun foto(a: Activity, nombre: String, cuadro: Boolean = false) {
        val carpeta = System.getProperty("fotos").orEmpty().ifEmpty { return }
        ShadowLooper.idleMainLooper(1, TimeUnit.SECONDS)
        val v: View = a.window.decorView
        // Sin esto, al dibujar sin pantalla real las esquinas recortadas salen negras
        fun conTransparencia(x: View) {
            ((x as? ImageView)?.drawable as? BitmapDrawable)?.bitmap?.setHasAlpha(true)
            (x as? ViewGroup)?.children?.forEach(::conTransparencia)
        }
        conTransparencia(v)
        val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        v.draw(c)
        if (cuadro) {
            ShadowLooper.idleMainLooper()
            val d = ShadowDialog.getLatestDialog().window!!.decorView
            c.drawColor(Color.argb(120, 0, 0, 0))
            c.translate((v.width - d.width) / 2f, (v.height - d.height) / 2f)
            d.draw(c)
        }
        File(carpeta, "$nombre.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun <T : View> Activity.ver(id: Int): T = findViewById(id)

    @Test fun marcarHechoDesdeElMenuPasaAlHistorial() {
        val menu = abrir(MenuAct::class.java)
        val antes = Datos.de(app).pendientes(Sesion.usuario(app))
        menu.ver<ViewGroup>(R.id.proximas).getChildAt(0).findViewById<View>(R.id.accion).performClick()
        val hechos = Datos.de(app).historial(Sesion.usuario(app))
        assertTrue(hechos.any { it.id == antes.first().id })
        assertEquals("Pastilla para las pulgas se repite cada mes", antes.size, Datos.de(app).pendientes(Sesion.usuario(app)).size)
    }

    @Test fun elFormularioRevisaYGuarda() {
        val a = abrir(EventoAct::class.java, "tipo" to Tipo.RECORDATORIO.name, "mascota" to 1L)
        assertEquals("Luna", a.ver<TextView>(R.id.txtMascota).text.toString())
        a.ver<View>(R.id.btnGuardar).performClick()
        assertFalse(a.isFinishing)
        assertNotNull(a.ver<TextInputLayout>(R.id.cajaTitulo).error)
        a.ver<TextView>(R.id.txtTitulo).text = "Paseo"
        a.ver<TextView>(R.id.txtFecha).text = "01/02/2050 08:00"
        a.ver<AutoCompleteTextView>(R.id.txtRepetir).setText("Cada día", false)
        a.ver<View>(R.id.btnGuardar).performClick()
        assertTrue(a.isFinishing)
        assertEquals(Repetir.DIA, Datos.de(app).pendientes(Sesion.usuario(app)).single { it.titulo == "Paseo" }.repetir)
    }

    @Test fun laFotoSeCopiaReducidaYSeLimpia() {
        val origen = File(app.cacheDir, "grande.png")
        origen.outputStream().use { Bitmap.createBitmap(2400, 1600, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val nombre = Fotos.copiar(app, Uri.fromFile(origen))!!
        val copia = Fotos.abrir(app, nombre, 5000)!!
        assertEquals(1200 to 800, copia.width to copia.height)

        val usuario = Sesion.usuario(app)
        val luna = Datos.de(app).mascotas(usuario).single { it.nombre == "Luna" }
        Datos.de(app).guardar(usuario, luna.copy(foto = nombre))
        Fotos.limpiar(app, Datos.de(app).fotos())
        assertTrue(File(app.filesDir, "fotos/$nombre").exists())
        Datos.de(app).borrarMascota(usuario, luna.id)
        Fotos.limpiar(app, Datos.de(app).fotos())
        assertFalse(File(app.filesDir, "fotos/$nombre").exists())

        origen.writeText("esto no es una imagen")
        assertNull(Fotos.copiar(app, Uri.fromFile(origen)))
    }

    @Test fun sinCuentaRegresaAlInicio() {
        Sesion.cerrar(app)
        assertTrue(abrir(ListaAct::class.java).isFinishing)
    }

    @Test @Config(sdk = [28]) fun funcionaEnAndroid9() {
        abrir(MenuAct::class.java)
        abrir(ListaAct::class.java, "modo" to "FICHA", "mascota" to 1L)
        Avisos.mostrar(app, Datos.de(app).pendientes(Sesion.usuario(app)).first())
        assertEquals(1, shadowOf(app.getSystemService(NotificationManager::class.java)).size())
    }

    @Test fun apagarLosAvisosQuitaLasAlarmas() {
        val alarmas = shadowOf(app.getSystemService(AlarmManager::class.java))
        val usuario = Sesion.usuario(app)
        Avisos.programarTodos(app, usuario)
        assertEquals(Datos.de(app).pendientes(usuario).size, alarmas.scheduledAlarms.size)
        val a = abrir(AjustesAct::class.java)
        fun tocar(texto: String) = a.ver<ViewGroup>(R.id.opciones).children.first { it.findViewById<TextView>(R.id.titulo).text == texto }.performClick()
        tocar("Recibir avisos")
        assertFalse(Ajustes.avisos(app))
        assertEquals(0, alarmas.scheduledAlarms.size)
        tocar("Recibir avisos")
        assertEquals(Datos.de(app).pendientes(usuario).size, alarmas.scheduledAlarms.size)
        tocar("Cerrar sesión")
        assertEquals(0L, Sesion.usuario(app))
    }

    @Test fun fotos() {
        if (System.getProperty("fotos").isNullOrEmpty()) return
        fun lista(modo: Modo, mascota: Long = 0) = abrir(ListaAct::class.java, "modo" to modo.name, "mascota" to mascota)
        fun Activity.tocar(texto: String) = ver<ViewGroup>(R.id.opciones).children.first { it.findViewById<TextView>(R.id.titulo).text == texto }.performClick()
        val d = Datos.de(app)
        val u = Sesion.usuario(app)
        foto(abrir(MenuAct::class.java), "04-inicio")
        foto(lista(Modo.MASCOTAS), "06-mascotas")
        foto(lista(Modo.FICHA, 1), "07-ficha")
        foto(abrir(MascotaAct::class.java), "09-mascota-nueva")
        foto(abrir(MascotaAct::class.java, "id" to 1L), "10-mascota-editar")
        foto(lista(Modo.CITAS), "12-citas")
        foto(lista(Modo.RECORDATORIOS), "13-recordatorios")
        foto(lista(Modo.HISTORIAL), "14-historial")
        foto(abrir(EventoAct::class.java, "tipo" to Tipo.CITA.name), "15-cita-nueva")
        foto(abrir(EventoAct::class.java, "id" to 1L), "16-cita-editar")
        foto(abrir(EventoAct::class.java, "id" to 4L), "17-recordatorio-editar")
        abrir(MascotaAct::class.java, "id" to 1L).let { it.ver<View>(R.id.btnBorrar).performClick(); foto(it, "11-mascota-borrar", cuadro = true) }
        abrir(EventoAct::class.java, "id" to 1L).let { it.ver<View>(R.id.txtFecha).performClick(); foto(it, "18-fecha", cuadro = true)
            (ShadowDialog.getLatestDialog() as android.app.DatePickerDialog).getButton(android.content.DialogInterface.BUTTON_POSITIVE).performClick()
            ShadowLooper.idleMainLooper()
            foto(it, "18-hora", cuadro = true) }
        abrir(EventoAct::class.java, "tipo" to Tipo.CITA.name).let { it.ver<View>(R.id.btnGuardar).performClick(); foto(it, "19-cita-errores") }
        d.guardar(u, d.mascota(u, 1)!!.copy(foto = null))
        foto(lista(Modo.FICHA, 1), "08-ficha-sin-foto")
        d.guardar(u, d.evento(u, 1)!!.copy(fecha = LocalDateTime.now().minusHours(3)))
        foto(lista(Modo.CITAS), "20-cita-atrasada")

        val ana = d.crearUsuario("ana@correo.com", "secreta123")!!
        Sesion.abrir(app, ana)
        foto(abrir(MenuAct::class.java), "05-inicio-vacio")
        foto(lista(Modo.CITAS), "21-lista-vacia")
        foto(lista(Modo.HISTORIAL), "21-historial-vacio")
        foto(lista(Modo.MASCOTAS), "21-mascotas-vacia")
        foto(abrir(AjustesAct::class.java), "22-configuracion")
        abrir(AjustesAct::class.java).let { it.tocar("Avisar de las citas"); foto(it, "23-anticipacion", cuadro = true) }
        abrir(AjustesAct::class.java).let { it.tocar("Cambiar contraseña"); foto(it, "24-contrasena", cuadro = true) }
        abrir(AjustesAct::class.java).let { it.tocar("Borrar cuenta"); foto(it, "25-borrar-cuenta", cuadro = true) }
        Sesion.cerrar(app)
        foto(abrir(LoginAct::class.java), "01-entrar")
        abrir(LoginAct::class.java).let { it.ver<TextView>(R.id.txtUser).text = "an"; it.ver<View>(R.id.btnNewUser).performClick(); foto(it, "02-entrar-errores") }
    }
}
