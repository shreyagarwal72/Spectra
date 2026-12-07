// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSchemaTest {
    private val schema = """
        {"type":"object","additionalProperties":false,
         "properties":{"package":{"type":"string","description":"Package."},
                       "on":{"type":"boolean"},
                       "mode":{"type":"string","enum":["a","b"]},
                       "items":{"type":"array","items":{"type":"integer"}}},
         "required":["package"]}
    """.trimIndent()
    private val spec = AiToolSpec("freeze_app", "Disable an app.", schema, AiTier.T1_REVERSIBLE)
    private val noArgs = AiToolSpec("device_info", "Info.", """{"type":"object","properties":{}}""", AiTier.T0_READ)

    @Test fun openAiToolWrapsFunction() {
        val t = AiSchema.toOpenAiTool(spec)
        assertEquals("function", t.get("type").asString)
        val f = t.getAsJsonObject("function")
        assertEquals("freeze_app", f.get("name").asString)
        assertEquals("Disable an app.", f.get("description").asString)
        val p = f.getAsJsonObject("parameters")
        assertEquals("object", p.get("type").asString)
        assertEquals("package", p.getAsJsonArray("required")[0].asString)
    }

    @Test fun geminiDeclarationDropsUnsupportedKeysAndKeepsStructure() {
        val d = AiSchema.toGeminiDeclaration(spec)
        val p = d.getAsJsonObject("parameters")
        assertFalse(p.has("additionalProperties"))
        assertEquals("object", p.get("type").asString)
        val props = p.getAsJsonObject("properties")
        assertEquals("string", props.getAsJsonObject("package").get("type").asString)
        assertEquals("a", props.getAsJsonObject("mode").getAsJsonArray("enum")[0].asString)
        assertEquals("integer", props.getAsJsonObject("items").getAsJsonObject("items").get("type").asString)
        assertEquals("package", p.getAsJsonArray("required")[0].asString)
    }

    @Test fun geminiTypeCasingIsOneSwitch() {
        val upper = AiSchema.toGeminiDeclaration(spec, upperCaseTypes = true).getAsJsonObject("parameters")
        assertEquals("OBJECT", upper.get("type").asString)
        assertEquals("STRING", upper.getAsJsonObject("properties").getAsJsonObject("package").get("type").asString)
        assertEquals("INTEGER", upper.getAsJsonObject("properties").getAsJsonObject("items").getAsJsonObject("items").get("type").asString)
        // enum values and descriptions are data, not types: they must not be touched.
        assertEquals("a", upper.getAsJsonObject("properties").getAsJsonObject("mode").getAsJsonArray("enum")[0].asString)
        assertEquals("Package.", upper.getAsJsonObject("properties").getAsJsonObject("package").get("description").asString)
    }

    @Test fun geminiOmitsParametersForNoArgTools() {
        assertNull(AiSchema.toGeminiDeclaration(noArgs).get("parameters"))
        assertTrue(AiSchema.toOpenAiTool(noArgs).getAsJsonObject("function").has("parameters"))
    }

    @Test fun internalSchemaStaysValidJson() {
        assertTrue(JsonParser.parseString(spec.paramsSchema).isJsonObject)
    }
}
