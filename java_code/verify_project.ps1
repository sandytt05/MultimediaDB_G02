# Run in Windows PowerShell from the java_code directory.
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    $maven = 'C:\Tools\apache-maven-3.10.1\bin'
    if (Test-Path (Join-Path $maven 'mvn.cmd')) { $env:Path = "$maven;$env:Path" }
}
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) { throw 'Maven not found. Set PATH to Maven bin directory.' }
if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\javac.exe")) {
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
} elseif (Test-Path 'C:\Program Files\Java\jdk-23\bin\javac.exe') {
    $env:JAVA_HOME = 'C:\Program Files\Java\jdk-23'
    $env:Path = "$env:JAVA_HOME\bin;$env:Path"
}
Write-Host '=== Build and unit tests ==='
& mvn clean test
if ($LASTEXITCODE -ne 0) { throw 'Maven tests failed.' }
$model = if (Test-Path '..\yolov8n_dynamic.onnx') { '..\yolov8n_dynamic.onnx' } elseif (Test-Path '..\yolov8n.onnx') { '..\yolov8n.onnx' } else { $null }
if (-not $model) {
    Write-Warning 'ONNX model not found. Run python export_yolo_dynamic.py, then re-run this script.'
    exit
}
$clean = '..\data\clean\car1.jpg'
if (-not (Test-Path $clean)) { Write-Warning 'car1.jpg not found; detection test skipped.'; exit }
Write-Host '=== Detect original image ==='
& mvn exec:java '-Dexec.mainClass=com.mdip.Main' "-Dexec.args=detect $model $clean"
if ($LASTEXITCODE -ne 0) { throw 'Detection command failed.' }
$pythonPoisoned = '..\data\poisoned\car1_clock_pgd_eps8.png'
if (Test-Path $pythonPoisoned) {
    Write-Host '=== Cross-check Python-generated poisoned image ==='
    & mvn exec:java '-Dexec.mainClass=com.mdip.Main' "-Dexec.args=detect $model $pythonPoisoned"
    if ($LASTEXITCODE -ne 0) { throw 'Cross-check detection failed.' }
}
Write-Host '=== Finished. This script does not establish Java PGD success. ==='
