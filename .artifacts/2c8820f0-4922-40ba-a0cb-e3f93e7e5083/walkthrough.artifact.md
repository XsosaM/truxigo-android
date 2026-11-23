# Walkthrough - Modo Conductor, Cuentas Reales e Inicio con Google

We have implemented Driver Mode ("Modo Conductor"), real passenger account authentication with Google Sign-In, and live bus position tracking for passengers per `1_App_Kotlin_Modo_Conductor_y_Google.md`.

## Key Implementations

### 1. Retrofit Client & Session Storage Review
- **Retrofit Client**: Configured in `RutaTrujilloApi.kt` using `http://192.168.42.78:8080/api/v1/` with `X-API-Key` interceptor and `HttpLoggingInterceptor`.
- **Session Storage**: Managed via `SesionStore.kt` storing separate passenger (`pasajero_access`, `pasajero_refresh`) and driver (`conductor_access`, `conductor_refresh`) tokens.
- **Navigation**: Centered in `MainActivity.kt` with separate `ConductorNavGraph` for Driver Mode.

### 2. `feature.cuenta` Package (Parte A)
- `CuentaDtos.kt` & `CuentaApi.kt`: DTOs and Retrofit endpoints for `POST /app/auth/registro`, `/login`, `/google`, `/refresh`, `/logout`, `/cambiar-password`, `GET /app/me`.
- `GoogleSignInHelper.kt` & `BotonGoogle.kt`: Integrated CredentialManager for Google Sign-In and official branded Google button.

### 3. `feature.conductor` Package (Parte B)
- `ConductorDtos.kt` & `ConductorApi.kt`: DTOs and endpoints for DNI login (`POST /conductor/auth/login`), daily turns (`GET /conductor/turnos-hoy`), starting/ending shifts (`/vueltas/{id}/iniciar`, `/finalizar`), batch positions (`POST /conductor/posiciones`), and incidents.
- `ConductorDatabase.kt`, `PosicionPendiente.kt`, `PosicionesDao.kt`: Room database offline queue for storing driver GPS locations when offline.
- `TransmisionGpsService.kt`: Active foreground location service sending driver GPS coordinates every 5 seconds.
- Driver UI Screens: `IngresoConductorScreen`, `MisVueltasScreen`, `VueltaEnCursoScreen`, `ReportarIncidenciaSheet`, `VueltaFinalizadaScreen`, and `ConductorNavGraph`.

### 4. `feature.mapa` Package (Parte C)
- `UnidadesApi.kt`: Real-time endpoint `GET /unidades/posicion?rutaId=`.
- `BusMarker.kt`: Composable marker rendering live buses on Google Maps for passengers.

## Verification
- Project built successfully with zero errors via `./gradlew app:assembleDebug`.
