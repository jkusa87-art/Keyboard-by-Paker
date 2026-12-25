; Instalator „Keyboard and Voice Typing by Paker” – NSIS 3, kodowanie UTF-8 z BOM
; Plik generowany: tools/gen-nsi.py z tools/keyboard.nsi.in
Unicode true
ManifestDPIAware true
!define APPNAME "Keyboard and Voice Typing by Paker"
!define EXE "Keyboard by Paker.exe"
!ifndef VERSION
  !define VERSION "1.0.0"
!endif
!ifndef SRCDIR
  !define SRCDIR "..\publish"
!endif
!define UNINSTKEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\PakerKeyboard"

OutFile "Keyboard-Windows.exe"
InstallDir "$PROGRAMFILES64\Keyboard and Voice Typing by Paker"
InstallDirRegKey HKLM "${UNINSTKEY}" "InstallLocation"
RequestExecutionLevel admin
SetCompressor /SOLID lzma
SetCompressorDictSize 64
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${APPNAME}"
VIAddVersionKey "FileDescription" "Instalator ${APPNAME}"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "Copyright © 2026 PakerSoft (pakersoft.com)"
VIAddVersionKey "CompanyName" "PakerSoft"

!include "MUI2.nsh"
!include "x64.nsh"
!include "FileFunc.nsh"
!include "LogicLib.nsh"
!include "nsDialogs.nsh"

!define MUI_ICON "..\icon.ico"
!define MUI_UNICON "..\icon.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "welcome.bmp"
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_RIGHT
!define MUI_HEADERIMAGE_BITMAP "header.bmp"
!define MUI_ABORTWARNING
!define MUI_LANGDLL_REGISTRY_ROOT "HKLM"
!define MUI_LANGDLL_REGISTRY_KEY "Software\Paker\Keyboard"
!define MUI_LANGDLL_REGISTRY_VALUENAME "InstallerLanguage"

!define MUI_WELCOMEPAGE_TITLE "$(T_WELCOME)"
!define MUI_WELCOMEPAGE_TEXT "$(T_WELCOME_TEXT)"
!define MUI_PAGE_CUSTOMFUNCTION_SHOW WelcomeAnimShow
!define MUI_PAGE_CUSTOMFUNCTION_LEAVE WelcomeAnimLeave
!insertmacro MUI_PAGE_WELCOME
Page custom LangPageShow LangPageLeave

; ───── animowany ekran powitalny (4 klatki, kolejność tam i z powrotem) ─────
Var AnimIdx
Var AnimImg
Function WelcomeAnimShow
  InitPluginsDir
  File "/oname=$PLUGINSDIR\wa1.bmp" "welcome-1.bmp"
  File "/oname=$PLUGINSDIR\wa2.bmp" "welcome-2.bmp"
  File "/oname=$PLUGINSDIR\wa3.bmp" "welcome-3.bmp"
  File "/oname=$PLUGINSDIR\wa4.bmp" "welcome-4.bmp"
  StrCpy $AnimIdx 0
  StrCpy $AnimImg ""
  ${NSD_CreateTimer} WelcomeAnimTick 250
FunctionEnd
Function WelcomeAnimTick
  Push $0
  IntOp $AnimIdx $AnimIdx + 1
  ${If} $AnimIdx >= 6
    StrCpy $AnimIdx 0
  ${EndIf}
  ${If} $AnimIdx > 3
    IntOp $0 7 - $AnimIdx
  ${Else}
    IntOp $0 $AnimIdx + 1
  ${EndIf}
  ${If} $AnimImg != ""
    ${NSD_FreeImage} $AnimImg
  ${EndIf}
  ${NSD_SetStretchedImage} $mui.WelcomePage.Image "$PLUGINSDIR\wa$0.bmp" $AnimImg
  Pop $0
FunctionEnd
Function WelcomeAnimLeave
  ${NSD_KillTimer} WelcomeAnimTick
FunctionEnd

