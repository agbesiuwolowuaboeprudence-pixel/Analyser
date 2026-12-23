# Builds and runs the Java access checker (needs JDK 17+).
#   .\scripts\rbac.ps1 test [-v]                     run the tests (-v lists every test)
#   .\scripts\rbac.ps1 <policy-file> <command> ...   e.g. samples\scenarios.csv can ama approve grades_csm281
Set-Location (Join-Path $PSScriptRoot '..')
if (Test-Path build) { Remove-Item -Recurse -Force build }
New-Item -ItemType Directory -Force build\classes, build\test-classes | Out-Null
javac -d build\classes (Get-ChildItem src\java\rbac\*.java).FullName
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
if ($args.Count -gt 0 -and $args[0] -eq 'test') {
    javac -cp build\classes -d build\test-classes (Get-ChildItem tests\java\rbac\*.java).FullName
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    $rest = @($args | Select-Object -Skip 1)
    java -cp 'build\classes;build\test-classes' rbac.JavaTests @rest
} else {
    java -cp build\classes rbac.Main @args
}
exit $LASTEXITCODE
