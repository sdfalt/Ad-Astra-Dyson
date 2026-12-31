param(
    [string]$OutDir = 'E:\workspace\campusdeco\src\main\resources\assets\campusdeco\models\block'
)

$ErrorActionPreference = 'Stop'

$faces = @('north', 'east', 'south', 'west', 'up', 'down')

# ===========================================================================
#  element sets
# ===========================================================================
$tieredBase = @(
    @{ from = @(0, 0, 0);   to = @(8, 4, 16);  tex = 'steps'; uvs = @(@(0,0,8,4), @(0,0,16,4), @(0,0,8,4), @(0,0,16,4), @(0,0,8,16), @(0,0,8,16)) },
    @{ from = @(8, 4, 0);   to = @(16, 8, 16); tex = 'steps'; uvs = @(@(0,0,8,4), @(0,0,16,4), @(0,0,8,4), @(0,0,16,4), @(0,0,8,16), @(0,0,8,16)) },
    @{ from = @(8, 0, 0);   to = @(10, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,4), @(0,0,16,4), @(0,0,2,4), @(0,0,16,4), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(10, 1, 0);  to = @(12, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,3), @(0,0,16,3), @(0,0,2,3), @(0,0,16,3), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(12, 2, 0);  to = @(14, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,2), @(0,0,16,2), @(0,0,2,2), @(0,0,16,2), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(14, 3, 0);  to = @(16, 4, 16); tex = 'wedge'; uvs = @(@(0,0,2,1), @(0,0,16,1), @(0,0,2,1), @(0,0,16,1), @(0,0,2,16), @(0,0,2,16)) }
)

