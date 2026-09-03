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

