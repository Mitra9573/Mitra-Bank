# DEMO only. Keep laptop and Android on a trusted private Wi-Fi network.
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$backend = 'https://mitra-bank-backend.onrender.com'
$gateway = 'http://192.168.1.6:8080'
$sim = 2
$relaySecret = Read-Host 'Enter DEMO_SMS_RELAY_KEY from Render' -AsSecureString
$relayKey = [Net.NetworkCredential]::new('', $relaySecret).Password
if ($relayKey -notmatch '^[0-9A-Fa-f]{64}$') { throw 'Invalid relay key format' }
$userName = Read-Host 'SMSGate username'
$gatewaySecret = Read-Host 'SMSGate password' -AsSecureString
$gatewayPassword = [Net.NetworkCredential]::new('', $gatewaySecret).Password
$backendHandler = [Net.Http.HttpClientHandler]::new()
$backendHandler.AllowAutoRedirect = $false
$localHandler = [Net.Http.HttpClientHandler]::new()
$localHandler.AllowAutoRedirect = $false
$localHandler.UseProxy = $false
$remote = [Net.Http.HttpClient]::new($backendHandler)
$local = [Net.Http.HttpClient]::new($localHandler)
$remote.Timeout = [TimeSpan]::FromSeconds(150)
$local.Timeout = [TimeSpan]::FromSeconds(15)
$remote.DefaultRequestHeaders.Add('X-Demo-Sms-Key', $relayKey)
$basic = [Convert]::ToBase64String([Text.Encoding]::UTF8.GetBytes("${userName}:${gatewayPassword}"))
$local.DefaultRequestHeaders.Authorization = [Net.Http.Headers.AuthenticationHeaderValue]::new('Basic',$basic)
Remove-Variable gatewayPassword, basic, relayKey
function Call-Json($client, [string]$method, [string]$url, $body) {
    $req = [Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::new($method),$url)
    try {
        if ($null -ne $body) {
            $req.Content=[Net.Http.StringContent]::new(($body | ConvertTo-Json -Depth 5 -Compress),[Text.Encoding]::UTF8,'application/json')
        }
        $res=$client.SendAsync($req).GetAwaiter().GetResult()
        try {
            $status=[int]$res.StatusCode
            if ($status -lt 200 -or $status -ge 300) { throw "HTTP $status" }
            $raw=$res.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            if (-not [string]::IsNullOrWhiteSpace($raw)) { return ($raw | ConvertFrom-Json) }
            return $null
        } finally { $res.Dispose() }
    } finally { $req.Dispose() }
}
try {
    $null=Call-Json $local 'GET' "$gateway/messages?limit=1" $null
    Write-Host 'Local SMSGate authentication successful. Polling demo jobs. Ctrl+C to stop.'
    while ($true) {
        try {
            $job=Call-Json $remote 'POST' "$backend/api/internal/demo-sms/claim" @{}
        } catch {
            if ($_.Exception.Message -match 'HTTP (401|403|404)') { throw 'Relay authentication or feature configuration failed. Stop and check Render.' }
            Write-Warning 'Backend claim unavailable. No new SMS sent by this iteration.'
            Start-Sleep -Seconds 30
            continue
        }
        if ($null -eq $job) { Start-Sleep -Seconds 10; continue }
        $state='UNKNOWN'
        $providerId=$null
        try {
            # Validate shape and size before the only send attempt. Never resend after a timeout.
            if ($job.destination -notmatch '^\+91[0-9]{10}$' -or
                $job.body -notmatch '^Mitra Bank DEMO: [\x20-\x7e]+$' -or $job.body.Length -gt 160) {
                $state='FAILED'
            } else {
                $sent=Call-Json $local 'POST' "$gateway/message" @{
                    textMessage=@{text=$job.body}
                    phoneNumbers=@($job.destination)
                    simNumber=$sim
                }
                if ($sent.id -notmatch '^[A-Za-z0-9_-]{1,128}$') { throw 'Missing gateway message ID' }
                $providerId=[string]$sent.id
                $until=[DateTime]::UtcNow.AddSeconds(60)
                do {
                    Start-Sleep -Seconds 3
                    $info=Call-Json $local 'GET' "$gateway/message/$providerId" $null
                    $s=([string]$info.state).ToUpperInvariant()
                    if ($s -in @('SENT','DELIVERED','FAILED')) { $state=$s }
                    if ($s -in @('FAILED','DELIVERED','CANCELLED')) {
                        if ($s -eq 'CANCELLED') { $state='FAILED' }
                        break
                    }
                } while ([DateTime]::UtcNow -lt $until)
            }
        } catch {
            Write-Warning 'Local send/status unavailable. No resend will be attempted.'
        }
        try {
            $null=Call-Json $remote 'POST' "$backend/api/internal/demo-sms/result" @{
                id=$job.id; state=$state; providerId=$providerId
            }
            Write-Host "Job $($job.id): $state"
        } catch {
            Write-Warning 'Could not record result. Backend will mark a stale claim UNKNOWN; no resend.'
        }
        Remove-Variable job -ErrorAction SilentlyContinue
        Start-Sleep -Seconds 5
    }
} finally {
    $local.Dispose(); $remote.Dispose()
    Remove-Variable relaySecret,gatewaySecret -ErrorAction SilentlyContinue
}
