; The Windows installer of QSO-LOG (NSIS), built by build-windows.sh in Docker from the same folder as the ZIP.
; Installs for the current user, without administrator rights: %LOCALAPPDATA%\Programs\QSO-LOG, the Start menu,
; "Installed apps". The log lives in %APPDATA%\QSO Log and is never touched, neither by an update nor by removal.
; From the command line: VERSION, WINVER (four numbers), SRC (the program folder), ICON, SIDE (the picture), OUT.

Target amd64-unicode
!include MUI2.nsh
!include LogicLib.nsh
!include FileFunc.nsh

!define APP "QSO-LOG"
!define UNINST "Software\Microsoft\Windows\CurrentVersion\Uninstall\${APP}"

Name "${APP}"
OutFile "${OUT}"
InstallDir "$LOCALAPPDATA\Programs\${APP}"
InstallDirRegKey HKCU "Software\${APP}" "InstallDir"
RequestExecutionLevel user
SetCompressor /SOLID lzma
ManifestDPIAware true
ManifestSupportedOS all
BrandingText "${APP} ${VERSION} · qso-log.ru"

VIProductVersion "${WINVER}"
VIFileVersion "${WINVER}"
VIAddVersionKey "ProductName" "${APP}"
VIAddVersionKey "CompanyName" "R3XED"
VIAddVersionKey "FileDescription" "${APP} setup"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "R3XED"

!define MUI_ICON "${ICON}"
!define MUI_UNICON "${ICON}"
!define MUI_WELCOMEFINISHPAGE_BITMAP "${SIDE}"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "${SIDE}"
!define MUI_ABORTWARNING

!insertmacro MUI_PAGE_WELCOME
!define MUI_PAGE_CUSTOMFUNCTION_LEAVE CheckFolder
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!define MUI_FINISHPAGE_RUN "$INSTDIR\${APP}.exe"
; The "readme" checkbox of the finish page makes the desktop shortcut.
!define MUI_FINISHPAGE_SHOWREADME ""
!define MUI_FINISHPAGE_SHOWREADME_TEXT "$(DESKTOP_SHORTCUT)"
!define MUI_FINISHPAGE_SHOWREADME_FUNCTION DesktopShortcut
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

; The first language is used when the system's own is not in the list.
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "Russian"

LangString DESKTOP_SHORTCUT ${LANG_ENGLISH} "Create a desktop shortcut"
LangString DESKTOP_SHORTCUT ${LANG_RUSSIAN} "Создать ярлык на рабочем столе"
LangString RUNNING ${LANG_ENGLISH} "${APP} is running. Close it and press Retry."
LangString RUNNING ${LANG_RUSSIAN} "Программа ${APP} запущена. Закройте её и нажмите «Повтор»."
LangString IN_USE ${LANG_ENGLISH} "The old version's files are in use. Close ${APP}, then run the setup again."
LangString IN_USE ${LANG_RUSSIAN} "Файлы прежней версии заняты. Закройте ${APP} и запустите установку ещё раз."
LangString KEPT ${LANG_ENGLISH} "${APP} is removed. Your log and settings are kept in:$\r$\n$APPDATA\QSO Log"
LangString KEPT ${LANG_RUSSIAN} "Программа ${APP} удалена. Журнал и настройки остались в папке:$\r$\n$APPDATA\QSO Log"

; A DLL in use cannot be opened for writing: that tells a running program, from the window or the terminal.
!macro WAIT_CLOSED UN
Function ${UN}WaitClosed
    ${DoWhile} ${FileExists} "$INSTDIR\runtime\bin\server\jvm.dll"
        ClearErrors
        FileOpen $0 "$INSTDIR\runtime\bin\server\jvm.dll" a
        ${IfNot} ${Errors}
            FileClose $0
            ${ExitDo}
        ${EndIf}
        MessageBox MB_RETRYCANCEL|MB_ICONEXCLAMATION "$(RUNNING)" /SD IDCANCEL IDRETRY +3
        SetErrorLevel 2
        Quit
        Nop
    ${Loop}
    ClearErrors
FunctionEnd
!macroend
!insertmacro WAIT_CLOSED ""
!insertmacro WAIT_CLOSED "un."

