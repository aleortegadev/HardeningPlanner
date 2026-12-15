package com.hardeningplanner.data

import com.hardeningplanner.domain.AssetCategory
import com.hardeningplanner.domain.HardeningAction
import com.hardeningplanner.domain.HardeningScenario
import com.hardeningplanner.domain.Severity

/**
 * Escenarios predefinidos de ejemplo (también disponibles como JSON editables en /data).
 * Cubren 4 perfiles clave para la demostración y defensa:
 * 1. Pequeño (8 acciones): ideal para el visualizador paso a paso.
 * 2. Trampa Voraz (10 acciones): muestra por qué el Voraz puro falla y la Búsqueda Local mejora.
 * 3. Mediano (18 acciones): comparativa realista de tiempos y podas.
 * 4. Grande (32 acciones): demuestra la explosión exponencial O(2^V) del exacto frente a la heurística.
 */
object PresetScenarios {

    fun all(): List<HardeningScenario> = listOf(
        smallOffice(),
        greedyTrap(),
        mediumEnterprise(),
        largeDatacenter()
    )

    fun smallOffice(): HardeningScenario = HardeningScenario(
        name = "1. Oficina Pequeña (8 acciones)",
        description = "Infraestructura básica de pyme con dependencias claras. Ideal para seguir el Backtracking paso a paso.",
        maxWindowMinutes = 75,
        actions = listOf(
            HardeningAction("A1", "Actualizar OpenSSL base", "Linux Core", AssetCategory.OS, Severity.HIGH, 20, 22),
            HardeningAction("A2", "Parchear Nginx TLS 1.3", "Web Proxy", AssetCategory.WEB_SERVICE, Severity.CRITICAL, 25, 55, listOf("A1")),
            HardeningAction("A3", "Deshabilitar root SSH", "Linux Core", AssetCategory.AUTH, Severity.HIGH, 10, 28),
            HardeningAction("A4", "Configurar Fail2Ban SSH", "Linux Core", AssetCategory.NETWORK, Severity.MEDIUM, 15, 24, listOf("A3")),
            HardeningAction("A5", "Backup y cifrado PostgreSQL", "DB-01", AssetCategory.DATABASE, Severity.HIGH, 25, 35),
            HardeningAction("A6", "Restringir permisos SQL", "DB-01", AssetCategory.DATABASE, Severity.CRITICAL, 15, 42, listOf("A5")),
            HardeningAction("A7", "Cerrar puertos legacy SMB", "Firewall", AssetCategory.NETWORK, Severity.HIGH, 12, 30),
            HardeningAction("A8", "Activar MFA en panel admin", "IAM", AssetCategory.AUTH, Severity.CRITICAL, 18, 46, listOf("A2"))
        )
    )

    fun greedyTrap(): HardeningScenario = HardeningScenario(
        name = "2. Trampa Voraz (10 acciones)",
        description = "Escenario diseñado donde una acción rápida engaña al Voraz puro, mientras la Búsqueda Local y el Exacto encuentran el plan óptimo.",
        maxWindowMinutes = 60,
        actions = listOf(
            // Acción cebo con ratio alto (2.0 pts/min) pero que impide encajar la combinación óptima de 60 min
            HardeningAction("T1", "Ajuste rápido banners HTTP", "Web-01", AssetCategory.WEB_SERVICE, Severity.MEDIUM, 14, 28),
            // Dos bloques de 30 min que suman exactamente 60 min y 108 pts (óptimo global)
            HardeningAction("T2", "Actualizar kernel LTS", "Host-A", AssetCategory.OS, Severity.HIGH, 15, 20),
            HardeningAction("T3", "Aislar contenedores rootless", "Host-A", AssetCategory.CONTAINER, Severity.CRITICAL, 15, 36, listOf("T2")),
            HardeningAction("T4", "Rotar claves maestras KMS", "Vault", AssetCategory.AUTH, Severity.HIGH, 15, 18),
            HardeningAction("T5", "Cifrar réplicas de BD", "DB-Prod", AssetCategory.DATABASE, Severity.CRITICAL, 15, 34, listOf("T4")),
            // Distractores con ratios intermedios
            HardeningAction("T6", "Reglas WAF básicas", "WAF", AssetCategory.NETWORK, Severity.MEDIUM, 20, 34),
            HardeningAction("T7", "Endurecer cabeceras CORS", "API-GW", AssetCategory.WEB_SERVICE, Severity.LOW, 10, 14),
            HardeningAction("T8", "Auditoría logs syslog", "SIEM", AssetCategory.OS, Severity.LOW, 12, 16),
            HardeningAction("T9", "Segmentar VLAN invitados", "Switch-01", AssetCategory.NETWORK, Severity.HIGH, 22, 37),
            HardeningAction("T10", "Bloquear cuentas inactivas", "IAM", AssetCategory.AUTH, Severity.MEDIUM, 16, 25, listOf("T7"))
        )
    )

