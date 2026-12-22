package com.phutung.app.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.phutung.app.data.BrandEntity
import com.phutung.app.data.PartEntity
import com.phutung.app.data.VehicleModelEntity
import java.io.File

private sealed interface DeleteTarget {
    data class Brand(val item: BrandEntity) : DeleteTarget
    data class Model(val item: VehicleModelEntity) : DeleteTarget
    data class Category(val modelId: Long, val name: String) : DeleteTarget
    data class Part(val item: PartEntity) : DeleteTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    onShareBackup: (File) -> Unit,
    vm: PartViewModel = viewModel()
) {
    val brands by vm.brands.collectAsState()
    val selectedBrand by vm.selectedBrand.collectAsState()
    val models by vm.models.collectAsState()
    val selectedModel by vm.selectedModel.collectAsState()
    val selectedModelId = selectedModel?.id
    val selectedCategory by vm.selectedCategory.collectAsState()
    val categories by vm.categories.collectAsState()
    val parts by vm.parts.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()
    val context = LocalContext.current

    var showAddBrand by remember { mutableStateOf(false) }
    var showAddModel by remember { mutableStateOf(false) }
    var editingPart by remember { mutableStateOf<PartEntity?>(null) }
    var showPartEditor by remember { mutableStateOf(false) }
    var detailPart by remember { mutableStateOf<PartEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<DeleteTarget?>(null) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let { vm.importBackup(it) } }

    fun navigateBack() {
        if (query.isNotBlank()) vm.setSearchQuery("") else vm.navigateUp()
    }

    BackHandler(enabled = query.isNotBlank() || selectedBrand != null) {
        navigateBack()
    }

    val breadcrumbs = buildList {
        add("Hãng xe")
        selectedBrand?.let { add(it.name) }
        selectedModel?.let { add(it.name) }
        selectedCategory?.let { add(it) }
    }.joinToString("  ›  ")

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (query.isNotBlank() || selectedBrand != null) {
                        IconButton(onClick = { navigateBack() }) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "Quay lại")
                        }
                    }
                },
                title = {
                    Column {
                        Text("Minh Nhật AUTO", fontSize = 19.sp)
                        Text(
                            breadcrumbs,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { vm.exportBackup(onShareBackup) }) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Sao lưu ZIP")
                    }
                    IconButton(onClick = { restoreLauncher.launch(arrayOf("application/zip", "*/*")) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Khôi phục ZIP")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                )
            )
        },
        floatingActionButton = {
            if (query.isBlank()) {
                when {
                    selectedModel != null -> FloatingActionButton(onClick = {
                        editingPart = null
                        showPartEditor = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Thêm phụ tùng")
                    }
                    selectedBrand != null -> FloatingActionButton(onClick = { showAddModel = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Thêm đời xe")
                    }
                    else -> FloatingActionButton(onClick = { showAddBrand = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Thêm hãng xe")
                    }
                }
            }
        }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = vm::setSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tìm phụ tùng, mã OEM, hãng xe...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, contentDescription = "Xóa tìm kiếm")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            when {
                query.isNotBlank() -> {
                    SectionHeading("Kết quả tìm kiếm", "${parts.size} sản phẩm")
                    if (parts.isEmpty()) {
                        EmptyState("Không tìm thấy phụ tùng phù hợp.")
                    } else {
                        PartList(
                            parts = parts,
                            onOpen = { detailPart = it },
                            onDelete = { deleteTarget = DeleteTarget.Part(it) }
                        )
                    }
                }

                selectedCategory != null -> {
                    SectionHeading(selectedCategory.orEmpty(), "${parts.size} sản phẩm")
                    if (parts.isEmpty()) {
                        EmptyState("Thư mục này chưa có phụ tùng.")
                    } else {
                        PartList(
                            parts = parts,
                            onOpen = { detailPart = it },
                            onDelete = { deleteTarget = DeleteTarget.Part(it) }
                        )
                    }
                }

                selectedModel != null -> {
                    SectionHeading("Danh mục phụ tùng", "${categories.size} thư mục")
                    if (categories.isEmpty()) {
                        EmptyState("Chưa có danh mục. Nhấn + để thêm phụ tùng.")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(categories, key = { it }) { category ->
                                FolderCard(
                                    title = category,
                                    subtitle = "Mở để xem phụ tùng",
                                    imagePath = null,
                                    icon = Icons.Default.FolderOpen,
                                    onOpen = { vm.selectCategory(category) },
                                    onDelete = {
                                        selectedModelId?.let {
                                            deleteTarget = DeleteTarget.Category(it, category)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                selectedBrand != null -> {
                    SectionHeading("Đời xe", "${models.size} thư mục")
                    if (models.isEmpty()) {
                        EmptyState("Chưa có đời xe. Nhấn + để thêm.")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(models, key = { it.id }) { model ->
                                FolderCard(
                                    title = model.name,
                                    subtitle = listOf(model.yearRange, model.engineCode)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • ")
                                        .ifBlank { "Mở để xem phụ tùng" },
                                    imagePath = model.avatarPath,
                                    icon = Icons.Default.FolderOpen,
                                    onOpen = { vm.selectModel(model) },
                                    onDelete = { deleteTarget = DeleteTarget.Model(model) }
                                )
                            }
                        }
                    }
                }

                else -> {
                    SectionHeading("Hãng xe", "${brands.size} thư mục")
                    if (brands.isEmpty()) {
                        EmptyState("Chưa có hãng xe. Nhấn + để thêm.")
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(brands, key = { it.id }) { brand ->
                                FolderCard(
                                    title = brand.name,
                                    subtitle = "Mở để xem đời xe",
                                    imagePath = brand.avatarPath,
                                    icon = Icons.Default.FolderOpen,
                                    onOpen = { vm.selectBrand(brand) },
                                    onDelete = { deleteTarget = DeleteTarget.Brand(brand) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddBrand) {
        AddBrandDialog(
            onDismiss = { showAddBrand = false },
            onConfirm = { name, avatarUri ->
                vm.addBrand(name, avatarUri)
                showAddBrand = false
            }
        )
    }

    if (showAddModel) {
        AddModelDialog(
            onDismiss = { showAddModel = false },
            onConfirm = { name, year, engine, avatarUri ->
                vm.addModel(name, year, engine, avatarUri)
                showAddModel = false
            }
        )
    }

    if (showPartEditor) {
        PartEditorDialog(
            existing = editingPart,
            onDismiss = { showPartEditor = false },
            onSave = { category, code, name, specs, equivalents, notes, uris ->
                vm.savePart(editingPart, category, code, name, specs, equivalents, notes, uris)
                showPartEditor = false
            }
        )
    }

    detailPart?.let { part ->
        PartDetailDialog(
            part = part,
            vm = vm,
            onDismiss = { detailPart = null },
            onEdit = { detailPart = null; editingPart = part; showPartEditor = true },
            onDelete = {
                detailPart = null
                deleteTarget = DeleteTarget.Part(part)
            }
        )
    }

    deleteTarget?.let { target ->
        val (title, message) = when (target) {
            is DeleteTarget.Brand -> "Xóa hãng xe?" to
                "Hãng ${target.item.name} cùng toàn bộ đời xe và phụ tùng bên trong sẽ bị xóa."
            is DeleteTarget.Model -> "Xóa đời xe?" to
                "Đời xe ${target.item.name} cùng toàn bộ danh mục và phụ tùng bên trong sẽ bị xóa."
            is DeleteTarget.Category -> "Xóa thư mục phụ tùng?" to
                "Tất cả sản phẩm trong danh mục ${target.name} sẽ bị xóa."
            is DeleteTarget.Part -> "Xóa sản phẩm?" to
                "Phụ tùng ${target.item.name} và ảnh liên quan sẽ bị xóa."
        }
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(title) },
            text = { Text("$message Thao tác này không thể hoàn tác.") },
            confirmButton = {
                TextButton(onClick = {
                    when (target) {
                        is DeleteTarget.Brand -> vm.deleteBrand(target.item)
                        is DeleteTarget.Model -> vm.deleteModel(target.item)
                        is DeleteTarget.Category -> vm.deleteCategory(target.modelId, target.name)
                        is DeleteTarget.Part -> vm.deletePart(target.item)
                    }
                    deleteTarget = null
                }) {
                    Text("Xóa", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Hủy") }
            }
        )
    }

    statusMsg?.let { message ->
        AlertDialog(
            onDismissRequest = vm::clearMessage,
            confirmButton = { TextButton(onClick = vm::clearMessage) { Text("Đóng") } },
            text = { Text(message) }
        )
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
        Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EmptyState(message: String) {
    Box(
        Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FolderCard(
    title: String,
    subtitle: String,
    imagePath: String?,
    icon: ImageVector,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().height(188.dp).clickable(onClick = onOpen),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!imagePath.isNullOrBlank()) {
                    StoredImage(imagePath, 76.dp, circular = false)
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(72.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Xóa $title",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PartList(
    parts: List<PartEntity>,
    onOpen: (PartEntity) -> Unit,
    onDelete: (PartEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(parts, key = { it.id }) { part ->
            PartCard(
                part = part,
                onOpen = { onOpen(part) },
                onDelete = { onDelete(part) }
            )
        }
    }
}

@Composable
private fun PartCard(
    part: PartEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (part.thumbnailPath.isNotBlank()) {
                StoredImage(part.thumbnailPath, 104.dp, circular = false)
            } else {
                Surface(
                    modifier = Modifier.size(104.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Build,
                            contentDescription = null,
                            modifier = Modifier.size(52.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "${part.category} • ${part.partCode}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(part.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (part.equivalents.isNotBlank()) {
                    Text(
                        "Tương đương: ${part.equivalents}",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Xóa ${part.name}", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun StoredImage(path: String, size: Dp, circular: Boolean) {
    val context = LocalContext.current
    val file = remember(path) {
        if (path.isBlank()) null else File(context.filesDir, path).takeIf { it.isFile }
    }
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = null,
            modifier = Modifier.size(size).clip(
                if (circular) CircleShape else RoundedCornerShape(14.dp)
            ),
            contentScale = ContentScale.Crop
        )
    } else {
        Surface(
            modifier = Modifier.size(size),
            shape = if (circular) CircleShape else RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(size * 0.58f),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AddBrandDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, Uri?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { avatarUri = it }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm hãng xe") },
        text = {
            Column(
                Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên hãng xe") },
                    singleLine = true
                )
                OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                    Text(if (avatarUri == null) "Chọn ảnh đại diện" else "Đổi ảnh đại diện")
                }
                avatarUri?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = "Ảnh đại diện hãng xe",
                        modifier = Modifier.size(96.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name, avatarUri) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun AddModelDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Uri?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf("") }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { avatarUri = it }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm đời xe") },
        text = {
            Column(
                Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Dòng/Đời xe") })
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Năm SX (VD: 2014-2020)") })
                OutlinedTextField(value = engine, onValueChange = { engine = it }, label = { Text("Mã động cơ") })
                OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                    Text(if (avatarUri == null) "Chọn ảnh đại diện" else "Đổi ảnh đại diện")
                }
                avatarUri?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = "Ảnh đại diện đời xe",
                        modifier = Modifier.size(96.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name, year, engine, avatarUri) }) { Text("Lưu") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun PartEditorDialog(
    existing: PartEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, List<Uri>) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: "Lọc") }
    var code by remember { mutableStateOf(existing?.partCode ?: "") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var specs by remember { mutableStateOf(existing?.specsJson ?: "{\"Ren\":\"\",\"Kích thước\":\"\"}") }
    var equivalents by remember { mutableStateOf(existing?.equivalents ?: "") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris -> pickedUris = pickedUris + uris }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Thêm phụ tùng" else "Sửa phụ tùng") },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Danh mục") })
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Mã OEM / mã phụ tùng") })
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên phụ tùng") })
                OutlinedTextField(value = specs, onValueChange = { specs = it }, label = { Text("Thông số (JSON)") })
                OutlinedTextField(value = equivalents, onValueChange = { equivalents = it }, label = { Text("Mã tương đương") })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Ghi chú") })
                OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                    Text("Chọn ảnh (${pickedUris.size})")
                }
                if (pickedUris.isNotEmpty()) {
                    Text("Ảnh đầu tiên sẽ làm ảnh đại diện trên thẻ sản phẩm.")
                    AsyncImage(
                        model = pickedUris.first(),
                        contentDescription = "Ảnh thu nhỏ phụ tùng",
                        modifier = Modifier.size(112.dp).clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(category, code, name, specs, equivalents, notes, pickedUris) }) {
                Text("Lưu")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun PartDetailDialog(
    part: PartEntity,
    vm: PartViewModel,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val images by vm.observeImages(part.id).collectAsState(initial = emptyList())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(part.name) },
        text = {
            Column(
                Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${part.category} • ${part.partCode}", style = MaterialTheme.typography.titleMedium)
                if (part.thumbnailPath.isNotBlank()) {
                    val path = part.thumbnailPath
                    val thumbnail = File(context.filesDir, path)
                    if (thumbnail.isFile) {
                        AsyncImage(
                            model = thumbnail,
                            contentDescription = "Ảnh ${part.name}",
                            modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(RoundedCornerShape(16.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Text("Thông số: ${part.specsJson}")
                if (part.equivalents.isNotBlank()) Text("Mã tương đương: ${part.equivalents}")
                if (part.notes.isNotBlank()) Text("Ghi chú: ${part.notes}")
                LazyColumn(
                    modifier = Modifier.heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(images, key = { it.id }) { image ->
                        val file = File(context.filesDir, image.relativePath)
                        if (file.isFile) {
                            AsyncImage(
                                model = file,
                                contentDescription = image.caption.ifBlank { "Ảnh phụ tùng" },
                                modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onEdit) { Text("Sửa") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text("Xóa") }
                TextButton(onClick = onDismiss) { Text("Đóng") }
            }
        }
    )
}
