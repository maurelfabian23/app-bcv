# Monitor de Tasas BCV & USDT P2P (Venezuela) - `app-bcv`

Aplicación Android nativa desarrollada con **Kotlin** y **Jetpack Compose** para seguir las tasas de cambio del Banco Central de Venezuela (Dólar y Euro oficiales) y una referencia de mercado para el USDT P2P.

---

## 🚀 Características Principales

- **📊 Dashboard de tasas**:
  - Dólar BCV y Euro BCV (fuente oficial) y **USDT P2P**: una única tarjeta con una **referencia de mercado** (Yadio / dólar paralelo). No es el precio directo de Binance ni de OKX, y la app no inventa diferenciales entre exchanges.
  - Indica con honestidad la antigüedad de los datos ("Actualizado hace X min", con aviso cuando están desactualizados).
  - Rango del día calculado con las muestras guardadas ese día (se oculta si solo hay una).
  - Sin datos inventados: si no hay conexión ni datos guardados, la app lo indica en vez de mostrar precios de ejemplo.

- **🔔 Notificaciones y alertas** (pestaña *Alertas*, dividida en dos secciones):
  - *Alertas de precio*: precio objetivo por divisa, con notas, y estados activa / disparada / pausada.
  - *Notificaciones y permisos*: avisos de subida o bajada por divisa con umbral de sensibilidad, y los permisos que necesitan (notificaciones, alarmas exactas y exclusión de batería).
  - Reporte BCV de lunes a viernes a la hora elegida y reporte USDT P2P cada 2 horas dentro de una ventana configurable (silencio nocturno). Si la alarma suena sin conexión, el reporte se entrega al volver la red.
  - Guía inicial omitible que explica y solicita los permisos solo cuando el usuario lo decide.

- **📈 Historial y gráficos**:
  - Rangos de 7, 15, 30 y 60 días con fechas de inicio, mitad y fin en el eje X.
  - Inspección de precios al tocar o deslizar; promedio, variación y volatilidad del período.

- **🧮 Conversor offline**:
  - Conversión bidireccional USD / EUR / USDT ↔ VES con aritmética `BigDecimal` (redondeo `HALF_EVEN`).
  - Comparativa simultánea en todos los mercados y entrada numérica saneada (acepta coma o punto).

- **🧩 Widget de inicio (Glance)**: muestra las tres tasas con su variación (flecha + signo) y la hora de la tasa más antigua. **Nunca usa la red**: lee de la base local y se redibuja cuando la app guarda tasas nuevas.

- **⚙️ Ajustes**: apariencia (Automático / Claro / Oscuro y color dinámico), **modo ahorro de datos**, frecuencia de sincronización (15 / 30 / 60 min), hora del reporte BCV y ventana del reporte USDT P2P.

- **🎨 Diseño**: Material Design 3 con paleta editorial, modo claro/oscuro, formato numérico es-VE (`1.234,56`, `+0,45 %`), textos en `strings.xml`, soporte de fuente grande y **barra inferior o `NavigationRail`** según el ancho de pantalla (≥ 600 dp).

### Modo ahorro de datos
Usa el mínimo de peticiones: fuente alternativa solo si la principal falla, omite refrescos automáticos con datos de menos de 10 min y solo descarga el historial si está casi vacío. El refresco manual siempre consulta la red. Todo lo demás (widget, conversor, gráficos) trabaja sobre la base local.

---

## 🌐 Fuentes de datos

| Dato | Fuente |
|------|--------|
| Dólar y Euro BCV | `ve.dolarapi.com` (tasa oficial del BCV) |
| USDT P2P (referencia) | Yadio, con el dólar paralelo de `ve.dolarapi.com` como respaldo |
| Historial y gráficos | Base de datos local Room, alimentada con el histórico oficial y las muestras diarias |

---

## 🛠️ Stack Tecnológico

- **Lenguaje / UI**: Kotlin, Jetpack Compose con Material 3, Glance (widget)
- **Arquitectura**: MVVM + flujo unidireccional de datos; dependencias manuales con `AppContainer` y fábrica de ViewModels; pantallas sin ViewModel (estado + lambdas)
- **Datos**: Room (esquema versionado con migraciones en `app/schemas`) y DataStore para preferencias
- **Segundo plano**: WorkManager (sincronización periódica) + AlarmManager (reportes exactos)
- **Red**: Retrofit 2 + Moshi + OkHttp
- **Reactividad**: Kotlin Coroutines + StateFlow / Flow
- **Build**: Gradle con catálogo de versiones, R8 y reducción de recursos en Release

La estructura de paquetes y las reglas de contribución están en [`.agents/skills/bcv-architecture-and-standards`](.agents/skills/bcv-architecture-and-standards/references/package-structure.md) y en [`AGENTS.md`](AGENTS.md).

---

## 📋 Requisitos de Compilación

- Android Studio con soporte para AGP 9.1
- JDK 17 o superior para compilar la app. **Los tests unitarios (Robolectric, SDK 36) requieren JDK 21.**
- Android SDK 36.1 (`compileSdk`/`targetSdk` 36)
- Min SDK: 24 (Android 7.0)

---

## 🔧 Compilación y pruebas locales

```bash
git clone https://github.com/maurelfabian23/app-bcv.git
cd app-bcv
./gradlew assembleDebug          # APK de depuración
./gradlew testDebugUnitTest      # tests unitarios y de UI (JDK 21)
```

---

## 📦 APK Release y firma (GitHub Actions)

Cada push a `main` ejecuta [`.github/workflows/android-release.yml`](.github/workflows/android-release.yml), que compila el APK **Release** (con R8) y lo publica en **Actions → Artifacts → `app-release`** (se conserva 30 días). El `versionCode` sale del número de ejecución del workflow.

Para que el APK se firme con tu llave real (y pueda actualizarse sobre instalaciones anteriores), define estos **secretos del repositorio** (*Settings → Secrets and variables → Actions*):

| Secreto | Contenido |
|---------|-----------|
| `KEYSTORE_BASE64` | Keystore en Base64 (`base64 -w0 release.jks`) |
| `KEYSTORE_PASSWORD` | Contraseña del keystore |
| `KEY_ALIAS` | Alias de la llave |
| `KEY_PASSWORD` | Contraseña de la llave |

Sin ellos, el build no falla: firma con la llave de depuración de Android, el APK es instalable, pero el workflow y Gradle emiten un **aviso** porque ese APK no se podrá actualizar sobre uno firmado con la llave real.

La distribución prevista es solo por APK (sideload), por lo que se mantienen los permisos de alarmas exactas y de exclusión de batería, y la app guía al usuario para concederlos.

---

## 🗺️ Pendiente / ideas

Brecha cambiaria con gráfico histórico, compartir tasas (texto o imagen), alertas por porcentaje o recurrentes, rangos 90D / 1A con exportación CSV y una fuente P2P real de Binance / OKX.

---

## 📄 Licencia

Este proyecto está bajo la licencia MIT.
