# Estructura y Organización de Paquetes en `app-bcv`

```text
com.example
├── MainActivity.kt                  // Actividad única, host del Scaffold y bottom bar
├── data                             // Capa de datos y persistencia
│   ├── local
│   │   ├── AlertDao.kt              // Consultas y operaciones de alertas
│   │   ├── AlertEntity.kt           // Tabla de alertas de precios objetivos
│   │   ├── AppDatabase.kt           // Singleton RoomDatabase
│   │   ├── HistoricalRateEntity.kt  // Puntos históricos para gráficos (indexados)
│   │   ├── RateDao.kt               // Consultas y operaciones de tasas de cambio
│   │   └── RateEntity.kt            // Tabla de tasas actuales de divisas
│   ├── notifications
│   │   ├── NotificationHelper.kt    // Creación de NotificationChannels y envíos
│   │   ├── NotificationPreferences.kt // Configuración persistente de suscripciones
│   │   └── RateNotificationSetting.kt // Modelo de datos para suscripciones de divisas
│   ├── remote
│   │   ├── RateApiService.kt        // Endpoints Retrofit (ve.dolarapi.com, yadio.io)
│   │   └── RemoteModels.kt          // DTOs con adaptadores Moshi KSP
│   └── repository
│       └── RateRepository.kt        // Única fuente de verdad (Room + Remote)
├── ui                               // Capa de presentación (Jetpack Compose)
│   ├── components
│   │   ├── CreateAlertDialog.kt     // Modal para fijar precio objetivo
│   │   ├── InteractiveRateChart.kt  // Gráfico Canvas nativo con soporte táctil
│   │   └── RateCard.kt              // Tarjetas de tasas y Hero Card de Dólar BCV
│   ├── screens
│   │   ├── AlertsScreen.kt          // Gestión y disparo de alertas
│   │   ├── ChartHistoryScreen.kt    // Visualizador de histórico y métricas
│   │   ├── OfflineConverterScreen.kt// Calculadora de divisas bidireccional
│   │   └── RatesDashboardScreen.kt  // Monitor principal y spread
│   ├── theme
│   │   ├── Color.kt                 // Paleta de colores editorial
│   │   ├── Theme.kt                 // Definición de Tema Claro/Oscuro y System Bars
│   │   └── Type.kt                  // Tipografía Material 3
│   └── viewmodel
│       └── RatesViewModel.kt        // AndroidViewModel y StateFlows
```

## Reglas para agregar nuevo código:
1. **Nuevos componentes de UI**: Ubícalos en `ui/components/` y asegúrate de que no tengan dependencias directas de `RatesViewModel`. Recibe lambdas para acciones (`onClick`, `onValueChange`).
2. **Nuevas llamadas a servicios de red**: Añade la definición en `RateApiService.kt` y el mapeo en `RemoteModels.kt` con `@JsonClass(generateAdapter = true)`.
3. **Nuevas tablas locales**: Crea la entidad en `data/local/`, añade el DAO correspondiente y regístrala en el array `entities` de `AppDatabase`.

