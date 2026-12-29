# Smartisan Icon · 免费开源修改版说明

- **应用名**：Smartisan Icon（`com.oddstep.smartisaniconhub`）
- **当前版本**：1.2.36（versionCode 113）
- **安装包**：`SmartisanIconHub-1.2.36-coexist-35.apk`
- **基线**：用户提供的压缩包内原版 APK 1.2.19（`com.smartisan.iconhub`，versionCode 96）
- **下载**：[Releases v1.2.36](https://github.com/ODDSTEP/Smartisan-original-launcher/releases/tag/v1.2.36)
- **检查更新清单**：[`update.json`](../../update.json)

## 修改原则

1. **保留原版界面与交互**：应用列表、图标库、排行榜、我的、关于、应用图标页等均沿用原 APK 的资源、字体、颜色与布局；新增页面沿用既有卡片/顶栏/配色素材。
2. **只改本地客户端与自建后端**：不接触、不攻击原作者的服务器，不伪造服务端返回；登录/激活/付费墙/完整性校验仅做本地移除。
3. **图标来源替换**：不采用原作者仓库的图标，改用锤子官方图标库 `ODDSTEP/smartisan-icons-v2`（2245 枚，官方基线图标 + 目录/搜索/变体索引）。
4. **永久免费**：无登录、无激活码、无内购、无广告、无付费解锁。

## 主要改动

| 模块 | 说明 |
| --- | --- |
| 登录 / 激活 / 完整性校验 | 移除会员墙、激活码与客户端完整性强制校验；关于页去除 QQ 群/付费引导，改为永久开源、终身免费声明与作者「小驴面壁」/酷安主页 |
| 后端 | 迁移至腾讯云 CloudBase 云函数 `iconhub` + 兼容层 `/v1/*`（PostgreSQL/PostgREST）；仓库源码见 `cb/iconhub_new/`（本地开发目录） |
| 图标库 | `ODDSTEP/smartisan-icons-v2`；应用匹配按包名/应用名精确匹配并补充多品牌系统应用别名（28 项）；不采用的模糊关键词关联已从候选列表过滤 |
| 应用扫描 | `AppCache` 将已安装应用列表缓存到 `installed_apps_v1.json`，启动先展示缓存、再后台增量扫描新应用 |
| 图库候选 | 应用图标页「可选图标样式」只保留同包名/同应用名图标；图标详情页「候选样式」横列可原地切换并同步名称/包名/尺寸/来源/作者/选用状态；1.2.25 修复切换后候选栏消失并恢复原版选中框 |
| 图标加载 | 本地磁盘缓存（`online_icons_v2`）+ 内存 LruCache；多镜像（腾讯云静态托管优先、jsDelivr CDN 多节点、GitHub Raw、ghproxy、gh-proxy、gitmirror、statically、旧镜像兜底）并发竞速，超时 4s/6s，记住最快镜像；1.2.25 起 8 线程并行下载并自动重试失败项 |
| 匹配上下文 | `IconPick` 将当前应用、候选图标列表、当前选用与是否使用原图持久化到 `iconhub_match_ctx_v1`，页面/进程重建后自动恢复，修复列表消失 |
| 未适配应用 | 「未适配应用保留原图标（不套背景/不裁切）」强制开启并移除设置入口 |
| 打包导出 | 每个应用只打包当前选中的 1 枚图标；1.2.36 仅打包当前选用图标（不再附加备选分组/未适配原图），修复已有图标包识别与版本号 +1，新包可正常生成并安装；修复生成卡死、未适配应用打包路径、图标包识别刷新、筛选数量变 0、左右图标点击错位等 |
| 云端图标缓存 | `IconCache` 支持跳过已下载、`.part` 断点续传（Range）、200 回退整文件重下、连续失败退避、启动自动续传 |
| 日志记录 | 「我的 → 网络诊断」上方新增「日志记录」二级页：记录运行日志开关（默认开启）、打包分享日志（ZIP，选择邮箱时自动作为附件并填写预填的反馈邮箱） |
| 检查更新 | 「我的 → 检查更新」改为读取 `ODDSTEP/Smartisan-original-launcher` 的 GitHub Release 最新版本，并以 `update.json` 兜底；发现新版进入更新页跳转 GitHub 下载 |
| 云端互动 | 适配申请、支持、点赞、投稿新样式、反馈问题、日志上传免登录提交到自建云端；排行榜与支持人数读取云端统计；未适配应用申请不再要求激活会员 |
| 设备识别 | 每台设备生成匿名设备标识（系统标识不可逆摘要），随请求上报，用于区分不同设备的申请/点赞/投稿/反馈/日志；云端按设备计数并支持限制异常设备写入 |
| 后台与接口安全 | 后台改为独立登录页 + Cookie 会话 + 失败限流；写接口白名单、请求体上限、IP 频率限制；数据库撤销匿名权限并开启 RLS；预算告警与 QPS 限流 |
| 稳定性 | 修复 `o.p` 筛选切换、`o.f4` 关于页、图库点击、1.2.34 启动崩溃等 `VerifyError`；1.2.36 移除「我的」页绿色会员徽章，修复样式列表选中红框不同步、图标详情页底部按钮未同步「已设为」状态；升级 versionCode 至 113 |

## 新增代码（辅助类）

以下 Java 类在 `cb/iconpick/src/o/` 编写、以 `javac -source 8 -target 8` 编译后 `d8 --min-api 24` 生成 smali，放入 `decoded/smali/o/`：

- `RunLog`：运行日志初始化、设备信息、写入、打包 ZIP、分享 Intent，并上传日志到云端。
- `DeviceId`：生成稳定匿名设备标识与设备型号信息，供网络层与日志上传携带。
- 网络拦截器：在 App 的所有 API 请求上附加 `X-Iconhub-Device` 与 `X-Iconhub-Device-Info` 请求头。
- `LogShareProvider`：只读 ContentProvider，`authority=com.oddstep.smartisaniconhub.logprovider`，向分享目标提供缓存目录 `logshare/*.zip`。
- `LogActivity`：日志记录二级页面（开关 + 打包分享 + 当前日志统计）。
- `UpdateChecker`：GitHub Release / `update.json` 检查更新与版本比较。
- `UpdateActivity`：新版本信息与下载跳转页。
- `IconPick`（修改）：匹配上下文持久化、日志入口 `LogRow`、原有选用/恢复原图逻辑。
- `IconPickGalleryActivity`（重写）：可选样式列表、图标详情页（候选样式原地切换）、多镜像并发加载与磁盘缓存。
- `IconCache`（修改）：断点续传、已下载跳过、启动续传。
- `PackExt` / `PackPickerActivity`（修改）：本地图标包识别与适配完成刷新。
- `IconName`（修改）：双字/单字倒排索引与精确匹配，提升扫描匹配速度。

## 构建与签名

- 工具链：`apktool 2.9.3`（反编译/回编译）、Android SDK build-tools 34.0.0（`zipalign`、`apksigner`、`d8`）、`javac 8`、`baksmali 3.0.9`。
- 版本号位于 `decoded/apktool.yml`：`versionCode: 113`、`versionName: 1.2.36`。
- 本仓库不包含签名密钥；Release 中的 APK 为 `coexist` 系列签名（证书 SHA-256 指纹 `926859d2f4569b4335c6778d40b55108dd10c9ff0f776be4db9ac90bb89c17b0`），与 1.2.19 ~ 1.2.35 修改版一致。
- **覆盖安装**：已安装 1.2.19 ~ 1.2.35 修改版的设备可直接覆盖升级，无需卸载；原版 `com.smartisan.iconhub` 或其他签名版本需要先卸载再安装。

## 已知边界

- 原作者的投稿、审核、排行榜等依赖其服务器账号体系的功能，在本地移除登录后不再连接原服务器；本版本只保证本地图标库、适配、打包、图库浏览、日志、更新检查等离线/自建能力可用。
- 图标库仅含锤子官方基线图标（2245 枚），第三方应用的未收录图标会在应用页显示「图库未收录」，可通过本机图标包识别/自定义图标功能自行补充。
