# GitHub 免费发布与更新

当前 APK 已使用固定的本地发布证书签名。Android 所说的“签名”是发布者身份校验，不是加密。后续版本必须使用同一份 `release.p12`，否则无法覆盖安装。

## 首次发布前

1. 在 GitHub 新建一个名为 `hongguo-auto-swipe` 的私有或公开仓库。
2. 将项目上传到仓库，`.signing` 目录不要上传。
3. 在仓库的 Settings、Secrets and variables、Actions 中新增以下两个 Secret。
4. `RELEASE_KEYSTORE_BASE64` 填写 `release.p12` 的 Base64 内容。
5. `RELEASE_STORE_PASSWORD` 填写 `.signing/password` 的内容。
6. `RELEASE_KEY_PASSWORD` 使用相同密码。

## 发布新版本

修改 `app/build.gradle` 中的 `versionCode` 和 `versionName`，同步修改 `update.json`，提交一个 `v1.6` 格式的 Git 标签。GitHub Actions 会构建签名 APK 并发布到 Releases。

`update.json` 中的 `downloadUrl` 需要替换成实际仓库地址。拿到仓库链接后，可以把这个地址固定下来供后续版本使用。
