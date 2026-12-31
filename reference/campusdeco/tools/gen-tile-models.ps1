param(
    [string]$Dir = 'E:\workspace\campusdeco\src\main\resources\assets\campusdeco\models\block'
)

$ErrorActionPreference = 'Stop'

# base model name -> which side carries the ceramic wall layer
$jobs = @(
    @{ name = 'tiered_steps';                   side = 'near' },
    @{ name = 'tiered_steps_top';               side = 'near' },
    @{ name = 'tiered_steps_double';            side = 'near' },
    @{ name = 'tiered_steps_half_front';        side = 'near' },
    @{ name = 'tiered_steps_half_front_top';    side = 'near' },
    @{ name = 'tiered_steps_half_front_double'; side = 'near' },
    @{ name = 'tiered_steps_half';              side = 'far'  },
    @{ name = 'tiered_steps_half_top';          side = 'far'  },
    @{ name = 'tiered_steps_half_double';       side = 'far'  },
    @{ name = 'diagonal_steps';                 side = 'near' },
    @{ name = 'diagonal_steps_half_front';      side = 'near' },
    @{ name = 'diagonal_steps_half';            side = 'far'  },
    @{ name = 'corner_steps';                   side = 'near' },
    @{ name = 'tiered_steps_half_front_rail';   side = 'near' },
    @{ name = 'tiered_steps_half_rail';         side = 'far'  },
    @{ name = 'diagonal_steps_half_front_rail'; side = 'near' },
    @{ name = 'diagonal_steps_half_rail';       side = 'far'  },
    # mirrored (panel on the opposite side) for the full-depth blocks
    @{ name = 'tiered_steps';                   side = 'far';  suffix = '_tile_mirrored' },
    @{ name = 'tiered_steps_top';               side = 'far';  suffix = '_tile_mirrored' },
    @{ name = 'tiered_steps_double';            side = 'far';  suffix = '_tile_mirrored' },
    @{ name = 'diagonal_steps';                 side = 'far';  suffix = '_tile_mirrored' },
    @{ name = 'corner_steps';                   side = 'far';  suffix = '_tile_mirrored' }
)

$faces = @('north', 'east', 'south', 'west', 'up', 'down')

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

foreach ($job in $jobs) {
    $src = Join-Path $Dir ($job.name + '.json')
    if (-not (Test-Path $src)) { Write-Warning "missing $src"; continue }

    $model = Get-Content $src -Raw -Encoding UTF8 | ConvertFrom-Json
    $zMin = ($model.elements | ForEach-Object { $_.from[2] } | Measure-Object -Minimum).Minimum
    $zMax = ($model.elements | ForEach-Object { $_.to[2] }   | Measure-Object -Maximum).Maximum

    # bottom edge of the stair per 1px column (999 = no stair in that column)
    $bottom = @{}
    for ($x = 0; $x -lt 16; $x++) { $bottom[$x] = 999 }
    foreach ($e in $model.elements) {
        for ($x = [int]$e.from[0]; $x -lt [int]$e.to[0]; $x++) {
            if ([int]$e.from[1] -lt $bottom[$x]) { $bottom[$x] = [int]$e.from[1] }
        }
    }

    $elements = @()
    $plates = 0
    $pz1 = if ($job.side -eq 'near') { $zMin } else { $zMax - 1 }
    $pz2 = $pz1 + 1

    # ceramic wall panel: full block face from the stair bottom up to y=16,
    # so the area under the stair stays open
    $x = 0
    while ($x -lt 16) {
        if ($bottom[$x] -eq 999) { $x++; continue }
        $b = $bottom[$x]
        $run = $x
        while ($run -lt 16 -and $bottom[$run] -eq $b) { $run++ }
        $parts = @{}
        for ($i = 0; $i -lt 6; $i++) {
            $uv = Auto-Uv ($run - $x) (16 - $b) 1 $i
            $parts[$faces[$i]] = [ordered]@{ uv = $uv; texture = '#tile' }
        }
        $plates++
        $elements += [pscustomobject][ordered]@{
            from  = @($x, $b, $pz1)
            to    = @($run, 16, $pz2)
            faces = [pscustomobject]$parts
        }
        $x = $run
    }

    # pull the stair body 1px inwards so the panel is flush and never z-fights
    foreach ($e in $model.elements) {
        $inner = $e | ConvertTo-Json -Depth 10 | ConvertFrom-Json
        $touchFace = if ($job.side -eq 'near') { [int]$e.from[2] -eq [int]$zMin } else { [int]$e.to[2] -eq [int]$zMax }
        if ($touchFace) {
            if ($job.side -eq 'near') { $inner.from[2] = [int]$e.from[2] + 1 }
            else                     { $inner.to[2]   = [int]$e.to[2]   - 1 }
        }
        $elements += $inner
    }

    $out = [ordered]@{
        parent   = 'minecraft:block/block'
        textures = [ordered]@{
            particle = 'minecraft:block/polished_andesite'
            steps    = 'minecraft:block/polished_andesite'
            wedge    = 'minecraft:block/white_concrete'
            metal    = 'minecraft:block/iron_block'
            tile     = 'campusdeco:block/ceramic_tile'
        }
        elements = $elements
    }

    $json = $out | ConvertTo-Json -Depth 20
    $suffix = if ($job.suffix) { $job.suffix } else { "_tile" }
    [System.IO.File]::WriteAllText((Join-Path $Dir ($job.name + $suffix + ".json")), $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host ("{0,-42} side={1} plates={2}" -f ($job.name + $suffix + ".json"), $job.side, $plates)
}
