# Installs the newest plugin of this folder into every IntelliJ IDEA of this
# user, then opens the project. Made for a PC that forgets what was installed.
# -Idea: folder of IDEA, when it is not found by itself.
param([string]$Idea)
$ErrorActionPreference = 'Stop'

function Find-Idea {
    $places = @(
        "$env:ProgramFiles\JetBrains\*",
        "${env:ProgramFiles(x86)}\JetBrains\*",
        "$env:LOCALAPPDATA\Programs\*",
        "$env:LOCALAPPDATA\JetBrains\*",
        "$env:LOCALAPPDATA\JetBrains\Toolbox\apps\*",
        "$env:LOCALAPPDATA\JetBrains\Toolbox\apps\*\*\*"
    )
    # One that is running tells its own folder.
    $running = Get-Process idea64 -ErrorAction SilentlyContinue | Where-Object Path |
        ForEach-Object { Split-Path (Split-Path $_.Path) }
    $found = Get-Item $places -ErrorAction SilentlyContinue | ForEach-Object FullName
    @($running) + @($found) | Where-Object { $_ -and (Test-Path (Join-Path $_ 'product-info.json')) } |
        Select-Object -Unique | ForEach-Object {
            $info = Get-Content (Join-Path $_ 'product-info.json') -Raw | ConvertFrom-Json
            if ($info.productCode -in 'IU', 'IC') {
                [pscustomobject]@{ Folder = $_; Data = $info.dataDirectoryName; Version = [version]$info.version }
            }
        } | Sort-Object Version -Descending
}

try {
    if ($Idea) {
        $info = Get-Content (Join-Path $Idea 'product-info.json') -Raw | ConvertFrom-Json
        $ideas = @([pscustomobject]@{ Folder = $Idea; Data = $info.dataDirectoryName; Version = [version]$info.version })
    } else {
        $ideas = @(Find-Idea)
    }
    if (-not $ideas) { throw 'IntelliJ IDEA was not found. Run: open-idea.ps1 -Idea "<folder of IDEA>"' }

    $zip = Get-ChildItem $PSScriptRoot -Filter 'the8dungeon-blockly-idea-*.zip' |
        Sort-Object { [version]($_.BaseName -replace '^.*-', '') } | Select-Object -Last 1
    if (-not $zip) { throw 'The plugin zip is missing beside this script.' }

    if (Get-Process idea64 -ErrorAction SilentlyContinue) {
        throw 'IntelliJ IDEA is open. Close it and run this again.'
    }

    foreach ($one in $ideas) {
        $plugins = Join-Path $env:APPDATA (Join-Path 'JetBrains' (Join-Path $one.Data 'plugins'))
        New-Item $plugins -ItemType Directory -Force | Out-Null
        $old = Join-Path $plugins 'the8dungeon-blockly'
        if (Test-Path $old) { Remove-Item $old -Recurse -Force }
        Expand-Archive $zip.FullName $plugins -Force
        Write-Host "$($zip.BaseName) -> $plugins"
    }

    $project = Split-Path (Split-Path $PSScriptRoot) # tools/blockly-idea
    Start-Process (Join-Path $ideas[0].Folder 'bin/idea64.exe') -ArgumentList "`"$project`""
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    exit 1
}
