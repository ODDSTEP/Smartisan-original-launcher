# Smartisan Icon Hub 开发铁律与理解记忆

> 用途：本文件是本项目的长期约束与「错题本」。每次改代码、出包、同步 GitHub / 文档之前先读；每犯一次新错误，立即补充到第七节。
> 最后更新：2027-01-02（对应 App **v1.3.5 / versionCode 146**；独立图标包「Smartisan图标包·5198枚」v1.0.6 / versionCode 6）

---

## 一、先把对象分清（最高优先级，本项目一半的错都出在这里）

项目里有 **三个完全不同的东西**，用户说「图标包」时可能指其中任意一个，动手前必须先对号：

| 称呼 | 实际对象 | 位置 | 谁改 |
| --- | --- | --- | --- |
| **App / 开源 App / 咱们的软件** | 魔改版 Smartisan Icon Hub（包名 `com.oddstep.smartisaniconhub`） | 工程 `decoded/` + `cb/`，产物 `<发布目录>/SmartisanIconHub-1.2.xx-coexist-xx.apk` | 用户点名改 App 才改 |
| **图标包 App / 锤子图标** | App 内离线生成的图标包（包名 `com.oddstep.smartisaniconhub.iconpack`，应用名「锤子图标」） | `LocalPack.java` / `PackInstall.java` / `JK.smali` | 属于 App 功能 |
| **「Smartisan图标包·5198枚」** | 独立超大图标包 APK（5198 枚锤子图标，源自图标仓库） | 构建目录 `/tmp/pack104/`（apktool 解码自 v1.0.3），产物 `<发布目录>/Smartisan-IconPack-5198-v1.0.5.apk` | 用户说「超大图标包 / 5198 枚」才改 |
| 第三方已安装图标包 | 手机里装的 Nova/Lawnchair 等图标包，App 读取其 `appfilter.xml` | 运行时读取，不是我们的产物 | 只读取 |

**铁律 1：用户提到「图标包 / 超大图标包 / 5198 枚 / 同包名图标优先第 1 个」时，先判断是上表哪一个，不得把对独立图标包的要求直接改到 App 的匹配逻辑上。**（2026-12-29 10:50 原话被误读成改 App，导致 v1.2.29–v1.2.41 多轮「图标显示不全」争议，详见第三节。）

**铁律 2：用户原话按字面执行；不确定就先问，绝不凭「我以为」补全需求。**

---

## 二、UI 与素材铁律

1. **禁止自造页面、弹窗、列表样式、按钮样式。** 功能尽量改在 App 原有页面/组件/回调上；原页面已有的详情页、候选样式列表、卡片、顶栏、按钮、配色、间距、图标资源一律复用。用户多次因自造 UI 发火（「这他妈是什么 UI」「你的支持开发者页面是什么傻逼玩意」）。
2. **参考母版必须有明确边界。** 用户说「参考母版某处」只改被点名那一处；没点名的页面、样式、逻辑、资源一律不动。用户原话：「注意！我哪些地方要你参考母版软件，你就参考哪些地方，不要把无关的地方给改了！」
3. **新 Activity / 新弹窗不是默认选项。** 原页面不够用时先扩展现有组件；确实要新增必须说明为什么不能复用。
4. 停用/删除自造入口后，必须验证原生导航链路真正可达（v1.2.37 停用自造详情页后恢复原生详情页）。
5. 删除或修改任何产物前想清楚：用户可能随时要求「还原上一步」。未经命令不得删除 `<发布目录>` 里的旧包（v1.2.24 曾因擅自删包被要求恢复）。

---

## 三、专项审计：因误解「同包名优先第 1 个」而对 App 做的改动及处置

**起因**：2026-12-29 10:50 用户原话——
> 「然后你新做的那个超大图标包，很多图标都无法关联到我的本地应用……我知道图标包里有很多同包名的图标，这类图标优先选择第1个。」

这句话说的是 **「Smartisan图标包·5198枚」的 appfilter**（同包名多枚图标只保留第 1 个、补全跨品牌别名），不是说 App 的候选列表。但当时被理解成改 App，从 v1.2.29 起陆续加了以下逻辑，造成「手机里安装的图标包图标显示不全」「相机/便签等系统应用没有图标」「计算器底下冒出一堆计算器」「相册里一堆相机」等投诉。

### 3.1 当时对 App 改了什么、影响是什么、现在状态

| # | 改动 | 性质 | 负面影响 | 处置 |
| --- | --- | --- | --- | --- |
| 1 | `PackStore.buildIndex`：同一图标包为同包名提供多枚图标时只保留第 1 个（`packPkgsSeen.contains(appPkg) continue`） | **纯负面（根因）** | 图标包同包名其余图标永远进不了候选，用户看到「图标不全」 | v1.2.42 已恢复全部保留 |
| 2 | `PackStore.appendCandidates`/`buildStyles`/`PackExt.extras`/`mergeIcons`：目录已有同包名图标时**跳过**本机图标包图标，或只补 1 个 | **纯负面（根因）** | 目录有图标的系统应用完全看不到本机图标包里的图标（相机、便签等） | v1.2.42 已改为始终并入全部本机图标包候选 |
| 3 | 新增 `PackStore.guessLabel/catalogLabel/loadCatalogNames` 标签推断，把目录中文名/关键字写进 `e.label` 并建 `byLabel` | 半负面 | 本意是给系统应用按名称找图标（用户 12-28 12:55 确实要求过「按名称获取已适配图标」），但 `guessLabel` 用 `contains` 子串匹配过于宽泛（`profiles` 会命中 `files`、`paypal` 会命中 `pay`），可能把无关包名标成「钱包/文件管理/应用商店」，进而污染按名匹配 | v1.2.44 已把 `guessLabel` 改为按分隔符切词后整词匹配；`forLabel` 回退仅接受「同名且未绑定其他包名」的图标，风险已收敛 |
| 4 | `IconName` 新增按名称相似度推荐（`relatedList` / bigram 相似度） | **纯负面** | 「QQ → QQ阅读/懒人听书」「计算器 → 计算管家」「相册 → 一堆相机」 | v1.2.37 已禁用相似度（`relatedList` 恒返回空）；`exactMatches` 只保留精确同名 + 语义别名表 |
| 5 | 名称精确回退只允许系统包名（`isSystemPkg` 限制） | **负面** | vivo 改名/改版包、渠道服游戏等非系统包名无法按名关联 | v1.2.43 已去掉限制，任何包名在包名未命中时都按精确同名/别名回退 |
| 6 | `uj.a(pkg)` 目录查不到时直接空结果，不认改版/共存包名 | 负面 | `com.xxx.mod`、`com.smartisan.notes.mod` 等找不到图标 | v1.2.42 `PackStore.forPackage`/`sameAppIcon` 加 `aliasPackage` 回退；`uj.a` smali 同步加别名回退 |
| 7 | 图标包 appfilter 层面（独立产物，不在 App） | 正确需求 | — | 见第五节 5.4，5198 包 v1.0.3 已按「同基础包名只留第 1 个」+ 别名补全重写 |

### 3.2 结论

- App 侧导致「图标显示不全」的直接根因是 **#1 和 #2**（v1.2.42 已修）、**#6**（v1.2.42 已修）、**#5**（v1.2.43 已修）、**#4**（v1.2.37 已修）；**#3** 的潜在误标风险由 v1.2.44 的整词匹配收口。
- 独立产物「Smartisan图标包·5198枚」之前确实没改，本轮 v1.0.3 已改：appfilter 由 5215 条整理为 **4797 条**，同基础包名（`xxx_2`/`xxx_3`…）只保留第 1 个，并按 `catalog.json` 与手工表补齐 vivo/BBK 等跨品牌别名。
- 保留的有意行为（不是 bug，不要再"回退"）：
  - App 会展示本机已启用图标包为同包名提供的**全部**图标（用户要的是「同包名多图标都要显示」，同名不同包不混入）；
  - 精确同名/语义别名按应用名关联（用户明确要求渠道服与系统应用按名称匹配）；绝不按相似度推荐；
  - 图标包**只含用户主动更换过图标的应用**，默认图标应用不写入（v1.2.45 最终口径；早前的 `appendUnadapted` 已移除）。

---

## 四、图标匹配与数据铁律（现行有效）

1. **主匹配只认同包名**（含 `aliasPackage`：去掉 `.mod/.coexist/.clone/.modded/.modified` 后缀回退原包名）。
2. **系统应用 / 跨品牌应用**：应用名 → `catalog.json`（`pkg:` 映射与 `com_android_` drawable 名）→ 同包名图标。规范包名必须与图标目录数据一致（例如联系人 `com.android.contacts` 不能放进「电话」条目，v1.2.37 已交换修正 `c1.smali`）。
3. **按名称回退只允许精确同名或 `IconName.ALIASES` 语义别名**（原子笔记/便签→notes、图库/相册→gallery 等），禁止相似度、包含关系、二字/单字匹配。
4. **候选样式列表** = 原生目录同包名图标 + 本机全部已启用图标包的该包名图标（全部，不只第 1 个）+ 云端同包名作品 + 当前选用自定义图标（置顶）。按名回退的图标包条目仅接受同名且未绑定其他包名的。
5. 修改 `catalog.json / search-index.json / release.json` 后必须核对包名归属，并推送 `ODDSTEP/smartisan-icons-v2`。
6. 匹配逻辑/缓存变更必须升级缓存版本（`installed_apps_v2.json`、`iconhub_match_ctx_v3` 等），避免旧结果残留。

---

## 五、图标包铁律

### 5.1 App 内生成的图标包（「锤子图标」）

1. 包名 `com.oddstep.smartisaniconhub.iconpack`，应用名「锤子图标」；与母版 App 生成的包名 `com.smartisan.iconhub.generated` 共存。旧包名遗留仅在签名与新包一致时才清理（`PackInstall.cleanupLegacyIfOurs`）。
2. 只打包：本机已安装应用中「当前选用非原图标」的应用，每个应用 1 枚当前选用图标；未选图标/未安装/原图标不打。
3. **未适配应用保持原样**：`appendUnadapted` 必须开启，把未适配应用原图（`__original__` / placeholder）一起写入，避免桌面对未收录应用统一裁切/染色。用户 12-28 19:13 明确要求，属强制行为，不要因为「省体积」删掉。
4. 生成过程**离线可用**：只读本地状态与本地缓存图标（`LocalIconStore` 私有目录、`files/online_icons_v2/<id>.img`）；不依赖目录同步/网络。
5. 卸载原图标包后仍能显示与打包：选用 `local-` 图标时 `LocalIconStore.capture` 静默保存到 `files/picked_icons/<id>.png`；旧包映射从 `pending` 文件或目录里较新的 `com.smartisan.iconhub.generated-<ver>.apk` 的 `appfilter.xml` 恢复。
6. 版本号 = max(已安装图标包 versionCode, 已生成历史最大版本) + 1；签名沿用 App 本地 AndroidKeyStore 的 `generated-icon-pack` 密钥（`JK.b()`）。
7. 安装：若旧包签名不一致，`PackInstall` 先 `uninstall(PKG)` 并保存 pending，轮询等包消失后自动续装；`STATUS_PENDING_USER_ACTION(-1)` 交回原生接收器。**不要**再出现静默失败。
8. 按钮合并为**单个**按钮（`Ln0.smali`）：有改动/未安装最新 → 「重新打包图标包并安装」；已安装最新且无改动 → 置灰「已安装最新图标包」（`IconPick.packButtonState` 判断已装版本、pending、dirty、选择指纹）。选择指纹 `packSignature` 为选中图标集合的 SHA-256。
9. 手机里更换/更新图标包后（`syncInstalledPacks` 检测第三方图标包列表 + `lastUpdateTime` 签名变化）→ 自动 `PackStore.invalidate()`、清空 `app_default_icon_prefs`/自定义/匹配缓存并重新匹配（`IconPick.onPacksChanged`），日志记录「检测到手机图标包变化…」。切换图标包即触发「有改动」。
10. 生成器写出的中间文件名仍是 `com.smartisan.iconhub.generated-<ver>.apk`（本机待装/历史恢复用），这是内部约定，与安装包名不同不是 bug。

### 5.2 独立产物「Smartisan图标包·5198枚」

1. 由 `/tmp/pack5198/` 构建：`AndroidManifest.xml` + `assets/appfilter.xml` + `classes.dex` + `compiled.zip`（aapt2 compile 产物，含 `values_strings.arsc.flat`）+ `res/drawable-nodpi/`（5199 张 PNG，含 `ic_launcher.png`；`nodpi` 避免桌面裁切/缩放）。
2. `appfilter.xml` 规则：**同一基础包名的多枚图标（`xxx`、`xxx_2`、`xxx_3`…）只保留第 1 个**；为 vivo/BBK 等系统应用补充指向已有 drawable 的别名（如 `com.vivo.gallery`→`com_android_gallery3d`、`com.vivo.settings`→`com_android_settings`、`com.vivo.notes`→`com_smartisan_notes`），别名同样做同包去重。
3. 构建命令链：改 `AndroidManifest.xml` 版本 → `aapt2 link ... compiled.zip` → `zip -q -j base.apk classes.dex` → `zipalign -f -p 4` → `apksigner sign --ks packtemplate/signing.p12 --ks-type PKCS12 --ks-key-alias iconpack --ks-pass pass:$(cat packtemplate/keystore-password.txt) --key-pass pass:$(cat packtemplate/keystore-password.txt)`。
4. 独立图标包签名必须是 `31454a21c351826a70447c587ee416ef1c6b3e84e68bc40556b9afa07b5a51f1`（CN=Icon Free Pack）；App 签名是 `926859d2f4569b4335c6778d40b55108dd10c9ff0f776be4db9ac90bb89c17b0`（CN=SmartisanIconFreeMod）。证书指纹不同会导致覆盖安装失败。
5. 当前版本 v1.0.6（versionCode 6，appfilter 4929 条：4797 条基线 + 49 条别名 + 83 条补全应用；`com.android.contacts` 改映射到 `com_google_android_contacts`（蓝色通讯录），不再用 `com_android_contacts`（白色听筒）。旧版 v1.0.5 / v1.0.4 / v1.0.3 / v1.0.2 / 原始包保留在 `<发布目录>`，不要删。
6. v1.0.4 构建：apktool 解码 v1.0.3 到 `/tmp/pack104`（`-s` 保留 dex），替换 `assets/appfilter.xml`、`apktool.yml` 升 `versionCode 4 / versionName 1.0.4`，`apktool b` 后 `zipalign -f -p 4`、`apksigner sign --ks packtemplate/signing.p12 --ks-type PKCS12 --ks-key-alias iconpack --ks-pass pass:$(cat packtemplate/keystore-password.txt) --key-pass pass:$(cat packtemplate/keystore-password.txt)`；重编后 PNG 压缩存储，体积约 267MB，正常可用。

---

## 六、日志、验证与构建铁律

