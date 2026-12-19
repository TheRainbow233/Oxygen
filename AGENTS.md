# AGENTS.md

## 开发前的强制检查

1. 先查看 `git status --short`（若当前目录是 git 仓库），不得覆盖或回滚不属于本次任务的改动。
2. 先确认构建环境：本项目是 Minecraft 1.8.9 Forge 客户端（ForgeGradle 1.8.9 + Gradle 6.9.1 + MCP `stable_22`），**只能用 JDK 8 构建**。命令行统一使用 `gradlew-jdk8.cmd`，不要改系统 `JAVA_HOME`。
3. 涉及 Minecraft 类、方法、字段、渲染流程、网络包或 Mixin 目标时，必须以 1.8.9 MCP `stable_22` 映射下的真实源码/反编译结果为准（IDE 反编译依赖 jar，或使用本机已有的 1.8.9 反编译源码）。不得根据记忆或高版本 API 猜测方法签名、调用时机或线程约束。
4. 修改构建、Mixin、资源加载、打包结构前，先读 `build.gradle` 与 `README.md` 中对应段落；里面的 `seedAssets`、refmap 生成、`reobfShadowJar`、`META-INF/jar` 嵌套依赖处理都是已验证的修复，不要顺手删除或“简化”。
5. 修改架构、配置格式、事件顺序、渲染约定或公共 API 时，同步更新受影响的代码与 `README.md` / `README_EN.md`（默认中文，英文版保持同步）。
6. Git 操作边界：除非用户明确要求，**不要主动执行 `git add` / `git commit` / `git push` 或创建提交记录**；完成改动后保留工作区并汇报即可。

## 构建与验证

项目常用命令（在项目根目录）：

```shell
gradlew-jdk8.cmd compileKotlin compileJava      # 改代码后的最低验证
gradlew-jdk8.cmd build                          # 完整构建（触发 reobfShadowJar）
gradlew-jdk8.cmd runClient                      # 本地启动客户端
```

- 构建产物为单个 jar，第三方库以独立 jar 放在 `META-INF/jar/` 下，不摊平、不改包名。
- `kapt` 任务被显式禁用：**Mixin 类必须写在 `src/main/java`**，由 `compileJava` 的注解处理器生成 `mixins.oxygen.refmap.json`；不要在 Kotlin 里写 `@Mixin`。
- 新增 Mixin 类后必须注册到 `src/main/resources/mixins.oxygen.json`，并重新编译确认 refmap 生成成功。
- 资源根路径统一为 `src/main/resources/assets/oxygen/`（下含 `fonts/`、`mainmenu/`、`lang/`、`shaders/`）。不要再往 `assets/minecraft/` 下放任何资源；`ResourceLocation` 一律用 `new ResourceLocation("oxygen", "<path>")`（域 `oxygen`，不要用默认的 `minecraft` 域），直接读 classpath 流时用 `/assets/oxygen/...`。
- 涉及 Mixin / 渲染 / 启动流程的改动，至少跑一次 `runClient` 验证进游戏不崩。

## 源码布局与分层边界

