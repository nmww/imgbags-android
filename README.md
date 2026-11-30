# ImgBags Android

ImgBags 图床的安卓客户端。原生 Kotlin + Jetpack Compose，通过 GitHub Action 在线编译 APK。

## 功能

- **注册 / 登录**：对接 ImgBags 图床账号体系（邮箱 + 密码换 token）
- **图库浏览**：按空间（相册）分组查看图片，缩略图网格
- **拍照上传**：拍照后立即上传到图床（也可从相册选图上传）
- **单图直链分享**：一键复制/分享图片直链
- **图库打包分享**：生成相册分享页链接，分享给他人浏览器直接看图

## 后端

默认对接已部署实例：`https://sanxiabanban-imgbags.ms.show/app-api.php/`

后端接口契约见仓库 `imgbags` 的 `README.md`。

## 本地开发

```bash
# 需要 JDK 17 + Android SDK
./gradlew assembleDebug
```

## 在线编译（GitHub Action）

无需本地 Android 环境。推送到 GitHub 后自动编译：

1. 推送到 `main` 分支 → 触发 `Build APK` workflow
2. 编译产物（APK）作为 artifact 上传
3. 打 tag（`v*`）→ 自动创建 Release 并附上 APK

下载 APK 后传到手机安装即可（需允许「安装未知来源应用」）。

## 说明

- Release APK 使用 debug 签名（便于直接安装）；如需正式签名，在仓库配置 keystore 和 Secrets
- 拍照上传需要相机权限；相册选图在 Android 13+ 用系统照片选择器，无需存储权限
