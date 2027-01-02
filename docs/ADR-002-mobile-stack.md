# ADR-002: Natywna aplikacja Android

- **Status:** Zaakceptowana
- **Data:** 2026-11-08
- **Aktualizacja:** 2026-12-23
- **Obszar:** mobile, API
- **Powiązane zadania:** PR-51–PR-54

## Kontekst

Aplikacja mobilna jest osobnym klientem wspólnego REST API Laravel (`/api/v1`), a jej rozwój rozpoczął się od pustego szkieletu. Obecnie zawiera już funkcje użytkowe, ale nadal nie współdzieli widoków z aplikacją Vue.

## Decyzja

- Platforma początkowa: **Android**.
- Język i build: **Kotlin**, Gradle Kotlin DSL i Gradle Wrapper.
- UI: **Jetpack Compose** z Material 3.
- Architektura: warstwy UI/data, ViewModel i jednokierunkowy przepływ stanu.
- Nawigacja: Navigation Compose.
- Asynchroniczność i stan: Kotlin Coroutines, Flow i StateFlow.
- HTTP: Ktor Client z silnikiem **Android** oraz Kotlinx Serialization. Silnik OkHttp nie jest używany przez klienta API.
- Wstrzykiwanie zależności: bez biblioteki DI; zależności są składane przez `AppContainer`.
- Kontrakt API: wspólny `shared/openapi.yaml`, generowany z backendu przez Scramble. Klient Kotlin nie jest generowany; DTO i żądania muszą pozostawać zgodne z tym kontraktem.
- Mapa: osmdroid z kafelkami Mapnik/OpenStreetMap.
- CI: Android Lint, testy jednostkowe i budowa wariantu debug na Ubuntu przez Gradle. Publikowanie do sklepu i podpisywanie są poza zakresem.

## Konsekwencje

- `mobile/` jest niezależną aplikacją Android i nie współdzieli kodu UI z Vue.
- Wspólne pozostają backend i wersjonowany kontrakt API.
- Zmiana silnika Ktor wymaga aktualizacji tej decyzji i zależności Gradle.
- Nie generujemy klienta Kotlin z OpenAPI; kontrakt pozostaje źródłem prawdy dla implementacji klienta.
- iOS nie jest celem obecnego bootstrapu. Wymaganie iOS oznacza osobną decyzję, np. Kotlin Multiplatform lub osobny klient.
- Wersje Android Gradle Plugin, Kotlin, Compose i SDK powinny być przypięte w katalogu wersji Gradle i aktualizowane razem.

