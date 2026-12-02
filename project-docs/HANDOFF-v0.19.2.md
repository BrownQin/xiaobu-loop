# 会话上下文交接 · v0.19.2（已发布）

> 生成时间：2026-11-28
> 用途：沙箱频繁重置，本文件用于在本地电脑继续开发与发布。
> 仓库：https://github.com/BrownQin/xiaobu-loop
> 当前分支：`trae/agent-8JamIe`
> 当前提交：`b971a0b`（本地构建 + 发布文档；v0.19.2 代码提交为 `075ec58`，均已推送）
> 已发布版本：`v0.19.2`（tag 在 `b971a0b`），前序 `v0.19.1`（`57701a5`）
> 当前版本：`v0.19.2` / versionCode 25（已编译、单测 21/21、签名打包、GitHub Release 与飞书归档均完成）
> APK SHA-256：`ec78081dd54b9db51f1381fa4d38d10a59062a07fab781fcc8a658b17eaeaefc`（1,908,592 B）
> 本地环境：`D:\src\dsh_workshop\xiaobu-loop`；JDK 17 / Gradle 8.5 / SDK 34 见第八节补充

---

## 一、现在到底做到哪一步

### 已完成
- v0.19.1 已发布，用户确认「读题有声音了」。
- v0.19.2 的代码改动已完成并提交到 `075ec58`：
  1. **朗读与声音收进家长后台**
     - 新增家长页 `VoiceSettingsScreen`：试听、语速（慢/正常/快）、媒体音量、语音引擎状态、跳系统声音设置 / 文字转语音设置。
     - 管理页新增入口：`说明 → 🔊 朗读与声音`。
     - 孩子答题页不再显示大块设置卡片，只在失败时留一行轻提示，引导家长去「管理 → 朗读与声音」。
  2. **「锚点密度」改名为「知识点覆盖」**
     - 管理页入口改为 `🗺️ 知识点覆盖`，说明改为「看题库家底：每层有没有足够题目」。
     - 页面标题「知识点覆盖」，副标题「看题库家底，不是孩子成绩」。
     - 增加三段白话说明：
       - 这张表看的是题库，不是孩子成绩；
       - 绿=够用（≥2 题），红=题太少，练几轮会重复；
       - 记忆=记住；理解=懂为什么；应用=会解题。
     - 表头和 CSV 的「锚点」改为「知识点」。
     - 文件名改为 `知识点覆盖-时间.csv`。
  3. 版本号已升到 `0.19.2` / `versionCode 25`，`VersionHistory` 已加 0.19.2 条目。

### 未完成（本地继续）
- **没有编译过 0.19.2**。沙箱中途被重置，Gradle/SDK 重建后又被打断。
- 未跑单测、未 assembleRelease、未签名验证、未打 tag、未发 GitHub Release、未上传飞书、未登记飞书发布记录。
- `CHANGELOG.md`、`README.md`、`project-docs/README.md` 的 0.19.2 文案与哈希还没写（等 APK 出来再填）。
- `main` 仍停在 v0.17.3（`86925a1`），未合并；不要 force-push。

---

## 二、v0.19.2 涉及的文件

相对仓库根目录：

- `android-app/app/build.gradle.kts`
  - `versionCode = 25`，`versionName = "0.19.2"`
- `android-app/app/src/main/java/com/learningloop/app/data/VersionHistory.kt`
  - 新增 0.19.2 更新说明
- `android-app/app/src/main/java/com/learningloop/app/ui/parent/VoiceSettingsScreen.kt`（新增）
  - 家长端朗读检查与设置页
- `android-app/app/src/main/java/com/learningloop/app/ui/parent/ManageScreen.kt`
  - 新增 `onOpenVoice` 参数与「朗读与声音」入口
  - 「锚点密度」改名「知识点覆盖」
- `android-app/app/src/main/java/com/learningloop/app/ui/parent/AnchorDensityScreen.kt`
  - 标题、说明、表头、CSV 名称改为「知识点」
- `android-app/app/src/main/java/com/learningloop/app/ui/child/QuizScreen.kt`
  - 移除大块设置卡片与系统设置按钮，保留一行轻提示
