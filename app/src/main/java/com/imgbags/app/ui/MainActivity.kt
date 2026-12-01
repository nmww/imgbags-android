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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/* ---------------- 统一视觉规范 ---------------- */
private object AppTheme {
    val Brand = Color(0xFF5B4AE0)          // 品牌紫
    val BrandDark = Color(0xFF4636C4)
    val BrandSoft = Color(0xFFEEEAFE)      // 浅紫底
    val Success = Color(0xFF2E9E63)
    val Danger = Color(0xFFD9483B)
    val CardShape = RoundedCornerShape(14.dp)
    val ChipShape = RoundedCornerShape(20.dp)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = AppTheme.Brand,
                    onPrimary = Color.White,
                    primaryContainer = AppTheme.BrandSoft,
                    onPrimaryContainer = AppTheme.BrandDark,
                    secondary = AppTheme.BrandDark,
                    surface = Color(0xFFFFFFFF),
                    surfaceVariant = Color(0xFFF4F2FB),
                    background = Color(0xFFF7F6FB),
                    error = AppTheme.Danger
                ),
                typography = Typography(
                    titleLarge = Typography().titleLarge.copy(fontWeight = FontWeight.Bold),
                    titleMedium = Typography().titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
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

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // 品牌 Logo
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = AppTheme.Brand,
                shadowElevation = 8.dp,
                modifier = Modifier.size(80.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Filled.CloudQueue,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("ImgBags", style = MaterialTheme.typography.headlineLarge, color = AppTheme.Brand)
            Spacer(Modifier.height(4.dp))
            Text("私有云图床 · 随时备份你的照片", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(32.dp))

            Card(
                shape = AppTheme.CardShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp)) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("邮箱") },
                        leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                        singleLine = true,
                        shape = AppTheme.ChipShape,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        singleLine = true,
                        shape = AppTheme.ChipShape,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { remember = !remember },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = remember, onCheckedChange = { remember = it })
                        Text("记住账号密码", style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { viewModel.login(email.trim(), password, remember) },
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = AppTheme.ChipShape,
                        enabled = !state.loading
                    ) {
                        if (state.loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (state.loading) "登录中..." else "登录")
                    }
                    state.error?.let {
                        Spacer(Modifier.height(12.dp))
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(
                "没有账号？请联系管理员在 App 内分配，或网页端注册。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center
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
                    title = {
                        Column {
                            Text(
                                state.currentSpace?.name ?: "全部图片",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                "${state.totalImages} 张图片 · ${state.spaces.size} 个空间",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    actions = {
                        IconButton(onClick = {
                            viewModel.resetShare()
                            imageShareMode = false
                            showShare = true
                        }) {
                            Icon(Icons.Filled.Share, contentDescription = "分享图库", tint = AppTheme.Brand)
                        }
                        IconButton(onClick = {
                            viewModel.refreshSyncStatus()
                            showAdmin = true
                        }) {
                            Icon(Icons.Filled.Settings, contentDescription = "设置", tint = AppTheme.Brand)
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                FloatingActionButton(
                    onClick = { showCreateSpace = true },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = AppTheme.Brand,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "新建空间")
                }
                Spacer(Modifier.height(12.dp))
                FloatingActionButton(
                    onClick = onTakePhoto,
                    containerColor = AppTheme.Brand,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Icon(Icons.Filled.PhotoCamera, contentDescription = "拍照上传")
                }
            }
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            SpaceBar(spaces = state.spaces, current = state.currentSpace,
                totalImages = state.totalImages, onSelect = {
                viewModel.selectSpace(it)
            }, onLongPressSpace = { sp ->
                showDeleteSpaceConfirm = sp
            })

            // 统计概览条：总图片 / 空间数 / 当前空间
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChip(icon = Icons.Filled.PhotoLibrary, value = "${state.totalImages}", label = "总图片",
                    modifier = Modifier.weight(1f))
                StatChip(icon = Icons.Filled.Folder, value = "${state.spaces.size}", label = "空间",
                    modifier = Modifier.weight(1f))
                val currentCount = state.currentSpace?.imageNum
                StatChip(icon = Icons.Filled.Photo, value = "${currentCount ?: state.totalImages}",
                    label = if (currentCount != null) "当前空间" else "全部",
                    modifier = Modifier.weight(1f))
            }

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

            // 上传操作区：图标在上、文字在下，避免窄屏文字竖排折行
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                UploadActionButton(
                    icon = Icons.Filled.AddPhotoAlternate,
                    label = "单张上传",
                    filled = false,
                    modifier = Modifier.weight(1f)
                ) {
                    pickImageLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                UploadActionButton(
                    icon = Icons.Filled.PhotoLibrary,
                    label = "批量多选",
                    filled = true,
                    modifier = Modifier.weight(1f)
                ) {
                    pickMultipleLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
                UploadActionButton(
                    icon = Icons.Filled.FolderOpen,
                    label = "整个文件夹",
                    filled = false,
                    modifier = Modifier.weight(1f)
                ) {
                    Toast.makeText(context, "在文件管理器里选好文件夹后，点底部「使用此文件夹」", Toast.LENGTH_LONG).show()
                    pickFolderLauncher.launch(null)
                }
            }

            if (state.loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = AppTheme.Brand)
                        Spacer(Modifier.height(12.dp))
                        Text("正在加载图片...", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline)
                    }
                }
            } else if (state.images.isEmpty()) {
                // 空状态引导
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(32.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = AppTheme.BrandSoft,
                            modifier = Modifier.size(88.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.PhotoAlbum, contentDescription = null,
                                    tint = AppTheme.Brand, modifier = Modifier.size(44.dp))
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            if (state.currentSpace == null) "还没有图片" else "这个空间还是空的",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "点上面的「单张上传 / 批量多选 / 整个文件夹」\n把照片备份到你的私有云图床",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 108.dp),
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

/** 统计小卡片：图标 + 数字 + 标签 */
@Composable
private fun StatChip(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    Surface(
        shape = AppTheme.CardShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = AppTheme.Brand, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleMedium, color = AppTheme.BrandDark)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

/** 上传操作按钮：图标在上、文字在下，窄屏也不会折行 */
@Composable
private fun UploadActionButton(
    icon: ImageVector,
    label: String,
    filled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val content: @Composable ColumnScope.() -> Unit = {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            softWrap = false
        )
    }
    if (filled) {
        Button(
            onClick = onClick,
            modifier = modifier.height(74.dp),
            shape = AppTheme.CardShape,
            contentPadding = PaddingValues(vertical = 10.dp)
        ) { Column(horizontalAlignment = Alignment.CenterHorizontally, content = content) }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = modifier.height(74.dp),
            shape = AppTheme.CardShape,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = AppTheme.Brand),
            border = BorderStroke(1.dp, AppTheme.Brand.copy(alpha = 0.45f)),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) { Column(horizontalAlignment = Alignment.CenterHorizontally, content = content) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpaceBar(spaces: List<Space>, current: Space?, totalImages: Int = 0,
             onSelect: (Space?) -> Unit, onLongPressSpace: (Space) -> Unit = {}) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(androidx.compose.foundation.rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = current == null,
            onClick = { onSelect(null) },
            label = { Text("全部 · $totalImages") },
            shape = AppTheme.ChipShape
        )
        spaces.forEach { sp ->
            // 注意：FilterChip 自带 clickable，onClick 必须在此处设置。
            FilterChip(
                selected = current?.spaceId == sp.spaceId,
                onClick = { onSelect(sp) },
                label = { Text("${sp.name} · ${sp.imageNum ?: 0}") },
                shape = AppTheme.ChipShape,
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
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = AppTheme.CardShape,
        border = if (selected) BorderStroke(3.dp, AppTheme.Brand) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box {
            AsyncImage(
                model = img.thumbnailUrl ?: img.url,
                contentDescription = img.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.aspectRatio(1f).fillMaxWidth()
            )
            if (selected) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = AppTheme.Brand,
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Check, contentDescription = "已选中",
                            tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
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
                        Surface(
                            shape = AppTheme.CardShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clickable { onMove(sp.spaceId) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Folder, contentDescription = null, tint = AppTheme.Brand)
                                Spacer(Modifier.width(12.dp))
                                Text(sp.name, modifier = Modifier.weight(1f))
                                Badge { Text("${sp.imageNum ?: 0} 张") }
                            }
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
                    Spacer(Modifier.height(14.dp))
                    // 链接展示卡片
                    Surface(
                        shape = AppTheme.CardShape,
                        color = AppTheme.BrandSoft,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(if (imageMode) "图片分享链接" else "相册分享链接",
                                style = MaterialTheme.typography.labelMedium, color = AppTheme.Brand)
                            Spacer(Modifier.height(4.dp))
                            Text(shareUrl, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    // 纵向按钮，每个占满宽度，避免文字竖排
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(shareUrl))
                                Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(), shape = AppTheme.ChipShape
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("复制链接")
                        }
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(shareUrl)))
                                } catch (e: Exception) {
                                    Toast.makeText(context, "没有可用的浏览器", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth(), shape = AppTheme.ChipShape
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("在浏览器打开")
                        }
                        OutlinedButton(
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareUrl)
                                }
                                context.startActivity(Intent.createChooser(send, "分享图库"))
                            },
                            modifier = Modifier.fillMaxWidth(), shape = AppTheme.ChipShape
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("通过其他应用分享")
                        }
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
/** 设置页分组标题：图标 + 标题 */
@Composable
private fun SettingsSection(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Surface(shape = RoundedCornerShape(8.dp), color = AppTheme.BrandSoft, modifier = Modifier.size(28.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = AppTheme.Brand, modifier = Modifier.size(16.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = AppTheme.BrandDark)
    }
    Spacer(Modifier.height(8.dp))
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
                Surface(shape = AppTheme.ChipShape, color = AppTheme.BrandSoft, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.AccountCircle, contentDescription = null, tint = AppTheme.Brand)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("当前账号", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            Text(state.email, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))

                /* ------------------------- 服务器地址 ------------------------- */
                SettingsSection(Icons.Filled.Cloud, "服务器地址")
                OutlinedTextField(
                    value = baseUrlInput,
                    onValueChange = { baseUrlInput = it },
                    label = { Text("站点地址") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onUpdateBaseUrl(baseUrlInput) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppTheme.ChipShape
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("保存地址")
                }

                HorizontalDivider(Modifier.padding(vertical = 12.dp))

                /* ------------------------- 默认上传空间 ------------------------- */
                SettingsSection(Icons.Filled.Folder, "默认上传空间")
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
                SettingsSection(Icons.Filled.Timer, "分享链接有效期")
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
                SettingsSection(Icons.Filled.Visibility, "新上传图片默认可见性")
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
                SettingsSection(Icons.Filled.Sync, "相册自动同步")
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
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onSyncNow,
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppTheme.ChipShape
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("立即同步一次")
                }
                Spacer(Modifier.height(6.dp))
                Surface(shape = AppTheme.CardShape, color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.History, contentDescription = null, tint = AppTheme.Brand,
                            modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("上次同步：${state.lastSyncResult}", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (state.isAdmin) {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    /* ------------------------- 管理员 ------------------------- */
                    SettingsSection(Icons.Filled.AdminPanelSettings, "管理员 · 账号分配")
                    OutlinedTextField(
                        value = adminPwd,
                        onValueChange = { adminPwd = it },
                        label = { Text("管理员密码") },
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(
                        onClick = { onLoadUsers(adminPwd) },
                        enabled = adminPwd.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppTheme.ChipShape
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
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
                        enabled = adminPwd.isNotEmpty() && newEmail.contains("@") && newPwd.length >= 8,
                        modifier = Modifier.fillMaxWidth(),
                        shape = AppTheme.ChipShape
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("创建账号")
                    }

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
                OutlinedButton(
                    onClick = onLogout,
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppTheme.ChipShape,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AppTheme.Danger),
                    border = BorderStroke(1.dp, AppTheme.Danger.copy(alpha = 0.5f))
                ) {
                    Icon(Icons.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("退出登录")
                }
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
        title = { Text(img.originName ?: img.name ?: "图片", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column {
                Surface(
                    shape = AppTheme.CardShape,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AsyncImage(
                        model = img.thumbnailUrl ?: img.url,
                        contentDescription = img.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                    )
                }
                Spacer(Modifier.height(14.dp))
                // 图片信息
                img.width?.let { w ->
                    img.height?.let { h ->
                        Text("尺寸 ${w.toInt()} × ${h.toInt()}",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        Spacer(Modifier.height(6.dp))
                    }
                }
                Text("直链：", style = MaterialTheme.typography.labelMedium)
                Text(
                    img.url ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onSharePage,
                    modifier = Modifier.fillMaxWidth(),
                    shape = AppTheme.ChipShape
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("生成分享页链接（推荐）")
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, img.url ?: "")
                        }
                        context.startActivity(Intent.createChooser(send, "分享原图直链"))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("分享原图直链") }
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
