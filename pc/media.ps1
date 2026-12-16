param([ValidateSet('play','pause','next','prev','probe')][string]$Mode='probe')
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$kind=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$method=[System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.IsGenericMethod -and $_.GetGenericArguments().Count -eq 1 -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation' + [char]96 + '1' } | Select-Object -First 1
function Wait-MediaResult($operation,[Type]$t){
    $task=$method.MakeGenericMethod($t).Invoke($null,@($operation))
    if(!$task.Wait(2200)){throw 'timeout'}
    return $task.Result
}
$manager=Wait-MediaResult ($kind::RequestAsync()) $kind
$session=$manager.GetCurrentSession()
if(!$session){Write-Output 'none';exit}
$status=$session.GetPlaybackInfo().PlaybackStatus.ToString()
if($Mode -eq 'probe'){Write-Output $status;exit}
if(($Mode -eq 'play' -and $status -eq 'Playing') -or ($Mode -eq 'pause' -and $status -eq 'Paused')){ Write-Output 'ok';exit }
$async=switch ($Mode) {
    'play' {$session.TryPlayAsync()}
    'pause' {$session.TryPauseAsync()}
    'next' {$session.TrySkipNextAsync()}
    'prev' {$session.TrySkipPreviousAsync()}
}
if(Wait-MediaResult $async ([bool])){Write-Output 'ok'}else{Write-Output 'unsupported'}