1. 日志必须能定位问题：记录页面/操作、应用包名、候选来源与最终列表、匹配依据、打包统计（本机应用数/选用数/缺图清单/版本/输出路径/异常）。`IconPick.logSetIcon`、`RunLog.log`、`LocalPack`、`PackInstall.logCompare` 为关键埋点。
2. 改 smali 必查：`invoke-static/range` 与 `.locals` 的寄存器配对（wide 占两寄存器）、`const/4` 只能用于 v0–v15（更高用 `const/16`）、`if-eqz/if-nez` 分支方向（v1.2.40 `YK.h` 写反导致 `StringIndexOutOfBoundsException: length=13; index=32`）。
3. 改 Java 后的标准构建链（工程根 `<工程根>`）：
   - `javac -source 8 -target 8 -encoding UTF-8 -nowarn -d /tmp/cbbuildN/classes -cp orig.jar:<Android SDK>/platforms/android-34/android.jar $(find cb/iconpick/src cb/packext/src cb/iconcache/src -name '*.java')`
   - `d8 --min-api 24 --lib .../android.jar --classpath orig.jar --output /tmp/cbbuildN/dex $(find /tmp/cbbuildN/classes -name '*.class')`
   - `java -cp "$(cat /tmp/cbbuild2/cp.txt)" com.android.tools.smali.baksmali.Main d /tmp/cbbuildN/dex/classes.dex -o /tmp/cbbuildN/outsmali`
   - 只拷贝改动类的 `*.smali`（含内部类通配，如 `PackStore*.smali`）到 `decoded/smali/o/`；再同步 `decoded/apktool.yml` 与 `decoded/smali/o/uW.smali` 的 versionCode/versionName。
   - `rm -rf decoded/build && java -jar tools/apktool.jar b decoded -o out/vNN-unsigned.apk` → `zipalign -f -p 4` → `apksigner sign --ks out/mod-release.keystore --ks-key-alias mod --ks-pass pass:$(cat out/keystore-password.txt)`。
   - 出包后校验：`aapt dump badging`（版本）、`apksigner verify --print-certs`（签名）、`zipalign -c -v -p 4`（对齐，必须成功）、`sha256sum`、解出 `classes.dex` 用 baksmali 反汇编 grep 关键改动是否真的在包里。
4. 用户反馈崩溃时先读日志/崩溃栈定位根因，不猜；崩溃栈里 `o.Xxx` 对应 `cb/*/src/o/Xxx.java` 或 `decoded/smali/o/Xxx.smali`。
5. smali 里高寄存器传参注意 `/range`；apktool 编译报 `maximum allowed register` 就是寄存器越界。

---

## 七、交付流程铁律

1. **默认流程：改完 → 出包（版本号 +1）→ 交用户验收。** 用户明确要求同步 GitHub 与文档才同步；否则只出包（用户原话：「以后没我的命令，只改代码，不准出包！」→ 后续固定为「改完即出包验收，未获指令不同步 GitHub/文档」）。
2. 每次出包版本号递增，文件名沿用 `SmartisanIconHub-<versionName>-coexist-<序号>.apk`。不要删除历史包。
3. 同步 GitHub 时：建 Release 上传 APK、更新 `update.json`、`README.md`、`docs/free-app/*`、开发数据仓库，并核对线上 `latest` 与 SHA-256。
4. 云函数环境 `smartisan-iconhub-d5djzc096b145f`（体验版，定时任务 2027-01-28 12:00 部署 `cb/iconhub_new/`）；线上域名 `https://smartisan-iconhub-d5djzc096b145f-1584330676.ap-shanghai.app.tcloudbase.com`。GitHub Release / 文档已于 2026-12-30 同步至 **v1.3.0**（累积 v1.2.37–v1.2.63 全部更新），后续版本待用户命令再同步。
5. 安全：公开文档不得含邮箱、本机路径、token、密钥；后台写接口已收紧、加限流/熔断；每台设备用本地生成标识（`DeviceId`），无在线账号体系。
6. 后端注意节约腾讯云资源（用户多次被扣费投诉）——图标目录放 jsDelivr 分发，CloudBase 只做必要接口，避免高频爬取/全量同步。

---

## 八、全周期错误复盘（持续追加）

> 格式：现象 → 根因 → 解决 → 教训。按发生时间排列。

1. **自造「图标详情页/可选样式列表页」取代原生页面**
   - 根因：没先看 App 原生页面就新建 Activity/弹窗；自造列表卡片、顶栏尺寸与原 App 不一致。
   - 解决：v1.2.37 停用自造详情/列表页，恢复原生页面，只在原生组件上注入状态。
   - 教训：UI 铁律 1/3；先复用原生组件，禁止自造。

2. **需求对象搞错：把对「5198 独立图标包」的要求改到 App**
   - 根因：没确认「图标包」指独立 APK 还是 App 内功能/匹配逻辑。
   - 解决：v1.2.37–v1.2.44 逐步回退并修正（见第三节）；5198 包 v1.0.3 真正按需求改 appfilter。
   - 教训：铁律 1，对象先对号；改完记录受影响范围。

3. **按名称相似度推荐候选**
   - 根因：为「渠道服/系统应用按名称关联」放开了模糊相似度，bigram/单字索引把「QQ」推荐成「懒人听书」「计算器」推荐成「计算管家」。
   - 解决：v1.2.37 `relatedList` 恒空，仅保留精确同名 + 别名。
   - 教训：名称关联必须精确；不要为「更多结果」牺牲正确性。

4. **图标包生成走在线目录同步 + 全量候选打包（1737 枚，几百 KB 甚至更小/映射丢失）**
   - 根因：生成逻辑复用了在线目录的全量候选，未按本机已选用应用打包。
   - 解决：v1.2.39/v1.2.42 改为离线只打本机已选图标（每应用 1 枚）+ `appendUnadapted` 原图；`YK.h` 修 `if-eqz` 分支。
   - 教训：打包必须只读本地状态；先统计再写包。

5. **卸载旧图标包后映射丢失，只剩 23 个图标 / 855KB，版本号掉回 1**
   - 根因：卸载旧包后已安装的 `appfilter.xml` 不可读；`YK.h` 比较条件写反（`if-nez` 当 `if-eqz`），`StringIndexOutOfBoundsException: length=13; index=32` 崩溃。
   - 解决：v1.2.39 从 `pending` 或目录中较新的生成包恢复映射；`YK.h` 修正分支。
   - 教训：卸载/安装是异步竞态，必须做状态恢复；smali 分支方向改完必须人工双查。

6. **图标包安装签名不一致导致失败**
   - 根因：旧包用 AndroidKeyStore 另一密钥签名，新包签名不同无法覆盖。
   - 解决：v1.2.38 自动卸载旧包 + pending + 轮询续装；`STATUS_PENDING_USER_ACTION` 交原生接收器。
   - 教训：安装流程要覆盖「签名冲突 / 用户确认 / 卸载待完成」三种分支，并写日志。

7. **图标包与母版应用生成的图标包互相覆盖 / 包名冲突**
   - 根因：两者都用 `com.smartisan.iconhub.generated`。
   - 解决：v1.2.41 改为 `com.oddstep.smartisaniconhub.iconpack`（应用名「锤子图标」），旧包名只在签名一致时清理。
   - 教训：新增产物先起唯一包名，避免覆盖用户既有数据。

8. **卸载第三方图标包后已选图标消失**
   - 根因：选用图标只存 id，图标本体还在被卸载的包里。
   - 解决：v1.2.41 `LocalIconStore.capture` 静默保存到私有目录；读取/打包优先本地。
   - 教训：用户可能随时卸载来源应用，关键资产要落本地。

9. **启动/点击崩溃：VerifyError（1.2.34 `o.bN.b`、1.2.19 `o.Ij`/`o.p.l`）、ClassCastException（`o.wj cannot be cast to java.lang.String`）**
   - 根因：smali 注入覆盖 wide 寄存器对、`.locals` 不足、`invoke-static` 寄存器越界、注入方法与原生代码寄存器冲突。
   - 解决：各版本逐一调整寄存器编号/改用 `/range`/增加 `.locals`；崩溃日志写入 `RunLog` 并在启动前可读取。
   - 教训：每次改 smali 都要查 `.locals`/寄存器配对，出包后反汇编核对。

10. **红框/勾角标 / 详情页按钮不同步**
    - 根因：状态未从真实字段读取、绘制分支仍在旧位置。
    - 解决：v1.2.36 把选中框挪进 `id.smali`（按 `id.j` 判断，主色 1.5f/灰 0.5f）；详情页 `isCurrentId/isCurrentStyle` 实时读 `ON_INSTANCE.f`；v1.2.38/42 按钮「已设为」同步。
    - 教训：UI 状态永远以数据源为准，不要在多个地方各存一份。

11. **候选样式里重复出现「一串相机」「一堆计算器」**
    - 根因：相似度匹配 + 图标包同包名多图标 + 目录条目名称重复，三者叠加。
    - 解决：禁用相似度（1.2.37）；候选按 id 去重；同包名多图标由「图标包 appfilter 只留第 1 个」控制（5198 v1.0.3），App 不擅自删用户本机图标包的多图标。
    - 教训：去重按 id 且只在同包名来源内；不要把「展示不全」简单理解成「去重」。

12. **切换图标包后不刷新 / 图标与当前包不一致**
    - 根因：缓存了旧包解析结果与匹配结果。
    - 解决：v1.2.42 `syncInstalledPacks` 对比第三方包列表+`lastUpdateTime`，变化即 invalidate + 清选择 + 重新匹配；`onPacksChanged` commit 方式清 prefs。
    - 教训：外部状态（已安装包）变化必须有失效检测。

13. **按钮状态混乱：两个按钮并存 / 已是最新还能点 / 有改动却显示已安装**
    - 根因：生成和安装分两套状态，未记录选择指纹。
    - 解决：v1.2.42 合并按钮 + `iconhub_pack_state_v1`（dirty/ver/sig），`packButtonState` 综合已装版本、pending、dirty、SHA-256 指纹。
    - 教训：状态机字段要齐（版本+指纹+脏标记+临时态），显示只由状态函数推导。

14. **v1.2.42 apktool 编译失败（`invoke-static {p1}` 越界、`const/4 v17` 非法）**
    - 根因：高寄存器不能用于 const/4；`invoke-static` 参数不能跨 4 位寄存器窗口。
    - 解决：改 `invoke-static/range {p1 .. p1}`、`const/16 v17, 0x0`。
    - 教训：编译错误信息即规则提示，按寄存器编号选指令。

15. **v1.2.43 去掉 `isSystemPkg` 限制的副作用评估**
    - 根因：为避免 vivo 非系统前缀包名无法按名关联而直接删限制。
    - 风险：任何第三方应用只要与目录图标精确同名就可能套用该图标。
    - 决策：这是用户明确要求的「同名应用按名称取图标」，保留；通过精确匹配 + 语义别名表控制范围，不做相似度。
    - 教训：删限制前先评估误配面，在文档中写明决策依据。

16. **v1.2.44 `guessLabel` 子串误判风险**
    - 根因：用 `d.contains(key)` 匹配短词（files/pay/store/note 等）。
    - 解决：按分隔符切词后整词 equals，另兼容 `file_manager` 这类下划线键。
    - 教训：短关键字匹配必须做词边界。

17. **支付宝收款码带无关海报内容**
    - 根因：直接用了原图未裁剪。
    - 解决：v1.2.37 裁成纯二维码。
    - 教训：素材先检查再替换。

18. **图标目录数据错误：联系人包名归到电话条目**
    - 根因：目录生成时按应用名归类。
    - 解决：v1.2.37 修正 `catalog.json/search-index.json/release.json` 并推送 `smartisan-icons-v2`；`c1.smali` 规范包名交换为 `com.android.dialer`/`com.android.contacts`。
    - 教训：改数据后验证包名归属并推远端。

19. **云资源被瞬间用光 / 后台暴露风险**
    - 根因：客户端高频同步/下载云端图标，写接口无鉴权无限流。
    - 解决：图标走 jsDelivr；闭合写接口校验、限流、阈值熔断、后台告警；本地断点续传去重下载；文档去邮箱/路径。
    - 教训：任何联网设计先算配额与滥用面。

20. **擅自删包 / 没命令就出包**
    - 根因：流程越权。
    - 解决：用户明确「没我命令不准出包」「随时可能还原上一步」；后续固定为改动即出包但保历史、不同步文档。
    - 教训：交付流程铁律 1/2。

---

## 九、关键代码地图（改之前先定位）

- `cb/iconpick/src/o/IconPick.java`：匹配上下文、候选样式 `buildStyles`、选择/设图标 `selectStyle`/`logSetIcon`、角标 `decorateCandidate`、按钮状态 `packButtonState`、包变化 `onPacksChanged`、指纹 `packSignature`、别名 `aliasPackage`/`plainLabel`。
- `cb/iconpick/src/o/PackStore.java`：扫描本机图标包 `buildIndex`、`forPackage`/`forLabel`/`appendCandidates`、标签 `catalogLabel`/`guessLabel`（v1.2.44 整词）。
- `cb/iconpick/src/o/PackExt.java`：`KNOWN_PACKS`、`extras`/`mergeIcons`（并全部候选）。
- `cb/iconpick/src/o/LocalPack.java`：离线生成 `generate`、`installedVersion`、旧包恢复、`resolvePng`、`appendUnadapted`。
- `cb/iconpick/src/o/PackInstall.java`：`PKG`/`LEGACY_PKG`、签名冲突自动卸载续装、`pendingFile`、`logCompare`、`cleanupLegacyIfOurs`。
- `cb/iconpick/src/o/LocalIconStore.java`：`files/picked_icons/<id>.png` 静默保存。
- `cb/iconpick/src/o/IconName.java`：`enhance`/`fallbackList`（精确同名+别名）、`ALIASES`、`relatedList`（恒空）。
- `cb/packext/src/o/PackPickerActivity.java`：第三方图标包选择页，应用后 `IconPick.onPacksChanged()`。
- `cb/iconhub_new/`：云函数（部署定时任务 2027-01-28）。
- `decoded/smali/o/Ln0.smali`：我的图标包页（合并按钮、待打包数 `localPackCount`）。
- `decoded/smali/o/ZJ.smali`：图标包 label「锤子图标」、包名。
- `decoded/smali/o/YK.smali`：已安装图标包版本/文件解析（`h`）、触发生成（`f`/`i`）。
- `decoded/smali/o/JK.smali`：图标包写出（AndroidKeyStore `generated-icon-pack`）。
- `decoded/smali/o/uj.smali`：目录查询 `a(pkg)`（含 `aliasPackage` 回退）、`d` 图标查找顺序。
- `decoded/smali/o/c1.smali`：电话/联系人规范包名。
- `/tmp/pack104/`：图标包 apktool 解码/构建目录（由 v1.0.3 解码而来，当前为 v1.0.5：改 `assets/appfilter.xml`、加入 83 张补全图标与 `apktool.yml` 后重建）；`/tmp/pack5198/` 为更早的旧版解码残留；`<发布目录>/Smartisan-IconPack-5198-v1.0.5.apk` 当前产物。

---

## 十、当前版本与交付状态