    fun mediumEnterprise(): HardeningScenario = HardeningScenario(
        name = "3. Empresa Mediana (18 acciones)",
        description = "Entorno corporativo con microservicios, bases de datos y red segmentada. Demuestra el impacto de las podas en Backtracking.",
        maxWindowMinutes = 120,
        actions = listOf(
            HardeningAction("E1", "Actualizar paquetes base Linux", "Cluster-OS", AssetCategory.OS, Severity.HIGH, 18, 22),
            HardeningAction("E2", "Parchear CVE crítico OpenSSL", "Cluster-OS", AssetCategory.OS, Severity.CRITICAL, 15, 38, listOf("E1")),
            HardeningAction("E3", "Renovar certificados mTLS", "API-GW", AssetCategory.WEB_SERVICE, Severity.HIGH, 14, 34, listOf("E2")),
            HardeningAction("E4", "Habilitar WAF modo bloqueo", "Edge-WAF", AssetCategory.NETWORK, Severity.CRITICAL, 16, 42, listOf("E3")),
            HardeningAction("E5", "Desactivar TLS 1.0 y 1.1", "LoadBalancer", AssetCategory.NETWORK, Severity.HIGH, 10, 26, listOf("E2")),
            HardeningAction("E6", "Snapshot y pausa controlada API", "API-Core", AssetCategory.WEB_SERVICE, Severity.MEDIUM, 12, 12),
            HardeningAction("E7", "Parchear motor PostgreSQL", "DB-Cluster", AssetCategory.DATABASE, Severity.CRITICAL, 22, 54, listOf("E6")),
            HardeningAction("E8", "Revocar privilegios PUBLIC SQL", "DB-Cluster", AssetCategory.DATABASE, Severity.HIGH, 10, 31, listOf("E7")),
            HardeningAction("E9", "Activar cifrado TDE en tablas", "DB-Cluster", AssetCategory.DATABASE, Severity.HIGH, 20, 36, listOf("E7")),
            HardeningAction("E10", "Forzar MFA en SSO corporativo", "IdP-SSO", AssetCategory.AUTH, Severity.CRITICAL, 15, 48),
            HardeningAction("E11", "Política contraseñas y bloqueo", "IdP-SSO", AssetCategory.AUTH, Severity.MEDIUM, 10, 20, listOf("E10")),
            HardeningAction("E12", "Rotar tokens CI/CD expirados", "DevOps", AssetCategory.AUTH, Severity.HIGH, 12, 29, listOf("E10")),
            HardeningAction("E13", "Actualizar runtime containerd", "K8s-Nodes", AssetCategory.CONTAINER, Severity.HIGH, 16, 25, listOf("E1")),
            HardeningAction("E14", "Aplicar PodSecurity restricted", "K8s-Nodes", AssetCategory.CONTAINER, Severity.CRITICAL, 14, 44, listOf("E13")),
            HardeningAction("E15", "Políticas NetworkPolicy cero-confianza", "K8s-Net", AssetCategory.NETWORK, Severity.HIGH, 18, 39, listOf("E14")),
            HardeningAction("E16", "Cerrar puertos Redis expuestos", "Cache-01", AssetCategory.DATABASE, Severity.CRITICAL, 8, 35),
            HardeningAction("E17", "Deshabilitar consolas debug", "App-Srv", AssetCategory.WEB_SERVICE, Severity.HIGH, 9, 27),
            HardeningAction("E18", "Activar alertas EDR tiempo real", "SIEM", AssetCategory.OS, Severity.MEDIUM, 14, 24)
        )
    )

