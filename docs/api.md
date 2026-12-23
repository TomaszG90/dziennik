# API aplikacji

## Zakres i wersjonowanie

API aplikacji jest udostępniane pod prefiksem `/api/v1`. Nowe endpointy aplikacyjne powinny być dodawane w tej przestrzeni wersji.

Maszynowym źródłem kontraktu jest [`shared/openapi.yaml`](../shared/openapi.yaml), eksportowany z backendu przez Laravel Scramble. Zawiera aktualne ścieżki, parametry, schematy żądań i odpowiedzi. Ten dokument opisuje główne przepływy i przykłady; w razie rozbieżności sprawdź implementację backendu i wygenerowany kontrakt.

Wszystkie endpointy poniżej są dostępne w aktualnym API. Endpointy wymagające uwierzytelnienia korzystają z tokenów Sanctum przesyłanych jako `Authorization: Bearer {token}`, chyba że wskazano inaczej.

## Endpointy

### `GET /api/v1/health`

Kontrolny endpoint dostępności API. Nie wymaga uwierzytelnienia.

Przykładowa odpowiedź `200 OK`:

```json
{
  "status": "ok",
  "timestamp": "2026-10-29T17:00:00+00:00"
}
```

`timestamp` jest czasem wygenerowania odpowiedzi w formacie ISO 8601.

### `POST /api/v1/auth/register`

Rejestracja nowego użytkownika. Nie wymaga uwierzytelnienia.

**Żądanie:**

```json
{
  "name": "John Doe",
  "email": "john@example.com",
  "password": "Password123!",
  "password_confirmation": "Password123!",
  "profile_visibility": "public"
}
```

Pola:
- `name` (string, required): imię i nazwisko użytkownika, max 255 znaków
- `email` (string, required): adres e-mail, musi być unikalny w systemie, max 255 znaków
- `password` (string, required): hasło, musi być potwierdzone w `password_confirmation`
- `password_confirmation` (string, required): potwierdzenie hasła
- `profile_visibility` (string, required): widoczność profilu, wartości: `public` lub `private`

Podczas rejestracji backend losuje plik PNG z `backend/public/avatars` i zapisuje jego nazwę w `avatar_path` (np. `3.png`).

**Odpowiedź sukcesu `201 Created`:**

```json
{
  "data": {
    "id": 1,
    "name": "John Doe",
    "email": "john@example.com",
    "first_name": null,
    "last_name": null,
    "city": null,
    "birth_date": null,
    "avatar_path": "3.png",
    "profile_visibility": "public",
    "privacy_settings": {
      "name": false,
      "email": false,
      "firstName": false,
      "lastName": false,
      "city": false,
      "birthDate": false,
      "avatar": false
    },
    "created_at": "2026-10-29T17:00:00+00:00",
    "updated_at": "2026-10-29T17:00:00+00:00"
  }
}
```

**Odpowiedź błędu walidacji `422 Unprocessable Entity`:**

```json
{
  "message": "The name field is required.",
  "errors": {
    "name": ["The name field is required."]
  }
}
```

### `POST /api/v1/auth/login`

Logowanie użytkownika. Nie wymaga uwierzytelnienia. Zwraca token Sanctum do użycia w kolejnych żądaniach.

**Żądanie:**

```json
{
  "email": "john@example.com",
  "password": "Password123!"
}
```

Pola:
- `email` (string, required): adres e-mail użytkownika
- `password` (string, required): hasło użytkownika

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "user": {
      "id": 1,
      "name": "John Doe",
      "email": "john@example.com",
      "first_name": null,
      "last_name": null,
      "city": null,
      "birth_date": null,
      "avatar_path": "3.png",
      "profile_visibility": "public",
      "privacy_settings": {
        "name": false,
        "email": false,
        "firstName": false,
        "lastName": false,
        "city": false,
        "birthDate": false,
        "avatar": false
      },
      "created_at": "2026-10-29T17:00:00+00:00",
      "updated_at": "2026-10-29T17:00:00+00:00"
    },
    "token": "1|abcdef123456..."
  }
}
```

`token` to plain-text token Sanctum, który należy używać w nagłówku `Authorization: Bearer {token}`.

**Odpowiedź błędu walidacji `422 Unprocessable Entity`:**

```json
{
  "message": "The provided credentials are incorrect.",
  "errors": {
    "email": ["The provided credentials are incorrect."]
  }
}
```

### `POST /api/v1/auth/logout`

Wylogowanie użytkownika. Wymaga uwierzytelnienia (token w nagłówku `Authorization: Bearer {token}`). Usuwa bieżący token.

**Żądanie:**

Brak danych w ciele żądania. Wymaga nagłówka `Authorization: Bearer {token}`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "message": "Successfully logged out"
}
```

