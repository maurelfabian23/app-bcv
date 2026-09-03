# Guía de Integridad de Datos y Seguridad en `app-bcv`

### 1. Almacenamiento Seguro y Preferencias
- Actualmente el proyecto usa `SharedPreferences` para preferencias de notificaciones.
- Para datos sensibles futuros (como tokens de autenticación o claves de usuario):
  - No uses texto plano en `SharedPreferences`.
  - Migra a **`EncryptedSharedPreferences`** (Security Crypto) o **`Jetpack DataStore Preferences`**.

### 2. Prevención de Inyección y Malformación en SQLite
- El uso de Room con `@Query`, `@Insert` y parámetros nombrados (`:currencyId`, `:alertId`) protege intrínsecamente contra inyecciones SQL en comparación con queries sin escapar.
- Mantén todas las consultas tipadas en los DAOs (`RateDao.kt`, `AlertDao.kt`).

### 3. Redondeo Financiero Seguro
Al convertir montos grandes en Bolívares (VES), un redondeo inapropiado puede generar diferencias notorias:
- Utiliza siempre `BigDecimal` o `kotlin.math.round(valor * 100.0) / 100.0` para montos en VES.
- Para tasas de cambio con 4 decimales: `kotlin.math.round(valor * 10000.0) / 10000.0`.
- Especifica el modo de redondeo `RoundingMode.HALF_EVEN` (redondeo bancario) en cálculos críticos.

### 4. Resumen de Seguridad de Red
- En `AndroidManifest.xml`, mantén únicamente los permisos indispensables:
  - `INTERNET` (Peticiones REST)
  - `ACCESS_NETWORK_STATE` (Detección de conectividad)
  - `POST_NOTIFICATIONS` (Notificaciones a partir de Android 13)
- No solicites permisos peligrosos innecesarios (e.g. cámara, ubicación o almacenamiento externo).

