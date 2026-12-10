param([string]$DependencyRoot = $PSScriptRoot)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
foreach ($relative in @('build/classes', 'build/test-classes')) {
    $cleanTarget = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot $relative))
    $buildRoot = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot 'build')) + [IO.Path]::DirectorySeparatorChar
    if (!$cleanTarget.StartsWith($buildRoot, [StringComparison]::OrdinalIgnoreCase)) { throw 'Invalid build cleanup target' }
    if (Test-Path -LiteralPath $cleanTarget) { Remove-Item -LiteralPath $cleanTarget -Recurse -Force }
}
New-Item -ItemType Directory -Force work, build/classes, build/test-classes | Out-Null
$artifacts = @(
    'org/mockito/mockito-core/5.23.0/mockito-core-5.23.0.jar',
    'net/bytebuddy/byte-buddy/1.17.8/byte-buddy-1.17.8.jar',
    'net/bytebuddy/byte-buddy-agent/1.17.8/byte-buddy-agent-1.17.8.jar',
    'org/objenesis/objenesis/3.3/objenesis-3.3.jar'
)
foreach ($artifact in $artifacts) {
    $target = Join-Path work ($artifact.Split('/')[-1])
    if (!(Test-Path $target)) {
        Invoke-WebRequest ('https://repo.maven.apache.org/maven2/' + $artifact) -OutFile $target
    }
}
# Use the API's 1.21 baseline for isolated Mockito execution: modern Paper's
# InventoryType static initialization requires a running server registry.
# Production sources are always compiled against the staged Paper API first.
if (!(Test-Path work/spigot-api-test.jar)) {
    $url = 'https://hub.spigotmc.org/nexus/content/repositories/snapshots/org/spigotmc/spigot-api/1.21-R0.1-SNAPSHOT'
    [xml]$metadata = (Invoke-WebRequest "$url/maven-metadata.xml").Content
    $version = ($metadata.metadata.versioning.snapshotVersions.snapshotVersion |
        Where-Object { $_.extension -eq 'jar' -and !$_.classifier } | Select-Object -First 1).value
    Invoke-WebRequest "$url/spigot-api-$version.jar" -OutFile work/spigot-api-test.jar
}
$productionJars = Get-ChildItem (Join-Path $DependencyRoot libs),(Join-Path $DependencyRoot libraries) -Recurse -Filter *.jar
$productionCp = $productionJars.FullName -join ';'
$sourcePaths = (Get-ChildItem src/main/java -Recurse -Filter *.java).FullName
$compileArgs = @('--release','21','-cp',('"' + $productionCp.Replace('\','/') + '"'),'-d','build/classes') +
    ($sourcePaths | ForEach-Object { '"' + $_.Replace('\','/') + '"' })
[IO.File]::WriteAllLines((Join-Path $PWD work/compile.args), $compileArgs)
javac '@work/compile.args'
if ($LASTEXITCODE -ne 0) { throw 'Production compilation failed' }
$testCp = 'build/classes;' + $productionCp + ';' + ((Get-ChildItem work -Filter *.jar).FullName -join ';')
javac --release 21 -cp $testCp -d build/test-classes (Get-ChildItem src/test/java -Recurse -Filter *.java).FullName
if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed' }
java '-Dnet.bytebuddy.experimental=true' '-XX:+EnableDynamicAgentLoading' -cp ('work/spigot-api-test.jar;build/test-classes;' + $testCp) ExternalStorageRegression
if ($LASTEXITCODE -ne 0) { throw 'Regression checks failed' }
java '-Dnet.bytebuddy.experimental=true' '-XX:+EnableDynamicAgentLoading' -cp ('work/spigot-api-test.jar;build/test-classes;' + $testCp) EffectPurchaseRegression
if ($LASTEXITCODE -ne 0) { throw 'Effect purchase checks failed' }
