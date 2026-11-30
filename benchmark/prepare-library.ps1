[CmdletBinding()]
param(
    [Parameter(Mandatory)]
    [string] $Adb,

    [Parameter(Mandatory)]
    [ValidatePattern('^[A-Za-z0-9._:-]+$')]
    [string] $Serial,

    [Parameter(Mandatory)]
    [string] $Clip,

    [ValidateSet(0, 5000, 10000)]
    [int] $Count = 0
)

$ErrorActionPreference = 'Stop'
$sample = Get-Item -LiteralPath $Clip
$format = $sample.Extension.TrimStart('.').ToLowerInvariant()
if ($sample.PSIsContainer -or $format -notin @('mp4', 'webm') -or $sample.Length -lt 200000) {
    throw 'Use um MP4 ou WebM sintético de pelo menos 200 kB e três segundos.'
}
if ((& $Adb -s $Serial get-state) -ne 'device' -or $LASTEXITCODE) {
    throw 'O dispositivo de teste não está autorizado ou conectado.'
}

$deviceRoot = '/sdcard/Movies/_teste_player'
$deviceDirectory = $deviceRoot
$sampleName = "RCM_BENCH_PLAY.$format"
if ($Count -gt 0) {
    $deviceDirectory = "$deviceRoot/RCM_BENCHMARK_$Count"
    $sampleName = "RCM_BENCH_00001.$format"
    $space = '{0:N2}' -f ($sample.Length * $Count / 1GB)
    Write-Host "A biblioteca de teste pode ocupar até $space GiB no dispositivo."
}
$video = "$deviceDirectory/$sampleName"

& $Adb -s $Serial shell "mkdir -p '$deviceDirectory'"
if ($LASTEXITCODE) { throw 'Não foi possível criar a pasta de teste.' }

$localHash = (Get-FileHash -Algorithm SHA256 -LiteralPath $sample.FullName).Hash.ToLowerInvariant()
$existing = & $Adb -s $Serial shell "if [ -f '$video' ]; then sha256sum '$video'; fi"
if ($LASTEXITCODE) { throw 'Falha ao verificar a amostra no dispositivo.' }
if ($existing) {
    if ($existing -notmatch "^$localHash\s") { throw 'Já existe uma amostra com dados diferentes nesse caminho.' }
} else {
    & $Adb -s $Serial push $sample.FullName $video
    if ($LASTEXITCODE) { throw 'Falha ao enviar a amostra sintética.' }
}

& $Adb -s $Serial shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d "file://$video"
if ($LASTEXITCODE) { throw 'Não foi possível solicitar a indexação da amostra de reprodução.' }

if ($Count -gt 0) {
    $copy = @'
set -eu
root=/sdcard/Movies/_teste_player
format=__FORMAT__
count=__COUNT__
folder=$root/RCM_BENCHMARK_$count
source=$folder/RCM_BENCH_00001.$format
i=2
while [ "$i" -le "$count" ]; do
    entry=$(printf 'RCM_BENCH_%05d.%s' "$i" "$format")
    path=$folder/$entry
    if [ ! -e "$path" ]; then
        cp "$source" "$path"
    fi
    i=$((i + 1))
done
'@
    $copy = $copy.Replace('__FORMAT__', $format).Replace('__COUNT__', "$Count").Replace([string][char]13, '')
    & $Adb -s $Serial shell $copy
    if ($LASTEXITCODE) { throw 'Falha ao copiar a biblioteca sintética.' }
    Write-Host "Se o MediaStore ainda não tiver indexado todos os vídeos, adicione a pasta RCM_BENCHMARK_$Count pelo seletor do app."
} else {
    Write-Host "Argumento de teste para reprodução: rcmBenchmarkVideo=$format"
}