- App 最新：**v1.3.1（versionCode 142）** `<发布目录>/SmartisanIconHub-1.3.1-coexist-65.apk`（7,933,937 字节，签名指纹 `926859d2…`，SHA-256 `c4c47cf6adaca95a94bc7848ec8b280a4bb9d17e9bb4bef613e5312343b3e173`），未同步 GitHub；上一发布版 v1.3.0(141) `<发布目录>/SmartisanIconHub-1.3.0-coexist-64.apk` 仍保留。
- 服务器安全事件：2026-12-30 服务器被盗版团伙钻漏洞，频繁传输数据并上传大量脏数据干扰服务器，目前服务器已关闭并部署安全措施，预计 **2027-01-28 之后**恢复；仅影响在线功能（在线图标库/在线作品、投稿与排行、适配申请、云端日志上传），本地功能不受影响。README 与 `docs/free-app/README.md` 开头已加服务公告。
- v1.2.55–v1.2.63 修复要点：图标包索引与应用匹配磁盘缓存、头像裁剪/刷新、校验与启动稳定性、统一大小全量 512×512、保留源图原始分辨率、候选名称/包名/本地优先排序、首点不生效、安装后打包页状态刷新、历史生成包/临时目录自动清理（见第 32–40 条）。
  - v1.2.49 修复 v1.2.48 启动 VerifyError：`ON.p` 中 `:cond_c_clear` 用 `const/16 v20, 0x0` 让 v20 与 String 合并成 Object，改为 `const-string v9, ""; move-object/from16 v20, v9`（仍为 String，语义等价于无自定义 l）。教训：构造器/方法参数寄存器的 null 分支用 `const-string ""` 或 `move-object` 从已知 String 寄存器取，避免 `const/16` 影响引用类型推断。
  - v1.2.48：①头像换后页面不刷新（`LocalAvatar` 增加可观察版本 `NZ`，`url()` 拼入版本、保存成功 bump）；②详情页底部按钮不变成「已设为/置灰」（`ON.p` 自定义 l 强制写 sourceId、`EN` l 兜底、`isCurrentId` 按详情 pkg/act 匹配且只认 `wm.l`、`logSetIcon` 同步 `matchCurrent/matchUsingOriginal`）；③联系人重复条目（`EN` 去重从 component 改包名）、联系人候选混入电话图标（`catalog.json` 把 `com.android.contacts`/`com.huawei.contacts` 从 phone 移到联系人 + `PackStore` 联系人过滤）、名称按图标自身名称、灰字显示图标关联包名（`stylePackage`）、本地图标包徽章「本地」；④打包页只统计/列出实际改动应用（`localPackCount`/`packSignature`/`LocalPack` 只认 `wm.l` 且非 original）、`jK.b` 点击始终 `YK.i(true)` 真正重新生成并自动安装；⑤「图标投影」下方新增「统一图标大小」开关（`IconBake` 持久化 + `IconBake$UnifyRow` smali 卡片）；开启任一功能时 `LocalPack` 逐图标烘焙：投影按母版 alpha bbox 缩放 94% 居中 + 两层 BlurMaskFilter 阴影，统一大小只把主体占比 <90% 的放大到 94%，其余原字节拷贝。
  - ⚠️ 打包硬性要求：`zipalign` 必须带 `-p`（`zipalign -f -p 4`）。本 Manifest `extractNativeLibs=false`，若漏 `-p` 则 `.so` 未按页对齐，真机会报「应用未安装：软件包似乎无效 / 安装包文件失效」。签名后可用 `zipalign -c -v -p 4` 复核（必须输出 Verification succesful）。
  - v1.2.42 恢复同包名全部候选、并全部本机图标包、切包清缓存重匹配、按钮合并；
  - v1.2.43 去掉名称精确回退的系统包限制；
  - v1.2.44 `guessLabel` 整词匹配；
  - v1.2.45 ①图标包只打已更换的非默认图标、原样拷贝不裁切不填充；②「图标包（直接读取）」→「关联本地图标包」、「我的图标包」→「打包图标包」并合并进图标共创卡片置于「我的投稿」上方；③候选按「同包名/同名称 → 渠道服包名 → 弱关联」排序；④详情页/缩略图本地缓存直接解码，不再等待网络。
  - v1.2.46 修复 v1.2.45 在 `id.i` 插入「打包图标包」行时覆盖 `v0`/`v15` 导致的 NPE（`boolean o.id.j on a null object reference`）。
  - v1.2.47：①应用页选题后不再整表刷新（`IconPick.selectStyle/applyMatchIcon/restoreOriginalIcon` 改走 `syncAfterIconChange`，仅同步图标包状态，不再 `ON.l()` 全量重扫）；②本地图标包搜索支持拼音（全拼/首字母）并按相关度排序、移除图标包自身名称匹配（修搜 `icon` 返回整包噪声）；③手动关联新图标后实时离开未适配列表（`ON.p` 新 WM `i=true`，`WM.g()` 把 `l` 自定义图标且非 `m` 视为已适配）；④弹窗标题容器加 24dp/12dp 内边距并去掉固定 48dp 高度（原版母版即无处理，长标题贴边换行压分割线）；⑤「打包图标包」行点击由误用的 `sL(0x1c)` 改为 `IconPick$PackClick`（`ub.i` 注入 `navIconPack` → `dD.l("icon_pack")`），恢复进入二级页面。
- 独立图标包：**「Smartisan图标包·5198枚」v1.0.6（versionCode 6）** `<发布目录>/Smartisan-IconPack-5198-v1.0.6.apk`（270,505,458 字节，sha256 `180b6d2e0781b7374c8058e57c1c35c8421aa1bcb334709fe0a26471c2f3c517`），签名指纹 `31454a21…`，appfilter 4929 条（`com.android.contacts`→`com_google_android_contacts` 蓝色通讯录；其余同 v1.0.5）。
- GitHub Release / 文档：**已同步至 v1.3.0**（2026-12-30 发布，含 v1.2.37–v1.3.0 累积更新日志、`update.json`、`docs/free-app/CHANGELOG.md`、`docs/free-app/DEVELOPMENT_RULES_AND_MEMORY.md`、开发数据展示仓库）。
- 会话连续性：长会话易遗忘，关键结论必须回写本文件；有疑问先读本文件再动手。

21. **图标包把默认图标也打进去 / 图标被统一裁切填色（v1.2.45 修）**
    - 根因：`LocalPack` 调用 `IconPick.appendUnadapted` 把未适配应用原图画进 192×192 方形画布，且旧包恢复对非自定义应用也生效。
    - 解决：去掉 `appendUnadapted`；旧包恢复限定 `custom && oldPack != null`；PNG 逐字节原样拷贝进 `res/drawable-nodpi/`。
    - 教训：打包清单只来自「当前选用非原图标」；不要给图标做任何像素级再加工。

22. **候选样式第一名是毫不相干图标（QQ → 懒人听书-QQ…）**
    - 根因：目录别名/标签索引把弱关联条目混进精确命中，且 `sortBest` 按 id 字典序把 `bubei_tingshu` 排到前面。
    - 解决：`IconPick.sortCandidates` 三级排序（同包名/同名称 → 渠道服前缀包名 → 弱关联），`IconName.sortBest` 精确同名优先。
    - 教训：候选展示排序必须由「与当前应用的关系」决定，不能按字典序或缓存顺序。

23. **本地已下载图标仍显示「高清原图加载中…」**
    - 根因：`IconCache.downloadAll` 把文件写到 `files/online_icons_v2/<sourceId>@0@original.img`，但详情页/缩略图只读内存 `LruCache`（`b40.h`/`b40.m`），未命中就走网络，未直接读磁盘缓存。
    - 解决：新增 `IconPick.localCachedBitmap(GalleryEntry)`，在 `b40.h`/`b40.m` 入口先读磁盘缓存直接解码。
    - 教训：本地缓存的写入方与读取方必须使用同一路径规则，并在所有入口做磁盘直读，不许「本地有还联网」。

24. **设置页插入行导致 NPE：`boolean o.id.j on a null object reference`（v1.2.46 修）**
    - 现象：v1.2.45 打开设置/我的页面闪退，堆栈 `o.id.i(SourceFile:398)`。
    - 根因：往 smali 的 `id.i` 插入「打包图标包」行时，复制来的模板里含 `const/4 v0, 0x0` 与 `const/16 v15, 0x7c`：`v0` 原本是 `p0`（`Lo/id;` 自身），被清零后紧接着 `iget-boolean v14, v0, Lo/id;->j:Z` 直接 NPE；`v15` 原值 0 被改成 0x7c 还污染了后续 `Jp.p(Z)`。
    - 解决：临时参数改用短命寄存器 `v2`（后面立即被覆盖）；`range` 调用借用的 `v15` 调用后立刻 `const/4 v15, 0x0` 恢复。
    - 教训：向 `id.i` 这类寄存器密集的方法插代码前，必须先列出「后续仍会被读取的活跃寄存器」（本例为 `v0`、`v15`），插入代码只能动随后会被重新赋值的寄存器；`invoke-static/range {vX .. vY}` 会占满整个区间，用后务必还原区间外仍需保留语义的寄存器。


25. **v1.2.47 五项交互修复**
    1. **选题后整表「正在刷新」**：`IconPick.selectStyle/applyMatchIcon/restoreOriginalIcon` 原先调 `refreshApps()`→`ON.l()` 全量重扫。改为 `syncAfterIconChange()` 只做 `syncInstalledPacks`，`ON.p` 已局部更新列表项。
    2. **本地图标包搜索**：`PackStore.search` 重做：`pinyinKeys`（`Transliterator` 全拼+首字母，缓存 `PY_CACHE`、`preloadPinyin` 后台预热），`scoreEntry` 按「完全→前缀→包名完全→名称/拼音包含→包名前缀→包名包含」评分排序；移除按 drawable 子串和图标包自身名（`packName`，常含 icon 字样）匹配，避免搜 `icon` 返回整包。`PackGalleryActivity.applyFilter` 直接走 `PackStore.search(query,0)`。
    3. **悬浮窗/手动关联不迁移列表**：`ON.p` 新 WM 的 `i` 保持旧 false 且 `k` 为空 → `WM.g()` false 仍算未适配。修：`ON.p` 当新图标有效时 `i=true`；`WM.g()` 追加 `l`（customSourceId）非空且非 `m`（useOriginalIcon）也算已适配（重启后 `withRemembered` 恢复的自定义图标同样生效）。
    4. **适配请求弹窗标题排版**：母版 1.2.19 的 `Gm/Xm` 即无左右 padding 且标题栏固定 48dp 高、`Gr0.b` 未限行数，属原版实现。修：`Gm.smali` 标题容器去 `size(48dp)`，在背景后加 `padding(horizontal=24dp, vertical=12dp)`。
    5. **「打包图标包」点击无反应**：`id.i` 插入行把 `new sL(0x1c)`（`sL.b()` 返回图标 LL）当点击回调传给 `Mm.r`，点击无导航。修：改传 `new Lo/IconPick$PackClick`（`bD` 实现，点击调 `dD.l("icon_pack")`），并在 `ub.i`（我的页面入口，持有 `ub.n:Lo/dD` 路由）注入 `sput-object v1, Lo/IconPick;->navIconPack`。
    - 教训：`Mm.r` 的图标参数是 `Lo/LL`（`ak0.*.getValue()`），第 11 参才是 `Lo/bD` 点击回调（原版用 `g2(bD, id)` 包装）；别把 `sL` 图标缓存器当点击器。dD 路由 `icon_pack` = `rb(0xe)`。

26. **v1.2.48 七项修复与新增「统一图标大小」**
    1. **换头像不刷新**：`LocalAvatar` 无 Compose 状态，`?v=lastModified` 不变不会重组。加 `public static NZ versionState()`（懒建 `B6.K(Long)`），`url()` 拼入 `lastModified_version`，`saveFromUri` 两处成功 return 前 `bumpVersion()`。
    2. **详情页底部按钮**：`LP.k` 只调 `ON.p` 不经 `applyMatchIcon`，静态 `matchCurrent` 不同步；且 `ON.p` 新 WM 的 `l`（v20）在 wj 解析失败时误写成 `wm.f`/null、`EN` 扫码 l 也丢失、`isCurrentId` 按 pkg 取第一个 WM 且回退 e/k。修：`ON.p` 开头保存的原始 `p2` 写入 v20（非原图标必写 sourceId）、`EN` 用新增 v27 保存 sourceId 兜底 l、`isCurrentId` 使用 `logDetail` 记录的 detailPkg/detailAct 精确匹配且只比较 `wm.l`、`logSetIcon` 同步 `matchCurrent/matchUsingOriginal` 并 `persistMatchState`、`ON.p` 的 activity 匹配改 `IconPick.actMatches`（兼容 activity/component）。
    3. **联系人重复/电话图标/名称/灰字/徽章**：①`EN` 去重 `WM.b()`（component）→ `WM.a`（包名）；②`catalog.json` 的 `apps.phone.packages` 移除 `com.android.contacts`、`com.huawei.contacts`，加入 `com_google_android_contacts.packages`；③`PackStore.buildIndex` label 优先 `catalogLabel(null,drawable)`→`guessLabel(drawable)` 再回退 pkg 标签；④`PackStore.toWj` 不再用 targetPkg 覆盖 `e.pkg`；⑤`forPackage` 对联系人包过滤电话/拨号/信息类条目（过滤后空则回退）；⑥`id.smali` 灰字改 `IconPick.stylePackage(wj)`（优先 `wj.e`，过滤 local-/http 后取 `wj.d` 首个包名）、徽章「本机自定义」→「本地」、`wj.a()` 对 `local-` 一律返回 `local`。
    4. **打包页只列实际改动**：`localPackCount`/`packSignature`/`LocalPack.generate` 的 custom 判定统一为 `!wm.m && l 非空 && l != "__original__"`（删除 e/k 回退）；`mK` 顶部改为「已改动 N 个应用图标」，`nK` 第二卡改「已改动图标的应用 / 只打包这些应用… / 调用 `IconPick.changedSummary(list)` 列出应用名」。
    5. **重新打包并安装**：`jK.b()` 原 `i==true` 分支直接 `Ln0.l(旧 Dz)` 安装旧包。改为 `Ln0.i` 后无条件 `YK.i(true)`（生成 → `HK.n=pendingAutoInstall` → `lK.q` → `Ln0.l` 自动安装）。`packSignature` 追加 `IconBake.settingsSignature(yk)` 使投影/统一大小开关变化触发重新生成。
    6. **统一图标大小开关**：新建 `cb/iconpick/src/o/IconBake.java`（prefs `iconhub_unify_size_v1/unify`、`NZ state()`、`setUnify` 写 prefs+`markPackDirty`、`shadowFor(YK,id)` 取 `HK.h.resolveFor`、`bake(File,File,Ji0,boolean)`、`settingsSignature`、`UnifyToggle implements dD`）；UI 用 `decoded/smali/o/IconBake$UnifyRow.smali`（从 T1 投影卡片 smali 克隆，保留 256 画布/标题/副标题/Mm.w 开关与结尾 `p(0);p(1)` 平衡），在 `T1.smali` 投影卡片 `Jp.p(v15)` 后、`const v2, 0x6128cb06` 前插入 `IconBake.row()/state()` + `vo0.j`。
    7. **烘焙算法**：`IconBake.bake` 解码 → alpha>8 包围盒；仅统一大小：`max(bw,bh)/max(sw,sh) < 0.90` 才画到 256×256 透明画布（主体最长边 0.94×256 居中），否则返回 false 让 `LocalPack` 原字节拷贝；开启投影（`cfg.a`）：完全按母版 `C2749vL`（主体按 `cfg.e` clamp 0.8~1.0 居中、双层 BlurMaskFilter 黑阴影 alpha 0.72×opacity/0.42×opacity、模糊与偏移按左右/底部余量限幅、主体盖回），输出 256×256 PNG。`LocalPack.generate` 读取 `HK.h` 配置与 `isUnify()`，`shadowOn||unify` 时逐图标 bake，失败/无需处理回退 copyFile，日志加 `烘焙/其中投影/原样拷贝/占比较大未改`。
    - 教训：`ON.p` 里 `v6` 不是 null 而是旧 `wm.f`，旧 fallback `move v20,v6` 会把 l 写成 drawable 名；smali 改动前必须先确认每个源寄存器实际含义。`zipalign` 必须带 `-p`。

