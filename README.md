# Monitor de Tasas BCV & P2P (Venezuela) - `app-bcv`

Aplicación Android nativa desarrollada con **Kotlin** y **Jetpack Compose** para el seguimiento en tiempo real de las tasas de cambio del Banco Central de Venezuela (BCV), Euro oficial y mercados P2P (Binance y OKX USDT).

---

## 🚀 Características Principales

- **📊 Dashboard de Tasas en Vivo**:
  - Tasa Oficial Dólar BCV y Euro BCV.
  - Tasa P2P de USDT para Binance y OKX, **estimada** a partir de una referencia de mercado (Yadio / dólar paralelo ±0,2%); no se consulta directamente a los exchanges.
  - Cálculo de diferencial y spread en tiempo real con respecto a la tasa oficial.
  - Indicadores de máximo y mínimo del día en curso.
  - Sin datos inventados: si no hay conexión ni datos guardados, la app lo indica en vez de mostrar precios de ejemplo.

- **🔔 Notificaciones y Alertas Seleccionables**:
  - Notificaciones en la barra de estado de Android ante subidas (📈) o bajadas (📉) de precio.
  - Configuración independiente por divisa (USD BCV, EUR BCV, USDT Binance, USDT OKX).
  - Ajuste de umbral de sensibilidad de cambio porcentual (0.1%, 0.5%, 1.0%).
  - Alertas personalizadas de precio objetivo con notas.

- **📈 Historial y Gráficos Interactivos**:
  - Gráficos de evolución temporal en rangos de 7, 15, 30 y 60 días.
  - Inspección de precios en el gráfico al toque.
  - Métricas de rendimiento, precio promedio y volatilidad del período.

- **🧮 Conversor Rápido y Modo Offline**:
  - Teclado numérico integrado para conversiones instantáneas bidireccionales (USD/EUR/USDT ↔ VES).
  - Comparativa simultánea del valor en todos los mercados.
  - Persistencia local con **Room Database** para funcionamiento offline con caché de la última actualización real.
  - **Modo ahorro de datos**: usa el mínimo de peticiones (fuente alternativa solo si la principal falla), omite refrescos automáticos con datos de menos de 10 min y solo descarga el historial si está vacío. El refresco manual siempre consulta la red.

- **🎨 Diseño Editorial Moderno & Modo Oscuro/Claro**:
  - Interfaz basada en Material Design 3 con paleta editorial de alto contraste.
  - Soporte completo para temas Claro, Oscuro y Automático del Sistema.

---

## 🛠️ Stack Tecnológico

- **Lenguaje**: Kotlin
- **UI Toolkit**: Jetpack Compose con Material 3
- **Arquitectura**: MVVM (Model-View-ViewModel) + Clean Architecture
- **Base de Datos Local**: Room Database + SQLite
- **Preferencias**: Jetpack DataStore (tema, color dinámico, modo ahorro de datos y notificaciones)
- **Segundo plano**: WorkManager + AlarmManager (alarmas exactas)
- **Networking**: Retrofit 2 + Moshi + OkHttp
- **Corrutinas & Reactividad**: Kotlin Coroutines + StateFlow / Flow
- **Notificaciones**: Android NotificationManager & NotificationChannels

---

## 📋 Requisitos de Compilación

- Android Studio con soporte para AGP 9.1
- JDK 17 o superior
- Android SDK 36.1 (`compileSdk`/`targetSdk` 36)
- Min SDK: 24 (Android 7.0)

---

## 🔧 Instalación y Compilación Local

1. Clona el repositorio:
   ```bash
   git clone https://github.com/tu-usuario/app-bcv.git
   cd app-bcv
   ```

2. Abre el proyecto en Android Studio.

3. Sincroniza las dependencias de Gradle.

4. Compila y ejecuta en un dispositivo o emulador:
   ```bash
   ./gradlew assembleDebug
   ```

---

## 📄 Licencia

Este proyecto está bajo la licencia MIT.
