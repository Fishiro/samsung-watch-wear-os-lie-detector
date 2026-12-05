package dev.wearpolygraph.core

import dev.wearpolygraph.core.model.EventType
import dev.wearpolygraph.core.model.QualityFlag
import dev.wearpolygraph.core.model.QuestionCategory
import dev.wearpolygraph.core.model.SensorType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Bảo đảm code Kotlin và các file JSON Schema trong `schemas/` (hợp đồng chung với Python) không lệch nhau.
 */
class SchemaContractTest {
    private val schemasDir = File(System.getProperty("schemas.dir") ?: "../../schemas")

    private fun load(name: String): JsonObject = Json.parseToJsonElement(File(schemasDir, name).readText()).jsonObject

    private fun JsonObject.strings(vararg path: String): List<String> {
        var node: JsonObject = this
        path.dropLast(1).forEach { node = node.getValue(it).jsonObject }
        return node.getValue(path.last()).jsonArray.mapNotNull { runCatching { it.jsonPrimitive.content }.getOrNull() }
    }

    @Test
    fun `ten file va cot CSV khop sample schema`() {
        val schema = load("sample.schema.json")
        val cols = schema.getValue("x-columns").jsonObject
        val files = schema.getValue("x-files").jsonObject
        assertEquals(SensorType.COMMON_COLUMNS, schema.strings("x-columns", "common"))
        for (t in SensorType.entries) {
            assertEquals("Cột của $t", t.valueColumns.map { it.name }, cols.getValue(t.name).jsonArray.map { it.jsonPrimitive.content })
            assertEquals("File của $t", t.fileName, files.getValue(t.name).jsonPrimitive.content)
        }
    }

    @Test
    fun `enum khop schema`() {
        val sample = load("sample.schema.json")
        assertEquals(QualityFlag.entries.map { it.name }, sample.strings("properties", "quality_flag", "enum"))
        assertEquals(SensorType.entries.map { it.name }, sample.strings("properties", "sensor_type", "enum"))
        val event = load("event.schema.json")
        assertEquals(EventType.entries.map { it.name }, event.strings("properties", "event_type", "enum"))
        // enum question_category có thêm null ở cuối
        assertEquals(QuestionCategory.entries.map { it.name }, event.strings("properties", "question_category", "enum").filter { it != "null" })
    }
}
