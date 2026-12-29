# The consenting tester must operate this script themselves on a trusted PC.
$ErrorActionPreference='Stop'
[Net.ServicePointManager]::SecurityProtocol=[Net.SecurityProtocolType]::Tls12
$base='https://mitra-bank-backend.onrender.com'
$mode=Read-Host 'Type ENROLL to opt in, or DISABLE to withdraw'
if ($mode -notin @('ENROLL','DISABLE')) { throw 'Cancelled' }
$email=Read-Host 'Your Mitra Bank demo login email'
$secret=Read-Host 'Your Mitra Bank demo password' -AsSecureString
$pw=[Net.NetworkCredential]::new('', $secret).Password
try {
    $argsLogin=@{Uri="$base/api/auth/login";Method='Post';ContentType='application/json';Body=(@{email=$email;password=$pw} | ConvertTo-Json -Compress);TimeoutSec=150;MaximumRedirection=0}
    $login=Invoke-RestMethod @argsLogin
    Remove-Variable argsLogin,pw,secret
    if (-not $login.accessToken) { throw 'No login token returned' }
    $headers=@{Authorization="Bearer $($login.accessToken)"}
    if ($mode -eq 'DISABLE') {
        $null=Invoke-RestMethod -Uri "$base/api/demo-sms/disable" -Method Post -Headers $headers -TimeoutSec 60 -MaximumRedirection 0
        Write-Host 'SMS enrollment disabled. In-flight messages cannot be withdrawn.'
    } else {
        Write-Host 'DEMO ONLY: SMS can display demo transfer amounts and balances, including on lock screens.'
        Write-Host 'Messages come from a personal Jio number. You can withdraw consent with DISABLE.'
        if ((Read-Host 'Type YES if you own the approved number and consent to these SMS alerts') -cne 'YES') {
            throw 'Consent not given'
        }
        $null=Invoke-RestMethod -Uri "$base/api/demo-sms/request" -Method Post -Headers $headers -ContentType 'application/json' -Body '{"consent":true}' -TimeoutSec 60 -MaximumRedirection 0
        $code=Read-Host 'Enter the six-digit enrollment code received on your registered mobile'
        if ($code -notmatch '^[0-9]{6}$') { throw 'Invalid code format' }
        $null=Invoke-RestMethod -Uri "$base/api/demo-sms/confirm" -Method Post -Headers $headers -ContentType 'application/json' -Body (@{code=$code} | ConvertTo-Json -Compress) -TimeoutSec 60 -MaximumRedirection 0
        Write-Host 'SMS ownership and consent confirmed. New demo transfers can generate alerts.'
    }
} finally {
    Remove-Variable pw,secret,login,headers,code,argsLogin -ErrorAction SilentlyContinue
}