**Odpowiedź błędu autoryzacji `401 Unauthorized`:**

```json
{
  "message": "Unauthenticated."
}
```

### `POST /api/v1/forgot-password`

Wysyła e-mail z jednorazowym linkiem do zmiany hasła. Nie wymaga uwierzytelnienia.

**Żądanie:**

```json
{
  "email": "john@example.com"
}
```

Po kliknięciu w link użytkownik trafia do widoku `/reset-password` we frontendzie z parametrami `token` i `email`.

**Odpowiedź `200 OK`:**

```json
{
  "message": "Jeśli konto z podanym adresem istnieje, otrzymasz wiadomość z linkiem do zmiany hasła."
}
```

Ta sama odpowiedź jest zwracana, gdy adres nie jest przypisany do konta, aby nie ujawniać, którzy użytkownicy są zarejestrowani. Wysłanie kolejnych wiadomości jest ograniczone do 6 żądań na minutę z jednego adresu IP; broker haseł dodatkowo ogranicza ponowne generowanie tokenu dla danego konta.

**Odpowiedź błędu walidacji `422 Unprocessable Entity`:**

Zwracana, gdy pole `email` jest nieobecne lub nie zawiera prawidłowego adresu e-mail.

### `POST /api/v1/reset-password`

Zmienia hasło przy użyciu tokenu otrzymanego e-mailem. Nie wymaga uwierzytelnienia.

**Żądanie:**

```json
{
  "email": "john@example.com",
  "token": "token-from-email",
  "password": "NewPassword123!",
  "password_confirmation": "NewPassword123!"
}
```

`password` musi spełniać domyślne reguły siły haseł aplikacji, a `password_confirmation` musi być z nim zgodne. Po udanej zmianie token resetujący i wszystkie tokeny Sanctum użytkownika zostają unieważnione.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "message": "Hasło zostało zmienione."
}
```

Nieprawidłowy, wygasły lub wykorzystany token zwraca `422 Unprocessable Entity` z błędem pola `email`. Nieprawidłowe dane żądania zwracają `422` z błędami walidacji.

### `GET /api/v1/me`

Podgląd danych profilu zalogowanego użytkownika. Wymaga uwierzytelnienia (token w nagłówku `Authorization: Bearer {token}`).

**Żądanie:**

Brak danych w ciele żądania. Wymaga nagłówka `Authorization: Bearer {token}`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "id": 1,
    "name": "John Doe",
    "email": "john@example.com",
    "first_name": null,
    "last_name": null,
    "city": null,
    "birth_date": null,
    "avatar_path": "3.png",
    "profile_visibility": "public",
    "privacy_settings": {
      "name": false,
      "email": false,
      "firstName": false,
      "lastName": false,
      "city": false,
      "birthDate": false,
      "avatar": false
    },
    "created_at": "2026-10-29T17:00:00+00:00",
    "updated_at": "2026-10-29T17:00:00+00:00"
  }
}
```

`privacy_settings` zawiera ustawienia widoczności jako wartości logiczne. Jego klucze (`name`, `email`, `firstName`, `lastName`, `city`, `birthDate`, `avatar`) odpowiadają bezpośrednio kluczom frontendu. Pola profilu są zapisane w bazie jako `first_name`, `last_name`, `city`, `birth_date` i `avatar_path`; `firstName` odpowiada `first_name`, `birthDate` — `birth_date`, a `avatar` — `avatar_path`.

