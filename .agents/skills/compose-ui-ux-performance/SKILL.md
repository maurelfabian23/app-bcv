---
name: compose-ui-ux-performance
description: >-
  Use this skill when developing or optimizing UI components, Jetpack Compose screens,
  custom Canvas drawings, animations, and user experience flows in app-bcv. It provides
  rules for 60/120 FPS rendering, recomposition optimization, touch responsiveness,
  and Material 3 editorial styling.
---

# Fluidez, Rendimiento de UI y Experiencia de Usuario: app-bcv

Esta guía establece los principios y técnicas obligatorias para mantener una interfaz con **fluidez consistente (60/120 FPS)**, alta respuesta táctil, accesibilidad y fidelidad visual con Material 3 en `app-bcv`.

---

## 1. Reglas de Estabilidad y Recomposición en Jetpack Compose

### 1.1 Claves Únicas y Estables en Listas (`LazyColumn` / `LazyRow`)
- Proporciona siempre un `key` y un `contentType` en cada item de listas perezosas para que Compose reutilice nodos en lugar de recrearlos al hacer scroll:
  ```kotlin
  LazyColumn(
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
      items(
          items = rates,
          key = { it.currencyId },
          contentType = { "rate_card" }
      ) { rate ->
          RateCard(rate = rate, ...)
      }
  }
  ```

### 1.2 Memoización y `derivedStateOf`
- Evita cálculos pesados (formateo de fechas, cálculo de spread, promedios de listas) directamente en el cuerpo del Composable sin `remember`.
- Utiliza `remember(keys)` cuando dependa de parámetros:
  ```kotlin
  val spreadPercent = remember(usdBcv, usdtBinance) {
      if (usdBcv > 0) ((usdtBinance - usdBcv) / usdBcv) * 100.0 else 0.0
  }
  ```
- Si el estado cambia con alta frecuencia (como scroll offset o scrubbing de gráfico), usa `derivedStateOf` para evitar recomposiciones de todo el árbol.

### 1.3 Modificadores y Asignación de Objetos
- **Cero alocación de memoria durante la fase de dibujo**: En bloques `Canvas` o `Modifier.drawWithContent`, **nunca** instancies objetos pesados (`Paint`, `Path`, `SimpleDateFormat`) dentro de `drawScope`. Decláralos y recíclalos en un `remember`.

---

## 2. Canvas Nativo y Gráficos Táctiles de Alta Frecuencia

Para componentes visuales interactivos como [`InteractiveRateChart.kt`](file:///workspaces/app-bcv/app/src/main/java/com/example/ui/components/InteractiveRateChart.kt):

1. **Gestos Fluídos**: Emplea `pointerInput` combinando `detectDragGestures` y `detectTapGestures` para permitir exploración táctil (*scrubbing*) continua sin saltos.
2. **Animación de Entrada Suave**: Utiliza `Animatable` con `FastOutSlowInEasing` para dibujar la curva progresivamente sin bloquear el hilo principal.
3. **Métricas Claras**: Muestra indicadores de variación porcentual instantánea y badges de tendencia con colores con alto contraste (`BullishGreen` vs `BearishRed`).

---

## 3. Principios de Diseño Editorial y Experiencia de Usuario (UX)

1. **Consistencia Cromática**:
   - `EditorialIceBlue` (`#D0E4FF`) para el Dólar oficial BCV.
   - `EuroBlue` (`#7DD3FC`) para el Euro oficial.
   - `BinanceGold` (`#F3BA2F`) para el mercado P2P Binance.
   - `OkxBlue` (`#38BDF8`) para el mercado P2P OKX.
2. **Adaptabilidad a Modo Claro y Oscuro**:
   - Todos los fondos, textos y bordes deben definirse a través de `MaterialTheme.colorScheme` o la paleta extendida en [`Color.kt`](file:///workspaces/app-bcv/app/src/main/java/com/example/ui/theme/Color.kt).
   - Mantén la barra de estado y la barra de navegación del sistema sincronizadas mediante `WindowCompat.getInsetsController`.
3. **Retroalimentación en Acciones del Usuario**:
   - En el convertidor de divisas, anima el intercambio (*swap*) con `animateFloatAsState` (rotación de 180°).
   - En el refresco de tasas, muestra una animación sutil de rotación en el icono de recarga mientras `isRefreshing` esté activo.
   - En entradas de texto numérico, fuerza `KeyboardType.Decimal` o `KeyboardType.Number` y valida en tiempo real sin cierres inesperados.

---

## 4. Referencias y Ejemplos

- [Checklist de Rendimiento en Compose](./references/compose-performance-checklist.md)
- [Ejemplo de Gráfico Canvas Optimizado](./examples/optimized-canvas-chart.kt)

