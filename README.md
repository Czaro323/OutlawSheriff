# OutlawSheriff

## Budowanie
Lokalnie (JDK 21 + Gradle 8): `gradle build`, jar w `build/libs/`.
Bez instalowania: wgraj zawartość folderu do repozytorium na GitHub (razem z `.github`),
zakładka Actions -> build -> pobierz artefakt OutlawSheriff.

## Po aktualizacji z wersji 1
Usuń w `plugins/OutlawSheriff` pliki `config.yml` i `messages.yml` (i `locations.yml` - miejsca ustawia się od nowa).

## Pierwsze ustawienie (dla każdego miasta: saint_denver, gold_valley, silver_creek)
1. `/szeryf gold_valley setzone`, `setrelease`, `setcell 1` (stój w danym miejscu)
2. `/szeryf gold_valley mianuj NICK sheriff`
3. Gracz wpisuje `/szeryf służba`
4. Plakat: stań plecami do ściany i `/wanted gold_valley setposter 1`

## Komendy
| Komenda | Kto |
|---|---|
| /szeryf służba | mianowani |
| /szeryf <miasto> mianuj NICK sheriff/deputy | admin, szeryf Saint Denver (szeryf miasta: tylko deputy) |
| /szeryf zwolnij NICK | admin, szeryf (deputy) |
| /szeryf <miasto> setzone, setrelease, setcell, delcell | outlaw.admin |
| /szeryf <miasto> release, uncuff, stars, crime | służby z tego miasta i Saint Denver |
| /wanted | wszyscy (lista w GUI) |
| /wanted <miasto> NICK KWOTA zywy/martwy POWÓD | służby |
| /wanted <miasto> trop/usun NICK | służby |
| /kaucja [NICK] | wszyscy |
| /kartoteka [NICK] | swoja: wszyscy, cudza: służby |

## Obsługa
- Kajdanki: PPM zakuwa (2 s), PPM na zakutym prowadzi/puszcza, Shift+PPM rozkuwa.
  Rozkuć może ten, kto zakuł, albo dowolny Sheriff/Deputy.
- Odznaka PPM: lista służb w promieniu 5 bloków.
- Lasso PPM: rzut pętlą. Ofiara kuca 8 razy albo ktoś tnie nożycami.
- Areszt: prowadź zakutego w okrąg przy komisariacie.

Placeholdery: %outlawsheriff_stars%, %outlawsheriff_bounty%, %outlawsheriff_jailtime%
