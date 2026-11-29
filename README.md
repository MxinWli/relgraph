# 关系图谱（Android）· v2.2.1

个人使用、纯本地、单机的「通用关系图谱编辑器」。每张图谱由人物、连线、自定义字段组成，以力导向网状图展示；分类、颜色、聚拢方式全部由用户自定义。

## 下载

- [最新 APK（GitHub Releases）](https://github.com/MxinWli/relgraph/releases/latest)
- [v2.2.1 APK 直接下载](https://github.com/MxinWli/relgraph/releases/download/v2.2.1/relgraph-v2.2.1-debug.apk)

> 安装包是 debug 签名，适合直接侧载；Android 8.0+。

- v1.0：按开发说明完成阶段 0–6（全部功能）。
- v1.1：按新版开发说明完成阶段 7 两批——第一批修四个 bug（拖动、选图、子选项、时间轴入口），第二批做体验改版（点击流程、详情页合并、弹出层、按钮布局、泡泡物理、图谱分类）。
- v1.2：按开发说明 (2) 重做聚拢泡泡：半径只由人数决定、成员约束在泡泡内、外人推出、子泡泡包在父泡泡内、同层 10% 挤压、跨组连线减弱。
- v1.2.1：修复聚拢动画静止后拖动只移动被拖节点的问题（alpha 唤醒信号）。
- v1.3：创建图谱的模板支持自定义——可把现有图谱保存为模板、删除模板；新增电脑一键运行脚本。
- v1.3.1：内置模板也可以删除，带持久化与「恢复内置模板」。
- v1.4：模板改为带缩略图的画廊卡片；时间轴可播放；可导出 PNG/PDF；新增查找人物、只看邻居；子泡泡虚线。
- v1.5：完整图不再强行裁剪，点击/上滑全屏缩放查看；添加连线选人按字段分组并支持搜索。
- v1.5.1：人物展示浮窗显示个人字段（key/value）。
- v2.0：100+ 人物默认先看「国家/阵营」分组总览，点组下钻；组间关系聚合；新增关系类型过滤。
- v2.1：同一对人物的多条关系默认合并成一条并显示 `×N`，可切换展开。
- v2.2：人物浮窗新增「关系图」，以人物为中心显示一跳邻居，点邻居切换中心。
- v2.2.1：人物浮窗个人字段改为两列，最多显示前 3 条。

- 技术栈：Kotlin + Jetpack Compose + Material 3，Room，Coroutines/Flow，MVVM，Navigation Compose，kotlinx.serialization，Coil
- minSdk 26 / targetSdk 34 / AGP 8.5.2 / Gradle 8.9 / Kotlin 2.0.20 / KSP（Room）
- 单 module：`app`

## 当前状态

| 项目 | 结果 |
| --- | --- |
| 阶段 0–6 | 已实现（见下方验收对照） |
| 阶段 7 第一批 | 第 1–4 项已完成并验证 |
| 阶段 7 第二批 | 第 5–9 项已完成并验证 |
| v1.2 聚拢泡泡 | 按 4.4/4.5 重做并验证 |
| v1.2.1 拖动修复 | 静止后拖动恢复整组牵引 |
| v1.3 自定义模板 | 保存/创建/删除模板，含图片快照 |
| v1.3.1 内置模板删除 | 删除/恢复，重启后保持 |
| v1.4 画廊/导出/查找 | 模板卡片、时间轴播放、PNG/PDF、邻居聚焦 |
| v1.5 完整图/选人 | 全屏缩放完整图；连线选人按字段分组 |
| v1.5.1 浮窗个人字段 | 展示 key/value，无字段时隐藏 |
| v2.0 分组总览 | 24+ 人自动总览、组间聚合、下钻/返回 |
| v2.0 关系过滤 | 关系名多选，画布上方显示当前筛选 |
| v2.1 同对合并 | 多条关系合并 `×N`，默认低缩放可见 |
| v2.2 单人 Ego | 中心人物 + 一跳邻居，点邻居切换 |
| v2.2.1 个人字段 | key/value 两列，最多 3 条 |
| v1.3 电脑运行 | `启动电脑版.bat` 一键启动模拟器并安装 |
| `:app:assembleDebug` | 通过，APK 约 17.8 MB（debug 含 Compose tooling） |
| `:app:testDebugUnitTest` | 78 个 JVM 单元测试全部通过 |
| 业务规则 R1–R14 | 全部落在 `domain/` 纯函数，并有单元测试覆盖 |
| 深色 / 浅色主题 | 均已实现，颜色只在 `ui/theme/Theme.kt` 定义 |
| 运行时冒烟 | 已在 Pixel 6 / API 34 模拟器（1080×2400）安装运行并走通核心流程 |

安装包路径：`app/build/outputs/apk/debug/app-debug.apk`；电脑一键运行还会复制到 `dist/relgraph-debug.apk`。

## 界面截图

| 图谱列表 | 人物详情 |
| --- | --- |
| ![图谱列表](docs/screenshot-list.png) | ![人物详情](docs/screenshot-detail.png) |

| 画布（泡泡） | 画布（深色） |
| --- | --- |
| ![画布](docs/screenshot-bubbles.png) | ![深色画布](docs/screenshot-canvas-dark.png) |

| 模板画廊 | 完整图查看 |
| --- | --- |
| ![模板画廊](docs/screenshot-templates.png) | ![完整图查看](docs/screenshot-fullimage.png) |

| 分组总览（100+） | 组内下钻 |
| --- | --- |
| ![分组总览](docs/screenshot-overview.png) | ![组内](docs/screenshot-group.png) |

| 单人 Ego 关系图 |
| --- |
| ![单人 Ego](docs/screenshot-ego.png) |

截图来自模拟器实际运行（v1.1–v2.0，部分为冒烟测试数据）。

## 版本管理（Git）

项目已经初始化 Git 并提交过版本。`commit`（提交）是给当前全部源码拍一张快照，记录在项目根目录的 **`.git` 隐藏目录**里，不会生成一个叫“提交”的普通文件；在资源管理器里默认看不到 `.git`（需要打开「显示隐藏的项目」）。

查看历史：

```powershell
git log --oneline          # 每次提交的一行摘要
git status                 # 当前有哪些改动还没提交
git diff                   # 未提交的具体改动
```

Android Studio 里：底部 `Git` 面板，或菜单 `View → Tool Windows → Git`；右键文件/目录也有 `Git → Show History`。

不想用 Git：删除 `.git` 目录即可（不影响源码），但不建议——迭代时靠它回滚和对比最方便。人类可读的版本记录见 `CHANGELOG.md`。

### 为什么在 GitHub 上看不到

本地仓库目前**没有配置远程仓库**（`git remote -v` 输出为空），所以提交只存在本机 `.git` 里，GitHub 上不会有。要发布到 GitHub：

1. 在 GitHub 新建一个**空**仓库（不要勾选自动生成 README / .gitignore）；
2. 在本目录执行：

```powershell
git branch -M main
git remote add origin https://github.com/<你的用户名>/<仓库名>.git
git push -u origin main
```

3. 认证：HTTPS 需要 Personal Access Token（GitHub 密码已不能用于 push），或改用 SSH；也可以在 Android Studio 里登录 GitHub 后通过 `Git → Push` 推送。推送成功后，网页上就能看到每次提交和 diff。

## 在电脑上运行（推荐先这样验收）

双击项目根目录的 **`启动电脑版.bat`**。脚本会自动：

1. 检查/启动一个有窗口的 Android 模拟器（默认 AVD `relgraph`；如果当前模拟器是无窗口模式，会重启成可见窗口）；
2. 调用 `scripts/build.ps1` 构建 debug APK；
3. 安装并打开 App；
4. 把 APK 复制到 `dist\relgraph-debug.apk`。

首次启动模拟器需要 1–2 分钟。命令行用法：

```powershell
.\scripts\run-pc.ps1              # 有窗口，构建+安装+启动
.\scripts\run-pc.ps1 -NoBuild     # 不重新构建，直接安装现有 APK
.\scripts\run-pc.ps1 -Headless    # 无窗口（自动化）
.\scripts\run-pc.ps1 -RestartEmulator  # 强制重启为有窗口模拟器
```

电脑上验收满意后，把 `dist\relgraph-debug.apk` 传到手机，允许「安装未知应用」即可安装。电脑和手机跑的是同一份 APK。

> 这里没有做 Windows 原生版：UI 是 Jetpack Compose，最省事且效果一致的方案是用 Android 模拟器直接跑同一 APK。

## 快速开始

环境要求：JDK 17、Android SDK Platform 34、Build-Tools 34.0.0。

```powershell
# 1. 配置 SDK（Android Studio 打开项目会自动生成 local.properties）
#    local.properties: sdk.dir=D\:\\AndroidToolchain\\android-sdk

# 2. 打包 debug APK
.\scripts\build.ps1

# 3. 运行单元测试
.\scripts\test.ps1
```

也可以直接使用 Gradle：

```powershell
.\gradlew :app:assembleDebug
.\gradlew :app:testDebugUnitTest   # 见下方“Windows 中文路径”说明
```

Android Studio：直接打开项目根目录，Sync 后运行 `app`。

### Windows 中文路径注意

本仓库目录名含中文（`关系图谱`）。这在 Windows + AGP 下有已知限制，项目已做如下处理：

- `gradle.properties` 增加 `android.overridePathCheck=true`，否则 AGP 直接拒绝构建；
- 实测**打包 APK、编译 Kotlin 在中文路径下都正常**；
- 但 Gradle 的单元测试 worker 在部分 Windows/JDK 17 环境下会因 classpath 编码问题报 `ClassNotFoundException`。`scripts/test.ps1` 会自动在 `%LOCALAPPDATA%\relgraph-build` 建一个 ASCII 目录联接（junction），再从联接路径执行测试，从而绕开该问题；
- `scripts/build.ps1`、`scripts/test.ps1` 都做了同样的自动处理。若长期迭代，建议把仓库移到纯 ASCII 路径（如 `D:\Projects\relgraph`），可完全避免此类问题。

## 功能清单

- **图谱列表**：新建、重命名、删除、导出 zip、导入 zip；分类标签栏与「管理」弹窗。
- **分组总览**：有聚拢字段且人物 ≥ 24 时默认显示「国家/阵营」组圆；组间关系合并计数，点组圆下钻到成员；「← 总览」和系统返回都能回总览。小人数的图可从「更多 → 分组总览」进入。
- **模板画廊**：空白 / 原神示例 / 九子夺嫡 + 「我的模板」；每张卡片带迷你关系图缩略图和人物/字段统计，支持搜索；内置和自定义模板都可删除（内置可一键恢复），从模板创建可另填名称并归入当前分类。
- **完整图**：详情页预览不再裁剪竖图；点击或上滑打开全屏查看器，双指缩放、拖动、双击复位。
- **人物浮窗**：头像、名字、全局字段、个人字段（key/value）、关系列表；无个人字段时自动隐藏该段。
- **画布**：自绘力导向图；单指平移、双指缩放（0.3–3×）、拖节点松手保存、点击选中并居中、再次点击弹出人物浮窗、连线模式、时间轴播放、四项文字工具栏、容器式聚拢泡泡（半径按人数公式、成员约束、外人推出、父子嵌套，子泡泡虚线）。
- **查找与导出**：按名字查找人物、只看选中人物的一跳邻居；右上「更多」可导出当前画面 PNG / PDF。
- **关系过滤**：按关系名多选，只画选中的关系类型；画布上方有当前筛选 chip，点一下清除。
- **同对关系合并**：同一对人物多条关系默认一条线 + `×N`；双向关系用双向箭头；「更多」可切回平行展开。
- **单人 Ego 图**：人物浮窗点「关系图」，中心人物 + 一跳邻居环形排列；点邻居切换中心；顶部「返回图谱」。
- **个人字段**：浮窗内按「key 左、value 右」两列展示，最多 3 条；无字段时隐藏。
- **添加连线选人**：按「全部 / 各字段」筛选，父选项分组显示人数，子选项显示「父 › 子」路径，并支持名字搜索。
- **字段体系**：两级选项树、字段拖动排序、未分类机制、选项颜色/角标图标、筛选、⚠ 与待处理清单、字段功能（边缘底色 / 聚拢 / 角标）及占用替换确认。
- **人物**：名字、圆形裁剪头像、完整图、两级字段取值、个人字段、备注、出现时间、边缘色（来源提示 + 恢复默认）、连线列表、删除（级联清图片）。
- **连线**：关系名（带已用名称提示）、A→B / A←B / 双向 / 无箭头、起止时间、颜色、虚线、备注、删除；同一对人物支持多条。
- **时间轴**：时间点增删改与拖动排序；无时间点时隐藏滑块。
- **导入导出**：`graph.json` + `images/` 的 zip；导入时重映射所有 ID、复制图片，可直接二次导入。

## 阶段验收对照

| 阶段 | 内容 | 实现位置 | 状态 |
| --- | --- | --- | --- |
| 0 | 工程、Room、导航、深浅主题、图谱列表 CRUD | `data/`, `ui/list/`, `ui/theme/` | ✅ |
| 1 | 人物/连线 CRUD、力导向画布、手势、人物卡、连线编辑 | `graph/`, `ui/graph/`, `ui/relation/` | ✅ |
| 2 | 字段与选项、未分类、筛选、⚠、待处理 | `ui/field/`, `domain/`, `ui/pending/` | ✅ |
| 3 | 边缘色、角标、聚拢、功能占用、个人改色/恢复 | `domain/ColorRules.kt`, `graph/ClusterLayout.kt` | ✅ |
| 4 | 头像裁剪、完整图、角标图标、说明页 | `ui/person/`, `util/ImageStore.kt` | ✅ |
| 5 | 时间点管理、滑块、R12 可见性 | `ui/timeline/`, `domain/VisibilityRules.kt` | ✅ |
| 6 | zip 导入导出、三个模板 | `util/ImportExport.kt`, `util/TemplateSeeder.kt` | ✅ |
| 7 第一批 | 拖动 1:1、选图健壮性、子选项分配、时间轴入口 | `graph/CameraState.kt`, `util/ImageStore.kt`, `domain/UnclassifiedRules.kt`, `ui/graph/GraphScreen.kt` | ✅ |
| 7 第二批 | 点击流程、详情页合并、弹出层、按钮布局、泡泡物理、图谱分类 | `ui/graph/`, `ui/person/PersonDetail*`, `ui/components/Common.kt`, `graph/Bubble*`, `ui/list/` | ✅ |
| v1.2 | 聚拢泡泡容器化：人数公式、成员约束、外人推出、父子嵌套、同层挤压 | `graph/BubbleLayout.kt`, `graph/BubblePhysics.kt`, `graph/ForceLayout.kt`, `graph/NodeRenderer.kt` | ✅ |
| v1.3 | 自定义模板（zip 快照、含图片）与电脑一键运行 | `data/entity/GraphTemplate.kt`, `data/repository/TemplateRepository.kt`, `ui/list/`, `scripts/run-pc.ps1` | ✅ |

具体测试覆盖：见 `app/src/test/java/com/diy/relgraph/domain/`（`UnclassifiedRulesTest`、`ColorRulesTest`、`FilterRulesTest`、`VisibilityRulesTest`、`FieldRulesTest`、`CascadeRulesTest`），以及 `graph/CameraStateTest`、`graph/BubbleLayoutTest`、`graph/BubblePhysicsTest`、`graph/ForceLayoutTest`、`util/ImageSamplingTest`。

## 项目结构

```
app/src/main/java/com/diy/relgraph/
├── RelGraphApp.kt            应用与 AppContainer（手写依赖容器）
├── MainActivity.kt
├── data/
│   ├── entity/               Room 实体（Graph/TimePoint/Field/FieldOption/Person/…）
│   ├── dao/                  各表 DAO 与 GraphSummary 投影
│   ├── database/             AppDatabase、类型转换器
│   ├── model/GraphData.kt    一张图谱的完整快照（UI 唯一数据源）
│   └── repository/           GraphRepository / FieldRepository / PersonRepository /
│                             RelationRepository / TimelineRepository / GraphDataLoader
├── domain/                   纯 Kotlin 业务规则 + 单元测试目标
│   ├── UnclassifiedRules.kt  R2–R6（未分类、选项树、删除回退）
│   ├── FieldRules.kt         R1、R9（功能占用、排序）
│   ├── ColorRules.kt         R7、R8（边缘色、角标、首字对比色）
│   ├── VisibilityRules.kt    R12
│   ├── FilterRules.kt        R13、R5
│   ├── CascadeRules.kt       R10、R14 的级联删除计划
│   ├── RelationRules.kt      R11
│   └── ColorPalette.kt       9.2 图谱配色
├── graph/                    画布引擎
│   ├── Constants.kt          力导向参数与视觉常量
│   ├── ForceLayout.kt        自写力导向（O(n²)，≤300 节点）
│   ├── CameraState.kt        平移/缩放/200ms 镜头动画
│   ├── ClusterLayout.kt      聚拢锚点与包围圆
│   ├── GraphVisuals.kt       领域数据 → 可绘制视觉对象
│   ├── NodeRenderer.kt       节点/连线/圆圈绘制
│   └── GraphCanvas.kt        画布手势与绘制入口
├── ui/
│   ├── theme/Theme.kt        全部 UI 颜色 token、字体、圆角
│   ├── components/           按钮、输入框、chip、抽屉、颜色选择器、拖拽排序…
│   ├── list/                 图谱列表
│   ├── graph/                画布页、人物浮窗、筛选、时间滑块、工具栏
│   ├── person/               人物编辑、头像裁剪
│   ├── relation/             连线编辑
│   ├── field/                字段管理、字段详情（选项树）
│   ├── timeline/             时间轴设置
│   ├── pending/              待处理清单
│   └── nav/AppNav.kt         路由
└── util/                     ImageStore、ImportExport、TemplateSeeder、HSV 颜色、最近颜色
```

## 关键设计（为什么方便迭代）

1. **单一数据快照**：`GraphDataLoader` 用 Room 的 Flow `combine` 出 `GraphData`，画布、人物卡、筛选、待处理全部由它推导。新增页面只要观察同一快照，不用再写查询。
2. **规则与界面分离**：R1–R14 是 `domain/` 下的纯函数，输入输出都是不可变数据，不依赖 Android。改规则 → 改函数 + 补测试，仓库层只负责事务和文件清理。
3. **参数集中**：力导向参数、节点尺寸、缩放阈值都在 `graph/Constants.kt`；UI 颜色/字体/圆角只在 `ui/theme/Theme.kt`；图谱配色在 `domain/ColorPalette.kt`。调视觉不用翻页面代码。
4. **仓库测试化**：R10/R14 用 `CascadeRules` 生成计划（含要删除的图片路径），仓库按计划执行；这样级联逻辑也能被单元测试覆盖。
5. **数据库可演进**：Room schema 导出到 `app/schemas/`，改版本时可 diff 出迁移；导入导出 DTO 与实体解耦，改字段时集中在一处。
6. **手写轻量依赖**：`AppContainer` 集中构造仓库，ViewModel 通过 `factory` 注入；没有引入 DI 框架（技术栈约束）。
7. **阶段化提交粒度**：按文档阶段拆分文件与验收清单（`docs/手动验收清单.md`），后续每个迭代可以只动 1–3 个文件。

## 迭代指南

### 调整力导向手感
只改 `graph/Constants.kt`：`REPULSION`、`SPRING_LENGTH/STRENGTH`、`SELECTED_*`、`CLUSTER_*`、`DAMPING`、`ALPHA_DECAY`。物理循环在 `ForceLayout.step()`，绘制在 `NodeRenderer`。

### 改配色 / 主题
- 界面底色、文字、强调色：`ui/theme/Theme.kt`（浅色 `LightRelColors`、深色 `DarkRelColors`）。
- 图谱人物环色预设：`domain/ColorPalette.kt`。
- 组件里禁止写十六进制颜色，统一用 `RelTheme.colors`。

### 新增/修改业务规则
按文档“业务规则写成纯函数”：
1. 在 `domain/` 对应文件加函数（输入 List<Entity>，输出变更数据）。
2. 在 `app/src/test/java/.../domain/` 补测试（参考现有 Fixtures）。
3. 在 `data/repository/` 的事务里调用；页面只读结果，不写规则。

### 新增页面
1. `ui/<feature>/XxxScreen.kt` + `XxxViewModel.kt`（仿 `ui/pending/`，最简单）。
2. `ui/nav/AppNav.kt` 增加 `Routes` 常量、`composable` 与参数；从现有页面 `navigate`。
3. 复用 `ui/components/Common.kt` 的脚手架、按钮、输入框、`RelBottomSheet`。

### 数据库字段变更
1. 改实体 → 提升 `@Database(version = N)`。
2. 写 `Migration(N-1, N)` 并加入 `Room.databaseBuilder(...).addMigrations(...)`；`app/schemas` 可对比。
3. 同步 `util/ImportExport.kt` 的 DTO 与映射。
4. 在 `data/repository` 与 `GraphData` 里补字段。

### 新增字段功能（例如“分组标签”）
`FieldRole` 枚举 → `FieldRules.isFunctional` 自动生效 → 仓库 `FieldRepository.setRole` 已有冲突处理 → 画布 `GraphVisuals`/`GraphCanvas` 增加绘制 → `ui/field` 下拉里自动出现（使用 `FieldRole.entries`）。

### 性能
- 节点数 ≤300 时按文档 O(n²)，`ForceLayout.step` 已足够；
- `ClusterLayout.circles` 预分组，避免每帧重复扫描；
- 空闲时画布停止帧循环（`GraphViewModel.isSettled()` + `snapshotFlow` 等待 alpha 重置）；
- 若未来 >300 节点：先引入空间网格/四叉树替换斥力双层循环，再考虑降帧。

## 测试与验收

```powershell
.\scripts\test.ps1        # 78 个单元测试
.\scripts\build.ps1       # 打包 APK
```

本机（Windows 11、JDK 17、Android SDK 34、Gradle 8.9）实测结果：

- `:app:assembleDebug` → BUILD SUCCESSFUL，`app-debug.apk` 可解析出 `com.diy.relgraph` / `MainActivity` / minSdk 26 / targetSdk 34；
- `:app:testDebugUnitTest` → 71 tests passed；
- 模拟器走通：新建空白/原神模板、点选人物与浮窗、合并后的详情页、字段管理、筛选、时间轴、待处理、深色模式；
- 阶段 7 第一批专项验证：300px 拖动实测位移 297.4px（1:1）；12MP 相机 JPG、PNG、WebP 分别在头像/完整图/角标图标入口导入成功；Mond → Witch 子选项可分配且显示「Mond › Witch」、父选项筛选命中；空白图谱可直接添加 3 个时间点并拖动滑块。
- 阶段 7 第二批专项验证：首次点击选中/居中、第二次点击弹出浮窗；浮窗关系人物可选中并居中；详情页改名即时生效、无保存按钮；筛选/选项/分类管理均为居中弹窗；画布顶部仅返回/名称/⚠、底部四项文字工具栏；Mond 父泡泡内出现 Witch 子泡泡，只选 Mond 的新人物被推到子泡泡外；分类新建/移动/筛选/删除后图谱回到未分类；旧数据库升级到 v2 后图谱正常。
- v1.2 专项验证：原神模板上四个国家泡泡互不包含、成员都在各自泡泡内、标签不被节点盖住；ImgTest 上 Mond 父泡泡包住 Witch 子泡泡，只选 Mond 的新人物留在父泡泡、子泡泡外；拖动成员时同组其他成员跟随、泡泡整体移动；空闲 CPU 0%。
- v1.2.1 回归验证：添加人物 → 回到画布 → 等静止（CPU 0%）→ 拖动「琴」，「温迪/迪卢克/新人物」继续跟随；重复静止/拖动仍正常。
- v1.3 模板验证：从 ImgTest 保存 MyTpl → 模板列表出现 → 用 MyTpl 创建 FromTpl（4 人物）→ 删除 MyTpl 后 FromTpl 仍在；旧 v2 数据库升级到 v3 正常。
- v1.3.1 验证：删除内置「原神示例」→ 列表消失、重启仍隐藏 → 点「恢复内置模板」回来；删除自定义模板不影响已创建图谱。
- v1.4 验证：模板卡片显示内置/自定义缩略图与「4 人物 · 1 字段」统计；时间轴播放从蒙德篇推进到稻妻篇；导出 PNG/PDF 到 Downloads；查找钟离并开启「只看邻居」后只显示温迪/胡桃/甘雨/魈和对应连线，泡泡按邻居重建。
- v1.5 验证：导入 800×1600 竖图后详情页预览完整显示（不再裁剪），点击进入全屏查看器可见 TOP/BOTTOM 全图；添加连线时按「国家」分组显示蒙德/璃月/稻妻/须弥及人数，搜索和字段切换可用。
- v1.5.1 验证：给温迪添加 K/V 个人字段后，人物浮窗在全局字段下方显示「个人字段 / K / V」；无字段时不出现空标题。
- v2.0 验证：11 人原神图手动进「分组总览」显示蒙德/璃月/稻妻/须弥四个组圆；切到稻妻篇后出现 2 条跨组关系；点蒙德下钻只显示 3 名成员和组内连线；「关系类型」选「老友」后画布上方出现筛选 chip。
- v2.1 验证：同一对人物多条关系合并为一条，低缩放仍显示 `×N`；「展开同对关系」后恢复平行线；测试覆盖同向合并与反向合并方向。
- v2.2 验证：温迪浮窗点「关系图」进入 Ego 图，显示琴/迪卢克两个邻居；点琴后中心切换为琴，面包屑同步；返回图谱/系统返回都能回到原图。
- v2.2.1 验证：给人物加 4 条个人字段后，浮窗只显示前 3 条，key/value 两列对齐；无字段人物不出现空标题。
- 电脑脚本验证：`run-pc.ps1 -Headless -NoBuild` 复用模拟器、安装启动成功，并生成 `dist/relgraph-debug.apk`。

仍需真机手动确认：HEIC（模拟器照片选择器不显示 HEIC 缩略图，代码走系统 `ImageDecoder`）、导入导出（SAF 交互）。首次安装请对照 `docs/手动验收清单.md` 逐项验证（约 20 分钟）。

## 范围外

多选字段（仅预留结构）、云同步/协作、连线再连线、多图谱互相引用、树形/环形布局、自定义公式、三层以上子选项。

## 文档

- `NOTES.md`：文档未规定处的取舍（逐条记录，含 v1.1 两批与 v1.2 泡泡）
- `CHANGELOG.md`：人类可读的版本记录（v1.0 – v2.2.1）
- `docs/手动验收清单.md`：真机/模拟器验收步骤
- `docs/迭代路线.md`：后续候选需求、改动点与验收标准
- `启动电脑版.bat` / `scripts/run-pc.ps1`：电脑一键启动模拟器、构建、安装并导出手机 APK
- GitHub 仓库：https://github.com/MxinWli/relgraph
