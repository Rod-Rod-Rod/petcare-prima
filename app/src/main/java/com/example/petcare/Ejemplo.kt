package com.example.petcare

import java.time.LocalDateTime

/** Mascotas inventadas, con fechas alrededor de hoy para que nada salga vencido desde el inicio. */
fun cargarEjemplo(datos: Datos, usuario: Long, ahora: LocalDateTime) {
    val hoy = ahora.toLocalDate()
    val luna = datos.guardar(usuario, Mascota(nombre = "Luna", especie = "Perro", raza = "Labrador", nacimiento = hoy.minusYears(4).minusMonths(2), peso = 27.5, notas = "Le asustan los cohetes.", foto = Fotos.EJEMPLO + "luna.jpg"))
    val michi = datos.guardar(usuario, Mascota(nombre = "Michi", especie = "Gato", raza = "Siamés", nacimiento = hoy.minusYears(2), peso = 4.2, notas = "Alérgico al pollo.", foto = Fotos.EJEMPLO + "michi.jpg"))
    val kiwi = datos.guardar(usuario, Mascota(nombre = "Kiwi", especie = "Ave", raza = "Periquito", nacimiento = hoy.minusMonths(8), peso = 0.04, foto = Fotos.EJEMPLO + "kiwi.jpg"))

    fun agregar(mascota: Long, tipo: Tipo, dias: Long, hora: Int, titulo: String, notas: String = "", repetir: Repetir = Repetir.NUNCA) =
        datos.guardar(usuario, Evento(mascotaId = mascota, tipo = tipo, titulo = titulo, fecha = hoy.plusDays(dias).atTime(hora, 0), notas = notas, hecho = dias < 0, repetir = repetir))

    agregar(luna, Tipo.CITA, 3, 10, "Vacuna contra la rabia", "Llevar el carné de vacunas.")
    agregar(michi, Tipo.CITA, 9, 15, "Limpieza dental")
    agregar(kiwi, Tipo.CITA, 20, 11, "Revisión general")
    agregar(luna, Tipo.RECORDATORIO, 1, 7, "Pastilla para las pulgas", repetir = Repetir.MES)
    agregar(michi, Tipo.RECORDATORIO, 2, 18, "Cambiar la arena", repetir = Repetir.SEMANA)
    agregar(kiwi, Tipo.RECORDATORIO, 4, 9, "Limpiar la jaula", repetir = Repetir.SEMANA)
    agregar(luna, Tipo.RECORDATORIO, 6, 16, "Baño")

    agregar(luna, Tipo.CITA, -30, 10, "Desparasitación")
    agregar(luna, Tipo.CITA, -180, 9, "Revisión anual", "Todo bien.")
    agregar(luna, Tipo.RECORDATORIO, -8, 16, "Baño")
    agregar(michi, Tipo.CITA, -45, 14, "Vacuna triple felina")
    agregar(michi, Tipo.CITA, -365, 11, "Esterilización")
    agregar(michi, Tipo.RECORDATORIO, -5, 18, "Cambiar la arena")
    agregar(kiwi, Tipo.RECORDATORIO, -3, 9, "Limpiar la jaula")
    agregar(kiwi, Tipo.CITA, -90, 12, "Corte de uñas")
}