- `android-app/app/src/main/java/com/learningloop/app/MainActivity.kt`
  - 新增 `Screen.VoiceSettings`、`openVoiceSettings()`、返回处理与路由

---

## 三、本地环境准备

项目使用：

- JDK 17
- Android SDK：`platforms;android-34`、`build-tools;34.0.0`
- Gradle 8.5（项目没有 `gradlew`，需本机安装 Gradle 8.5）
- AGP 8.2.2 / Kotlin 1.9.22 / KSP 1.9.22-1.0.17

### 1. 拉代码

```bash
git clone https://github.com/BrownQin/xiaobu-loop.git
cd xiaobu-loop
git checkout trae/agent-8JamIe
git pull
```

### 2. 配置 SDK

在 `android-app/local.properties` 写入本机 SDK 路径，例如：

```properties
# Windows
sdk.dir=C\:\\Users\\你的用户名\\AppData\\Local\\Android\\Sdk

# macOS / Linux
sdk.dir=/Users/你的用户名/Library/Android/sdk
```

### 3. 配置签名

签名文件与密码在飞书云空间：

- JKS：file token `GXw0b0IzFojKQjxprPacaQ8a6gg`
  - https://my.feishu.cn/file/GXw0b0IzFojKQjxprPacaQ8a6gg
- keystore.properties：file token `RGKgbfJ5eoaL5GxZXpAc3R2C6qe`
  - https://my.feishu.cn/file/RGKgbfJ5eoaL5GxZXpAc3R2C6qe

把 JKS 放本机（例如 `signing/xiaobu-release.jks`），把 `keystore.properties` 放到 `android-app/keystore.properties`，并改成本机路径：

```properties
storeFile=/绝对路径/xiaobu-release.jks
storePassword=从飞书文件里取
keyAlias=xiaobu
keyPassword=从飞书文件里取
```

要求：必须沿用原证书（`CN=Xiaobu`，SHA-256 `39be685a3eac331127cfaf095da983834155d8391f31b154482bf8bd72f1b929`），否则老用户不能覆盖安装。

> `keystore.properties` 与 `local.properties` 都已在 `.gitignore`，不要提交。

---

## 四、本地构建与测试命令

在 `android-app` 目录执行：

```bash
# 全量单测（21 项）
gradle :app:testDebugUnitTest

# Release APK（R8 + 资源裁剪 + 签名）
gradle :app:assembleRelease
```

如果机器内存较小：

```bash
gradle :app:testDebugUnitTest :app:assembleRelease \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=768m" \
  -Dkotlin.compiler.execution.strategy=in-process
```

### Robolectric 注意

测试依赖 `org.robolectric:robolectric:4.11.1`，运行时会取：

- `org.robolectric:android-all-instrumented:14-robolectric-10818077-i4`

如果本地下载失败，可从阿里云镜像预置到本地 Maven 仓库：

```bash
V=14-robolectric-10818077-i4
D=~/.m2/repository/org/robolectric/android-all-instrumented/$V
mkdir -p $D
curl -L -o $D/android-all-instrumented-$V.jar \
  https://maven.aliyun.com/repository/public/org/robolectric/android-all-instrumented/$V/android-all-instrumented-$V.jar
```

或者使用 Android Studio 打开 `android-app` 直接跑测试。

### 期望结果

- 单测：21/21 通过。
- APK 输出：`android-app/app/build/outputs/apk/release/app-release.apk`
- 校验：

```bash
# 签名证书应为 CN=Xiaobu
apksigner verify --print-certs android-app/app/build/outputs/apk/release/app-release.apk

# 版本应为 0.19.2 / 25
aapt dump badging android-app/app/build/outputs/apk/release/app-release.apk | grep package

# 哈希
sha256sum android-app/app/build/outputs/apk/release/app-release.apk
```

---

## 五、v0.19.2 发布清单

1. **补文档（构建出 APK 后）**
   - `project-docs/CHANGELOG.md` 新增 v0.19.2 段落（朗读后台化、知识点覆盖改名、说明补充、单测结果、APK 大小/SHA-256）。
   - `README.md` 当前版本改为 0.19.1/24 之后的最新值；下载链接改为 `v0.19.2`，飞书链接换成新上传文件。
   - `project-docs/README.md` 版本总表、最近发布 APK、基线段落同步 0.19.2。