$chamferBase = @(
    @{ from = @(0, 4, 0); to = @(2, 8, 16); tex = 'wedge'; uvs = @(@(0,0,2,4), @(0,0,16,4), @(0,0,2,4), @(0,0,16,4), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(2, 5, 0); to = @(4, 8, 16); tex = 'wedge'; uvs = @(@(0,0,2,3), @(0,0,16,3), @(0,0,2,3), @(0,0,16,3), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(4, 6, 0); to = @(6, 8, 16); tex = 'wedge'; uvs = @(@(0,0,2,2), @(0,0,16,2), @(0,0,2,2), @(0,0,16,2), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(6, 7, 0); to = @(8, 8, 16); tex = 'wedge'; uvs = @(@(0,0,2,1), @(0,0,16,1), @(0,0,2,1), @(0,0,16,1), @(0,0,2,16), @(0,0,2,16)) }
)

$diagonalBase = @(
    @{ from = @(0, 4, 0);   to = @(2, 8, 16);   tex = 'wedge'; uvs = @(@(0,0,2,4), @(0,0,16,4), @(0,0,2,4), @(0,0,16,4), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(6, 7, 0);   to = @(8, 8, 16);   tex = 'wedge'; uvs = @(@(0,0,2,1), @(0,0,16,1), @(0,0,2,1), @(0,0,16,1), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(4, 6, 0);   to = @(6, 8, 16);   tex = 'wedge'; uvs = @(@(0,0,2,2), @(0,0,16,2), @(0,0,2,2), @(0,0,16,2), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(2, 5, 0);   to = @(4, 8, 16);   tex = 'wedge'; uvs = @(@(0,0,2,3), @(0,0,16,3), @(0,0,2,3), @(0,0,16,3), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(8, 8, 0);   to = @(10, 12, 16); tex = 'wedge'; uvs = @(@(0,0,2,4), @(0,0,16,4), @(0,0,2,4), @(0,0,16,4), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(14, 11, 0); to = @(16, 12, 16); tex = 'wedge'; uvs = @(@(0,0,2,1), @(0,0,16,1), @(0,0,2,1), @(0,0,16,1), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(12, 10, 0); to = @(14, 12, 16); tex = 'wedge'; uvs = @(@(0,0,2,2), @(0,0,16,2), @(0,0,2,2), @(0,0,16,2), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(10, 9, 0);  to = @(12, 12, 16); tex = 'wedge'; uvs = @(@(0,0,2,3), @(0,0,16,3), @(0,0,2,3), @(0,0,16,3), @(0,0,2,16), @(0,0,2,16)) },
    @{ from = @(8, 12, 0);  to = @(16, 16, 16); tex = 'steps'; uvs = @(@(0,0,8,4), @(0,0,16,4), @(0,0,8,4), @(0,0,16,4), @(0,0,8,16), @(0,0,8,16)) },
    @{ from = @(0, 8, 0);   to = @(8, 12, 16);  tex = 'steps'; uvs = @(@(0,0,8,4), @(0,0,16,4), @(0,0,8,4), @(0,0,16,4), @(0,0,8,16), @(0,0,8,16)) }
)

$chamferTextures = @{ particle = 'minecraft:block/white_concrete'; wedge = 'minecraft:block/white_concrete' }
$stepsTextures   = @{ particle = 'minecraft:block/polished_andesite'; steps = 'minecraft:block/polished_andesite'; wedge = 'minecraft:block/white_concrete' }

# ===========================================================================
#  helpers   mode: 'full' | 'front' (z 0..8) | 'back' (z 8..16)
# ===========================================================================
function Half-Uv($uv, [int]$faceIndex, [string]$mode) {
    if ($mode -eq 'front') {
        switch ($faceIndex) {
            1 { return @(0, 0, 8, $uv[3]) }
            3 { return @(0, 0, 8, $uv[3]) }
            4 { return @(0, 0, $uv[2], 8) }
            5 { return @(0, 0, $uv[2], 8) }
            default { return $uv }
        }
    }
    if ($mode -eq 'back') {
        switch ($faceIndex) {
            1 { return @(8, 0, 16, $uv[3]) }
            3 { return @(8, 0, 16, $uv[3]) }
            4 { return @($uv[0], 8, $uv[2], 16) }
            5 { return @($uv[0], 8, $uv[2], 16) }
            default { return $uv }
        }
    }
    return $uv
}

function Element-Lines([object[]]$list, [int]$yOffset, [string]$mode) {
    $out = @()
    foreach ($e in $list) {
        $fromX = $e.from[0]; $fromY = $e.from[1] + $yOffset; $fromZ = $e.from[2]
        $toX   = $e.to[0];   $toY   = $e.to[1] + $yOffset;   $toZ   = $e.to[2]
        if ($mode -eq 'front') { $fromZ = 0; $toZ = 8 }
        if ($mode -eq 'back')  { $fromZ = 8; $toZ = 16 }
        $parts = @()
        for ($i = 0; $i -lt 6; $i++) {
            $uv = Half-Uv $e.uvs[$i] $i $mode
            $parts += ('"{0}":{{"uv":[{1}],"texture":"#{2}"}}' -f $faces[$i], ($uv -join ','), $e.tex)
        }
        $out += ('    {{"from":[{0},{1},{2}],"to":[{3},{4},{5}],"faces":{{{6}}}}}' -f $fromX, $fromY, $fromZ, $toX, $toY, $toZ, ($parts -join ','))
    }
    return $out
}

function Write-Model([string]$name, [hashtable]$textures, [string[]]$lines) {
    $texLines = @()
    foreach ($k in $textures.Keys) { $texLines += ('    "{0}": "{1}"' -f $k, $textures[$k]) }
    $head = "{`n  `"parent`": `"minecraft:block/block`",`n  `"textures`": {`n" + ($texLines -join ",`n") + "`n  },`n  `"elements`": [`n"
    $json = $head + ($lines -join ",`n") + "`n  ]`n}`n"
    [System.IO.File]::WriteAllText((Join-Path $OutDir $name), $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host ("{0,-45} {1} elements" -f $name, $lines.Count)
}

# ===========================================================================
#  tiered steps: full / front half / back half
# ===========================================================================
foreach ($m in @(@('', 'full'), @('_half_front', 'front'), @('_half', 'back'))) {
    $suffix = $m[0]
    $mode = $m[1]
    Write-Model "tiered_steps$suffix.json"          $stepsTextures (Element-Lines $tieredBase 0 $mode)
    Write-Model "tiered_steps${suffix}_top.json"    $stepsTextures (Element-Lines $tieredBase 8 $mode)
    Write-Model "tiered_steps${suffix}_double.json" $stepsTextures ((Element-Lines $tieredBase 0 $mode) + (Element-Lines $tieredBase 8 $mode))
}

# ===========================================================================
#  chamfer: full / front half / back half
# ===========================================================================
foreach ($m in @(@('', 'full'), @('_half_front', 'front'), @('_half', 'back'))) {
    $suffix = $m[0]
    $mode = $m[1]
    Write-Model "tiered_steps_chamfer$suffix.json"          $chamferTextures (Element-Lines $chamferBase 0 $mode)
    Write-Model "tiered_steps_chamfer${suffix}_top.json"    $chamferTextures (Element-Lines $chamferBase 8 $mode)
    Write-Model "tiered_steps_chamfer${suffix}_double.json" $chamferTextures ((Element-Lines $chamferBase 0 $mode) + (Element-Lines $chamferBase 8 $mode))
}

# ===========================================================================
#  diagonal: full / front half / back half
# ===========================================================================
foreach ($m in @(@('', 'full'), @('_half_front', 'front'), @('_half', 'back'))) {
    Write-Model "diagonal_steps$($m[0]).json" $stepsTextures (Element-Lines $diagonalBase 0 $m[1])
}
