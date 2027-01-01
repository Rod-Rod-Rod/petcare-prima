package com.example.petcare

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.net.Uri
import android.util.LruCache
import android.widget.ImageView
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

/** Las fotos se copian dentro de la app, así siguen ahí aunque se borren de la galería. */
object Fotos {
    /** Las fotos de las mascotas de ejemplo vienen con la app. */
    const val EJEMPLO = "ejemplo/"
    private const val LADO_MAXIMO = 1200

    private val memoria = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(clave: String, b: Bitmap) = b.byteCount / 1024
    }

    private fun carpeta(c: Context) = File(c.filesDir, "fotos").apply { mkdirs() }

    /** Guarda una copia reducida y sin datos de ubicación. Devuelve su nombre, o null si no es una imagen. */
    fun copiar(c: Context, origen: Uri): String? = runCatching {
        val b = leer(bytes(c.contentResolver.openInputStream(origen)!!.use { it.readBytes() }), LADO_MAXIMO)
        val nombre = "${UUID.randomUUID()}.jpg"
        File(carpeta(c), nombre).outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        nombre
    }.getOrNull()

    fun abrir(c: Context, nombre: String, lado: Int): Bitmap? {
        val clave = "$nombre@$lado"
        memoria.get(clave)?.let { return it }
        return runCatching {
            leer(
                if (nombre.startsWith(EJEMPLO)) ImageDecoder.createSource(c.assets, nombre.removePrefix(EJEMPLO))
                else bytes(File(carpeta(c), nombre).readBytes()), lado
            )
        }.getOrNull()?.also { memoria.put(clave, it) }
    }

    private fun bytes(b: ByteArray) = ImageDecoder.createSource(ByteBuffer.wrap(b))

    private fun leer(origen: ImageDecoder.Source, lado: Int): Bitmap = ImageDecoder.decodeBitmap(origen) { d, info, _ ->
        d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val mayor = maxOf(info.size.width, info.size.height)
        if (mayor > lado) d.setTargetSize(maxOf(1, info.size.width * lado / mayor), maxOf(1, info.size.height * lado / mayor))
    }

    /** Borra las fotos que ya no usa ninguna mascota. */
    fun limpiar(c: Context, usadas: Set<String>) = carpeta(c).listFiles().orEmpty().filter { it.name !in usadas }.forEach { it.delete() }
}

/** Pone la foto o, si no hay, el dibujo de la especie. */
fun ImageView.ponerFoto(nombre: String?, dibujo: Int, lado: Int = 400) {
    val b = nombre?.let { Fotos.abrir(context, it, lado) }
    if (b != null) {
        scaleType = ImageView.ScaleType.CENTER_CROP
        imageTintList = null
        setImageBitmap(b)
        return
    }
    // El dibujo ocupa cerca de la mitad del hueco
    val alto = layoutParams.height
    scaleType = ImageView.ScaleType.CENTER
    imageTintList = ColorStateList.valueOf(context.getColor(R.color.acento))
    setImageDrawable(context.getDrawable(dibujo)?.let { Dibujo(it, alto / 2) })
}

/** Un dibujo con el tamaño que se le pida. */
private class Dibujo(d: Drawable, private val lado: Int) : InsetDrawable(d, 0) {
    override fun getIntrinsicWidth() = lado
    override fun getIntrinsicHeight() = lado
}
