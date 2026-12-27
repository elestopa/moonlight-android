# Prueba de fluidez (prototipo)

App aparte (`com.limelight.lunimbo.fluidity`), no forma parte de Lunimbo. Sirve para saber si un
aparato dice cuándo enseñó de verdad cada fotograma, con `EGL_ANDROID_get_frame_timestamps`. Si es
así, Lunimbo podría medir qué ritmo le va mejor a cada aparato.

- Dibuja con OpenGL y entrega los fotogramas como Lunimbo: Menor latencia, «Un fotograma por
  refresco» (con las clases de la app) y Equilibrado (reproducido aquí, sin «VSync ajustado»).
- Usa los tiempos medidos del decodificador HEVC de cada aparato, sin las opciones propias de cada chip.
- **La red y el PC son simulados**: 0,7 ms de irregularidad y un 1 % de fotogramas tarde. El porcentaje
  de perdidos depende de esas cifras, que son una suposición. No mide el mando.
- «Perdido»: el sistema aún recuerda el fotograma, no lo enseñó y ya enseñó otro posterior.
  «Sin dato»: lo olvidó antes de contestar. «Eco»: devolvió la hora pedida, no la real.

En pantallas de 60 Hz prueba también 120 fps. «Salto»: la imagen avanzó más o menos de lo que pasó en
pantalla. Es lo que hay que mirar ahí, porque a 120 fps se pierde la mitad por fuerza.

Desde un PC: `adb shell am start -n com.limelight.lunimbo.fluidity/com.limelight.fluidity.MainActivity
--ez start true` y, al acabar, `adb logcat -d -s Fluidity`.

Compilar: `./gradlew -p tools/fluidity-test testDebugUnitTest assembleDebug`