!insertmacro MUI_PAGE_LICENSE "license.txt"
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES

!define MUI_FINISHPAGE_TITLE "$(T_FINISH)"
!define MUI_FINISHPAGE_TEXT "$(T_FINISH_TEXT)"
!define MUI_FINISHPAGE_RUN ""
!define MUI_FINISHPAGE_RUN_TEXT "$(T_RUN)"
!define MUI_FINISHPAGE_RUN_FUNCTION RunAsUser
!define MUI_PAGE_CUSTOMFUNCTION_SHOW FinishImgShow
!insertmacro MUI_PAGE_FINISH

!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES

!define LP_FULL
!insertmacro MUI_LANGUAGE "English"
!insertmacro MUI_LANGUAGE "Polish"
!insertmacro MUI_LANGUAGE "German"
!insertmacro MUI_LANGUAGE "French"
!insertmacro MUI_LANGUAGE "Spanish"
!insertmacro MUI_LANGUAGE "Italian"
!insertmacro MUI_LANGUAGE "PortugueseBR"
!insertmacro MUI_LANGUAGE "Dutch"
!insertmacro MUI_LANGUAGE "Czech"
!insertmacro MUI_LANGUAGE "Slovak"
!insertmacro MUI_LANGUAGE "Ukrainian"
!insertmacro MUI_LANGUAGE "Russian"
!insertmacro MUI_LANGUAGE "Turkish"
!insertmacro MUI_LANGUAGE "SimpChinese"
!include "langpage.nsh"
!include "skroty.nsh"
!insertmacro MUI_RESERVEFILE_LANGDLL

