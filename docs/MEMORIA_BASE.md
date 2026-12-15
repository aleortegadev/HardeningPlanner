# Memoria del Proyecto — HardeningPlanner

**Módulo:** Programación Avanzada (2.º DAM)  
**Resultados de aprendizaje:** RA2 (Algoritmos exactos y estructuras de datos) y RA3 (Programación heurística)  
**Tecnología:** Kotlin (JVM 21) + Compose Multiplatform Desktop (Material 3) + JUnit 5

---

## 1. Nombre y objetivo del proyecto

**HardeningPlanner** es una aplicación de escritorio orientada a la **ciberseguridad defensiva y la gestión de riesgos**. Su objetivo es ayudar a un administrador de sistemas o equipo de seguridad a **decidir qué parches y medidas de endurecimiento (*hardening*) aplicar primero** durante una ventana de mantenimiento limitada, respetando las dependencias técnicas entre servicios y maximizando la reducción total de riesgo.

Además de resolver el problema, la aplicación permite **comparar de forma objetiva y visual** dos estrategias algorítmicas sobre los mismos escenarios: un **algoritmo exacto** (Backtracking con poda — RA2) y una **estrategia heurística** (Voraz con visión de dependencias + Búsqueda Local — RA3).

---

## 2. Problema que resuelve

- **Problema real:** Tras una auditoría de seguridad, una empresa acumula decenas de vulnerabilidades y tareas de *hardening* (actualizar OpenSSL, parchear bases de datos, activar MFA, aislar contenedores, cerrar puertos). Nunca se pueden aplicar todas a la vez por falta de tiempo de parada y porque algunas dependen de otras.
- **Usuarios potenciales:** Administradores de sistemas (SysAdmins), equipos Blue Team / SecOps y responsables de mantenimiento de infraestructuras.
- **Datos de entrada:**
  - Ventana máxima de mantenimiento en minutos (`maxWindowMinutes`).
  - Inventario de acciones (`HardeningAction`): ID, nombre, activo afectado, categoría, severidad, duración en minutos (`durationMinutes`), reducción de riesgo (`riskReduction`) y lista de dependencias previas (`dependencies`).
- **Resultado esperado:** Un plan ordenado topológicamente con el subconjunto de acciones que elimina el máximo riesgo posible sin superar el tiempo disponible ni incumplir ninguna dependencia.
- **Restricciones:**
  1. La suma de minutos de las acciones elegidas no puede superar `maxWindowMinutes`.
  2. Para incluir una acción $B$ que depende de $A$, $A$ debe estar incluida y ejecutarse antes que $B$.
  3. No puede haber dependencias circulares (ciclos).
- **Modelado algorítmico:** Variante del **Problema de la Mochila con Precedencias (*Precedence-Constrained Knapsack / Scheduling*)**, problema NP-difícil en el que la búsqueda exhaustiva crece exponencialmente ($O(2^V)$).

---

## 3. Estructuras de datos utilizadas y justificación

```mermaid
flowchart LR
    A1["A1: OpenSSL<br/>20m · 22r"] --> A2["A2: Nginx TLS<br/>25m · 55r"]
    A2 --> A8["A8: MFA Admin<br/>18m · 46r"]
    A3["A3: Root SSH<br/>10m · 28r"] --> A4["A4: Fail2Ban<br/>15m · 24r"]
    A5["A5: Backup DB<br/>25m · 35r"] --> A6["A6: Permisos SQL<br/>15m · 42r"]
```

| Estructura de datos | Dónde se usa | Por qué se elige | Ventaja frente a alternativas |
| :--- | :--- | :--- | :--- |
| **Grafo Dirigido Acíclico (DAG) con listas de adyacencia (`Map<String, List<String>>`)** | `DependencyGraph` (`prerequisites` y `dependents`) | Modela las flechas "requiere antes" y "desbloquea después". | Ocupa $O(V + E)$ frente a $O(V^2)$ de una matriz de adyacencia (en infraestructuras reales cada nodo tiene pocas aristas). Mantener ambas direcciones da acceso $O(1)$ tanto hacia atrás (Backtracking) como hacia delante (Kahn y Heurística). |
| **`LinkedHashMap<String, HardeningAction>`** | `actionsById` | Acceso instantáneo a los datos de cualquier acción por su ID. | Búsqueda $O(1)$ frente a $O(V)$ de buscar en una `List`, conservando el orden de inserción para la interfaz. |
| **Cola FIFO (`ArrayDeque<String>`)** | `topologicalSort()` (Algoritmo de Kahn) y BFS | Procesar los nodos con grado de entrada `0` en orden de llegada. | Extraer el primer elemento (`removeFirst`) cuesta $O(1)$ frente a $O(N)$ de un `ArrayList` (que desplaza todos los elementos), y usa menos memoria y mejor caché que `LinkedList`. |
| **Arrays primitivos (`BooleanArray`, `IntArray`)** | `ExactBacktrackingSolver` | Almacenar el estado de inclusión y los índices de prerrequisitos durante la recursión. | Acceso indexado en $O(1)$ y cero creación de objetos temporales en cada nodo del árbol de búsqueda. |
| **Conjuntos (`MutableSet<String>`)** | `HeuristicSolver` y `AlgorithmStep` | Comprobar pertenencia de acciones seleccionadas y dependencias satisfechas. | Comprobación `id in selected` en $O(1)$ promedio frente a $O(N)$ en listas. |

