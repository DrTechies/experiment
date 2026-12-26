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
Add-Type -AssemblyName System.Drawing, System.IO.Compression, System.IO.Compression.FileSystem

Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @"
using System; using System.Drawing; using System.Drawing.Imaging; using System.IO; using System.Runtime.InteropServices;
public static class Berry {
  static int Clamp(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int)v; }
  static double Hash(int x, int y) { unchecked { int h = x * 374761393 + y * 668265263; h = (h ^ (h >> 13)) * 1274126177; return ((h ^ (h >> 16)) & 1023) / 1023.0; } }
  static double Noise(double x, double y) {
    int ix = (int)x, iy = (int)y; double fx = x - ix, fy = y - iy;
    double a = Hash(ix, iy), b = Hash(ix + 1, iy), c = Hash(ix, iy + 1), d = Hash(ix + 1, iy + 1);
    return a + (b - a) * fx + (c - a) * fy + (a - b - c + d) * fx * fy;
  }
  static int[] Read(Bitmap bmp) {
    var d = bmp.LockBits(new Rectangle(0, 0, bmp.Width, bmp.Height), ImageLockMode.ReadOnly, PixelFormat.Format32bppArgb);
    var p = new int[bmp.Width * bmp.Height]; Marshal.Copy(d.Scan0, p, 0, p.Length); bmp.UnlockBits(d); return p;
  }
  static byte[] Png(int[] p, int w, int h) {
    using (var bmp = new Bitmap(w, h, PixelFormat.Format32bppArgb)) {
      var d = bmp.LockBits(new Rectangle(0, 0, w, h), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
      Marshal.Copy(p, 0, d.Scan0, p.Length); bmp.UnlockBits(d);
      var ms = new MemoryStream(); bmp.Save(ms, ImageFormat.Png); return ms.ToArray();
    }
  }
  // Scales up with soft blending between pixels, then adds grain for surface detail
  public static byte[] Up(byte[] png, int k) {
    using (var src = new Bitmap(new MemoryStream(png)))
    using (var bmp = src.Clone(new Rectangle(0, 0, src.Width, src.Height), PixelFormat.Format32bppArgb)) {
      int w = bmp.Width, h = bmp.Height, W = w * k, H = h * k;
      var s = Read(bmp); var o = new int[W * H];
      for (int y = 0; y < H; y++)
        for (int x = 0; x < W; x++) {
          int sx = x / k, sy = y / k;
          int here = s[sy * w + sx];
          int alpha = (here >> 24) & 255;
          if (alpha == 0) continue;
          double u = (x + 0.5) / k - 0.5, v = (y + 0.5) / k - 0.5;
          int x0 = (int)Math.Floor(u), y0 = (int)Math.Floor(v);
          double fx = Math.Max(0, Math.Min(1, (u - x0 - 0.5) * 2 + 0.5)), fy = Math.Max(0, Math.Min(1, (v - y0 - 0.5) * 2 + 0.5));
          double r = 0, g = 0, b = 0;
          for (int j = 0; j < 2; j++)
            for (int i = 0; i < 2; i++) {
              int cx = Math.Max(0, Math.Min(w - 1, x0 + i)), cy = Math.Max(0, Math.Min(h - 1, y0 + j));
              int c = s[cy * w + cx]; if (((c >> 24) & 255) == 0) c = here;
              double wt = (i == 0 ? 1 - fx : fx) * (j == 0 ? 1 - fy : fy);
              r += ((c >> 16) & 255) * wt; g += ((c >> 8) & 255) * wt; b += (c & 255) * wt;
            }
          double grain = 0.88 + 0.16 * Noise(x * 8.0 / k, y * 8.0 / k) + 0.08 * Hash(x, y);
          o[y * W + x] = (alpha << 24) | (Clamp(r * grain) << 16) | (Clamp(g * grain) << 8) | Clamp(b * grain);
        }
      return Png(o, W, H);
    }
  }
  // Ten block-breaking stages: branching cracks that keep growing
  public static byte[] Crack(int stage) {
    const int N = 128; var p = new int[N * N]; var rnd = new Random(7);
    for (int branch = 0; branch < 14; branch++) {
      double x = N / 2 + rnd.Next(-14, 15), y = N / 2 + rnd.Next(-14, 15);
      double a = branch * 0.9 + rnd.NextDouble();
      int length = 34 + rnd.Next(40);
      int grown = branch <= stage + 4 ? length * (stage + 1) / 10 : 0;
      for (int step = 0; step < length; step++) {
        a += (rnd.NextDouble() - 0.5) * 0.7; x += Math.Cos(a); y += Math.Sin(a);
        if (step >= grown || x < 0 || y < 0 || x >= N - 2 || y >= N - 2) continue;
        int ix = (int)x, iy = (int)y, thick = step < grown / 3 ? 2 : 1;
        for (int dx = 0; dx < thick; dx++)
          for (int dy = 0; dy < thick; dy++) p[(iy + dy) * N + ix + dx] = unchecked((int)0xE0101010);
      }
    }
    return Png(p, N, N);
  }
}
"@

