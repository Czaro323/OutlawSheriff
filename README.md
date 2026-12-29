# OutlawSheriff

## Budowanie
Lokalnie (JDK 21 + Gradle 8): `gradle build`, jar w `build/libs/`.
Bez instalowania: wgraj zawartość folderu do repozytorium na GitHub (razem z `.github`),
zakładka Actions -> build -> pobierz artefakt OutlawSheriff.

## Po aktualizacji do 3.0
Usuń `config.yml` i `messages.yml`. Plakaty ustaw od nowa. Stare kapelusze i odznaki wyrzuć i pobierz nowe (`/szeryf służba`).

## Ustawienie
1. `/szeryf <miasto> setzone|setrelease|setcell 1`, `/szeryf <miasto> mianuj NICK sheriff`, `/szeryf służba`
2. NPC policji: `/npc action NAZWA RIGHT_CLICK add console_command policja {player}`
3. NPC pasera: `/npc action NAZWA RIGHT_CLICK add console_command paser {player}`
4. Sklepy: `/sklep edytuj paser` lub `policja`
5. Plakat: patrz na ścianę i `/wanted setposter 1`

## Komendy
- `/wanted`, `/wanted NICK KWOTA zywy|martwy POWÓD`, `/wanted trop|usun NICK`, `/wanted setposter|delposter ID`
- `/szeryf odblokuj NICK` (admin) - czyści więzienie i kajdanki
- `/kaucja`, `/kartoteka`

## Zasady
- Władzę daje kapelusz na głowie + odznaka. Zdobyty mundur = przebranie.
- Zakuty: PPM kajdankami lub pustą ręką otwiera menu. Kajdanki mają 2 użycia.

Placeholdery: %outlawsheriff_stars%, %outlawsheriff_bounty%, %outlawsheriff_jailtime%
