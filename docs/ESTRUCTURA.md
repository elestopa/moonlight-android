# Cómo está organizado Lunimbo

Lunimbo es un fork en cadena: Moonlight → Artemis → DerFlacco → Lunimbo. Lo propio empieza después
del commit `815755526` (DerFlacco, 23-11-2025). Para ver qué es nuestro:

```
git diff --stat 815755526 HEAD                        # todo
git diff --name-only --diff-filter=A 815755526 HEAD   # solo ficheros nuevos
```

## Carpetas

| Carpeta | Qué hay | Origen |
| --- | --- | --- |
| `app/src/main/java/com/limelight/` | La app | Heredado, salvo `lunimbo/` y algunas clases más (tablas de abajo) |
| `app/src/main/jni/` | Protocolo de streaming, OpenSSL y Opus | Heredado; `moonlight-common-c` es un submódulo |
| `app/src/main/res/values*/strings_*.xml` | Textos de Lunimbo, un fichero por tema | Nuestro |
| `app/src/main/res/values*/strings.xml` | Textos heredados y algunos nuestros | Mixto |
| `app/src/test/` | Pruebas automáticas, sin aparato | Mixto; guía en `android_test_setup.md` |
| `stats-server/` | Worker que recibe estadísticas e informes | Nuestro |
| `tools/` | Vídeos de prueba y panel de datos | Nuestro |
| `.github/` | Compilar, probar, publicar y recuento de descargas | Nuestro casi todo |
| `LuaScripts/`, `appveyor.yml`, `decoder-errata.txt` | Sin uso en Lunimbo | Heredado: dejarlo |

## Clases de Lunimbo

Lo propio está en `com.limelight.lunimbo`, por temas. Lo nuevo va ahí.

| Paquete | Clases |
| --- | --- |
| `lunimbo.update`: actualizar y traspaso desde Diana | `SelfUpdater`, `UpdateChecker`, `WhatsNew`, `PackageMigration` |
| `lunimbo.stats`: estadísticas e informes | `SessionStats`, `SessionVerdict`, `SessionNotices`, `SessionDiagnosis`, `SessionDiagnosisDialog`, `GoodSettings`, `EndedSession`, `AnonymousStats`, `OnePerRefreshUse`, `DeviceReport`, `ReportSender`, `CrashLog` |
| `lunimbo.video`: ritmo y medida del vídeo | `StreamMeter`, `FrameFlow`, `DecoderLoad`, `DecodeHints`, `EnqueueTimes`, `RttVariation`, `DeliveryStats`, `ShownFps`, `ScreenHz`, `ScreenTime`, `VsyncClock`, `VsyncPresentPolicy`, `EvenSteps`, `OneFramePerRefresh`, `SharedRefreshes`, `ArrivalLog`, `PresentLog`, `CaptureTiming`, `InputBufferSize`, `SurfaceFrameRate`, `Uhd4kMode`, `NetRate` |
| `lunimbo.setup`: tipo de aparato, primeros ajustes, guía y copias | `DeviceSetup`, `FirstSteps`, `NewPcHelp`, `SimpleSettings`, `DeviceClass`, `OptimizedPresets`, `OptimizedPresetsDialog`, `SettingsBackup`, `FilePicker` |
| `lunimbo.session`: durante la partida | `AutoReconnect`, `ReconnectPolicy`, `IdleDisconnect`, `StreamModeGuard`, `StreamWindow`, `TclGameMode`, `ConnectionErrorText`, `GameProfiles`, `PcSuspend`, `DeviceState`, `RumbleStrength`, `TclOverlayFreeze` |
| `lunimbo.net`: medir la red y ayuda para conectar | `NetCheck`, `NetCheckDialog`, `ConnectCheck`, `ConnectHelpDialog` |
| `lunimbo.ui`: interfaz | `TvFocus`, `ShortcutsHelp`, `MiracastNotice`, `TvPictureNotice`, `PerfOverlayText`, `PerfOverlayStats`, `HomeScreenGames` |

Estas también son nuestras, pero se quedan donde estaban:

| Paquete | Clases | Por qué |
| --- | --- | --- |
| `utils` | `UpdateCheckJob`, `UpdateInstallReceiver`, `MigrationProvider`, `HomeScreenBootReceiver` | Android las busca por su nombre, también durante una actualización |
| `preferences` | `CodecTestActivity`, `FullRangeTestActivity`, `CheckUpdatePreference` | Están nombradas en el manifiesto o en los XML |
| `preferences` | `CodecBenchmark`, `DeviceAdvice`, `ScreenRateMeter` | Son partes internas de `CodecTestActivity` |
| `binding.audio` | `AudioOutputCapabilities` | Va con el audio heredado |

También hay código nuestro dentro de clases heredadas. Las que más: `MediaCodecDecoderRenderer`, `Game`,
`MediaCodecHelper`, `PreferenceConfiguration`, `StreamSettings`, `ControllerHandler` y `NvConnection`.

## Qué no se cambia

- **Paquete `com.limelight` y clases heredadas:** ni moverlas ni partirlas. Impediría traer cambios de Moonlight y Artemis.
- **Finales de línea:** cada fichero conserva los suyos (CRLF o LF). `.gitattributes` evita que git los convierta; el editor tampoco debe hacerlo.
- **Clases que Android busca por su nombre** (`AndroidManifest.xml`, `res/xml/preferences.xml`). Mover `UpdateInstallReceiver` o `UpdateCheckJob` podría cortar una actualización a medias.
- **Clases nombradas en `app/proguard-rules.pro`:** si se mueve una, hay que cambiar su regla.
- **Nombres de Diana aún en uso:** etiquetas `diana-N`, `diana.apk`, `diana-tv.apk` (el código 8141310 de Downloader), claves de ajustes `diana_*`, `"app":"diana"` en las copias de ajustes, el Worker y la clave de firma. Las versiones instaladas dependen de ellos.

## Cómo se trabaja

1. Rama desde `moonlight-noir` y PR en borrador. Cada PR compila la APK y ejecuta las pruebas.
2. Las novedades van en `## Próxima versión` de `CHANGELOG.es.md` y en su equivalente de `CHANGELOG.md`.
3. Para probar en aparatos: *Actions → Compilar APK → Run workflow* con `canal=pruebas`.
4. **Fusionar en `moonlight-noir` publica una Estable para todos.** Si no cambia la app, el mensaje de la fusión debe llevar `[skip ci]`.

Probar en el ordenador, con el SDK de Android instalado:

```
./gradlew :app:testNonRoot_gameDebugUnitTest
```

## Traer cambios de Moonlight o Artemis

Mejor traer commits sueltos (`git cherry-pick -x`) o fusionar en una rama aparte, nunca directamente en
`moonlight-noir`. Si un fichero choca entero, suele ser por los finales de línea: repetir con
`-X ignore-cr-at-eol` y comprobar que el fichero conserva los suyos.
