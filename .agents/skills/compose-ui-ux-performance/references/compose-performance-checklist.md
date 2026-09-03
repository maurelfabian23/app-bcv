# Checklist de Rendimiento para Jetpack Compose en `app-bcv`

Antes de enviar código de interfaz o dar por finalizada una pantalla, verifica los siguientes puntos:

### 1. Recomposiciones Innecesarias
- [ ] ¿Los parámetros de listas en componentes hijos son inmutables o estables (`List<RateEntity>`)?
- [ ] ¿Se usan lambdas directas o referencias a métodos para callbacks en lugar de crear instancias complejas en cada frame?
- [ ] ¿Los cálculos numéricos (promedios, spreads, conversiones de moneda) están envueltos en `remember(dependencias)`?
- [ ] ¿Se utiliza `derivedStateOf` si un valor se deriva de estados que cambian con alta frecuencia?

### 2. Listas y Scroll
- [ ] ¿Todas las llamadas a `LazyColumn` o `LazyRow` definen un `key` único?
- [ ] ¿Se usa `contentType` cuando hay tipos heterogéneos de elementos (e.g. encabezado vs tarjetas)?
- [ ] ¿Se evitó anidar listas desplazables verticales dentro de otras listas verticales sin altura fija?

### 3. Canvas y Gráficos
- [ ] ¿La creación de `Path()` o pinceles se realiza fuera del bucle de dibujo o se reinicia (`path.reset()`) sin re-instanciar?
- [ ] ¿Las curvas de Bézier tienen coordenadas normalizadas calculadas a partir del tamaño real del canvas (`size.width`, `size.height`)?

### 4. Experiencia de Usuario y Accesibilidad
- [ ] ¿Todos los botones con iconos tienen un `contentDescription` descriptivo en español?
- [ ] ¿Los botones y áreas interactivas cumplen con el área táctil mínima de 48x48 dp?
- [ ] ¿El texto mantiene un contraste legible en tema oscuro (`DarkTextPrimary` sobre `DarkSurface`) y en tema claro?
- [ ] ¿Hay `testTag` colocado en los componentes principales para pruebas instrumentadas y de captura de pantalla con Roborazzi?

