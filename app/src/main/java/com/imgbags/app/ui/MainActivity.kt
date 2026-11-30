package com.imgbags.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.imgbags.app.network.ImageItem
import com.imgbags.app.network.Space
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
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val context = LocalContext.current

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
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { viewModel.login(email, password) },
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
                "没有账号？请先在网页端注册，或联系管理员创建。",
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
    var selectedImage by remember { mutableStateOf<ImageItem?>(null) }
    var showImageDialog by remember { mutableStateOf(false) }

    // 拍照临时文件
    var cameraFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        if (success) {
            cameraFile?.let { f ->
                viewModel.uploadFile(f.absolutePath)
            }
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let {
            // 复制到缓存再上传（避免 ContentResolver 流读取复杂化）
            val cacheDir = File(context.cacheDir, "upload")
            cacheDir.mkdirs()
            val out = File(cacheDir, "img_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(it)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            viewModel.uploadFile(out.absolutePath)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            // 启动拍照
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.currentSpace?.name ?: "全部图片") },
                actions = {
                    IconButton(onClick = { showShare = true }) {
                        Icon(Icons.Filled.Share, contentDescription = "分享")
                    }
                    IconButton(onClick = { viewModel.logout() }) {
                        Icon(Icons.Filled.Logout, contentDescription = "退出")
                    }
                }
            )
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
            // 空间横向列表
            SpaceBar(spaces = state.spaces, current = state.currentSpace, onSelect = {
                viewModel.selectSpace(it)
            })
            // 上传按钮
            OutlinedButton(
                onClick = { pickImageLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            ) {
                Icon(Icons.Filled.Upload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("从相册选择图片上传")
            }

            // 图库网格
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
                            onClick = {
                                selectedImage = img
                                showImageDialog = true
                            }
                        )
                    }
                }
            }
        }
    }

    // 提示消息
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

    // 新建空间对话框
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

    // 分享对话框
    if (showShare) {
        val space = state.currentSpace
        ShareDialog(
            space = space,
            shareUrl = state.shareUrl,
            onCreate = { space?.let { viewModel.createShare(it.spaceId) } },
            onDismiss = { showShare = false; viewModel.clearMessage() }
        )
    }

    // 图片详情对话框
    if (showImageDialog && selectedImage != null) {
        ImageDetailDialog(
            img = selectedImage!!,
            onDelete = {
                viewModel.deleteImages(listOf(selectedImage!!.key))
                showImageDialog = false
            },
            onDismiss = { showImageDialog = false }
        )
    }
}

@Composable
fun SpaceBar(spaces: List<Space>, current: Space?, onSelect: (Space?) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = current == null,
            onClick = { onSelect(null) },
            label = { Text("全部") }
        )
        spaces.forEach { sp ->
            FilterChip(
                selected = current?.spaceId == sp.spaceId,
                onClick = { onSelect(sp) },
                label = { Text(sp.name) }
            )
        }
    }
}

@Composable
fun ImageCard(img: ImageItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .padding(4.dp)
            .fillMaxWidth(),
        onClick = onClick
    ) {
        AsyncImage(
            model = img.thumbnailUrl ?: img.url,
            contentDescription = img.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .aspectRatio(1f)
                .fillMaxWidth()
        )
    }
}

@Composable
fun ShareDialog(space: Space?, shareUrl: String?, onCreate: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("分享图库") },
        text = {
            Column {
                if (space == null) {
                    Text("请先选择一个空间再分享")
                } else {
                    Text("将分享「${space.name}」的全部图片")
                    if (shareUrl != null) {
                        Spacer(Modifier.height(12.dp))
                        Text("分享链接：", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(shareUrl, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = {
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareUrl)
                            }
                            context.startActivity(Intent.createChooser(send, "分享图库"))
                        }) { Text("通过其它应用分享") }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onCreate) { Text("生成分享链接") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}

@Composable
fun ImageDetailDialog(img: ImageItem, onDelete: () -> Unit, onDismiss: () -> Unit) {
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
                Button(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, img.url ?: "")
                    }
                    context.startActivity(Intent.createChooser(send, "分享图片链接"))
                }) { Text("分享链接") }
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
