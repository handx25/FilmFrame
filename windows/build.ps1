$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
New-Item -ItemType Directory -Force -Path (Join-Path $root 'build') | Out-Null
$framework = 'C:\Windows\Microsoft.NET\Framework64\v4.0.30319'
$refs = @('System.dll','System.Core.dll','System.Xml.dll','System.Drawing.dll','System.Windows.Forms.dll','WPF\WindowsBase.dll','WPF\PresentationCore.dll','WPF\PresentationFramework.dll','System.Xaml.dll')
$arguments = @('/nologo','/target:winexe','/platform:x64','/optimize+','/codepage:65001',('/win32icon:' + (Join-Path $root 'assets\FilmFrame.ico')),('/out:' + (Join-Path $root 'build\FilmFrame-1.3.0_win.exe')),('/win32manifest:' + (Join-Path $root 'app.manifest')))
foreach ($ref in $refs) { $arguments += '/reference:' + (Join-Path $framework $ref) }
Get-ChildItem -LiteralPath (Join-Path $root 'assets') -File | ForEach-Object { $arguments += '/resource:' + $_.FullName + ',FilmFrame.Assets.' + $_.Name }
Get-ChildItem -LiteralPath (Join-Path $root 'assets\camera') -File | ForEach-Object { $arguments += '/resource:' + $_.FullName + ',FilmFrame.Assets.Camera.' + $_.Name }
$arguments += (Join-Path $root 'CameraFrame.cs'),(Join-Path $root 'Renderer.cs'),(Join-Path $root 'App.cs'),(Join-Path $root 'SelfTest.cs'),(Join-Path $root 'LivePreview.cs'),(Join-Path $root 'MacChrome.cs'),(Join-Path $root 'EditorRenderer.cs'),(Join-Path $root 'EditorUI.cs'),(Join-Path $root 'Presets.cs'),(Join-Path $root 'PreviewCache.cs')
& (Join-Path $framework 'csc.exe') @arguments
if ($LASTEXITCODE -ne 0) { throw 'Compilation failed' }
Write-Output 'Build succeeded: FilmFrame-1.3.0_win.exe'