**Odpowiedź błędu autoryzacji `401 Unauthorized`:**

```json
{
  "message": "Unauthenticated."
}
```

### `PATCH /api/v1/me`

Edycja danych profilu zalogowanego użytkownika. Wymaga uwierzytelnienia (token w nagłówku `Authorization: Bearer {token}`). Wszystkie pola są opcjonalne — aktualizowane są tylko przesłane.

**Żądanie:**

```json
{
  "name": "John Doe",
  "email": "john@example.com",
  "password": "NewPassword123!",
  "password_confirmation": "NewPassword123!",
  "profile_visibility": "private"
}
```

Pola:
- `name` (string, optional): imię i nazwisko użytkownika, max 255 znaków
- `email` (string, optional): adres e-mail, musi być unikalny w systemie, max 255 znaków
- `password` (string, optional): nowe hasło, musi być potwierdzone w `password_confirmation`
- `password_confirmation` (string, wymagane przy zmianie `password`): potwierdzenie hasła
- `profile_visibility` (string, optional): widoczność profilu, wartości: `public` lub `private`

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "id": 1,
    "name": "John Doe",
    "email": "john@example.com",
    "first_name": null,
    "last_name": null,
    "city": null,
    "birth_date": null,
    "avatar_path": "3.png",
    "profile_visibility": "private",
    "privacy_settings": {
      "name": false,
      "email": false,
      "firstName": false,
      "lastName": false,
      "city": false,
      "birthDate": false,
      "avatar": false
    },
    "created_at": "2026-10-29T17:00:00+00:00",
    "updated_at": "2026-10-31T10:00:00+00:00"
  }
}
```

**Odpowiedź błędu walidacji `422 Unprocessable Entity`:**

```json
{
  "message": "The email has already been taken.",
  "errors": {
    "email": ["The email has already been taken."]
  }
}
```

**Odpowiedź błędu autoryzacji `401 Unauthorized`:**

```json
{
  "message": "Unauthenticated."
}
```

### Publiczne profile

Poniższe endpointy nie wymagają uwierzytelnienia i są dostępne również dla niezalogowanych użytkowników. Zwracają wyłącznie profile z `profile_visibility: "public"`. Dla prywatnego lub nieistniejącego profilu endpointy szczegółów, podróży, mapy i statystyk zwracają `404 Not Found`. Profile nie mają osobnego ustawienia widoczności podróży — podróże, mapa i statystyki są udostępniane razem z profilem publicznym.

#### `GET /api/v1/public/users`

Zwraca stronicowaną listę publicznych profili (20 na stronę), uporządkowaną według ID. Opcjonalny parametr `search` (string, maks. 100 znaków) wyszukuje po nazwie, imieniu, nazwisku lub mieście, ale tylko w polach oznaczonych przez użytkownika jako publiczne. Odpowiedź zawiera standardowe pola paginacji Laravel (`links`, `meta`). Każdy profil zawiera `id`, `created_at` oraz tylko te pola profilu, które użytkownik oznaczył jako publiczne: `name`, `first_name`, `last_name`, `city`, `birth_date`, `avatar_path`. Adres e-mail nie jest zwracany.

Przykład wyszukiwania: `GET /api/v1/public/users?search=Warszawa`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": [
    {
      "id": 12,
      "name": "Jan Kowalski",
      "city": "Warszawa",
      "created_at": "2026-10-29T17:00:00.000000Z"
    }
  ],
  "links": {
    "first": "http://localhost/api/v1/public/users?page=1",
    "last": "http://localhost/api/v1/public/users?page=1",
    "prev": null,
    "next": null
  },
  "meta": {
    "current_page": 1,
    "from": 1,
    "last_page": 1,
    "links": [],
    "path": "http://localhost/api/v1/public/users",
    "per_page": 20,
    "to": 1,
    "total": 1
  }
}
```

#### `GET /api/v1/public/users/{user}`

