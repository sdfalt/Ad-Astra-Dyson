param(
    [string]$Source = 'C:\Users\Administrator.DESKTOP-JSH0QGT\Desktop\model3.json',
    [string]$Target = 'E:\workspace\campusdeco\src\main\resources\assets\campusdeco\models\block\corner_steps.json'
)

$ErrorActionPreference = 'Stop'

$model = Get-Content $Source -Raw -Encoding UTF8 | ConvertFrom-Json

# element index -> texture key
# 0..3   : wedge under the right-hand step (white concrete)
# 4,5    : right-hand solid step blocks (polished andesite)
# 6..9   : wedge under the left-hand step (white concrete)
# 10,11  : left-hand solid step blocks (polished andesite)
$stepsElements = @(4, 5, 10, 11)

$index = 0
foreach ($element in $model.elements) {
    $tex = if ($stepsElements -contains $index) { 'steps' } else { 'wedge' }
    foreach ($face in $element.faces.PSObject.Properties) {
        $face.Value | Add-Member -NotePropertyName texture -NotePropertyValue "#$tex" -Force
    }
    $index++
}

$out = [ordered]@{
    parent   = 'minecraft:block/block'
    textures = [ordered]@{
        particle = 'minecraft:block/polished_andesite'
        steps    = 'minecraft:block/polished_andesite'
        wedge    = 'minecraft:block/white_concrete'
    }
    elements = $model.elements
}

$json = $out | ConvertTo-Json -Depth 20
[System.IO.File]::WriteAllText($Target, $json, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "wrote $Target ($($model.elements.Count) elements)"

# quick report
$check = Get-Content $Target -Raw -Encoding UTF8 | ConvertFrom-Json
$i = 0
foreach ($e in $check.elements) {
    $tex = $e.faces.north.texture
    $rot = if ($e.faces.up.rotation) { " rot=$($e.faces.up.rotation)" } else { '' }
    Write-Host ("  [{0}] {1}..{2}  {3}{4}" -f $i, ($e.from -join ','), ($e.to -join ','), $tex, $rot)
    $i++
}
