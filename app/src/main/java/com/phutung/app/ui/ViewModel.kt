package com.phutung.app.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.phutung.app.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class PartViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.partDao()
    private val backupManager = BackupManager(app, db)

    val brands = dao.observeBrands().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedBrand = MutableStateFlow<BrandEntity?>(null)
    val selectedBrand: StateFlow<BrandEntity?> = _selectedBrand

    private val _selectedModel = MutableStateFlow<VehicleModelEntity?>(null)
    val selectedModel: StateFlow<VehicleModelEntity?> = _selectedModel

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    val models: StateFlow<List<VehicleModelEntity>> = _selectedBrand
        .flatMapLatest { b -> if (b == null) flowOf(emptyList()) else dao.observeModels(b.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = _selectedModel
        .flatMapLatest { model ->
            if (model == null) flowOf(emptyList()) else dao.observeCategories(model.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parts: StateFlow<List<PartEntity>> = combine(
        _selectedModel,
        _selectedCategory,
        _searchQuery
    ) { model, category, query -> Triple(model, category, query) }
        .flatMapLatest { (model, category, query) ->
            when {
                query.isNotBlank() -> dao.searchParts(query.trim())
                model != null && category != null -> dao.observePartsInCategory(model.id, category)
                else -> flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectBrand(b: BrandEntity?) {
        _selectedBrand.value = b
        _selectedModel.value = null
        _selectedCategory.value = null
    }

    fun selectModel(m: VehicleModelEntity?) {
        _selectedModel.value = m
        _selectedCategory.value = null
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun navigateUp() {
        when {
            _selectedCategory.value != null -> selectCategory(null)
            _selectedModel.value != null -> selectModel(null)
            _selectedBrand.value != null -> selectBrand(null)
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun addBrand(name: String, avatarUri: Uri?) = viewModelScope.launch {
        if (name.isNotBlank()) {
            val savedAvatarPath = avatarUri?.let { saveImage(it, "avatars", "brand") }
            if (avatarUri != null && savedAvatarPath == null) {
                _statusMessage.value = "Không thể đọc hoặc lưu ảnh đại diện."
                return@launch
            }
            val avatarPath = savedAvatarPath.orEmpty()
            dao.insertBrand(BrandEntity(name = name.trim(), avatarPath = avatarPath))
        }
    }

    fun addModel(name: String, yearRange: String, engineCode: String, avatarUri: Uri?) = viewModelScope.launch {
        val b = _selectedBrand.value ?: return@launch
        if (name.isNotBlank()) {
            val savedAvatarPath = avatarUri?.let { saveImage(it, "avatars", "model") }
            if (avatarUri != null && savedAvatarPath == null) {
                _statusMessage.value = "Không thể đọc hoặc lưu ảnh đại diện."
                return@launch
            }
            val avatarPath = savedAvatarPath.orEmpty()
            dao.insertModel(
                VehicleModelEntity(
                    brandId = b.id,
                    name = name.trim(),
                    yearRange = yearRange.trim(),
                    engineCode = engineCode.trim(),
                    avatarPath = avatarPath
                )
            )
        }
    }

    fun savePart(
        existing: PartEntity?,
        category: String,
        partCode: String,
        name: String,
        specsJson: String,
        equivalents: String,
        notes: String,
        pendingImageUris: List<Uri>
    ) = viewModelScope.launch {
        val modelId = existing?.modelId ?: _selectedModel.value?.id ?: return@launch
        val part = PartEntity(
            id = existing?.id ?: 0,
            modelId = modelId,
            category = category.trim().ifBlank { "Khác" },
            partCode = partCode.trim(),
            name = name.trim(),
            specsJson = specsJson.trim().ifBlank { "{}" },
            equivalents = equivalents.trim(),
            notes = notes.trim(),
            thumbnailPath = existing?.thumbnailPath.orEmpty()
        )
        val savedId = if (existing == null) {
            dao.upsertPart(part)
        } else {
            dao.updatePart(part)
            existing.id
        }
        var thumbnailSet = false
        pendingImageUris.forEach { uri ->
            val relPath = saveImage(uri, "images", "part_$savedId")
            if (relPath != null) {
                if (!thumbnailSet) {
                    dao.updatePartThumbnail(savedId, relPath)
                    thumbnailSet = true
                }
                dao.insertImage(PartImageEntity(partId = savedId, relativePath = relPath))
            } else {
                _statusMessage.value = "Không thể đọc hoặc lưu ảnh phụ tùng."
            }
        }
    }

    fun deletePart(part: PartEntity) = viewModelScope.launch {
        val imagePaths = dao.getImagesForPart(part.id).map { it.relativePath }
        dao.deletePart(part)
        deleteStoredFiles(listOf(part.thumbnailPath) + imagePaths)
    }

    fun deleteBrand(brand: BrandEntity) = viewModelScope.launch {
        val modelsForBrand = dao.getModelsForBrand(brand.id)
        val partsForBrand = modelsForBrand.flatMap { dao.getPartsForModel(it.id) }
        val imagePaths = partsForBrand.flatMap { part ->
            dao.getImagesForPart(part.id).map { it.relativePath }
        }
        val paths = listOf(brand.avatarPath) +
            modelsForBrand.map { it.avatarPath } +
            partsForBrand.flatMap { listOf(it.thumbnailPath) } +
            imagePaths
        dao.deleteBrand(brand)
        deleteStoredFiles(paths)
        if (_selectedBrand.value?.id == brand.id) selectBrand(null)
    }

    fun deleteModel(model: VehicleModelEntity) = viewModelScope.launch {
        val partsForModel = dao.getPartsForModel(model.id)
        val imagePaths = partsForModel.flatMap { part ->
            dao.getImagesForPart(part.id).map { it.relativePath }
        }
        val paths = listOf(model.avatarPath) +
            partsForModel.map { it.thumbnailPath } +
            imagePaths
        dao.deleteModel(model)
        deleteStoredFiles(paths)
        if (_selectedModel.value?.id == model.id) selectModel(null)
    }

    fun deleteCategory(modelId: Long, category: String) = viewModelScope.launch {
        val partsInCategory = dao.getPartsInCategory(modelId, category)
        val imagePaths = partsInCategory.flatMap { part ->
            dao.getImagesForPart(part.id).map { it.relativePath }
        }
        val paths = partsInCategory.map { it.thumbnailPath } + imagePaths
        dao.deletePartsInCategory(modelId, category)
        deleteStoredFiles(paths)
        if (_selectedCategory.value == category) selectCategory(null)
    }

    fun observeImages(partId: Long): Flow<List<PartImageEntity>> = dao.observeImages(partId)

    fun exportBackup(onReady: (File) -> Unit) = viewModelScope.launch {
        runCatching { backupManager.exportZipToCache() }
            .onSuccess { file -> onReady(file) }
            .onFailure { e -> _statusMessage.value = "Lỗi tạo backup: ${e.message}" }
    }

    fun importBackup(uri: Uri) = viewModelScope.launch {
        backupManager.importZipFromUri(uri)
            .onSuccess { msg -> _statusMessage.value = msg }
            .onFailure { e -> _statusMessage.value = "Lỗi khôi phục: ${e.message}" }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    private suspend fun deleteStoredFiles(paths: List<String>) {
        val failures = withContext(Dispatchers.IO) {
            paths.filter { it.isNotBlank() }.distinct().filter { path ->
                val segments = path.replace('\\', '/').split('/')
                if (
                    segments.size != 2 ||
                    segments[0] !in setOf("images", "avatars") ||
                    segments[1].isBlank() ||
                    segments[1] == "." ||
                    segments[1] == ".."
                ) {
                    true
                } else {
                    val file = File(getApplication<Application>().filesDir, path)
                    file.exists() && !file.delete()
                }
            }
        }
        if (failures.isNotEmpty()) {
            _statusMessage.value = "Một số tệp ảnh không thể xóa khỏi bộ nhớ."
        }
    }

    private suspend fun saveImage(uri: Uri, directoryName: String, filePrefix: String): String? =
        withContext(Dispatchers.IO) {
            val ctx = getApplication<Application>()
            val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return@withContext null

            var sample = 1
            while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) sample *= 2
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return@withContext null

            val dir = File(ctx.filesDir, directoryName).apply { mkdirs() }
            val fileName = "${filePrefix}_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg"
            val outFile = File(dir, fileName)
            val compressed = try {
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
                }
            } finally {
                bmp.recycle()
            }
            if (!compressed) {
                outFile.delete()
                return@withContext null
            }
            "$directoryName/$fileName"
        }
}