2. **提交与标签**
   ```bash
   git add -A
   git commit -m "feat(v0.19.2): 朗读设置移入家长后台；知识点覆盖改名并补充说明"
   git push origin HEAD:refs/heads/trae/agent-8JamIe
   git tag -a v0.19.2 -m "v0.19.2 知识点覆盖与朗读设置优化"
   git push origin v0.19.2
   ```
3. **GitHub Release**
   ```bash
   cp android-app/app/build/outputs/apk/release/app-release.apk /tmp/app-release.apk
   gh release create v0.19.2 /tmp/app-release.apk \
     --title "v0.19.2 知识点覆盖与朗读设置优化" \
     --notes "朗读设置收进家长后台；锚点密度改名知识点覆盖并补充说明。"
   ```
4. **飞书 APK 归档**
   - 项目文件夹 token：`Em56fTdn9ldDY4dwzi4c82mD6Wc`
   ```bash
   lark-cli drive +upload --file ./app-release.apk \
     --folder-token Em56fTdn9ldDY4dwzi4c82mD6Wc \
     --name "LearningLoop-v0.19.2.apk" --as user
   ```
5. **飞书项目管理文档登记**
   - 文档：https://my.feishu.cn/docx/UviHdb60Ho4Rz7xUBFAcjisi6Pg
   - token：`UviHdb60Ho4Rz7xUBFAcjisi6Pg`
   - 需要更新：
     - 「当前状态」表：版本、代码基线、安装包发布、SHA-256
     - 「本次已验收进展」：加一条 0.19.2 说明
     - 「项目入口」表：v0.19.2 GitHub Release 与飞书文件
     - 「版本发布记录」表：新增 v0.19.2 行
   - 已知 v0.19.1 时的发布记录表 block id：`doxc6TDEu5SFzS7y7TYyOXGsucb`（若文档再编辑，先 `docs +fetch --detail with-ids` 重新取）。
   - 更新命令模板：
   ```bash
   lark-cli docs +update --doc UviHdb60Ho4Rz7xUBFAcjisi6Pg \
     --command block_replace --block-id <block-id> \
     --content '<p>新内容</p>' --as user
   ```

> 规则：源码与详细文档只在 GitHub；项目管理与版本发布记录在飞书；APK 继续放飞书方便分发。

---

## 六、当前关键资源

| 资源 | 值 |
|---|---|
| GitHub 仓库 | https://github.com/BrownQin/xiaobu-loop |
| 工作分支 | `trae/agent-8JamIe` |
| 最新提交 | `87583bf`（代码 `075ec58`） |
| 已发布 tag | `v0.19.1`（`57701a5`） |
| 飞书项目文件夹 | `Em56fTdn9ldDY4dwzi4c82mD6Wc` |
| 飞书管理文档 | `UviHdb60Ho4Rz7xUBFAcjisi6Pg` |
| 签名 JKS | `GXw0b0IzFojKQjxprPacaQ8a6gg` |
| 签名配置 | `RGKgbfJ5eoaL5GxZXpAc3R2C6qe` |
| v0.19.1 APK 飞书文件 | `MxDSb94mkoaQmxxrVtxcLdXx6Vc` |
| v0.19.1 SHA-256 | `6662db1a850c5660a81c6825243eb084e442f31b57250fae54ca85ac4d04cde9` |

---

## 七、下一版 v0.20.0 怎么演进（建议）

用户已问「下个版本怎么演进？继续推进？」建议先确定主线，再排期：

### 方案 A（推荐）：家长洞察 + 内容扩展
- 家长端新增「本周学习简报」：本周做了多少题、掌握度变化、最该补的 3 个知识点、建议话术。
- 用现成的作答流水与锚点状态计算，不采集新数据。
- 同步扩充常识 / 科学素养内容包，填知识点覆盖表里偏少的格子。
- 价值：家长能直接看到「孩子进步在哪、下一步练什么」，最符合当前产品阶段。

### 方案 B：内容优先
- 只扩题库与知识卡，补足所有红格。
- 风险：家长仍缺少「看懂孩子」的入口，产品感知提升有限。

