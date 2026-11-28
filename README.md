# Photo Notes (Android)

一个极简的 Android 照片笔记应用原始代码。

## 功能
- 启动后请求相机权限，并进入相机界面
- 连续拍摄多张照片，点击“完成”进入编辑
- 每条笔记包含多张照片、一段文字和可选 Tags
- 本地保存照片和笔记数据
- 历史页按时间倒序显示三列照片墙，只显示每条笔记的第一张照片
- 点击封面查看该条笔记的全部照片、文字和 Tags
- 删除笔记

## 使用方式
1. 安装 Android Studio（建议使用支持 Android Gradle Plugin 8.7.3 的版本）。
2. 解压项目，在 Android Studio 中打开 `PhotoNotesAndroid` 文件夹。
3. 等待 Gradle Sync 完成。
4. 使用 Android 手机开启开发者选项和 USB 调试，连接电脑；或使用 Android 模拟器（需要有虚拟摄像头）。
5. 点击 Run。

也可以在 Android Studio 中选择 **Build > Build Bundle(s) / APK(s) > Build APK(s)** 生成 APK。

## 技术说明
- Kotlin + Jetpack Compose
- CameraX
- Coil 图片加载
- 笔记 JSON 和照片均保存在应用私有目录，不上传云端
- 删除应用或清除应用数据会删除本地笔记和照片；请自行备份

## 当前版本的简化点
- Tags 通过逗号分隔输入
- 暂不支持编辑已保存笔记、从系统相册导入照片、云同步或跨设备备份
- “完成”后可编辑文字和 Tags；“返回拍摄”会保留本次拍摄的照片
- 相机权限被拒绝时，需要到系统设置中重新授权
