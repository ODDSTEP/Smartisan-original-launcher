# 检查更新与发布流程

## App 侧实现

入口：`我的 → 检查更新`（`o.uW` 中 `i=9` 的点击回调 → `o.ob` → `o.UpdateChecker.check(Context)`）。

`UpdateChecker` 依次尝试：

1. `GET https://api.github.com/repos/ODDSTEP/Smartisan-original-launcher/releases/latest`
   - 读取 `tag_name`（去掉前缀 `v`）、`body`、`html_url`；
   - 在 `assets[]` 中挑选 `.apk`，优先文件名包含 `smartisaniconhub` 的资产。
2. 若 GitHub API 不可用（被墙、限流、非 200），回退读取仓库根目录 `update.json`：
   - `https://raw.githubusercontent.com/ODDSTEP/Smartisan-original-launcher/main/update.json`
   - `https://cdn.jsdelivr.net/gh/ODDSTEP/Smartisan-original-launcher@main/update.json`
   - `https://ghproxy.net/https://raw.githubusercontent.com/ODDSTEP/Smartisan-original-launcher/main/update.json`
   - `https://gh-proxy.com/https://raw.githubusercontent.com/ODDSTEP/Smartisan-original-launcher/main/update.json`

版本按数字段逐段比较（`1.2.24 > 1.2.23`）：

- `latest <= current`：Toast「当前已是最新版本 v当前版本」；
- `latest > current`：打开 `UpdateActivity`，展示版本号、更新说明，点击「立即下载更新」用浏览器打开下载地址（asset 的 `browser_download_url`/`downloadUrl`）；
- 全部失败：Toast「检查更新失败，请检查网络（详情已写入运行日志）」，详细错误写入 `RunLog`（Tag `Update`）。

## update.json 格式

```json
{
  "versionName": "1.2.24",
  "versionCode": 101,
  "sha256": "4f341115584e86e1b7cb374223ec2eeec3a6b99e8c2cef6dcf75639b02bda5af",
  "downloadUrl": "https://github.com/ODDSTEP/Smartisan-original-launcher/releases/download/v1.2.24/SmartisanIconHub-1.2.24-coexist-23.apk",
  "pageUrl": "https://github.com/ODDSTEP/Smartisan-original-launcher/releases/tag/v1.2.24",
  "notes": "更新说明（支持换行）"
}
```

## 发布新版本步骤

1. 修改 `decoded/apktool.yml` 的 `versionCode`（+1）与 `versionName`（按语义化版本递增）。
2. 修改 `decoded/smali/o/uW.smali` 中检查更新的兜底版本字符串（以及 `D9`、`wO`、`Q5`、`Ji`、`si` 中的版本号/UA 字符串）。
3. 用 `apktool b` 构建，`zipalign` + `apksigner` 签名，产物命名 `SmartisanIconHub-<versionName>-coexist-<序号>.apk`。
4. 在 GitHub 本仓库创建 Release，tag 为 `v<versionName>`，上传 APK 资产。
5. 更新根目录 `update.json`（版本号、versionCode、APK 的 `sha256`、asset URL、pageUrl、notes）并提交到 `main`。
6. 可选：更新 `docs/free-app/CHANGELOG.md` 与数据可视化仓库 `Smartisan-original-launcher-dev-stats`。
