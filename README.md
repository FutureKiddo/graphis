# Graphis

**Dibuja y toma apuntes a mano.** Cuadernos para cada asignatura y cuadernos personales, con pluma, lápiz, pincel, caligrafía, rotulador y subrayador, para el lápiz de la tablet o el dedo.

El nombre viene de *graphís*, el estilete con el que los griegos escribían y dibujaban en sus tablillas de cera.

Página: https://futurekiddo.github.io/graphis/

## Qué hace

- **Cuadernos:** de Asignaturas y Personales, cada uno con su color. Las notas sueltas van a «Sin cuaderno».
- **Seis herramientas** que se notan distintas, cada una con su color y su grosor, y la goma.
- **Solo lápiz:** con el lápiz se dibuja y con los dedos se mueve y se hace zoom. El botón del lateral del lápiz borra o mueve la hoja, como prefieras.
- **Mucho zoom** sin perder detalle: los trazos son vectores.
- **Varias a la vez:** mantén pulsada una nota para elegir varias y moverlas a otro cuaderno, compartirlas, marcarlas como favoritas o mandarlas a la papelera.
- **Compartir** en PDF (varias notas en un solo documento), PNG o JPG.
- Todo se queda en tu aparato: sin cuenta y sin internet.

## Descargar

- **APK:** en [la última versión](https://github.com/FutureKiddo/graphis/releases/latest).
- **Tienda de Elysium:** en Elysium para Android o en Ágora, en el PC, busca Graphis y pulsa Instalar.

Antes se llamaba Kora. Si tienes la app de antes, Graphis se trae tus notas al abrirla (la Tienda de Elysium lo hace todo sola).

## Desarrollo

App de Android en Kotlin con Jetpack Compose y [androidx.ink](https://developer.android.com/jetpack/androidx/releases/ink) para el trazo.

```bash
./gradlew testDebugUnitTest                # los tests
./gradlew assembleRelease                  # Graphis (com.nocheconfy.graphis)
./gradlew assembleRelease -Ppuente=true    # la versión puente del paquete de antes (com.nocheconfy.kora)
```

La APK release usa la clave propia de `key.properties` (ignorado por Git). Sin ese archivo se firma con la clave de depuración, así cualquiera puede compilarla.

## Licencia

Código abierto bajo la [GPL-3.0](LICENSE). La letra Inter Tight es de The Inter Project Authors, con la [SIL Open Font License 1.1](licencias/OFL-InterTight.txt).

Es parte de la familia Elysium: [Elysium](https://futurekiddo.github.io/elysium/), [Elysium para Android](https://futurekiddo.github.io/elysium-movil/), [Apolus](https://futurekiddo.github.io/apolus/), [Glaux](https://futurekiddo.github.io/glaux/), [Ethia](https://futurekiddo.github.io/ethia/), [Nemeus](https://futurekiddo.github.io/nemeus/), [Argeus](https://futurekiddo.github.io/argeus/) y [Graphis](https://futurekiddo.github.io/graphis/).
