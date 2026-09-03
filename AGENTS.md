# Reglas de Proyecto: Monitor de Tasas BCV & P2P (`app-bcv`)

Este archivo define las reglas obligatorias de desarrollo, calidad de código y diseño para cualquier agente o desarrollador que trabaje en este repositorio.

---

## 1. Skills del Espacio de Trabajo (.agents/skills/)

El proyecto cuenta con skills especializadas diseñadas específicamente para sus estándares:

1. **[`bcv-architecture-and-standards`](.agents/skills/bcv-architecture-and-standards/SKILL.md)**:
   - Patrón MVVM + Clean Architecture + Flujo Unidireccional de Datos (UDF).
   - Estructura y convención de paquetes en `com.example.data`, `ui`, `theme`.
   - Única fuente de verdad en `RateRepository` con persistencia en `AppDatabase` (Room).
   - Concurrencia de red no bloqueante con Coroutines y Flow.

2. **[`compose-ui-ux-performance`](.agents/skills/compose-ui-ux-performance/SKILL.md)**:
   - Garantizar tasa de refresco fluida (60/120 FPS).
   - Reutilización de nodos con `key` y `contentType` en `LazyColumn`.
   - Cero alocación de objetos (`Path`, `Paint`) dentro de bloques de dibujo en `Canvas`.
   - Consistencia con el sistema de diseño Material 3 y la paleta editorial en `Color.kt`.
   - Soporte estricto para modo Claro, Oscuro y contraste accesible.

3. **[`android-security-and-resilience`](.agents/skills/android-security-and-resilience/SKILL.md)**:
   - Sanitización de entradas numéricas de usuario en convertidores y diálogos de alerta.
   - Precisión aritmética y redondeo financiero (`BigDecimal` / `RoundingMode.HALF_EVEN`).
   - Resiliencia offline total ante caídas de red y manejo seguro de excepciones HTTP/OkHttp.
   - Solicitud no invasiva del permiso `POST_NOTIFICATIONS` en Android 13+.

---

## 2. Reglas Mandatorias de Codificación

- **Preservación de Comentarios**: Mantén siempre los comentarios y docstrings existentes a menos que se requiera refactorizar su comportamiento directo.
- **Inmutabilidad de Datos**: En modelos de estado y entidades Room, todas las variables de datos deben declararse con `val`.
- **UI Reactiva**: La UI nunca debe mutar estado directamente; debe emitir eventos o invocar métodos del ViewModel, el cual actualiza los `StateFlow`.
- **Modo Ahorro y Conectividad**: Toda nueva función que requiera tráfico de red debe considerar el modo de bajo consumo de datos (`lowDataMode`) y apoyarse en la base de datos local SQLite.

---

## 3. Protocolo Obligatorio de Compilación: Generación Dual (Debug + Release)

Para garantizar que el usuario siempre cuente con una versión óptima para probar en su dispositivo físico, **cualquier agente o desarrollador que realice cambios de código y deba generar o verificar el APK debe compilar obligatoriamente tanto la variante `Debug` como la variante `Release`**.

### 3.1 Justificación Técnica
- **Limitación de Jetpack Compose en Debug**: En modo Debug, Compose desactiva la compilación AOT de ART (Android Runtime), desactiva la optimización de bytecode e inyecta instrumentación de inspección en cada `@Composable`. Esto produce tirones (*jank* y caídas de frames a 20-30 FPS) al hacer scroll.
- **Fidelidad de Experiencia en Release**: La variante Release activa los perfiles de referencia (*Baseline Profiles*), la compilación AOT nativa y desactiva el rastreo de depuración, garantizando la fluidez real a **60 / 120 FPS** en dispositivos físicos.

### 3.2 Regla de Ejecución
Siempre que se ejecute la compilación del APK tras implementar cambios, **NO** compilar únicamente `assembleDebug`. Se debe ejecutar la compilación dual:

```bash
# Compilación dual obligatoria de ambas variantes:
./gradlew assembleDebug assembleRelease
```

O en su defecto, si se ejecuta primero `assembleDebug`, debe dispararse inmediatamente `assembleRelease` a continuación.

### 3.3 Requisitos de Entorno y Memoria en el Servidor (Codespaces / VM)
El empaquetado de la variante Release ejecuta tareas intensivas de dexing (`mergeDexRelease`, `compileReleaseArtProfile`). Para evitar que el kernel de Linux termine el demonio de Gradle por falta de memoria RAM (*OOM / Daemon disappeared*), se deben respetar los siguientes estándares:

1. **Memoria Swap Activa**:
   - Verificar siempre que haya memoria swap activa antes de compilar (`free -m`). Si no hay swap disponible, crearla temporalmente:
     ```bash
     sudo fallocate -l 2G /tmp/swap && sudo chmod 600 /tmp/swap && sudo mkswap /tmp/swap && sudo swapon /tmp/swap
     ```
2. **Configuración en `gradle.properties`**:
   - Mantener `org.gradle.jvmargs=-Xmx2048m -XX:+UseG1GC -Dfile.encoding=UTF-8`
   - Mantener `org.gradle.parallel=false`
   - Mantener `org.gradle.workers.max=1`
3. **Firma Automática en `app/build.gradle.kts`**:
   - La variante `release` está configurada con fallback automático a `debugConfig` en caso de no existir `my-upload-key.jks`. Esto asegura que el APK Release siempre quede firmado y listo para ser instalado directamente en cualquier dispositivo de prueba.

### 3.4 Rutas de los Artefactos Generados
Al finalizar la compilación dual, informar al usuario la disponibilidad de ambos archivos:
- **APK Debug** *(para depuración o emuladores)*: `app/build/outputs/apk/debug/app-debug.apk`
- **APK Release** *(para instalación en teléfono y pruebas de fluidez)*: `app/build/outputs/apk/release/app-release.apk`


