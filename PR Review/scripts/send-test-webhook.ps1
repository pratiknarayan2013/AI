<#
    Sends a sample GitHub "pull_request" webhook payload to a locally running
    instance of the PR Review Assistant, computing the correct
    X-Hub-Signature-256 HMAC header so GitHubSignatureVerifier accepts it.

    Usage:
        # Make sure the app is running with GITHUB_WEBHOOK_SECRET=test-secret
        ./scripts/send-test-webhook.ps1

        # Or point at a different URL / secret / payload file
        ./scripts/send-test-webhook.ps1 -Url http://localhost:8080/webhooks/github -Secret test-secret -PayloadFile ./scripts/sample-pull-request-opened.json
#>
param(
    [string]$Url = "http://localhost:8080/webhooks/github",
    [string]$Secret = "test-secret",
    [string]$PayloadFile = "$PSScriptRoot/sample-pull-request-opened.json",
    [string]$EventType = "pull_request"
)

$body = Get-Content -Raw -Path $PayloadFile

$hmac = New-Object System.Security.Cryptography.HMACSHA256
$hmac.Key = [System.Text.Encoding]::UTF8.GetBytes($Secret)
$hash = $hmac.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($body))
$signature = "sha256=" + (($hash | ForEach-Object { $_.ToString("x2") }) -join "")

Write-Host "POST $Url"
Write-Host "X-Hub-Signature-256: $signature"

$response = Invoke-WebRequest -Uri $Url -Method Post `
    -Headers @{
        "X-GitHub-Event"        = $EventType
        "X-Hub-Signature-256"   = $signature
        "Content-Type"          = "application/json"
    } `
    -Body $body `
    -UseBasicParsing

Write-Host "Status: $($response.StatusCode)"
Write-Host $response.Content

