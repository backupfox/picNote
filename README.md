# Photo Notes (Android)

一个极简的 Android 照片笔记应用。

## 功能
- 启动后进入相机，连续拍摄多张照片，点击“完成”后编辑并保存
- 每条笔记包含多张照片、一段文字、多个独立 Tag 和创建时间
- 照片与笔记数据保存在本地，不需要服务器
- 历史页按时间倒序显示三列照片墙，每条笔记只显示第一张照片
- 点击封面查看全部照片、文字和 Tags
- 保存后可以重新编辑文字和 Tags，保留原笔记 ID 和创建时间
- Tag 独立保存；点击历史页或详情页的 Tag，可查看该 Tag 下的全部笔记
- 可搜索笔记文字和 Tag
- 支持删除笔记
- 支持批量导出全部笔记和照片为 ZIP 备份文件
- 支持从 ZIP 备份批量导入；采用合并方式，重复笔记 ID 自动跳过，不覆盖现有笔记
- 已加入 Photo Notes 专属自适应应用图标
- 相机、编辑、历史和详情页顶部控件避开状态栏，并扩大点击区域

## 批量导入与导出
- 在历史页顶部点击向下箭头图标，可将全部笔记、Tags 和照片导出为一个 `.zip` 备份文件；系统会让你选择保存位置。
- 点击向上箭头图标，可选择之前导出的 ZIP 文件进行批量导入。
- 导入采用合并策略：现有笔记不会被清空；重复的笔记 ID 会跳过；导入照片会使用新的本地文件名，避免覆盖现有照片。
- 建议定期导出 ZIP，并将备份保存到手机以外的位置。导入只支持本应用生成的 ZIP 备份格式。

## 在 Android Studio 中运行
1. 安装 Android Studio（建议使用支持 Android Gradle Plugin 8.7.3 的版本）。
2. 解压项目，在 Android Studio 中打开 `PhotoNotesAndroid` 文件夹。
3. 等待 Gradle Sync 完成。
4. 使用 Android 手机开启开发者选项和 USB 调试，连接电脑；或使用带摄像头的模拟器。
5. 点击 Run。

也可以在 Android Studio 中选择 **Build > Build Bundle(s) / APK(s) > Build APK(s)** 生成 Debug APK。

## 通过 GitHub Actions 自动生成 APK
项目包含 `.github/workflows/build-apk.yml`：
1. 在 GitHub 创建一个仓库。
2. 将项目全部文件上传，特别注意包含隐藏目录 `.github`。
3. 打开仓库的 **Actions** 页面，启用 Actions（如果 GitHub 提示）。
4. 选择 **Build Android APK**，点击 **Run workflow**。以后推送到 `main` 或 `master` 分支也会自动构建。
5. 构建成功后打开该次运行记录，在 **Artifacts** 下载 `PhotoNotes-debug-apk`。
6. 解压后得到 `app-debug.apk`，传到 Android 手机上安装。

注意：此配置只负责云端自动构建；APK 要在 GitHub Actions 成功运行后才会生成。当前产物是 Debug APK，适合测试和个人安装，不是 Google Play 发布签名包。Artifact 默认保留 14 天。

## 技术说明
- Kotlin + Jetpack Compose + Material 3
- CameraX
- Coil 图片加载
- 笔记 JSON 和照片保存在应用私有目录
- 不上传云端；卸载应用或清除应用数据会删除本地笔记和照片，请自行备份

## 数据兼容
笔记的 Tags 在 JSON 中以字符串数组保存。原有版本已经使用数组格式，因此升级后原有笔记数据可以继续读取；旧笔记也可以直接编辑并补充多个 Tag。
