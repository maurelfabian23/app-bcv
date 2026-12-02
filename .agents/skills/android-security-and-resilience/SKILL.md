---
name: android-security-and-resilience
description: >-
  Use this skill when handling data security, financial calculations, API communication,
  runtime permissions, and offline resilience in app-bcv. It provides standards for
  safe input handling, precision arithmetic, network timeouts, and graceful offline degradation.
---

# Seguridad, Integridad de Datos y Resiliencia Offline: app-bcv

Esta guía establece los requisitos de **seguridad en aplicaciones financieras**, integridad de datos numéricos y estrategias de resiliencia ante pérdidas de conectividad para `app-bcv`.

---

## 1. Integridad en Cálculos Financieros y Sanitización

### 1.1 Precisión Numérica y Prevención de Desbordamiento
- En aplicaciones financieras venezolanas con cifras elevadas y variaciones fraccionarias, los errores de punto flotante de `Double` pueden causar discrepancias acumuladas.
- **Regla**: Para operaciones de conversión y display, redondea de forma consistente a 2 o 4 decimales según el activo, o utiliza `BigDecimal` cuando se requiera precisión monetaria exacta:
  ```kotlin
  // Redondeo seguro a 2 decimales para VES
  val safePrice = BigDecimal(rawPrice).setScale(2, RoundingMode.HALF_EVEN).toDouble()
  ```
- Al formatear texto en pantalla, especifica siempre `Locale.US` o `Locale.getDefault()` de manera explícita para evitar inconsistencias con comas `,` y puntos `.`.

### 1.2 Sanitización y Validación de Inputs de Usuario
- Valida rigurosamente cualquier entrada en campos de texto (como la calculadora o diálogo de alertas) antes de procesarla:
  - Limita la longitud máxima de caracteres (prevenir `OutOfMemory` o desbordamiento visual).
  - Permite únicamente un separador decimal (`.` o `,`).
  - Protege contra valores negativos o no numéricos mediante `toDoubleOrNull() ?: 0.0`.
  - Ignora o previene divisiones por cero (`if (rateTarget > 0) ...`).

---

## 2. Seguridad en Comunicaciones de Red

1. **Protocolo HTTPS Obligatorio**: Todas las conexiones remotas a `ve.dolarapi.com` y `api.yadio.io` deben realizarse exclusivamente sobre TLS/HTTPS. Nunca uses `android:usesCleartextTraffic="true"`.
2. **Timeouts Controlados en OkHttpClient**: Las conexiones móviles en Venezuela pueden sufrir alta latencia o pérdida de paquetes. Configura timeouts razonables (e.g. 8 a 10 segundos) para que la app no quede bloqueada y conmute rápidamente al modo offline con datos en caché:
   ```kotlin
   OkHttpClient.Builder()
       .connectTimeout(8, TimeUnit.SECONDS)
       .readTimeout(8, TimeUnit.SECONDS)
       .build()
   ```
3. **Manejo Seguro de Excepciones de Red**: Captura `IOException`, `SocketTimeoutException` y `HttpException` en el repositorio sin propagar crashes a la UI. Siempre retorna un fallback de la base de datos Room.

---

## 3. Manejo de Permisos en Tiempo de Ejecución (Android 13+)

- A partir de Android 13 (API 33), el permiso `android.permission.POST_NOTIFICATIONS` requiere consentimiento explícito del usuario.
- **Buena Práctica**:
  - No pidas el permiso abruptamente al abrir la app.
  - Solicítalo en el momento contextual adecuado (por ejemplo, cuando el usuario active una alerta en [`AlertsScreen.kt`](file:///workspaces/app-bcv/app/src/main/java/com/example/ui/screens/alerts/AlertsScreen.kt)).
  - Si el permiso es denegado, muestra un mensaje informativo explicándole cómo activarlo en los ajustes del sistema sin bloquear el resto de la aplicación.

---

## 4. Resiliencia Offline-First

El proyecto debe operar sin problemas en túneles, aviones o zonas con fallas de servicio móvil:
1. **Room como Fuente de Verdad**: La pantalla siempre lee de la base de datos local SQLite mediante Flow.
2. **Sembrado Automático Inicial**: Si la base de datos está vacía, [`initializeDefaultDataIfNeeded()`](file:///workspaces/app-bcv/app/src/main/java/com/example/data/repository/RateRepository.kt#L46) inserta tasas de referencia iniciales para que el usuario nunca vea pantallas en blanco.
3. **Marcas de Tiempo Transparentes**: Muestra siempre al usuario la fecha y hora de la última sincronización para garantizar transparencia en la cotización utilizada.

---

## 5. Referencias y Ejemplos

- [Integridad de Datos y Seguridad](./references/security-and-data-integrity.md)
- [Ejemplo de Flujo Seguro de Conversión](./examples/safe-converter-flow.kt)