Zwraca publiczne dane profilu użytkownika o podanym ID. Format pola `data` jest taki sam jak element listy profili.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "id": 12,
    "name": "Jan Kowalski",
    "city": "Warszawa",
    "created_at": "2026-10-29T17:00:00.000000Z"
  }
}
```

#### `GET /api/v1/public/users/{user}/trips`

Zwraca podróże publicznego profilu, uporządkowane według daty rozpoczęcia. Każdy element zawiera `id`, `name`, `start_date`, `end_date`, `description`, `created_at` i `updated_at`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": [
    {
      "id": 34,
      "name": "Podróż do Berlina",
      "start_date": "2026-06-01",
      "end_date": "2026-06-05",
      "description": null,
      "created_at": "2026-06-01T10:00:00.000000Z",
      "updated_at": "2026-06-01T10:00:00.000000Z"
    }
  ]
}
```

#### `GET /api/v1/public/users/{user}/map`

Zwraca dane mapowe publicznego profilu w strukturze `data.trips`, `data.places` i `data.legs`. Podróże zawierają `id`, `name`, `start_date` i `end_date`; miejsca i odcinki są płaskimi listami powiązanymi przez `trip_id` i zawierają również `trip_name`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "trips": [
      { "id": 34, "name": "Podróż do Berlina", "start_date": "2026-06-01", "end_date": "2026-06-05" }
    ],
    "places": [
      { "id": 81, "trip_id": 34, "trip_name": "Podróż do Berlina", "name": "Warszawa", "latitude": "52.2297000", "longitude": "21.0122000", "position": 1, "country_code": "PL" }
    ],
    "legs": []
  }
}
```

Element miejsca zawiera `id`, `trip_id`, `trip_name`, `name`, `latitude`, `longitude`, `position` i `country_code`. Element odcinka zawiera `id`, `trip_id`, `trip_name`, `from_place_id`, `to_place_id`, `transport`, `distance`, `geometry` i `position`.

#### `GET /api/v1/public/users/{user}/stats`

Zwraca statystyki podróży publicznego profilu. Opcjonalny parametr `year` filtruje wyniki do danego roku; musi być liczbą całkowitą z zakresu od 1901 do bieżącego roku.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "trips_count": 5,
    "countries": ["PL", "DE"],
    "total_distance": 2500.5,
    "distance_by_transport": {
      "car": 1200.0,
      "train": 1300.5
    },
    "places_count": 15
  }
}
```

Niepoprawny parametr `year` zwraca `422 Unprocessable Entity`. Dla prywatnego lub nieistniejącego profilu wszystkie endpointy profilu poza listą publicznych użytkowników zwracają `404 Not Found`.

### Podróże

Wszystkie trasy podróży wymagają uwierzytelnienia tokenem Sanctum. Użytkownik może przeglądać i modyfikować wyłącznie własne podróże.

#### `GET /api/v1/map`

Zwraca dane mapowe wszystkich podróży zalogowanego użytkownika w jednym żądaniu. Odpowiedź zawiera listę podróży oraz płaskie listy miejsc i odcinków. Miejsca i odcinki zawierają `trip_id` i `trip_name`, aby można je było rozróżnić na mapie. Geometria odcinka jest GeoJSON `LineString` albo `null`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "trips": [{ "id": 1, "name": "Wakacje w Austrii", "start_date": "2026-10-29", "end_date": "2026-11-05" }],
    "places": [{ "id": 1, "trip_id": 1, "trip_name": "Wakacje w Austrii", "name": "Wiedeń", "latitude": "48.2082000", "longitude": "16.3738000", "position": 1, "country_code": "AT" }],
    "legs": []
  }
}
```

Brak uwierzytelnienia zwraca `401 Unauthorized`. Dane obejmują wyłącznie podróże należące do zalogowanego użytkownika.

#### `GET /api/v1/trips`

Zwraca podróże zalogowanego użytkownika, posortowane rosnąco według `start_date`.

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": [
    {
      "id": 1,
      "name": "Wakacje w Austrii",
      "start_date": "2026-10-29",
      "end_date": "2026-11-05",
      "description": null,
      "created_at": "2026-10-29T17:00:00+00:00",
      "updated_at": "2026-10-29T17:00:00+00:00"
    }
  ]
}
```

#### `POST /api/v1/trips`