27. **v1.2.50 彻底修复 ON.p VerifyError（v1.2.49 仍报 v20 Object）**
    - 现象：v1.2.49 启动仍 `VerifyError: ON.p [0x15E] register v20 has type Object but expected String`。用 `dexdump -d` 定位 `0x15E` 就是 `Lo/WM;-><init>` 的 `invoke-direct/range {v8..v21}`，v20 是 `customSourceId: String`。
    - 根因：`ON.p` 内多分支（`goto_8`/`cond_c` 各路径）给 v20 赋值形成 phi，dalvik/ART 校验器在该方法多处复用寄存器（后续 v20 还传给 `cN.a` 的 `Xa` 参数）下把合并类型推成 Object；改 `const-string` 也不行。
    - 解决：彻底取消 v20 的分支赋值，新增 `IconPick.resolveCustomId(WM,wj,boolean original,String sourceId)` 返回 String，ON.p 的 `:goto_8` 只保留一次 `move-object/from16 v9,p2; invoke-static {v8,v3,v7,v9}, IconPick->resolveCustomId; move-result-object v20`；注意 `invoke-static {.., p2}` 非 range 写法 apktool smali 不接受，先把 p2 移到短寄存器 v9 再传。
    - 教训：用 `dexdump -d <dex>` 把 VerifyError 的十六进制 offset 映射回具体指令和参数索引；对于参数为引用对象的构造器调用，目标引用寄存器应尽量单点赋值，不要在 smali 多分支 phi 中赋值。

28. **v1.2.51 真正根因：ON.p 循环内编译器复用参数寄存器 p2（v33）**
    - 现象：v1.2.50 仍 VerifyError：`ON.p [0x107] register v9 has type Reference java.lang.Object but expected Reference: java.lang.String`。
    - 原因：反编译出来的 `ON.p` 是 Kotlin 编译器产物，**循环体创建新 WM 后执行 `move-object/from16 p2, v5`**（把参数寄存器 p2 复用为临时 WM 寄存器），循环回边后 p2 的类型从 String 变成 WM(Object)。所以任何在循环内继续读 `p2`（原 sourceId）的代码，都会让校验器在回边合并类型为 Object：v1.2.48/49 是 v20（l 参数）报错，v1.2.50 改成 `move-object v9,p2` 后 v9 报错，都是同一根因。
    - 解决：在 `ON.p` 开头（循环外）把原始 p2 存入独立新局部寄存器 `v31`（`.locals 31 → 32`，v31 全程未被复用），循环内改用 `move-object/from16 v9, v31`；`IconPick.resolveCustomId(WM,Object,boolean,String)` 第二参用 Object 接收已解析 wj；`v20` 只从该单一调用结果赋值。
    - 教训：smali 改参数相关逻辑前，必须检查方法体里是否出现 `move-object/... pX, vY` 覆盖参数寄存器；有循环时尤其注意回边带来的是寄存器最终类型而不是入口类型。可用 `dexdump -d <dex>` 查看每条指令的实际寄存器与 offset，并核对循环内对参数寄存器的写入。

29. **v1.2.52 修复「打包图标包」点击闪退 + 头像不刷新**
    - 闪退 `ClassCastException: o.GQ cannot be cast to o.Jp at IconBake$UnifyRow.i`：`vo0.j(key, composer, fD)` 是 Compose 节点工厂槽位，不是可组合 lambda 调用；其 fD 后续会被 `N40/nd` 以 (节点 o.GQ, ...) 调用。修：`IconBake.row()` 用 `new yo(0x5a17c0de, UnifyRow, false)` 包装成标准 ComposableLambda，T1 中用 `ZJ.F(Lo/Jp;Lo/fD;)V` 调用（ZJ.F 会直接 `lambda.i(composer, Integer)`，yo.a 负责 d0/t 重启组）。
    - 头像不刷新：① `LocalAvatar.saveFromUri` 每次改用新文件名 `local_avatar_<ts>.png`，`SharedPreferences iconhub_local_avatar_v1/name` 记录当前文件并清理旧文件，彻底避开图片库按文件路径缓存；② `bumpVersion` 若不在主线程则 `Handler(Looper.getMainLooper()).post` 更新 Compose 状态；③ `url()` file:// 地址带 `_版本`；④ 增加 `Avatar` 运行日志（开始保存 uri、各失败原因、成功文件名/尺寸/大小、页面读取头像地址、版本更新），便于下次日志定位。

30. **v1.2.53 修复打包页 Compose 组栈越界（AI OOB index=-2）**
    - 现象：点击打包图标包 → `ArrayIndexOutOfBoundsException: length=320; index=-2 at Jp.p <- Jp.v <- Jp.n <- Rp.x`（合成结束/重组阶段）。
    - 根因：`IconBake$UnifyRow` 是从 T1 投影卡片 smali 截取出来单独成 lambda 的，原卡片代码段 `Jp.p(Z)` 3 次、`Jp.f0()` 3 次、`Jp.b0()` 1 次，截断处还留着 1 个未闭合的组；我在结尾又照抄了原 `:goto_34` 的两次 `Jp.p`（原路径里其中一次是关闭后续 `b0(0x6128cb06)` 条件组的），导致本 lambda 多关 1 个组，组栈索引变负，匹配到 length=320 数组的 -2。
    - 解决：`UnifyRow` 结尾只保留一次 `const/4 v0,1; invoke-virtual {v1,v0}, Lo/Jp;->p(Z)V`（4 次 p 对应 3 次 f0 + 1 次 b0，严格配对）；同时上一版已把 `IconBake.row()` 包成 `yo` ComposableLambda 并用 `ZJ.F` 调用，`yo.a` 负责 `d0/t` 重启组。
    - 教训：从 Compose 编译器产物里截取代码段单独成 lambda 时，必须逐项统计 `f0/b0` 开组与 `p` 闭组次数（f0=startNode，k/p0 是分支创建/复用不另开组，p(Z)=endGroup），不能照搬原控制流的收尾调用。母版 `app/base.apk` 的 `o.T1`/`o.C0572Wb` 同样使用这套 `Jp` 组协议，参考时注意其整段 lambda 的平衡，而不是只截取局部。

31. **v1.2.54 排版回归原版 + 头像裁剪与资料状态刷新 + 统一大小行复用原版 Row**
    - **打包页排版全乱根因**：我在 `nK.smali` 把右侧短徽章 `list.size()+" 个"` 换成超长 `changedSummary(list)`，左侧 Column 是 `weight(1f)`，被右侧长文本挤成单字竖排并与摘要重叠；`mK` 顶部标题也被改成自创文案。解决：直接从 `orig.jar`（v1.2.47 原始 class）用 `d8`+`baksmali` 还原原版 `mK.smali`/`nK.smali`，100% 保持母版排版与文案；只保留 `Ln0.h` 中 `IconPick.localPackCount` 的修正（现为真实改动应用数 14），于是「共 14 枚待打包图标」「14 枚」「已替换与原图标 14 个」自然呈现。
    - **素材复用铁律**：新增列表项/设置项必须复用原版 Row 与素材，禁止自创 Compose lambda 卡片。删除 `IconBake$UnifyRow.smali` 与 `IconBake.row()`；改为在 `T1.smali` pswitch_6 的「图标投影」Row 结束（`p(v15)`）后**原样复制该 Row 的 smali 段（5631–6375，含相同 `Jl.a/Te0.a/Gr0.b/Mm.w`、字体颜色、weight、padding）**，仅替换标题/副标题/状态 NZ（`IconBake.state()`）/回调（`IconBake$UnifyToggle`），分支标签加 `_u` 后缀避免冲突，并前置恢复入口寄存器（v5/v6/v7/v11/v12/v13/v14）。组平衡 `f0(2)+b0(1)=p(3)` 与原 Row 完全一致；无独立 lambda、无 `yo`/`ZJ.F`、无组栈越界风险。
    - **头像不刷新**：`LocalAvatar.versionState()` 只让当前正在重组的可组合订阅，隐藏/返回页面时资料状态 `ii0.g` 未变，页面不会主动重组。解决：`LocalAvatar.saveCroppedBitmap` 保存后反射更新 `com.smartisan.iconhub.IconHubApp.y → f() → wi0.k(qm0)` 中的 `ii0.g`（只改内存标记 `base+"|local_avatar_v"+ts`，不联网、不覆盖账号原 URL），`Wb`「我的」与 `a4`「个人资料」订阅该状态必然重组，再经 `LocalAvatar.url()` 替换为新的 `file://` 地址；同时保留 `versionState()` 为主线程 bump。
    - **头像裁剪**：新增 `cb/iconpick/src/o/AvatarCropActivity.java`（原生 Activity + 自定义 `CropView`：拖动/双指缩放、方形裁剪框与网格线、确认裁出 512×512 PNG 调 `LocalAvatar.saveCroppedBitmap`），注册到 `AndroidManifest.xml`；`u8.smali` 的 `:cond_3` 从直接启动 `RX` 保存改为 `startActivity(Intent(this, AvatarCropActivity).setData(uri))`，取消则保留原头像。
    - **打包口径确认**：`LocalPack.generate` 每次都从 `ON.f` 实时列表遍历所有 `!wm.m && l 非空 && l != "__original__"` 的应用（即当前使用的图标不是应用自带默认图标），逐枚解析当前图标打包，未改应用不写 appfilter、保持系统默认图标，不会被裁切或填充；不是只打包「本次新增改动」，也不再拉旧包。
    - 教训：Compose 页面 `weight` 行的右侧徽章必须是短文本；新建 UI 行优先整体复制原版同类型 Row 的 smali 并只替换数据源，避免自造卡片与独立 lambda。

32. **v1.2.55 打包页 VerifyError 真正根因 + 头像纯 file URI + 图标包/应用匹配磁盘缓存**
    - **打包页 VerifyError（v1.2.54）**：报 `java.lang.VerifyError: o.T1: Object o.T1.i(Object,Object) failed to verify: [0x772] register v7 has type Reference: o.p8 but expected Float`。用 dexdump 映射 0x772 正是 `invoke-static {v6,v7}, a->f(Lo/mY;F)`；v1.2.54 把「投影开关行」内联复制的开头写成 `sget-object v7, Lo/yp;->d:Lo/p8` 却拿去当 float 传给 `a->f`（漏了 `const/high16 v7, 1.0f`），而且这段（原版 T1 2498–2944 周边）依赖外层的 v35/v9/v2/v4/v10/v11/v13/v15 等寄存器，后半段还把外层卡片组留着没闭合，属于「从行中间截一段塞回原方法」的结构性错误；只要类校验就整类拒绝，所以进入打包页必崩。
    - **修复**：恢复 `T1.smali` 原版投影行完整结构（只保留删除 v1.2.54 新增段），新建独立可组合 `IconBake$UnifyRow.i(Lo/Jp;)V`：从原版投影**内层 Row**起点（原版 2602 `invoke-static {v14,v3}, a->f`）到结束 `p(Z)`（2946）完整提取（345 行），入口初始化全部外部依赖：v1=Jp、v3=1f、v4=yp->b、v2=yp->d、v15=yp->f、v10=yp->e、v13=yp->g、v14=jY、v9=10f(float)、v11=si->v、v5=3、v6=1、v7=0；块内 `p1/p2` 改成 v52/v53（`.registers 54`，静态单参 p0=v53），T1 中只加一行 `invoke-static {v1}, Lo/IconBake$UnifyRow;->i(Lo/Jp;)V` 紧接投影行 `p(Z)` 之后。组开闭 3/3（2×f0 + 1×b0 = 3×p(Z)），无外层卡片组、无 T1.this 字段引用；仅替换标题「统一图标大小」、副标题、状态（`IconBake.state()` Boolean）、开关回调（`new IconBake$UnifyToggle`），保留原版 Row 素材和布局。教训：从 Compose 方法里抄 Row 必须从**整行的外层起点**抄到**该行所有组的闭合处**，入口寄存器缺一不可；组开闭要用脚本计数（f0+b0+d0 == p），不能靠肉眼。
    - **头像仍不更新**：`LocalAvatar.url()` 原来返回 `file:///.../local_avatar_xxx.png?v=lastModified_版本`，日志证明保存成功且 Wb/a4 都读到了新地址，但图片加载器拿到带 `?v=` 的文件 URI 后加载失败回退「本」字占位；改为返回纯 `file://` + 绝对路径（新文件名本身已保证变化，无需查询参数），日志同时打印 `exists=true/false`。`ii0.g` 反射更新与版本状态保留。
    - **图标包每次启动重扫**：`PackStore.buildIndex` 每次启动都要 detectPacks + 解析 7 个包 7502 图标（3–10 秒），期间应用列表全是「图库暂未同步，状态待确认」。新增磁盘索引缓存 `files/iconhub_pack_cache/index_v1.json`（v/sig/packs/entries，含 id/dr/pp/pn/pub/pkg/lb/rid/pk 全部字段）；`ensureBuilt` 先 `loadCache`：`detectPacks` 得到包列表 + `readEnabled` + 每个包 `lastUpdateTime/versionCode` 组成签名，一致即直接重建 HashMap/byPkg/byLabel 返回，仅签名变化（装/卸/更新图标包、切换启用配置）才 `buildIndex` 重建；构建完 `saveCache`。日志 `[PackStore] 图标包缓存命中 packs=7 icons=7502 用时=..ms` / `检测到图标包变化，缓存失效`。
    - **应用列表/图标匹配每次重启重算 + 长时间未同步**：`EN.q` 每次逐个 461 个应用跑 `c1.R/bU.k/PackStore` 等，几十秒后才把 `WM.i` 变 true（之前 `WM.i=false` 显示「图库暂未同步」）。① 新增 `AppCache` v3（`installed_apps_v3.json`）保存 `v/appsSig/packsSig/list`，`save` 在 EN 全量重算结束时写；`cachedResult(ctx, nNList)` 在 `EN.q` 开头调用：应用包名+名称签名（按包名 TreeMap 去重、`matchLabelFor` 归一）与缓存一致，且当前 `PackStore.cacheSignature()` 与缓存 `packsSig` 一致时，直接返回缓存 WM 列表（跳过全部重算），日志 `[AppCache] 缓存命中，直接复用 N 个应用匹配结果` / 不一致时说明 `应用列表/名称变化` 或 `图标包或启用配置变化`。② `EN.q` 构造 WM 前 `if-eqz v7,:cond_10` 改为恒 `const/4 v7,1`（保留不可达的 `:cond_10` 分支，类型仍为 int），让所有本地计算结果直接是「状态已确认」而非未同步；`AppCache.parseList` 读出时也强置 `i=true`，启动预加载 v2 旧缓存时也不再显示「未同步」。③ `ON.p` 状态更新成功后调用 `AppCache.saveStateFromC(newState)`（后台线程写 v3 并刷新 apps/packs 签名），`IconPick.syncAfterIconChange` 也兜底刷新；只有应用增删改名、图标包变化或用户改了图标后才会重新匹配，无变化时后台直接复用缓存。④ 启动先 `AppCache.preload` 显示 v3（无 v3 时兼容 v2 旧缓存占位），之后 EN 命中缓存毫秒级完成。
    - 日志增强：上述各阶段都有明确 tag/路径，崩溃时可通过 logcat 尾部 + run_logs 看到在哪一步；不再出现「扫描完成但无任何缓存命中/失效原因」的黑盒。

