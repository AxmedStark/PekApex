package az.pekstudios.pekapex.core.data.file

import com.google.gson.JsonElement
import com.google.gson.JsonObject

internal fun broken(message: String): Nothing = throw BrokenCalendarFileException(message)

internal inline fun ensure(isRight: Boolean, message: () -> String) {
    if (!isRight) broken(message())
}

internal fun JsonElement.toObject(): JsonObject =
    this as? JsonObject ?: broken("There is no object where one should be")

internal fun JsonObject.int(name: String): Int {
    val number = get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isNumber }
    return number?.asString?.toIntOrNull() ?: broken("$name is missing or not a whole number")
}

internal fun JsonObject.text(name: String): String {
    val value = get(name)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
    val text = value?.asString ?: broken("$name is missing or not a text")
    ensure(text.isNotBlank() && text.length <= MAX_TEXT) { "$name is empty or too long" }
    return text
}

internal fun JsonObject.optionalText(name: String): String? = if (has(name)) text(name) else null

internal fun JsonObject.objects(name: String, max: Int): List<JsonObject> {
    val array = get(name)?.takeIf { it.isJsonArray }?.asJsonArray ?: broken("$name is missing or not a list")
    ensure(array.size() in 1..max) { "$name has ${array.size()} entries" }
    return array.map { it.toObject() }
}

private const val MAX_TEXT = 200
