# Panel privado de Lunimbo: junta las descargas, las estadísticas anónimas y los informes en una
# página local y la abre en el navegador. Uso y configuración: README.md de esta carpeta.
#
# Aquí solo se descarga; las cuentas y el dibujo los hace plantilla.html. El token de los informes
# se lee de un archivo de este PC y solo se envía al Worker. La página generada (panel.html) lleva
# el texto de los informes: no se sube a ningún sitio.
param([switch]$NoAbrir)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12

$repo = 'elestopa/moonlight-android'
$api = "https://api.github.com/repos/$repo"
$rama = "https://raw.githubusercontent.com/$repo/estadisticas/stats"
$worker = 'https://diana-stats.diana-app.workers.dev'
$maxInformes = 40

$datos = @{}
$errores = New-Object System.Collections.ArrayList
$utf8 = New-Object System.Text.UTF8Encoding($false)

function Leer($url, $cabeceras = @{}) {
    $r = Invoke-WebRequest -Uri $url -Headers $cabeceras -UseBasicParsing -TimeoutSec 30 -UserAgent 'panel'
    # Los bytes tal cual: Windows PowerShell adivina mal la codificación y rompe las tildes
    return $utf8.GetString($r.RawContentStream.ToArray())
}

function Guardar($nombre, [scriptblock]$leer) {
    Write-Host "  $nombre..."
    try { $datos[$nombre] = [string](& $leer) }
    catch { [void]$errores.Add("${nombre}: $($_.Exception.Message)") }
}

function LeerToken {
    $config = Join-Path $PSScriptRoot 'panel.config.json'
    if (-not (Test-Path $config)) { throw 'falta panel.config.json (ver README.md)' }
    $archivo = ([IO.File]::ReadAllText($config) | ConvertFrom-Json).tokenFile
    $texto = [IO.File]::ReadAllText($archivo)
    # Vale un archivo con solo el token o uno con una línea TESTER_TOKEN=...
    if ($texto -match '(?m)^\s*TESTER_TOKEN\s*[=:]\s*"?([^\s"]+)') { return $Matches[1] }
    if ($texto.Trim() -match '^\S+$') { return $texto.Trim() }
    throw 'el archivo del token no tiene el formato esperado'
}

Write-Host 'Leyendo datos de Lunimbo'
Guardar 'releases' { Leer "$api/releases?per_page=100" }
Guardar 'repo' { Leer $api }
Guardar 'prs' { Leer "$api/pulls?state=open&per_page=50" }
Guardar 'descargas' { Leer "$rama/descargas.json" }
Guardar 'trafico' { Leer "$rama/trafico.json" }
Guardar 'resumen' { Leer "$worker/v1/summary" }

# Las visitas al día solo las ve el dueño del repo: se piden con gh si está instalado y con sesión
if (Get-Command gh -ErrorAction SilentlyContinue) {
    Guardar 'visitas' {
        $ErrorActionPreference = 'Continue'
        $salida = gh api "repos/$repo/traffic/views" 2>$null
        if ($LASTEXITCODE -ne 0) { throw 'gh no pudo leerlas (¿sesión caducada? gh auth login)' }
        $salida -join "`n"
    }
}

Guardar 'propias' { Leer "$worker/v1/tester" @{ Authorization = "Bearer $(LeerToken)" } }

Guardar 'informes' {
    $cabeceras = @{ Authorization = "Bearer $(LeerToken)" }
    $lista = Leer "$worker/v1/reports" $cabeceras
    $textos = foreach ($i in @(($lista | ConvertFrom-Json).reports | Select-Object -First $maxInformes)) {
        Leer "$worker/v1/reports/$($i.code)" $cabeceras
    }
    '{"lista":' + $lista + ',"textos":[' + (@($textos) -join ',') + ']}'
}

$datos['errores'] = ConvertTo-Json @($errores) -Compress
if ($errores.Count -eq 0) { $datos['errores'] = '[]' }

# En base64 para que ningún texto de un informe pueda colarse como código en la página
$partes = foreach ($k in $datos.Keys) {
    '"' + $k + '":"' + [Convert]::ToBase64String($utf8.GetBytes($datos[$k])) + '"'
}
$plantilla = [IO.File]::ReadAllText((Join-Path $PSScriptRoot 'plantilla.html'), $utf8)
$pagina = $plantilla.Replace('/*DATOS*/{}', '{' + ($partes -join ',') + '}')
$salida = Join-Path $PSScriptRoot 'panel.html'
[IO.File]::WriteAllText($salida, $pagina, $utf8)

foreach ($e in $errores) { Write-Host "Aviso: $e" -ForegroundColor Yellow }
Write-Host "Listo: $salida"
if (-not $NoAbrir) { Start-Process $salida }