### 方案 C：孩子体验优先
- 语音作答、奖励动画、连续学习天数。
- 风险：语音识别与判分复杂度高，容易偏离「可验证地基」。

建议顺序：先 v0.19.2 收尾 → v0.20.0 做方案 A（先简报，后扩题）。

---

## 八、已知风险 / 注意事项

- **0.19.2 未编译**：`VoiceSettingsScreen.kt` 是新文件，`TtsController.Issue`、`state()` 等 API 目前看是匹配的；本地首次构建若报错，优先检查 import 与 Compose material3 组件。
- **签名必须沿用原 JKS**：换证书会导致老用户无法覆盖安装。
- **不要动 `main`**：与工作分支已分叉，未获确认不要合并或 force-push。
- **不要提交**：`local.properties`、`keystore.properties`、JKS、`build/`、`.gradle/`。
- **飞书 block id 会变**：每次替换表格/列表后，用 `docs +fetch --detail with-ids` 重新确认。
- **APK 分发**：继续上传飞书项目文件夹，并在 GitHub Release 同步一份。

---

## 九、本地构建环境（2026-11-28 已在 Windows 验证）

沙箱重置后用这套路径即可直接构建，不再依赖沙箱：

| 项 | 路径 / 做法 |
|---|---|
| 仓库 | `D:\src\dsh_workshop\xiaobu-loop`（分支 `trae/agent-8JamIe`） |
| JDK | `D:\src\dsh_workshop\.tools\jdk-17.0.2` |
| Gradle | `D:\src\dsh_workshop\.tools\gradle-8.5\bin\gradle.bat` |
| Gradle 用户目录 | `GRADLE_USER_HOME=D:\src\dsh_workshop\.tools\gradle-home`（用默认 `C:\Users\<用户>\.gradle` 会报 `native-platform.dll` 加载失败） |
| Android SDK | 本机 SDK 需 `platforms/android-34` + `build-tools/34.0.0`；`sdkmanager` 拉不到 manifest 时可直接下 `platform-34-ext7_r03.zip` 与 `build-tools_r34-windows.zip` 解压（build-tools 解出的 `android-14` 目录要改成 `34.0.0`） |
| 临时目录 | `TEMP/TMP=D:\src\dsh_workshop\.tools\tmp`（默认 Temp 写入会被拒，KSP 会失败） |
| Robolectric | 运行时包预置在 `D:\src\dsh_workshop\.tools\robolectric-home\.m2\repository\org\robolectric`；测试 JVM 的 `user.home` 用 init 脚本指向该目录，否则锁文件 `~/.robolectric-download-lock` 会被拒绝 |
| init 脚本 | `D:\src\dsh_workshop\.tools\robolectric-init.gradle` |
| 签名 | JKS 在 `android-app/signing/xiaobu-release.jks`；`android-app/keystore.properties` 里 `storeFile=signing/xiaobu-release.jks` |
| 代理 | `android-app/gradle.properties` 里的沙箱代理已注释，本地构建不要打开 |

构建命令（PowerShell）：

```powershell
$env:JAVA_HOME='D:\src\dsh_workshop\.tools\jdk-17.0.2'
$env:GRADLE_USER_HOME='D:\src\dsh_workshop\.tools\gradle-home'
$env:TEMP='D:\src\dsh_workshop\.tools\tmp'; $env:TMP=$env:TEMP
$env:GRADLE_OPTS='-Djava.io.tmpdir=D:\src\dsh_workshop\.tools\tmp'
& 'D:\src\dsh_workshop\.tools\gradle-8.5\bin\gradle.bat' `
  -p 'D:\src\dsh_workshop\xiaobu-loop\android-app' `
  :app:testDebugUnitTest :app:assembleRelease --no-daemon --console=plain `
  --init-script 'D:\src\dsh_workshop\.tools\robolectric-init.gradle'
```

- 推送 GitHub 若握手失败（`Recv failure: Connection was reset`），在 git 配置加 `http.version=HTTP/1.1` 后重试即可。
- 本机无 `gh`，GitHub Release 可用 REST API（`GH_TOKEN` + `uploads.github.com`）创建并上传资产。

