package com.imgbags.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.imgbags.app.data.TokenStore
import com.imgbags.app.network.ImageItem
import com.imgbags.app.network.Space
import kotlinx.coroutines.launch
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    if (!state.loggedIn) {
        LoginScreen(viewModel = viewModel, state = state)
    } else {
        GalleryScreen(viewModel = viewModel, state = state)
    }
}

@Composable
fun LoginScreen(viewModel: MainViewModel, state: UiState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var remember by remember { mutableStateOf(true) }

    // 启动时自动填充记住的凭据
    LaunchedEffect(Unit) {
        val savedEmail = TokenStore.getEmail(context) ?: ""
        val savedPwd = TokenStore.getRememberedPassword(context) ?: ""
        val isRemembered = TokenStore.isRemembered(context)
        if (savedEmail.isNotEmpty()) {
            email = savedEmail
            remember = isRemembered
        }
        if (isRemembered && savedPwd.isNotEmpty()) {
            password = savedPwd
        }
    }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("ImgBags", style = MaterialTheme.typography.headlineLarge)
            Text("私有云图床 · 手机同步", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(32.dp))
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("邮箱") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("密码") },
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = remember, onCheckedChange = { remember = it })
                Text("记住账号密码", style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { viewModel.login(email.trim(), password, remember) },
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.loading
            ) {
                Text(if (state.loading) "登录中..." else "登录")
            }
            state.error?.let {
                Spacer(Modifier.height(12.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "没有账号？请联系管理员在 App 内分配，或网页端注册。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GalleryScreen(viewModel: MainViewModel, state: UiState) {
    val context = LocalContext.current
    var showCreateSpace by remember { mutableStateOf(false) }
    var newSpaceName by remember { mutableStateOf("") }
    var showShare by remember { mutableStateOf(false) }
    var imageShareMode by remember { mutableStateOf(false) }
    var showAdmin by remember { mutableStateOf(false) }
    var selectedImage by remember { mutableStateOf<ImageItem?>(null) }
    var showImageDialog by remember { mutableStateOf(false) }
    var cameraFile by remember { mutableStateOf<File?>(null) }
    // 批量移动目标空间选择
    var showMoveDialog by remember { mutableStateOf(false) }
    // 删除空间确认
    var showDeleteSpaceConfirm by remember { mutableStateOf<Space?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraFile?.let { f -> viewModel.uploadFile(f.absolutePath) }
        }
    }

    // 单选上传
    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            copyToCache(context, it)?.let { f ->
                viewModel.uploadFile(f.absolutePath)
            }
        }
    }

    // 多选上传（批量）
    val pickMultipleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val paths = uris.mapNotNull { copyToCache(context, it)?.absolutePath }
            viewModel.uploadFiles(paths)
        }
    }

    // 选择整个文件夹上传：用系统文件管理器选目录，递归读取其中所有图片
    val pickFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) {
            // 取得对目录树的持久读取权限（部分系统需要）
            try {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}
            val paths = collectImagesFromTree(context, treeUri)
            if (paths.isEmpty()) {
                Toast.makeText(context, "该文件夹中没有图片", Toast.LENGTH_SHORT).show()
            } else {
                viewModel.uploadFiles(paths)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val f = File(context.cacheDir, "camera").apply { mkdirs() }
            val photo = File(f, "img_${System.currentTimeMillis()}.jpg")
            cameraFile = photo
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photo)
            cameraLauncher.launch(uri)
        } else {
            Toast.makeText(context, "需要相机权限才能拍照上传", Toast.LENGTH_SHORT).show()
        }
    }

    val onTakePhoto = {
        if (Build.VERSION.SDK_INT >= 23 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        } else {
            val f = File(context.cacheDir, "camera").apply { mkdirs() }
            val photo = File(f, "img_${System.currentTimeMillis()}.jpg")
            cameraFile = photo
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photo)
            cameraLauncher.launch(uri)
        }
    }

    /* ---------------- 相册读取权限（相册自动同步的前提） ---------------- */
    val mediaPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    // 开启自动同步时若缺权限，先申请，授权后再真正打开开关
    var pendingAutoSync by remember { mutableStateOf(false) }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingAutoSync) {
                pendingAutoSync = false
                viewModel.setAutoSync(true)
            }
        } else {
            pendingAutoSync = false
            Toast.makeText(context, "未授予相册读取权限，无法自动同步", Toast.LENGTH_SHORT).show()
        }
    }
    val hasMediaPermission = {
        ContextCompat.checkSelfPermission(context, mediaPermission) == PackageManager.PERMISSION_GRANTED
    }

    Scaffold(
        topBar = {
            if (state.selectionMode) {
                // 多选模式操作栏
                TopAppBar(
                    title = { Text("已选 ${state.selectedKeys.size} 张") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.clearSelection() }) {
                            Icon(Icons.Filled.Close, contentDescription = "取消多选")
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.selectAll() }) {
                            Icon(Icons.Filled.SelectAll, contentDescription = "全选")
                        }
                        IconButton(onClick = { showMoveDialog = true }) {
                            Icon(Icons.Filled.DriveFileMove, contentDescription = "移动")
                        }
                        IconButton(onClick = { viewModel.deleteSelected() }) {
                            Icon(Icons.Filled.Delete, contentDescription = "删除", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text(state.currentSpace?.name ?: "全部图片") },
                    actions = {
                        IconButton(onClick = {
                            viewModel.refreshSyncStatus()
                            showAdmin = true
                        }) {
                            Icon(Icons.Filled.Settings, contentDescription = "设置")
                        }
                        IconButton(onClick = {
                            viewModel.resetShare()
                            imageShareMode = false
                            showShare = true
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "分享图库")
                        }
                        IconButton(onClick = { viewModel.logout() }) {
                            Icon(Icons.Filled.Logout, contentDescription = "退出")
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                FloatingActionButton(onClick = { showCreateSpace = true }) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "新建空间")
                }
                Spacer(Modifier.height(12.dp))
                FloatingActionButton(onClick = onTakePhoto) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = "拍照上传")
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SpaceBar(spaces = state.spaces, current = state.currentSpace, onSelect = {
                viewModel.selectSpace(it)
            }, onLongPressSpace = { sp ->
                showDeleteSpaceConfirm = sp
            })

            // 批量上传进度条
            if (state.uploadProgress >= 0 && state.uploadingCount > 0) {
                LinearProgressIndicator(
                    progress = state.uploadProgress / 100f,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                )
                Text(
                    "上传中 ${state.uploadProgress}%",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        pickImageLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Upload, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("单张")
                }
                Button(
                    onClick = {
                        pickMultipleLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.LibraryAdd, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("多选")
                }
                OutlinedButton(
                    onClick = {
                        Toast.makeText(context, "在文件管理器里选好文件夹后，点底部「使用此文件夹」", Toast.LENGTH_LONG).show()
                        pickFolderLauncher.launch(null)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Folder, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("文件夹")
                }
            }

            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(8.dp)
                ) {
                    items(state.images, key = { it.key }) { img ->
                        ImageCard(
                            img = img,
                            selected = img.key in state.selectedKeys,
                            selectionMode = state.selectionMode,
                            onClick = {
                                if (state.selectionMode) {
                                    viewModel.toggleSelect(img.key)
                                } else {
                                    selectedImage = img
                                    showImageDialog = true
                                }
                            },
                            onLongClick = {
                                if (!state.selectionMode) {
                                    viewModel.toggleSelect(img.key)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    state.message?.let { msg ->
        LaunchedEffect(msg) {
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearMessage()
        }
    }
    state.error?.let { err ->
        LaunchedEffect(err) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            viewModel.clearMessage()
        }
    }

    if (showCreateSpace) {
        AlertDialog(
            onDismissRequest = { showCreateSpace = false },
            title = { Text("新建空间") },
            text = {
                OutlinedTextField(
                    value = newSpaceName,
                    onValueChange = { newSpaceName = it },
                    label = { Text("空间名称") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.createSpace(newSpaceName)
                    newSpaceName = ""
                    showCreateSpace = false
                }) { Text("创建") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateSpace = false }) { Text("取消") }
            }
        )
    }

    if (showShare) {
        val space = state.currentSpace
        ShareDialog(
            space = space,
            shareUrl = state.shareUrl,
            imageMode = imageShareMode,
            // space 为 null 表示"全部图片"，后端以 space_id=0 处理
            onCreate = { viewModel.createShare(space?.spaceId ?: 0L) },
            onDismiss = { showShare = false; imageShareMode = false; viewModel.clearMessage(); viewModel.clearShareUrl() }
        )
    }

    if (showAdmin) {
        SettingsDialog(
            state = state,
            onDismiss = { showAdmin = false },
            onLoadUsers = { pwd -> viewModel.loadUsers(pwd) },
            onCreateUser = { pwd, e, pw, n -> viewModel.createUser(pwd, e, pw, n) },
            onDeleteUser = { pwd, e -> viewModel.deleteUser(pwd, e) },
            onUpdateBaseUrl = { url -> viewModel.updateBaseUrl(url) },
            onSetAutoSync = { on ->
                if (!on) {
                    viewModel.setAutoSync(false)
                } else if (hasMediaPermission()) {
                    viewModel.setAutoSync(true)
                } else {
                    pendingAutoSync = true
                    mediaPermissionLauncher.launch(mediaPermission)
                }
            },
            onSetSyncInterval = { m -> viewModel.setSyncInterval(m) },
            onSetDefaultSpace = { id -> viewModel.setDefaultSpace(id) },
            onSetShareExpire = { d -> viewModel.setShareExpire(d) },
            onSetDefaultPermission = { p -> viewModel.setDefaultPermission(p) },
            onSyncNow = {
                if (hasMediaPermission()) {
                    viewModel.syncNow()
                } else {
                    Toast.makeText(context, "请先授予相册读取权限", Toast.LENGTH_SHORT).show()
                    mediaPermissionLauncher.launch(mediaPermission)
                }
            },
            onLogout = { showAdmin = false; viewModel.logout() }
        )
    }

    // 批量移动对话框
    if (showMoveDialog) {
        MoveDialog(
            spaces = state.spaces,
            currentSpace = state.currentSpace,
            onMove = { targetSpaceId ->
                viewModel.moveImages(state.selectedKeys.toList(), targetSpaceId)
                viewModel.clearSelection()
                showMoveDialog = false
            },
            onDismiss = { showMoveDialog = false }
        )
    }

    // 删除空间确认对话框（长按空间触发）
    showDeleteSpaceConfirm?.let { sp ->
        AlertDialog(
            onDismissRequest = { showDeleteSpaceConfirm = null },
            title = { Text("删除空间") },
            text = { Text("确定删除空间「${sp.name}」吗？其中的图片也会一并删除，此操作不可恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSpace(sp.spaceId)
                    showDeleteSpaceConfirm = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteSpaceConfirm = null }) { Text("取消") }
            }
        )
    }

    if (showImageDialog && selectedImage != null) {
        ImageDetailDialog(
            img = selectedImage!!,
            onDelete = {
                viewModel.deleteImages(listOf(selectedImage!!.key))
                showImageDialog = false
            },
            onSharePage = {
                // 单图分享：生成适配手机端的分享页链接（默认显示缩略图，不再直接发原图大链接）
                viewModel.createImageShare(listOf(selectedImage!!.key))
                showImageDialog = false
                imageShareMode = true
                showShare = true
            },
            onDismiss = { showImageDialog = false }
        )
    }
}

/**
 * 递归读取用户选中的文件夹树，返回其中所有图片的缓存文件路径。
 * 用 DocumentsContract.Document.MIME_TYPE 判断图片，兼容子目录。
 */
private fun collectImagesFromTree(context: android.content.Context, treeUri: Uri): List<String> {
    val result = mutableListOf<String>()
    val resolver = context.contentResolver

    fun walk(dirUri: Uri, depth: Int) {
        if (depth > 12) return // 防止过深递归
        val childrenUri = try {
            android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                dirUri,
                android.provider.DocumentsContract.getDocumentId(dirUri)
            )
        } catch (_: Exception) {
            return
        }
        val projection = arrayOf(
            android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE,
            android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME
        )
        val cursor = try {
            resolver.query(childrenUri, projection, null, null, null)
        } catch (_: Exception) {
            null
        } ?: return
        cursor.use { c ->
            val idIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val mimeIdx = c.getColumnIndex(android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (c.moveToNext()) {
                val id = if (idIdx >= 0) c.getString(idIdx) else null
                if (id.isNullOrBlank()) continue
                val mime = if (mimeIdx >= 0) c.getString(mimeIdx) ?: "" else ""
                val childUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(dirUri, id)
                when {
                    mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR -> walk(childUri, depth + 1)
                    mime.startsWith("image/") -> {
                        copyToCache(context, childUri)?.absolutePath?.let { result.add(it) }
                    }
                }
            }
        }
    }

    walk(treeUri, 0)
    return result
}

/** 把 Uri 复制到缓存文件，返回 File（失败返回 null） */
private fun copyToCache(context: android.content.Context, uri: Uri): File? {
    return try {
        val cacheDir = File(context.cacheDir, "upload").apply { mkdirs() }
        val ext = context.contentResolver.getType(uri)?.let { mt ->
            when {
                mt.contains("png") -> ".png"
                mt.contains("webp") -> ".webp"
                mt.contains("gif") -> ".gif"
                else -> ".jpg"
            }
        } ?: ".jpg"
        val out = File(cacheDir, "img_${System.currentTimeMillis()}_${(0..9999).random()}$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        out
    } catch (e: Exception) {
        null
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpaceBar(spaces: List<Space>, current: Space?, onSelect: (Space?) -> Unit, onLongPressSpace: (Space) -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = current == null,
            onClick = { onSelect(null) },
            label = { Text("全部") }
        )
        spaces.forEach { sp ->
            // 注意：FilterChip 自带 clickable，onClick 必须在此处设置。
            // 之前写在 modifier.combinedClickable 里会被 Chip 自己的点击吃掉，导致点击无反应。
            FilterChip(
                selected = current?.spaceId == sp.spaceId,
                onClick = { onSelect(sp) },
                label = { Text(sp.name) },
                modifier = Modifier.combinedClickable(
                    onClick = { onSelect(sp) },
                    onLongClick = { onLongPressSpace(sp) }
                )
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ImageCard(img: ImageItem, selected: Boolean, selectionMode: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    Card(
        modifier = Modifier
            .padding(4.dp)
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
        } else null
    ) {
        Box {
            AsyncImage(
                model = img.thumbnailUrl ?: img.url,
                contentDescription = img.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .aspectRatio(1f)
                    .fillMaxWidth()
            )
            if (selected) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = "已选中",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                )
            }
        }
    }
}

/** 批量移动图片到目标空间 */
@Composable
fun MoveDialog(spaces: List<Space>, currentSpace: Space?, onMove: (Long) -> Unit, onDismiss: () -> Unit) {
    val targets = spaces.filter { it.spaceId != currentSpace?.spaceId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("移动到空间") },
        text = {
            if (targets.isEmpty()) {
                Text("暂无其它空间可移动，请先创建新空间")
            } else {
                Column {
                    Text("选择目标空间：")
                    Spacer(Modifier.height(8.dp))
                    targets.forEach { sp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onMove(sp.spaceId) }
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Text(sp.name)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun ShareDialog(space: Space?, shareUrl: String?, imageMode: Boolean = false, onCreate: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (imageMode) "分享图片" else "分享图库") },
        text = {
            Column {
                if (imageMode) {
                    Text("生成一张图片的分享页，手机打开默认显示缩略图，不会铺满大图。")
                } else if (space == null) {
                    Text("将分享「全部图片」中所有空间的内容")
                } else {
                    Text("将分享「${space.name}」的全部图片")
                }
                if (!shareUrl.isNullOrBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(if (imageMode) "图片分享链接：" else "相册分享链接：", style = MaterialTheme.typography.labelMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        shareUrl,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            clipboard.setText(androidx.compose.ui.text.AnnotatedString(shareUrl))
                            Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
                        }) { Text("复制链接") }
                        Button(onClick = {
                            try {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(shareUrl)))
                            } catch (e: Exception) {
                                Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("打开链接") }
                        Button(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareUrl)
                            }
                            context.startActivity(Intent.createChooser(send, "分享图库"))
                        }) { Text("通过应用分享") }
                    }
                }
            }
        },
        confirmButton = {
            if (imageMode) {
                TextButton(onClick = onDismiss) { Text("完成") }
            } else {
                TextButton(onClick = onCreate) { Text("生成分享链接") }
            }
        },
        dismissButton = {
            if (!imageMode) {
                TextButton(onClick = onDismiss) { Text("关闭") }
            }
        }
    )
}
/**
 * 设置页：常规设置（服务器地址 / 默认空间 / 分享有效期 / 可见性）、
 * 相册自动同步（开关 / 间隔 / 立即同步）、管理员账号分配。
 */
@Composable
fun SettingsDialog(
    state: UiState,
    onDismiss: () -> Unit,
    onLoadUsers: (String) -> Unit,
    onCreateUser: (String, String, String, String) -> Unit,
    onDeleteUser: (String, String) -> Unit,
    onUpdateBaseUrl: (String) -> Unit,
    onSetAutoSync: (Boolean) -> Unit,
    onSetSyncInterval: (Int) -> Unit,
    onSetDefaultSpace: (Long?) -> Unit,
    onSetShareExpire: (Int) -> Unit,
    onSetDefaultPermission: (Int) -> Unit,
    onSyncNow: () -> Unit,
    onLogout: () -> Unit
) {
    var adminPwd by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var baseUrlInput by remember { mutableStateOf(state.baseUrl) }
    // 设置项异步加载完成后回填输入框
    LaunchedEffect(state.baseUrl) {
        if (state.baseUrl.isNotBlank()) baseUrlInput = state.baseUrl
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("设置") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("当前账号：${state.email}", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(12.dp))

                /* ------------------------- 服务器地址 ------------------------- */
                Text("服务器地址", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = { baseUrlInput = it },
                    label = { Text("站点地址") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Button(onClick = { onUpdateBaseUrl(baseUrlInput) }) { Text("保存地址") }

                HorizontalDivider(Modifier.padding(vertical = 12.dp))

                /* ------------------------- 默认上传空间 ------------------------- */
                Text("默认上传空间", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.defaultSpaceId == null,
                        onClick = { onSetDefaultSpace(null) },
                        label = { Text("根目录") }
                    )
                    state.spaces.forEach { sp ->
                        FilterChip(
                            selected = state.defaultSpaceId == sp.spaceId,
                            onClick = { onSetDefaultSpace(sp.spaceId) },
                            label = { Text(sp.name) }
                        )
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 12.dp))

                /* ------------------------- 分享有效期 ------------------------- */
                Text("分享链接有效期", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "永久", 1 to "1天", 7 to "7天", 30 to "30天").forEach { (d, label) ->
                        FilterChip(
                            selected = state.shareExpireDays == d,
                            onClick = { onSetShareExpire(d) },
                            label = { Text(label) }
                        )
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 12.dp))

                /* ------------------------- 默认可见性 ------------------------- */
                Text("新上传图片默认可见性", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.defaultPermission == 1,
                        onClick = { onSetDefaultPermission(1) },
                        label = { Text("公开") }
                    )
                    FilterChip(
                        selected = state.defaultPermission == 0,
                        onClick = { onSetDefaultPermission(0) },
                        label = { Text("私密") }
                    )
                }

                HorizontalDivider(Modifier.padding(vertical = 12.dp))

                /* ------------------------- 相册自动同步 ------------------------- */
                Text("相册自动同步", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("自动上传手机相册新照片", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.weight(1f))
                    Switch(checked = state.autoSync, onCheckedChange = { onSetAutoSync(it) })
                }
                if (state.autoSync) {
                    Spacer(Modifier.height(8.dp))
                    Text("同步间隔", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(15, 30, 60, 180).forEach { m ->
                            FilterChip(
                                selected = state.syncInterval == m,
                                onClick = { onSetSyncInterval(m) },
                                label = { Text("${m}分钟") }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSyncNow) { Text("立即同步一次") }
                Spacer(Modifier.height(4.dp))
                Text(
                    "上次同步：${state.lastSyncResult}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )

                if (state.isAdmin) {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    /* ------------------------- 管理员 ------------------------- */
                    Text("管理员：账号分配", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = adminPwd,
                        onValueChange = { adminPwd = it },
                        label = { Text("管理员密码") },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = { onLoadUsers(adminPwd) }, enabled = adminPwd.isNotEmpty()) {
                        Text("刷新用户列表")
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = newEmail,
                        onValueChange = { newEmail = it },
                        label = { Text("新用户邮箱") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("昵称（可选）") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it },
                        label = { Text("初始密码（至少8位）") },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = {
                            onCreateUser(adminPwd, newEmail.trim(), newPwd, newName.trim())
                            newEmail = ""; newName = ""; newPwd = ""
                        },
                        enabled = adminPwd.isNotEmpty() && newEmail.contains("@") && newPwd.length >= 8
                    ) { Text("创建账号") }

                    Spacer(Modifier.height(10.dp))
                    Text("用户列表（${state.users.size}）", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    state.users.forEach { u ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(u.email ?: "", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${u.name ?: ""}${if (u.isAdmin) " · 管理员" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                            if (!u.isAdmin) {
                                TextButton(
                                    onClick = { onDeleteUser(adminPwd, u.email ?: "") },
                                    enabled = adminPwd.isNotEmpty()
                                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
                            }
                        }
                    }
                }

                HorizontalDivider(Modifier.padding(vertical = 12.dp))
                OutlinedButton(onClick = onLogout) { Text("退出登录") }
                Spacer(Modifier.height(8.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        }
    )
}

@Composable
fun ImageDetailDialog(img: ImageItem, onDelete: () -> Unit, onSharePage: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(img.originName ?: img.name ?: "图片") },
        text = {
            Column {
                AsyncImage(
                    model = img.url,
                    contentDescription = img.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(240.dp)
                )
                Spacer(Modifier.height(12.dp))
                Text("直链：", style = MaterialTheme.typography.labelMedium)
                Text(
                    img.url ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = onSharePage) { Text("生成分享页链接（推荐）") }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, img.url ?: "")
                    }
                    context.startActivity(Intent.createChooser(send, "分享原图直链"))
                }) { Text("分享原图直链") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDelete) { Text("删除", color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}