33. **v1.2.56 修复 EN 缓存分支写反导致的 ON.n NPE（v1.2.55 一启动就崩）**
    - 现象：v1.2.55 启动约 2 秒崩溃：`NullPointerException: Parameter specified as non-null is null: method o.ON.n, parameter entries at ON.n(SourceFile:285)`，栈 `ON.n ← AN.q ← Mf.s`。
    - 根因：`ON.n` 在 `EN` 协程返回后执行 `c1.r(v2)`（`entries` 非空检查）时 `v2=null`。`EN.q` 开头新增的缓存快速路径把 smali 分支写反了：写成 `if-nez v2, :cond_en_cache_miss`。Dalvik 语义：`if-eqz` = 值为 0/空时跳转，`if-nez` = 值非 0/非空时跳转；结果 `cachedResult` 返回 null（首次启动尚无 v3 缓存）时**没有**跳到正常扫描，而是直接 `return-object v2` 返回 null → `EN` 返回 null → `ON.n` line 285 NPE；缓存命中时反而跳过 fast path 跑全量扫描（缓存等于没生效）。
    - 解决：`EN.smali` 改为 `if-eqz v2, :cond_en_cache_miss`；dexdump 确认指令为 `38 02 03 00 |000d: if-eqz v2, 0010`，语义变为「返回 null 才走原完整扫描；返回缓存列表直接 return」。版本升 1.2.56(133)。
    - **错误教训 / 避免方法**：
      1. 手写 smali 条件分支必须显式核对助记符语义（`if-eqz` 为零跳、`if-nez` 为非零跳；`if-eq/if-ne` 是比较寄存器），不许凭印象写；改完立刻用 `dexdump -d` 看实际 opcode + 目标 offset，并写一句「什么条件跳到哪、不跳走到哪」的人工推演。
      2. 能用 Java 写的逻辑（缓存判定、签名比较、空值兜底）一律放 Java 类里编译，别在 smali 里手写业务分支；smali 只留最小调用点。本次若把「缓存命中返回列表，否则返回 null」和 early-return 分支封在 Java 方法里就不会反。
      3. 对「协程返回列表」这类关键契约，必须在调用侧有兜底：本次修复后若要再加保险，可在 `ON.n::cond_b` 后对 `v2` 判空，但优先保证 EN 永远只返回非空 List（正常路径与缓存路径都是 List）。
      4. 每次新增分支/快速路径后，在本地 dex 反汇编里至少验证三个路径：命中、未命中、异常/空列表，而不是只看 apktool 构建成功。

34. **v1.2.57 修复头像 D9 前缀分支写反 + 已适配只剩 14 个（缓存缺目录签名）+ UnifyRow 寄存器类型**
    - **头像仍不更新（根因）**：`D9.smali` 的 `a(String)` 开头是之前加的「file:// 直接返回」补丁，但同样把 smali 分支写反：`if-nez v0, :cond_d9_local_next`。`bn0.Z(false,url,"file://")` 为 true 时 `if-nez` 会跳到后面继续执行，于是 `file:///data/.../local_avatar_xxx.png` 又被拼上云端域名变成 `https://.../file:///...`，日志里 `LocalAvatar.url` 打印的是转换前的地址且 `exists=true`，但真正给图片加载器的地址是错的，页面一直显示「本」。修复：改为 `if-eqz v0, :cond_d9_local_next`（dexdump 确认 `38 00`，为 0 才继续，非 0 直接 `return-object p0`）。与 EN.q 的 `if-nez` 是同一类错误：**smali 手写分支方向必须逐条用 dexdump 核对，不能凭记忆**。
    - **已适配只剩 14 个**：① v1.2.55/56 为消除「图库暂未同步」把 EN 构造 WM 的 `i=(uj!=null)` 强制改成 `i=true`，破坏了 `WM.g()` 与筛选语义；恢复原版 `if-eqz v7,:cond_10`（uj 非空 i=true，否则 false）。② 更关键：AppCache 快速路径只比较 appsSig/packsSig，没有把图标目录对象 `EN.n`（uj）纳入签名。启动时 `ON.n(null)` 先用空目录跑出 WM（k 为空、候选 base=0、i=false）并写缓存；随后带目录的 `ON.n(uj)` 命中同一缓存直接复用，目录匹配结果永远进不来，导致「已适配」只有用户手动设过图标的 14 个（log 里 `[Style] base=0`、`[AppCache] 缓存命中` 可证）。修复：AppCache 缓存升 v4（`installed_apps_v4.json`），新增 `catalogSig(Object uj)`（uj.a/b/c/d/j + f/g/h/i/k map 大小哈希）写入根字段 `catalog`；`cachedResult(ctx,list,uj)` 规则：当前 uj 非空时必须与缓存 catalog 签名一致才命中，当前 uj 为空时可复用带目录的缓存；目录不一致打印「图标目录状态变化，重新匹配应用」并走完整 EN，EN 结束用 `saveWithCatalog(ctx,list,uj)` 保存（ON.p 的 `saveStateFromC` 沿用已有缓存里的 catalog 签名）；`parseList` 恢复按 JSON 的 i 读取，不再强置 true。
    - **打包页 UnifyRow VerifyError**：`[0x142] copy-reference v14<-v13 type=Long (High Half)`。原版投影内层 Row 在我们替换回调段时删掉了 `sget-object v13, Lo/Dp;->a`（原本在宽寄存器 `iget-wide` 之后把 v13 重新赋为引用），但保留了尾部 `move-object/16 p1,v14; move-object v14,v13`，此时 v13 仍是 Long 高位半寄存器，copy-reference 校验失败。修复：删除这两条无用的 `move-object`（`Mm.w` 只使用 v8..v13，v14/p1 未参与调用），只保留 `move-object v12,v1; move/from16 v13,v16`；dexdump 确认尾部为 `move/from16 v13,v16; invoke-static {v8..v13} Mm.w`。教训：替换 Compose 代码段时必须同时检查被删代码是否顺便重置了后续复用的寄存器类型；宽寄存器（iget-wide/move-wide 写入的 vN/vN+1）之后绝不能把其高位当引用用，除非显式重新赋值。

35. **v1.2.58 打包显示「非原图标 0 个」根因：v1.2.48 起误收窄打包口径**
    - 现象：v1.2.57 打包页「查看与管理打包图标 0 枚」「没有可打包的图标：本机 461 个应用，其中选用非原图标 0 个」，而应用页「已适配 295 个应用」；旧包 `generated-20.apk` 有 298 条映射。
    - 根因：v1.2.47 的 `IconPick.localPackCount` 与 `LocalPack.generate` 判定非原图标是 **l → e → k 三级回退**（`!wm.m` 且 `wm.l` 非空白取 `l`，否则 `wm.e`，否则 `wm.k`，再排除 `"__original__"`）。v1.2.48 为修「只统计实际改过的图标」把它收窄成只看 `wm.l`（用户手动在详情页点过图标的 sourceId），而目录已适配的 295 个应用的图标 id 放在 `wm.e` / `wm.k`，`wm.l` 为空，于是全部被漏掉，计数和打包都变成 0。
    - 修复：在 `IconPick` 新增统一方法 `resolvedIconId(WM)`（`m=true` 或 `__original__` 返回 null；否则 `l → e → k` 取第一个非空白 id），`localPackCount`、`LocalPack.generate`、`packSignature`、`changedSummary` 四处全部改调它；打包数量与打包实际内容用同一口径，按包名去重。恢复后应显示约 295 枚，与「已适配」一致。
    - **铁律**：用户认可的历史口径（v1.2.47 旧包 298 条映射）不要凭「理解」收窄；改动计数/打包口径前先反汇编上一个用户验收通过的版本核对判定条件，且计数函数与实际生成函数必须共用同一个判定方法，不能各写一套。

36. **v1.2.59 首点不生效/统一大小/标题间距/日志增强（v1.2.58 用户四项反馈）**
    - **详情页首次点击图标不生效（再点一次才行）**：日志抓到两次时序证据（联通 `com.sinovatech.unicom.ui`、联通云盘 `com.chinaunicom.bol.cloudapp`）：点击 → `ON.p` 写 `defaultIconPrefs`（`c1.q0`）→ `Match 选择样式`/`Style current=新id` → 几百毫秒内 `Style current=旧id` 回退。根因：`ON` 构造时注册的 `dN.onSharedPreferenceChanged` 监听收到任何偏好变化就把 `ON.n=null` 并 `ON.o(cat)` 触发 `IN` 重扫；`EN.q` 走 `AppCache.cachedResult` 命中用户点击前写盘的旧缓存（`AppCache.saveStateFromC` 在后台线程 `iconhub-appcache-save` 写盘，比监听重扫慢），旧列表写回 `ON.e` 覆盖刚选的新选择。
      - 修复：① Java 侧 `IconPick.noteSelfPrefWrite(pkg,act)` 在 `ON.p` 写偏好前打标记（`ON.smali` 在 `c1.q0` 前插入调用），`IconPick.shouldIgnorePrefChange(on,key)` 在 `dN.smali` 入口判断并忽略 2 秒内同包 key 的自身写入回调（并打印「忽略自身写入触发的偏好回调」/「外部图标偏好变化」日志）；② 兜底：`AppCache.cachedResult` 解析列表后 `reconcileLiveSelections(out)` 用内存 `IconPick.ON_INSTANCE.e.getValue()` 的最新 `l/e/k/i/m` 纠正缓存条目，日志追加「已用内存最新选择纠正=N」；③ `ON.p` 状态提交成功（`qm0.k` 为 true、`saveStateFromC` 后）调 `IconPick.logStateCommitted(pkg,sourceId,state)` 记录该应用最终 `l/e/k/i/m` 与总数（smali 用 `invoke-static/range {v21..v23}` 传 p1/v31/v9，避开循环复用寄存器）。
    - **打包体积 10MB 是否正常 / 是否统一大小**：用户包 `generated-24` 解包核实：295 枚图标全在、无缺图、全 RGBA PNG 无损（192×192×243、256×256×50、293×293×1、219×219×1，总 10.0MB），体积正常；母板 80MB 是全部换成 256 画布且图标多。旧 `IconBake.bake` 仅在主体占比 `<0.90` 时才统一（只烘焙 32 枚，263 枚原样拷贝 192px），确实没做到「开启统一大小就全部统一」。修复：去掉 `ratio>=0.90` 跳过；统一大小开启时**所有图标**按主体 alpha 包围盒等比缩放居中到 256×256 画布的 94%（`renderPlain(...,0.94,256)`），投影仍优先；`bake` 新增 `tag` 重载并逐步记 `[Bake]` 日志（源/主体/占比/缩放/输出大小/失败原因）。预计新版输出全部 256×256，包体积会略增。
    - **「可选图标样式」与列表间距过大**：`LazyColumn` 卡片间距是 `N50(...)+Cd.i(14dp)`（密度 3.25 下约 45.5px，白卡间约 49px）；标题行走 `Mm.m`，其外层 `a->p(4dp,6dp)` 上下留 6dp，且 `Gr0.b` 未显式传 lineHeight、沿用 LocalTextStyle 的大行高（约 24sp），导致标题字形底到首卡约 111px（≈34dp）。修复：复制 `Mm.m` 为 `Mm.m2`（仅标题专用），垂直 padding 6dp→0、两处 `lineHeight` 由 0 改为各自 `fontSize`（`move-wide/from16 v13, v28`），`Vc.smali` 改调 `Mm.m2`；其余 7 处调用 `Mm.m` 的页面不受影响。改后标题字形到上下卡片约 49px，与卡片间距一致。
    - **日志太小/信息不足**：`run-20261230.log` 约 48KB，够用但关键链路缺少逐项证据。增强：① `LocalPack` 每个图标记 `[PackIcon]`（原样拷贝原因/缺图/烘焙异常/旧包恢复/源尺寸/字节数）并汇总 `源图尺寸`/`输出尺寸`/`图标PNG总字节`/`原样拷贝中烘焙未产出` 与「统一大小说明」；② `[Bake]` 逐图标记录处理方式与缩放；③ 点击链路 `[Match]` 起止耗时、`[Action]` 偏好写入/回调忽略/状态提交字段、`[AppCache]` 纠正条数。日志仍按 4MB 切 `.old`、保留 7 份，导出无体积限制。
    - 版本 1.2.59(136)，产物 `SmartisanIconHub-1.2.59-coexist-59.apk`（7,950,321 字节，sha256 `67c5dce4cb04bdfc63ca8c25423a1c6e89bfe9cd0dd99d0f8884d7bc56bdce09`），签名 `926859d2...`、zipalign `-p`、反汇编确认 dN/ON/Vc/Mm.m2/AppCache/IconBake/LocalPack 改动均在包内。
    - 教训：SharedPreferences 监听回调是异步的，自己写偏好再靠监听重扫会与后台写盘竞态；凡自写偏好应带自写标记忽略自身回调，且缓存读取必须用内存最新状态校正。Compose 标题行距不能只看 padding，`Text` 的 LocalTextStyle 默认 lineHeight 会带来额外留白。