$mc = Join-Path $env:APPDATA '.minecraft'
$jarPath = $env:JAR
if (-not $jarPath) { $jarPath = Join-Path $mc 'versions\26.3\26.3.jar' }
if (-not (Test-Path -LiteralPath $jarPath)) { throw '26.3.jar not found. Run 26.3 once, or drag the jar onto this file.' }

Write-Host 'Texture size: 1 = 64x (recommended)  2 = 128x  3 = 256x (very heavy)'
$k = @{ '2' = 8; '3' = 16 }[(Read-Host 'Choose 1, 2 or 3')]
if (-not $k) { $k = 4 }

$packs = Join-Path $mc 'resourcepacks'
New-Item -ItemType Directory -Force -Path $packs | Out-Null
$outPath = Join-Path $packs 'Strawberry-Textures.zip'
if (Test-Path -LiteralPath $outPath) { Remove-Item -LiteralPath $outPath }
$jar = [IO.Compression.ZipFile]::OpenRead($jarPath)
$zip = [IO.Compression.ZipFile]::Open($outPath, 'Create')
function Put($name, [byte[]]$bytes) { $s = $zip.CreateEntry($name).Open(); $s.Write($bytes, 0, $bytes.Length); $s.Close() }
function PutText($name, $text) { Put $name ([Text.Encoding]::UTF8.GetBytes($text)) }
function GetBytes($entry) { $s = $entry.Open(); $ms = New-Object IO.MemoryStream; $s.CopyTo($ms); $s.Close(); ,$ms.ToArray() }

$v = [Text.Encoding]::UTF8.GetString((GetBytes $jar.GetEntry('version.json'))) | ConvertFrom-Json
$fmt = "[$($v.pack_version.resource_major),$([int]$v.pack_version.resource_minor)]"
PutText 'pack.mcmeta' "{`"pack`":{`"description`":`"Strawberry textures`",`"min_format`":$fmt,`"max_format`":$fmt}}"

Write-Host 'Generating textures, this takes a few minutes...'
$count = 0
foreach ($e in $jar.Entries) {
  $n = $e.FullName
  if ($n -notmatch '^assets/minecraft/textures/(block|item)/.*\.png(\.mcmeta)?$') { continue }
  if ($n -match 'destroy_stage') { continue }
  if ($n.EndsWith('.mcmeta')) { Put $n (GetBytes $e); continue }
  $data = GetBytes $e
  try { Put $n ([Berry]::Up($data, $k)); $count++ } catch { Put $n $data }
}
foreach ($i in 0..9) { Put "assets/minecraft/textures/block/destroy_stage_$i.png" ([Berry]::Crack($i)) }

# Fluffy leaves: the normal cube plus two diagonal leaf planes sticking out
$cube = (('down','up','north','south','west','east' | ForEach-Object { "`"$_`":{`"texture`":`"#all`",`"tintindex`":0,`"cullface`":`"$_`"}" }) -join ',')
$face = '{"uv":[0,0,16,16],"texture":"#all","tintindex":0}'
$rot = '"rotation":{"origin":[8,8,8],"axis":"y","angle":45}'
$planes = "{`"from`":[-3,-1,8],`"to`":[19,17,8],$rot,`"faces`":{`"north`":$face,`"south`":$face}},{`"from`":[8,-1,-3],`"to`":[8,17,19],$rot,`"faces`":{`"west`":$face,`"east`":$face}}"
PutText 'assets/minecraft/models/block/leaves.json' "{`"parent`":`"minecraft:block/block`",`"textures`":{`"particle`":`"#all`"},`"elements`":[{`"from`":[0,0,0],`"to`":[16,16,16],`"faces`":{$cube}},$planes]}"

$zip.Dispose(); $jar.Dispose()
Write-Host "Done: $count textures. Turn on Strawberry-Textures in Resource Packs."
} catch {
  if ($zip) { $zip.Dispose() }
  Write-Host "FAILED: $_" -ForegroundColor Red
}
