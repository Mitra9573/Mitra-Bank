# Run in Windows PowerShell from the Mitra-Bank project folder.
# This saves only new Gmail credentials in the existing Windows DPAPI secret directory.
# Paste actual new values at the prompts; do NOT type them into command history.
$ErrorActionPreference = 'Stop'
$secretDir = Join-Path $env:LOCALAPPDATA 'MitraBank\local-secrets'
New-Item -ItemType Directory -Path $secretDir -Force | Out-Null

foreach ($name in @('GMAIL_CLIENT_ID', 'GMAIL_CLIENT_SECRET', 'GMAIL_REFRESH_TOKEN')) {
    $secure = Read-Host "Paste $name" -AsSecureString
    if ($secure.Length -eq 0) { throw "$name must not be blank" }
    $credential = [System.Management.Automation.PSCredential]::new($name, $secure)
    $credential | Export-Clixml -Path (Join-Path $secretDir "$name.xml")
    Write-Host "$name saved"
}
Remove-Variable secure, credential -ErrorAction SilentlyContinue