37. **v1.2.60 打包统一 512×512 + 保留源图原始分辨率（v1.2.59 用户反馈）**
    - **用户反馈**：打包出的图标包尺寸是 192×192，但源文件有些是 512×512，压缩痕迹太重；要求开启「统一图标大小」时生成的图标也必须是 512×512。
    - **根因**：`PackStore` 把图标按 192 渲染/缓存——`PackStore.fileFor` 写 `cacheDir/packicons/<id>.png` 时用 `loadBitmap(c,id,192)`（即 `decodeEntry(c,e,192)` 把 Drawable 画到 192 画布）；`LocalPack.resolvePng`→`LocalIconStore.capture`→`PackStore.packFile`→`fileFor` 拿到的就是这个 192 缓存，且 `picked_icons` 已有文件就直接复用永不刷新；`IconBake` 统一大小画布还是 256。源图库统计（`icons_mirror`）：192×192×3820、512×512×1067、256×256×206、384×384×78，说明 512 源确实存在但被打包链路压成了 192。
    - **修复**：
      - `PackStore` 新增 `decodeEntryRaw`/`rawBitmap`/`rawFileFor`：优先 `Resources.openRawResource(resId)` 读原始图片字节，PNG/JPEG/WebP 魔数判断后用 `BitmapFactory` 且 `inScaled=false` 原像素解码（不加密度缩放）；XML/矢量/adaptive 图标回退 `Drawable` 按 intrinsic 尺寸绘制（缺省 512、上限 1024）。原图缓存到 `cacheDir/packicons_raw/<id>.png`；`packFile` 优先返回 raw 原图。
      - `LocalIconStore` 目录改为 `picked_icons_v2`（旧 `picked_icons` 仅兜底），`capture` 顺序：raw 原图拷贝 → `PackStore.packBitmap(id,512)` 重绘 → 旧缓存；旧 192 副本不再被复用。
      - `IconBake` 烘焙画布 `size=256→512`（统一大小/投影都输出 512×512，主体仍按 alpha 包围盒占 94% 居中，阴影参数以 `f/256` 比例随画布放大）；`LocalPack.resolvePng` 兜底 `packBitmap(id,512)`，日志改「512×512 画布」；`IconPick` 的「未适配原图」`raw_unadapted` 也从 192 改 512。
      - 行为：开启「统一图标大小」→ 所有图标统一 512×512（512 源保留原清晰度，192 源放大到 512 不会凭空增加细节）；关闭统一大小时按源原始分辨率原样拷贝（不再强压 192）。
    - 版本 1.2.60(137)，产物 `<发布目录>/SmartisanIconHub-1.2.60-coexist-60.apk`（7,950,321 字节，sha256 `1bc701eb59203ebd174e3622709b41d048851c21bd55e711528cdfc07a03a88f`），签名 `926859d2...`、`zipalign -p`，反汇编成品确认 `PackStore.rawFileFor/decodeEntryRaw`、`LocalIconStore` v2/rawFileFor、`IconBake` `const/16 0x200` 与「-> 512x512」日志、`LocalPack` 512 均在包内，v1.2.59 的 dN/ON/Vc/Mm.m2/AppCache 补丁未丢。
    - 提示：512 输出后图标包体积会明显增大（母板 80MB 同因，每张 512 PNG 数百 KB）；`packicons_raw` 与 `picked_icons_v2` 会占应用缓存/私有目录空间，缓存目录可被系统回收。

38. **v1.2.61 候选样式名称/包名/排序修正 + 手动选用保持确认（v1.2.59 日志反馈）**
    - **反馈**：① 相册 `com.vivo.gallery` 可选样式明明有同包名本地图标却排后（图1/图2）；② 选中的本地样式 `图库` 名称与应用名 `相册` 不一致；③ 原子笔记 `com.android.notes` 多个同包本地样式名称各异（原子笔记/便签/笔记）；④ Play 商店 `com.android.vending` 候选中出现显示包名 `com.nubia.neostore` 的项且被自动/旧选为当前；⑤ 补充要求：手动选过的应用图标必须一直保持不变，换/关联本地图标包、手机换其他图标包都不影响，打包也用该图标。
    - **根因**：
      - **名称**：图标包 appfilter 只有 `<item component="ComponentInfo{pkg/act}" drawable="xxx"/>`，没有应用名。`PackStore.buildIndex` 的 `e.label` 先查 `catalogLabel(null, drawable)`，再 `guessLabel(drawable)`（`gallery`→图库、`notes`→笔记、`store`→应用商店），最后才用手机真实应用名。`forPackage` 调 `toWj(e, null, pkg)` 没传应用名 → 详情页显示的是按 drawable 猜的图标语义名（不是图标数据自己写的应用名，也不是被改错；是猜名用作了应用名）。图2 的 `local-d2823fa5aafcaa80` 即 `guessLabel(gallery)`；图3 的 `com.android.notes` 5 个本地样式来自同一图标包/共享 drawable，名称分别是 guessLabel/catalog 结果；图4 的 `local-c7efb5...` 对应 `cn_nubia_neostore` 这个 drawable，被 appfilter 同时绑定给 `com.nubia.neostore` 和 `com.android.vending`（共享 drawable），`Entry.pkg` 只记第一次出现的包名（nubia）→ 在 Play 商店页显示成 `com.nubia.neostore`。
      - **排序**：`IconPick.relevanceRank` 把同包名和同名都算 rank 0，官方目录 base 列表在前 + 本地包追加在后 + `Collections.sort` 稳定 → 官方同名图标（com_htc_album 等）排在本地同包图标前；当前选择 `gallery` 仅因 `buildStyles` 的 `cw` add(0)/沉浸顺序。
    - **修复**：
      - `PackStore.toWj(e, targetLabel, targetPkg)`：`targetPkg` 非空时展示包名直接用 `targetPkg`（共享 drawable 不再显示首个包名），`targetLabel` 非空优先作为显示名；
      - `PackStore.forPackage(pkg)` 取 `IconPick.labelOf(pkg)` 作为应用名，`addUnique` 增 `targetLabel` 参数（`toWj(e, appLabel, pkg)`）→ 同包本地项名称统一为当前应用真实名称（相册/原子笔记/Play 商店），包名统一为当前应用包名；
      - `IconPick.relevanceRank` 分层：本地同包=0 → 目录同包=1 → 同名=2 → 前缀弱关联=3 → 其他=4，本地同包图标必排最前；
      - `LocalPack` 打包日志加 `来源=手动/目录/已适配`（`wm.l` 非空=手动优先）与汇总 `手动选用=N`。
    - **手动选用保持（已核实，未破坏）**：`IconPick.resolvedIconId` 严格按 `l`(手动) → `e` → `k` 取，`m=true`（选回原图标）返回 null；`EN` 每次扫描应用列表后 `withRemembered(WM)` 从 `CUSTOM_PREFS`（key `c:pkg#act`，按包名兜底）恢复 `l`；`AppCache` 序列化/反序列化包含 `l`；`LocalIconStore` 把选用过的本地图标拷到私有目录（v1.2.60 起 `picked_icons_v2`），原图标包停用/卸载后 `LocalIconStore.capture` 仍返回副本，`LocalPack` 用 `resolvedIconId(wm)` 打包。因此换/关联本地图标包、手机换其他图标包均不影响本应用内的手动选择与打包结果。
    - 版本 1.2.61(138)，产物 `<发布目录>/SmartisanIconHub-1.2.61-coexist-61.apk`（7,950,321 字节，sha256 `04a459be4519b56a902dffa5178cd8786a2b8c61f7065c4990460abe122eed6e`），签名 `926859d2...`、`zipalign -p`；反汇编确认 `PackStore.forPackage→labelOf`/`addUnique(...,String,String)`、`IconPick` 新 `relevanceRank`、`LocalPack`「手动选用=」均在包内，且 v1.2.59/60 的 dN/ON/Vc/Mm.m2/rawFileFor/IconBake 512 补丁均保留。

39. **v1.2.62 安装完成后打包页状态不刷新（v1.2.61 日志反馈）**
    - **现象**：系统安装图标包成功（日志 `[Install] 图标包安装结果 status=0 msg=INSTALL_SUCCEEDED`）后，「打包图标包」页仍显示「v27 待安装」与「图标包已生成，正在拉起安装…」，退出重进该页面也不变；`[PackState]` 也只在生成时打印「已安装包版本=25 生成版本=27」，之后没有任何刷新记录。
    - **根因**：打包页状态来自 `YK.f`（`qm0`/StateFlow，数据类型 `HK`：`a`=最新生成包 `Dz`、`b`=已安装版本 long、`c`=生成中/提示文案、`d`=状态文案、`n`=刚生成的待安装包）。生成时 `VK` 依次更新 `c→"正在生成本地图标包…"`、完成后 `d→"图标包已生成，正在拉起安装…"`、`n→dz`（mask 0x1ff3/0x1ff7 保留 `c`）；已安装版本只靠 `YK.n()`→`XK`/`WK` 刷新（`WK` 读 `YK.k()` 的 PackageInfo versionCode + 目录最大生成文件）。安装成功后 `PackInstall.onReceive` 只做 legacy 清理并返回 false，未通知刷新；页面 `LifecycleResumeEffect`（`Ic` i=3 → `YK.n()`）在实际回到页面/重进时也未把状态刷到已安装（且 `XK` 清 `d` 还要求 `HK.c==null`，若 `c` 残留“正在生成…”则 `d` 永不消失）。结果 `HK.a` 已是 v27、`HK.b` 仍为 25/0 → `a.b > b` 判定为「待安装」。
    - **修复**：
      - `IconPick.onGenerated(YK,Dz,boolean)` 开头调用 `rememberYk(yk)`（弱引用 `activeYk`），生成/安装流程都会记录打包页 ViewModel；
      - `PackInstall.onReceive` 在 `!uninstall && status==STATUS_SUCCESS` 分支（legacy 清理后）调用 `IconPick.afterPackInstalled(app)`；
      - `IconPick.afterPackInstalled` 主线程延迟 400ms 执行 `refreshPackStateAfterInstall(yk)`，未就绪每 500ms 重试（最多 6 次）；就绪（`installedPackVersion(yk)` 非 0 且 ≥ 目录最大生成版本）后 CAS 写 `YK.f` 新 `HK`：`a = 取较新者(hk.a, latest)`、`b = inst`、`c=null`、`d=null`、`n=null`（`e..m` 原样保留），页面即从「v27 待安装 / 正在拉起安装…」变为「v27 已安装」、按钮变「已安装最新图标包」置灰；
      - 新日志：`[Install] 图标包安装成功回调：准备刷新打包页状态`、`[PackState] 安装后刷新完成：已安装版本=27 最新生成=27，已清除待安装与正在拉起安装状态`（未就绪/异常也会记录）。
    - 未改 `HK` 原字段口径、`packButtonState`/`packSignature`，v1.2.59–61 的补丁（dN 忽略自身回调、ON 状态提交日志、Mm.m2 标题间距、rawFileFor/512 画布、forPackage labelOf/relevanceRank 等）均保留。
    - 版本 1.2.62(139)，产物 `<发布目录>/SmartisanIconHub-1.2.62-coexist-62.apk`（7,954,417 字节，sha256 `13e9dd36e5fabe383677072c5197113154456c07907a3e7f65cd3d07f58e8076`），签名 `926859d2...`、`zipalign -p` 校验通过；反汇编成品确认 `IconPick.afterPackInstalled/refreshPackStateAfterInstall/rememberYk`、`PackInstall` 调用 `afterPackInstalled` 均在包内。

40. **v1.2.63 应用体积暴涨（383MB）清理（v1.2.62 用户反馈）**
    - **现象**：系统「存储空间」显示 Smartisan Icon 总计 383.40MB（应用 14.98MB、数据 322.99MB、缓存 45.42MB），用户怀疑生成的历史安装包全没删。日志（11:09 导出的 1.2.62 日志）证实：
      - `files/generated_icon_packs/` 下每次打包生成一个完整 APK 且**从不删除**：`generated-25.apk` 13,530,668 字节（10:29 旧 256 画布），`generated-26/27/28/29.apk` 各 41,838,124 字节（10:47/10:49/11:08/11:09，512 画布）；当天 10:29–11:09 就新增约 180MB，加上 v1.2.60 之前的 v1~v24（每个 10MB+）即 323MB 数据的主要来源。
      - `cache/localpack-<nanoTime>/` 是 `LocalPack.generate` 为打包临时落盘的 296 张 PNG，生成结束后代码从未删除；一个目录约 41.8MB，即缓存 45.42MB 的主要来源。且每生成一次就多留一个（系统清缓存后才只剩最近一个）。
      - 其他目录（online_works 30 张作品、online_icons_v2、picked_icons_v2、picked_icons、packicons、packicons_raw、run_logs、导出日志 zip 保留 3 个）不是主因；更新页只打开 GitHub 链接不下载 APK；公共 `Download/SmartisanIconPack/` 保存的 APK 不计入应用数据。
      - 根因：`YK.h()` 只是列目录，所有调用点（WK 刷新、IconPick.packButtonState、LocalPack.generate 取最大版本）都只取最大版本号判断「已安装/待安装」，并没有「要保留历次生成包」的功能；旧包纯属堆积。
    - **修复**：
      - `LocalPack.generate` 改为 wrapper：调用 `generate0`，成功返回后 `cleanupOldPacks(yk.b, yk.d)`；`finally` 里 `cleanupTempCache(cacheDir)`。每次打包只保留版本号最大的 `com.smartisan.iconhub.generated-*.apk`（及 `PackInstall.pendingFile` 指向的待安装包），其余旧包与 `.tmp` 删除，并记录释放 MB。
      - 新增 `LocalPack.cleanupOldPacks(ctx, dir)`、`cleanupTempCache(cacheDir)`（删 `cache/localpack-*`、`cache/lp_*.png`）、`totalSize`、`deleteTree`。
      - 新增 `IconPick.cleanupStorageBackground(ctx)`（`storageCleanStarted` 防重）：后台线程清理历史旧包 + 临时目录 + 旧版 192 缓存 `cache/packicons` + `picked_icons` 中已有 v2 副本的旧文件；然后扫描 `files` 与 `cache` 一级目录占用（≥64KB）按大小排序写入 `[Storage] 存储占用：清理释放=…；files总计=… [generated_icon_packs=…, …]；cache总计=… […]` 日志。调用点：`IconHubApp.onCreate`（`RunLog.init` 之后 `invoke-static {p0}, Lo/IconPick;->cleanupStorageBackground(Landroid/content/Context;)V`）与 `IconPick.registerOn`。
      - 用户升级到 v1.2.63 后首次启动即自动清掉历史 v1~v28 旧包与遗留 localpack 临时目录（预计回收 300MB+），之后每次打包最多只留一份最新 APK（约 42MB）且不再残留临时 PNG。
    - 未改动生成逻辑/文件命名/`YK.h()` 口径与 v1.2.59–62 全部补丁（dN 忽略自身回调、ON 状态日志、Mm.m2 标题间距、512 画布/rawFileFor、forPackage/relevanceRank、安装后刷新状态）；仅把 `LocalPack.generate` 改名 `generate0` 由 wrapper 调用。注意重新编译后 `IconPick` 匿名内部类编号整体变化（新清理线程为 `IconPick$1`，旧 Handler 重试变 `$5`、Comparator 为 `$6`），必须把本次编译产出的全部 `IconPick*.smali`、`LocalPack*.smali` 一起覆盖进 `decoded/smali/o/`，否则内类错位。
    - 版本 1.2.63(140)，产物 `<发布目录>/SmartisanIconHub-1.2.63-coexist-63.apk`（7,954,417 字节，sha256 `ce05ecf66f30fa5bd62abb45b43160688e73d47b832e16396b022bbc20bca00e`），签名 `926859d2...`、`zipalign -p` 校验通过；反汇编成品确认 `IconHubApp→IconPick.cleanupStorageBackground`、`LocalPack.generate→generate0/cleanupOldPacks/cleanupTempCache`、`IconPick$1` 清理线程及所有旧补丁均在包内。

