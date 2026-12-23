# Wdrożenie aplikacji webowej

Dokument dotyczy backendu Laravel, frontendu Vue i PostgreSQL.

## Stan wdrożenia

Repozytorium nie zawiera kompletnej konfiguracji produkcyjnej ani workflow automatycznie wdrażającego aplikację. `docker-compose.yml` jest konfiguracją developerską:

- frontend uruchamia serwer deweloperski Vite i wykonuje `npm install` przy starcie;
- backend i Nginx montują kod źródłowy z hosta;
- port PostgreSQL jest publikowany na hoście;
- `.env.example` ustawia `APP_ENV=local` i `APP_DEBUG=true`.

Nie używaj tej konfiguracji bezpośrednio na publicznym środowisku produkcyjnym. Przed wdrożeniem wybierz platformę i przygotuj dla niej obrazy lub usługę PHP-FPM, serwer WWW dla API, hosting statycznego frontendu oraz zarządzaną lub odizolowaną bazę PostgreSQL.

Workflow `.github/workflows/release.yml` tworzy GitHub Release po wypchnięciu tagu `v*`. Buduje frontend, ale nie publikuje artefaktów i nie wdraża aplikacji.

## Wymagane usługi

- **Frontend:** statyczne pliki z `frontend/dist`, serwowane przez HTTPS. Serwer powinien przekierowywać nieznane ścieżki SPA do `index.html`.
- **Backend:** PHP 8.3+ z wymaganymi rozszerzeniami z `docker/php/Dockerfile`, Composer dependencies z `backend/composer.json`, PHP-FPM oraz Nginx lub równoważny serwer WWW.
- **Baza danych:** PostgreSQL 16, dostępna dla backendu, ale nie wystawiona publicznie.
- **Poczta:** działający dostawca SMTP/API dla aktywacji kont i resetowania haseł. `MAIL_MAILER=log` nadaje się wyłącznie do developmentu.
- **Usługi zewnętrzne:** Photon dla geokodowania; OpenRouteService dla tras samochodowych wymaga klucza API.

## Konfiguracja środowiska

Ustaw wartości przez secret manager lub chronioną konfigurację platformy. Nie umieszczaj sekretów w repozytorium, obrazie frontendu ani logach.

Backend wymaga co najmniej:

| Zmienna | Ustawienie produkcyjne |
|---|---|
| `APP_ENV` | `production` |
| `APP_DEBUG` | `false` |
| `APP_KEY` | Unikalny, wygenerowany raz klucz aplikacji; zachowaj go przy kolejnych wdrożeniach |
| `APP_URL` | Publiczny adres API |
| `DB_CONNECTION` | `pgsql` |
| `DB_HOST`, `DB_PORT`, `DB_DATABASE`, `DB_USERNAME`, `DB_PASSWORD` | Dane dostępowe do produkcyjnej bazy |
| `FRONTEND_URL` | Publiczny adres frontendu używany m.in. w linkach resetowania hasła |
| `MAIL_*` | Produkcyjna konfiguracja dostawcy poczty; nie używaj `log` |
| `ROUTING_API_KEY` | Sekret ORS przechowywany wyłącznie po stronie backendu |
| `PHOTON_API_URL`, `PHOTON_REVERSE_API_URL` | Adresy instancji Photon, jeśli różnią się od wartości domyślnych |

Podczas budowania frontendu ustaw `VITE_API_BASE_URL` na publiczny adres API z prefiksem `/api/v1`, na przykład `https://api.example.com/api/v1`. Ta wartość jest osadzana w plikach klienta podczas builda.

## Procedura wydania

1. Skonfiguruj bazę, sieć, HTTPS, pocztę oraz zmienne środowiskowe opisane wyżej.
2. Zbuduj frontend z katalogu `frontend/`:

   ```bash
   npm ci
   npm run build
   ```

   Ustaw `VITE_API_BASE_URL` przed buildem. Opublikuj zawartość `frontend/dist` na hostingu statycznym.

3. Zainstaluj zależności backendu w obrazie lub środowisku wdrożeniowym z katalogu `backend/`:

   ```bash
   composer install --no-dev --prefer-dist --no-interaction --optimize-autoloader
   ```

   Wdrażaj niezmienny artefakt kodu i zależności. Nie montuj zapisywalnego katalogu repozytorium z hosta.

4. Wdróż backend z produkcyjną konfiguracją PHP-FPM i Nginx. Publicznie udostępnij tylko warstwę HTTPS/serwer WWW; portu PHP-FPM ani PostgreSQL nie wystawiaj do Internetu.
5. Przed migracją wykonaj kopię zapasową bazy. Następnie uruchom w katalogu backendu:

   ```bash
   php artisan migrate --force
   ```

   Nie uruchamiaj `migrate:fresh` ani seedera na bazie produkcyjnej.

6. Zweryfikuj `GET /api/v1/health`, logowanie, wysyłkę e-maili, dostęp do frontendu i podstawowy przepływ aplikacji. Sprawdź logi backendu i serwera WWW.

## Utrzymanie i bezpieczeństwo

- Wymuszaj HTTPS dla frontendu i API; ogranicz reguły sieciowe do wymaganych portów.
- Używaj silnych, unikalnych danych dostępowych do bazy i ogranicz uprawnienia konta aplikacyjnego.
- Wykonuj regularne kopie PostgreSQL i okresowo sprawdzaj możliwość ich odtworzenia.
- Monitoruj błędy API, dostępność poczty i limity zewnętrznych usług geokodowania oraz tras.
- Nie włączaj debugowania (`APP_DEBUG=true`) na produkcji i nie zapisuj tokenów ani sekretów w logach.
- Przed aktualizacją zależności lub migracją sprawdź workflow CI oraz przygotuj procedurę odtworzenia poprzedniego artefaktu. Migracje wymagające zmian danych mogą wymagać osobnego planu cofnięcia.

## Brakujące elementy automatyzacji

Przed wdrożeniem cyklicznym należy dodać konfigurację produkcyjnych obrazów/hostingu, zarządzanie sekretami oraz workflow publikujący i wdrażający wersjonowane artefakty na wybraną platformę. Obecny workflow release tworzy wyłącznie stronę wydania GitHub.
