// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.ai

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/** One internal JSON-schema (lowercase types) converted per provider. */
object AiSchema {
    fun parameters(spec: AiToolSpec): JsonObject = JsonParser.parseString(spec.paramsSchema).asJsonObject

    fun toOpenAiTool(spec: AiToolSpec): JsonObject = JsonObject().apply {
        addProperty("type", "function")
        add("function", JsonObject().apply {
            addProperty("name", spec.name)
            addProperty("description", spec.description)
            add("parameters", parameters(spec))
        })
    }

    /** Gemini rejects an object schema with no properties, so [parameters] is omitted for no-arg tools. */
    fun toGeminiDeclaration(spec: AiToolSpec, upperCaseTypes: Boolean = false): JsonObject = JsonObject().apply {
        addProperty("name", spec.name)
        addProperty("description", spec.description)
        val params = parameters(spec)
        val props = params.getAsJsonObject("properties")
        if (props != null && props.size() > 0) add("parameters", convertForGemini(params, upperCaseTypes) as JsonObject)
    }

    private val GEMINI_DROP = setOf("additionalProperties", "\$schema", "default")

    fun convertForGemini(el: JsonElement, upper: Boolean): JsonElement = when {
        el.isJsonObject -> JsonObject().also { out ->
            for ((k, v) in el.asJsonObject.entrySet()) {
                if (k in GEMINI_DROP) continue
                if (k == "type" && v.isJsonPrimitive && v.asJsonPrimitive.isString) {
                    out.addProperty(k, if (upper) v.asString.uppercase() else v.asString.lowercase())
                } else {
                    out.add(k, convertForGemini(v, upper))
                }
            }
        }
        el.isJsonArray -> JsonArray().also { arr -> el.asJsonArray.forEach { arr.add(convertForGemini(it, upper)) } }
        else -> el
    }
}
