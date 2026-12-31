<p align="center"><img src="docs/media/icono.png" width="112" alt="Graphis"></p>

<h1 align="center">Graphis</h1>

<p align="center">Dibuja y toma apuntes a mano en Android.<br>Cuadernos para cada asignatura, seis herramientas con su color y su grosor, y mucho zoom.</p>

<p align="center">
  <a href="https://futurekiddo.github.io/graphis/"><b>La web</b></a> ·
  <a href="https://github.com/FutureKiddo/graphis/releases/latest/download/Graphis-Android.apk"><b>Descargar para Android</b></a>
</p>

<p align="center">
  <img src="docs/media/01-biblioteca.webp" width="190" alt="La biblioteca: tus apuntes en tarjetas, con su hoja en pequeño, su cuaderno y cuándo los cambiaste">
  <img src="docs/media/02-nota.webp" width="190" alt="Una nota: «Leyes de Newton» en hoja de rayas, con el plano inclinado y las fórmulas subrayadas">
  <img src="docs/media/03-herramienta.webp" width="190" alt="El panel del Pincel, con su muestra en vivo y el deslizador del grosor">
  <img src="docs/media/06-cuadernos.webp" width="190" alt="Mover a un cuaderno: Asignaturas y Personales">
</p>

<p align="center"><sub>Los apuntes de las capturas son de ejemplo.</sub></p>

---

El nombre viene de *graphís*, el estilete con el que los griegos escribían y dibujaban en sus tablillas de cera.

## Descargar

| | Archivo | Para |
|---|---|---|
| Android | [`Graphis-Android.apk`](https://github.com/FutureKiddo/graphis/releases/latest/download/Graphis-Android.apk) | Móviles y tablets con Android 10 o más nuevo |

El enlace lleva siempre a la última versión. Las anteriores están en [Releases](https://github.com/FutureKiddo/graphis/releases).

- **Android** te pedirá permiso para instalar apps de fuera de Google Play: dale a «Permitir» una vez.
- Si ya usas **Elysium**, Graphis también está en su tienda (en Elysium para Android o en Ágora, en el PC) y se actualiza igual. Es opcional.

Antes se llamaba Kora. Si tienes la app de antes, Graphis se trae tus notas al abrirla (la Tienda de Elysium lo hace todo sola).

## Qué hace

- **Cuadernos:** de Asignaturas y Personales, cada uno con su color. Las notas sueltas van a «Sin cuaderno».
- **Seis herramientas** que se notan distintas: pluma, lápiz, pincel, caligrafía, rotulador y subrayador, cada una con su color y su grosor, y la goma.
- **Solo lápiz:** con el lápiz se dibuja y con los dedos se mueve y se hace zoom. El botón del lateral del lápiz borra o mueve la hoja, como prefieras.
- **Mucho zoom** sin perder detalle: los trazos son vectores.
- **Varias a la vez:** mantén pulsada una nota para elegir varias y moverlas a otro cuaderno, compartirlas, marcarlas como favoritas o mandarlas a la papelera.
- **Compartir** en PDF (varias notas en un solo documento), PNG o JPG.
- Todo se queda en tu aparato: sin cuenta y sin internet.

<p align="center">
  <img src="docs/media/04-varias.webp" width="190" alt="Tres notas elegidas a la vez, con «Mover a», «Compartir», favorita y papelera">
  <img src="docs/media/05-compartir.webp" width="190" alt="Compartir en PDF, PNG o JPG, y varias notas juntas en un solo PDF">
</p>

## Desarrollo

App de Android en Kotlin con Jetpack Compose y [androidx.ink](https://developer.android.com/jetpack/androidx/releases/ink) para el trazo.

```bash
./gradlew testDebugUnitTest                # los tests
./gradlew assembleRelease                  # Graphis (com.nocheconfy.graphis)
./gradlew assembleRelease -Ppuente=true    # la versión puente del paquete de antes (com.nocheconfy.kora)
```

La APK release usa la clave propia de `key.properties` (ignorado por Git). Sin ese archivo se firma con la clave de depuración, así cualquiera puede compilarla.

Los apuntes de las capturas salen de `herramientas/ejemplo.py` (letra Hershey, de dominio público).

## Licencia

Código abierto bajo la [GPL-3.0](LICENSE). La letra Inter Tight es de The Inter Project Authors, con la [SIL Open Font License 1.1](licencias/OFL-InterTight.txt).

Es parte de la familia Elysium: [Elysium](https://futurekiddo.github.io/elysium/), [Elysium para Android](https://futurekiddo.github.io/elysium-movil/), [Apolus](https://futurekiddo.github.io/apolus/), [Glaux](https://futurekiddo.github.io/glaux/), [Ethia](https://futurekiddo.github.io/ethia/), [Nemeus](https://futurekiddo.github.io/nemeus/), [Argeus](https://futurekiddo.github.io/argeus/) y [Graphis](https://futurekiddo.github.io/graphis/).
