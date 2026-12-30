# Lista de cambios

**Español** · [English](CHANGELOG.md) · [Volver al README](README.es.md)

Cada versión se publica en [Releases](https://github.com/elestopa/moonlight-android/releases) con el nombre `Lunimbo N` (la etiqueta sigue siendo `diana-N`, de cuando se llamaba Diana). En TV, el código **8141310** de Downloader siempre baja la última.

## Próxima versión

### Más fácil para quien empieza (sin probar en ningún aparato)
- **Si tu PC no sale en la lista,** ahora hay dos botones ahí mismo: *Mi PC no sale*, que mira qué puede ser, y *Preparar el PC, paso a paso*, una guía dentro de la app que también vale en la tele.
- **El PIN, grande y con el sitio donde se escribe.** Si falla, el aviso se queda en pantalla y tiene *Reintentar*. Antes duraba unos segundos.
- **Segundo aparato con Apollo:** Apollo solo da todos los permisos al primero que emparejas; los demás no pueden abrir juegos ni usar el mando hasta que lo cambies. Lunimbo lo detecta y te dice qué activar. Lo cuenta la [guía de permisos de Apollo](https://github.com/ClassicOldSong/Apollo/wiki/Permission-System).
- **Tras emparejar, explica la lista de juegos:** qué son *Desktop* y *Steam Big Picture* y cómo añadir los tuyos. Sale una vez.
- **¿Móvil sin mando?** Antes de la primera partida te ofrece poner botones en la pantalla. Lo pregunta una vez, y nunca a quien ya ha jugado.
- **Ajustes, solo con lo esencial:** en una instalación nueva se ven unas 15 opciones en vez de más de 140. Arriba, *Ver todos los ajustes* enseña el resto, y puedes volver cuando quieras. No cambia ningún ajuste. Si ya usabas Lunimbo, sigues viéndolo todo, con *Ver solo lo esencial* por si lo prefieres.
- **Textos más claros** al emparejar, al encender el PC, al añadirlo por su dirección y mientras conecta.
- **De quién es:** hacerla pensando en quien no sabe del tema es idea de elestopa; hecho para Lunimbo. Los botones en pantalla ya venían de Moonlight, y el emparejamiento y los permisos, de Moonlight, Artemis y Apollo.

### Preparar este aparato, más corta y más clara
- **La prueba completa es para Android 13 o superior.** Con uno anterior, como el del Fire TV 4K Max, mide el aparato y la red, pero no compara la partida. La app te lo dice antes de empezar.
- **Qué hace:** mide tu aparato, tu red y un rato de tu juego, y te dice cómo va mejor ahí. Tú eliges entre *Mejor latencia*, *Latencia y fluidez* y *Mejor fluidez*. No cambia nada sin preguntarte y puedes volver a los ajustes de antes.
- **Cómo se usa:** *Ajustes → Recomendar ajustes → Preparar este aparato*. Pulsa *Empezar*, elige un juego y juega. Al salir ves el resultado.
- **Más corta:** unos 2 minutos de juego en vez de 3. Acaba en cuanto está claro; 3 es el máximo.
- **¿Tienes que salir antes? No se pierde:** lo medido se guarda y se suma a tu próxima partida.
- **Te avisa antes de medir:** al empezar la partida te dice que está midiendo y que mientras puede ir algo peor. Es solo durante la prueba: después juegas como siempre.
- **Si algo va mal, te lo dice pronto:** avisa si ve microtirones con tus ajustes, y al salir te ofrece algo mejor. También te dice si no puede medir y qué hace falta.
- **Qué necesita la partida:** un juego abierto, sin pausa, a tantos fps como Hz tiene la pantalla.
- **En la tele:** en *Medir este aparato* se ve qué botón está marcado, con un borde blanco. Corrige la 588, donde la letra quedaba negra sobre negro. Con un Android anterior al 13 se puede repetir la prueba, y la partida sale como «este Android no puede» en vez de «pendiente».
- **Los parones de conectar ya no cuentan:** si la imagen se para en los 5 primeros segundos, con el escritorio quieto o mientras llega el juego, el aviso al salir ya no lo toma por un problema de tu red. El informe los sigue apuntando. El botón del informe ya no sale cortado.
- **Probado con la 588 en el Fire TV 4K Max de elestopa:** la medida del aparato y la red, seguidas, y casi 6 minutos de Avatar a 119-120 fps, unos 34 ms y sin cierres. Lo de estos dos puntos de arriba sale de ahí; corregido con pruebas automáticas, sin verlo aún en la tele.
- **Si el juego no coge el foco al conectar,** lo dice a los 30 segundos, antes al minuto, y explica qué hacer. Ese rato no cuenta para el resultado. Visto por elestopa en su Poco X6 Pro con la 581.
- **Primera prueba real, en el Poco X6 Pro de elestopa con la 581:** acabó en menos de 2 minutos y confirmó lo que ya usaba. Su cálculo, 39 ms sin *Un fotograma por refresco* y 42 con él, coincide con lo medido en esa pantalla el 27 de diciembre.
- **El resultado se entiende mejor:** si no hay nada que cambiar, lo dice y ya está. En vez de «microtirones el 100 % del rato», cuántos fotogramas de cada 100 van a destiempo.
- **Compartir el resultado es voluntario,** y ves antes qué se envía. La prueba es igual de completa si dices que no.
- **En qué nos basamos:** una partida de unos 5 minutos grabada en la TCL Realtek de elestopa, a 1440p60. Con 2 minutos seguidos acertaba 7 de cada 10 veces. Parando en cuanto está claro, acertó en los 30 comienzos probados, en unos 2 minutos cada uno (2:40 el que más); sumando partidas de 40 segundos, también, en minuto y medio. Es un cálculo con una sola tele: un indicio, no una garantía.
- **Probada en una sola partida real:** falta verla en más aparatos. Si la usas, cuéntanos cómo te fue.
- **De quién es:** la prueba, hacerla más corta, sumar varias y avisar antes son ideas de elestopa; hecho para Lunimbo.

## Lunimbo 576 (Pruebas, 30 de diciembre de 2026)

Reúne lo que ha ido saliendo en Pruebas desde la 537. Todavía no está en la Estable.

### Preparar este aparato
- **Una sola prueba, seguida, con un botón:** mide el aparato y la red, abre tu lista de juegos y, en una partida de unos 3 minutos, compara las formas de mostrar los fotogramas. Solo se para si hay algo que decidir. Te avisa cuando tiene bastante y al salir sale el resultado, con *Aplicar*. Hace falta un juego abierto: mejor jugando, y si no, en una escena sin pausa. Con el escritorio no llegan bastantes fotogramas, y te lo dice. Si no puedes en ese momento, acaba en tu próxima partida.
- **Tú solo eliges entre *Mejor latencia*, *Latencia y fluidez* y *Mejor fluidez*,** cada una con su explicación, los ms y los microtirones de cada una en tu aparato. Viene marcada la de menos retardo que se vea fluida casi todo el rato. Si dos coinciden, sale solo la que cambia algo. Los nombres de los ajustes están en *Ver detalles*.
- **La regla es la misma para todos y el resultado, de cada aparato:** sale de medir, no de una lista de modelos. Lo que cambies a mano se respeta.
- **Compara con una sola partida:** juegas con tus ajustes y Lunimbo calcula, con esos mismos fotogramas, qué habrían dado las demás. Nunca cambia nada sin tu permiso.
- **Medir tiene un coste, y por eso para cuando tiene bastante:** en la Honor Pad X9a a 120 fps en *Equilibrado*, una versión previa que medía en todas las partidas tiraba un 6,1 % de los fotogramas, frente al 5,1 % sin medir (3 tandas de 4 minutos cada una). Ahora mide unos 3 minutos durante la preparación, y como mucho en 3 partidas si no lo consigue.
- **En las demás partidas solo compara si tus ajustes ya siguen los refrescos de la pantalla** (*Un fotograma por refresco*, o *Equilibrado* cuando sincroniza): ahí no pide nada más a Android. Si otra opción te va mejor, te lo dice.
- **Dónde está:** en *Ajustes → Recomendar ajustes* y en *Primeros pasos → Más ayuda*.
- **Se puede volver a los ajustes de antes,** no propone cambiar por diferencias pequeñas y no decide con una partida con cortes, pérdidas o el decodificador colgado: pide otra.
- **Al final pregunta si quieres compartir el resultado,** y puedes ver antes qué se envía: modelo, versiones, lo medido en el aparato, la red y la partida, lo propuesto y si lo aplicaste. Sin IP, nombre del PC ni juegos. La prueba es igual de completa si dices que no. Si ya envías estadísticas, te avisa una vez de que ahora incluyen esto y puedes negarte.
- **Límites:** la comparación necesita Android 13 o superior y tantos fps como Hz tiene la pantalla (60 en una de 60, 120 en una de 120). En los demás casos hace las otras dos pruebas y siguen los avisos de siempre. No detecta decodificadores que se cuelgan.
- **De dónde sale:** de unos 8 minutos de partidas grabadas en la TCL Realtek de elestopa a 1440p60. Calculado, no medido en pantalla: *Menor latencia* da 40 ms con microtirones el 38 % del rato; *Intermedio*, 42 ms y 25 %; *Menor latencia* con *Un fotograma por refresco*, 45 ms y ninguno; *Automático*, 50, y *Siempre*, 56, también sin ellos.
- **Sin probar en ningún aparato,** y los límites que usa salen de esa única tele.
- **De quién es:** la idea es de elestopa; hecho para Lunimbo.

### Consejo sobre la generación de fotogramas
- **Si el juego no llega a 90 o 120 fps y en tu aparato esos fps tienen menos retardo que 60,** el aviso al salir te dice que la generación de fotogramas en 2x puede ayudar, con las dos cifras y su pega: la mitad de los fotogramas no son reales y añade retardo dentro del juego, que Lunimbo no mide.
- **Solo sale con al menos 3 partidas tuyas a cada velocidad,** con la misma resolución. Lunimbo no sabe si el juego ya la usa.
- **De dónde sale:** del Fire TV 4K Max de elestopa, con unos 34 ms a 120 fps y 60 a 60. Comprobado con pruebas automáticas; sin ver en ningún aparato.
- **De quién es:** la idea es de elestopa; hecho para Lunimbo.

### Imagen parada en cajas con chip Amlogic
- **Si el decodificador de una caja Amlogic se cuelga dos veces en un minuto, Lunimbo lo reinicia sin las opciones de baja latencia.** Hasta ahora lo reiniciaba igual y se volvía a colgar. Sigue así hasta que cierres la app; puede tener algo más de retardo.
- **También nota ahora al decodificador que recibe el vídeo y no devuelve casi nada.** Antes solo lo veía cuando dejaba de aceptar vídeo.
- **Si aun así se cuelga, al salir te ofrece probar con H.264.** No cambia nada sin tu permiso. Este aviso puede salir en cualquier aparato cuyo decodificador se cuelgue varias veces; antes, esos cortes se achacaban a la red.
- **A quién no le cambia nada:** a los aparatos que van bien. Lo de reiniciar sin baja latencia es solo para Amlogic, y nunca en Fire TV, donde esas opciones evitan cuelgues.
- **De dónde sale:** del informe de una persona con una caja Technicolor con Android TV 9. Le llegaban 55 fps y se veían 4, con 4 cuelgues en 48 segundos.
- **La causa no está demostrada, y no sabemos si esto lo arregla:** no tenemos ninguna caja así. Comprobadas con pruebas automáticas las reglas que deciden, no el decodificador. Si tienes una, envía un informe: ahora dice cuántas veces se colgó y si siguió sin baja latencia.
- **De quién es:** hecho para Lunimbo. Que esas opciones cuelgan algunos Amlogic ya lo sabía Moonlight, por una tele Xiaomi.

### Estadísticas en pantalla más grandes
- **Nuevo ajuste *Tamaño de las estadísticas*: Normal, Grande o Muy grande,** para leerlas desde el sofá. Está con los demás ajustes de estadísticas y vale para la línea y para la lista completa.
- **Si con letra grande no caben, se quedan tan grandes como quepan.** De serie siguen como estaban.
- **Comprobado con pruebas automáticas;** sin ver en ningún aparato.
- **De quién es:** la idea de mejorar la accesibilidad es de elestopa; hecho para Lunimbo.

### Intensidad de la vibración del mando
- **Nuevo ajuste del 10 al 100 %,** para quien le moleste o le canse las manos. De serie, 100 %: lo que pide el juego. Hasta ahora solo se podía encender o apagar.
- **También vale para los gatillos que vibran.** Muy baja, algunos mandos pueden no vibrar.
- **Comprobado con pruebas automáticas el cálculo;** sin probar con ningún mando.
- **De quién es:** hecho para Lunimbo.

### «No me conecta»: ayuda paso a paso
- **Pregunta al PC y te dice qué ha encontrado:** si este aparato no tiene red, si está en otra red, si el PC no contesta o si parece encendido pero sin Apollo. Debajo, qué probar y en qué orden.
- **Dónde está:** en el botón *Ayuda* de los errores de conexión, en el menú de un PC apagado y en *Primeros pasos → Más ayuda*. La página web de Moonlight sigue a un botón de distancia.
- **Límite:** solo mira si el PC contesta. No comprueba los puertos del vídeo y del sonido.
- **Comprobado con pruebas automáticas cómo decide;** sin probar en ningún aparato.
- **De quién es:** hecho para Lunimbo.

### Imagen congelada en teles TCL MediaTek al salir el volumen
- **En algunas TCL con chip MediaTek y Android 14 (C6K, C7K, QM6K…), la imagen se quedaba parada al salir el volumen o un menú.** Una capa invisible de 1 píxel lo evita, sin ajuste nuevo.
- **Cuesta alrededor de un fotograma de retardo en esas teles,** según midió Pavel Bragin. Solo se usa con el firmware que tiene el fallo: anterior a V655 (T653T01) o V339 (T653T02). Las demás teles siguen igual, también las TCL Realtek.
- **Sin probar en ningún aparato:** no tenemos ninguna de esas teles.
- **De quién es:** la causa la encontró werwolfby ([Moonlight #1602](https://github.com/moonlight-stream/moonlight-android/issues/1602)); el arreglo es de Alexander Puzynia ([Moonlight, PR 1638](https://github.com/moonlight-stream/moonlight-android/pull/1638)); las versiones de firmware y la medida, de Pavel Bragin ([Moonlight TCL](https://github.com/pabragin/moonlight-tcl)).

### Cierres con algunos teclados y otros dos fallos
- **La app podía cerrarse al empezar con algunos teclados, vistos en aparatos HONOR y Lenovo con Android 13 o superior.** Mandan códigos que no están en la tabla; ahora esas teclas se tratan como desconocidas.
- **Al añadir un PC por su IP, el aviso de que está en otra red podía equivocarse.**
- **La app ya no se cierra al abrirla en teles sin el servicio `uimode` de Android.**
- **Los teclados y las redes, comprobados con pruebas automáticas; lo de `uimode`, no.** Nada probado en aparatos.
- **De quién es:** los teclados, causa y arreglo propuestos en [Moonlight #1635](https://github.com/moonlight-stream/moonlight-android/issues/1635); el aviso de red, arreglo de Cameron Gutman ([fe32803c](https://github.com/moonlight-stream/moonlight-android/commit/fe32803c)); `uimode`, avisado en [Moonlight #1625](https://github.com/moonlight-stream/moonlight-android/issues/1625).

### 120 fps en teles y monitores de 120 Hz
- **Si el aparato está conectado a una tele o un monitor de 120 Hz y juegas a 60 fps, Lunimbo te ofrece una vez medir si aguanta 120.** Vale para TV Box, sticks, Shield y teles con Android. Mira los modos que esa salida declara, no el modelo: hay aparatos que dan 120 Hz a 1080p y solo 60 a 4K.
- **Si juegas a 4K a 60 y ahí la salida no pasa de 60 Hz, no te lo ofrece:** no te pide cambiar nitidez por fluidez.
- **Qué ganas:** más fluidez y menos retardo, si el PC mueve el juego a 120 fps. No cambia nada sin tu permiso.
- ***Medir este aparato* pone la salida a 120 Hz mientras mide,** aunque para eso baje a 1080p, y luego la deja como estaba. La pantalla puede quedarse en negro unos segundos. Antes la dejaba en la resolución que tuviera y podía decir que no llegaba a 120.
- **Al jugar a más de 60 fps en una tele o un monitor, se pide el modo de 120 Hz directamente.** En Android 12 o superior, algunos aparatos podían quedarse a 60 si no tenías puesto *Ajustar la frecuencia al contenido* en *Siempre*.
- ***Recomendar ajustes* también enseña la opción de 120 fps en esos aparatos,** no solo en Fire TV.
- **En teles Realtek no se ofrece:** en una TCL G10, 1080p a 120 subió el retardo a 246 ms.
- **Sin probar en ningún aparato con salida a 120 Hz:** no tenemos ninguno. Si tienes uno, envía un informe.
- **De quién es:** la idea de incluir los monitores es de elestopa; hecho para Lunimbo.

### 4K a 60 fps en teles y TV Box que puedan
- **Si juegas en casa a menos de 4K, la partida va bien y tu pantalla es 4K, Lunimbo te ofrece una vez medir si el aparato aguanta 4K a 60.** Si aguanta, sale un botón para usarlo. No cambia nada sin tu permiso.
- **Qué ganas y qué pierdes:** más nitidez, a cambio de más trabajo para el PC y más datos por la red. La medida solo mira el aparato: no sabe si tu PC llega a 60 fps a 4K.
- **En Fire TV no se ofrece:** en uno, 4K a 60 dio unos 71 ms; en otro, 1080p a 120 dio 34.
- **Comprobado con pruebas automáticas cómo decide;** sin probar en ningún aparato.
- **De quién es:** la idea de dar prioridad a 4K a 60 es de elestopa; hecho para Lunimbo.

### Ofrece medir cuando los datos dicen que puede ayudar
- **Si el decodificador va lento en 3 partidas con los mismos ajustes, ofrece una vez *Medir este aparato*,** por si otro códec va más rápido. Sale si tarda al menos 1,25 veces lo que dura un fotograma (unos 21 ms a 60 fps).
- **La oferta de medir 1080p a 120 fps en pantallas de 60 Hz ya no es solo para Fire TV.** Sale en otras teles y TV Box con 45 ms de retardo o más, nunca en Realtek. El botón para usarlo solo aparece si se mide menos retardo.
- **De dónde sale:** de las estadísticas anónimas. Una TV Box Amlogic tardaba 24 ms en decodificar y 97 ms hasta la pantalla (3 partidas) sin recibir ningún aviso. El umbral está elegido con pocos datos.
- **Comprobado con pruebas automáticas cómo decide;** sin ver en ningún aparato.
- **De quién es:** hecho para Lunimbo.

### Medir mi red, para saber si los tirones son de la wifi
- **Pregunta 30 segundos al router y al PC a la vez.** Si los retrasos coinciden, están entre este aparato y el router; si solo aparecen con el PC, después. Si el router no contesta bien, dice que no se sabe. Un solo corte de 2 segundos o más también cuenta.
- **Dónde está:** en el menú del PC (mantén pulsado) y dentro de «¿Es mi wifi?».
- **Envía muy pocos datos:** puede salir bien y fallar jugando.
- **Comprobado con pruebas automáticas cómo decide;** sin probar en ningún aparato ni red.
- **De quién es:** hecho para Lunimbo.

### Encender y entrar
- **Al elegir un PC apagado, *Encender y entrar* lo enciende, espera hasta dos minutos y medio y entra solo.** Si había un juego abierto, vuelve a él. Necesita que el PC ya esté emparejado.
- **Depende de tu PC (Wake-on-LAN) y, desde fuera de casa, también de tu router.**
- **Sin probar en ningún aparato.**
- **De quién es:** hecho para Lunimbo, a partir de peticiones de usuarios de Moonlight y Apollo.

### Cerrar el juego y suspender el PC
- **Nuevo en el menú de la partida, y pregunta antes.** Lunimbo no puede suspenderlo por su cuenta: usa un comando que añades tú en Apollo y que se llame *Suspender*, *Sleep* o parecido. Si no lo tienes, explica cómo añadirlo ([guía](https://github.com/elestopa/moonlight-android/blob/moonlight-noir/docs/SUSPENDER-PC.md)). Con Sunshine no funciona.
- **Sin probar en ningún PC.**
- **De quién es:** hecho para Lunimbo, a partir de peticiones de usuarios de Moonlight y Apollo.

### Volver a como iba bien
- **Si una partida va mal después de cambiar ajustes de vídeo, enseña qué cambió y ofrece recuperar los de la última que fue bien.** Siempre pregunta. No sale si el problema es del PC o si juegas con otro tipo de red.
- **Se guardan solo en tu aparato,** y no van en las estadísticas.
- **También si la partida no falló pero fue peor:** con al menos 20 puntos más de microtirones, o un 5 % más de fotogramas que no se llegan a ver, te lo dice con los dos números. Solo si llegó todo bien, para no culpar a los ajustes de algo de la red o del PC. Que tenga más retardo no cuenta como ir peor.
- **Comprobado con pruebas automáticas;** sin ver en ningún aparato. Esos dos límites son una estimación, sin comprobar con partidas reales.
- **De quién es:** hecho para Lunimbo; avisar de que antes iba mejor es idea de elestopa.

### El aviso al salir ayuda más con la wifi
- **Si la imagen se paró a ratos, lo dice aunque hubiera otro problema.** Antes, si la red llegaba a golpes, solo ofrecía *Equilibrado*, que no quita los parones. Y si el PC enviaba pocos fps, no los mencionaba.
- **Botón nuevo, «¿Es mi wifi?»:** cómo comprobarlo (por cable o junto al router) y qué cambiar, de lo más fácil a los ajustes del router. Sale si juegas en casa y sin cable. En otros avisos está en *Más…*.
- **El consejo sobre los parones ya no espera una semana.** Iba unido a la petición del informe. Ahora puede salir como mucho una vez al día, y no se repite hasta pasadas 10 partidas. El informe se pide como mucho una vez por semana.
- **De dónde sale:** de las partidas de otras personas con un moto e15 y una Samsung SM-X610, con muchos parones. Que sea su wifi es probable, no está demostrado.
- **Comprobado con pruebas automáticas;** sin ver en ningún aparato. Lo del router solo está probado en un TP-Link AX3000.
- **De quién es:** la idea es de elestopa; hecho para Lunimbo.

### Más pistas en el informe y la wifi rápida por separado
- **El informe dice si estaba el ahorro de batería y cuánto se calentó el aparato** en la última partida (el calor, en Android 10 o superior). Las dos cosas hacen que un móvil vaya más lento o baje los Hz. No va en las estadísticas anónimas.
- **La wifi se pide por separado de dos formas,** máximo rendimiento y baja latencia. Antes, si el móvil negaba la primera, como hacen algunos Galaxy S10, la segunda ni se pedía.
- **Comprobado con pruebas automáticas la línea del informe;** lo de la wifi, sin probar en ningún aparato.
- **De quién es:** hecho para Lunimbo.

### En móviles, sonido *Automático* estéreo por USB y Bluetooth
- **En móviles y tabletas, *Automático* solo usa 5.1 si el sonido sale por HDMI.** Por USB o Bluetooth casi siempre hay auriculares, y algunos adaptadores dicen admitir más canales. Con 5.1 Android puede negar la salida rápida, y entonces el sonido llega más tarde.
- **En teles y TV Box no cambia nada:** barras y receptores, también por USB o salida óptica, siguen con 5.1 si lo admiten.
- **Si tienes un equipo 5.1 por USB en el móvil,** elige 5.1 en *Ajustes → Sonido envolvente*. Lo que hayas elegido a mano no cambia.
- **Es preventivo:** no hemos visto ningún móvil al que le pasara. Comprobado con pruebas automáticas, sin probar en aparatos.
- **De quién es:** hecho para Lunimbo.

### El informe cuenta cómo sonó la partida
- **Dice por dónde salió el sonido, cuántos canales, si Android dio la salida rápida, el búfer, cuántas veces se quedó sin sonido y cuántos paquetes se tiraron.** Es la primera vez que se podrá saber en móviles: hasta ahora no había ningún dato.
- **Solo sale en el informe,** que lees antes y envías tú si quieres. No va en las estadísticas anónimas.
- **Comprobado con pruebas automáticas;** sin ver en ningún aparato. El sonido en sí no cambia.
- **De quién es:** hecho para Lunimbo.

### *Equilibrado* ya no pierde fotogramas en pantallas de 90, 120, 144 o 165 Hz
- **Si los Hz de la pantalla no son múltiplo de los fps, *Equilibrado* enseñaba bastantes menos.** Con 60 fps en una pantalla a 90 Hz salían 45; con 90 fps a 120 Hz, 60. Los demás se tiraban. La regla venía de Moonlight, y ahí redondeaba la espera entre fotogramas a demasiados refrescos.
- **Ahora caben todos.** Se reparten entre uno y dos refrescos, así que el paso no es tan parejo como con 60 fps a 120 Hz, pero no se pierde ninguno. También baja la espera en la cola: de unos 40 ms a unos 16 con 60 fps a 90 Hz.
- **A quién no le cambia nada:** 60 o 120 fps a 120 Hz, 90 a 90 y 60 a 60 iban bien y siguen con la misma regla. Tampoco cambia *Menor latencia*.
- **Calculado con pruebas automáticas, no visto en ningún aparato.** Salió de repasar el código, no de una queja.
- **De quién es:** hecho para Lunimbo.

## Lunimbo 537 (28 de diciembre de 2026)

### Menos retardo con los altavoces de la tele
- **Con los altavoces de la propia tele, el sonido *Automático* es ahora estéreo.** Algunas teles dicen que admiten muchos canales aunque suenen por sus altavoces, y Lunimbo les mandaba 5.1. Era un fallo nuestro.
- **Medido en la TCL de elestopa** (Realtek, Avatar a 1440p60, 5 minutos en estéreo frente a la partida en 5.1): el sonido en cola bajó de 99 a 59 ms. Con 5.1, Android no dejaba usar su salida de sonido rápida.
- **Lo que se nota:** elestopa notó mucho menos retardo al jugar. La imagen casi no cambió (de 42,5 a 40,9 ms desde que llega), así que creemos que lo que se nota es oír antes cada acción. El retardo del mando no está medido.
- **El cambio automático funcionó en esa TCL** con la versión de pruebas 517: eligió estéreo solo. Sin probar: barras de sonido, receptores y otras teles.
- **Si tienes una barra o un receptor que admite 5.1,** *Automático* lo sigue usando. Si tu tele los presenta a Android como si fueran sus altavoces, pasarás a estéreo: elige 5.1 en *Ajustes → Sonido envolvente*. Lo que hayas elegido a mano no cambia.
- **El informe dice ahora qué sonido usa *Automático*.** Antes ponía estéreo aunque fuera 5.1.
- **De quién es:** hecho para Lunimbo, a partir de la prueba de elestopa.

### Menos retardo en teles Realtek con *Equilibrado*
- ***Automático* espera menos en esas teles.** Cuando un fotograma llega tarde, los siguientes esperan un refresco más (unos 17 ms a 60 Hz) para que el próximo retraso no se vea. Antes esa espera se quedaba casi toda la partida, como en *Siempre*. Ahora la suelta al cabo de dos segundos, si ya no hace falta.
- **Qué ganas y qué pierdes:** el mando y el ratón responden antes, a cambio de algún microtirón. Si prefieres lo más fluido, elige *Siempre* en *Ajustes → Configuración avanzada*; si prefieres el mínimo retardo, *Intermedio*.
- **A quién afecta:** solo a aparatos con decodificador Realtek, Android 13 o superior y ritmo *Equilibrado*.
- **De dónde sale:** elestopa notaba retardo en su TCL con dos juegos, y con *Intermedio* mejoraba. En *Automático* esperaba ese refresco de más el 92 % de los fotogramas de una partida; en *Intermedio*, el 23 %.
- **Calculado, no medido en pantalla:** repitiendo en el ordenador los tiempos reales de 2 minutos de Avatar en esa tele, el retardo desde que llega el fotograma sería de 57 ms con *Siempre*, 51 con *Automático* y 44 con *Intermedio*. Los fotogramas repetidos o saltados serían unos 8, 19 y 113 por minuto.
- **Probado solo en su TCL G10,** a 1440p60 y por cable. Con la versión de pruebas 517 y todo en *Automático*, una partida de 1:34: más fluida y con menos microtirones que con *Intermedio*, y con algo más de retardo (unos 4-8 ms, calculado). Esperó un refresco más el 48 % de los fotogramas y se saltaron 17 por minuto. Con la 530, 6 minutos en el menú del mismo juego: 44 % y 14 por minuto, sin fotogramas perdidos; ahí nadie miró cómo se veía.
- **Lo que no arregla:** los microtirones que quedan salen de fotogramas que la tele tarda más en decodificar. Quitarlos del todo pide más retardo. Tampoco quita el retardo que venga del PC, del juego o de la propia tele.
- **Las opciones de *Sincronizar fotogramas con la pantalla* dicen ahora qué ganas y qué pierdes con cada una,** y en qué aparatos actúan.
- **Sin probar:** partidas largas, HDR, otras teles Realtek, y esta versión en Fire TV. En un Poco X6 Pro, una partida de 4 minutos con la 517 fue bien.
- **De quién es:** hecho para Lunimbo; no trae código de otro proyecto.

### El informe cuenta los fotogramas que esperan y los que se saltan
- **Si juegas en *Equilibrado* y Lunimbo sincroniza los fotogramas con la pantalla,** el informe dice qué parte esperó un refresco más y cuántos se saltaron. Con eso se puede saber, en otras teles, si la espera es la que da el retardo.
- **Sale en el informe,** que lees antes y envías tú si quieres, y, si tienes marcada su casilla, en las estadísticas anónimas (más abajo).
- **Es la cuenta de Lunimbo,** con los refrescos que anuncia Android, no lo que la tele enseñó de verdad. Visto en el informe de la TCL de elestopa.

### Más fluidez en *Menor latencia* (experimental)
- **«Un fotograma por refresco» ya está a la vista para todos, apagada de serie.** Cuando dos fotogramas llegan para el mismo refresco de la pantalla, Android enseña uno y tira el otro. Con la opción, el segundo espera al refresco siguiente. Está en *Ajustes → Configuración avanzada* y sale si usas *Menor latencia* y tienes Android 13 o superior.
- **Qué ganas y qué pierdes:** más fluidez, a cambio de unos 3-4 ms más de retardo. Si lo que buscas es el mínimo retardo, déjala apagada.
- **También se propone en *Recomendar ajustes*,** en los aparatos donde puede actuar. No se enciende sola: decides tú.
- **Lunimbo cuenta si te haría falta.** Con la opción apagada, mira a ratos cuántos fotogramas de tu partida coinciden en el mismo refresco; el dato sale en el informe. Si pasan del 3 %, te propone encenderla al salir y en el resumen de la última partida. Es un cálculo de Lunimbo: no se ha comparado en una misma partida con los que Android tira de verdad.
- **Las propuestas que salen al terminar una partida ya no se cierran con un toque fuera del mensaje.** A elestopa se le cerró una a los 2 segundos, sin tiempo de leerla.
- **Medido solo en un Poco X6 Pro,** por Wi‑Fi y a 120 fps en su pantalla de 120 Hz. En el escritorio, los fotogramas que tira Android bajaron de un 7 % a un 0,1-0,2 % (partidas de 44 segundos), y en un juego, del 7,7 % al 0,3 % (una partida de 40 segundos con la opción y otra sin ella). El retardo subió de unos 30,5 ms a 33,6-35,4 ms, sin contar la red ni la decodificación.
- **Sin probar:** partidas largas, cualquier otro aparato y encenderla desde *Recomendar ajustes* (vista en la lista de un Poco X6 Pro, sin pulsarla). Si te da tirones o retardo, apágala y envía un informe.
- **Cuándo no hace nada:** con otros ritmos, o si juegas a más fps que Hz tiene la pantalla, como 120 fps en una tele de 60 Hz.
- **Si la encendiste en una versión de Pruebas antigua,** la verás apagada: no vuelve sola al actualizar.
- **De quién es:** está hecha para Lunimbo; no trae código de otro proyecto. elestopa la probó y decidió ofrecerla a todos.

### Cinco datos nuevos en las estadísticas anónimas
- **Solo se envían si tienes marcada su casilla,** que viene desmarcada. Si ya la tenías marcada, se añaden a lo que mandabas; se quita en *Ajustes → Tus partidas*. Siguen sin llevar ningún identificador.
- **De «Un fotograma por refresco»:** cuántos fotogramas coinciden en un mismo refresco sin la opción, cuánto retardo añade con ella y, si la pruebas, si la dejas o la quitas. Sirven para decidir, por modelo, si algún día se enciende de serie. Las partidas con la opción, que antes no se enviaban, van aparte de las demás.
- **De *Equilibrado*, cuando Lunimbo sincroniza los fotogramas con la pantalla:** qué parte espera un refresco más y cuántos se saltan. Sirven para saber si otras teles tienen el retardo que notó elestopa en su TCL.
- **Son cuentas de Lunimbo,** no lo que la pantalla enseñó de verdad. Los de *Equilibrado* llegaron bien en una partida en la TCL de elestopa con la versión de pruebas 530; los de «Un fotograma por refresco» solo están comprobados con pruebas automáticas.
- **De quién es:** hecho para Lunimbo. Idea de Claude, aprobada por elestopa.

### Aviso falso en algunas teles
- **Lunimbo ya no dice «Este aparato no lo mostró todo» sin saberlo.** En la TCL de elestopa (Realtek), Android solo cuenta qué fotogramas mostró mientras hay algo dibujado encima del vídeo. Sin las estadísticas en pantalla dejaba de contar, y el aviso culpaba a la tele: decía 41 de 54 fps sin que se supiera.
- **Ahora, si Android calla durante más del 10 % de la partida,** los fps mostrados quedan como desconocidos, también en el informe y en las estadísticas anónimas. Si Android los cuenta bien, el aviso sigue saliendo cuando toca.
- **El resumen de la partida tampoco dice ya «Se vieron unos 58 fps» cuando no se sabe:** cuenta los que llegaron y dice que el aparato no informa de los que enseñó.
- **Ese retardo medido a ratos tampoco cuenta ya para juzgar el aparato.** En esas teles, sin las estadísticas en pantalla, salía de unos pocos fotogramas, casi siempre de menús. Ahora Lunimbo usa ahí el tiempo de decodificación, que se mide en todos, y no compara ritmos con ese dato.
- **Lo que no arregla:** en el informe y en las estadísticas anónimas, el retardo hasta la pantalla de esas teles sigue saliendo solo de los ratos en los que Android informa.
- **Comprobado** con pruebas automáticas que repiten lo visto en esa TCL. Sin probar todavía en ningún aparato.
- **De quién es:** hecho para Lunimbo, a partir de las partidas de prueba en la TCL de elestopa.

### «No puede con…» cuando sí puede
- **Si una partida acumula retardo pero otras fueron bien con los mismos ajustes, Lunimbo ya no dice que tu aparato no puede con ellos.** Dice que esa vez se quedó atrás y que puede ser algo puntual. Si le pasa más veces de las que va bien, el aviso sigue como antes.
- **De dónde sale:** en la TCL de elestopa, que va bien a 1440p60, la imagen se atascó a unos 420 ms al pasar de 25 a 60 fps en una prueba, y el aviso decía que no podía con 1440p a 60.
- **El atasco en sí** se trata en el apartado siguiente.
- **Comprobado** solo con pruebas automáticas. Sin probar en ningún aparato.
- **De quién es:** hecho para Lunimbo.

### Atasco al subir de fps en teles Realtek
- **En teles con decodificador Realtek, la imagen ya no debería quedarse con unos 440 ms de retardo al pasar de pocos fps a 60,** por ejemplo al salir de un vídeo o una carga.
- **Qué pasaba:** por lo medido, la tele ajusta el ritmo al que saca la imagen con la marca de tiempo de cada fotograma. Esa marca era la hora de llegada, irregular, y a veces la tele se quedaba en 25, 48 o 50 fps. Ahora las marcas van a un ritmo fijo, el de los fps que pides.
- **Medido en la TCL de elestopa** (HEVC, 1440p60, con una animación): 0 atascos en 10 saltos de 25 a 60 fps, frente a 8 de 10 con la versión de pruebas 499. A 60 fps fijos el retardo es el mismo (63 y 62 ms); a 25, 43 frente a 40 ms, en una sola partida por versión.
- **En un juego** solo se ha usado a ratos, en esa misma tele y sin repetir la prueba de los saltos de fps.
- **Sin probar:** HDR, partidas largas, otros fps y otras teles Realtek. Si notas retardo o tirones, envía un informe.
- **No cambia nada** en otros aparatos, ni con los ritmos *Mayor fluidez* y *Equilibrado con límite de fps*.
- **De quién es:** hecho para Lunimbo; no trae código de otro proyecto. Las medidas son de la TCL de elestopa.

### *Equilibrado* cuando a la tele se le escapan fotogramas
- **Con *Menor latencia*, Lunimbo ya no dice «fue bien» si la tele se salta algunos fotogramas por segundo.** Lo cuenta y propone pasar a *Equilibrado*. No cambia nada solo: decides tú.
- **Solo en teles con chip Realtek,** donde *Equilibrado* es el ritmo recomendado. En un Fire TV, por ejemplo, añadía demasiado retardo.
- **De dónde sale:** en la TCL de elestopa, a 1440p60 y sin perder nada por la red, *Menor latencia* enseñaba 56 de 60 fps y se veía arrastrada. Con *Equilibrado* el retardo pasa de 39 a 58 ms.
- **Lo que no puede hacer:** esa TCL solo cuenta los fotogramas mostrados con las estadísticas en pantalla. Sin ellas no se sabe y no propone nada.
- **Comprobado** solo con pruebas automáticas. Sin ver en ningún aparato.
- **De quién es:** hecho para Lunimbo, a partir de lo que notó elestopa.

### Aviso de nueva versión más corto
- **Los botones ya no se cortan por debajo.** Cuando el texto es largo y los tres botones no caben en una fila, Android los apila y recorta los últimos. Ahora cede el texto, que se puede desplazar, y los botones salen enteros. Vale para todos los mensajes parecidos. Lo vio elestopa en su Poco X6 Pro.
- **Las novedades del aviso son un resumen,** con lo principal de cada tema y lo que no se ha probado. En móviles y tablets, *Ver todas las novedades* abre la lista completa.
- **Lo verás a partir de la actualización siguiente a esta:** el aviso lo dibuja la versión que ya tienes instalada.
- **Sin probar en ningún aparato.** Comprobado con pruebas automáticas que simulan un móvil, también con letra grande y tumbado, y una tele.

### Código ordenado por dentro
- **Las medidas del vídeo, los textos de las estadísticas en pantalla y las claves de cada chip salen del decodificador** a clases propias de Lunimbo. No debería notarse nada: sirve para arreglar fallos con menos riesgo y traer mejor las novedades de Moonlight y Artemis.
- **Medido en una TCL (Realtek)** contra la 475, en 8 tandas alternas con una animación: 0 fotogramas descartados en las dos y el mismo retardo (48-54 ms). Sin probar todavía con un juego ni en otros aparatos.

## Lunimbo 475 (26 de diciembre de 2026)

### Avisos de actualización en la tele
- **Lunimbo ya avisa aunque no la cierres.** Las teles la dejan abierta en segundo plano y el aviso casi siempre dependía de abrirla de cero. Ahora mira si hay versión nueva al volver a la lista de PCs o a la de juegos, como mucho cada media hora y nunca durante una partida. Lo avisó elestopa con su TCL.
- **El botón *Actualizar a…* sale también en las teles,** en la lista de PCs, y sigue ahí si eliges *Más tarde*. Hasta ahora solo salía en móviles y tablets.
- **Si la tele acaba de encenderse y aún no tiene red,** lo vuelve a intentar a los pocos segundos. Antes podía tardar seis horas.
- ***Actualizaciones* y *Novedades* quedan a la vista en *Ajustes → Otros*,** sin tener que desplegar *Ajustes avanzados*.
- **¿Juegas en una tele y no te sale el aviso de esta versión?** Búscala una última vez en *Ajustes → Otros → Ajustes avanzados → Actualizaciones*, o fuerza el cierre de Lunimbo en los ajustes de la tele (o reinicia la tele) y vuelve a abrirlo. Las versiones hasta la 454 solo buscan al arrancar y cada 6 horas.

### Novedades dentro de la app
- **Al actualizar sale un resumen corto de lo que ha cambiado,** una sola vez y nunca durante una partida. Para volver a verlo: *Ajustes → Otros → Novedades*. Idea de elestopa.

### Estadísticas en pantalla
- **Avisa de que mostrarlas añade algo de retardo,** en su ajuste y al encenderlas durante una partida. Úsalas para medir y quítalas para jugar. No hace falta mostrarlas para enviar informes ni datos. Medido solo con las completas en un Fire TV (unos 17 ms); en otros aparatos y en el modo ligero no se sabe cuánto es. Idea de elestopa.

### Modo Juego de la tele
- **Si la tele no dice que pueda quitar sus procesados de imagen, Lunimbo te cuenta cómo hacerlo a mano:** modo Juego o, si no te deja, apagar el suavizado de movimiento, las mejoras por IA, la reducción de ruido y el contraste dinámico. Sale una sola vez, después de una partida. Una app puede pedirlo, pero quien decide es la tele. Sin probar en ninguna tele, y no está medido cuánto se gana.

## Lunimbo 454 (26 de diciembre de 2026)

### Ajustes ordenados
- ***Ajustes de vídeo* pasa de 28 opciones a 9:** las que de verdad se usan, con el *Códec de vídeo* entre ellas. El resto está en *Imagen en la pantalla*, *PC y pantalla virtual* (antes *Configuración de servidor*) y *Configuración avanzada*, con lo experimental al final. Nadie pierde sus ajustes.
- **Si una opción no puede hacer nada en tu aparato, no sale.** Por ejemplo, *Movimiento parejo a 120 fps* solo aparece en pantallas de 60 Hz, y *Sincronizar fotogramas con la pantalla*, solo con *Equilibrado*.
- **Textos más cortos:** qué hace cada una, a quién le sirve y si conviene tocarla.
- **Se quitan tres:** *VSync ajustado*, que no hacía nada; *Entrada ágil*, que solo tocaba los clics del ratón con el mando, y *LFR*, que no bajaba el retardo. Quien usaba *LFR* pasa a *Menor latencia*, que es el ritmo que ya ponía.
- **Arreglos:** la casilla de los Joy-Con de Switch no se tenía en cuenta, y *Recordar modo de ratón* se quedaba en gris sin motivo.

### Menos datos fuera de casa
- **Con datos móviles, la resolución se ajusta a los PPP de tu pantalla:** en una pantalla pequeña no se distinguen todos los píxeles, así que pide al PC solo los que aprovechas, según su tamaño y sus píxeles por pulgada. En un móvil de 6,7 pulgadas a 2592x1220 y 120 fps pasa a 1872x880, y el gasto máximo baja de unos 5,3 a 3,8 GB por hora.
- **Los fps no cambian,** con Wi‑Fi todo sigue igual y en las teles no actúa. Al conectar te dice la resolución y los datos por hora. Si ya tenías puesto un bitrate para redes limitadas, se respeta.
- **Si el juego ya estaba abierto,** conserva la resolución con la que se abrió hasta que lo cierres, también al pasar de datos a Wi‑Fi. Ahora también al abrirlo desde un acceso directo.
- **Para apagarlo:** *Ajustes → Resolución según los PPP (datos móviles)*.

### Fotogramas enormes, teles TCL y red
- **Un fotograma demasiado grande ya no cierra la partida.** Podía pasar en 4K con un bitrate muy alto. Ahora hay un corte breve y sigue. Idea de Moonlight TCL (Pavel Bragin) y Moonlight V+ (qiin2333).
- **Teles TCL Realtek de la plataforma G15 sin actualizar** (algunas C6K, P8K, P8L y A400M): por encima de 1080p ya no se pide el modo juego, que corrompe la imagen con ese firmware. Las demás siguen igual. Fallo encontrado por Moonlight TCL.
- **El informe dice de dónde salen los microtirones:** si ya venían así del PC o se retrasaron por el camino. Solo mide. Idea de Nova (papi), a partir del trabajo de Nonary.
- **Dos arreglos de Moonlight:** al recuperar paquetes perdidos ya no se meten ceros en la imagen si el PC los manda más pequeños de lo pedido (Kainan Zhu), y medir el retardo de la red ya no espera al envío de órdenes (Cameron Gutman).

### Estadísticas que dicen de dónde vienen los parones
- **Si activaste las estadísticas anónimas, ahora mandan también** cuántos parones llegaron con fotogramas perdidos, cuántos venían ya del PC, cuánto duró el más largo, el retardo de la red con el PC y si usas el canal Estable o el de Pruebas. Hasta ahora solo se sabía cuántos parones había, y no si eran del wifi, del PC o de Lunimbo.
- **Siguen siendo voluntarias y anónimas:** nunca el PC, los juegos ni a qué hora juegas. Se desactivan en *Ajustes → Tus partidas*.
- **El informe** también dice cuántos parones venían ya del PC, y de los más largos, cuánto se debía al PC.
- **La imagen quieta ya no cuenta como parón.** Con un menú o el escritorio sin moverse, el PC manda pocos fotogramas, y alguno pasaba el límite por poco. Por eso saldrán menos parones que en versiones anteriores.
- **El aviso al salir dice si los parones venían del PC o del camino** cuando está claro, y ya no aconseja probar con cable a quien va por cable.

### Lo que está probado y lo que no
- **Probado:** los ajustes ordenados, en un Poco X6 Pro y en una tele TCL G10. La resolución según los PPP, en el mismo móvil por 5G: con buena cobertura fue fluido, a 119 fps y sin perder datos.
- **Se ve más borroso que por Wi‑Fi,** sobre todo al moverse: con datos se gasta mucho menos. Si te sobran gigas, pon a mano un bitrate más alto para redes limitadas y se respeta.
- **Jugado con esta versión en la TCL G10,** a 1440p y 60 fps en *Equilibrado*: 59,8 fps y 58 ms, sin fotogramas perdidos. El informe ya separa los parones del PC de los del camino.
- **Sin aclarar:** otra partida en esa tele, justo después de actualizar, tuvo varios cortes de 0,1 a 0,6 segundos. No volvieron en las dos siguientes, que fueron cortas, y no se sabe la causa. Si te pasa, envía un informe.
- **Sin probar en un aparato:** la resolución según los PPP en una tableta, los fotogramas enormes, las TCL G15, los dos arreglos de Moonlight por separado y los avisos nuevos sobre parones. Los GB por hora son un cálculo.

## Lunimbo 434 (26 de diciembre de 2026)

### Una guía para empezar
- **Al instalar Lunimbo por primera vez, sale una guía corta de 4 pasos:** preparar el PC, jugar sin tocar nada, seguir un poco aunque vaya mal para que al salir te diga qué falla y, si va mal, medir el aparato. Si solo actualizas, no te sale.
- **Para verla cuando quieras:** el botón del libro de la pantalla principal, que sustituye al «?». Desde *Más ayuda* se abren la guía del PC que abría el «?», los ajustes elegidos para tu aparato, la medida y los atajos. Ahora también está en el Fire TV.

### ¿Te convienen los 120 fps? Ahora te lo dice la app
- **Pedir 120 fps puede bajar el retardo aunque tu tele sea de 60 Hz.** No se ve más fluido, pero cada imagen llega más reciente. En un Fire TV 4K Max pasó de unos 60 ms a unos 34.
- **En otros aparatos va peor.** En una TCL con chip Realtek, a 120 fps subió a unos 246 ms; a 60 fps (1440p) se queda en unos 51.
- **Mira cuál es tu caso:** *Ajustes → Recomendar ajustes → Medir este aparato*. Prueba 60 y 120 fps sin usar el PC y te dice si te merece la pena y por qué.

### Un retardo que no engaña
- **En muchos móviles y tabletas, Android no dice cuándo se ve cada imagen,** solo cuándo se le entregó. Antes Lunimbo lo mostraba como «llegada a pantalla» y parecía menor de lo que es. Ahora pone «retardo sin contar la pantalla». Tu retardo no cambia, solo la cifra.
- **No se mezclan esas medidas** con las que sí cuentan la pantalla al aconsejarte otro ritmo de fotogramas o los 120 fps.

### 120 fps más parejos en pantallas de 60 Hz (experimental)
- **Nueva opción *Movimiento parejo a 120 fps*,** apagada de serie, junto a *Ritmo de fotogramas*. Con *Menor latencia*, 120 fps y una pantalla de 60 Hz, a veces la imagen avanza 1 o 3 fotogramas en vez de 2, y se ven microtirones. Esta opción los reparte mejor, a cambio de unos 2 a 4 ms más de retardo de media.
- **Si no la activas, nada cambia.**

### Por qué ha ido mal una partida
- **Al salir, Lunimbo te dice qué falló:** la red, el PC, este aparato o la pantalla, y qué puedes hacer. Con medio minuto de imagen en movimiento lo mira todo; con menos, solo la red y este aparato. Si se arregla con un ajuste, lo cambia con un toque.
- **Cuando quieras:** el botón del bocadillo de la pantalla principal enseña cómo fue la última partida, y desde ahí puedes enviar el informe. También está en *Ajustes → Tus partidas*.
- **Sin culpar a lo que no es:** si los datos no bastan, dice que no está claro. Y unos pocos cortes en una partida larga ya no cuentan como fallo de la red.
- **Sin insistir:** un fallo claro de la red, el aparato o la pantalla sale aunque ese día ya hayas visto otro aviso, pero cada uno como mucho una vez al día. Los demás siguen con el límite de un aviso al día.
- **Si el PC envía pocos fps** y tú lo ves bien, pulsa *Así está bien* y no vuelve a avisar con esos fps. Solo aconseja bajar a 60 si el juego no pasó de ahí. Y si al abrir el juego o cambiar sus ajustes iba a menos, pero el tramo final fue bien, no culpa al PC.
- **Si la red pierde fotogramas en varias partidas,** te propone un bitrate más bajo. No lo hace si ya probaste uno así de bajo y se perdían igual.

### Si el decodificador se cuelga
- **Ahora te lo dice.** Antes Lunimbo lo reiniciaba una y otra vez con la imagen parada y sin avisar. Ahora prueba también un reinicio más a fondo y, si la imagen no vuelve, te explica qué puedes hacer, sin cortar la partida.

### Lo que está probado y lo que no
- **Probado jugando:** en un Poco X6 Pro y en una TCL con chip Realtek; en la Honor Pad X9a, con Lunimbo 120. En un Fire TV 4K Max, solo compilaciones anteriores con parte de estos cambios.
- **Sin ver en un aparato real:** que la guía salga sola en una instalación nueva, un decodificador colgado de verdad, un fallo de red de verdad en el aviso al salir y «Reconectando…» en una tele. Pasan las pruebas automáticas, y en un móvil la reconexión sí se ha visto funcionar. Si algo falla ahí, envía un informe.
- **«Movimiento parejo a 120 fps»** solo se ha medido en un Fire TV 4K Max.
- **Una opción se queda fuera:** «Un fotograma por refresco», que salió en Pruebas (412), dio tirones y mucho retardo en un Poco X6 Pro. Está oculta y sin efecto hasta probar su arreglo.
- **De quién es:** todo lo nuevo de esta versión es de Lunimbo, no trae arreglos de otros proyectos. La base sigue siendo de Moonlight, Artemis y Artemide.

## Lunimbo 353 (25 de diciembre de 2026)

### Avisos al salir de una partida
- **Si la red llega a golpes** y juegas con *Menor latencia*, Lunimbo te propone *Equilibrado*, que reparte mejor los fotogramas. Tú decides y se cambia con un toque.
- **Si tu tele va peor a 120 fps que a 60,** te lo dice con el retardo medido y te ofrece volver a 60. También avisa al elegir en Ajustes más fps que los Hz de la tele.
- **Si el aparato no puede con los fps elegidos,** ya no culpa a la red, tampoco en la primera prueba ni durante la partida: lo dice y te ofrece volver a 60 fps (en las teles Realtek, a 1440p). Y no te aconseja el cable si ya vas por cable.
- **Medir este aparato** ya no da por buenos unos fps si cada imagen tarda demasiado en decodificarse, aunque no se pierda ninguna.
- **Si juegas en 4K en un móvil con menos resolución,** te propone la que basta para tu pantalla, con menos retardo.
- **Fire TV:** *Medir este aparato* también prueba 1080p a 120 fps si juegas en 4K, y Lunimbo te lo ofrece una vez si tus partidas van con bastante retardo.
- **Si la partida ha tenido tirones,** te ofrece enviar un informe para poder arreglarlo. Ves todo antes de enviarlo, nunca se envía solo y puedes decirle que no vuelva a preguntar.
- **Sin insistir:** sale un aviso al día como mucho, aparte del resultado de la primera prueba.

### Estadísticas e informes
- **Hz reales:** se miden durante la partida, no solo al salir. Las estadísticas en pantalla ya no dicen 120 fps si la pantalla va a 60 Hz.
- **Informes:** llevan la hora y la duración de los parones más largos de la última partida, y cuánto variaba la red.
- **Duración de las partidas:** tras un corte, el tiempo con el error en pantalla ya no cuenta como jugado.
- **Privacidad del informe:** ahora también se quitan la dirección, el usuario y la clave para encender el PC por Internet.
- **Estadísticas anónimas:** si las tienes activadas, ahora también cuentan cuántos parones hubo en cada partida, para saber en qué modelos pasa. Solo el número, no a qué hora.

### Red y conexión
- **Imagen congelada tras un fallo de red:** en algunos aparatos, unos paquetes desordenados podían dejar la imagen parada 1 o 2 segundos. Ahora el vídeo se recupera antes. El arreglo viene de Moonlight.
- **Cortes de partida:** un paquete de red que no era de tu PC ya no puede cortarla.
- **Cierres al salir pronto:** arreglados posibles cierres al salir justo mientras conecta o al pasar a ventana flotante.

### Ajustes
- **Importar la distribución del teclado o las teclas especiales** en una tele sin selector de archivos podía cerrar la app. Ahora te dice en qué carpeta poner el archivo.
- **Exportar e importar ajustes:** el historial de partidas y lo medido en un aparato ya no se copian a otro. Si el archivo está dañado, no se cambia nada.
- **Datos móviles:** el bitrate para redes limitadas ya no puede subir el que hayas puesto a un juego.
- **Actualizador:** si no se puede consultar GitHub, ya no dice que estás al día.
- **Mando por USB con el controlador propio:** al soltar la combinación para salir ya no se abre el menú de atajos ni las estadísticas.

## Lunimbo 300 (25 de diciembre de 2026)

### Recomendar ajustes
- **Mide tu aparato y te dice qué le va mejor:** entra en *Ajustes → Recomendar ajustes → Medir este aparato*. Reproduce un vídeo de prueba, sin usar el PC, y te propone resolución, fps y códec. Tarda entre medio minuto y 2 minutos.
- **Comprueba si la pantalla llega de verdad a esos fps.** Si se queda en menos Hz de los que anuncia, te lo dice y mira si va bien a 90 fps antes de bajarte a 60.
- **No cambia nada sin tu permiso,** y respeta el bitrate que hayas puesto a mano.
- Reúne en un solo sitio las configuraciones ya preparadas (menos retardo, más fluidez, wifi flojo…), los ajustes recomendados y la prueba de códecs.

### Vídeo
- **Menor latencia:** ya no descarta un fotograma que llega algo tarde si no hay otro más nuevo. En algunos casos puede reducir los tirones; con una buena red no notarás diferencia.

### Ajustes
- **Más ordenados:** las sugerencias, las estadísticas y los informes están juntos en una sección nueva, *Tus partidas*. *Seguir jugando* y la dirección web para encender el PC por Internet también cambian de sitio. Las opciones que ya venían de Moonlight y Artemis siguen donde estaban.
- **Exportar e importar en teles sin selector de archivos,** como las TCL con Google TV: antes daba un error y no se guardaba nada. Ahora la copia se guarda en la carpeta de Lunimbo y se importa desde ahí. Si desinstalas la app, esa copia se borra.
- **LFR (experimental):** ahora avisa de que pone el ritmo en *Menor latencia* aunque tengas elegido otro.

### Estadísticas e informes
- **Fps mostrados:** el dato ya no da saltos falsos. Ahora se llama *Mostrados según Android*, porque es lo que dice el sistema y la pantalla puede ir a menos.
- **Informes:** indican cuántos fotogramas llegaron, cuántos se enviaron a la pantalla y cuál fue el peor momento. Así se ve si los tirones vienen del aparato o de antes, es decir, del PC o la red.

## Lunimbo 263 y anteriores (23 de diciembre de 2026)

### Estadísticas: te pregunta una vez
- Tras la primera prueba, Lunimbo pregunta una sola vez si quieres enviar estadísticas anónimas. Es voluntario y, digas lo que digas, funciona igual. Son lo que más ayuda a que vaya mejor en tu aparato.

### Vídeo: ajustes de baja latencia por chip
- **Cajas de TV con Amlogic y Android 14** (Xiaomi TV Stick 4K y TV Box S, onn 4K, Homatics y otras): en HEVC la imagen podía ir a saltos, a unos pocos fotogramas por segundo, aunque las estadísticas dijeran 60. Ahora no se usan ahí las opciones de baja latencia que lo provocan. Los Fire TV no cambian.
- **Snapdragon con Latencia ultra baja:** se enviaba un ajuste al revés, que hacía esperar al decodificador y en algún chip podía dejar la pantalla sin imagen. También se quitan otros dos: uno que permitía descartar fotogramas sin avisar y otro que podía cerrar el vídeo en algunos modelos.
- **Fire TV con MediaTek, en AV1:** ya no se envían unos ajustes de cola que podían dar colores incorrectos. HEVC y H.264 no cambian.

### Ajustes
- **Importar ajustes:** la app se cerraba justo después de importar un archivo, aunque los ajustes se guardaban bien. Ya no se cierra.
- **Prueba de códecs:** se pone sola en horizontal y a pantalla completa.

### Diana ahora se llama Lunimbo
- Mismo proyecto y misma app, con otro nombre: «Diana» ya era el nombre de las compilaciones de prueba de Artemis y se prestaba a confusión.
- Android la instala como app aparte (paquete `com.limelight.lunimbo`). Al abrirla se trae tus PCs emparejados y tus ajustes, y te ofrece desinstalar Diana.
- Si probaste Lunimbo 219, donde el bitrate y otros ajustes volvían a los automáticos, esta versión recupera los de Diana al abrirla y respeta lo que hayas cambiado después.
- Hay que volver a dar el permiso de instalar apps desconocidas y volver a poner los accesos directos de juegos, porque eran de la app antigua.
- El código 8141310 de Downloader sigue siendo el mismo.

### Cierres y fallos corregidos
- **LED del mando:** en Android 12 o posterior, con mandos de LED de color (como los de PlayStation), Diana podía cerrarse si el juego cambiaba el color justo al desconectar el mando o salir de la partida.
- **Salir mientras conecta:** si volvías atrás antes de ver la imagen, la conexión podía seguir viva por detrás y la siguiente partida quedarse esperando. Ahora se cancela.
- **Ratón con el mando:** el botón B (clic derecho) se puede mantener pulsado. Con *Entrada ágil* encendida se quedaba pulsado, y los clics dejaban de funcionar si se desconectaba un mando.
- **Panel táctil:** tras un doble toque, el primer gesto con dos dedos movía el cursor en vez de desplazar la página.
- **Dos mandos como un mismo jugador:** los sticks y gatillos se mezclaban mal si se movían los dos a la vez.
- **Imagen en imagen:** Diana podía cerrarse con un vídeo muy alargado, como 32:9.
- Corregidos otros cierres poco frecuentes al desconectar un mando o salir de una pantalla, y pequeñas fugas de memoria en partidas largas.

### Actualizar sin descargar dos veces
- Al terminar la descarga, si volvías a pulsar *Actualizar* antes de que Android respondiera, Lunimbo la descargaba entera otra vez. Ahora recuerda que ya está en marcha y muestra «Instalando…», y avisa de que la app puede cerrarse sola al actualizarse.
- Si la instalación se cancela o falla, lo dice y ofrece *Reintentar*. El motivo sale en el informe.
- Algunos móviles (visto en HyperOS) rechazaban la primera instalación sin preguntar. Ahora Lunimbo la repite sola con la pantalla de confirmación, y ni eso ni *Reintentar* vuelven a descargar la actualización si hay espacio de sobra.

### 4K de verdad en la NVIDIA Shield y otras cajas de TV
- Al jugar a 4K, Diana podía sacar 4096x2160 (el 4K de cine) por HDMI en vez de 3840x2160, si la tele lo admite. Pasaba en la NVIDIA Shield y en otras cajas, y en alguna la partida no llegaba a empezar. Ahora se queda en 3840x2160.

### Prueba de códecs en 1 minuto
- *Ajustes → Probar los códecs en este aparato*, debajo de *Códec de vídeo*: reproduce un vídeo de prueba en HEVC, AV1 y H.264, mide el tiempo de decodificación, los fps mostrados y los fotogramas perdidos, y dice si tu códec ya va bien o cuál va mejor y por qué. No necesita el PC y solo cambia el ajuste si tú quieres. El resultado también sale en el informe.

### Mejoras para otros móviles, tablets y teles (MediaTek y más)
- **Hz de la pantalla (Android 11 o posterior):** Diana pedía los Hz adecuados y justo después los cambiaba por una petición más débil, que Android solo atiende si el cambio no se nota. Ahora solo hace la buena: en móviles y tablets, un vídeo a 60 fps usa los 120 Hz si la pantalla los tiene (menos retardo, algo más de batería), y una tele a 50 Hz puede pasar a 60 si en sus ajustes permite igualar la frecuencia.
- **¿Menos retardo o más batería?** Tú eliges. De serie, Diana busca el menor retardo: con vídeo a 60 fps pide 120 Hz, aunque no verás más fotogramas. Para ahorrar batería, pon *Ritmo de fotogramas* en *Equilibrado* y activa *Permitir reducción de la tasa de refresco*: la pantalla se queda en 60 Hz. Esa casilla solo cuenta con *Equilibrado*; *Equilibrado con limitador de FPS* y *Preferir mayor fluidez* ya reducen los Hz siempre. El ajuste ahora lo explica.
- **Aparatos MediaTek con gráfica PowerVR GE8xxx** (Helio P22, P35, G25, G35 y similares): en HEVC, el decodificador podía quedarse colgado al perder paquetes. Ahora se recupera con una imagen completa. Los Fire TV no cambian.
- Si un decodificador MediaTek, Qualcomm o NVIDIA rechaza todos los ajustes de baja latencia, Diana prueba sin ellos o muestra el error, en vez de quedarse reintentando sin fin.

### El aviso de bajar a 60 fps ya no sale en teles de 60 Hz que van bien
- Con 120 fps en una tele de 60 Hz, como un Fire TV 4K Max, Diana proponía bajar a 60 aunque se mostraban todos los fotogramas, y así subía el retardo. Ahora solo lo propone si el aparato descarta parte de lo que llega del PC.

### Primera prueba: te dice cómo va
- La primera vez que juegas con esta versión, al empezar te propone jugar unos 20 segundos. Al salir te dice si va bien o de dónde viene el problema (red, PC, pantalla o aparato) y qué probar. Sale una sola vez; se repite con *Ajustes → Borrar las medidas guardadas*.

### Aviso si el PC envía pocos fps
- Si el PC envía bastantes menos fps de los que pediste (por ejemplo, 58 de 120), Lunimbo te lo dice al terminar la partida, aunque sea corta (desde unos 12 segundos con la imagen en movimiento), y te indica qué mirar en el PC: límite de fps, V-Sync, gráfica al máximo o Hz de la pantalla. No cuenta los ratos con la imagen quieta ni lo que se pierde en la red.
- El informe añade los fps de los peores segundos y las pausas de 100 ms o más entre fotogramas, que la media esconde.
- Estadísticas en pantalla: el ancho de banda ya no marca 0 a ratos en versiones recientes de Android.

### Se ve qué versión tienes
- *Ajustes → Otros → Versión* enseña el número de Diana, el mismo que sale en Releases (por ejemplo, «Diana 207 · 20.2.6 (57)»). Antes ponía lo mismo en todas las versiones. El informe también lo lleva.

### Tu ayuda cuenta mucho, y siempre es opcional
- Las estadísticas anónimas (*Ajustes → Otros*, apagadas de serie) y los informes (botón del bocadillo) son muy importantes para que Diana vaya mejor en más aparatos, también si a ti te va bien.
- Nunca llevan tu IP, el nombre del PC ni los juegos, y el informe lo ves entero antes de enviarlo.

### Informes más útiles
- El informe incluye el retardo de red con el PC (ida y vuelta) y los fps recibidos y mostrados de la última partida, también si duró menos de un minuto. Así se distingue si el retardo viene de la red o del aparato.
- Ya no pone «red local» cuando juegas por Internet o con datos móviles y sales con *Desconectar*. También se corrige en las estadísticas anónimas.
- Las partidas guardadas por versiones antiguas ya no dicen que los ajustes del decodificador estaban apagados: dicen que no se conocen.

### Preparada para el cambio de nombre a Lunimbo
- Diana pasará a llamarse **Lunimbo** en una versión posterior. Esta ya sabe instalarla desde *Actualizar* y pasarle tus PCs emparejados y tus ajustes. De momento no cambia nada más.

### Menos opciones para jugar fuera de casa
- Se quitan *Encender por Internet: dirección* y *puerto UDP*: al encender el PC, la señal ya va a la dirección con la que lo añadiste (DDNS o IP pública) y a los puertos habituales. Si ya los tenías puestos, siguen funcionando.
- *Encender por Internet: URL de ayuda* sigue en *Ajustes → Otros*, al final de la lista.
- Se quita el *Perfil automático* en casa y fuera. Los perfiles normales siguen igual, y los cambias tú.
- El menú de un PC apagado ya no enseña el enlace del fin de servicio de NVIDIA GameStream.

### Enviar un informe en dos pulsaciones
- Nuevo botón con un bocadillo en la pantalla principal (y en *Ajustes → Otros → Enviar un informe*): eliges qué tal va (bien, tirones, retardo, se corta…), ves el texto completo y pulsas *Enviar*. Sin cuenta, sin QR y sin escribir nada.
- Los informes ya no se suben a dpaste.com, donde eran públicos con el enlace y caducaban a los 7 días. Van al servidor de Diana y no son públicos: los lee el desarrollador, con ayuda de Claude (una IA), solo para mejorar Diana, y se borran a los 90 días. Al enviarlo sale un código corto por si quieres explicar algo más en GitHub.
- El informe incluye las medidas de tus últimas 10 partidas y, si lo tienes activado, el registro de rendimiento, que ya no se guarda como archivo suelto en el aparato.
- Más privacidad: el informe de fallo quita también los nombres y direcciones (incluida la DDNS) de tus PC, que podían aparecer en los avisos de la app.
- Tras una partida de 10 minutos o más, Diana pregunta como mucho cada dos semanas si quieres enviar uno. Nunca envía nada sola, y se puede quitar con *No avisar más*.

### Actualizador: la pantalla de instalación siempre aparece
- Tras descargar una versión nueva, la pantalla de Android «¿Instalar esta actualización?» a veces no salía (sobre todo en Xiaomi/HyperOS) y había que descargarla otra vez. Ahora se abre desde la propia Diana y, si aun así no aparece, pulsar *Actualizar* la vuelve a mostrar sin descargar nada.

### Una sola APK para todo
- Cada versión trae una sola APK, `diana.apk`, para móvil, tablet, Android TV, Google TV y Fire TV (32 y 64 bits). Ya no hay que elegir entre la de TV y la de móvil, y todos usáis la misma app.
- Se instala encima de la que tengas, sin desinstalar ni perder ajustes. El código 8141310 de Downloader y la actualización desde la app siguen funcionando igual: `diana-tv.apk` y `diana-movil.apk` siguen en cada versión como copias idénticas, para que las versiones antiguas se actualicen solas.

### Estadísticas: se ve si se envían y qué ajustes llevabas
- Debajo de *Enviar estadísticas anónimas* aparece cómo fue la última partida: enviada, no cuenta (menos de 1 minuto) o no enviada y por qué.
- Cada partida enviada incluye también los ajustes del decodificador (latencia ultra baja, modo juego MediaTek, umbrales ajustados, LFR, decodificador asíncrono, sincronizar fotogramas) y el nombre del decodificador, para ver qué va mejor en cada modelo.
- Ningún valor fuera de rango hace que se pierda la partida entera.

### Latencia ultra baja donde sirve
- *Latencia ultra baja del decodificador* viene activada en todos los aparatos donde cambia algo (decodificador con el modo de baja latencia de Android 11), no solo en móviles Dimensity. En una tele Realtek y una tablet Honor se nota mucho. Se activa una vez al actualizar; puedes quitarla si ves artefactos.
- *Modo juego del decodificador MediaTek (TV)* solo aparece si tu decodificador lo admite, y el texto explica que es solo para teles que muestran la mitad de fps.

### Donaciones voluntarias
- Enlace de PayPal en el README y en *Ajustes → Acerca de → Créditos y licencia* para quien quiera apoyar el proyecto. Es opcional: Diana sigue siendo gratis y GPL v3, sin anuncios ni funciones de pago.

### Un solo bitrate en casa y fuera
- Se quita *Bitrate de vídeo fuera de casa*: el PC es el mismo lo añadas por IP local o por DDNS, así que se usa tu bitrate normal en los dos casos.
- Vuelve *Bitrate en redes de datos limitados*: con datos móviles o compartiendo datos usa una cuarta parte del bitrate normal (o el valor que pongas).

### Encender el PC desde fuera de casa
- Nueva opción *Encender por Internet: URL de ayuda*: Diana pide a un aparato siempre encendido en casa (Home Assistant, router, Raspberry Pi) que encienda el PC. Funciona aunque el router no deje pasar el paquete de encendido, y con Tailscale sin abrir puertos. Al pulsar *Encender PC* te dice si el aparato de casa respondió.

### Enviar informes desde la tele
- *Ajustes → Otros → Enviar un informe*: el botón *Subir y ver QR* sube el informe y la tele enseña un QR y un enlace corto (dpaste.com/…) para abrirlo en el móvil. Sin cuenta ni contraseña, y se borra solo a los 7 días.
- *QR sin internet*: el texto del informe va dentro del QR (en varias partes si es largo) y no sale nada de la tele.
- El *Informe de fallo* ya no es igual que el de dispositivo: añade el último cierre inesperado, cómo se cerró la app las últimas veces y los últimos avisos y errores, sin IPs, correos ni identificadores.
- La duración de la última sesión sale en minutos y segundos (antes una sesión de menos de un minuto salía como «0 min»).

### Configuraciones optimizadas
- Primer apartado de *Vídeo*: perfiles listos para tu aparato (*Recomendada*, *Menos retardo* o *Más fluidez*, *Más nitidez 4K* si tu tele y tu aparato pueden, y *Wifi flojo o fuera de casa*). Cada uno enseña lo que cambia y no se aplica nada hasta que confirmas.
- En la TCL, la recomendada pasa a 1440p HEVC a 30 Mbps: 60 fps estables y unos 56 ms. En Fire TV avisa de poner la tele en modo Juego.
- *120 fps (prueba)* en Fire TV: 1080p120 HEVC con menor latencia. Solo sale si la tele admite 1080p a 120 Hz; nunca se pone sola y la *Recomendada* (1080p60) sigue siendo la de siempre.

### Ajustes por juego
- Mantén pulsado un juego y elige *Ajustes de este juego*: resolución, fps, bitrate, códec y ritmo de fotogramas solo para ese juego de ese PC. Lo que no toques sale de los ajustes normales (los optimizados de tu aparato). Al lanzarlo, un aviso corto dice qué se aplica.
- *Proteger la partida abierta* (activado): si reanudas un juego que sigue abierto en el PC y has cambiado resolución o fps, Diana reanuda con los de antes y te lo dice, sin preguntar. Así Apollo no cambia la pantalla virtual con el juego abierto (pantallazo azul con NVIDIA).

### Aviso de 60 fps más fino
- A 90 fps o más, Diana mide los fps por segundo mientras juegas (sin contar menús ni pantallas de carga) y los Hz reales de la pantalla. Si la pantalla iba a 60 Hz (pasa en algunos móviles Xiaomi/HyperOS), el aviso lo dice y recuerda activar 120 Hz en Ajustes de pantalla.

### Seguir jugando desde el inicio
- Tus últimos 5 juegos salen en la pantalla de inicio de la tele para abrirlos con un clic del mando: en Google TV y Android TV en la fila «Seguir viendo», y en Fire TV como recomendaciones de Diana. Se puede quitar en Ajustes → Otros.

### Más fluidez en teles
- En la TCL, de 3 o 4 microtirones cada 10 segundos a unos 3 a 5 por minuto: el vídeo se recibe con prioridad alta y Diana vuelve a medir el refresco de la tele al conectar.

### Si se corta la red
- Durante la partida, Diana intenta volver sola durante un minuto («Reconectando…»). Atrás lo cancela.
- El acceso directo del canal de inicio ya no se queda en una pantalla vacía si el PC tarda en responder.

### Mando y atajos
- **L1 + Select + Start**: menú de accesos directos. **R1 + Select + Start**: estadísticas. El juego no recibe esos botones. Se pueden desactivar en Ajustes del mando.
- *Ayuda: atajos y ajustes*, arriba del todo en Ajustes, con todas las combinaciones y para qué sirve cada ajuste importante.
- Arreglos traídos de Moonlight y Artemis: vibración del mando, mandos Xbox Elite 2 y Series X|S por Bluetooth, tecla «+», y clic central con 3 dedos en el trackpad.

### Más cosas
- *Desconectar si no se usa*: tras 30 minutos sin tocar nada (se puede cambiar), avisa 60 segundos y cierra la conexión.
- Sonido *Automático*: 5.1 si la tele o la barra lo admiten, estéreo si no. Quien tenía estéreo pasa una vez a automático; si en tu Fire TV el sonido va retrasado, vuelve a ponerlo en estéreo.
- Estadísticas en pantalla más ligeras, en una sola línea por defecto.
- En la tele, el elemento seleccionado se ve con un borde violeta en menús y ventanas.

### Canal de actualizaciones
- Ajuste nuevo *Canal de actualizaciones*: **Estable** (lo de siempre) o **Pruebas**, que recibe versiones nuevas antes que nadie para probarlas en un aparato sin que lleguen a todos.
- El aviso de nueva versión enseña las novedades en español, y avisa cuando es una versión de pruebas.

### Aviso de nueva versión en el móvil
- Una vez al día, Diana mira si hay versión nueva y te avisa con una notificación sin sonido, aunque no la abras. Al tocarla se abre el aviso con las novedades y el botón **Actualizar**. Es una consulta pequeña al día, solo con red y sin batería baja.
- Si dices *Más tarde*, en la lista de PCs queda un botón **Actualizar a Diana N** hasta que actualices u omitas esa versión.
- Se puede quitar en *Ajustes → Otros → Avisar de nuevas versiones*. En las teles no cambia nada: el aviso sigue saliendo al abrir Diana.

### Diana aprende de tus partidas
- Al acabar cada partida, Diana guarda en el aparato la latencia, los fps mostrados y los fotogramas perdidos. Si otra opción de *Ritmo de fotogramas* fue claramente más rápida con los mismos ajustes (por ejemplo, en el Fire TV 4K Max: unos 105 ms con Equilibrado y unos 60 con *Preferir la menor latencia posible*), te lo dice al volver a la lista y lo cambia si aceptas. No se envía nada.
- *Preferir la menor latencia posible* pasa a ser lo recomendado en casi todos los aparatos (Dimensity: de 19 a 8 ms; Fire TV 4K Max: de unos 105 a unos 60 ms). *Equilibrado* queda solo en TVs Realtek como la TCL.
- Nueva casilla, desmarcada: *Enviar estadísticas anónimas para mejorar Diana*. Solo modelo, chip, versiones, ajustes y medidas; nunca la IP, el PC ni los juegos. Detalles en el README, apartado *Privacidad y estadísticas*.
- Con esa misma casilla, como mucho un aviso al día de que Diana se ha usado (versión y tipo de aparato, sin identificadores), para saber cuántas instalaciones hay en uso. Y una casilla oculta, *Este aparato es de pruebas*, para que los aparatos del desarrollador no cuenten en el resumen.
- Nueva entrada *Ajustes → Otros → Versión* con la versión instalada.

### Arreglos
- Ya no se queda colgado el sonido al salir de una partida, lo que impedía volver a conectar sin forzar la detención de la app.
- El aviso de Miracast solo sale si la duplicación de pantalla está funcionando de verdad. *Abrir* lleva directo a *Forzar detención*. En TCL hay un acceso experimental en Ajustes para reactivarla.

### Bitrate fuera de casa
- El modo automático ya no tiene un tope propio: con buena conexión llega a tu bitrate normal en una o dos partidas.
- Si la conexión no da, la siguiente partida baja a lo que de verdad llegó, en vez de ir a tientas.
- Aprende por separado para cada PC y cada red, así que una mala noche en un hotel no afecta a otra casa con fibra.
- Los ajustes muestran el valor recomendado según tu última partida, y un aviso te dice si conviene bajar la resolución.

## Versión del 13 de diciembre de 2026

### Actualizar desde la propia app
- El aviso de nueva versión ya no te manda a GitHub: el botón **Actualizar** descarga el APK que toca (TV o móvil) con barra de progreso y abre el instalador de Android. Pensado para manejarlo con el mando de la TV y Fire TV.
- No queda ningún APK guardado en el aparato. Antes de instalar se comprueba que el archivo es el publicado.
- La primera vez te explica cómo dar permiso para instalar apps en Fire TV, Android/Google TV y móvil. Si falta espacio, te dice cuántos MB liberar.
- Si tu Diana se instaló desde una versión antigua firmada con otra clave, te explica que hay que reinstalarla una vez y desde ahí se actualiza sola.
- *Ajustes → Actualizaciones* busca e instala en el momento.

### Bitrate fuera de casa
- Arreglado: el bitrate para Internet enseñaba 47 Mbps por defecto (el valor de casa). Ahora viene en **Automático**.
- Un solo ajuste, *Bitrate de vídeo fuera de casa*, para Internet, VPN y datos móviles. Sustituye a *Bitrate en redes de datos limitados*.
- Con datos móviles, en automático empieza en 10 Mbps y nunca pasa de 20.

### Prueba de rango completo
- Junto a *Forzar vídeo de rango completo* hay una prueba visual: un patrón que se reproduce con el mismo decodificador que la transmisión. Si distingues todos los recuadros blancos, el ajuste se activa; si se funden, se desactiva.

### TVs Realtek y MediaTek
- TVs Realtek (como la TCL Smart TV Pro G10): ya no se fuerza la baja latencia del decodificador. Con ella, el HEVC se atascaba y daba parpadeos negros tras cada inicio. Sin ella, cero atascos a 1080p y 4K, con y sin HDR.
- TVs MediaTek con HDR (que no son Fire TV): tras una pérdida de datos se pide una imagen completa (IDR) en vez de RFI. Es una precaución, aún sin probar en un aparato MediaTek.

### Más fluidez en la TV
- En *Ritmo de fotogramas: Equilibrado*, cada fotograma se programa para su propio refresco de pantalla en vez de soltarse tarde, así Android ya no tira fotogramas sin avisar (Android 13+). En la TCL Smart TV Pro G10 los fotogramas repetidos bajaron del 11 % a menos del 3 % y la latencia de unos 77 a 54 ms.
- Ajuste nuevo *Sincronizar fotogramas con la pantalla (Equilibrado)*: Automático (solo en TVs Realtek), Siempre o Nunca.
- El panel de estadísticas completo muestra los FPS que salen de verdad en pantalla y cuánto tarda cada fotograma en llegar.

## diana-56
- Botón **Ajustes → Otros → Informe para GitHub**: prepara un informe de dispositivo o de fallo sin datos privados y te lo enseña antes de enviarlo.
- Formularios nuevos en GitHub Issues para informes de dispositivo y de fallo.

## diana-54
- README en español e inglés, y textos de la app que faltaban traducidos.

## diana-52
- Aviso si vas a reanudar un juego con otra resolución o fps (cambiarla con el juego abierto puede colgar el PC).
- Perfil automático por PC: uno para casa y otro para fuera, que se aplica solo al conectar.
- Exportar e importar ajustes, perfiles, controles en pantalla y teclas.
- Bitrate por Internet adaptativo: empieza en 20 Mbps y aprende de cada partida con cada PC.
- Encender el PC por Internet (Wake-on-LAN) con dirección y puerto opcionales.

## diana-49
- `diana-tv.apk` lleva 32 y 64 bits: se instala en TVs con sistema de 32 bits como el Fire TV 4K Max.
- Valores por defecto según el aparato (resolución, códec y bitrate) para móviles Dimensity, Fire TV y TVs Realtek o MediaTek.

## diana-45 y diana-47
- Solo dos APKs por versión: `diana-tv.apk` y `diana-movil.apk`. Se guardan las 3 versiones más recientes.
- Compilación release, textos pulidos y traducción.

## diana-41
- Instalación en TV y Fire TV con Downloader (código 8141310).

## diana-37 (primera versión de Diana)
**Móviles MediaTek / Dimensity**
- Latencia ultrabaja del decodificador activada por defecto. En el Poco X6 Pro con AV1 la decodificación bajó de 11,9 a 7,0 ms y los tirones del 27 % al 2 %.
- Ritmo de fotogramas *Equilibrado* por defecto, y el ajuste de ritmo por fin se respeta. *Tight Vsync* vuelve a funcionar.
- ADPF y modo de rendimiento sostenido arreglados. Claves Codec2 de MediaTek corregidas.

**Android TV, Google TV y Fire TV**
- Detección del tipo de aparato y del modelo de Fire TV para elegir buenos valores.
- Reinicio automático del decodificador si se queda congelado.
- Modo juego HDMI (ALLM) en Android 11+ y modo juego del decodificador para TVs MediaTek.
- Aviso al empezar si Miracast está activado en la TV.

**Juego por Internet**
- Arreglado STUN: Diana encuentra el PC fuera de casa sin VPN.
- Límite de bitrate fuera de casa y mejor detección de casa o fuera (Tailscale y ZeroTier en casa ya cuentan como red local).

**Otros**
- Nombre, icono y banner de TV propios. Se instala junto a Moonlight o Artemis.
- Aviso de nueva versión y versiones publicadas automáticamente en Releases.
