package com.hardeningplanner.data

import com.hardeningplanner.domain.HardeningScenario
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Repositorio para serializar y deserializar escenarios de hardening en formato JSON.
 * Permite importar y exportar escenarios editables desde disco (carpeta /data).
 */
object ScenarioRepository {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun toJson(scenario: HardeningScenario): String = json.encodeToString(scenario)

    fun fromJson(content: String): HardeningScenario = json.decodeFromString(content)

    fun saveToFile(scenario: HardeningScenario, file: File) {
        file.parentFile?.mkdirs()
        file.writeText(toJson(scenario), Charsets.UTF_8)
    }

    fun loadFromFile(file: File): HardeningScenario {
        require(file.exists() && file.isFile) { "El archivo '${file.path}' no existe." }
        return fromJson(file.readText(Charsets.UTF_8))
    }

    /**
     * Carga todos los archivos .json de un directorio (si existe), ordenados por nombre.
     */
    fun loadAllFromDirectory(dir: File): List<HardeningScenario> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        return dir.listFiles { f -> f.isFile && f.extension.equals("json", ignoreCase = true) }
            ?.sortedBy { it.name }
            ?.mapNotNull { file ->
                runCatching { loadFromFile(file) }.getOrNull()
            }
            .orEmpty()
    }
}
