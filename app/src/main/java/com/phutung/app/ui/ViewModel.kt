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

class PartViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.get(app)
    private val dao = db.partDao()
    private val backupManager = BackupManager(app, db)

    val brands = dao.observeBrands().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedBrand = MutableStateFlow<BrandEntity?>(null)
    val selectedBrand: StateFlow<BrandEntity?> = _selectedBrand

    private val _selectedModel = MutableStateFlow<VehicleModelEntity?>(null)
    val selectedModel: StateFlow<VehicleModelEntity?> = _selectedModel

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    val models: StateFlow<List<VehicleModelEntity>> = _selectedBrand
        .flatMapLatest { b -> if (b == null) flowOf(emptyList()) else dao.observeModels(b.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parts: StateFlow<List<PartEntity>> = combine(_selectedModel, _searchQuery) { model, q -> model to q }
        .flatMapLatest { (model, q) ->
            when {
                q.isNotBlank() -> dao.searchParts(q.trim())
                model != null -> dao.observePartsByModel(model.id)
                else -> flowOf(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectBrand(b: BrandEntity?) {
        _selectedBrand.value = b
        _selectedModel.value = null
    }

    fun selectModel(m: VehicleModelEntity?) {
        _selectedModel.value = m
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun addBrand(name: String) = viewModelScope.launch {
        if (name.isNotBlank()) dao.insertBrand(BrandEntity(name = name.trim()))
    }

    fun addModel(name: String, yearRange: String, engineCode: String) = viewModelScope.launch {
        val b = _selectedBrand.value ?: return@launch
        if (name.isNotBlank()) {
            dao.insertModel(
                VehicleModelEntity(
                    brandId = b.id,
                    name = name.trim(),
                    yearRange = yearRange.trim(),
                    engineCode = engineCode.trim()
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
        val savedId = dao.upsertPart(
            PartEntity(
                id = existing?.id ?: 0,
                modelId = modelId,
                category = category.trim().ifBlank { "Khác" },
                partCode = partCode.trim(),
                name = name.trim(),
                specsJson = specsJson.trim().ifBlank { "{}" },
                equivalents = equivalents.trim(),
                notes = notes.trim()
            )
        )
        pendingImageUris.forEach { uri ->
            val relPath = saveCompressedImage(uri, savedId)
            if (relPath != null) {
                dao.insertImage(PartImageEntity(partId = savedId, relativePath = relPath))
            }
        }
    }

    fun deletePart(part: PartEntity) = viewModelScope.launch {
        dao.deletePart(part)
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

    private suspend fun saveCompressedImage(uri: Uri, partId: Long): String? = withContext(Dispatchers.IO) {
        val ctx = getApplication<Application>()
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)

        var sample = 1
        while (opts.outWidth / sample > 1600 || opts.outHeight / sample > 1600) sample *= 2
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return@withContext null

        val dir = File(ctx.filesDir, "images").apply { mkdirs() }
        val fileName = "part_${partId}_${System.currentTimeMillis()}.jpg"
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 82, fos)
        }
        bmp.recycle()
        "images/$fileName"
    }
}