# Panel privado de Lunimbo

Doble clic en `Panel Lunimbo.cmd` (Windows): lee los datos del momento, crea `panel.html` en esta
carpeta y lo abre en el navegador. No usa Claude ni ningún servicio de pago.

Enseña las descargas (también las de releases borradas), las instalaciones activas, las partidas
anónimas por aparato, los informes con su texto, las visitas a GitHub y los PR abiertos.

## Preparación (una vez)

Para leer los informes hace falta el `TESTER_TOKEN` del Worker. Crea `panel.config.json` aquí con la
ruta del archivo que lo contiene (solo el token, o una línea `TESTER_TOKEN=...`):

```json
{ "tokenFile": "C:\\ruta\\al\\archivo.txt" }
```

Sin ese archivo funciona todo menos los informes. Las visitas al día necesitan `gh` con la sesión
del dueño del repo; si no, salen las guardadas en la rama `estadisticas`.

`panel.html` lleva el texto de los informes: no lo subas ni lo compartas. Git ya lo ignora.