- `src/main/java`：仅放 `.java`（Mixin、部分工具类、部分旧模块）。
- `src/main/kotlin`：仅放 `.kt`（大部分模块、GUI、字体、HUD 元素、事件系统）。两个目录都挂到 main 源集；Kotlin 编译时包含 `src/main/java` 以便混合引用。
- 包根 `org.oxygen`：
  - `module/modules/<category>`：功能模块，按 `Combat / Movement / Render / Player / World / Client` 分类；新模块需要在 `ModuleManager` 对应注释段中 `addModule(...)` 注册，并在语言文件新增 `clickgui.module.<模块名>.desc`（`FlatModuleInfo.describe` 按 key 查表，缺省回退 `clickgui.module.fallback`，不要在 Kotlin 中硬编码介绍）。
  - `event`：事件总线 `EventManager` 与 `Event` 子类；处理器用 `@EventTarget`，按参数类型推断事件，优先级 `LOW(0) < MEDIUM(1) < HIGH(2)`（数值小的先分发）。`Event.call()` 会捕获单个处理器异常并打印堆栈，别让异常每 tick 刷屏。
  - `injection/mixins`：Mixin 类；`injection/interfaces`：Accessor/Invoker 接口。
  - `utils/rotation/RotationManager`：静默服务器旋转/渲染旋转/输入重映射的唯一入口，模块不要直接改 `player.rotationYaw` 发给服务端。
  - `utils/render/BlurEngine`：HUD 模糊/发光引擎；`gui/clickgui/flat/FlatUi`：扁平 UI 形状与圆角绘制；`gui/font` + `fontmanager`：字体渲染。
  - `utils/MinecraftWrapper`：集中访问 Minecraft 单例与 `player / world / connection / gameMode / hitResult / cameraEntity / currentScreen / isInGame / isInWorld`；`utils/MinecraftContext` 是它的接口封装，`Module` 已实现该接口。模块内直接用 `player ?: return`、`if (!inGame) return`，不要再写 `mc.thePlayer != null`、`mc.theWorld != null` 或反复调用 `Minecraft.getMinecraft()`；非 Module 类使用 `MinecraftWrapper`（Java 侧 `MinecraftWrapper.getPlayer()`、`MinecraftWrapper.isInGame()`）。
  - `utils/Lang`：所有面向玩家的文本走 `Lang.tr(key)` / `Lang.tr(key, args)`，禁止在代码中硬编码中文或英文文案。内置语言文件为 `src/main/resources/assets/oxygen/lang/zh_cn.lang` 与 `en_us.lang`（`zh*` 用中文、`en*` 用英文）；其它语言首次使用时在配置目录 `lang/<locale>.lang` 生成空白模板，用户填写的非空值生效，空值/缺失回退英文。新增文本必须同时补充中英文 key。
  - `file/files`：`Module.json`（非 Client 模块）、`clientsetting.json`（`Category.Client` 模块，`ClientConfig`，首次生成会从旧 `Module.json` 迁移 Client 分类）、`HUD.json`、`Accounts.json` 均通过 `managers/FileManager` 管理。统一使用 `FileManager.file / dir / langDir / fontDir / headCacheDir / readText / writeText` 定位和读写客户端目录（`Oxygen-1.8.9/`）；配置文件继承 `FileConfig` 并注册到 `FileManager`，保存用 `Oxygen.filemanager.save<T>()`，不要在业务代码里自己拼 `FileManager.path` 或另写 append 写文件逻辑。
  - `command`：`CommandManager` 注册命令，`CommandParser` 在主线程同步解析（没有事件线程池）；命令分为 `RawCommand` / `SimpleCommand` / `MultiLevelCommand`（`@SubCommand` 方法，参数支持字符串/数值/布尔），提示与帮助通过 `Lang` 翻译；命令内修改设置/按键后调用 `saveModuleConfig(module)` 立即保存对应配置。
  - `managers/AccountManager`：账户管理持久化到 `Accounts.json`；启动器通过 `mc.session` 传入的账户只在内存中作为临时 `sessionAccount` 展示为当前账户，不写入配置文件；只有用户手动切换/增删账户才更新 `current` 并保存。
  - `gui/accounts/AccountsScreen` 与 `gui/mainmenu/MainMenu` 的文本同样全部走 `Lang`；账户/菜单新增文案需补中英文 key。
  - `module/modules/client/Client`：客户端设置模块（`noSetEnable`）；`CustomFont` 是单选 `ListValue`（`Default` + `<客户端目录>/Font` 下的 `.ttf/.otf` 文件名），进入 ClickGui 或选中 Client 模块时后台线程扫描并更新列表框；选择 `Default` 使用内置 `MiSans-Medium.ttf`，自定义字体加载失败也回退内置字体；切换后通过 `FontManager.revision` 让 `FlatUi` / `MainMenu` 的字体缓存自动重建。
- 模组代码不得依赖 `run/` 下的个人配置；不得把调试开关、硬编码服务器账号等写入源码。

## 模块与设置约定

