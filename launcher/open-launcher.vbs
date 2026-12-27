Option Explicit
Dim sh, fso, launcherDir, rootDir, nodeExe, scriptPath, cmd
Set sh = CreateObject("WScript.Shell")
Set fso = CreateObject("Scripting.FileSystemObject")
launcherDir = fso.GetParentFolderName(WScript.ScriptFullName)
rootDir = fso.GetParentFolderName(launcherDir)
nodeExe = "C:\Program Files\nodejs\node.exe"
If Not fso.FileExists(nodeExe) Then nodeExe = "node.exe"
scriptPath = launcherDir & "\start-ui.mjs"
sh.CurrentDirectory = rootDir
cmd = Chr(34) & nodeExe & Chr(34) & " " & Chr(34) & scriptPath & Chr(34)
sh.Run cmd, 0, False