41. **v1.3.0 发布与 GitHub/文档同步（2026-12-30）**
    - 将版本号由 1.2.63(140) 升至 **1.3.0(141)**，产物 `<发布目录>/SmartisanIconHub-1.3.0-coexist-64.apk`（7,954,417 字节，sha256 `277ef1b4f2cefcdaea71f6f9858868293c912203865de02f20c15ab76591b08d`，签名指纹 `926859d2…`，`zipalign -p` 校验通过）。
    - GitHub 仓库 `ODDSTEP/Smartisan-original-launcher` 上一个 Release 停在 v1.2.36(113)，因此创建 Release **v1.3.0** 并上传 APK；更新日志按“基于 v1.2.36、累积 v1.2.37→v1.3.0 全部更新”撰写（界面/匹配/打包/安装/缓存/日志/稳定性），同时写入 `update.json.notes`、`docs/free-app/CHANGELOG.md`（逐版本 1.2.37–1.3.0 全部行）、README 与 `docs/free-app/README.md`。
    - 同步文档：README.md 下载/校验信息更新为 v1.3.0（141 / coexist-64 / sha256）；`docs/free-app/README.md`、`UPDATE_CHECK.md` 同步版本示例；新增 `docs/free-app/DEVELOPMENT_RULES_AND_MEMORY.md`（本铁律与理解记忆文档脱敏同步版，去掉本地绝对路径）；`docs/INDEX.md` 增加入口。
    - 项目简介开头新增服务公告：服务器被盗版团伙钻漏洞，频繁传输数据并上传大量脏数据干扰服务器，服务器已关闭并部署安全措施，预计 2027-01-28 之后恢复；仅影响在线功能，本地功能不受影响（README.md 与 docs/free-app/README.md 顶部）。
    - 同步开发数据仓库 `ODDSTEP/Smartisan-original-launcher-dev-stats`：更新 `scripts/gen_stats.py` 的版本表/构建说明至 coexist-64 / 1.3.0，重算统计并推送。
    - 铁律：发布前核对 `update.json` 的 `versionName/versionCode/sha256/downloadUrl/pageUrl` 与 Release 资产一致；公开文档不得含本地路径/邮箱/token；GitHub Release 资产文件名与 `update.json` 下载 URL 必须逐字匹配。

42. **README / 修改版说明功能描述校对（2026-12-30）**
    - 核对 v1.3.0 实际行为后，发现 README 第 2–8 节与 `docs/free-app/README.md` 主要改动表存在多处旧版描述，已重写：
      - 候选与详情页：旧文「可选图标样式只保留同包名/同应用名」「详情页候选横列原地切换」「IconPickGalleryActivity 重写」已失效；改为同包名目录 + 本机全部图标包全量候选、按本地同包名→目录同包名→同应用名→前缀弱关联→其他排序，v1.2.37 起恢复原生详情页与列表、停用自建页面。
      - 匹配：明确应用名只认精确同名与语义别名，取消名称相似度推荐；同包名全部展示。
      - 打包：只打包本机已安装且当前选用非原图标的应用（每应用 1 枚）；独立包名 `com.oddstep.smartisaniconhub.iconpack`（「锤子图标」）；支持投影与统一大小（全部图标缩放居中到 512×512 画布 94%），保留源图分辨率；手动选用始终保留并优先用于打包；自动清理历史包与临时目录。
      - 在线功能：后端、在线图标库、云端互动、日志上传等全部标注「当前暂停，预计 2027-01-28 之后恢复」；删除公开文档中的本地开发目录 `cb/iconhub_new/` 路径；签名覆盖版本由 1.2.19~1.2.35 更正为 1.2.19~1.3.0。
      - 日志与检查更新：日志说明更新为逐图标打包/烘焙/点击/缓存纠正日志、`[Storage]` 占用日志、4MB 滚动保留 7 份、导出无上限；检查更新说明补充 update.json 四镜像兜底。
    - 仅文档更新，不改 APK（仍为 v1.3.0 / versionCode 141）；同步 GitHub main 并移动 v1.3.0 tag，Release 正文的累积更新日志无需改动。

43. **独立图标包「Smartisan图标包·5198枚」v1.0.4 关联修复（2027-01-01）**
    - 背景：用户重申原话要求改的是这个独立图标包（不是 App）：很多本地应用（设置、文件管理等系统 App 及很多第三方软件）无法关联到图标包里的图标；且同包名有多枚图标时应优先第 1 个。
    - 根因：v1.0.3 的 appfilter 虽有 4797 条，但 100% 是 `ComponentInfo{pkg/pkg}`，activity 与包名不同的应用在严格按组件匹配的桌面上匹配不到；同时用户实机 295 个已选图标应用中有 132 个包名不在图标库里（系统别名缺失、改版/渠道包、新版第三方应用）。
    - 修复（不新增图标、仍 5198 枚、label 不变）：
      - 保留 v1.0.3 的 4797 条基线（同基础包名只留第 1 个图标：如 QQ 用 `com_tencent_mobileqq`、微博用 `com_sina_weibo`、支付宝用 `com_eg_android_alipaygphone`）；
      - 新增 49 条别名映射到 5198 现有图标：vivo/Android 文件管理（`com.android.filemanager`→`cn_nubia_myfile`）、指南针→coloros compass、钱包→mipay wallet、健康→heytap health、i管家→nubia security、Tips→oplus tips、翻译→coloros translate、扫码→flyme scanner、智慧家居→huawei smarthome、遥控→candl athena/锤子万能遥控、三星扫描→camera；锤子便签·改、一步→sidebar、复古时钟/音乐/天气→smartisanos 时钟/音乐/天气、锤子音乐；粉笔招教/搜题、PixEz/Pixivic、第五人格渠道、UU远程、小条、应用分享、纪念碑谷1/2、EhViewer、Fungus、主题商店、Canva、笔趣阁×2、酷狗概念版、迅雷浏览器、Clash Meta、MoboPlayer、小鸡模拟器、悟饭、ZArchiver Pro、MT管理器 Canary、百度网盘下载、翻页时钟、健身等；其中约 28 条经 24×24 感知哈希确认与用户所选图标同图（dist<0.006）。
      - 用用户上传的 `com.smartisan.iconhub.generated-24.apk`（295 个实机应用 appfilter）提取真实 `pkg/activity`：212 个已映射应用改为真实组件（`com.android.settings/com.android.settings.Settings`、`com.android.filemanager/com.android.filemanager.FileManagerActivity`、`com.tencent.mobileqq/com.tencent.mobileqq.activity.SplashActivity`、`com.tencent.mm/com.tencent.mm.ui.LauncherUI` 等），其余 4634 条保留 `pkg/pkg` 供桌面包名兜底；无重复包名，所有 drawable 均存在。
      - 覆盖用户 295 个已选图标应用中的 212 个；剩余 83 个在 5198 图标库中确实没有对应图标（如即梦AI、智谱清言、QooApp、Steam++、当贝市场、孔夫子、联通云盘、WorkBuddy、Trae、vivo空间等系统组件），未强行错配。
    - 版本 v1.0.4 / versionCode 4，产物 `<发布目录>/Smartisan-IconPack-5198-v1.0.4.apk`（267,412,847 字节，sha256 `1894230888299464ad0530c651c05314a2d05d3f31a03a147c0dfa0d732c839f`），签名 `31454a21...`（CN=Icon Free Pack）、`zipalign -p` 通过；v1.0.3/v1.0.2/原始包保留。未改 App、未同步 GitHub（未获命令）。

44. **独立图标包「Smartisan图标包·5198枚」v1.0.5：补全 295 个实机应用，避免未适配图标被裁切/套圆角背景（2027-01-01）**
    - 现象：用户反馈“没有适配图标、使用默认图标的应用，被裁切或加了圆角矩形背景”，要求原样显示。
    - 根因：v1.0.4 已给 49 个系统/品牌别名，但用户实机已选图标的 295 个应用中仍有 83 个在 5198 图标库中无图标；这些包不在 appfilter 里，桌面把它们当“未适配默认图标”，按自身规则裁切/套圆角底。要避免，必须在图标包里显式映射这些包并提供图标。
    - 修复（v1.0.5）：从用户上传的 `com.smartisan.iconhub.generated-24.apk` 取出这 83 个应用的已选图标 PNG（192×192，多数为官方样式），按 `ic_<包名>_<hash>` 放进 `res/drawable-nodpi/`，并在 `assets/appfilter.xml` 用真实 `pkg/activity` 组件映射到该 drawable；appfilter 由 4846 → 4929 条，drawable 5199 → 5282（5198 基础 + 83 补全 + ic_launcher），覆盖用户 295/295 个已选图标应用；仍保留同基础包名首图标优先；label 仍为「Smartisan 图标包 · 5198 枚」（未改名，基础 5198 + 83 补全）。
    - 版本 v1.0.5 / versionCode 5，产物 `<发布目录>/Smartisan-IconPack-5198-v1.0.5.apk`（270,505,458 字节，sha256 `c93a5714b09becfc89377f3527c4402dc0b834e5ab8993e87449965e66985e16`），签名 `31454a21...`、`zipalign -p` 通过；无重复包名、所有 drawable 存在。构建仍用 apktool 解码目录 `/tmp/pack104` → 改 appfilter/加 PNG/`apktool.yml` 升 5/1.0.5 → `apktool b`（约 14 分钟）→ zipalign → apksigner。
    - 边界：不在用户 295 个已选图标列表内、且 5198 基线也没有的其他安装应用，仍会被当未适配；如用户反馈具体包名，再按其原图标补 entry。未改 App、未同步 GitHub。

45. **App v1.3.1：联系人文案/候选清理、图库选图标改用当前应用、打包进度显示；5198 包 v1.0.6 修正联系人图标（2027-01-02）**
    - 用户反馈（日志 `run-20270101.log`，App v1.3.0）：
      1) 联系人页仍有 5 款样式，4 款是听筒图标（`com.android.contacts` 在本地图标包里被映射成听筒）；
      2) 本地图标包图库搜索“联系人”只出几个；
      3) 在联系人详情里打开本地图标包搜索并点图标，结果日志 `[Action] 设为图标 app=top.eqgse.izjrku icon=local-cbcc40e4c5e24bd6 name=联系人`——竟关联到 91短视频；
      4) 打包页只显示静态“正在生成本地图标包…/生成中…”，无进度。
    - 根因：
      - 联系人：5198 包 `com.android.contacts` 映射的 `com_android_contacts.png` 本身是白色听筒；其他本机图标包也把 vivo 的“电话与联系人”映射成听筒；`isPhoneLikeEntry` 先判 `联系人` 再判 `电话`，导致“电话与联系人”漏过；图库搜索只按名称/包名/拼音，不按包名反查中文名；seed `search-index.json` 里 htc/jbapps 联系人无“联系人”词。
      - 91短视频：`IconPick.applyMatchIcon` / `restoreOriginalIcon` 用静态 `matchWm`（上次由 91短视频 23:42 设置），而原生联系人详情页只通过 `buildStyles` 更新了 `curPkg/curAct`，`matchWm` 仍是旧应用。
      - 进度：`LocalPack.generate0` 未更新状态流 `HK.c`（母版 NK 原来有“正在烘焙投影并准备图标 1 / 302”写法）。
    - 修复（App v1.3.1 / versionCode 142）：
      - `IconPick`：新增 `findWmByPkg`、`currentTarget`、`bindMatchToTarget`；`applyMatchIcon`/`restoreOriginalIcon` 优先用 `curPkg/curAct`，找不到 WM 时重建 WM 并写回 `matchWm/matchLabel`，日志记录 `from=curPkg/matchWm` + `act`；`buildStyles` 对联系人注入 seed 目录 6 个通讯录图标（com_google_android_contacts、com_smartisan_contacts、com_htc_contacts、com_jbapps_contact、com_jbapps_contactpro、com_sonyericsson_android_socialphonebook）。
      - `PackStore`：`forPackage` 对联系人不再并入本地图标包条目（改用目录 + 当前选用）；`isPhoneLikeEntry` 改为先判电话词/拨号包名（“电话与联系人”也算电话）；`scoreEntry` 增加“包名→中文应用名/标签”匹配（`IconPick.isContactsPkg→联系人` 或 `catalogLabel/labelOf`）；`search` 对联系人查询过滤电话类条目。
      - seed `assets/seed/icons/search-index.json`：给 6 个 contacts 图标补充“联系人/通讯录/Contacts/contact/lianxiren/lxr/tongxunlu/txl”词与 names/keywords。
      - `LocalPack`：新增 `publishProgress(YK,String)` 用 `qm0.k` CAS 更新 `HK.c`；逐图标发“正在烘焙图标(i/N)”（未开统一大小发“正在处理图标(i/N)”），开始时 `(0/N)`，打包前发“正在打包图标包(1/1)”；UI 原本就渲染 `HK.c`，未改 UI smali。
      - 独立包 v1.0.6：`/tmp/pack104/assets/appfilter.xml` 将 `com.android.contacts/com.android.dialer.TwelveKeyDialer` 的 drawable 从 `com_android_contacts` 改为 `com_google_android_contacts`（蓝色通讯录），versionCode 6 / 1.0.6；重编→zipalign→apksigner，签名仍 `31454a21...`。
    - 产物与校验：
      - App `<发布目录>/SmartisanIconHub-1.3.1-coexist-65.apk`（7,933,937 字节，sha256 `c4c47cf6adaca95a94bc7848ec8b280a4bb9d17e9bb4bef613e5312343b3e173`，签名 `926859d2...`、zipalign -p 通过）；反汇编确认 `currentTarget/bindMatchToTarget/publishProgress/正在打包图标包` 与搜索词已进包。
      - 独立包 `<发布目录>/Smartisan-IconPack-5198-v1.0.6.apk`（270,505,458 字节，sha256 `180b6d2e0781b7374c8058e57c1c35c8421aa1bcb334709fe0a26471c2f3c517`），appfilter 4929 条、`com.android.contacts` 已指向 `com_google_android_contacts`。
      - 未同步 GitHub（未获命令）。

