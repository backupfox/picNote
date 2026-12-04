package com.example.photonotes

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class Screen { CAMERA, EDIT, GALLERY, DETAIL }

@Composable
fun PhotoNotesApp(cameraGranted: Boolean) {
    val context = LocalContext.current
    val store = remember { NoteStore(context) }
    var notes by remember { mutableStateOf(store.load()) }
    var backupMessage by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            backupMessage = try {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IllegalStateException("无法创建备份文件")
                store.exportBackup(output)
                "导出完成：${notes.size} 条笔记"
            } catch (e: Exception) { "导出失败：${e.localizedMessage ?: "未知错误"}" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            backupMessage = try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("无法读取备份文件")
                val count = store.importBackup(input)
                notes = store.load()
                "导入完成：新增 $count 条笔记（重复项已跳过）"
            } catch (e: Exception) { "导入失败：${e.localizedMessage ?: "备份文件格式不正确"}" }
        }
    }
    var screen by remember { mutableStateOf(Screen.CAMERA) }
    var draftPhotos by remember { mutableStateOf(listOf<String>()) }
    var editingText by remember { mutableStateOf("") }
    var editingTags by remember { mutableStateOf(listOf<String>()) }
    var tagInput by remember { mutableStateOf("") }
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var editingCreatedAt by remember { mutableLongStateOf(0L) }
    var selectedNote by remember { mutableStateOf<PhotoNote?>(null) }
    var selectedTag by remember { mutableStateOf<String?>(null) }

    fun refresh() { notes = store.load() }
    fun startNewNote() {
        draftPhotos = emptyList()
        editingText = ""
        editingTags = emptyList()
        tagInput = ""
        editingNoteId = null
        editingCreatedAt = System.currentTimeMillis()
        screen = Screen.CAMERA
    }
    fun beginEditing(note: PhotoNote) {
        selectedNote = note
        draftPhotos = note.photos
        editingText = note.text
        editingTags = note.tags
        tagInput = ""
        editingNoteId = note.id
        editingCreatedAt = note.createdAt
        screen = Screen.EDIT
    }
    fun addTagsFromInput() {
        val newTags = tagInput.split(',', '，', '、', '\n')
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
        editingTags = (editingTags + newTags).distinctBy { it.lowercase(Locale.ROOT) }
        tagInput = ""
    }

    when (screen) {
        Screen.CAMERA -> {
            if (!cameraGranted) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("需要相机权限才能拍摄照片。请在系统设置中允许 Photo Notes 使用相机。")
                }
            } else {
                CameraScreen(
                    onPhoto = { path -> draftPhotos = draftPhotos + path },
                    onDone = {
                        if (draftPhotos.isNotEmpty()) {
                            editingText = ""
                            editingTags = emptyList()
                            tagInput = ""
                            editingNoteId = null
                            editingCreatedAt = System.currentTimeMillis()
                            screen = Screen.EDIT
                        } else screen = Screen.GALLERY
                    },
                    onGallery = { screen = Screen.GALLERY },
                    draftCount = draftPhotos.size
                )
            }
        }
        Screen.EDIT -> EditNoteScreen(
            photos = draftPhotos,
            text = editingText,
            onText = { editingText = it },
            tags = editingTags,
            tagInput = tagInput,
            onTagInput = { tagInput = it },
            onAddTags = { addTagsFromInput() },
            onRemoveTag = { tag -> editingTags = editingTags.filterNot { it == tag } },
            isEditing = editingNoteId != null,
            onBack = { screen = if (editingNoteId != null) Screen.DETAIL else Screen.CAMERA },
            onSave = {
                val pendingTags = tagInput.split(',', '，', '、', '\n')
                    .map { it.trim().removePrefix("#") }
                    .filter { it.isNotBlank() }
                val finalTags = (editingTags + pendingTags)
                    .distinctBy { it.lowercase(Locale.ROOT) }
                store.save(
                    PhotoNote(
                        id = editingNoteId ?: UUID.randomUUID().toString(),
                        photos = draftPhotos,
                        text = editingText.trim(),
                        tags = finalTags,
                        createdAt = editingCreatedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                )
                draftPhotos = emptyList()
                refresh()
                editingNoteId = null
                screen = Screen.GALLERY
            }
        )
        Screen.GALLERY -> GalleryScreen(
            notes = notes,
            selectedTag = selectedTag,
            onSelectTag = { selectedTag = it },
            onAdd = { startNewNote() },
            onExport = { exportLauncher.launch("PhotoNotes_backup_${System.currentTimeMillis()}.zip") },
            onImport = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
            backupMessage = backupMessage,
            onDismissBackupMessage = { backupMessage = null },
            onOpen = { selectedNote = it; screen = Screen.DETAIL }
        )
        Screen.DETAIL -> selectedNote?.let { note ->
            DetailScreen(
                note = note,
                photoUri = { store.photoFile(it).toUriCompat() },
                onBack = { screen = Screen.GALLERY },
                onEdit = { beginEditing(note) },
                onTagSelected = { tag -> selectedTag = tag; screen = Screen.GALLERY },
                onDelete = {
                    note.photos.forEach { store.photoFile(it).delete() }
                    store.replaceAll(notes.filterNot { it.id == note.id })
                    refresh()
                    selectedNote = null
                    screen = Screen.GALLERY
                }
            )
        }
    }
}

