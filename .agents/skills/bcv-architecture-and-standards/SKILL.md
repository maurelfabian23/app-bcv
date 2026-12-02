---
name: bcv-architecture-and-standards
description: >-
  Use this skill when developing, refactoring, or extending features in the app-bcv
  project. It provides architecture standards, Clean Architecture + MVVM guidelines,
  unidirectional data flow (UDF) patterns, Room database best practices, and code organization rules.
---

# Buenas Prácticas de Arquitectura y Estándares: app-bcv

Esta guía establece las directrices de arquitectura, orden de archivos y buenas prácticas de codificación para el proyecto `app-bcv`, garantizando escalabilidad, facilidad de mantenimiento y desacoplamiento.

---

## 1. Arquitectura del Proyecto (Clean Architecture + MVVM)

El proyecto sigue una arquitectura por capas con **Flujo Unidireccional de Datos (UDF)**:

```
[Remote APIs / Room DB] ──► [RateRepository] ──► [ViewModels] ──► [MainActivity] ──► [Pantallas Compose]
                                                       ▲                                   │
                                                       └────────── Eventos (lambdas) ──────┘

AppContainer (BcvApplication) crea las dependencias; AppViewModelProvider.Factory las entrega a los ViewModels.
```

### Reglas de Capas:
1. **Capa Data (`com.example.data`)**:
   - `local/`: Entidades Room, DAOs y definición de la base de datos SQLite.
   - `remote/`: Interfaces Retrofit, interceptores OkHttp y modelos DTO (con Moshi `@JsonClass(generateAdapter = true)`).
   - `repository/`: Repositorios que unifican fuentes locales y remotas. El repositorio es la **única fuente de verdad** (*Single Source of Truth*).
   - `notifications/`: Gestores de notificaciones del sistema y persistencia de preferencias.
2. **Capa UI (`com.example.ui`)**:
   - `screens/`: Pantallas sin ViewModel (estado + lambdas), agrupadas por paquete cuando son grandes (`alerts/`, `converter/`, `settings/`, `onboarding/`).
   - `components/`: Componentes reutilizables e independientes del ciclo de vida de la actividad (e.g. `RateCard`, `InteractiveRateChart`).
   - `theme/`: Paleta de colores editorial, tipografía Material 3 y soporte para modo claro/oscuro.
   - `viewmodel/`: `RatesViewModel` (tasas, refresco, gráfico), `ConverterViewModel`, `AlertsViewModel` y `SettingsViewModel`; cada uno con una responsabilidad.
   - `widget/`: widget de inicio (Glance) que solo lee de Room.

---

## 2. Gestión de Estado y Corrutinas

### 2.1 Exposición de Estado en ViewModels
- Utiliza **`StateFlow`** para exponer estado inmutable a la interfaz.
- Configura `stateIn` con `SharingStarted.WhileSubscribed(5_000)` para que la recolección se pause automáticamente cuando la pantalla esté oculta (ahorro de batería y memoria):
  ```kotlin
  val ratesState: StateFlow<List<RateEntity>> = repository.ratesFlow
      .stateIn(
          scope = viewModelScope,
          started = SharingStarted.WhileSubscribed(5000),
          initialValue = emptyList()
      )
  ```
- En Composables, consume siempre con `collectAsStateWithLifecycle()`:
  ```kotlin
  // En MainActivity; la pantalla recibe `rates` como parámetro, no el ViewModel
  val rates by viewModel.ratesState.collectAsStateWithLifecycle()
  ```

### 2.2 Concurrencia Eficiente en Repositorios
- Al consultar múltiples APIs (Dólar BCV, Euro BCV, Paralelo, Yadio), ejecuta las llamadas en paralelo usando `coroutineScope` y `async` en lugar de llamadas secuenciales:
  ```kotlin
  coroutineScope {
      val usdDeferred = async { runCatching { apiService.getDolarOficial() }.getOrNull() }
      val eurDeferred = async { runCatching { apiService.getEuroOficial() }.getOrNull() }
      val yadioDeferred = async { runCatching { apiService.getYadioRate() }.getOrNull() }

      val usd = usdDeferred.await()
      val eur = eurDeferred.await()
      val yadio = yadioDeferred.await()
      // Procesar e insertar en Room en una única transacción
  }
  ```

---

## 3. Estándares para Base de Datos Local (Room)

1. **Inmutabilidad en Entidades**: Todas las propiedades de las entidades (`RateEntity`, `HistoricalRateEntity`, `AlertEntity`) deben ser `val`.
2. **Indexación de Campos de Búsqueda Frecuente**: Si una tabla se consulta habitualmente por rango de fecha o id de divisa, declara índices compuestos explícitos:
   ```kotlin
   @Entity(
       tableName = "historical_rates",
       indices = [Index(value = ["currencyId", "timestamp"])]
   )
   ```
3. **Manejo de Migraciones**:
   - Para cambios de esquema, incrementa la versión de `AppDatabase`.
   - En entornos de producción, evita `.fallbackToDestructiveMigration()` sin justificación y define migraciones controladas (ver `MIGRATION_1_2` y su test `AppDatabaseMigrationTest`).
   - Configura `exportSchema = true` para documentar la evolución del esquema en control de versiones.

---

## 4. Convenciones de Nomenclatura y Estilo Kotlin

- **Clases y Objetos**: `PascalCase` (e.g. `RateRepository`, `RatesDashboardScreen`).
- **Funciones Composable**: `PascalCase` con sustantivos descriptivos (e.g. `InteractiveRateChart`, `RateCard`).
- **Funciones y Métodos**: `camelCase` con verbos de acción (e.g. `refreshRates()`, `calculateSpread()`).
- **Constantes**: `UPPER_SNAKE_CASE` en objetos acompañantes o niveles superiores (e.g. `CHANNEL_RATE_CHANGES`).
- **DTOs vs Entidades**:
  - DTOs de red terminan en `Response` o `Dto` (e.g. `DolarApiResponse`).
  - Clases de base de datos terminan en `Entity` (e.g. `RateEntity`).

---

## 5. Referencias y Ejemplos

- [Estructura de Paquetes Detallada](./references/package-structure.md)
- [Ejemplo de Repositorio Concurrente](./examples/repository-pattern-example.kt)