46. **App v1.3.2：彻底禁止图标包变化时自动清空手动选择（2027-01-02）**
    - 用户暴怒反馈（铁律 4 第 N 次重申）：只要在软件里手动选过图标（原版样式或第三方图标包样式），以后重新关联图标包、手机端换图标包、任何操作都不能改变这个选择，除非用户手动改；但应用一直在“自动给我换图标”，把之前选好的全部换掉。
    - 日志证据（`run-20270102.log`，App v1.3.1，pid 17212）：00:30:54-57 用户在关联图标包页变更图标包后，连续出现两条破坏性日志——`[PackState] 图标包选择已变化：清空旧的应用图标选择，准备重新匹配`（`onPacksChanged`）与 `[PackState] 检测到手机图标包变化（6 个），已重置应用图标匹配`（`syncInstalledPacks`）；随后 00:31:03 起 `top.eqgse.izjrku` 的 current 从手动选的 `local-cbcc40e4c5e24bd6` 变成自动匹配的 `local-78fffb083cd72f28`，用户被迫逐个重选（com.alibaba.wireless / com.alicloud.databox / com.smartisanos.notes×2 / com.smartisan.notes / com.dianping.v1）。
    - 根因：`IconPick.clearSelectionPrefs()` 会 `clear()` 三个 prefs：`app_default_icon_prefs`（手动选择主存储，ON.p 写入、扫描时经 c1.q0 恢复 l/m）、`iconhub_custom_picks_v1`（`remember()` 手动选用记录，扫描时经 `withRemembered` 恢复 l）、`iconhub_match_ctx_v3`（瞬态匹配上下文）。它被两处调用：① `onPacksChanged()`（关联图标包页 PackPickerActivity$5$1 变更图标包时）；② `syncInstalledPacks()`（手机已装图标包列表/更新时间签名变化时，refreshApps/syncAfterIconChange 都会调用）——任何图标包安装/更新/启用变化都会把手动选择全部清空，再重扫后按新包自动匹配，桌面图标随之被换。
    - 修复（App v1.3.2 / versionCode 143）：
      - `clearSelectionPrefs()` 只保留清瞬态 `iconhub_match_ctx_v3` 与内存 match 状态；**绝不清** `app_default_icon_prefs` 与 `iconhub_custom_picks_v1`，方法注释写明铁律。
      - `onPacksChanged()` 不再清选择：只 `PackStore.invalidate()` + `refreshApps()`，日志改为「图标包选择已变化：重新匹配，手动选用的图标保持不变」。
      - `syncInstalledPacks()` 变化时只 `PackStore.invalidate()` + 重新匹配，日志改为「检测到手机图标包变化（N 个），已重新匹配，手动选用的图标保持不变（保留 X 条手动选择）」并计数 `iconhub_custom_picks_v1` 条目数便于验证。
      - 图标包变化后重扫仍会重算 e/k（自动匹配跟随新包），但 l/m 经 `withRemembered` 与 saved 偏好原样恢复，resolve 顺序 l→e→k 保证手动选择永远优先；`app_default_icon_prefs` 字符串已从 IconPick.smali 消失（grep=0），旧两条清空日志串也已消失。
    - 版本 v1.3.2 / versionCode 143；产物 `<发布目录>/SmartisanIconHub-1.3.2-coexist-66.apk`（7,933,937 字节，sha256 `7a25fc45a2f48eef422d7179e1f6d848b2174f31f8f88f921543688c6ee9d94f`），签名 `926859d2...`、`zipalign -p` 通过；反汇编复核 `clearSelectionPrefs` 仅引用 `iconhub_match_ctx_v3`、`app_default_icon_prefs` 在 IconPick.smali 出现 0 次、新旧日志串符合预期。v1.3.1/v1.3.0 保留。未改独立图标包；未同步 GitHub（未获命令）。

47. **App v1.3.3：搜「电话」、自动匹配同包名优先、隐藏样式、来源徽章、关于页版本号/间距（2027-01-02）**
    - 用户反馈（日志 `run-20270102.log` 00:50-01:05，App v1.3.1）：
      1) vivo「电话与联系人」（com.android.contacts）在应用列表搜索「电话」搜不到——应用列表里它的名字被 `matchLabelFor` 改成了「联系人」；
      2) 应用页候选样式第 1 个是别的应用的图标（蛋蛋模拟器候选第 1 是 com.xiaoji.egggame「小鸡模拟器」、火星搜题候选第 1 是粉笔 servant 图标），自动匹配也不选同包名的；日志确认候选第 1 位=「当前选用」注入（手动改选后新选择跳到第 1 位），真正问题是自动匹配（c1.R→uj.a）挑错了图标；
      3) 91短视频候选里多出一枚蓝色联系人头像占位图（经查 5198 包 appfilter 无 top.eqgse 条目，来源是手机上第三方图标包对 91短视频 的错误映射），用户要求能手动隐藏样式；
      4) 图标详情页对第三方图标包图标显示「Smartisan 官方来源」「已发布」徽章（Pq.p 默认返回 OFFICIAL）；
      5) 关于页版本号显示 1.2.25 且与上下间距不等（Q5 硬编码 + 24dp 卡片间距）。
    - 修复（App v1.3.3 / versionCode 144）：
      - 搜索/名称：`matchLabelFor` 对 com.android.contacts 把「电话/拨号/联系人/电话与联系人」统一显示为「电话与联系人」（vivo 实际名称），搜「电话」「联系人」都能命中。
      - 自动匹配同包名优先：`uj.a` 末尾新增 `IconPick.sortCandidates(list, pkg, null)`（所有 uj.a 消费方——自动匹配 c1.R、候选页——都拿到同包名优先的顺序）；`relevanceRank` 增加借用图标降级：候选的包名列表除目标包外还绑着其他应用的（如 5198 里 souti→servant 共享条目）降为 rank 3，只绑当前应用的图标 rank 0。
      - 隐藏样式（新功能）：新增 `iconhub_blocked_styles_v1` 存储 + `blockStyle/blockedStyles/filterBlocked/filterBlockedUj`；点「使用原图标/恢复默认」时（`resolveCustomId` original 分支与 `restoreOriginalIcon`）清除该应用手动图标记录（`forget`）并把当前样式（l/remembered/e/k）拉黑；`uj.a` 末尾与 `buildStyles` 过滤被隐藏样式（当前选用除外），自动匹配也不会再选中它们；日志 `[Style] 已隐藏样式 app=… id=… 已隐藏=N`。误点的 custom 与第三方图标包占位图都可通过「使用原图标/恢复默认」隐藏；想恢复可从图标包图库搜索重新设为默认。
      - 来源徽章：`UJ` 枚举新增 LOCAL(2)「图标包来源」；`Pq.p` 对 sourceId 以 `local-` 开头的条目返回 LOCAL；详情页状态药丸（hE.i）对 AH.j==LOCAL 显示新资源 `icon_detail_status_local`「本地图标包」（0x7f0a03c7，绿青色），不再显示「Smartisan 官方来源」「已发布」。
      - 版本号：关于页 Q5「1.2.25」→「1.3.2」为字符串硬编码（本次一并改为 1.3.2 与 versionCode 语义对齐——注意 Q5 显示的是 About 页自有字符串，升版时需同步改 Q5/D9/Ji/si 四处）；间距：版本文字与卡片间距 0x18(24dp)→0x12(18dp)，与标题→版本间距一致；D9 User-Agent、Ji X-App-Version(96→143)、si 崩溃报告(1.2.25 (102)→1.3.2 (143)) 同步更新。
      - 5198 包无需改动：蓝色头像不来自 5198（无该条目），不改 v1.0.6。
    - 产物 `<发布目录>/SmartisanIconHub-1.3.3-coexist-67.apk`（7,933,937 字节，sha256 `fc2675ca0cc81bfda54bff6dfcc0cb4d9393ebfd6d43f6007080992fcd03e5fa`），签名 `926859d2...`、`zipalign -p` 通过；反汇编复核 uj.a 排序+过滤、UJ LOCAL、Pq/hE 徽章分支、Q5/D9/Ji/si 版本串、IconPick 隐藏样式与手动保留逻辑全部在包内。未同步 GitHub（未获命令）。

48. **App v1.3.4：修复 v1.3.3 的"图库暂未同步"永不恢复 + 关于页版本号实时读取 + 间距校正（2027-01-02）**
    - 用户反馈（日志 `run-20270102.log` 02:00 会话，App v1.3.3）：1) 关于页仍显示 1.3.2（v1.3.3 把 Q5 硬编码改成 1.3.2，升版后又不一致），要求实时读取；2) 更新后大量应用"图库暂未同步"且不再自愈，123云盘详情页退化为「未适配应用」页、看不到可选图标样式；3) 本地图标包图标的详情页仍显示「已发布」徽章（v1.3.3 徽章修复未生效）；4) 版本文字与上下间距仍不相等。
    - 根因：
      1) **状态污染循环（主因）**：升级后应用列表签名变化（matchLabelFor 改名「电话与联系人」导致 appsSig 变化）触发全量重匹配；两个扫描线程竞速——无目录线程（catalogSig=none）把内存状态的 e/k 全部置 null 并提交，覆盖了带目录线程的好状态；随后 `AppCache.reconcileLiveSelections` 把内存的空 e/k「纠正」进缓存返回值（日志 `已用内存最新选择纠正=469`），后续扫描缓存命中复用被污染列表，形成"内存 null → 污染缓存 → 命中复用 → 一直 null"的死循环，不再自愈。
      2) uj.a 被插入 sortCandidates/filterBlockedUj 后出现 base=6→1 的退化（91短视频/阿里巴巴候选从 6 条变 1 条），与污染叠加导致详情页候选为空；插入点行为未完全探明，回滚恢复 v1.3.1 已知良好行为。
      3) 徽章：LP.j 传给 Pq.p 的 p0=wj.a()（sourceId），v1.3.3 只检查了 p1，local- 前缀未命中，LOCAL 分支不生效。
      4) 间距：Gr0.b 的 J 参数是 TextUnit（Lu0.e 打包字号），不是 padding；真实间距是修饰符 padding——标题 12dp、卡片 24dp（v1.3.3 改 18dp 仍不等）。
    - 修复（App v1.3.4 / versionCode 145）：
      - `AppCache.reconcileLiveSelections` 只纠正 l/m（用户手动选择），**绝不同步 e/k/i**（注释写明 v1.3.3 事故根因）；缓存文件从未被写坏（污染只发生在返回列表），所以装上 v1.3.4 后下一次扫描缓存命中即返回完好 e/k 并提交状态，自动恢复同步。
      - 回滚 `uj.a` 末尾的 sortCandidates/filterBlockedUj 两处插入（smali 恢复 v1.3.1 原样）；同包名优先展示仍由 buildStyles 末尾的 sortCandidates 承担；隐藏样式过滤仍在 buildStyles（带当前选用豁免）。
      - 关于页版本号实时化：IconPick 新增 `appVersion()`（PackageManager 读取 versionName，异常回退 "1.3.4"），Q5 版本 Text 由硬编码 const-string 改为 `invoke-static {}, Lo/IconPick;->appVersion()`；以后升版关于页自动跟随。D9 UA / Ji X-App-Version / si 崩溃报告同步 1.3.4 / 145。
      - 间距：卡片容器 padding 18dp→**12dp**，与标题的 12dp padding 一致，版本文字上下间距相等（Gr0.b 的 18/12 是字号，勿再误改）。
      - 徽章：`Pq.p` 先查 p0 再查 p1 的 `local-` 前缀，LOCAL「图标包来源」与 hE 的「本地图标包」药丸对本地图标包图标生效。
    - 教训（新增铁律）：**AppCache.reconcile 只允许同步用户手动选择字段（l/m），任何情况下不得把内存 e/k/i 写入缓存返回值**；uj.a 是目录核心汇聚点，禁止在其尾部插入无 try-catch 保护的辅助调用，改动必须先在本地验证 base/total 日志不退化。
    - 产物 `<发布目录>/SmartisanIconHub-1.3.4-coexist-68.apk`（7,933,937 字节，sha256 `0d97e93d5ad1fca219df6b455c39f0eb5e56f8010f5880e443770c289c401a4a`），签名 `926859d2...`、`zipalign -p` 通过；反汇编复核 uj.a 已回滚、reconcile 仅 l/m、Q5 动态版本+12dp、Pq p0/p1 双查、uw/D9/Ji/si=1.3.4/145 全部在包内。未同步 GitHub（未获命令）。

49. **App v1.3.5：缓存自愈（暂无适配资源）、关于页间距像素级校准、「已发布」→「已收录」（2027-01-02）**
    - 用户反馈（截图 02:31-02:33，App v1.3.4）：1) 关于页「版本 1.3.4」与上方文字、下方卡片间距仍不相等；2) 应用列表大量应用显示「暂无适配资源」（123云盘/1Password/4K Video Downloader/51浏览器/爱发电等），但点「请求适配」提示「在线图库已存在此应用图标（共 5 款样式）」，前往图库能看到全部候选——目录与图标包数据都是好的，只有状态层 e/k 是 null；3) 本地图标包图标详情页仍显示绿色「已发布」药丸（「图标包来源」徽章与「资源状态=本地图标包」已生效）。
    - 根因：
      1) **缓存文件在 v1.3.3 会话被写坏**：02:04 用户点击后 saveStateFromC 把当时内存里的污染状态（e/k=null）落盘；v1.3.4 的 reconcile 修复只阻止继续污染，但缓存命中的仍是坏数据（02:30:55 缓存命中且无纠正日志）→ 大量应用「暂无适配资源」。
      2) 间距：像素测量（1000354692.jpg，密度≈2.75）——标题底 800px、版本文字 820-848px、卡片顶 894px → gap1=20px≈7dp，gap2=46px≈17dp，差约 9-10dp；此前改卡片 padding 的模型有误（gap2 含卡片自身约 4.7dp 额外间距），改为给版本文字单独加顶部 padding 精确补齐差值。
      3) 「已发布」药丸来自 wL.PUBLISHED（hE.i 的 AH.k 分支），AH.j 链路（Pq.p→LP.j:18812）在该详情页构建路径未覆盖 LOCAL；不再追链路，直接改资源文案。
    - 修复（App v1.3.5 / versionCode 146）：
      - **缓存自愈**：AppCache.VER 4→5（v5 注明 v1.3.3 污染事故），首次扫描对旧缓存全部 MISS → 全量重算（带目录+图标包）→ e/k 恢复 →「暂无适配资源」消失；手动选择存于 prefs（app_default_icon_prefs / iconhub_custom_picks_v1），重算后经 withRemembered/saved 恢复，不受影响。
      - **间距**：版本 Text 的 modifier 由 null 改为 `a.r(Modifier, 0f, 9f, 0f, 0f)`（top=9dp，PaddingElement 参数序 start/top/end/bottom），gap1 20px+25px≈45px ≈ gap2 46px，两侧几乎完全相等；卡片与标题 padding 保持 12dp 不再乱动。
      - **药丸文案**：资源 `icon_detail_status_published`「已发布」→「已收录」（hE/tE 引用处同改）；语义中性，不再对本地资源谎称发布。
      - 版本 1.3.5 / 146：uw/D9/Ji/si/appVersion fallback 同步。
    - 教训：改间距必须先像素级测量（密度≈2.75，卡片 inset 39px）；缓存版本号升版是污染类事故的标准自愈手段（代价：首次扫描全量重算几秒）。
    - 产物 `<发布目录>/SmartisanIconHub-1.3.5-coexist-69.apk`（7,933,937 字节，sha256 `a1a5885f3f44598e2d21cefc42e7dd0dabeb62af9f267e3cb9624aec907ed07f`），签名 `926859d2...`、`zipalign -p` 通过；反汇编复核 VER=0x5、Q5 4815-4821 padding 注入、已收录文案、1.3.5/146 全部在包内。未同步 GitHub（未获命令）。
