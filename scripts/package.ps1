# Builds the submission ZIP required by brief Section C2, after checking that every item is there.
#   .\scripts\package.ps1 <StudentID>        e.g. .\scripts\package.ps1 20912345
# Writes git-log.txt, then dist\PP2026_<StudentID>_P36.zip. Nothing is built if an item is missing.
param([string]$StudentID)
$root = Split-Path $PSScriptRoot -Parent
Push-Location $root
try {
    if ($StudentID -notmatch '^[A-Za-z0-9]+$') { Write-Host 'Usage: .\scripts\package.ps1 <StudentID>   (letters and digits only)'; exit 1 }
    git log --stat | Out-File -Encoding utf8 git-log.txt
    if ($LASTEXITCODE -ne 0) { Write-Host 'STOPPED: git log failed; run this inside the repository.'; exit 1 }

    $images = @(Get-ChildItem screenshots -Include *.png, *.jpg -Recurse -ErrorAction SilentlyContinue).Count
    $checks = [ordered]@{
        'src/ with the Prolog modules and the Java checker' = (Test-Path src\prolog\main.pl) -and (Test-Path src\java\rbac)
        'README.md'                                         = Test-Path README.md
        'samples/ with inputs and recorded outputs'         = (Test-Path samples\scenarios.csv) -and (Test-Path samples\expected-output.txt)
        'tests/ and tests/TEST_RESULTS.md'                  = (Test-Path tests\prolog) -and (Test-Path tests\TEST_RESULTS.md)
        'screenshots/ with at least 5 images'               = $images -ge 5
        'report/report.pdf'                                 = Test-Path report\report.pdf
        'DECLARATION.md with every Member filled in'        = (Test-Path DECLARATION.md) -and -not (Select-String -Path DECLARATION.md -SimpleMatch '(fill in)' -Quiet)
        'git-log.txt'                                       = (Test-Path git-log.txt) -and ((Get-Item git-log.txt).Length -gt 0)
    }
    Write-Host 'Checking the submission (brief C2):'
    $missing = 0
    foreach ($c in $checks.GetEnumerator()) {
        if ($c.Value) { Write-Host "  [ok]      $($c.Key)" } else { Write-Host "  [MISSING] $($c.Key)" -ForegroundColor Red; $missing++ }
    }
    if ($missing -gt 0) { Write-Host "STOPPED: $missing item(s) missing; no ZIP was built." -ForegroundColor Red; exit 1 }

    $name = "PP2026_${StudentID}_P36"
    $stage = Join-Path 'dist' $name
    if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
    if (Test-Path "dist\$name.zip") { Remove-Item -Force "dist\$name.zip" }
    # Only files tracked by Git, plus the generated log and the report: no build output or large test data.
    foreach ($f in (git ls-files)) {
        $dest = Join-Path $stage $f
        New-Item -ItemType Directory -Force -Path (Split-Path $dest) | Out-Null
        Copy-Item -Force $f $dest
    }
    Copy-Item git-log.txt $stage
    New-Item -ItemType Directory -Force -Path (Join-Path $stage 'report') | Out-Null
    Copy-Item report\report.pdf (Join-Path $stage 'report')
    Compress-Archive -Path (Join-Path $stage '*') -DestinationPath "dist\$name.zip"
    Remove-Item -Recurse -Force $stage
    Write-Host "Built dist\$name.zip" -ForegroundColor Green
} finally {
    Pop-Location
}
