# Implementation Plan - Modo Conductor, Cuentas Reales e Inicio con Google

Implementation of Driver Mode, Real Passenger Accounts with Google Sign-In, and Live Bus Position Tracking for Passengers per `1_App_Kotlin_Modo_Conductor_y_Google.md`.

## User Review Required

> [!IMPORTANT]
> - New packages: `com.miempresa.rutatrujillo.feature.cuenta` and `com.miempresa.rutatrujillo.feature.conductor` and `com.miempresa.rutatrujillo.feature.mapa`.
> - Google Web Client ID is configured via `BuildConfig.GOOGLE_WEB_CLIENT_ID` in `app/build.gradle.kts`.
> - `TransmisionGpsService` runs as an active foreground service with location tracking during driver shifts.

## Proposed Changes

### 1. `feature.cuenta` Package
- `CuentaDtos.kt` / `CuentaApi.kt`: DTOs for `AuthResponse`, `UsuarioAppDto`, Google login request, login/register endpoints.
- `SesionStore.kt`: DataStore session management for passenger and driver tokens.
- `GoogleSignInHelper.kt` / `BotonGoogle.kt`: CredentialManager Google token retrieval and branded Google Sign-In button.

### 2. `feature.conductor` Package
- `ConductorDtos.kt` / `ConductorApi.kt`: DTOs for driver login, turnos, start/end shift, positions batch, incidents.
- `PosicionPendiente.kt` / `PosicionesDao.kt` / `ConductorDatabase.kt`: Room database for offline driver position queuing.
- `TransmisionGpsService.kt`: Foreground location service posting driver GPS coordinates every 5 seconds.
- Driver UI Screens (`IngresoConductorScreen.kt`, `CrearPasswordScreen.kt`, `MisVueltasScreen.kt`, `VueltaEnCursoScreen.kt`, `ReportarIncidenciaSheet.kt`, `VueltaFinalizadaScreen.kt`).
- `ConductorNavGraph.kt`: Navigation graph for driver mode.

### 3. `feature.mapa` Package
- `UnidadesApi.kt`: API interface for `GET /api/v1/unidades/posicion`.
- `BusMarker.kt`: Composable marker rendering live buses on passenger Google Map.

## Verification Plan
- Build verification via `gradle_build("app:assembleDebug")`.
