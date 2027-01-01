# PetCare Prima

App Android para organizar el cuidado de mascotas.

- **Materia:** Programación I, 2025

Esta es la versión mejorada de un proyecto de clase.

![Inicio, ficha de una mascota, recordatorios y configuración](capturas.png)

## Qué hace

- Guarda tus mascotas con foto, raza, edad, peso y notas.
- Cada mascota tiene su ficha con lo próximo y su historial.
- Avisa de citas con la anticipación que elijas, y de recordatorios que se pueden repetir cada día, semana, mes o año.
- En Configuración se cambia la contraseña, se apagan los avisos o se borra la cuenta.
- Funciona sin internet. La cuenta, los datos y las fotos se quedan en el teléfono.

El botón "Probar con datos de ejemplo" abre una cuenta con mascotas inventadas.

## Uso

Necesita Android 9 o más nuevo. Abre la carpeta en Android Studio y presiona Run.

Pruebas, sin teléfono ni emulador:

```
./gradlew testDebugUnitTest
```

Con `-Dfotos=carpeta` además guarda una imagen de cada pantalla en esa carpeta, que ya debe existir.

## Créditos

- Fotos de ejemplo, todas CC0: [Luna](https://www.flickr.com/photos/199796231@N04/53426032013), [Michi](https://www.rawpixel.com/image/5969535/siamese-cat) y [Kiwi](https://www.flickr.com/photos/197474085@N03/52653656559).
- Dibujos: [Material Design Icons](https://pictogrammers.com/library/mdi/), licencia Apache 2.0.
- Letra: [Arimo](https://fonts.google.com/specimen/Arimo), licencia SIL Open Font 1.1.