@Composable
private fun CameraScreen(
    onPhoto: (String) -> Unit,
    onDone: () -> Unit,
    onGallery: () -> Unit,
    draftCount: Int
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var message by remember { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build()
                    imageCapture = capture
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                    } catch (e: Exception) { message = "无法启动相机：${e.localizedMessage}" }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter)
                .statusBarsPadding().padding(horizontal = 18.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onGallery, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
                Text("历史", color = Color.White)
            }
            Text("${draftCount} 张照片", color = Color.White)
            TextButton(onClick = onDone, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
                Text("完成", color = Color.White)
            }
        }

        message?.let { Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(20.dp)) }

        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                .navigationBarsPadding().padding(bottom = 24.dp, start = 30.dp, end = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onGallery, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "历史", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            IconButton(
                onClick = {
                    val capture = imageCapture
                    if (capture == null) message = "相机正在启动，请稍候。"
                    else {
                        val output = File(context.filesDir, "photos").apply { mkdirs() }
                        val file = File(output, "photo_${System.currentTimeMillis()}_${UUID.randomUUID()}.jpg")
                        val options = ImageCapture.OutputFileOptions.Builder(file).build()
                        capture.takePicture(options, ContextCompat.getMainExecutor(context), object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(result: ImageCapture.OutputFileResults) { onPhoto(file.name) }
                            override fun onError(exception: ImageCaptureException) { message = "拍照失败：${exception.localizedMessage}" }
                        })
                    }
                },
                modifier = Modifier.size(82.dp).background(Color.White, CircleShape)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = "拍照", tint = Color.Black, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.size(56.dp))
        }
    }
}

@Composable
private fun EditNoteScreen(
    photos: List<String>, text: String, onText: (String) -> Unit,
    tags: List<String>, tagInput: String, onTagInput: (String) -> Unit,
    onAddTags: () -> Unit, onRemoveTag: (String) -> Unit,
    isEditing: Boolean, onBack: () -> Unit, onSave: () -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Icon(Icons.Default.ArrowBack, null); Text(if (isEditing) " 返回详情" else " 返回拍摄")
            }
            TextButton(onClick = onSave, enabled = photos.isNotEmpty(), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                Icon(Icons.Default.Check, null); Text(" 保存")
            }
        }
        Text(if (isEditing) "编辑笔记 · ${photos.size} 张照片" else "本条笔记 · ${photos.size} 张照片", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3), modifier = Modifier.fillMaxWidth().heightIn(max = 230.dp).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(photos) { name ->
                AsyncImage(model = File(context.filesDir, "photos/$name"), contentDescription = null,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Crop)
            }
        }
        OutlinedTextField(
            value = text, onValueChange = onText,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).weight(1f, fill = false),
            label = { Text("写点什么……") }, minLines = 3
        )
        Text("Tags（每个 Tag 独立保存）", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
        if (tags.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { tag -> AssistChip(onClick = { onRemoveTag(tag) }, label = { Text("#$tag ×") }) }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = tagInput, onValueChange = onTagInput, modifier = Modifier.weight(1f),
                label = { Text("添加 Tag") }, placeholder = { Text("例如：旅行") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAddTags() })
            )
            IconButton(onClick = onAddTags, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.Add, contentDescription = "添加 Tag") }
        }
        Text("可一次输入多个，用逗号分隔；点击已有 Tag 可移除。", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        Button(onClick = onSave, enabled = photos.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(if (isEditing) "保存修改" else "保存笔记")
        }
    }
}

