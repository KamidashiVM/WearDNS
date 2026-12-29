$ErrorActionPreference = 'Stop'
if (!$args.Count) {
    $args = @(':app:assembleDebug', ':phone:assembleDebug', ':app:testDebugUnitTest',
              ':activation:testDebugUnitTest', ':app:lintDebug', ':activation:lintDebug', ':phone:lintDebug')
}
& "$PSScriptRoot/gradlew.bat" -p $PSScriptRoot --console=plain @args
exit $LASTEXITCODE
