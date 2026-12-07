package es.chalkin.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

/** Reads FastAPI's ``detail`` field so the UI can show a useful message. */
fun Throwable.apiMessage(default: String): String {
    val http = this as? HttpException ?: return message ?: default
    val raw = runCatching { http.response()?.errorBody()?.string() }.getOrNull()
    if (!raw.isNullOrBlank()) {
        val detail = runCatching {
            Json.parseToJsonElement(raw).jsonObject["detail"]?.jsonPrimitive?.content
        }.getOrNull()
        if (!detail.isNullOrBlank()) return detail
    }
    return when (http.code()) {
        400 -> "Revisa los datos e inténtalo de nuevo."
        401 -> "Tu sesión ha caducado. Vuelve a entrar."
        403 -> "No tienes permiso para esta acción."
        413 -> "El archivo es demasiado grande."
        else -> "Error del servidor (${http.code()})"
    }
}