---

## 4. Algoritmo exacto y explicación de su funcionamiento (RA2)

### Validación previa: Algoritmo de Kahn ($O(V + E)$)
Antes de optimizar, `DependencyGraph.topologicalSort()` calcula el grado de entrada (`inDegree`) de cada nodo, encola los nodos con `inDegree == 0` y va liberando dependientes. Si al terminar no se han visitado todos los nodos, detecta un **ciclo** y devuelve los nodos implicados. Si es válido, entrega un **orden topológico** en el que toda dependencia aparece antes que la acción que la necesita.

### Algoritmo exacto: Backtracking con poda (*Branch & Bound*)
Implementado en `ExactBacktrackingSolver.kt`, recorre las acciones en orden topológico (`idx = 0..n-1`) formando un árbol binario de decisiones:

1. **Rama "Incluir acción `idx`":** solo se explora si todas sus dependencias previas están activas en `currentSelection` y si cabe en `remainingTime`. Se prueba primero para elevar rápidamente `bestRisk`.
2. **Rama "No incluir acción `idx`":** explora el subárbol sin esa acción.
3. **Caso base (`idx == n`):** si `currentRisk > bestRisk` (o empate en riesgo con menor tiempo), actualiza el óptimo global.

---

## 5. Toma de decisiones y podas del algoritmo exacto

Para reducir drásticamente el árbol exponencial $O(2^V)$ sin perder jamás la garantía del óptimo, el algoritmo aplica **dos podas**:

1. **Poda por restricciones (factibilidad):** si falta algún requisito previo o la acción excede los minutos restantes, la rama de inclusión se descarta en el acto sin descender por ella.
2. **Poda por cota superior optimista (*Branch & Bound*):** antes de ramificar en `idx`, calcula `computeUpperBound(idx, remainingTime)` sumando el riesgo de todas las acciones futuras que aún caben en `remainingTime` y cuyos prerrequisitos previos no hayan sido descartados. Si:
   $$\text{currentRisk} + \text{upperBound} \le \text{bestRisk}$$
   es matemáticamente imposible superar el récord actual por esa rama, por lo que **se poda entera**.

- **Garantía:** Si finaliza sin alcanzar el límite de seguridad (`timeoutMs`), **garantiza el óptimo matemático global**.
- **Limitación:** En el peor caso sigue siendo exponencial $O(2^V)$. En escenarios de 30–40+ acciones el número de nodos crece de forma explosiva (más de 1.000.000 de nodos con 32 acciones).

---

## 6. Heurística utilizada y clasificación (RA3)

Implementada en `HeuristicSolver.kt`, combina **dos técnicas heurísticas complementarias**:

1. **Heurística constructiva — Algoritmo Voraz (*Greedy*) con *lookahead* de dependencias:**
   - En cada paso evalúa todas las acciones disponibles (dependencias cumplidas y que caben en el tiempo restante) usando la función de puntuación:
     $$\text{score}(u) = \frac{\text{riesgo}(u)}{\text{tiempo}(u)} + \alpha \cdot \frac{\text{riesgo}(u) + \text{riesgoDesbloqueado}(u)}{\text{tiempo}(u) + \text{tiempoDesbloqueado}(u)}$$
     con $\alpha = 0.55$, premiando así tanto la eficiencia inmediata como la capacidad de desbloquear tareas críticas posteriores.
   - Selecciona la acción de mayor `score` hasta que ninguna más quepa.

2. **Heurística de mejora — Búsqueda Local (*Hill Climbing* sobre el DAG):**
   - Parte del plan voraz e intenta mejorarlo explorando dos vecindarios válidos:
     - **Vecindario 1 (eliminación de rama + relleno):** elimina una acción seleccionada (y sus dependientes seleccionados) y rellena el tiempo liberado de forma voraz con acciones alternativas.
     - **Vecindario 2 (inserción de cadena):** intenta introducir una acción no seleccionada junto con sus ancestros pendientes, retirando las acciones hoja de menor ratio riesgo/tiempo si hace falta hacer sitio (protegiendo siempre la cadena de ancestros necesaria).
   - Acepta siempre el mejor vecino que mejore el riesgo total hasta llegar a un **óptimo local**.

