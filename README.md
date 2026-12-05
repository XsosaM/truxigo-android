# 📱 TruxiGo Android — App Pasajero y App Conductor · Nuevo California S.A.

[![Kotlin](https://img.shields.io/badge/Kotlin-2.0%2B-7F52FF.svg)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4.svg)](https://developer.android.com/compose)
[![Google Maps](https://img.shields.io/badge/Google%20Maps-SDK%20%2B%20GPS%20en%20Vivo-34A853.svg)](https://developers.google.com/maps)
[![Firebase](https://img.shields.io/badge/Firebase-Auth%20%2B%20FCM-FFCA28.svg)](https://firebase.google.com/)

Aplicación móvil nativa Android con **dos variantes de compilación (*product flavors*)** desde una única base de código:
- **`pasajero` (TruxiGo Pasajero):** mapa en vivo de Trujillo, consulta de rutas A y C (IDA/VUELTA), paraderos cercanos, tiempos estimados de llegada (ETA), modo colaborativo *"Voy a bordo"*, *"Estoy esperando aquí"* (100 % anónimo), calificación de paraderos seguros, enlace de *Viaje Seguro* y alertas en tiempo real.
- **`conductor` (TruxiGo Conductor):** inicio de sesión corporativo (correo/usuario asignado por la empresa), consulta de vueltas programadas del día, transmisión GPS continua en segundo plano (*Foreground Service* con cola offline en Room SQLite), visualización anónima y agrupada de pasajeros esperando su ruta, copiloto por voz (TTS), reporte de incidencias y cierre de vuelta.

---

## 🔗 Ecosistema Completo y URLs en Producción

| Componente | Repositorio GitHub | URL en Producción |
|---|---|---|
| **App Móvil Android (este repo)** | [XsosaM/truxigo-android](https://github.com/XsosaM/truxigo-android) | APKs `TruxiGo_Pasajero.apk` y `TruxiGo_Conductor.apk` |
| **API REST + Telemetría (Spring Boot)** | [XsosaM/transporte-california-api](https://github.com/XsosaM/transporte-california-api) | https://transporte-california-api.onrender.com/api/v1/ |
| **Panel Administrativo + PWA iOS (Django)** | [XsosaM/transporte-california-web](https://github.com/XsosaM/transporte-california-web) | https://gestion-transporte-california.onrender.com/ |

---

## 🏛️ Diagrama de Arquitectura del Sistema

```mermaid
flowchart TB
    subgraph Clientes ["📱 Clientes Móviles y Web"]
        AppPasajero["TruxiGo Pasajero\n(Android · Kotlin + Compose)"]
        AppConductor["TruxiGo Conductor\n(Android · Foreground GPS + Room)"]
        PwaIos["TruxiGo Web / iOS PWA\n(/truxigo/ · Safari / Chrome)"]
        PanelWeb["Panel Administrativo Web\n(Django 5 + Gunicorn + WhiteNoise)"]
    end

    subgraph CloudBackend ["☁️ Backend en Render Cloud (Docker)"]
        ApiRest["API REST Spring Boot 4 (Java 21)\nJWT + API Key + PostGIS"]
        Telemetria["Módulo de Telemetría Inteligente\n(/api/telemetria/resumen · Circuit Breaker)"]
        ApiRest <--> Telemetria
    end

    subgraph DatosYServicios ["🗄️ Base de Datos y Servicios Externos"]
        NeonDB[("Neon PostgreSQL 16\n+ PostGIS 3.6.4 (EPSG:4326)")]
        Firebase["Firebase\n(Google Sign-In + FCM Push)"]
        GoogleMaps["Google Maps SDK"]
    end

    AppPasajero -->|"HTTPS REST + X-API-Key"| ApiRest
    AppConductor -->|"HTTPS REST + JWT Bearer"| ApiRest
    PwaIos -->|"HTTPS"| PanelWeb
    PanelWeb <-->|"Sincronización Bidireccional\n(X-API-Key Django)"| ApiRest
    ApiRest -->|"JDBC / JPA"| NeonDB
    AppPasajero -.-> Firebase
    AppPasajero -.-> GoogleMaps
    AppConductor -.-> GoogleMaps
```

---

## 🗂️ Modelo Entidad-Relación (MER — Base Central PostgreSQL + PostGIS)

```mermaid
erDiagram
    EMPRESAS ||--o{ LINEAS : opera
    EMPRESAS ||--o{ UNIDADES : posee
    EMPRESAS ||--o{ PERSONAL : emplea
    LINEAS ||--o{ RUTAS : tiene
    LINEAS ||--o{ UNIDADES : asignada_a
    RUTAS ||--o{ RUTA_PARADEROS : contiene
    PARADEROS ||--o{ RUTA_PARADEROS : pertenece_a
    RUTAS ||--o{ PROGRAMACION_TURNOS : programa
    UNIDADES ||--o{ PROGRAMACION_TURNOS : asignada_en
    PERSONAL ||--o{ PROGRAMACION_TURNOS : conduce
    PERSONAL ||--o| USUARIOS_CONDUCTORES : credencial_app
    RUTAS ||--o{ ALERTAS_RUTA : genera
    PROGRAMACION_TURNOS ||--o{ POSICIONES_GPS : registra

    EMPRESAS {
        int id PK
        varchar ruc UK
        varchar razon_social
        varchar estado
    }
    LINEAS {
        int id PK
        int empresa_id FK
        varchar letra_identificador
        varchar color_ruta
    }
    RUTAS {
        int id PK
        int linea_id FK
        varchar sentido
        numeric tarifa_regular
        geometry geom_trazado
        boolean activa
    }
    PARADEROS {
        int id PK
        varchar nombre
        varchar referencia
        geometry geom_ubicacion
    }
    RUTA_PARADEROS {
        int ruta_id FK
        int paradero_id FK
        int orden
    }
    UNIDADES {
        int id PK
        int empresa_id FK
        int linea_id FK
        varchar numero_padron
        varchar placa UK
        int capacidad_pasajeros
        date fecha_soat_vencimiento
        date fecha_revision_tecnica_vencimiento
        varchar estado
    }
    PERSONAL {
        int id PK
        int empresa_id FK
        varchar dni UK
        varchar nombres
        varchar apellidos
        varchar rol
        varchar numero_licencia
        date licencia_vencimiento
        varchar estado
    }
    USUARIOS_CONDUCTORES {
        int id PK
        int personal_id FK
        varchar username UK
        varchar password_hash
        boolean activo
    }
    PROGRAMACION_TURNOS {
        int id PK
        int ruta_id FK
        int unidad_id FK
        int personal_id FK
        date fecha
        time hora_salida_programada
        time hora_llegada_estimada
        time hora_salida_real
        time hora_llegada_real
        varchar estado
    }
    ALERTAS_RUTA {
        int id PK
        int incidencia_django_id
        int ruta_id FK
        varchar categoria
        varchar severidad
        varchar titulo
        text descripcion
        varchar ubicacion
        boolean activa
    }
    POSICIONES_GPS {
        bigint id PK
        int turno_id FK
        double latitud
        double longitud
        float velocidad_kmh
        timestamp registrado_en
    }
    USUARIOS_PASAJEROS {
        int id PK
        varchar email UK
        varchar nombre
        varchar password_hash
        boolean activo
    }
    USUARIOS_ADMIN {
        int id PK
        varchar username UK
        varchar password_hash
        varchar rol
        boolean activo
    }
```

---

## 📅 Diagrama GANTT del Proyecto (Metodología Ágil Scrum — 4 Sprints)

```mermaid
gantt
    title Cronograma de Ejecución Ágil — Sistema de Transporte Nuevo California S.A. (2026)
    dateFormat  YYYY-MM-DD
    axisFormat  %d/%m

    section Sprint 1 · Inception y Viabilidad
    Definición del proyecto y Agile Inception Deck       :done, s1a, 2026-08-28, 7d
    Product Backlog inicial (20 HU / 4 Épicas)           :done, s1b, 2026-09-04, 10d

    section Sprint 2 · Levantamiento y UX/UI
    Levantamiento administrativo Nuevo California        :done, s2a, 2026-09-16, 8d
    Wireframes Panel Web y App Móvil (DoR)               :done, s2b, 2026-09-24, 9d

    section Sprint 3 · BD Central, API e Interfaces
    MER y Base Central PostgreSQL + PostGIS              :done, s3a, 2026-10-05, 8d
    Interfaces Panel Web y App Android Compose           :done, s3b, 2026-10-05, 10d
    API REST Spring Boot (Endpoints iniciales)           :done, s3c, 2026-10-12, 11d
    Sprint Review y Retrospectiva Sprint 3               :milestone, m3, 2026-10-25, 0d

    section Sprint 4 · Integración E2E y Producción
    Seguridad JWT, API Key y Login Corporativo           :done, s4a, 2026-11-02, 5d
    Integración E2E (BD + API + Django + Android)        :done, s4b, 2026-11-07, 7d
    Despliegue en Render Cloud y Neon PostgreSQL         :done, s4c, 2026-11-14, 5d
    Pruebas UAT, Auditoría QA y Cierre Final             :done, s4d, 2026-11-19, 1d
```

---

## 🚀 Guía de Compilación y Despliegue (App Android + Servidores)

### 1. Requisitos previos para Android
- **JDK 17** o superior y **Android SDK (API 34+)**.
- Clave de **Google Maps SDK for Android** en `local.properties` (`MAPS_API_KEY=...`).
- Archivo `app/google-services.json` de Firebase (para Google Sign-In y FCM).

### 2. Clonar y compilar ambos APKs (`Pasajero` y `Conductor`)
```bash
git clone https://github.com/XsosaM/truxigo-android.git
cd truxigo-android

# Configurar local.properties (Windows / Linux)
echo "MAPS_API_KEY=TU_CLAVE_GOOGLE_MAPS" >> local.properties

# Compilar APK de Pasajero y APK de Conductor
./gradlew assemblePasajeroDebug assembleConductorDebug
```

Los APKs generados quedarán en:
- `app/build/outputs/apk/pasajero/debug/app-pasajero-debug.apk`
- `app/build/outputs/apk/conductor/debug/app-conductor-debug.apk`

### 3. Configurar URL del servidor backend
La URL base de la API está configurada en `app/src/main/java/com/miempresa/rutatrujillo/data/api/RutaTrujilloApi.kt`:
```kotlin
const val BASE_URL = "https://transporte-california-api.onrender.com/api/v1/"
```
Para apuntar a otro servidor (por ejemplo tu propio despliegue en Render o servidor Linux/Docker), cambia `BASE_URL` y vuelve a compilar con `./gradlew assemblePasajeroDebug assembleConductorDebug`.

### 4. Despliegue de los servidores Backend y Web
- **Base de datos:** crear una instancia PostgreSQL 16 con extensión `postgis` en [Neon](https://neon.tech/) o servidor propio (`CREATE EXTENSION IF NOT EXISTS postgis;`).
- **API Spring Boot:** desplegar el repositorio [transporte-california-api](https://github.com/XsosaM/transporte-california-api) mediante su `Dockerfile` en Render Cloud o servidor Docker con las variables `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `APP_JWT_SECRET`, `APP_API_KEY` y `DJANGO_API_KEY`.
- **Panel Web Django:** desplegar el repositorio [transporte-california-web](https://github.com/XsosaM/transporte-california-web) en Render Cloud (`gunicorn appweb.wsgi:application`) con `TRANSPORTE_API_BASE_URL`, `TRANSPORTE_DJANGO_API_KEY` y `TRANSPORTE_APP_API_KEY`.

---

## 👥 Equipo de Desarrollo
- **Xander Sosa** ([@XsosaM](https://github.com/XsosaM)) — Scrum Master, Arquitectura Cloud, Backend, Panel Web y App Android.
- **Royer Muñoz** ([@REMXX-02](https://github.com/REMXX-02)) — Modelado de datos y desarrollo de módulos de gestión.
