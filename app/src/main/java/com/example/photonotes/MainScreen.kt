package com.example.photonotes

import android.content.Context
import android.net.Uri
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class Screen { CAMERA, EDIT, GALLERY, DETAIL }

@Composable
fun PhotoNotesApp(cameraGranted: Boolean) {
    val context = LocalContext.current
    val store = remember { NoteStore(context) }
    var notes by remember { mutableStateOf(store.load()) }
    var screen by remember { mutableStateOf(Screen.CAMERA) }
    var draftPhotos by remember { mutableStateOf(listOf<String>()) }
    var editingText by remember { mutableStateOf("") }
    var editingTags by remember { mutableStateOf("") }
    var selectedNote by remember { mutableStateOf<PhotoNote?>(null) }

    fun refresh() { notes = store.load() }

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
                            editingTags = ""
                            screen = Screen.EDIT
                        } else {
                            screen = Screen.GALLERY
                        }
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
            onTags = { editingTags = it },
            onBack = { screen = Screen.CAMERA },
            onSave = {
                val tags = editingTags.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()
                store.save(PhotoNote(photos = draftPhotos, text = editingText.trim(), tags = tags))
                draftPhotos = emptyList()
                refresh()
                screen = Screen.GALLERY
            }
        )
        Screen.GALLERY -> GalleryScreen(
            notes = notes,
            onAdd = { draftPhotos = emptyList(); screen = Screen.CAMERA },
            onOpen = { selectedNote = it; screen = Screen.DETAIL }
        )
        Screen.DETAIL -> selectedNote?.let { note ->
            DetailScreen(
                note = note,
                photoUri = { store.photoFile(it).toUriCompat() },
                onBack = { screen = Screen.GALLERY },
                onDelete = {
                    note.photos.forEach { store.photoFile(it).delete() }
                    val remaining = notes.filterNot { it.id == note.id }
                    // Persist the remaining notes by rewriting the local JSON file.
                    store.replaceAll(remaining)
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
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()
                    imageCapture = capture
                    try {
                        provider.unbindAll()
                        provider.bindToLifecycle(
                            lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture
                        )
                    } catch (e: Exception) {
                        message = "无法启动相机：${e.localizedMessage}"
                    }
                }, ContextCompat.getMainExecutor(ctx))
                previewView
            }
        )

        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onGallery) { Text("历史", color = Color.White) }
            Text("${draftCount} 张照片", color = Color.White)
            TextButton(onClick = onDone) { Text("完成", color = Color.White) }
        }

        message?.let {
            Text(it, color = Color.White, modifier = Modifier.align(Alignment.Center).padding(20.dp))
        }

        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 34.dp, start = 30.dp, end = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onGallery) {
                Icon(Icons.Default.PhotoLibrary, contentDescription = "历史", tint = Color.White)
            }
            IconButton(
                onClick = {
                    val capture = imageCapture
                    if (capture == null) {
                        message = "相机正在启动，请稍候。"
                    } else {
                        val output = File(context.filesDir, "photos").apply { mkdirs() }
                        val file = File(output, "photo_${System.currentTimeMillis()}.jpg")
                        val options = ImageCapture.OutputFileOptions.Builder(file).build()
                        capture.takePicture(
                            options,
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageSavedCallback {
                                override fun onImageSaved(result: ImageCapture.OutputFileResults) {
                                    onPhoto(file.name)
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    message = "拍照失败：${exception.localizedMessage}"
                                }
                            }
                        )
                    }
                },
                modifier = Modifier.size(78.dp).background(Color.White, RoundedCornerShape(50))
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = "拍照", tint = Color.Black, modifier = Modifier.size(34.dp))
            }
            Spacer(Modifier.size(48.dp))
        }
    }
}

@Composable
private fun EditNoteScreen(
    photos: List<String>, text: String, onText: (String) -> Unit,
    tags: String, onTags: (String) -> Unit, onBack: () -> Unit, onSave: () -> Unit
) {
    val context = LocalContext.current
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null); Text(" 返回拍摄") }
            TextButton(onClick = onSave, enabled = photos.isNotEmpty()) {
                Icon(Icons.Default.Check, null); Text(" 保存")
            }
        }
        Text("本条笔记 · ${photos.size} 张照片", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 16.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxWidth().heightIn(max = 250.dp).padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(photos) { name ->
                AsyncImage(
                    model = File(context.filesDir, "photos/$name"),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentScale = ContentScale.Crop
                )
            }
        }
        OutlinedTextField(
            value = text, onValueChange = onText,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).weight(1f, fill = false),
            label = { Text("写点什么……") },
            minLines = 3
        )
        OutlinedTextField(
            value = tags, onValueChange = onTags,
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            label = { Text("Tags（可选，用逗号分隔）") },
            placeholder = { Text("例如：Montreal, Life") },
            singleLine = true
        )
        Button(onClick = onSave, enabled = photos.isNotEmpty(), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("保存笔记")
        }
    }
}

@Composable
private fun GalleryScreen(
    notes: List<PhotoNote>,
    onAdd: () -> Unit,
    onOpen: (PhotoNote) -> Unit
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Notes", style = MaterialTheme.typography.headlineMedium)
            IconButton(onClick = onAdd) { Icon(Icons.Default.CameraAlt, contentDescription = "拍照") }
        }
        if (notes.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PhotoLibrary, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.height(8.dp))
                    Text("还没有笔记")
                    TextButton(onClick = onAdd) { Text("拍摄第一条笔记") }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(notes, key = { it.id }) { note ->
                    val cover = note.photos.firstOrNull()
                    if (cover != null) {
                        AsyncImage(
                            model = File(LocalContext.current.filesDir, "photos/$cover"),
                            contentDescription = "笔记封面",
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clickable { onOpen(note) },
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(
    note: PhotoNote,
    photoUri: (String) -> Uri,
    onBack: () -> Unit,
    onDelete: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "返回") }
            Text("笔记详情", style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "删除笔记") }
        }
        Text(
            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(note.createdAt)),
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            contentPadding = PaddingValues(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(note.photos) { name ->
                AsyncImage(
                    model = photoUri(name),
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    contentScale = ContentScale.Crop
                )
            }
        }
        if (note.text.isNotBlank()) {
            Text(note.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
        }
        if (note.tags.isNotEmpty()) {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                note.tags.forEach { AssistChip(onClick = {}, label = { Text("#$it") }) }
            }
        }
    }
}

private fun File.toUriCompat(): Uri = Uri.fromFile(this)
