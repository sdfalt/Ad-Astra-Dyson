param(
    [string]$OutDir = 'E:\workspace\campusdeco\src\main\resources\assets\campusdeco\models\block'
)

$ErrorActionPreference = 'Stop'

# from(3) / to(3) / texture / uvs for 6 faces: north,east,south,west,up,down
$elements = @(
    @{ from = @(0, 0, 0);   to = @(8, 4, 16);  tex = 'steps'; uvs = @(@(0,0,8,4), @(0,0,16,4), @(0,0,8,4), @(0,0,16,4), @(0,0,8,16), @(0,0,8,16)) },
    @{ from = @(8, 4, 0);   to = @(16, 8, 16); tex = 'steps'; uvs = @(@(0,0,8,4), @(0,0,16,4), @(0,0,8,4), @(0,0,16,4), @(0,0,8,16), @(0,0,8,16)) },
    @{ from = @(8, 0, 0);   to = @(10, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,4), @(0,0,16,4), @(0,0,2,4), @(0,0,16,4), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(10, 1, 0);  to = @(12, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,3), @(0,0,16,3), @(0,0,2,3), @(0,0,16,3), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(12, 2, 0);  to = @(14, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,2), @(0,0,16,2), @(0,0,2,2), @(0,0,16,2), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(14, 3, 0);  to = @(16, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,1), @(0,0,16,1), @(0,0,2,1), @(0,0,16,1), @(0,0,2,16), @(0,0,2,16)) }
)

$faces = @('north', 'east', 'south', 'west', 'up', 'down')

$head = @'
{
  "parent": "minecraft:block/block",
  "textures": {
    "particle": "minecraft:block/polished_andesite",
    "steps": "minecraft:block/polished_andesite",
    "wedge": "minecraft:block/white_concrete"
  },
  "elements": [
'@

function Element-Lines([int]$yOffset) {
    $out = @()
    foreach ($e in $elements) {
        $from = "{0},{1},{2}" -f $e.from[0], ($e.from[1] + $yOffset), $e.from[2]
        $to   = "{0},{1},{2}" -f $e.to[0],   ($e.to[1] + $yOffset),   $e.to[2]
        $parts = @()
        for ($i = 0; $i -lt 6; $i++) {
            $parts += ('"{0}":{{"uv":[{1}],"texture":"#{2}"}}' -f $faces[$i], ($e.uvs[$i] -join ','), $e.tex)
        }
        $out += ('    {{"from":[{0}],"to":[{1}],"faces":{{{2}}}}}' -f $from, $to, ($parts -join ','))
    }
    return $out
}

function Write-Model([string]$name, [string[]]$lines) {
    $json = $head + ($lines -join ",`n") + "`n  ]`n}`n"
    $path = Join-Path $OutDir $name
    [System.IO.File]::WriteAllText($path, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "wrote $name ($($lines.Count) elements)"
}

$bottom = Element-Lines 0
$top    = Element-Lines 8
$double = $bottom + $top

Write-Model 'tiered_steps.json'        $bottom
Write-Model 'tiered_steps_top.json'    $top
Write-Model 'tiered_steps_double.json' $double
