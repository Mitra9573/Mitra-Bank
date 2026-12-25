# Run in Windows PowerShell from the Mitra-Bank project root.
# Restore the encrypted secrets from your previous setup; no passwords are displayed.
$ErrorActionPreference = 'Stop'
$secretDir = Join-Path $env:LOCALAPPDATA 'MitraBank\local-secrets'
$required = @('DB_PASSWORD', 'JWT_SECRET', 'OTP_HMAC_SECRET',
              'REGISTRATION_OTP_SECRET', 'GMAIL_CLIENT_ID',
              'GMAIL_CLIENT_SECRET', 'GMAIL_REFRESH_TOKEN')
foreach ($name in $required) {
    $file = Join-Path $secretDir "$name.xml"
    if (Test-Path $file) {
        $credential = Import-Clixml -Path $file
        Set-Item -Path "Env:$name" -Value $credential.GetNetworkCredential().Password
    }
    if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($name))) {
        throw "$name is missing. Restore your existing value in this PowerShell session; do not regenerate existing OTP/JWT keys unnecessarily."
    }
    Write-Host "$name configured"
}
# Retain an existing email verification key if your installation has one.
$file = Join-Path $secretDir 'EMAIL_VERIFICATION_SECRET.xml'
if (Test-Path $file) {
    $credential = Import-Clixml -Path $file
    $env:EMAIL_VERIFICATION_SECRET = $credential.GetNetworkCredential().Password
}
Remove-Variable credential -ErrorAction SilentlyContinue

$env:DB_URL = 'jdbc:postgresql://localhost:5432/banking_db'
$env:DB_USERNAME = 'postgres'
$env:NOTIFICATIONS_ENABLED = 'true'
$env:NOTIFICATIONS_MODE = 'real'
$env:NOTIFICATIONS_TRANSPORT = 'database'
$env:NOTIFICATION_EMAIL_ENABLED = 'true'
$env:NOTIFICATION_SMS_ENABLED = 'false'
$env:NOTIFICATION_EMAIL_PROVIDER = 'gmail'
$env:GMAIL_FROM = 'vamsimitra0617@gmail.com'
$env:REGISTRATION_OTP_ENABLED = 'true'
# Keep EMAIL_VERIFICATION_ENABLED as already configured in this session.
# Optional: set it to true using your previously configured verification secret.
# Preserve all other environment variables and start Maven in this same process.
mvn spring-boot:run