Tworzy podróż zalogowanego użytkownika.

**Żądanie:**

```json
{
  "name": "Wakacje w Austrii",
  "start_date": "2026-10-29",
  "end_date": "2026-11-05",
  "description": "Wyjazd do Wiednia"
}
```

Pola: `name` (string, wymagane, max 255 znaków), `start_date` (data, wymagana), `end_date` (data, opcjonalna, nie wcześniejsza niż `start_date`), `description` (string lub null, opcjonalne).

**Odpowiedź sukcesu `201 Created`:** obiekt podróży w polu `data`, w formacie takim jak element listy powyżej.

#### `GET /api/v1/trips/{trip}`

Zwraca jedną podróż użytkownika. Odpowiedź `200 OK` zawiera obiekt podróży w polu `data`.

#### `PUT /api/v1/trips/{trip}` i `PATCH /api/v1/trips/{trip}`

Aktualizuje podróż. Wszystkie pola są opcjonalne; przesłane pola muszą spełniać reguły tworzenia. `end_date` nie może być wcześniejsza niż aktualna lub przesłana `start_date`.

**Żądanie:**

```json
{
  "name": "Zmieniona nazwa",
  "end_date": "2026-11-06"
}
```

**Odpowiedź sukcesu `200 OK`:** zaktualizowany obiekt podróży w polu `data`.

#### `DELETE /api/v1/trips/{trip}`

Usuwa podróż. **Odpowiedź sukcesu:** `204 No Content` bez treści.

### Miejsca podróży

Wszystkie trasy miejsc wymagają uwierzytelnienia. Miejsca muszą należeć do podróży wskazanej w ścieżce; ich kolejność jest ustalana przez pole `position`.

#### `GET /api/v1/trips/{trip}/places`

Zwraca miejsca podróży posortowane rosnąco według `position`. **Odpowiedź `200 OK`:** tablica obiektów w polu `data`. Każdy obiekt zawiera `id`, `trip_id`, `name`, `latitude`, `longitude`, `position`, `country_code`, `created_at` i `updated_at`.

#### `POST /api/v1/trips/{trip}/places`

Dodaje miejsce na końcu kolejności podróży; `position` przypisywane jest automatycznie.

**Żądanie:**

```json
{
  "name": "Wien",
  "latitude": 48.2082,
  "longitude": 16.3725,
  "street": null,
  "housenumber": null,
  "postcode": null,
  "city": "Wien",
  "district": null,
  "county": null,
  "state": "Wien",
  "country": "Austria",
  "country_code": "AT"
}
```

`name` (string, wymagane, max 255 znaków), `latitude` (liczba od -90 do 90, wymagana), `longitude` (liczba od -180 do 180, wymagana), `country_code` (opcjonalny, dwuliterowy ciąg alfabetyczny lub null).

**Odpowiedź sukcesu `201 Created`:** utworzone miejsce w polu `data`.

#### `GET /api/v1/trips/{trip}/places/{place}`

Zwraca pojedyncze miejsce należące do podróży. **Odpowiedź `200 OK`:** obiekt miejsca w polu `data`.

#### `PATCH /api/v1/trips/{trip}/places/{place}`

Aktualizuje miejsce. Opcjonalne pola: `name`, `latitude`, `longitude`, `country_code`; podane wartości podlegają tym samym regułom co przy tworzeniu. Kolejność zmienia się przez trasę `reorder`.

**Odpowiedź sukcesu `200 OK`:** zaktualizowane miejsce w polu `data`.

#### `DELETE /api/v1/trips/{trip}/places/{place}`

Usuwa miejsce. **Odpowiedź sukcesu:** `204 No Content` bez treści.

#### `PATCH /api/v1/trips/{trip}/places/reorder`

Ustawia kolejność wszystkich miejsc w podróży.

**Żądanie:**

```json
{
  "place_ids": [3, 1, 2]
}
```

`place_ids` musi zawierać każdy identyfikator miejsca z tej podróży dokładnie raz. Nieznane, powtórzone lub niekompletne identyfikatory powodują `422 Unprocessable Entity`.

