package rocks.ndot.widgets.instruments.folio.sync

import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

internal object DriveRestClient {
    private const val API = "https://www.googleapis.com/drive/v3/files"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
    private const val FOLDER_MIME = "application/vnd.google-apps.folder"

    fun findOrCreateFolder(token: String, name: String, parentId: String? = null): String {
        val escaped = name.replace("'", "\\'")
        val parentClause = parentId?.let { " and '$it' in parents" }.orEmpty()
        val query = "name='$escaped' and mimeType='$FOLDER_MIME' and trashed=false$parentClause"
        val found = listFiles(token, query).firstOrNull()?.optString("id")
        if (!found.isNullOrBlank()) return found
        val body = JSONObject().put("name", name).put("mimeType", FOLDER_MIME).apply { if (parentId != null) put("parents", org.json.JSONArray().put(parentId)) }
        return JSONObject(String(request("POST", API, token, body.toString().toByteArray(), "application/json; charset=utf-8"), Charsets.UTF_8)).getString("id")
    }

    fun downloadPayload(token: String, folderId: String): SyncLibraryPayload? {
        val fileId = findFile(token, folderId, "library_sync.json") ?: return null
        val bytes = request("GET", "$API/${enc(fileId)}?alt=media", token)
        return runCatching { SyncLibraryPayload.fromJson(String(bytes, Charsets.UTF_8)) }.getOrNull()
    }

    fun uploadPayload(token: String, folderId: String, payload: SyncLibraryPayload) {
        val existing = findFile(token, folderId, "library_sync.json")
        upload(token, existing?.let { "$UPLOAD/${enc(it)}?uploadType=multipart" } ?: "$UPLOAD?uploadType=multipart",
            if (existing == null) "POST" else "PATCH", "application/json", JSONObject().put("name", "library_sync.json").apply {
                if (existing == null) put("parents", org.json.JSONArray().put(folderId))
            }.toString().toByteArray(), payload.toJson().toString().toByteArray())
    }

    fun ensureCover(token: String, folderId: String, fileName: String, bytes: ByteArray) {
        val coversId = findOrCreateFolder(token, "covers", folderId)
        val existing = findFile(token, coversId, fileName)
        if (existing == null) {
            upload(token, "$UPLOAD?uploadType=multipart", "POST", "image/jpeg",
                JSONObject().put("name", fileName).put("parents", org.json.JSONArray().put(coversId)).toString().toByteArray(), bytes)
        } else {
            upload(token, "$UPLOAD/${enc(existing)}?uploadType=multipart", "PATCH", "image/jpeg",
                JSONObject().put("name", fileName).toString().toByteArray(), bytes)
        }
    }

    fun downloadCover(token: String, folderId: String, fileName: String): ByteArray? {
        val coversId = findOrCreateFolder(token, "covers", folderId)
        val id = findFile(token, coversId, fileName) ?: return null
        return request("GET", "$API/${enc(id)}?alt=media", token)
    }

    private fun findFile(token: String, parentId: String, name: String): String? {
        val escaped = name.replace("'", "\\'")
        return listFiles(token, "name='$escaped' and '$parentId' in parents and trashed=false").firstOrNull()?.optString("id")
    }

    private fun listFiles(token: String, query: String): List<JSONObject> {
        val url = "$API?q=${enc(query)}&fields=files(id,name,mimeType,parents)&pageSize=100"
        val root = JSONObject(String(request("GET", url, token), Charsets.UTF_8))
        val rows = root.optJSONArray("files") ?: return emptyList()
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }
    }

    private fun upload(token: String, url: String, method: String, mediaType: String, metadata: ByteArray, data: ByteArray) {
        val boundary = "pt_${System.nanoTime()}"
        val out = ByteArrayOutputStream()
        out.write("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n".toByteArray())
        out.write(metadata)
        out.write("\r\n--$boundary\r\nContent-Type: $mediaType\r\n\r\n".toByteArray())
        out.write(data)
        out.write("\r\n--$boundary--".toByteArray())
        request(method, url, token, out.toByteArray(), "multipart/related; boundary=$boundary")
    }

    private fun request(method: String, address: String, token: String, body: ByteArray? = null, contentType: String? = null): ByteArray {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 20_000
            readTimeout = 40_000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", contentType ?: "application/octet-stream")
            }
        }
        try {
            body?.let { connection.outputStream.use { stream -> stream.write(it) } }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
            if (code !in 200..299) error("Google Drive returned HTTP $code: ${String(bytes, Charsets.UTF_8).take(240)}")
            return bytes
        } finally { connection.disconnect() }
    }

    private fun enc(value: String) = URLEncoder.encode(value, Charsets.UTF_8.name())
}