- 模块继承 `Module`，用 `@ModuleInfo(name = "...", category = Category.X)` 声明；`toggle` setter 会触发配置保存、`onEnable/onDisable` 和事件注册/注销，不要在别处绕开。
- 设置通过 `by setting(BooleanValue/NumberValue/ModeValue/TextSetting/ColorSetting/ItemSetting/ListValue(...))` 声明；**委托属性拿到的是裸值**（`String`/`Double`/`Boolean`/`List<String>`），读写不要写 `.value`；非委托声明则用 `.value`。
- `ListValue` 支持 `ListSelectionMode.SINGLE`（单选）与 `MULTIPLE`（多选），配置中保存为字符串数组；ClickGui 使用 `FlatListCard` 列表框组件（`FlatSettingsPanel` 已接入，overlay 支持滚轮）。`Demo` 模块中有单选/多选示例。
- 设置按 `name` 持久化到 `Module.json`（`Category.Client` 模块持久化到 `clientsetting.json`）。重命名/删除设置会让旧配置静默失效（未知键被忽略，新键回落默认值）；能保留旧名字就保留，确需改名要在说明里注明。
- `NumberValue` 越界/NaN 会回落到默认值；`ModeValue` 不在选项列表会回落默认值，注意大小写不敏感匹配与规范写法。
- 可选设置用 `Setting.Visibility { 条件 }` 控制显示，条件里只能读已初始化的属性；`Setting.addVisibility` 可追加组合条件（全部满足才显示）。
- `SubModes` 不强制使用：模式较少（2~3 个且逻辑简单）的模块继续用普通 `ModeValue` + 同一 `Module` 内按模式分支即可；只有当模式数量多、各模式带独立设置/事件逻辑，继续堆在单个 `Module` 文件中会造成明显臃肿时，才用 `setSubModes` + `SubMode` 拆分（`Fly` 为参考示例）。
- 使用拆分时：`Module.setSubModes(defaultModeName, subModeList, modeName = "Mode")`，子模式内用 `by setting(...)` 声明私有设置，模块会自动并入 `module.settings` 并附加“当前选中该子模式”的可见性；模式切换项的名称默认为 `Mode`，可通过第三参数自定义。
- 子模式设置名在整个模块内必须唯一（大小写不敏感），且不能与 `modeName` 同名；拆分已有模块时必须保留原设置名、默认值与顺序以兼容 `Module.json`。
- 子模式的生命周期由 `Module.activeSubMode` / `syncSubMode()` 自动管理（`UpdateEvent` 与 `toggle` setter 内触发 `onEnable/onDisable` 和 `EventManager.register/unregister`），不要在模块里手动注册子模式；`EventManager.register` 会沿类继承链扫描 `@EventTarget`，`Event.call` 会跳过派发过程中被注销的处理器。
- 会抢占旋转、发送挖掘/背包点击/物品交互的模块要主动避让：`KillAura` 开启且 `KillAura.target != null` 时，以及 `Scaffold` 开启且 `Scaffold.isBridging()` 时，暂停自身动作并清理状态（`ChestAura`、`BlockBreaker` 的 `shouldYield()` 为参考）。让位时要中断进行中的动作、恢复静默槽位、清理残留目标；旋转 `holdTicks` 不宜过长，避免让位后朝向残留。
- 涉及背包点击的模块统一通过 `InventoryActionLock` 协调：同一 tick 只允许一个模块操作背包窗口；窗口操作后调用 `markAction(this)`，模块禁用时 `clearOwner(this)`。
- 跨模块共享判定（如物品需求、盔甲/剑评分）抽到 `utils` 或公共方法，避免多个模块各写一套阈值导致行为不一致。

## 事件、线程与渲染约束

- 事件在对应 Mixin 的调用点同步分发：
  - `UpdateEvent`：`EntityPlayerSP.onUpdate` HEAD（tick 开始、移动计算之前）。
  - `MotionEvent PRE/POST`：`onUpdateWalkingPlayer` 内，C03 发包前后。
  - `MoveEvent`：`EntityPlayerSP.moveEntity` 内，改 `x/y/z` 即可覆盖当 tick 位移。
  - `PacketEvent`：`Recieve` 在网络线程（Netty Client IO）触发，处理器里不要做重操作/直接操作 UI；处理 S08 等包时修改包字段而不是在回调里阻塞。
  - `RenderGuiEvent` / `Render3DEvent`：渲染线程；HUD 元素通过 `HudManager` 统一注册与绘制。
