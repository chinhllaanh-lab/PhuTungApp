package com.phutung.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.phutung.app.data.BrandEntity
import com.phutung.app.data.PartEntity
import com.phutung.app.data.VehicleModelEntity
import java.io.File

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
    val parts by vm.parts.collectAsState()
    val query by vm.searchQuery.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()

    var showAddBrand by remember { mutableStateOf(false) }
    var showAddModel by remember { mutableStateOf(false) }
    var editingPart by remember { mutableStateOf<PartEntity?>(null) }
    var showPartEditor by remember { mutableStateOf(false) }
    var detailPart by remember { mutableStateOf<PartEntity?>(null) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? -> uri?.let { vm.importBackup(it) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Tra cứu Phụ tùng") },
                actions = {
                    IconButton(onClick = { vm.exportBackup(onShareBackup) }) {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Sao lưu ZIP")
                    }
                    IconButton(onClick = { restoreLauncher.launch(arrayOf("application/zip", "*/*")) }) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Khôi phục ZIP")
                    }
                }
            )
        },
        floatingActionButton = {
            if (selectedModel != null) {
                FloatingActionButton(onClick = {
                    editingPart = null
                    showPartEditor = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Thêm phụ tùng")
                }
            }
        }
    ) { pad ->
        Column(Modifier.padding(pad).padding(12.dp).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = vm::setSearchQuery,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tìm mã OEM, tên, nhóm, thông số, mã tương đương...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { vm.setSearchQuery("") }) {
                            Icon(Icons.Default.Clear, null)
                        }
                    }
                },
                singleLine = true
            )

            Spacer(Modifier.height(8.dp))

            // Hãng xe
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(brands, key = { it.id }) { b ->
                        FilterChip(
                            selected = selectedBrand?.id == b.id,
                            onClick = { vm.selectBrand(b) },
                            label = { Text(b.name) }
                        )
                    }
                }
                IconButton(onClick = { showAddBrand = true }) { Icon(Icons.Default.AddBusiness, null) }
            }

            // Đời xe
            if (selectedBrand != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(models, key = { it.id }) { m ->
                            FilterChip(
                                selected = selectedModel?.id == m.id,
                                onClick = { vm.selectModel(m) },
                                label = { Text("${m.name} ${m.yearRange}".trim()) }
                            )
                        }
                    }
                    IconButton(onClick = { showAddModel = true }) { Icon(Icons.Default.DirectionsCar, null) }
                }
            }

            Spacer(Modifier.height(8.dp))

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(parts, key = { it.id }) { p ->
                    Card(Modifier.fillMaxWidth().clickable { detailPart = p }) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${p.category} • ${p.partCode}", style = MaterialTheme.typography.labelMedium)
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            if (p.equivalents.isNotBlank()) {
                                Text("Tương đương: ${p.equivalents}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (statusMsg != null) {
        AlertDialog(
            onDismissRequest = vm::clearMessage,
            confirmButton = { TextButton(onClick = vm::clearMessage) { Text("OK") } },
            text = { Text(statusMsg!!) }
        )
    }

    if (showAddBrand) {
        SimpleNameDialog(
            title = "Thêm hãng xe",
            onDismiss = { showAddBrand = false },
            onConfirm = { vm.addBrand(it); showAddBrand = false }
        )
    }

    if (showAddModel) {
        AddModelDialog(
            onDismiss = { showAddModel = false },
            onConfirm = { name, year, engine ->
                vm.addModel(name, year, engine)
                showAddModel = false
            }
        )
    }

    if (showPartEditor) {
        PartEditorDialog(
            existing = editingPart,
            onDismiss = { showPartEditor = false },
            onSave = { cat, code, name, specs, eq, notes, uris ->
                vm.savePart(editingPart, cat, code, name, specs, eq, notes, uris)
                showPartEditor = false
            }
        )
    }

    detailPart?.let { p ->
        PartDetailDialog(
            part = p,
            vm = vm,
            onDismiss = { detailPart = null },
            onEdit = { detailPart = null; editingPart = p; showPartEditor = true },
            onDelete = { vm.deletePart(p); detailPart = null }
        )
    }
}

@Composable
private fun SimpleNameDialog(title: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text("Lưu") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } }
    )
}

@Composable
private fun AddModelDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var engine by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thêm đời xe") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Dòng/Đời xe") })
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text("Năm SX (VD: 2014-2020)") })
                OutlinedTextField(value = engine, onValueChange = { engine = it }, label = { Text("Mã động cơ") })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(name, year, engine) }) { Text("Lưu") } },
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
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Danh mục") })
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Mã OEM / mã phụ tùng") })
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên phụ tùng") })
                OutlinedTextField(value = specs, onValueChange = { specs = it }, label = { Text("Thông số (JSON)") })
                OutlinedTextField(value = equivalents, onValueChange = { equivalents = it }, label = { Text("Mã tương đương") })
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Ghi chú") })
                OutlinedButton(onClick = { imagePicker.launch("image/*") }) {
                    Text("Chọn ảnh (${pickedUris.size})")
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
    val ctx = LocalContext.current
    val images by vm.observeImages(part.id).collectAsState(initial = emptyList())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(part.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Danh mục: ${part.category}")
                Text("Mã: ${part.partCode}")
                Text("Thông số: ${part.specsJson}")
                Text("Mã tương đương: ${part.equivalents}")
                if (part.notes.isNotBlank()) Text("Ghi chú: ${part.notes}")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(images, key = { it.id }) { img ->
                        val file = File(ctx.filesDir, img.relativePath)
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            modifier = Modifier.size(120.dp),
                            contentScale = ContentScale.Crop
                        )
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