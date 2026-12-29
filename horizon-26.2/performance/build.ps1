[CmdletBinding()]
param(
    [string]$Mc = "$env:APPDATA\.minecraft",
    [string]$Jdk = "C:\Program Files\Java\jdk-25",
    [switch]$Test
)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
$jdkBin = Join-Path (Resolve-Path -LiteralPath $Jdk).Path 'bin'
$mcRoot = (Resolve-Path -LiteralPath $Mc).Path
$out = Join-Path $root 'build'
$lib = Join-Path $out 'deps'
New-Item -ItemType Directory -Force -Path $out,$lib | Out-Null
$dependencies = Get-Content -LiteralPath (Join-Path $root 'libraries.txt') | ForEach-Object {Join-Path $mcRoot $_}
$loader = $dependencies | Where-Object {$_ -match 'fabric-loader-0\.19\.5\.jar$'} | Select-Object -First 1
$renderer = Join-Path $mcRoot 'mods\Caustica-Horizon-26.2-fabric-3.2.0-alpha.9-local.jar'
$c2me = Join-Path $mcRoot 'mods\c2me-fabric-opts-accel-opencl-mc26.2-0.4.2-alpha.0.73.jar'
$voxy = Join-Path $mcRoot 'mods\voxy-0.2.19-beta.jar'
$seed = Join-Path $mcRoot 'mods\Voxy SeedGen 0.3.1 26.2 Fabric.jar'
foreach ($file in @($loader,$c2me,$voxy,$seed)) {
    if (!(Test-Path -LiteralPath $file -PathType Leaf)) { throw "Missing input $file" }
}
if ($Test -and !(Test-Path -LiteralPath $renderer -PathType Leaf)) { throw "Missing test renderer $renderer" }

Add-Type -AssemblyName System.IO.Compression.FileSystem
function Copy-BundledLibrary([string]$Archive, [string]$MatchName, [string]$Filename) {
    $z = [IO.Compression.ZipFile]::OpenRead($Archive)
    try {
        $entry = $z.Entries | Where-Object { $_.FullName -match $MatchName } | Select-Object -First 1
        if (!$entry) { throw "No $MatchName in $Archive" }
        [IO.Compression.ZipFileExtensions]::ExtractToFile($entry,(Join-Path $lib $Filename),$true)
    } finally { $z.Dispose() }
}
Copy-BundledLibrary $loader 'META-INF/jars/mixinextras-fabric.*\.jar$' 'extras.jar'
Copy-BundledLibrary $c2me 'META-INF/jars/lwjgl-opencl-.*\.jar$' 'opencl.jar'
$cp = ($dependencies -join ';') + ";$lib\extras.jar;$lib\opencl.jar;$c2me;$voxy;$seed"

function Invoke-BuildTool([string]$Tool, [string[]]$Arguments) {
    & (Join-Path $jdkBin "$Tool.exe") @Arguments
    if ($LASTEXITCODE) {throw "$Tool exited with $LASTEXITCODE"}
}

$modules = [ordered]@{
    'horizon-ser' = 'horizon-ser-0.1.0+26.2.jar'
    'horizon-streaming' = 'horizon-streaming-0.1.1+26.2.jar'
    'terrain-climate' = 'terrain-climate-0.1.0+26.2.jar'
    'voxy-lod-opencl' = 'voxy-lod-opencl-0.1.0+26.2.jar'
}
$run = Join-Path $out ([guid]::NewGuid().ToString('N'))
foreach ($name in $modules.Keys) {
    $module = Join-Path $root $name
    $classes = Join-Path $run "$name\classes"
    $tests = Join-Path $run "$name\tests"
    $jar = Join-Path $out $modules[$name]
    New-Item -ItemType Directory -Force -Path $classes,$tests | Out-Null
    $java = (Get-ChildItem -LiteralPath "$module\src" -File -Filter '*.java').FullName
    Invoke-BuildTool 'javac' (@('-encoding','UTF-8','-proc:none','-classpath',$cp,'-d',$classes) + @($java))
    Invoke-BuildTool 'jar' @('cf',$jar,'-C',$classes,'.','-C',"$module\resources",'.')
    if ($Test -and (Test-Path -LiteralPath "$module\tests")) {
        $check = (Get-ChildItem -LiteralPath "$module\tests" -File -Filter '*.java').FullName
        Invoke-BuildTool 'javac' (@('-encoding','UTF-8','-proc:none','-classpath',"$cp;$jar",'-d',$tests) + @($check))
        $testCp = "$cp;$jar;$tests"
        switch ($name) {
            'horizon-ser' {
                Invoke-BuildTool 'java' @('-cp',$testCp,'Check','skip')
                Invoke-BuildTool 'java' @('-cp',"$testCp;$renderer",'Check')
            }
            'horizon-streaming' {
                Invoke-BuildTool 'java' @('-cp',$testCp,'Check','false')
                Invoke-BuildTool 'java' @('-cp',"$testCp;$renderer",'Check','true')
                Invoke-BuildTool 'java' @('-Dhorizon.streaming.original=true','-cp',"$testCp;$renderer",'Check','false')
            }
            'voxy-lod-opencl' {
                Invoke-BuildTool 'java' @('--enable-native-access=ALL-UNNAMED','-ea','-cp',$testCp,'dev.keyrin.voxy.DeviceTest')
            }
        }
    }
    Get-FileHash -LiteralPath $jar -Algorithm SHA256
}
