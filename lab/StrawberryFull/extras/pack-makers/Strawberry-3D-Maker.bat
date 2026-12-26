<# :
@echo off
set "SELF=%~f0"
set "JAR=%~1"
powershell -NoProfile -ExecutionPolicy Bypass -Command "iex (Get-Content -Raw -LiteralPath $env:SELF)"
pause
exit /b
#>
$ErrorActionPreference = 'Stop'
try {
Add-Type -AssemblyName System.IO.Compression, System.IO.Compression.FileSystem
$mc = Join-Path $env:APPDATA '.minecraft'
$jarPath = $env:JAR
if (-not $jarPath) { $jarPath = Join-Path $mc 'versions/26.3/26.3.jar' }
if (-not (Test-Path -LiteralPath $jarPath)) { throw '26.3.jar not found. Run 26.3 once, or drag the jar onto this file.' }
$round = (Read-Host 'Rounded blocks too? They add lag. y/n') -eq 'y'

$packs = Join-Path $mc 'resourcepacks'
New-Item -ItemType Directory -Force -Path $packs | Out-Null
$outPath = Join-Path $packs 'Strawberry-3D.zip'
if (Test-Path -LiteralPath $outPath) { Remove-Item -LiteralPath $outPath }
$jar = [IO.Compression.ZipFile]::OpenRead($jarPath)
$zip = [IO.Compression.ZipFile]::Open($outPath, 'Create')

$index = @{}
foreach ($e in $jar.Entries) { $index[$e.FullName] = $e }
function Text($name) { $r = New-Object IO.StreamReader($index[$name].Open()); $t = $r.ReadToEnd(); $r.Close(); $t }
function Json($name) { Text $name | ConvertFrom-Json }
function PutText($name, $text) { $b = [Text.Encoding]::UTF8.GetBytes($text); $s = $zip.CreateEntry($name).Open(); $s.Write($b, 0, $b.Length); $s.Close() }
function PutJson($name, $obj) { PutText $name (ConvertTo-Json $obj -Depth 20 -Compress) }

$v = Json 'version.json'
$fmt = @($v.pack_version.resource_major, [int]$v.pack_version.resource_minor)
PutJson 'pack.mcmeta' @{ pack = @{ description = 'Strawberry 3D'; min_format = $fmt; max_format = $fmt } }

$display = @{
  thirdperson_righthand = @{ rotation = @(75,45,0); translation = @(0,2.5,0); scale = @(0.375,0.375,0.375) }
  firstperson_righthand = @{ rotation = @(0,45,0); translation = @(0,2,0); scale = @(0.5,0.5,0.5) }
  firstperson_lefthand  = @{ rotation = @(0,225,0); translation = @(0,2,0); scale = @(0.5,0.5,0.5) }
  ground = @{ translation = @(0,3,0); scale = @(0.3,0.3,0.3) }
  fixed  = @{ scale = @(0.6,0.6,0.6) }
}

# --- flat items that are 3D blocks when placed ---
$count = 0
foreach ($key in @($index.Keys)) {
  if ($key -notmatch '^assets/minecraft/items/([a-z0-9_]+)\.json$') { continue }
  $name = $Matches[1]
  if ($name -match '_sword$|compass|^clock$|_door$|_egg$|^egg$') { continue }
  $def = Json $key
  if ($def.model.type -ne 'minecraft:model' -or $def.model.model -ne "minecraft:item/$name") { continue }
  $state = "assets/minecraft/blockstates/$name.json"
  if (-not $index.ContainsKey($state)) { continue }
  $flat = "assets/minecraft/models/item/$name.json"
  if (-not $index.ContainsKey($flat) -or (Json $flat).parent -notmatch 'generated') { continue }
  $block = $null
  if ((Text $state) -match '"model"\s*:\s*"([^"]+)"') { $block = $Matches[1] }
  if (-not $block) { continue }
  PutJson "assets/strawberry/models/item/$name.json" @{ parent = $block; display = $display }
  $def.model.model = "strawberry:item/$name"
  PutJson $key $def
  $count++
}

# --- eggs: an egg-shaped mesh with the front of the icon wrapped around every side ---
# the middle of the icon (x 4..12, y 3..13) is used, so no see-through pixels end up on the egg
function Snap($n) { [Math]::Round($n, 3) }
function U($p) { Snap (4 + $p / 2) }
$radius = 2.6, 4.2, 5.0, 5.2, 4.8, 3.8, 2.2
$elements = @()
for ($i = 0; $i -lt 7; $i++) {
  $y0 = 1 + $i * 2; $y1 = $y0 + 2
  $v0 = Snap (13 - ($y1 - 1) * 10 / 14); $v1 = Snap (13 - ($y0 - 1) * 10 / 14)
  $big = $radius[$i]; $small = Snap ($big * 0.7)
  foreach ($size in @(@($big, $small), @($small, $big))) {
    $x0 = Snap (8 - $size[0]); $x1 = Snap (8 + $size[0]); $z0 = Snap (8 - $size[1]); $z1 = Snap (8 + $size[1])
    $sideX = @{ uv = @((U $x0), $v0, (U $x1), $v1); texture = '#front' }
    $sideZ = @{ uv = @((U $z0), $v0, (U $z1), $v1); texture = '#front' }
    $cap = @{ uv = @((U $x0), $v0, (U $x1), $v1); texture = '#front' }
    $elements += @{ from = @($x0, $y0, $z0); to = @($x1, $y1, $z1); faces = @{ north = $sideX; south = $sideX; east = $sideZ; west = $sideZ; up = $cap; down = $cap } }
  }
}
PutJson 'assets/strawberry/models/item/egg_shape.json' @{ parent = 'minecraft:block/block'; textures = @{ particle = '#front' }; elements = $elements; display = $display }
$eggs = 0
foreach ($key in @($index.Keys)) {
  if ($key -notmatch '^assets/minecraft/items/(egg|blue_egg|brown_egg|[a-z0-9_]+_spawn_egg)\.json$') { continue }
  $name = $Matches[1]
  $def = Json $key
  $tex = "assets/minecraft/textures/item/$name.png"
  if ($def.model.type -ne 'minecraft:model' -or -not $index.ContainsKey($tex)) { continue }
  PutJson "assets/strawberry/models/item/$name.json" @{ parent = 'strawberry:item/egg_shape'; textures = @{ front = "minecraft:item/$name" } }
  $def.model.model = "strawberry:item/$name"
  PutJson $key $def
  $eggs++
}

# --- rounded blocks: a one-pixel step on every edge ---
if ($round) {
  $dirs = 'down','up','north','south','west','east'
  $axis = @{ down = 1; up = 1; north = 2; south = 2; west = 0; east = 0 }
  $boxes = @()
  for ($a = 0; $a -lt 3; $a++) {
    $from = @(1,1,1); $to = @(15,15,15); $from[$a] = 0; $to[$a] = 16
    $faces = @{}
    foreach ($d in $dirs) {
      $face = @{ texture = "#$d" }
      if ($axis[$d] -eq $a) { $face.cullface = $d }
      $faces[$d] = $face
    }
    $boxes += @{ from = $from; to = $to; faces = $faces }
  }
  PutJson 'assets/minecraft/models/block/cube.json' @{ parent = 'minecraft:block/block'; elements = $boxes }
  # glass and ice stay flat, or their inner faces would show through
  $flatFaces = @{}; foreach ($d in $dirs) { $flatFaces[$d] = @{ texture = "#$d"; cullface = $d } }
  PutJson 'assets/strawberry/models/block/flat.json' @{ parent = 'minecraft:block/block'; elements = @(@{ from = @(0,0,0); to = @(16,16,16); faces = $flatFaces }) }
  foreach ($key in @($index.Keys)) {
    if ($key -notmatch '^assets/minecraft/models/block/([a-z_]*glass|ice|frosted_ice_\d)\.json$') { continue }
    $m = Json $key
    if ($m.parent -notmatch 'cube_all') { continue }
    $t = $m.textures.all
    $tex = @{ particle = $t }; foreach ($d in $dirs) { $tex[$d] = $t }
    PutJson $key @{ parent = 'strawberry:block/flat'; textures = $tex }
  }
}

$zip.Dispose(); $jar.Dispose()
Write-Host "Done: $count 3D items, $eggs eggs. Turn on Strawberry-3D in Resource Packs."
} catch {
  if ($zip) { $zip.Dispose() }
  Write-Host "FAILED: $_" -ForegroundColor Red
}
