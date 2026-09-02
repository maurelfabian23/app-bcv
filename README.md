# Monitor de Tasas BCV & P2P (Venezuela) - `app-bcv`

Aplicación Android nativa desarrollada con **Kotlin** y **Jetpack Compose** para el seguimiento en tiempo real de las tasas de cambio del Banco Central de Venezuela (BCV), Euro oficial y mercados P2P (Binance y OKX USDT).

---

## 🚀 Características Principales

- **📊 Dashboard de Tasas en Vivo**:
  - Tasa Oficial Dólar BCV y Euro BCV.
  - Tasa P2P de USDT en Binance y OKX (~930+ Bs/USDT).
  - Cálculo de diferencial y spread en tiempo real con respecto a la tasa oficial.
  - Indicadores de máximos y mínimos diarios (24h).

- **🔔 Notificaciones y Alertas Seleccionables**:
  - Notificaciones en la barra de estado de Android ante subidas (📈) o bajadas (📉) de precio.
  - Configuración independiente por divisa (USD BCV, EUR BCV, USDT Binance, USDT OKX).
  - Ajuste de umbral de sensibilidad de cambio porcentual (0.1%, 0.5%, 1.0%).
  - Alertas personalizadas de precio objetivo con notas.

- **📈 Historial y Gráficos Interactivos**:
  - Gráficos de evolución temporal en rangos de 7 días, 1 mes, 3 meses, 6 meses y 1 año.
  - Inspección de precios en el gráfico al toque.
  - Métricas de rendimiento, precio promedio y volatilidad del período.

- **🧮 Conversor Rápido y Modo Offline**:
  - Teclado numérico integrado para conversiones instantáneas bidireccionales (USD/EUR/USDT ↔ VES).
  - Comparativa simultánea del valor en todos los mercados.
  - Persistencia local con **Room Database** para funcionamiento 100% offline con caché de última actualización.

- **🎨 Diseño Editorial Moderno & Modo Oscuro/Claro**:
  - Interfaz basada en Material Design 3 con paleta editorial de alto contraste.
  - Soporte completo para temas Claro, Oscuro y Automático del Sistema.

---

## 🛠️ Stack Tecnológico

- **Lenguaje**: Kotlin
- **UI Toolkit**: Jetpack Compose con Material 3
- **Arquitectura**: MVVM (Model-View-ViewModel) + Clean Architecture
- **Base de Datos Local**: Room Database + SQLite
- **Networking**: Retrofit 2 + Moshi + OkHttp
- **Corrutinas & Reactividad**: Kotlin Coroutines + StateFlow / Flow
- **Notificaciones**: Android NotificationManager & NotificationChannels

---

## 📋 Requisitos de Compilación

- Android Studio Iguana / Ladybug o superior
- JDK 17 o superior
- Android SDK 34 (Android 14) o superior
- Min SDK: 26 (Android 8.0 Oreo)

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
