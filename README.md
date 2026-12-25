# Klawiatura i Dyktowanie by Paker

Klawiatura na telefony i tablety z Androidem 8 lub nowszym. **Wersja testowa.** [English](README.en.md)

- **Pisanie przesuwaniem palca** i stukaniem, podpowiedzi następnych słów, 13 języków, dwa języki naraz
- **Autokorekta** w trzech stopniach: uzupełnia ą, ż, ó, rozdziela „napewno”, a cofnięta poprawka już nie wraca
- **Dyktowanie** przez telefon albo bez internetu (model mowy 672 MB, telefon z co najmniej 6 GB RAM)
- **Schowek** z historią, własne **skróty** („adr” → cały adres), emoji, rząd cyfr
- Bardzo duże klawisze dla seniora, pisanie jedną ręką, klawiatura dzielona na tablecie
- **Ostrzeżenia przed oszustwami** przy wklejaniu wiadomości i linków oraz przy wpisywaniu kodu BLIK i numeru karty
- Wpisany tekst nie wychodzi z telefonu: [prywatność](PRIVACY.md)

Pobierz: [pakersoft.com](https://pakersoft.com/) albo Menedżer aplikacji Paker.

## Co jeszcze nie działa idealnie

- Ukraiński ma mniejszy słownik (33 tys. słów) niż pozostałe języki; pisania po chińsku nie ma.
- Klawiatura nie współpracuje jeszcze z czytnikiem ekranu TalkBack.

## Budowanie

`./sync.sh`, `tools/sherpa.sh`, potem `gradle assembleRelease` w `android/`. Słowniki: `tools/ngramy.py` → `tools/czysc.py` → `tools/BuildDict.kt`. Testy: `tests/`.

© 2026 PakerSoft · [pakersoft.com](https://pakersoft.com/) · uwagi: pakersoft@gmail.com