Name "$(APPTITLE)"
BrandingText "$(APPTITLE) ${VERSION}"
LangString T_WELCOME_TEXT ${LANG_ENGLISH} "Type on a touch screen by sliding your finger across the letters.$\r$\n$\r$\nThe keyboard suggests words, fixes typos and lets you dictate. It works in 13 languages and what you type never leaves the computer.$\r$\n$\r$\nClick Next to continue."
LangString T_WELCOME_TEXT ${LANG_POLISH} "Pisz na ekranie dotykowym, przesuwając palcem po literach.$\r$\n$\r$\nKlawiatura podpowiada słowa, poprawia literówki i pozwala dyktować. Zna 13 języków, a wpisany tekst nie wychodzi z komputera.$\r$\n$\r$\nKliknij Dalej, aby kontynuować."
LangString T_WELCOME_TEXT ${LANG_GERMAN} "Tippen Sie auf dem Touchscreen, indem Sie über die Buchstaben wischen.$\r$\n$\r$\nDie Tastatur schlägt Wörter vor, korrigiert Tippfehler und schreibt nach Diktat. Sie kennt 13 Sprachen, und Ihr Text bleibt auf dem Computer.$\r$\n$\r$\nKlicken Sie auf Weiter."
LangString T_WELCOME_TEXT ${LANG_FRENCH} "Écrivez sur l’écran tactile en glissant le doigt sur les lettres.$\r$\n$\r$\nLe clavier propose des mots, corrige les fautes de frappe et permet de dicter. Il connaît 13 langues et votre texte ne quitte pas l’ordinateur.$\r$\n$\r$\nCliquez sur Suivant pour continuer."
LangString T_WELCOME_TEXT ${LANG_SPANISH} "Escribe en la pantalla táctil deslizando el dedo por las letras.$\r$\n$\r$\nEl teclado sugiere palabras, corrige errores y permite dictar. Conoce 13 idiomas y tu texto no sale del ordenador.$\r$\n$\r$\nHaz clic en Siguiente para continuar."
LangString T_WELCOME_TEXT ${LANG_ITALIAN} "Scrivi sul touchscreen facendo scorrere il dito sulle lettere.$\r$\n$\r$\nLa tastiera suggerisce parole, corregge gli errori e permette di dettare. Conosce 13 lingue e il testo non esce dal computer.$\r$\n$\r$\nFai clic su Avanti per continuare."
LangString T_WELCOME_TEXT ${LANG_PORTUGUESEBR} "Escreva no ecrã tátil deslizando o dedo pelas letras.$\r$\n$\r$\nO teclado sugere palavras, corrige erros e permite ditar. Conhece 13 idiomas e o texto não sai do computador.$\r$\n$\r$\nClique em Seguinte para continuar."
LangString T_WELCOME_TEXT ${LANG_DUTCH} "Typ op het aanraakscherm door met uw vinger over de letters te vegen.$\r$\n$\r$\nHet toetsenbord stelt woorden voor, verbetert typefouten en laat u dicteren. Het kent 13 talen en uw tekst verlaat de computer niet.$\r$\n$\r$\nKlik op Volgende om door te gaan."
LangString T_WELCOME_TEXT ${LANG_CZECH} "Pište na dotykové obrazovce přejížděním prstem po písmenech.$\r$\n$\r$\nKlávesnice napovídá slova, opravuje překlepy a umožňuje diktovat. Umí 13 jazyků a napsaný text neopouští počítač.$\r$\n$\r$\nPokračujte kliknutím na Další."
LangString T_WELCOME_TEXT ${LANG_SLOVAK} "Píšte na dotykovej obrazovke prechádzaním prsta po písmenách.$\r$\n$\r$\nKlávesnica navrhuje slová, opravuje preklepy a umožňuje diktovať. Pozná 13 jazykov a napísaný text neopúšťa počítač.$\r$\n$\r$\nPokračujte kliknutím na Ďalej."
LangString T_WELCOME_TEXT ${LANG_UKRAINIAN} "Друкуйте на сенсорному екрані, проводячи пальцем по літерах.$\r$\n$\r$\nКлавіатура підказує слова, виправляє описки й дає змогу диктувати. Знає 13 мов, а введений текст не залишає комп’ютер.$\r$\n$\r$\nНатисніть «Далі», щоб продовжити."
LangString T_WELCOME_TEXT ${LANG_RUSSIAN} "Печатайте на сенсорном экране, проводя пальцем по буквам.$\r$\n$\r$\nКлавиатура подсказывает слова, исправляет опечатки и позволяет диктовать. Знает 13 языков, а введённый текст не покидает компьютер.$\r$\n$\r$\nНажмите «Далее», чтобы продолжить."
LangString T_WELCOME_TEXT ${LANG_TURKISH} "Dokunmatik ekranda parmağınızı harflerin üzerinde kaydırarak yazın.$\r$\n$\r$\nKlavye sözcük önerir, yazım hatalarını düzeltir ve dikte etmenizi sağlar. 13 dil bilir ve yazdıklarınız bilgisayardan çıkmaz.$\r$\n$\r$\nDevam etmek için İleri’ye tıklayın."
LangString T_WELCOME_TEXT ${LANG_SIMPCHINESE} "在触摸屏上滑过字母即可输入。$\r$\n$\r$\n键盘可联想单词、纠正错字并支持语音输入，内置13种语言，输入内容不会离开电脑。$\r$\n$\r$\n单击“下一步”继续。"
LangString T_FINISH ${LANG_ENGLISH} "Done"
LangString T_FINISH ${LANG_POLISH} "Gotowe"
LangString T_FINISH ${LANG_GERMAN} "Fertig"
LangString T_FINISH ${LANG_FRENCH} "Terminé"
LangString T_FINISH ${LANG_SPANISH} "Listo"
LangString T_FINISH ${LANG_ITALIAN} "Fatto"
LangString T_FINISH ${LANG_PORTUGUESEBR} "Pronto"
LangString T_FINISH ${LANG_DUTCH} "Klaar"
LangString T_FINISH ${LANG_CZECH} "Hotovo"
LangString T_FINISH ${LANG_SLOVAK} "Hotovo"
LangString T_FINISH ${LANG_UKRAINIAN} "Готово"
LangString T_FINISH ${LANG_RUSSIAN} "Готово"
LangString T_FINISH ${LANG_TURKISH} "Tamam"
LangString T_FINISH ${LANG_SIMPCHINESE} "完成"
LangString T_FINISH_TEXT ${LANG_ENGLISH} "Keyboard and Voice Typing by Paker is installed.$\r$\n$\r$\nIts icon is next to the clock. Tap it to show the keyboard."
LangString T_FINISH_TEXT ${LANG_POLISH} "Klawiatura i Dyktowanie by Paker – program jest zainstalowany.$\r$\n$\r$\nIkona jest przy zegarze. Dotknij jej, żeby pokazać klawiaturę."
LangString T_FINISH_TEXT ${LANG_GERMAN} "Tastatur und Diktat by Paker ist installiert.$\r$\n$\r$\nDas Symbol neben der Uhr zeigt die Tastatur."
LangString T_FINISH_TEXT ${LANG_FRENCH} "Clavier et dictée by Paker est installé.$\r$\n$\r$\nTouchez son icône près de l’horloge pour afficher le clavier."
LangString T_FINISH_TEXT ${LANG_SPANISH} "Teclado y dictado by Paker está instalado.$\r$\n$\r$\nToca su icono junto al reloj para mostrar el teclado."
LangString T_FINISH_TEXT ${LANG_ITALIAN} "Tastiera e dettatura by Paker è installato.$\r$\n$\r$\nTocca l’icona accanto all’orologio per mostrare la tastiera."
LangString T_FINISH_TEXT ${LANG_PORTUGUESEBR} "Teclado e ditado by Paker está instalado.$\r$\n$\r$\nToque no ícone junto ao relógio para mostrar o teclado."
LangString T_FINISH_TEXT ${LANG_DUTCH} "Toetsenbord en dicteren by Paker is geïnstalleerd.$\r$\n$\r$\nTik op het pictogram naast de klok om het toetsenbord te tonen."
LangString T_FINISH_TEXT ${LANG_CZECH} "Klávesnice a diktování by Paker – program je nainstalován.$\r$\n$\r$\nKlávesnici zobrazíte ikonou u hodin."
LangString T_FINISH_TEXT ${LANG_SLOVAK} "Klávesnica a diktovanie by Paker – program je nainštalovaný.$\r$\n$\r$\nKlávesnicu zobrazíte ikonou pri hodinách."
LangString T_FINISH_TEXT ${LANG_UKRAINIAN} "Клавіатура й диктування by Paker встановлено.$\r$\n$\r$\nТоркніться значка біля годинника, щоб показати клавіатуру."
LangString T_FINISH_TEXT ${LANG_RUSSIAN} "Клавиатура и диктовка by Paker – программа установлена.$\r$\n$\r$\nНажмите значок возле часов, чтобы показать клавиатуру."
LangString T_FINISH_TEXT ${LANG_TURKISH} "Klavye ve Sesle Yazma by Paker yüklendi.$\r$\n$\r$\nKlavyeyi göstermek için saatin yanındaki simgeye dokunun."
LangString T_FINISH_TEXT ${LANG_SIMPCHINESE} "键盘与语音输入 by Paker 已安装。$\r$\n$\r$\n点按时钟旁的图标即可显示键盘。"
LangString T_RUN ${LANG_ENGLISH} "Run Keyboard and Voice Typing by Paker"
LangString T_RUN ${LANG_POLISH} "Uruchom Klawiatura i Dyktowanie by Paker"
LangString T_RUN ${LANG_GERMAN} "Starten: Tastatur und Diktat by Paker"
LangString T_RUN ${LANG_FRENCH} "Lancer Clavier et dictée by Paker"
LangString T_RUN ${LANG_SPANISH} "Ejecutar Teclado y dictado by Paker"
LangString T_RUN ${LANG_ITALIAN} "Avvia Tastiera e dettatura by Paker"
LangString T_RUN ${LANG_PORTUGUESEBR} "Executar Teclado e ditado by Paker"
LangString T_RUN ${LANG_DUTCH} "Start Toetsenbord en dicteren by Paker"
LangString T_RUN ${LANG_CZECH} "Spustit Klávesnice a diktování by Paker"
LangString T_RUN ${LANG_SLOVAK} "Spustiť Klávesnica a diktovanie by Paker"
LangString T_RUN ${LANG_UKRAINIAN} "Запустити Клавіатура й диктування by Paker"
LangString T_RUN ${LANG_RUSSIAN} "Запустить Клавиатура и диктовка by Paker"
LangString T_RUN ${LANG_TURKISH} "Çalıştır: Klavye ve Sesle Yazma by Paker"
LangString T_RUN ${LANG_SIMPCHINESE} "运行 键盘与语音输入 by Paker"
LangString M_X64 ${LANG_ENGLISH} "This program requires 64-bit Windows 10 or 11."
LangString M_X64 ${LANG_POLISH} "Ten program wymaga 64-bitowego Windows 10 lub 11."
LangString M_X64 ${LANG_GERMAN} "Dieses Programm benötigt Windows 10 oder 11 (64 Bit)."
LangString M_X64 ${LANG_FRENCH} "Ce programme nécessite Windows 10 ou 11 en 64 bits."
LangString M_X64 ${LANG_SPANISH} "Este programa requiere Windows 10 u 11 de 64 bits."
LangString M_X64 ${LANG_ITALIAN} "Questo programma richiede Windows 10 o 11 a 64 bit."
LangString M_X64 ${LANG_PORTUGUESEBR} "Este programa requer Windows 10 ou 11 de 64 bits."
LangString M_X64 ${LANG_DUTCH} "Dit programma vereist 64-bits Windows 10 of 11."
LangString M_X64 ${LANG_CZECH} "Tento program vyžaduje 64bitový Windows 10 nebo 11."
LangString M_X64 ${LANG_SLOVAK} "Tento program vyžaduje 64-bitový Windows 10 alebo 11."
LangString M_X64 ${LANG_UKRAINIAN} "Для програми потрібна 64-бітна Windows 10 або 11."
LangString M_X64 ${LANG_RUSSIAN} "Для программы нужна 64-разрядная Windows 10 или 11."
LangString M_X64 ${LANG_TURKISH} "Bu program 64 bit Windows 10 veya 11 gerektirir."
LangString M_X64 ${LANG_SIMPCHINESE} "本程序需要 64 位 Windows 10 或 11。"
LangString M_SHORTCUT ${LANG_ENGLISH} "On-screen keyboard: swipe, suggestions, dictation"
LangString M_SHORTCUT ${LANG_POLISH} "Klawiatura ekranowa: przesuwanie, podpowiedzi, dyktowanie"
LangString M_SHORTCUT ${LANG_GERMAN} "Bildschirmtastatur: Wischen, Vorschläge, Diktat"
LangString M_SHORTCUT ${LANG_FRENCH} "Clavier à l’écran : glissement, suggestions, dictée"
LangString M_SHORTCUT ${LANG_SPANISH} "Teclado en pantalla: deslizar, sugerencias, dictado"
LangString M_SHORTCUT ${LANG_ITALIAN} "Tastiera a schermo: scorrimento, suggerimenti, dettatura"
LangString M_SHORTCUT ${LANG_PORTUGUESEBR} "Teclado no ecrã: deslizar, sugestões, ditado"
LangString M_SHORTCUT ${LANG_DUTCH} "Schermtoetsenbord: vegen, suggesties, dicteren"
LangString M_SHORTCUT ${LANG_CZECH} "Klávesnice na obrazovce: tahy, návrhy, diktování"
LangString M_SHORTCUT ${LANG_SLOVAK} "Klávesnica na obrazovke: ťahy, návrhy, diktovanie"
LangString M_SHORTCUT ${LANG_UKRAINIAN} "Екранна клавіатура: ковзання, підказки, диктування"
LangString M_SHORTCUT ${LANG_RUSSIAN} "Экранная клавиатура: скольжение, подсказки, диктовка"
LangString M_SHORTCUT ${LANG_TURKISH} "Ekran klavyesi: kaydırma, öneriler, dikte"
LangString M_SHORTCUT ${LANG_SIMPCHINESE} "屏幕键盘：滑行输入、联想、听写"
LangString APPTITLE ${LANG_ENGLISH} "Keyboard and Voice Typing by Paker"
LangString T_WELCOME ${LANG_ENGLISH} "Keyboard and Voice Typing by Paker"
LangString APPTITLE ${LANG_POLISH} "Klawiatura i Dyktowanie by Paker"
LangString T_WELCOME ${LANG_POLISH} "Klawiatura i Dyktowanie by Paker"
LangString APPTITLE ${LANG_GERMAN} "Tastatur und Diktat by Paker"
LangString T_WELCOME ${LANG_GERMAN} "Tastatur und Diktat by Paker"
LangString APPTITLE ${LANG_FRENCH} "Clavier et dictée by Paker"
LangString T_WELCOME ${LANG_FRENCH} "Clavier et dictée by Paker"
LangString APPTITLE ${LANG_SPANISH} "Teclado y dictado by Paker"
LangString T_WELCOME ${LANG_SPANISH} "Teclado y dictado by Paker"
LangString APPTITLE ${LANG_ITALIAN} "Tastiera e dettatura by Paker"
LangString T_WELCOME ${LANG_ITALIAN} "Tastiera e dettatura by Paker"
LangString APPTITLE ${LANG_PORTUGUESEBR} "Teclado e ditado by Paker"
LangString T_WELCOME ${LANG_PORTUGUESEBR} "Teclado e ditado by Paker"
LangString APPTITLE ${LANG_DUTCH} "Toetsenbord en dicteren by Paker"
LangString T_WELCOME ${LANG_DUTCH} "Toetsenbord en dicteren by Paker"
LangString APPTITLE ${LANG_CZECH} "Klávesnice a diktování by Paker"
LangString T_WELCOME ${LANG_CZECH} "Klávesnice a diktování by Paker"
LangString APPTITLE ${LANG_SLOVAK} "Klávesnica a diktovanie by Paker"
LangString T_WELCOME ${LANG_SLOVAK} "Klávesnica a diktovanie by Paker"
LangString APPTITLE ${LANG_UKRAINIAN} "Клавіатура й диктування by Paker"
LangString T_WELCOME ${LANG_UKRAINIAN} "Клавіатура й диктування by Paker"
LangString APPTITLE ${LANG_RUSSIAN} "Клавиатура и диктовка by Paker"
LangString T_WELCOME ${LANG_RUSSIAN} "Клавиатура и диктовка by Paker"
LangString APPTITLE ${LANG_TURKISH} "Klavye ve Sesle Yazma by Paker"
LangString T_WELCOME ${LANG_TURKISH} "Klavye ve Sesle Yazma by Paker"
LangString APPTITLE ${LANG_SIMPCHINESE} "键盘与语音输入 by Paker"
LangString T_WELCOME ${LANG_SIMPCHINESE} "键盘与语音输入 by Paker"

