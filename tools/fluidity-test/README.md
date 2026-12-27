# Prueba de fluidez (prototipo)

App aparte (`com.limelight.lunimbo.fluidity`), no forma parte de Lunimbo. Sirve para saber si un
aparato dice cuándo enseñó de verdad cada fotograma, con `EGL_ANDROID_get_frame_timestamps`. Si es
así, Lunimbo podría medir qué ritmo le va mejor a cada aparato.

- Dibuja con OpenGL y entrega los fotogramas como Lunimbo: Menor latencia, «Un fotograma por
  refresco» (con las clases de la app) y Equilibrado (reproducido aquí, sin «VSync ajustado»).
- **La llegada es simulada**: 1 ms de irregularidad y un 1 % de fotogramas tarde. El porcentaje de
  perdidos depende de esa cifra, que es una suposición. No mide decodificador, red, PC ni mando.
- «Perdido»: el sistema aún recuerda el fotograma, no lo enseñó y ya enseñó otro posterior.
  «Sin dato»: lo olvidó antes de contestar. «Eco»: devolvió la hora pedida, no la real.

Compilar: `./gradlew -p tools/fluidity-test testDebugUnitTest assembleDebug`
