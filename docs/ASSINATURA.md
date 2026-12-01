# Assinatura e instalação por APK

O build debug usa o pacote `com.rcm.player.debug` e a chave de depuração do Android. O build release usa `com.rcm.player`. Para atualizar por sideload, o Android exige a mesma identidade de pacote e o mesmo certificado de assinatura.

## Assinar o release

Gere o release com `gradlew assembleRelease`. O APK de entrada fica em `app/build/outputs/apk/release/app-release-unsigned.apk`. O R8 e a redução de recursos são aplicados nessa variante. Com as ferramentas do SDK no PATH, use o PowerShell na conta do Windows que criou a chave local.

```powershell
zipalign -c -P 16 4 app/build/outputs/apk/release/app-release-unsigned.apk
if ($LASTEXITCODE -ne 0) { throw 'O APK precisa ser alinhado antes da assinatura.' }
$rcmSigning = Join-Path $env:LOCALAPPDATA 'RCM Player\signing'
$rcmPassword = Get-Content (Join-Path $rcmSigning 'rcm-player-release.dpapi') -Raw | ConvertTo-SecureString
$env:RCM_PLAYER_SIGNING_SECRET = [System.Net.NetworkCredential]::new('', $rcmPassword).Password
try {
    apksigner sign --ks (Join-Path $rcmSigning 'rcm-player-release.p12') --ks-key-alias rcm-player --ks-pass env:RCM_PLAYER_SIGNING_SECRET --out rcm-player-release.apk app/build/outputs/apk/release/app-release-unsigned.apk
    if ($LASTEXITCODE -ne 0) { throw 'Falha ao assinar o APK.' }
} finally {
    $env:RCM_PLAYER_SIGNING_SECRET = $null
}
apksigner verify --verbose --print-certs rcm-player-release.apk
if ($LASTEXITCODE -ne 0) { throw 'Falha ao verificar a assinatura.' }
adb install -r rcm-player-release.apk
```

Em outro sistema, use o keystore portátil e digite a senha solicitada pelo `apksigner`. Guarde o APK assinado para distribuição junto com sua versão e hash SHA-256. Alterar o APK após a assinatura invalida a verificação. [Assinatura no Android](https://developer.android.com/studio/publish/app-signing) · [apksigner](https://developer.android.com/tools/apksigner)

## Guardar a chave

A chave local da fase 4 é um arquivo PKCS#12, com alias `rcm-player`. No computador onde foi gerada, o keystore e a senha protegida pelo Windows estão em `%LOCALAPPDATA%\RCM Player\signing`, fora do repositório. O arquivo `.dpapi` só deve ser recuperado na conta do Windows que o gravou.

Faça uma cópia portátil do keystore em mídia privada ou cofre cifrado antes de trocar de computador ou reinstalar o Windows. No PowerShell da conta que criou a chave, execute o bloco abaixo. Digite o caminho de um arquivo novo no local de backup e guarde a senha escolhida no seu gerenciador de senhas.

```powershell
$rcmSigning = Join-Path $env:LOCALAPPDATA 'RCM Player\signing'
$destination = Read-Host 'Caminho completo para o novo arquivo .p12'
if ((Test-Path -LiteralPath $destination) -or [IO.Path]::GetExtension($destination) -ne '.p12') {
    throw 'Escolha um arquivo .p12 novo.'
}
$sourcePassword = Get-Content (Join-Path $rcmSigning 'rcm-player-release.dpapi') -Raw | ConvertTo-SecureString
$backupPassword = Read-Host 'Nova senha da cópia portátil' -AsSecureString
$env:RCM_PLAYER_SIGNING_SECRET = [System.Net.NetworkCredential]::new('', $sourcePassword).Password
$env:RCM_PLAYER_BACKUP_SECRET = [System.Net.NetworkCredential]::new('', $backupPassword).Password
try {
    keytool -importkeystore -srckeystore (Join-Path $rcmSigning 'rcm-player-release.p12') -srcstorepass:env RCM_PLAYER_SIGNING_SECRET -srcalias rcm-player -destkeystore $destination -deststoretype PKCS12 -deststorepass:env RCM_PLAYER_BACKUP_SECRET -destkeypass:env RCM_PLAYER_BACKUP_SECRET
    if ($LASTEXITCODE -ne 0) { throw 'Falha ao copiar a chave.' }
    keytool -list -keystore $destination -storepass:env RCM_PLAYER_BACKUP_SECRET -alias rcm-player
} finally {
    $env:RCM_PLAYER_SIGNING_SECRET = $null
    $env:RCM_PLAYER_BACKUP_SECRET = $null
}
```

Confira que o SHA-256 do certificado corresponde ao release. A cópia do arquivo `.dpapi` serve para o mesmo ambiente Windows. A cópia portátil e sua senha permitem assinar em outro computador.

Guarde o keystore e a senha em locais protegidos e separados do repositório. A perda da chave impede que uma nova compilação atualize os APKs instalados com o certificado original.

**— RcM**