; Uruchomienie programu na koncie użytkownika (bez uprawnień administratora) – przez Eksploratora.
Function RunAsUser
  Exec '"$WINDIR\explorer.exe" "$INSTDIR\${EXE}"'
FunctionEnd

Var FinImg
Function FinishImgShow
  InitPluginsDir
  File "/oname=$PLUGINSDIR\fin.bmp" "welcome.bmp"
  ${NSD_SetStretchedImage} $mui.FinishPage.Image "$PLUGINSDIR\fin.bmp" $FinImg
FunctionEnd

Var On
; Prosi klawiaturę o zamknięcie; $On = 1, gdy działała
!macro Zamknij
  StrCpy $On 0
  FindWindow $0 "" "PakerKeyboardListener"
  ${If} $0 <> 0
    StrCpy $On 1
    ${If} ${FileExists} "$INSTDIR\${EXE}"
      ExecWait '"$INSTDIR\${EXE}" /zakoncz'
      Sleep 1200
    ${EndIf}
  ${EndIf}
  nsExec::Exec 'taskkill /im "${EXE}" /f'
  Sleep 300
!macroend

Section "Program" SecMain
  SectionIn RO
  SetShellVarContext all
  !insertmacro Zamknij
  ${GetFileName} "$INSTDIR" $0
  ${If} $0 != "Keyboard and Voice Typing by Paker"
    StrCpy $INSTDIR "$INSTDIR\Keyboard and Voice Typing by Paker"
  ${EndIf}
  SetOutPath "$INSTDIR"
  File /r /x "*.pdb" /x "runtimes" /x "*.Wpf.dll" /x "*.xml" "${SRCDIR}\*.*"
  File "license.txt"
  WriteUninstaller "$INSTDIR\Odinstaluj.exe"

  WriteRegStr HKLM "Software\Microsoft\Windows\CurrentVersion\App Paths\${EXE}" "" "$INSTDIR\${EXE}"
  Delete "$SMPROGRAMS\Keyboard and Voice Typing by Paker.lnk"
  Delete "$SMPROGRAMS\Klawiatura i Dyktowanie by Paker.lnk"
  Delete "$SMPROGRAMS\Tastatur und Diktat by Paker.lnk"
  Delete "$SMPROGRAMS\Clavier et dictée by Paker.lnk"
  Delete "$SMPROGRAMS\Teclado y dictado by Paker.lnk"
  Delete "$SMPROGRAMS\Tastiera e dettatura by Paker.lnk"
  Delete "$SMPROGRAMS\Teclado e ditado by Paker.lnk"
  Delete "$SMPROGRAMS\Toetsenbord en dicteren by Paker.lnk"
  Delete "$SMPROGRAMS\Klávesnice a diktování by Paker.lnk"
  Delete "$SMPROGRAMS\Klávesnica a diktovanie by Paker.lnk"
  Delete "$SMPROGRAMS\Клавіатура й диктування by Paker.lnk"
  Delete "$SMPROGRAMS\Клавиатура и диктовка by Paker.lnk"
  Delete "$SMPROGRAMS\Klavye ve Sesle Yazma by Paker.lnk"
  Delete "$SMPROGRAMS\键盘与语音输入 by Paker.lnk"
  CreateShortCut "$SMPROGRAMS\$(APPTITLE).lnk" "$INSTDIR\${EXE}" "" "$INSTDIR\${EXE}" 0 SW_SHOWNORMAL "" "$(M_SHORTCUT)"

  WriteRegStr HKLM "${UNINSTKEY}" "DisplayName" "$(APPTITLE)"
  WriteRegStr HKLM "${UNINSTKEY}" "DisplayIcon" "$INSTDIR\${EXE},0"
  WriteRegStr HKLM "${UNINSTKEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKLM "${UNINSTKEY}" "Publisher" "pakersoft.com"
  WriteRegStr HKLM "${UNINSTKEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKLM "${UNINSTKEY}" "UninstallString" '"$INSTDIR\Odinstaluj.exe"'
  WriteRegStr HKLM "${UNINSTKEY}" "QuietUninstallString" '"$INSTDIR\Odinstaluj.exe" /S'
  WriteRegDWORD HKLM "${UNINSTKEY}" "NoModify" 1
  WriteRegDWORD HKLM "${UNINSTKEY}" "NoRepair" 1
  ${GetSize} "$INSTDIR" "/S=0K" $0 $1 $2
  WriteRegDWORD HKLM "${UNINSTKEY}" "EstimatedSize" "$0"
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd

Function .onInstSuccess
  ${GetParameters} $R0
  ClearErrors
  ${GetOptions} $R0 "/RUN" $R1
  ${IfNot} ${Errors}
    StrCpy $On 1
  ${EndIf}
  ${If} ${Silent}
  ${AndIf} $On = 1
    ; po cichej aktualizacji klawiatura wraca w tle, na koncie użytkownika
    CreateShortCut "$INSTDIR\w tle.lnk" "$INSTDIR\${EXE}" "/tlo"
    Exec '"$WINDIR\explorer.exe" "$INSTDIR\w tle.lnk"'
  ${EndIf}
FunctionEnd

Function .onInit
  Call LangParse
  ${IfNot} ${RunningX64}
    MessageBox MB_ICONSTOP "$(M_X64)"
    Abort
  ${EndIf}
  SetRegView 64
FunctionEnd

Function un.onInit
  !insertmacro MUI_UNGETLANGUAGE
  SetRegView 64
FunctionEnd

Section "Uninstall"
  SetShellVarContext all
  !insertmacro Zamknij
  DeleteRegKey HKLM "Software\Microsoft\Windows\CurrentVersion\App Paths\${EXE}"
  DeleteRegKey HKLM "Software\Paker\Keyboard"
  ; autostart i pobrany model mowy wszystkich zalogowanych użytkowników; ustawienia i nauczone słowa zostają
  StrCpy $6 0
  ${Do}
    EnumRegKey $7 HKU "" $6
    ${If} $7 == ""
      ${ExitDo}
    ${EndIf}
    IntOp $6 $6 + 1
    DeleteRegValue HKU "$7\Software\Microsoft\Windows\CurrentVersion\Run" "PakerKeyboard"
    ReadRegStr $8 HKU "$7\Software\Microsoft\Windows\CurrentVersion\Explorer\Shell Folders" "Local AppData"
    ${If} $8 != ""
      RMDir /r "$8\Paker\Klawiatura\mowa"
      RMDir /r "$8\Paker\Klawiatura\okno"
    ${EndIf}
  ${Loop}
  !insertmacro PakerUsunSkroty "$INSTDIR\${EXE}" all
  Delete "$SMPROGRAMS\Keyboard and Voice Typing by Paker.lnk"
  Delete "$SMPROGRAMS\Klawiatura i Dyktowanie by Paker.lnk"
  Delete "$SMPROGRAMS\Tastatur und Diktat by Paker.lnk"
  Delete "$SMPROGRAMS\Clavier et dictée by Paker.lnk"
  Delete "$SMPROGRAMS\Teclado y dictado by Paker.lnk"
  Delete "$SMPROGRAMS\Tastiera e dettatura by Paker.lnk"
  Delete "$SMPROGRAMS\Teclado e ditado by Paker.lnk"
  Delete "$SMPROGRAMS\Toetsenbord en dicteren by Paker.lnk"
  Delete "$SMPROGRAMS\Klávesnice a diktování by Paker.lnk"
  Delete "$SMPROGRAMS\Klávesnica a diktovanie by Paker.lnk"
  Delete "$SMPROGRAMS\Клавіатура й диктування by Paker.lnk"
  Delete "$SMPROGRAMS\Клавиатура и диктовка by Paker.lnk"
  Delete "$SMPROGRAMS\Klavye ve Sesle Yazma by Paker.lnk"
  Delete "$SMPROGRAMS\键盘与语音输入 by Paker.lnk"
  ${un.GetFileName} "$INSTDIR" $0
  ${If} $0 == "Keyboard and Voice Typing by Paker"
    RMDir /r /REBOOTOK "$INSTDIR"
  ${Else}
    Delete "$INSTDIR\${EXE}"
    Delete "$INSTDIR\Odinstaluj.exe"
    RMDir "$INSTDIR"
  ${EndIf}
  DeleteRegKey HKLM "${UNINSTKEY}"
  System::Call 'shell32::SHChangeNotify(i 0x08000000, i 0, p 0, p 0)'
SectionEnd