- **Limitación:** No garantiza matemáticamente el óptimo global (puede quedar atrapada en un óptimo local), pero en la práctica resuelve escenarios grandes en **~1 milisegundo** logrando soluciones óptimas o muy próximas al óptimo.

---

## 7. Mejoras respecto a la versión inicial

La evolución del proyecto sigue tres saltos medibles:
1. **Backtracking sin cota superior → Backtracking con poda por cota (*Branch & Bound*):** reduce masivamente los nodos explorados manteniendo exactamente el mismo óptimo (verificado por test unitario en `ExactBacktrackingSolverTest`).
2. **Voraz puro → Voraz + Búsqueda Local:** la fase de búsqueda local corrige errores típicos del voraz (como caer en "trampas" de tareas rápidas de bajo impacto acumulado), mejorando la solución en los 4 escenarios de prueba (`135→153`, `98→108`, `299→301` y `512→530`).
3. **Exacto (RA2) → Heurística (RA3):** pasa de explorar más de 1.000.000 de nodos en ~103 ms en el escenario grande (32 acciones) a resolverlo en **1,14 ms** (~90 veces más rápido) alcanzando el **100 %** del óptimo.

---

## 8. Pruebas y comparación de resultados

Todas las pruebas se ejecutan de forma reproducible con `./gradlew test` y desde la pestaña **Comparativa RA2 vs. RA3 → Benchmark 4 Escenarios** de la interfaz:

| Escenario | $V$ | Ventana | Exacto (RA2) | Nodos (Podas) | T. Exacto | Voraz puro | Voraz + Local (RA3) | T. Heurística | % Óptimo |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| 1. Oficina Pequeña | 8 | 75 min | 153 pts | 58 (30) | 0,34 ms | 135 pts | 153 pts (+2 swaps) | 0,28 ms | 100,0 % |
| 2. Trampa Voraz | 10 | 60 min | 108 pts | 150 (81) | 0,05 ms | 98 pts | 108 pts (+1 swap) | 0,19 ms | 100,0 % |
| 3. Empresa Mediana | 18 | 120 min | 301 pts | 2.116 (1.283) | 0,53 ms | 299 pts | 301 pts (+1 swap) | 0,52 ms | 100,0 % |
| 4. Datacenter Grande | 32 | 180 min | 530 pts | 1.026.942 (662.751) | 102,92 ms | 512 pts | 530 pts (+2 swaps) | 1,14 ms | 100,0 % |

**Casos verificados por JUnit 5:**
- Construcción correcta de `dependents`, orden topológico válido y detección exacta de ciclos (`DependencyGraphTest`).
- Optimalidad exacta, reducción de nodos mediante poda por cota y respeto de dependencias (`ExactBacktrackingSolverTest`).
- Cumplimiento estricto de tiempo y dependencias en todos los presets, mejora garantizada de la búsqueda local frente al voraz puro y serialización JSON (`HeuristicSolverTest`).

---

## 9. Uso de herramientas de apoyo en el desarrollo

Durante el diseño, aprendizaje de complejidad algorítmica y depuración se utilizaron herramientas de asistencia al desarrollo, validando siempre la arquitectura, la corrección de los algoritmos y los resultados mediante pruebas unitarias en JUnit 5.

---

## 10. Conclusiones, dificultades y posibles mejoras

### Conclusiones
- El problema real de planificación de *hardening* encaja de forma natural en un DAG con optimización combinatoria.
- El algoritmo exacto (RA2) es insustituible cuando se exige certeza matemática en inventarios pequeños o medianos, pero su naturaleza exponencial $O(2^V)$ obliga a incorporar técnicas heurísticas (RA3) cuando la infraestructura crece.
- Combinar una fase constructiva voraz con visión de dependencias y una fase de búsqueda local logra un equilibrio excelente entre calidad de solución y tiempo de respuesta.

### Dificultades encontradas
- **Invariantes del DAG en Búsqueda Local:** durante las pruebas unitarias se detectó que, al hacer hueco eliminando hojas de menor ratio para insertar una nueva cadena, era necesario proteger explícitamente todos los ancestros de la cadena candidata (`fullChain`) para no romper ninguna dependencia previa.
- **Portabilidad y diseño multiplataforma:** se eligió Compose Multiplatform Desktop + Gradle Wrapper para evitar problemas de dependencias locales o emuladores en cualquier equipo sin configuración previa.

### Posibles mejoras futuras
- Incorporar una metaheurística como **Recocido Simulado (*Simulated Annealing*)** o **Algoritmo Genético** para escenarios de cientos de servidores.
- Soporte para **ejecución en paralelo** con múltiples técnicos simultáneos (planificación multiprocesador con precedencias).
- Importación directa de informes de escáneres de vulnerabilidades reales (como OpenVAS / Trivy / Nmap) traduciendo puntuaciones CVSS a reducción de riesgo.