**Odpowiedź sukcesu `200 OK`:** tablica zaktualizowanych miejsc w nowej kolejności w polu `data`.

### Odcinki podróży

Wszystkie trasy odcinków wymagają uwierzytelnienia. Odcinki należą do podróży wskazanej w ścieżce; miejsca początkowe i końcowe muszą należeć do tej samej podróży.

#### `GET /api/v1/trips/{trip}/legs`

Zwraca odcinki podróży posortowane rosnąco według `position`. **Odpowiedź `200 OK`:** tablica obiektów w polu `data`. Każdy obiekt zawiera `id`, `trip_id`, `from_place_id`, `to_place_id`, `transport`, `distance`, `geometry`, `position`, `created_at` i `updated_at`.

#### `POST /api/v1/trips/{trip}/legs`

Dodaje odcinek na końcu kolejności podróży; `position` przypisywane jest automatycznie.

**Żądanie:**

```json
{
  "from_place_id": 1,
  "to_place_id": 2,
  "transport": "train",
  "distance": 250.5
}
```

`from_place_id` i `to_place_id` (identyfikatory miejsc z tej podróży, wymagane i różne), `transport` (wymagany; `walking`, `car`, `plane`, `train` lub `other`), `distance` (opcjonalna, liczba nieujemna lub null). Pole `distance` jest ignorowane w żądaniu i wyliczane automatycznie przez backend na podstawie środka transportu.

**Odpowiedź sukcesu `201 Created`:** utworzony odcinek w polu `data`.

```json
{
  "data": {
    "id": 1,
    "trip_id": 1,
    "from_place_id": 1,
    "to_place_id": 2,
    "transport": "train",
    "distance": 250.5,
    "geometry": {
      "type": "LineString",
      "coordinates": [
        [17.0, 51.1],
        [18.0, 52.0]
      ]
    },
    "position": 1,
    "created_at": "2026-11-10T18:00:00+00:00",
    "updated_at": "2026-11-10T18:00:00+00:00"
  }
}
```

Pole `geometry` zawiera geometrię trasy w formacie GeoJSON. Dla samolotów jest to łuk obliczony przez backend, dla samochodów - rzeczywista trasa drogowa z OpenRouteService, dla pociągów i "innych" - linia prosta. Współrzędne są w formacie `[longitude, latitude]`.

#### `GET /api/v1/trips/{trip}/legs/{leg}`

Zwraca pojedynczy odcinek należący do podróży. **Odpowiedź `200 OK`:** obiekt odcinka w polu `data`.

#### `PATCH /api/v1/trips/{trip}/legs/{leg}`

Aktualizuje odcinek. Wszystkie pola tworzenia są opcjonalne, ale podane wartości podlegają tym samym regułom.

**Odpowiedź sukcesu `200 OK`:** zaktualizowany odcinek w polu `data`.

#### `DELETE /api/v1/trips/{trip}/legs/{leg}`

Usuwa odcinek. **Odpowiedź sukcesu:** `204 No Content` bez treści.

W tych grupach brak uwierzytelnienia zwraca `401 Unauthorized`, brak dostępu do podróży `403 Forbidden`, a nieistniejąca podróż lub zasób podrzędny `404 Not Found`. Nieprawidłowe dane żądania zwracają `422 Unprocessable Entity`.

### `GET /api/v1/geocode`

Wyszukiwanie miejsc na potrzeby podpowiedzi przy dodawaniu punktu podróży. Nie wymaga uwierzytelnienia. Backend odpytuje dostawcę geokodowania (Photon) i zwraca wyniki w formacie aplikacji, niezależnym od dostawcy, dzięki czemu zmiana dostawcy nie wymaga zmian po stronie klienta.

**Żądanie:**

Parametry zapytania:
- `q` (string, wymagany): szukana fraza, od 2 do 255 znaków