- 静默旋转（KillAura/Scaffold/Aim 等）走 `RotationManager.setRotations`；MovementFix 开启时 `MovementInput` 会在 tick 开头被 `RotationManager.remapMovementInput()` 重映射，自写移动公式的模块必须使用 `RotationManager.moveFixYaw(player)` 作为 yaw，不能再混用真实 `rotationYaw`。
- 自绘移动/加速模块若在 `MoveEvent` 里改 `event.x/z`，注意与 Scaffold 的 `FastScaffold` 等同事件写入者互斥，避免互相覆盖。
- HUD/New UI 绘制：
  - `FlatUi` 使用 1920×1080 虚拟画布（`update(sr)` 后按 `origin/scale` 变换），新增 HUD 元素保持 `actualSize = baseSize * scale * 2` 与设计稿字体一致，文字尽量按缩放后字号 1:1 绘制，避免二次缩放发糊。
  - 圆角/描边用 `FlatUi.drawRoundedRect / drawRoundedOutline`（实心核心 + 羽化边），不要用粗糙的矩形拼接或依赖 GL 线宽抗锯齿。
  - 毛玻璃背景走 `BlurEngine.panel(x, y, w, h).round(r).tint(argb).draw()`；调用前确保处于标准 GUI overlay 矩阵基准，绘制后恢复 GL 状态与矩阵。`HUD.Blur` 关闭或 `BlurEngine` 不可用时要有纯色圆角回退。
  - 调用 `BlurEngine` / `FlatUi` 的面板不得依赖外层未重置的 `translate/scale`；聊天面板等特殊坐标系以 `MixinGuiNewChat` 的处理为准（`setupOverlayRendering` 重建基准）。
  - 不要给窗口加黑色外阴影/veil 之类的“装饰”，保持界面干净。
- 聊天相关（`BetterChat` 模块与 `MixinGuiNewChat`）：同一消息合并、字体、动画、方形/圆角背景、圆角面板的模糊与 `ChatAnim`（easeOutCubic，淡入 180ms / 高度 210ms）分别由对应开关控制；`ChatFont && ChatRect` 时走整块圆角面板，否则维持旧逐行样式；模块关闭时恢复原版聊天。
- **不要在任何 Mixin 类内部声明静态内部类并直接引用**：Mixin 会把它识别为 mixin 类并抛出 `NoClassDefFoundError: ... is a mixin class and cannot be referenced directly`。需要辅助类时放到普通包（例如 `gui/chat/ChatAnim.kt`）并在 Mixin 中持有实例。

## 代码风格与注释

- 不写冗余的 AI 风格注释（大段设计说明、逐行解释、与代码无关的推广文案）；注释只保留必要的约束、原因、Mixin `@author/@reason`、`//noinspection`、`TODO` 等。
- 新增/修改的模块、工具优先放在正确语言的目录：纯逻辑尽量 Kotlin，Mixin/旧式反射/需要与 javac 注解处理器配合的放 Java。
- 开源协议为 GNU GPL v3.0（见根目录 `LICENSE`）；新增文件不需要额外加版权头，除非用户明确要求。

## 提交前检查

以下检查仅在用户明确要求提交 git 时执行；平时改完代码只运行编译验证并保留工作区改动。

- 至少运行 `gradlew-jdk8.cmd compileKotlin compileJava`，确认 BUILD SUCCESSFUL 且没有新增错误。
- Mixin、资源、构建脚本、启动流程改动额外运行 `gradlew-jdk8.cmd build`（或 `runClient` 实测）。
- 若当前目录是 git 仓库：执行 `git diff --check`、`git status --short`，确认没有把 `run/`、`build/`、`.idea/`、个人配置或备份文件带入提交；提交信息保持简短准确，不保留无意义的中间/AI 生成提交。
