# HardeningPlanner

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)
![JVM](https://img.shields.io/badge/JVM-21_LTS-ED8B00?logo=openjdk&logoColor=white)
![Compose Desktop](https://img.shields.io/badge/Compose_Multiplatform-Desktop_1.8.2-4285F4?logo=jetpackcompose&logoColor=white)
![JUnit 5](https://img.shields.io/badge/Tests-JUnit_5_(11_passing)-25A162?logo=junit5&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

Aplicación de escritorio en **Kotlin + Compose Multiplatform Desktop** para la planificación inteligente de *hardening* y remediación de vulnerabilidades bajo una **ventana de mantenimiento limitada** y con **dependencias técnicas** entre activos.

Implementa, visualiza paso a paso y compara de forma reproducible dos estrategias algorítmicas sobre exactamente los mismos escenarios: un **algoritmo exacto (Backtracking con doble poda / *Branch & Bound*)** frente a una **estrategia heurística (Voraz con *lookahead* + Búsqueda Local)**.

> Proyecto desarrollado en el módulo **Programación Avanzada (2.º DAM)** como comparativa práctica entre optimización combinatoria exacta y programación heurística aplicadas a ciberseguridad defensiva.

---

## Capturas de la aplicación

### 1. Escenario, editor de inventario y Grafo de Dependencias (DAG)
![Escenario y Grafo DAG](docs/assets/captura_1_escenario.png)

### 2. Comparativa Exacto vs. Heurística y Benchmark
![Comparativa Exacto vs Heurística](docs/assets/captura_2_comparativa.png)

### 3. Visualizador Paso a Paso de decisiones y podas
![Visualizador Paso a Paso](docs/assets/captura_3_paso_a_paso.png)

---

## 1. Problema que resuelve

En ciberseguridad defensiva, tras una auditoría o escaneo de vulnerabilidades nunca es posible aplicar todas las medidas de endurecimiento a la vez por dos limitaciones operativas:

1. **Ventana de mantenimiento limitada (`maxWindowMinutes`):** tiempo máximo disponible en minutos para ejecutar cambios o paradas controladas.
2. **Dependencias técnicas (`dependencies`):** ciertas acciones exigen completar otras previamente (por ejemplo, actualizar OpenSSL antes de parchear Nginx, o hacer backup de la base de datos antes de endurecer permisos SQL).

El objetivo es obtener un **plan ordenado topológicamente** con el subconjunto de acciones que **elimine la mayor cantidad de riesgo posible** (`riskReduction`) sin superar la ventana de tiempo ni romper dependencias (una variante NP-difícil del *Precedence-Constrained Knapsack Problem*).

```mermaid
flowchart LR
    subgraph DAG["Ejemplo de Grafo de Dependencias (DAG)"]
        A1["A1: OpenSSL<br/>20m · 22r"] --> A2["A2: Nginx TLS<br/>25m · 55r"]
        A2 --> A8["A8: MFA Admin<br/>18m · 46r"]
        A3["A3: Root SSH<br/>10m · 28r"] --> A4["A4: Fail2Ban<br/>15m · 24r"]
        A5["A5: Backup DB<br/>25m · 35r"] --> A6["A6: Permisos SQL<br/>15m · 42r"]
    end

    DAG --> Kahn["Validación DAG<br/>Algoritmo de Kahn O(V + E)"]
    Kahn --> Exact["Motor Exacto<br/>Backtracking + Branch & Bound"]
    Kahn --> Heur["Motor Heurístico<br/>Voraz + Búsqueda Local"]
    Exact --> Compare["Comparativa, Métricas<br/>y Visualizador Paso a Paso"]
    Heur --> Compare
```

---

## 2. Estructuras de datos y algoritmos implementados

### Estructuras de datos
- **Grafo Dirigido Acíclico (DAG) con listas de adyacencia** (`Map<String, List<String>>` para `prerequisites` y `dependents`): espacio $O(V + E)$ frente a $O(V^2)$ de una matriz, con acceso $O(1)$ en ambos sentidos.
- **Cola FIFO (`ArrayDeque<String>`):** usada en el algoritmo de Kahn y recorridos BFS, con extracción del primer elemento en $O(1)$ frente a $O(N)$ de un `ArrayList`.
- **Mapa Hash ordenado (`LinkedHashMap`):** `actionsById` para consultas $O(1)$ por identificador manteniendo el orden de inserción.
- **Arrays primitivos (`BooleanArray`, `IntArray`) y conjuntos (`MutableSet`):** estado de selección en $O(1)$ sin sobrecarga de memoria durante el *backtracking*.

### Algoritmo Exacto ([`ExactBacktrackingSolver.kt`](src/main/kotlin/com/hardeningplanner/solver/ExactBacktrackingSolver.kt))
1. **Validación previa con Algoritmo de Kahn — $O(V + E)$ ([`DependencyGraph.kt`](src/main/kotlin/com/hardeningplanner/graph/DependencyGraph.kt)):** detecta dependencias circulares (ciclos) y calcula un orden topológico válido.
2. **Backtracking con doble poda (*Branch & Bound*):** recorre las acciones en orden topológico explorando *incluir* (primero, para subir rápido el récord `bestRisk`) y *no incluir*, aplicando:
   - **Poda por restricciones:** descarta ramas si faltan dependencias previas o se supera la ventana de tiempo.
   - **Poda por cota superior (`upperBound`):** corta toda la rama si `currentRisk + upperBound <= bestRisk`.
   - **Garantía:** óptimo matemático global (peor caso $O(2^V)$).

### Estrategia Heurística ([`HeuristicSolver.kt`](src/main/kotlin/com/hardeningplanner/solver/HeuristicSolver.kt))
1. **Fase 1 — Construcción Voraz (*Greedy* con *lookahead*):** selecciona iterativamente la acción disponible con mayor puntuación compuesta (`riesgo / tiempo` + `0.55` del potencial combinado con los descendientes que desbloquea).
2. **Fase 2 — Búsqueda Local (*Hill Climbing* sobre el DAG):** refina el plan voraz explorando intercambios válidos (retirar una rama y rellenar el hueco, o insertar una cadena completa retirando hojas menos rentables protegiendo siempre los ancestros) hasta alcanzar un óptimo local.

---

## 3. Resultados de Benchmark (Exacto vs. Heurística)

Resultados reproducibles ejecutando `./gradlew test` o desde el botón **Benchmark 4 Escenarios** de la interfaz:

| Escenario | Parches ($V$) | Ventana | Exacto | Nodos (Podas) | T. Exacto | Voraz puro | Voraz + Local | T. Heurística | Calidad vs. Óptimo |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| 1. Oficina Pequeña (`small_office.json`) | 8 | 75 min | **153 pts** | 58 (30) | 0,34 ms | 135 pts | **153 pts** (+2 cambios) | 0,28 ms | **100,0 %** |
| 2. Trampa Voraz (`greedy_trap.json`) | 10 | 60 min | **108 pts** | 150 (81) | 0,05 ms | 98 pts | **108 pts** (+1 cambio) | 0,19 ms | **100,0 %** |
| 3. Empresa Mediana (`medium_enterprise.json`) | 18 | 120 min | **301 pts** | 2.116 (1.283) | 0,53 ms | 299 pts | **301 pts** (+1 cambio) | 0,52 ms | **100,0 %** |
| 4. Datacenter Grande (`large_datacenter.json`) | 32 | 180 min | **530 pts** | 1.026.942 (662.751) | 102,92 ms | 512 pts | **530 pts** (+2 cambios) | **1,14 ms** | **100,0 %** |

---

## 4. Requisitos y ejecución (macOS, Windows y Linux)

- **Requisito único:** **JDK 21** instalado (no requiere Android SDK, emulador, servidor ni base de datos externa).
- Incluye **Gradle Wrapper** (`./gradlew` y `gradlew.bat`), por lo que no hace falta tener Gradle instalado en el sistema.

### Clonar el repositorio
```bash
git clone https://github.com/aleortegadev/HardeningPlanner.git
cd HardeningPlanner
```

### Ejecutar la aplicación de escritorio

**macOS / Linux:**
```bash
./gradlew run
```

**Windows (PowerShell / CMD):**
```bat
gradlew.bat run
```

### Ejecutar los tests unitarios (JUnit 5)

**macOS / Linux:**
```bash
./gradlew test
```

**Windows:**
```bat
gradlew.bat test
```

### (Opcional) Empaquetar aplicación nativa instalable
```bash
./gradlew createDistributable   # Genera HardeningPlanner.app / ejecutable nativo en build/compose/binaries/main/app
```

> **Nota:** Si tu sistema tiene varias versiones de Java instaladas, Gradle selecciona automáticamente un toolchain JDK 21 (o puedes definir `JAVA_HOME` apuntando a JDK 21).

---

## 5. Documentación incluida

- **Memoria técnica completa (PDF):** [`docs/Memoria_HardeningPlanner.pdf`](docs/Memoria_HardeningPlanner.pdf) (fuente Markdown en [`docs/MEMORIA_BASE.md`](docs/MEMORIA_BASE.md))
- **Presentación del proyecto (PDF 16:9, 9 diapositivas):** [`docs/Presentacion_HardeningPlanner.pdf`](docs/Presentacion_HardeningPlanner.pdf)
- **Escenarios de ejemplo editables (JSON):** [`data/`](data/)

---

## 6. Estructura del proyecto

```text
HardeningPlanner/
├── build.gradle.kts / settings.gradle.kts / gradlew / gradlew.bat
├── data/                                    # 4 escenarios JSON editables
│   ├── small_office.json
│   ├── greedy_trap.json
│   ├── medium_enterprise.json
│   └── large_datacenter.json
├── docs/                                    # Memoria, presentación y capturas
│   ├── Memoria_HardeningPlanner.pdf
│   ├── Presentacion_HardeningPlanner.pdf
│   ├── MEMORIA_BASE.md
│   └── assets/
├── src/main/
│   ├── resources/                           # icon.png e icon.icns
│   └── kotlin/com/hardeningplanner/
│       ├── Main.kt                          # Entrada Compose Desktop
│       ├── domain/Models.kt                 # Modelos, pasos y métricas
│       ├── graph/DependencyGraph.kt         # DAG, listas de adyacencia y Kahn
│       ├── solver/
│       │   ├── HardeningSolver.kt           # Interfaz común
│       │   ├── ExactBacktrackingSolver.kt   # Algoritmo exacto: Backtracking con doble poda
│       │   ├── HeuristicSolver.kt           # Heurística: Voraz + Búsqueda Local
│       │   └── ComparisonEngine.kt          # Motor comparativo y benchmark
│       ├── data/
│       │   ├── PresetScenarios.kt           # Presets embebidos
│       │   └── ScenarioRepository.kt        # Serialización JSON
│       └── ui/                              # Interfaz Compose Material 3
├── src/test/kotlin/com/hardeningplanner/    # 11 tests unitarios JUnit 5
├── LICENSE
└── README.md
```

---

## 7. Roadmap / Próximas mejoras

- **Integración continua (CI):** añadir workflow de GitHub Actions para ejecutar `./gradlew test` y validar la compilación en cada *push* y *pull request*.
- **Metaheurísticas para inventarios masivos:** explorar *Simulated Annealing* o Algoritmos Genéticos para escenarios de cientos de servidores.
- **Planificación en paralelo:** soporte para múltiples técnicos ejecutando parches independientes de forma simultánea.
- **Importación real de vulnerabilidades:** importar informes de escáneres (OpenVAS, Trivy o Nmap) traduciendo puntuaciones CVSS a reducción de riesgo.

---

## Metodología y desarrollo asistido por IA

Durante el desarrollo se ha utilizado asistencia de IA (**Antigravity**) como herramienta de apoyo para contrastar decisiones de arquitectura, profundizar en complejidad algorítmica, agilizar el prototipado de la interfaz en Compose Desktop y depurar casos límite. Todas las decisiones de diseño, la revisión del código y la verificación de invariantes se han validado mediante la suite de pruebas unitarias en JUnit 5.

---

## Autor y licencia

Desarrollado por **Alejandro Melero** ([@aleortegadev](https://github.com/aleortegadev)).  
Distribuido bajo licencia [MIT](LICENSE).