@Composable
private fun GalleryScreen(
    notes: List<PhotoNote>, selectedTag: String?, onSelectTag: (String?) -> Unit,
    onAdd: () -> Unit, onExport: () -> Unit, onImport: () -> Unit,
    backupMessage: String?, onDismissBackupMessage: () -> Unit,
    onOpen: (PhotoNote) -> Unit
) {
    var searchText by remember { mutableStateOf("") }
    val allTags = remember(notes) { notes.flatMap { it.tags }.distinctBy { it.lowercase(Locale.ROOT) }.sortedBy { it.lowercase(Locale.ROOT) } }
    val visibleNotes = notes.filter { note ->
        (selectedTag == null || note.tags.any { it.equals(selectedTag, ignoreCase = true) }) &&
            (searchText.isBlank() || note.text.contains(searchText, ignoreCase = true) || note.tags.any { it.contains(searchText, ignoreCase = true) })
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (selectedTag == null) "Notes" else "#$selectedTag", style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onImport, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.FileUpload, contentDescription = "批量导入笔记")
                }
                IconButton(onClick = onExport, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.FileDownload, contentDescription = "批量导出笔记")
                }
                IconButton(onClick = onAdd, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "拍照", modifier = Modifier.size(28.dp))
                }
            }
        }
        if (backupMessage != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(backupMessage, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onDismissBackupMessage) { Text("关闭") }
            }
        }
        OutlinedTextField(
            value = searchText, onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            placeholder = { Text("搜索文字或 Tag") }, leadingIcon = { Icon(Icons.Default.Search, null) },
            singleLine = true
        )
        if (allTags.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = selectedTag == null, onClick = { onSelectTag(null) }, label = { Text("全部") })
                allTags.forEach { tag ->
                    FilterChip(selected = selectedTag.equals(tag, ignoreCase = true), onClick = { onSelectTag(if (selectedTag.equals(tag, true)) null else tag) }, label = { Text("#$tag") })
                }
            }
        }
        if (visibleNotes.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    Text(if (notes.isEmpty()) "还没有笔记" else "没有找到匹配的笔记")
                    if (notes.isEmpty()) TextButton(onClick = onAdd) { Text("拍摄第一条笔记") }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3), contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(visibleNotes, key = { it.id }) { note ->
                    val cover = note.photos.firstOrNull()
                    if (cover != null) AsyncImage(
                        model = File(LocalContext.current.filesDir, "photos/$cover"), contentDescription = "笔记封面",
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clickable { onOpen(note) }, contentScale = ContentScale.Crop
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(
    note: PhotoNote, photoUri: (String) -> Uri,
    onBack: () -> Unit, onEdit: () -> Unit, onTagSelected: (String) -> Unit, onDelete: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.ArrowBack, contentDescription = "返回") }
            Text("笔记详情", style = MaterialTheme.typography.titleLarge)
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.Edit, contentDescription = "编辑笔记") }
                IconButton(onClick = onDelete, modifier = Modifier.size(52.dp)) { Icon(Icons.Default.Delete, contentDescription = "删除笔记") }
            }
        }
        Text(SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.createdAt)),
            color = MaterialTheme.colorScheme.secondary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(2), contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            items(note.photos) { name -> AsyncImage(model = photoUri(name), contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f), contentScale = ContentScale.Crop) }
        }
        if (note.text.isNotBlank()) Text(note.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
        if (note.tags.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                note.tags.forEach { tag -> AssistChip(onClick = { onTagSelected(tag) }, label = { Text("#$tag") }) }
            }
        }
    }
}

private fun File.toUriCompat(): Uri = Uri.fromFile(this)