    fun largeDatacenter(): HardeningScenario = HardeningScenario(
        name = "4. Datacenter Grande (32 acciones)",
        description = "Infraestructura extensa con 32 acciones y múltiples cadenas de dependencia. Demuestra por qué O(2^V) se vuelve inviable y la heurística resuelve en milisegundos.",
        maxWindowMinutes = 180,
        actions = listOf(
            // Rama 1: Base OS y Web
            HardeningAction("D01", "Parchear kernel nodos DMZ", "DMZ-OS", AssetCategory.OS, Severity.HIGH, 16, 24),
            HardeningAction("D02", "Actualizar OpenSSL DMZ", "DMZ-OS", AssetCategory.OS, Severity.CRITICAL, 12, 34, listOf("D01")),
            HardeningAction("D03", "Endurecer Nginx Reverse Proxy", "DMZ-Web", AssetCategory.WEB_SERVICE, Severity.CRITICAL, 14, 42, listOf("D02")),
            HardeningAction("D04", "Activar rate-limiting anti-DDoS", "DMZ-Web", AssetCategory.NETWORK, Severity.HIGH, 10, 29, listOf("D03")),
            HardeningAction("D05", "Configurar HSTS y CSP estricto", "DMZ-Web", AssetCategory.WEB_SERVICE, Severity.MEDIUM, 8, 19, listOf("D03")),
            // Rama 2: Identidad y Accesos
            HardeningAction("D06", "Auditar directorio Active Directory", "AD-01", AssetCategory.AUTH, Severity.HIGH, 14, 26),
            HardeningAction("D07", "Deshabilitar NTLMv1 y SMBv1", "AD-01", AssetCategory.AUTH, Severity.CRITICAL, 12, 46, listOf("D06")),
            HardeningAction("D08", "Implementar Tiering de admins", "AD-01", AssetCategory.AUTH, Severity.CRITICAL, 18, 52, listOf("D07")),
            HardeningAction("D09", "Forzar MFA en VPN corporativa", "VPN-GW", AssetCategory.AUTH, Severity.CRITICAL, 12, 44, listOf("D06")),
            HardeningAction("D10", "Rotar certificados Kerberos krbtgt", "AD-01", AssetCategory.AUTH, Severity.HIGH, 15, 38, listOf("D08")),
            // Rama 3: Datos y Almacenamiento
            HardeningAction("D11", "Congelar tráfico de escritura API", "API-Core", AssetCategory.WEB_SERVICE, Severity.MEDIUM, 10, 12),
            HardeningAction("D12", "Parchear cluster PostgreSQL", "DB-Main", AssetCategory.DATABASE, Severity.CRITICAL, 20, 56, listOf("D11")),
            HardeningAction("D13", "Cifrar backups offsite", "Backup-Srv", AssetCategory.DATABASE, Severity.HIGH, 14, 33, listOf("D12")),
            HardeningAction("D14", "Segregar usuarios de solo lectura", "DB-Main", AssetCategory.DATABASE, Severity.HIGH, 9, 28, listOf("D12")),
            HardeningAction("D15", "Parchear Elasticsearch interno", "Log-DB", AssetCategory.DATABASE, Severity.CRITICAL, 15, 41),
            HardeningAction("D16", "Activar TLS interno en Elastic", "Log-DB", AssetCategory.NETWORK, Severity.HIGH, 11, 27, listOf("D15")),
            // Rama 4: Contenedores y Kubernetes
            HardeningAction("D17", "Actualizar nodos worker Linux", "K8s-OS", AssetCategory.OS, Severity.HIGH, 16, 23),
            HardeningAction("D18", "Parchear API Server Kubernetes", "K8s-CP", AssetCategory.CONTAINER, Severity.CRITICAL, 15, 49, listOf("D17")),
            HardeningAction("D19", "Restringir RBAC cluster-admin", "K8s-CP", AssetCategory.AUTH, Severity.CRITICAL, 10, 40, listOf("D18")),
            HardeningAction("D20", "Firmar imágenes en registro privado", "Registry", AssetCategory.CONTAINER, Severity.HIGH, 13, 31, listOf("D18")),
            HardeningAction("D21", "Desplegar NetworkPolicies namespace", "K8s-Net", AssetCategory.NETWORK, Severity.HIGH, 14, 35, listOf("D19")),
            HardeningAction("D22", "Activar seccomp por defecto", "K8s-OS", AssetCategory.CONTAINER, Severity.MEDIUM, 11, 24, listOf("D17")),
            // Rama 5: Red Perimetral e Interna
            HardeningAction("D23", "Actualizar firmware Firewall core", "FW-Core", AssetCategory.NETWORK, Severity.CRITICAL, 18, 50),
            HardeningAction("D24", "Bloquear tráfico saliente no autorizado", "FW-Core", AssetCategory.NETWORK, Severity.HIGH, 12, 36, listOf("D23")),
            HardeningAction("D25", "Segmentar VLAN de administración", "Net-Core", AssetCategory.NETWORK, Severity.HIGH, 16, 37, listOf("D23")),
            HardeningAction("D26", "Desactivar puertos SNMP v1/v2", "Net-Core", AssetCategory.NETWORK, Severity.MEDIUM, 8, 22),
            // Acciones independientes / transversales
            HardeningAction("D27", "Cerrar acceso público a Redis", "Cache-02", AssetCategory.DATABASE, Severity.CRITICAL, 7, 36),
            HardeningAction("D28", "Deshabilitar endpoints actuator", "Micro-API", AssetCategory.WEB_SERVICE, Severity.HIGH, 8, 27),
            HardeningAction("D29", "Activar bloqueo USB en servidores", "DC-Hosts", AssetCategory.OS, Severity.LOW, 9, 14),
            HardeningAction("D30", "Aumentar retención logs auditoría", "SIEM", AssetCategory.OS, Severity.MEDIUM, 10, 21),
            HardeningAction("D31", "Parchear servidor de correo SMTP", "Mail-GW", AssetCategory.WEB_SERVICE, Severity.HIGH, 13, 32),
            HardeningAction("D32", "Configurar DMARC/DKIM estricto", "Mail-GW", AssetCategory.NETWORK, Severity.MEDIUM, 9, 23, listOf("D31"))
        )
    )
}