Przykład: `GET /api/v1/geocode?q=Wien`

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": [
    {
      "name": "Wien",
      "latitude": 48.2082,
      "longitude": 16.3725,
      "country_code": "AT"
    }
  ]
}
```

Pola wyniku:
- `name` (string|null): nazwa miejsca zwrócona przez dostawcę
- `latitude` (number|null): szerokość geograficzna w stopniach dziesiętnych
- `longitude` (number|null): długość geograficzna w stopniach dziesiętnych
- `street`, `housenumber`, `postcode`, `city`, `district`, `county`, `state`, `country` (string|null): dodatkowe szczegóły adresu, miejscowości i regionu; wartości zależą od danych dostawcy
- `country_code` (string|null): kod kraju w formacie ISO 3166-1 alpha-2

Lista zawiera maksymalnie 10 unikalnych wyników. Duplikaty o tych samych nazwach i szczegółach adresowych są łączone. Brak trafień kończy się odpowiedzią `200 OK` z pustą tablicą (`{"data": []}`), co pozwala klientowi odróżnić brak wyników od błędu. Wyniki trafiają do cache na 24 godziny, natomiast błędów dostawcy nie zapisujemy w cache.

**Odpowiedź błędu walidacji `422 Unprocessable Entity`:**

```json
{
  "message": "The q field must be at least 2 characters.",
  "errors": {
    "q": ["The q field must be at least 2 characters."]
  }
}
```

**Odpowiedź przekroczenia limitu `429 Too Many Requests`:**

Endpoint jest ograniczony do 60 zapytań na minutę z jednego adresu IP. Odpowiedź zawiera nagłówek `Retry-After` z liczbą sekund do kolejnej próby.

```json
{
  "message": "Too Many Attempts."
}
```

**Odpowiedź błędu dostawcy `502 Bad Gateway`:**

Gdy dostawca geokodowania jest niedostępny (błąd sieci, przekroczenie czasu, odpowiedź inna niż `2xx`) albo zwróci odpowiedź niezgodną z oczekiwanym formatem, endpoint zwraca `502 Bad Gateway`. Szczegóły odpowiedzi dostawcy nie są ujawniane klientowi.

Klient powinien traktować ten kod jako błąd przejściowy i ponowić żądanie później, a nie jako brak wyników — pustą listę zwraca wyłącznie poprawne wyszukiwanie bez trafień.

```json
{
  "message": "Usługa geokodowania jest chwilowo niedostępna."
}
```

### `GET /api/v1/stats`

Zwraca statystyki podróży zalogowanego użytkownika. Wymaga uwierzytelnienia (token w nagłówku `Authorization: Bearer {token}`).

**Żądanie:**

Parametry zapytania:
- `year` (integer, opcjonalny): rok kalendarzowy do filtrowania statystyk, wartość między 1900 a bieżącym rokiem + 1

Przykłady:
- `GET /api/v1/stats` - statystyki dla całej historii
- `GET /api/v1/stats?year=2026` - statystyki tylko dla roku 2026

**Odpowiedź sukcesu `200 OK`:**

```json
{
  "data": {
    "trips_count": 5,
    "countries": ["PL", "DE", "AT"],
    "total_distance": 2500.5,
    "distance_by_transport": {
      "car": 1200.0,
      "plane": 1000.0,
      "train": 250.5,
      "other": 50.0
    },
    "places_count": 15
  }
}
```

Pola odpowiedzi:
- `trips_count` (integer): liczba podróży w wybranym okresie
- `countries` (array<string>): lista unikalnych kodów krajów ISO 3166-1 alpha-2 odwiedzonych w punktach podróży
- `total_distance` (number): łączny dystans w kilometrach ze wszystkich odcinków
- `distance_by_transport` (object): dystans pogrupowany według środka transportu (car, plane, train, other)
- `places_count` (integer): łączna liczba odwiedzonych miejsc

Podróż jest wliczana do statystyk dla danego roku, jeśli jej `start_date` lub `end_date` przypada na ten rok. Oznacza to, że podróże obejmujące dwa lata mogą być liczone w statystykach obu lat.

**Odpowiedź błędu walidacji `422 Unprocessable Entity`:**

```json
{
  "message": "The year field must be at least 1900.",
  "errors": {
    "year": ["The year field must be at least 1900."]
  }
}
```

**Odpowiedź błędu autoryzacji `401 Unauthorized`:**

```json
{
  "message": "Unauthenticated."
}
```

### Znajomi i zaproszenia

Wszystkie poniższe endpointy wymagają uwierzytelnienia.

| Metoda | Endpoint | Opis |
|---|---|---|
| `GET` | `/api/v1/friends` | Lista znajomych użytkownika |
| `DELETE` | `/api/v1/friends/{user}` | Usunięcie znajomego |
| `GET` | `/api/v1/friend-requests` | Lista przychodzących i wychodzących próśb |
| `POST` | `/api/v1/friend-requests` | Wysłanie prośby o dodanie do znajomych |
| `PATCH` | `/api/v1/friend-requests/{friendRequest}` | Akceptacja lub odrzucenie prośby |
| `DELETE` | `/api/v1/friend-requests/{friendRequest}` | Usunięcie lub anulowanie prośby |
| `POST` | `/api/v1/invite` | Wysłanie zaproszenia e-mail |

### Zaproszenia do podróży

Wszystkie poniższe endpointy wymagają uwierzytelnienia. Operacje na zaproszeniach konkretnej podróży są dodatkowo ograniczone uprawnieniami do tej podróży.

| Metoda | Endpoint | Opis |
|---|---|---|
| `GET` | `/api/v1/trip-invitations` | Zaproszenia otrzymane przez zalogowanego użytkownika |
| `GET` | `/api/v1/trips/{trip}/invitations` | Lista zaproszeń do podróży |
| `POST` | `/api/v1/trips/{trip}/invitations` | Zaproszenie użytkownika do podróży |
| `PATCH` | `/api/v1/trips/{trip}/invitations/{invitation}` | Odpowiedź na zaproszenie |
| `DELETE` | `/api/v1/trips/{trip}/invitations/{invitation}` | Usunięcie zaproszenia |

### Dodatkowe operacje na podróżach

Oba endpointy wymagają uwierzytelnienia.

| Metoda | Endpoint | Opis |
|---|---|---|
| `GET` | `/api/v1/trips/years` | Lata dostępne dla podróży użytkownika |
| `POST` | `/api/v1/trips/{trip}/copy` | Skopiowanie podróży do konta użytkownika |

### Weryfikacja adresu e-mail

| Metoda | Endpoint | Uwierzytelnienie | Opis |
|---|---|---|---|
| `GET` | `/api/v1/auth/verify-email/{id}/{hash}` | Podpisany link weryfikacyjny | Aktywacja adresu e-mail |
| `POST` | `/api/v1/auth/email/resend` | Nie wymaga tokenu | Ponowne wysłanie wiadomości aktywacyjnej; ograniczone limitem żądań |

## Błędy

Błędy tras API są zwracane jako JSON. Dla nieistniejącej trasy odpowiedź ma status `404 Not Found` i zawiera komunikat:

```json
{
  "message": "Zasób nie został znaleziony."
}
```

Pozostałe błędy używają standardowego formatu obsługi wyjątków Laravel, chyba że endpoint lub walidacja określają inaczej. Klient powinien opierać obsługę błędu na kodzie HTTP i dostępnych polach odpowiedzi; treść komunikatu może być prezentowana użytkownikowi.

## Endpointy spoza wersjonowanego API

Laravel udostępnia również chronioną trasę `GET /api/user` z middleware Sanctum. Jest to trasa szkieletowa poza `/api/v1`, a nie część docelowego kontraktu wersjonowanego API.

## Utrzymywanie dokumentacji

Każda zmiana endpointu lub jego kontraktu — ścieżki, metod HTTP, uwierzytelniania, parametrów, formatu żądania lub odpowiedzi, kodów statusu albo błędów — musi aktualizować `shared/openapi.yaml` i wygenerowane typy Vue w tym samym Pull Requeście. Eksportuj kontrakt przez Scramble, a następnie uruchom `npm run api:generate` z katalogu `frontend/`. Aktualizuj również przykłady lub opisy w tym dokumencie, jeśli zmiana wpływa na udokumentowane przepływy. Nie edytuj ręcznie wygenerowanego OpenAPI ani typów.