; A folder with other files in it gets a QSO-LOG folder inside, so that removal never meets anything foreign.
Function CheckFolder
    ${If} ${FileExists} "$INSTDIR\*.*"
    ${AndIfNot} ${FileExists} "$INSTDIR\${APP}.exe"
        ${DirState} "$INSTDIR" $0
        ${If} $0 = 1
            StrCpy $INSTDIR "$INSTDIR\${APP}"
        ${EndIf}
    ${EndIf}
FunctionEnd

Section "Install"
    Call CheckFolder
    Call WaitClosed
    ; An update: the old program goes away whole, or files of two versions would mix.
    ${If} ${FileExists} "$INSTDIR\${APP}.exe"
        RMDir /r "$INSTDIR\app"
        RMDir /r "$INSTDIR\runtime"
        ; Windows keeps files in use: something is still open in the old folder.
        ${If} ${FileExists} "$INSTDIR\runtime\bin\server\jvm.dll"
        ${OrIf} ${FileExists} "$INSTDIR\app\qsolog.jar"
            MessageBox MB_OK|MB_ICONSTOP "$(IN_USE)" /SD IDOK
            SetErrorLevel 2
            Abort
        ${EndIf}
    ${EndIf}
    ClearErrors
    SetOutPath "$INSTDIR"
    File /r "${SRC}/*"
    ${If} ${Errors}
        SetErrorLevel 2
        Abort
    ${EndIf}

    ; Launch4j reads extra Java options here; tells the program which file to offer as an update (DesktopUpdates.kt).
    FileOpen $0 "$INSTDIR\${APP}.l4j.ini" w
    FileWrite $0 "-Dqsolog.package=setup$\r$\n"
    FileClose $0

    WriteUninstaller "$INSTDIR\Uninstall.exe"
    CreateShortcut "$SMPROGRAMS\${APP}.lnk" "$INSTDIR\${APP}.exe"
    WriteRegStr HKCU "Software\${APP}" "InstallDir" "$INSTDIR"
    WriteRegStr HKCU "${UNINST}" "DisplayName" "${APP}"
    WriteRegStr HKCU "${UNINST}" "DisplayVersion" "${VERSION}"
    WriteRegStr HKCU "${UNINST}" "DisplayIcon" "$INSTDIR\${APP}.exe"
    WriteRegStr HKCU "${UNINST}" "Publisher" "R3XED"
    WriteRegStr HKCU "${UNINST}" "URLInfoAbout" "https://qso-log.ru/"
    WriteRegStr HKCU "${UNINST}" "InstallLocation" "$INSTDIR"
    WriteRegStr HKCU "${UNINST}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
    WriteRegStr HKCU "${UNINST}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
    WriteRegDWORD HKCU "${UNINST}" "NoModify" 1
    WriteRegDWORD HKCU "${UNINST}" "NoRepair" 1
    ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
    IntFmt $0 "0x%08X" $0
    WriteRegDWORD HKCU "${UNINST}" "EstimatedSize" "$0"
SectionEnd

Function DesktopShortcut
    CreateShortcut "$DESKTOP\${APP}.lnk" "$INSTDIR\${APP}.exe"
FunctionEnd

Section "Uninstall"
    Call un.WaitClosed
    ; Only what the installer put here; a folder with the user's own files stays.
    RMDir /r "$INSTDIR\app"
    RMDir /r "$INSTDIR\runtime"
    Delete "$INSTDIR\${APP}.exe"
    Delete "$INSTDIR\${APP}.l4j.ini"
    Delete "$INSTDIR\qso-log-cli.bat"
    Delete "$INSTDIR\README.txt"
    Delete "$INSTDIR\Uninstall.exe"
    RMDir "$INSTDIR"
    Delete "$SMPROGRAMS\${APP}.lnk"
    Delete "$DESKTOP\${APP}.lnk"
    DeleteRegKey HKCU "${UNINST}"
    DeleteRegKey HKCU "Software\${APP}"
    MessageBox MB_OK|MB_ICONINFORMATION "$(KEPT)" /SD IDOK
SectionEnd
