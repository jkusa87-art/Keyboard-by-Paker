# Klawiatura i instalator na prawdziwym Windows: pisanie do innego programu, dotyk, hasło, dyktowanie, aktualizacja, usunięcie.
param([string]$Setup, [string]$Out = 'win', [string]$Pcm = '')
$ErrorActionPreference = 'Stop'; New-Item -ItemType Directory -Force $Out | Out-Null
Add-Type -AssemblyName System.Windows.Forms, System.Drawing
Add-Type @'
using System; using System.Runtime.InteropServices; using System.Threading;
public static class U {
  [DllImport("user32.dll", CharSet=CharSet.Unicode)] public static extern IntPtr FindWindow(string c, string t);
  [DllImport("user32.dll")] public static extern bool IsWindowVisible(IntPtr h);
  [DllImport("user32.dll")] public static extern bool SetForegroundWindow(IntPtr h);
  [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
  [DllImport("user32.dll")] public static extern bool SetCursorPos(int x, int y);
  [DllImport("user32.dll")] public static extern void mouse_event(uint f, int x, int y, uint d, UIntPtr e);
  [DllImport("user32.dll")] public static extern bool SetProcessDPIAware(); [DllImport("user32.dll")] static extern int GetSystemMetrics(int i);
  public static void Click(int x, int y) { SetCursorPos(x, y); Thread.Sleep(25); mouse_event(2,0,0,0,UIntPtr.Zero); Thread.Sleep(35); mouse_event(4,0,0,0,UIntPtr.Zero); Thread.Sleep(45); }
  public static void Glide(int[] p) { SetCursorPos(p[0], p[1]); Thread.Sleep(40); mouse_event(2,0,0,0,UIntPtr.Zero); Thread.Sleep(20); for (int i = 2; i < p.Length; i += 2) for (int k = 1; k <= 8; k++) { int x = p[i-2] + (p[i]-p[i-2])*k/8, y = p[i-1] + (p[i+1]-p[i-1])*k/8; mouse_event(0x8001, x * 65536 / GetSystemMetrics(0) + 1, y * 65536 / GetSystemMetrics(1) + 1, 0, UIntPtr.Zero); Thread.Sleep(12); } mouse_event(4,0,0,0,UIntPtr.Zero); Thread.Sleep(60); }
  [StructLayout(LayoutKind.Sequential)] struct PT { public int x, y; } [StructLayout(LayoutKind.Sequential)] struct RC { public int l, t, r, b; }
  [StructLayout(LayoutKind.Sequential)] struct PI { public uint type, id, frame, flags; public IntPtr dev, target; public PT px, hi, pxr, hir; public uint time, hist; public int data; public uint keys; public ulong perf; public uint change; }
  [StructLayout(LayoutKind.Sequential)] struct TI { public PI p; public uint flags, mask; public RC contact, raw; public uint orient, pressure; }
  [DllImport("user32.dll", SetLastError=true)] static extern bool InitializeTouchInjection(uint n, uint mode); [DllImport("user32.dll", SetLastError=true)] static extern bool InjectTouchInput(uint n, TI[] t);
  static bool init; static bool One(int x, int y, uint f) { var t = new TI { mask = 7, orient = 90, pressure = 32000 }; t.p.type = 2; t.p.px.x = x; t.p.px.y = y; t.contact = new RC { l = x-2, t = y-2, r = x+2, b = y+2 }; t.p.flags = f; return InjectTouchInput(1, new[]{t}); }
  public static string Touch(params int[] p) { if (!init) { if (!InitializeTouchInjection(4, 3)) return "init " + Marshal.GetLastWin32Error(); init = true; } if (!One(p[0], p[1], 0x10006)) return "dol " + Marshal.GetLastWin32Error(); Thread.Sleep(20); for (int i = 2; i < p.Length; i += 2) for (int k = 1; k <= 8; k++) { One(p[i-2] + (p[i]-p[i-2])*k/8, p[i-1] + (p[i+1]-p[i-1])*k/8, 0x20006); Thread.Sleep(10); } int n = p.Length; Thread.Sleep(20); if (!One(p[n-2], p[n-1], 0x40000)) return "gora " + Marshal.GetLastWin32Error(); Thread.Sleep(80); return "ok"; }
}
'@
[U]::SetProcessDPIAware() | Out-Null; $enc = New-Object Text.UTF8Encoding $false
function Shot($n) { $b = [System.Windows.Forms.Screen]::PrimaryScreen.Bounds; $i = New-Object System.Drawing.Bitmap $b.Width, $b.Height; $g = [System.Drawing.Graphics]::FromImage($i); $g.CopyFromScreen(0, 0, 0, 0, $i.Size); $i.Save("$PWD\$Out\$n.png"); $g.Dispose(); $i.Dispose() }
$script:bad = 0
function Check($n, $ok) { if ($ok) { Write-Host "OK   $n" } else { Write-Host "::error::BLAD: $n"; $script:bad++; Shot "blad-$($script:bad)" } }
function Eq($n, $want, $got) { Check "$n$(if ($want -cne $got) { ": '$got' zamiast '$want'" })" ($want -ceq $got) }
$name = 'Keyboard and Voice Typing by Paker'; $dir = "$env:ProgramFiles\$name"; $exe = "$dir\Keyboard by Paker.exe"; $key = 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\PakerKeyboard'; $run = 'HKCU:\Software\Microsoft\Windows\CurrentVersion\Run'; $v = (Get-Content wersja.json -Raw | ConvertFrom-Json).version; $Setup = (Resolve-Path $Setup).Path
function Alive { $null -ne (Get-Process 'Keyboard by Paker' -ErrorAction SilentlyContinue) }

(New-Object -ComObject Shell.Application).MinimizeAll(); Start-Sleep 2
$p = Start-Process $Setup '/LANG=1045' -PassThru; Start-Sleep 5; Shot '01-instalator'; Stop-Process $p -Force; Start-Sleep 1
Start-Process $Setup '/S' -Wait; Check 'pliki' (Test-Path $exe); Eq 'wersja w rejestrze' $v (Get-ItemProperty $key).DisplayVersion; Eq 'wersja pliku' $v ((Get-Item $exe).VersionInfo.ProductVersion); Check 'skrot w menu Start' ((Get-ChildItem "$env:ProgramData\Microsoft\Windows\Start Menu\Programs\*Paker.lnk").Count -ge 1); Check 'cicha instalacja nie uruchamia' (-not (Alive))
Get-Process | Where-Object MainWindowTitle -eq 'System Properties' | ForEach-Object { $_.CloseMainWindow() | Out-Null }
Start-Process $exe; Start-Sleep 12; Shot '02-pierwsze-uruchomienie'; [U]::Click(420, 652); Start-Sleep 2; Shot '02b-ustawienia'; Check 'pierwsze uruchomienie' (Alive); Check 'autostart wlaczony domyslnie' ((Get-ItemProperty $run).PakerKeyboard -like '*Keyboard by Paker.exe*/tlo'); $log0 = "$env:LOCALAPPDATA\Paker\Klawiatura\dziennik.txt"; if (Test-Path $log0) { Get-Content $log0 }
Start-Process $Setup '/S' -Wait; Start-Sleep 6; Check 'cicha aktualizacja wznawia program' (Alive)
Start-Process $exe '/zakoncz' -Wait; Start-Sleep 2; Check 'zakonczenie' (-not (Alive))

$h = "$env:RUNNER_TEMP\klaw"; New-Item -ItemType Directory -Force $h | Out-Null; $env:PAKER_KLAWIATURA = $h; $env:PAKER_TEST_LOG = "$h\uklad.txt"
[IO.File]::WriteAllText("$h\ustawienia.json", '{"first":"0","lang":"pl","langs":"pl,en","theme":"light","size":1}', $enc)
$pole = "$h\pole.txt"; $csc = "$env:WINDIR\Microsoft.NET\Framework64\v4.0.30319\csc.exe"; & $csc /nologo /target:winexe /r:System.Windows.Forms.dll /r:System.Drawing.dll "/out:$h\pole.exe" desktop\tests\Pole.cs; $pp = Start-Process "$h\pole.exe" "`"$pole`"" -PassThru; Start-Sleep 2
Start-Process $exe '/pokaz'; Start-Sleep 6
function Lay { for ($i = 0; $i -lt 10; $i++) { try { return ,([IO.File]::ReadAllLines("$h\uklad.txt")) } catch { Start-Sleep -Milliseconds 40 } } }
function Pt([int]$c) { $l = (Lay)[0] -split ' '; foreach ($k in $l[3..($l.Length - 1)]) { $q = $k -split ':'; if ([int]$q[0] -eq $c) { return [int]$q[1], [int]$q[2] } }; throw "brak klawisza $c" }
$SPACE = -4; $DEL = -2; $SHIFT = -1; $VK = -1000
function Tap([int]$c) { $q = Pt $c; [U]::Click($q[0], $q[1]) }
function Pisz([string]$s) { foreach ($c in $s.ToCharArray()) { if ($c -eq ' ') { Tap $SPACE } else { Tap ([int]$c) } } }
function Glide([string]$s) { $a = @(); foreach ($c in $s.ToCharArray()) { $a += Pt ([int]$c) }; [U]::Glide([int[]]$a) }
function Hot($id) { foreach ($l in (Lay)) { $q = $l -split "`t"; if ($q[0] -eq $id) { [U]::Click([int]$q[1], [int]$q[2]); return } }; throw "brak przycisku $id" }
function Read1 { Start-Sleep -Milliseconds 700; ([IO.File]::ReadAllText($pole) -split "`u{1}")[0] -replace "`r", '' }
function Read2 { Start-Sleep -Milliseconds 700; ([IO.File]::ReadAllText($pole) -split "`u{1}")[1] }
function New1($t = '') { [IO.File]::WriteAllText("$pole.cmd", $t, $enc); Start-Sleep -Milliseconds 400; [U]::Click(600, 160); Start-Sleep -Milliseconds 900 }
Shot '03-klawiatura'; $fg = [U]::FindWindow([NullString]::Value, 'Pole probne'); [U]::SetForegroundWindow($fg) | Out-Null
New1; Pisz 'zolw'; Shot '04-podpowiedzi'; Pisz ' '; Eq 'poprawka zolw' 'Żółw ' (Read1); Check 'klawiatura nie zabiera okna' ([U]::GetForegroundWindow() -eq $fg)
for ($i = 1; $i -le 8; $i++) { New1; Pisz 'ktury '; Eq "autokorekta $i" 'Który ' (Read1) }; Tap $DEL; Eq 'cofniecie poprawki' 'Ktury ' (Read1)
New1; Glide 'dzisiaj'; Glide 'jest'; Eq 'przesuwanie' 'Dzisiaj jest' (Read1)
New1 'Ala ma '; Pisz 'kota '; Eq 'zna tekst sprzed kursora' 'Ala ma kota ' (Read1)
New1 'Koniec. '; Pisz 'teraz '; Eq 'wielka litera po kropce' 'Koniec. Teraz ' (Read1)
Set-Clipboard 'wklejone'; New1; Tap ($VK - 0x11); Tap ([int][char]'v'); Eq 'Ctrl + V' 'wklejone' (Read1)
New1; [U]::Click(300, 210); Start-Sleep -Milliseconds 1200; Shot '05-haslo'; Pisz 'zolw '; Eq 'haslo bez poprawek' 'zolw ' (Read2)
New1; Set-Clipboard 'InPost: Twoja paczka zostala wstrzymana z powodu niedoplaty 1,99 zl. Ureguluj: https://inpost-doplata.top/a1'; Start-Sleep 1; Shot '06-schowek-ostrzezenie'; Hot 'wklej'; Start-Sleep 1; Shot '07-oszustwo'; Eq 'podejrzany tekst nie wklejony' '' (Read1); Hot 'niewklejaj'
New1; Set-Clipboard 'Spotkanie o 17'; Start-Sleep 1; Hot 'wklej'; Eq 'wklejanie' 'Spotkanie o 17' (Read1)
Hot 'ukryj'; Start-Sleep 1; $r = [U]::Touch(300, 110); Start-Sleep 2; Shot '08-po-dotyku'; $kw = [U]::FindWindow([NullString]::Value, 'Keyboard by Paker'); Check "dotkniecie pola otwiera klawiature ($r)" ([U]::IsWindowVisible($kw))
if ($r -eq 'ok') { New1; foreach ($c in 'dobry'.ToCharArray()) { $q = Pt ([int]$c); [U]::Touch($q[0], $q[1]) | Out-Null }; $q = Pt $SPACE; [U]::Touch($q[0], $q[1]) | Out-Null; Eq 'pisanie dotykiem' 'Dobry ' (Read1); New1; foreach ($w in 'dzisiaj', 'jest') { $a = @(); foreach ($c in $w.ToCharArray()) { $a += Pt ([int]$c) }; [U]::Touch([int[]]$a) | Out-Null }; Eq 'przesuwanie palcem' 'Dzisiaj jest' (Read1) }
Start-Process $exe '/ustawienia'; Start-Sleep 9; Shot '09-ustawienia'; Get-Process msedgewebview2 -ErrorAction SilentlyContinue | Measure-Object | ForEach-Object { Check 'okno ustawien (WebView2)' ($_.Count -gt 0) }
if ($Pcm) {
  New-Item -ItemType Directory -Force "$h\mowa" | Out-Null; Copy-Item mowa\* "$h\mowa\"; Set-Content "$h\mowa\gotowe" ''
  Start-Process $exe @('/mowa', "`"$((Resolve-Path $Pcm).Path)`"", "`"$h\wynik.txt`"") -Wait; $t = [IO.File]::ReadAllText("$h\wynik.txt"); Check "rozpoznawanie mowy: $t" ($t.Length -gt 20)
  Start-Process $exe '/zakoncz' -Wait; Start-Sleep 2; $j = [IO.File]::ReadAllText("$h\ustawienia.json") | ConvertFrom-Json; $j | Add-Member voice offline -Force; $j | Add-Member theme dark -Force; [IO.File]::WriteAllText("$h\ustawienia.json", ($j | ConvertTo-Json), $enc); $env:PAKER_TEST_PCM = (Resolve-Path $Pcm).Path; Start-Process $exe '/pokaz'; Start-Sleep 6; [U]::SetForegroundWindow($fg) | Out-Null; New1; Hot 'mikrofon'; Start-Sleep 3; Shot '10-dyktowanie'; Start-Sleep 25; $t = Read1; Shot '11-podyktowane'; Check "dyktowanie do pola: $t" ($t.Length -gt 20)
}
if (Test-Path "$h\dziennik.txt") { Write-Host '--- dziennik'; Get-Content "$h\dziennik.txt" }
$pp | Stop-Process -Force
Start-Process "$dir\Odinstaluj.exe" '/S' -Wait; for ($i = 0; $i -lt 40 -and (Test-Path $exe); $i++) { Start-Sleep 1 }; Start-Sleep 2
Check 'odinstalowany' (-not (Test-Path $exe) -and -not (Test-Path $key)); Check 'folder usuniety' (-not (Test-Path $dir)); Check 'autostart usuniety' (-not (Get-ItemProperty $run).PakerKeyboard); Check 'skroty usuniete' (-not (Get-ChildItem "$env:ProgramData\Microsoft\Windows\Start Menu\Programs\*Paker.lnk")); Check 'program nie dziala' (-not (Alive))
Write-Host "bledow: $($script:bad)"; exit $script:bad
