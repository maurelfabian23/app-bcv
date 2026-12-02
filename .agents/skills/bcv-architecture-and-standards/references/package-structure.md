# Estructura y Organización de Paquetes en `app-bcv`

```text
com.example
├── BcvApplication.kt                // Application: expone el AppContainer y programa alarmas + WorkManager
├── AppContainer.kt                  // Contenedor de dependencias (DB, API, repositorio, preferencias, helpers)
├── MainActivity.kt                  // Actividad única: navegación (barra inferior / NavigationRail), Ajustes y guía inicial
├── data                             // Capa de datos y persistencia
│   ├── local
│   │   ├── AlertDao.kt / AlertEntity.kt   // Alertas de precio objetivo
│   │   ├── AppDatabase.kt                 // Singleton RoomDatabase (v2, MIGRATION_1_2)
│   │   ├── DayBounds.kt                   // Límites del día calendario
│   │   ├── HistoricalRateEntity.kt        // Puntos históricos para gráficos (indexados)
│   │   ├── RateDao.kt                     // Consultas de tasas e historial
│   │   └── RateEntity.kt                  // Tasas actuales: USD_BCV, EUR_BCV, USDT_P2P
│   ├── notifications
│   │   ├── NotificationHelper.kt          // Canales y envío de notificaciones
│   │   ├── NotificationPreferences.kt     // Suscripciones por divisa (singleton)
│   │   ├── RateAlarmScheduler.kt          // Alarmas exactas: BCV (hora configurable) y USDT (ventana configurable)
│   │   ├── RateAlarmReceiver.kt / BootCompletedReceiver.kt
│   │   ├── ScheduledReports.kt            // Entrega de reportes programados (con reintento offline)
│   │   └── BatteryOptimizationHelper.kt
│   ├── preferences
│   │   └── AppPreferences.kt              // DataStore: tema, ahorro de datos, horarios, guía inicial
│   ├── remote
│   │   ├── RateApiService.kt              // Endpoints Retrofit (ve.dolarapi.com, yadio.io)
│   │   └── RemoteModels.kt                // DTOs con adaptadores Moshi (codegen)
│   ├── repository
│   │   └── RateRepository.kt              // Única fuente de verdad (Room + Remote)
│   ├── util
│   │   ├── AppFormatters.kt               // Formato es-VE (1.234,56 / +0,45 %)
│   │   └── MoneyMath.kt                   // BigDecimal / HALF_EVEN
│   └── worker
│       └── RateSyncWorker.kt              // Sincronización periódica y reintento de reportes
└── ui                               // Capa de presentación (Jetpack Compose)
    ├── components                   // CreateAlertDialog, InteractiveRateChart, RateCard
    ├── screens
    │   ├── RatesDashboardScreen.kt, ChartHistoryScreen.kt
    │   ├── alerts/                  // AlertsScreen (orquestador) + secciones y banners de permisos
    │   ├── converter/               // ConverterContent + secciones de entrada y resultado
    │   ├── settings/                // SettingsScreen (apariencia, ahorro de datos, horarios)
    │   └── onboarding/              // Guía inicial de permisos (omitible)
    ├── theme                        // Color.kt, Theme.kt, Type.kt
    ├── viewmodel                    // RatesViewModel, ConverterViewModel, AlertsViewModel, SettingsViewModel
    │                                // + AppViewModelProvider (fábrica que usa el AppContainer)
    └── widget                       // RatesWidget (Glance) + WidgetStateMapper (solo lee de Room)
```

## Reglas para agregar nuevo código:
1. **Pantallas y componentes de UI**: reciben estado y lambdas (`onClick`, `onRefresh`, `AlertsScreenActions`, …); nunca un ViewModel. Solo `MainActivity` conecta ViewModels con pantallas. Así se pueden probar y previsualizar de forma aislada.
2. **Dependencias**: se crean en `AppContainer` y se entregan con `AppViewModelProvider.Factory`. Workers y receivers las obtienen con `context.appContainer`. No construir repositorios ni clientes HTTP a mano.
3. **Nuevas llamadas a servicios de red**: añade la definición en `RateApiService.kt` y el mapeo en `RemoteModels.kt` con `@JsonClass(generateAdapter = true)`; respeta `lowDataMode`.
4. **Nuevas tablas locales**: entidad en `data/local/`, DAO y registro en `entities` de `AppDatabase`, con migración y esquema exportado (`app/schemas`).
5. **Nuevas preferencias**: en `AppPreferences` (DataStore) con valor por defecto y validación de rango; se editan desde `SettingsViewModel`.
6. **Widget**: nunca usa la red; lee de Room y se actualiza mediante `onRatesSaved` del repositorio.
7. **Textos**: en `res/values/strings.xml`; números y fechas con `AppFormatters`.
