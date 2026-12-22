package com.phutung.app.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupManager(private val context: Context, private val db: AppDatabase) {

    suspend fun exportZipToCache(): File = withContext(Dispatchers.IO) {
        val dao = db.partDao()
        val backupDir = File(context.cacheDir, "backups").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(backupDir, "phutung_backup_$stamp.zip")

        val rootJson = JSONObject().apply {
            put("brands", JSONArray().apply {
                dao.getAllBrands().forEach { b ->
                    put(JSONObject()
                        .put("id", b.id)
                        .put("name", b.name)
                        .put("avatarPath", b.avatarPath))
                }
            })
            put("models", JSONArray().apply {
                dao.getAllModels().forEach { m ->
                    put(JSONObject()
                        .put("id", m.id).put("brandId", m.brandId)
                        .put("name", m.name).put("yearRange", m.yearRange)
                        .put("engineCode", m.engineCode)
                        .put("avatarPath", m.avatarPath))
                }
            })
            put("parts", JSONArray().apply {
                dao.getAllParts().forEach { p ->
                    put(JSONObject()
                        .put("id", p.id).put("modelId", p.modelId)
                        .put("category", p.category).put("partCode", p.partCode)
                        .put("name", p.name).put("specsJson", p.specsJson)
                        .put("equivalents", p.equivalents).put("notes", p.notes)
                        .put("thumbnailPath", p.thumbnailPath))
                }
            })
            put("images", JSONArray().apply {
                dao.getAllImages().forEach { img ->
                    put(JSONObject()
                        .put("id", img.id).put("partId", img.partId)
                        .put("relativePath", img.relativePath).put("caption", img.caption))
                }
            })
        }

        ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
            zos.putNextEntry(ZipEntry("data.json"))
            zos.write(rootJson.toString(2).toByteArray(Charsets.UTF_8))
            zos.closeEntry()

            dao.getAllImages().forEach { img ->
                val f = File(context.filesDir, img.relativePath)
                if (f.exists()) {
                    zos.putNextEntry(ZipEntry(img.relativePath))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }

            val avatarsDir = File(context.filesDir, "avatars")
            if (avatarsDir.exists()) {
                avatarsDir.walkTopDown().filter { it.isFile }.forEach { f ->
                    val entryName = "avatars/${f.name}"
                    zos.putNextEntry(ZipEntry(entryName))
                    f.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        outFile
    }

    suspend fun importZipFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val dao = db.partDao()
            var jsonText: String? = null
            val tempRestoreDir = File(context.cacheDir, "restore_files").apply {
                deleteRecursively()
                mkdirs()
            }

            context.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            if (entry.name == "data.json") {
                                jsonText = zis.bufferedReader().readText()
                            } else if (
                                entry.name.startsWith("images/") ||
                                entry.name.startsWith("avatars/")
                            ) {
                                val rootPath = tempRestoreDir.canonicalPath + File.separator
                                val outImg = File(
                                    tempRestoreDir,
                                    entry.name
                                ).canonicalFile
                                require(outImg.path.startsWith(rootPath)) {
                                    "Đường dẫn tệp ảnh không hợp lệ trong file sao lưu"
                                }
                                outImg.parentFile?.mkdirs()
                                FileOutputStream(outImg).use { zis.copyTo(it) }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            } ?: error("Không mở được file sao lưu")

            val json = JSONObject(jsonText ?: error("Thiếu data.json trong file zip"))
            val brandMap = mutableMapOf<Long, Long>()
            val modelMap = mutableMapOf<Long, Long>()
            val partMap = mutableMapOf<Long, Long>()

            fun archivedPath(value: String, directoryName: String): String {
                if (value.isBlank()) return ""
                val prefix = "$directoryName/"
                require(value.startsWith(prefix)) { "Đường dẫn ảnh không hợp lệ trong file sao lưu" }
                val fileName = value.removePrefix(prefix)
                require(fileName.isNotBlank() && '/' !in fileName && '\\' !in fileName) {
                    "Đường dẫn ảnh không hợp lệ trong file sao lưu"
                }
                require(File(tempRestoreDir, value).isFile) {
                    "Thiếu tệp ảnh trong file sao lưu"
                }
                return value
            }

            listOf("images", "avatars").forEach { directoryName ->
                val sourceDir = File(tempRestoreDir, directoryName)
                if (sourceDir.exists()) {
                    sourceDir.walkTopDown().filter { it.isFile }.forEach { source ->
                        val fileName = source.name
                        val destinationDir = File(context.filesDir, directoryName).apply { mkdirs() }
                        source.copyTo(File(destinationDir, fileName), overwrite = true)
                    }
                }
            }

            val brands = json.optJSONArray("brands") ?: JSONArray()
            for (i in 0 until brands.length()) {
                val o = brands.getJSONObject(i)
                val newId = dao.insertBrand(
                    BrandEntity(
                        name = o.getString("name"),
                        avatarPath = archivedPath(o.optString("avatarPath"), "avatars")
                    )
                )
                brandMap[o.getLong("id")] = newId
            }

            val models = json.optJSONArray("models") ?: JSONArray()
            for (i in 0 until models.length()) {
                val o = models.getJSONObject(i)
                val bId = brandMap[o.getLong("brandId")] ?: continue
                val newId = dao.insertModel(
                    VehicleModelEntity(
                        brandId = bId,
                        name = o.getString("name"),
                        yearRange = o.optString("yearRange"),
                        engineCode = o.optString("engineCode"),
                        avatarPath = archivedPath(o.optString("avatarPath"), "avatars")
                    )
                )
                modelMap[o.getLong("id")] = newId
            }

            val parts = json.optJSONArray("parts") ?: JSONArray()
            for (i in 0 until parts.length()) {
                val o = parts.getJSONObject(i)
                val mId = modelMap[o.getLong("modelId")] ?: continue
                val newId = dao.upsertPart(
                    PartEntity(
                        modelId = mId,
                        category = o.optString("category"),
                        partCode = o.optString("partCode"),
                        name = o.optString("name"),
                        specsJson = o.optString("specsJson", "{}"),
                        equivalents = o.optString("equivalents"),
                        notes = o.optString("notes"),
                        thumbnailPath = archivedPath(o.optString("thumbnailPath"), "images")
                    )
                )
                partMap[o.getLong("id")] = newId
            }

            val images = json.optJSONArray("images") ?: JSONArray()
            val destImagesDir = File(context.filesDir, "images").apply { mkdirs() }
            for (i in 0 until images.length()) {
                val o = images.getJSONObject(i)
                val pId = partMap[o.getLong("partId")] ?: continue
                val fileName = o.getString("relativePath").substringAfterLast("/")
                val src = File(tempRestoreDir, "images/$fileName")
                if (src.exists()) {
                    val dest = File(destImagesDir, fileName)
                    src.copyTo(dest, overwrite = true)
                    dao.insertImage(
                        PartImageEntity(
                            partId = pId,
                            relativePath = "images/$fileName",
                            caption = o.optString("caption")
                        )
                    )
                }
            }
            "Đã khôi phục ${parts.length()} phụ tùng."
        }
    }
}
