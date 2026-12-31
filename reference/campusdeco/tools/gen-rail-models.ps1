param(
    [string]$OutDir = 'E:\workspace\campusdeco\src\main\resources\assets\campusdeco\models\block'
)

$ErrorActionPreference = 'Stop'

$faces = @('north', 'east', 'south', 'west', 'up', 'down')

# ---------------------------------------------------------------- base sets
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

# ---------------------------------------------------------------- rail math
# The rail is a thin tube following the stair slope, 9px above the tread,
# held by 2px vertical posts -- like a school stair hand rail.
function Rail-Spec([string]$kind) {
    switch ($kind) {
        'tiered'  { return @{ width = 16; base = 17; rise = 4; treads = @(4, 8) } }
        'chamfer' { return @{ width = 8;  base = 21; rise = 0; treads = @(8, 8) } }
        'diagonal'{ return @{ width = 16; base = 25; rise = 4; treads = @(12, 16) } }
    }
}

function Tread-At($spec, [int]$x) {
    if ($x -lt 8) { return $spec.treads[0] }
    return $spec.treads[1]
}

function Rail-Bottom($spec, [int]$x) {
    if ($spec.width -le 1) { return $spec.base }
    $offset = [math]::Round($x * $spec.rise / ($spec.width - 1))
    return $spec.base + $offset
}

function Rail-Elements([string]$kind, [int]$zr1, [int]$zr2) {
    $spec = Rail-Spec $kind
    $list = @()

    # sloped tube: one 1px column per x
    for ($x = 0; $x -lt $spec.width; $x++) {
        $b = Rail-Bottom $spec $x
        $list += @{ from = @($x, $b, $zr1); to = @(($x + 1), ($b + 2), $zr2); tex = 'metal' }
    }

    # vertical posts
    $posts = if ($spec.width -eq 8) { @(0, 6) } else { @(0, 8, 14) }
    foreach ($px in $posts) {
        $b = Rail-Bottom $spec $px
        $t = Tread-At $spec $px
        $list += @{ from = @($px, $t, $zr1); to = @(($px + 2), $b, $zr2); tex = 'metal' }
    }
    return $list
}

# ---------------------------------------------------------------- helpers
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
    switch ($faceIndex) {
        1 { return @(8, 0, 16, $uv[3]) }
        3 { return @(8, 0, 16, $uv[3]) }
        4 { return @($uv[0], 8, $uv[2], 16) }
        5 { return @($uv[0], 8, $uv[2], 16) }
        default { return $uv }
    }
}

function Auto-Uv([int]$dx, [int]$dy, [int]$dz, [int]$faceIndex) {
    $u = [math]::Min($dx, 16); $v = [math]::Min($dy, 16); $d = [math]::Min($dz, 16)
    switch ($faceIndex) {
        1 { return @(0, 0, $d, $v) }
        3 { return @(0, 0, $d, $v) }
        4 { return @(0, 0, $u, $d) }
        5 { return @(0, 0, $u, $d) }
        default { return @(0, 0, $u, $v) }
    }
}

function Element-Lines([object[]]$list, [string]$mode, [bool]$clip) {
    $out = @()
    foreach ($e in $list) {
        $fromX = $e.from[0]; $fromY = $e.from[1]; $fromZ = $e.from[2]
        $toX   = $e.to[0];   $toY   = $e.to[1];   $toZ   = $e.to[2]
        if ($clip) {
            if ($mode -eq 'front') { $fromZ = 0; $toZ = 8 }
            if ($mode -eq 'back')  { $fromZ = 8; $toZ = 16 }
        }
        $parts = @()
        for ($i = 0; $i -lt 6; $i++) {
            if ($e.uvs) {
                $uv = $e.uvs[$i]
                if ($clip) { $uv = Half-Uv $uv $i $mode }
            } else {
                $uv = Auto-Uv ($toX - $fromX) ($toY - $fromY) ($toZ - $fromZ) $i
            }
            $parts += ('"{0}":{{"uv":[{1}],"texture":"#{2}"}}' -f $faces[$i], ($uv -join ','), $e.tex)
        }
        $out += ('    {{"from":[{0},{1},{2}],"to":[{3},{4},{5}],"faces":{{{6}}}}}' -f $fromX, $fromY, $fromZ, $toX, $toY, $toZ, ($parts -join ','))
    }
    return $out
}

function Write-Model([string]$name, [string[]]$lines) {
    $textures = @(
        '    "particle": "minecraft:block/polished_andesite"',
        '    "steps": "minecraft:block/polished_andesite"',
        '    "wedge": "minecraft:block/white_concrete"',
        '    "metal": "minecraft:block/iron_block"'
    )
    $head = "{`n  `"parent`": `"minecraft:block/block`",`n  `"textures`": {`n" + ($textures -join ",`n") + "`n  },`n  `"elements`": [`n"
    $json = $head + ($lines -join ",`n") + "`n  ]`n}`n"
    [System.IO.File]::WriteAllText((Join-Path $OutDir $name), $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host ("{0,-48} {1} elements" -f $name, $lines.Count)
}

# ---------------------------------------------------------------- generate
foreach ($mode in @('front', 'back')) {
    $zr1 = if ($mode -eq 'front') { 3 } else { 11 }
    $zr2 = if ($mode -eq 'front') { 5 } else { 13 }
    $suffix = if ($mode -eq 'front') { '_half_front_rail' } else { '_half_rail' }

    Write-Model "tiered_steps$suffix.json" ( (Element-Lines $tieredBase $mode $true) + (Element-Lines (Rail-Elements 'tiered' $zr1 $zr2) $mode $false) )
    Write-Model "tiered_steps_chamfer$suffix.json" ( (Element-Lines $chamferBase $mode $true) + (Element-Lines (Rail-Elements 'chamfer' $zr1 $zr2) $mode $false) )
    Write-Model "diagonal_steps$suffix.json" ( (Element-Lines $diagonalBase $mode $true) + (Element-Lines (Rail-Elements 'diagonal' $zr1 $zr2) $mode $false) )
}
