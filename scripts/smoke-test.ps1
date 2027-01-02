# Smoke test of the running system through its public address. Needs an EMPTY or normal database; it creates new users.
# Usage:  powershell -ExecutionPolicy Bypass -File scripts\smoke-test.ps1
#         (optional)  -BaseUrl http://localhost:8084
# Prints PASS or FAIL per check. Exit code 0 only if every check passed.
param([string]$BaseUrl = "http://localhost:8084")

$ErrorActionPreference = "Stop"
$script:failures = 0
$stamp = Get-Date -Format "yyyyMMddHHmmss"
$password = "Passw0rd-smoke1"

function New-Session { New-Object Microsoft.PowerShell.Commands.WebRequestSession }

function Call {
    param([string]$Method, [string]$Path, $Session, $Body = $null)

    $params = @{
        Uri = "$BaseUrl$Path"
        Method = $Method
        WebSession = $Session
        UseBasicParsing = $true
    }

    if ($null -ne $Body) {
        $params.Body = ($Body | ConvertTo-Json -Depth 5)
        $params.ContentType = "application/json"
    }

    try {
        $r = Invoke-WebRequest @params
        $content = [string]$r.Content

        $json = $null

        if (-not [string]::IsNullOrWhiteSpace($content)) {
            try {
                $json = $content | ConvertFrom-Json
            }
            catch {
                $json = $null
            }
        }

        return [pscustomobject]@{
            Status = [int]$r.StatusCode
            Json = $json
            Text = $content
        }
    }
    catch {
        $status = 0

        if ($_.Exception.Response) {
            $status = [int]$_.Exception.Response.StatusCode
        }

        $text = ""

        if ($_.ErrorDetails -and $_.ErrorDetails.Message) {
            $text = [string]$_.ErrorDetails.Message
        }

        $json = $null

        if ($text) {
            try {
                $json = $text | ConvertFrom-Json
            }
            catch {
                $json = $null
            }
        }

        return [pscustomobject]@{
            Status = $status
            Json = $json
            Text = $text
        }
    }
}

function Check {
    param([string]$Name, [bool]$Condition, [string]$Detail = "")
    if ($Condition) { Write-Host "PASS  $Name" }
    else { Write-Host "FAIL  $Name   $Detail"; $script:failures++ }
}

function Register-And-Login {
    param([string]$Name, [string]$Email, [string]$Role, $Session)
    $reg = Call "POST" "/api/auth/register" $Session @{ fullName = $Name; email = $Email; password = $password; role = $Role }
    Check "register $Role $Email" ($reg.Status -eq 201) "status $($reg.Status): $($reg.Text)"
    $login = Call "POST" "/api/auth/login" $Session @{ email = $Email; password = $password }
    Check "login $Role $Email" ($login.Status -eq 200) "status $($login.Status): $($login.Text)"
}

Write-Host "Smoke test against $BaseUrl at $(Get-Date -Format s)"
$anon = New-Session
$donor = New-Session
$r1 = New-Session
$r2 = New-Session

# --- the system is up and serves the page ---
try {
    $health = Invoke-RestMethod -Uri "$BaseUrl/actuator/health" -Method GET
    Check "health is UP" ($health.status -eq "UP") "status: $($health.status)"
} catch {
    Check "health is UP" $false $_.Exception.Message
}
$page = Call "GET" "/" $anon
Check "web page is served without login" ($page.Status -eq 200 -and $page.Text -match 'id="root"') "status $($page.Status)"
$denied = Call "GET" "/api/donations" $anon
Check "data needs a login (401)" ($denied.Status -eq 401) "status $($denied.Status)"

# --- people ---
Register-And-Login "Smoke Donor" "donor-$stamp@example.com" "DONOR" $donor
Register-And-Login "Smoke Receiver One" "receiver1-$stamp@example.com" "RECEIVER" $r1
Register-And-Login "Smoke Receiver Two" "receiver2-$stamp@example.com" "RECEIVER" $r2

# --- listing ---
$cats = Call "GET" "/api/categories" $donor
$categoryId = @($cats.Json)[0].id
Check "categories are listed" ($cats.Status -eq 200 -and $null -ne $categoryId) "status $($cats.Status)"
$until = (Get-Date).ToUniversalTime().AddDays(1).ToString("yyyy-MM-ddTHH:mm:ssZ")
$listing = Call "POST" "/api/donations" $donor @{
    categoryId = $categoryId; title = "Smoke test bread"; quantity = 10; unit = "loaves"
    pickupAddress = "Via Roma 1"; availableUntil = $until; allergenInfo = "gluten"
}
Check "donor publishes a listing" ($listing.Status -eq 201 -and $listing.Json.status -eq "AVAILABLE") "status $($listing.Status): $($listing.Text)"
$listingId = $listing.Json.id

# --- requests ---
$q1 = Call "POST" "/api/donations/$listingId/requests" $r1 @{ message = "first" }
Check "receiver one requests" ($q1.Status -eq 201 -and $q1.Json.status -eq "PENDING") "status $($q1.Status): $($q1.Text)"
$q2 = Call "POST" "/api/donations/$listingId/requests" $r2 @{ message = "second" }
Check "receiver two requests" ($q2.Status -eq 201 -and $q2.Json.status -eq "PENDING") "status $($q2.Status): $($q2.Text)"
$again = Call "POST" "/api/donations/$listingId/requests" $r1 @{ message = "again" }
Check "same receiver cannot request twice (409)" ($again.Status -eq 409) "status $($again.Status)"
$seen = Call "GET" "/api/donations/$listingId/requests" $donor
Check "donor sees two pending requests" ($seen.Status -eq 200 -and @($seen.Json).Count -eq 2) "status $($seen.Status): $($seen.Text)"

# --- approval ---
$ok = Call "PATCH" "/api/requests/$($q1.Json.id)/approve" $donor
Check "donor approves request one" ($ok.Status -eq 200 -and $ok.Json.status -eq "APPROVED" -and $ok.Json.donationStatus -eq "RESERVED") "status $($ok.Status): $($ok.Text)"
$no = Call "PATCH" "/api/requests/$($q2.Json.id)/approve" $donor
Check "second approval is refused (409)" ($no.Status -eq 409) "status $($no.Status): $($no.Text)"

# --- what each receiver sees afterwards ---
$m1 = Call "GET" "/api/requests/mine" $r1
Check "receiver one: APPROVED with pickup address" ($m1.Status -eq 200 -and @($m1.Json)[0].status -eq "APPROVED" -and @($m1.Json)[0].pickupAddress -eq "Via Roma 1") "status $($m1.Status): $($m1.Text)"
$m2 = Call "GET" "/api/requests/mine" $r2
Check "receiver two: REJECTED without address" ($m2.Status -eq 200 -and @($m2.Json)[0].status -eq "REJECTED" -and -not @($m2.Json)[0].pickupAddress) "status $($m2.Status): $($m2.Text)"
$browse = Call "GET" "/api/donations?size=50" $r2
$stillListed = @($browse.Json.items | Where-Object { $_.id -eq $listingId }).Count
Check "reserved listing is no longer offered" ($browse.Status -eq 200 -and $stillListed -eq 0) "status $($browse.Status)"

Write-Host ""
if ($script:failures -eq 0) { Write-Host "ALL CHECKS PASSED"; exit 0 }
else { Write-Host "$($script:failures) CHECK(S) FAILED"; exit 1 }
