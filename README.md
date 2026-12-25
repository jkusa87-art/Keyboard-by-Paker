# Klawiatura i Dyktowanie by Paker

Klawiatura na telefony i tablety z Androidem 8 lub nowszym oraz na laptopy i tablety z Windows 10/11 (64-bit), także z ekranem dotykowym. **Wersja testowa.** [English](README.en.md)

- **Pisanie przesuwaniem palca** i stukaniem, podpowiedzi następnych słów, 13 języków, dwa języki naraz
- **Autokorekta** w trzech stopniach: uzupełnia ą, ż, ó, rozdziela „napewno”, a cofnięta poprawka już nie wraca
- **Dyktowanie** przez system albo bez internetu (model mowy 672 MB; telefon z co najmniej 6 GB, komputer z 8 GB RAM)
- **Schowek** z historią, własne **skróty** („adr” → cały adres), emoji, rząd cyfr
- Bardzo duże klawisze dla seniora, pisanie jedną ręką, klawiatura dzielona na tablecie
- **Ostrzeżenia przed oszustwami** przy wklejaniu wiadomości i linków oraz przy wpisywaniu kodu BLIK i numeru karty
- **Windows:** pływające okno albo pasek na dole, klawisze Esc, Tab, Ctrl, Win, Alt i strzałki, otwieranie po dotknięciu pola
- Wpisany tekst nie wychodzi z urządzenia: [prywatność](PRIVACY.md)

Pobierz: [pakersoft.com](https://pakersoft.com/) albo Menedżer aplikacji Paker.

## Co jeszcze nie działa idealnie

- Ukraiński ma mniejszy słownik (33 tys. słów) niż pozostałe języki; pisania po chińsku nie ma.
- W Windows klawiatura nie działa w programach uruchomionych jako administrator ani na ekranie logowania.
- Klawiatura nie współpracuje jeszcze z czytnikiem ekranu TalkBack.

## Budowanie

`./sync.sh`, `tools/sherpa.sh`, potem `gradle assembleRelease` w `android/`. Windows: `dotnet build desktop/Keyboard.csproj -c Release -o desktop/publish` i `makensis desktop/installer/keyboard.nsi`. Słowniki: `tools/ngramy.py` → `tools/czysc.py` → `tools/BuildDict.kt`. Testy: `tests/`.

© 2026 PakerSoft · [pakersoft.com](https://pakersoft.com/) · uwagi: pakersoft@gmail.com
