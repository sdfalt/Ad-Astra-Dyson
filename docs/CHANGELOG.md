# 变更记录（CHANGELOG）

本文件记录 v0.21.0-m1 之后按复查优先级（P0–P4）完成的修改。每一项都写明根因、改法、验证与产物；
当前功能规格、构建方式与已知缺口见 [README.md](../README.md)，M1 时期的实现过程见 [M1_REPORT.md](M1_REPORT.md)。

## P0 修复记录（2026-12-27）

接手复查后修复的 4 项 P0 问题（只改 Java 代码与中英文语言文件，不涉及数据包、注册名或存档格式）：

- **GUI 数值 16 位截断**：原版 `ContainerData` 经 `ClientboundContainerSetDataPacket` 以 `writeShort` 下发，
  超过 32767 的值到客户端会被截断——机器 50,000 FE、能量输入仓 200,000 FE、能量输出仓 / 高级激光接收器
  200,000,000 FE、太阳环总发电 2,100,000,000 FE/t 都会显示成错值或负数（能量条比例错乱、悬停 FE 出现负数）。
  新增 `menu/PackedData.java`：服务端把每个 32 位值拆成低/高两个 16 位槽（`PackedData.pack`），客户端用
  `PackedData.View` 还原；`MachineBlockEntity` / `HatchBlockEntity` / `ControllerBlockEntity` 的 `containerData()`、
  三个 `*Menu` 客户端 `SimpleContainerData` 的槽数、`MachineScreen` / `HatchScreen` / `ControllerScreen` 的读取
  全部切换（`GuiLayout` 里的 `M_*`/`H_*`/`C_*` 仍为逻辑索引）。已用独立小程序模拟“服务端写 short → 客户端读回”
  验证 0 / 32767 / 32768 / 50000 / 200000 / 200000000 / 2100000000 / 2147483647 / 负数 全部往返一致。
- **多方块校验原因本地化**：`MultiblockValidator` 原先硬编码的 7 条中文提示改为 `Reason`（语言键 + 可翻译参数，
  方块名直接传 `block.getName()` 由客户端本地化），`SyncControllerStatusPayload` 改为传输 `Component`
  （`ComponentSerialization.STREAM_CODEC`），`ClientPayloadHandler` 与 `ControllerScreen` 同步改为组件缓存/渲染；
  中英文各新增 7 个 `gui.ad_astra_dyson.reason.*` 键（各 335 键）。英文客户端不再出现中文校验提示，也不再在服务端
  解析方块名。
- **装货路径按返回值扣减**：`ControllerBlockEntity` 的发射台从物品输入仓装载模块（`tickLaunchPad` 第 2b 步）与
  玩家手持右键装载（`onPlayerUseItem`）原先忽略 `acceptPayload` 的返回值；现在未被接受时把模块放回输入仓
  （放不下则掉落在控制器上方）或提示已满，不再无条件扣减物品。
- **电解机流体能力修正**：`MachineBlockEntity.getFluidHandler` 的 `getTankCapacity(t)` 对 1/2 号罐都返回 1 号罐
  容量，改为按 0/1/2 分别返回三个罐的容量（三个罐同为 4000 mB，此前未暴露）。
- **产物与测试服同步**：重新构建 `dist/ad_astra_dyson-0.21.0-m1.jar` 并更新同名 `.sha256`
  （此前 jar 于 15:22 重建、校验文件仍停在 13:43 的旧值，已修正；同时删除多余的 `dist/.sha256`）；
  新 sha256 为 `c6a501c3238c18d7b64ac1cf3289fc8dc7860ca3c94911f5959012333994903a`；
  测试服 `E:/adastra_test_server/mods/ad_astra_dyson-0.21.0-m1.jar` 已同步为同一文件。
- **验证**：`./gradlew compileJava --offline`、`./gradlew build --offline` 通过（169 个 class）；
  带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.019s)!`、无 ERROR；`PackedData` 往返测试全部通过。
  客户端实机观感（FE 条悬停数值、英文校验提示、拖拽填充仍正常）待玩家确认。

## P1 修复记录（2026-12-31）

第二轮工程化打磨，处理接手复查中的 4 项 P1 问题（不改数据包、注册名或存档格式；NBT 键与网络载荷字段保持不变）：

- **拆分上帝类（控制器与单方块机器）**：
  - 新增 `ControllerLogic` 接口与 8 个实现：`AssemblerLogic`（框架组装机 / 太阳帆组装机 / 装配台共用）、
    `FuelTowerLogic`、`DeconstructorLogic`、`LaserReceiverLogic`、`StationReceiverLogic`、`LaunchMatrixLogic`、
    `LaunchPadLogic`、`TurntableLogic`。`ControllerBlockEntity` 只保留结构校验、索引、能量/物品/流体槽、持久化、
    GUI 数据与玩家交互，1617 → 1054 行。
  - 新增 `MachineLogic` 接口与 5 个实现：`FrameCutterLogic`、`LavaFurnaceLogic`、`FluidTransposerLogic`、
    `ElectrolyzerLogic`、`CrusherLogic`。`MachineBlockEntity` 只保留共享状态、能力、菜单与持久化，844 → 475 行。
- **配方单一数据源**：新增 `recipe/MachineProcess`（数据记录）与 `recipe/ProcessTable`（全部机器/多方块工艺的
  耗时、FE/t、输入输出与配方 id）。控制器/机器的运行逻辑、`IntegrationContent`、`RecipeFill`、JEI/EMI 现在读同一张表
  （此前同一组数值在方块实体字面量、`IntegrationContent` 副本与 JEI/EMI 文案里各写一份）。顺带修正由此暴露的一处不一致：
  流体转置机“倒空桶”原先在进度期间按 10 FE/t 扣电，而配方页写的是 20 tick / 0 FE/t，现在运行时按 0 FE/t 执行，与配方页一致。
- **JEI/EMI 共享布局**：新增 `compat/ProcessLayout`（槽位间距、行 y、箭头/输出列偏移、按配方动态算宽度、耗时能耗文案），
  JEI 的 `ProcessCategory`/`CrusherCategory` 与 EMI 的 `ProcessEmiRecipe` 共用，删除两边各一份的宽度公式；
  粉碎机 40 tick / 20 FE/t 改读 `ProcessTable.CRUSHER_TICKS` / `CRUSHER_ENERGY`。
- **静态全局索引改为按服务器生命周期管理**：新增 `world/ControllerIndex`（按 `MinecraftServer` 弱引用持有）：
  转台改为按 7×7 足印 49 格哈希索引（原实现每次查询遍历整个维度的转台）、接口仓与空间站接收器按维度索引、
  强加载区块引用计数统一在此维护；服务器停止时丢弃，维度卸载时清理（`ModServerEvents` 新增 `LevelEvent.Unload` 处理）。
  `EnergyNetwork` 的每 tick 状态同样改为按服务器持有，并在服务器停止与维度卸载时清理（此前 `EnergyNetwork` 的状态从未清理）。
- **版本控制、可重复自检与构建可移植性**：
  - 初始化 git 仓库（基线提交 `fa0af1e`：v0.21.0-m1 + P0 修复）；`.gitignore` 增加 `__pycache__/`、`*.pyc`。
  - 新增 `src/test/java/com/adastra/dyson/SelfTest.java` 与 Gradle 任务 `selfTest`（纯 Java、无 JUnit 依赖，
    `build`/`check` 自动执行）：覆盖 `PackedData` 16 位往返（16 个边界值）、太阳环 4 阶段状态机与 21 亿预算、
    `MachineProcess` 耗时文案、`ProcessLayout` 布局数值、中英文语言键集合一致且 Java 中引用的每个
    `gui./jei.ad_astra_dyson.*` 字面键都存在；当前 65 项检查全部通过。
  - `build.gradle` 的本地 Maven 镜像不再写死：`-PlocalMavenMirror=...` 或环境变量 `LOCAL_MAVEN_MIRROR` 覆盖，
    默认仍为 `E:/workspace/m2seed`，目录不存在时不重定向；`gradle.properties` 移除写死的
    `org.gradle.java.home=D:\java1`，改由 `JAVA_HOME` 提供 JDK 21。
- **验证**：`./gradlew selfTest --offline` 65/65 通过；`./gradlew build --offline` 通过（含 selfTest，
  jar 1,003,928 字节，新 sha256 `b612a60aafce6cf75c9e32d22cde0152490ec1f5c0dc863c44164c7afa4c7077`，
  `dist/` 与测试服 `mods/` 已同步）；带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.634s)!`、无 ERROR/异常。
  服务端启动已加载新的逻辑类与网络注册；实机玩法回归（机器/控制器工艺、转台路由、跨维度强加载、JEI/EMI 页面）仍待玩家确认。

## P2 修复记录（2026-12-31）

第三轮性能打磨，处理接手复查中的 5 项 P2 热点（行为与存档格式不变）：

- **太阳站融化扫描（`SolarStation.meltForeignBlocks`）**：原先每 10 tick 对每名玩家把 33×33 每一列都从
  `minY-1` 一路扫到 `minBuildHeight`（约 118 格）判断“下方是否有日冕合金”，单玩家单次约 13 万次方块查询。
  现在改为**按列惰性探测**：只有该列在扫描窗口内真的出现非空气、非合金方块时才向下探测；纯空气列和最低方块
  就是合金的列完全不向下扫，扫描位置改用可复用的 `MutableBlockPos`。玩家站在 15×15 站台上时单次查询量从约
  15 万降到约 6 千（约 25 倍），融化规则与顺序保持不变。
- **能量管网拓扑缓存（`EnergyNetwork`）**：原先每 tick 每张管网都要重新 BFS 建图并做邻居能力查询。现在把管网形状
  （管道列表、端点位置+面、管道种类）按（服务器, 维度, 起点）缓存，只有管道/相邻方块增删
  （`EnergyPipeBlock.updateShape`、`EnergyConduitBlock.onPlace/onRemove`）才通过 epoch 失效重建；端点能力与
  凛冰缓冲每 tick 仍重新解析，吞吐量按当前配置每 tick 由管道种类推导（改配置无需重建拓扑）。
  静态基地每 tick 不再做 BFS 与邻居扫描。
- **粉碎机配方索引（`MachineBlockEntity`）**：`findCrushingRecipe` 原先每次遍历全部 `RecipeType.CRAFTING` 配方
  （粉碎机每 tick、界面每次点击都调）。现在按 `RecipeManager` 实例缓存 `List<CrushingRecipe>`（`WeakHashMap`，
  数据包重载、客户端与服务端各自的 RecipeManager 自动区分），粉碎机每 tick 只在粉碎配方小列表里匹配原料。
- **投影渲染（`ProjectionRenderer`）**：原先每帧对整套蓝图做 `getBlockState` 扫描、每帧新建 `GhostBuffer`、
  每帧发一次动作栏消息，Jade 每次射线检测再全量扫一遍并 `shape.clip`。现在每客户端 tick 扫描一次生成 `Scan`
  快照（当前层、待渲染幽灵方块、已完成数、剩余层数），渲染器与 `targetedGhost()` 共用；动作栏只在内容变化时
  重建，并每 2 秒续发一次避免淡出；`GhostBuffer` 在底层 buffer source 不变时复用。显示内容与逐帧刷新时一致。
- **载荷路由（`PayloadRouting` / `PayloadModuleEntity`）**：原先每个载荷每 4 tick 重跑一次 BFS，
  `isNodeOccupied` 每次做 17×17×17 的 `getEntitiesOfClass` AABB 查询。现在：
  - 路由按（服务器, 维度, 起点节点, 模块类型）缓存 20 tick；终点为消费者的路由复用时先确认该消费者仍能接收，
    否则立即重算；轨道/控制器/接口仓的放置、拆除、邻接变化（`HeavyRailBlock` / `HatchBlock` / `ControllerBlock`）
    与转台成型、换向会通过 epoch 立即失效缓存。
  - 新增 `world/PayloadOccupancy`：载荷实体在 `currentNode`/`nextNode` 每次变化（生成、发车、到达、恢复、读档）
    及 `remove()` 时登记/注销所占节点，`isNodeOccupied` 变为哈希查询并惰性清理已移除实体的残留项；
    索引按服务器持有，停服与维度卸载时清理。
- **验证**：`./gradlew selfTest --offline` 65/65 通过；`./gradlew build --offline` 通过（jar 1,018,810 字节，
  新 sha256 `933c17d6d2c2e14cf07d9f242746cdc9a778d465dc5c16e01c6e5dcfdeded656`，`dist/` 与测试服 `mods/` 已同步）；
  带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.012s)!`、无 ERROR/异常。性能改动均为行为等价优化，
  实机需回归：能量管道（含凛冰缓冲）、粉碎机、投影仪 + Jade、载荷传送/转台、太阳站融化。

## P3 修复记录（2026-12-31）

第四轮内容与体验打磨，处理接手复查中的 4 项 P3 问题（其中第 4 项的语言部分 P0 已处理校验原因，本轮补充说明）：

- **发射台可见火箭与升空动画**：
  - 新增 `client/LaunchPadRenderer`：发射台停放运载火箭时用与物品相同的 1:1 立体模型（`LaunchVehicleModel`）
    在 5×5 发射台中心竖直渲染火箭（喷口落在台面 y+1，箭尖约在控制器上方 11.75 格），朝向跟随控制器正面。
  - 新增 `ControllerRenderer`（取代原 `TurntableRenderer`）统一渲染所有控制器方块实体：转台画圆盘、发射台交给
    `LaunchPadRenderer`；渲染包围盒覆盖整个 7×7 圆盘 / 5×5 台面与 14 格高度，避免控制器本体在视锥外时被剔除。
  - 升空动画：`ControllerBlockEntity` 新增 `liftTicks`（`LIFT_ANIMATION_TICKS = 70`，即 3.5 秒；随更新包/存档同步）；
    发射成功时置满，`LaunchPadLogic` 每 tick 递减并同步，渲染器按 `0.5·16·t²` 加速上升（最高约 98 格）并带火焰/浓烟尾迹；
    发射台未成型时动画清零。模型在偏航旋转前先绕 Z 轴翻转 180°（实体模型 +Y 朝下，与物品渲染的 `Rz180` 一致），
    火箭竖直（喷口在下、头锥在上），喷口落在台面 y+1、箭尖约在控制器上方 11.75 格。
  - 倒计时反馈：开始倒计时在台面中心播放 `BEACON_POWER_SELECT`；倒计时期间每 4 tick 冒烟、最后 1 秒加火焰与更多烟雾；
    原发射粒子/音效改为从台面中心（而非控制器位置）发出。
- **多方块操作音效 / 粒子与转台缓动**：
  - 新增 `blockentity/ControllerEffects`：组装机完成（铁砧声 + 电火花）、拆解机完成（砂轮声 + 暴击粒子）、
    燃料合成塔完成（酿造声 + 烟雾）、发射矩阵部署（烟花火箭声 + 末地烛/烟花粒子）、转台换向
    （活塞声 + 圆盘上方一圈电火花）。均为服务端在结构处播放，不影响机器状态。
  - 转台圆盘旋转由恒速 720°/s 改为运动学缓动：最大 720°/s、加速度 1440°/s²，按剩余角度计算可制动速度
    （`min(MAX, sqrt(2·a·Δθ))`）自动加速/减速并精确停在目标侧，反向切换时先减速再反向（`ControllerRenderer`）。
- **游戏内引导**：
  - 新增 8 节点进度树 `data/ad_astra_dyson/advancement/main/`：`root`（特种钢锭）→ `frame_cutter`（框架切割机）→
    `first_multiblock`（框架组装机）→ `frame_module` / `solar_sail` 与 `launch_vehicle`（运载火箭）→
    `solar_alloy`（日冕合金锭）→ `advanced_receiver`（高级激光接收器，challenge 框）；均用 `inventory_changed` 触发，
    中英文标题/描述各 16 条。
  - Jade 信息扩展（`client/JadeControllerCompat` + `ProjectionJadePlugin` 服务端数据提供器）：能量管道显示
    凛冰缓存（存量/容量 FE）与管网吞吐；控制器显示是否成型、未成型时的本地化校验原因（以 NBT 组件下发，客户端按自身语言渲染）
    以及内部 FE 缓冲（激光接收器不打开界面即可看到储能）。此前「凛冰管道缓存没有专属显示」的已知缺口由此关闭。
- **语言**：校验原因已在 P0 本地化；物品/界面/进度/Jade 文案仍只有中/英（其余语言回落英文），保留为已知缺口。
- **验证**：`./gradlew selfTest --offline` 122/122 通过（新增 `jade.` 字面键检查与进度树检查：节点数、criteria、
  parent 存在性、icon、标题/描述键在两种语言中存在）；`./gradlew build --offline` 通过（jar 1,037,297 字节，
  新 sha256 `ca0f097f32133805128e99c83557b70390f94d49a96443ccdff88d1e760bbae8`，`dist/` 与测试服 `mods/` 已同步）；
  带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.023s)!`、无 ERROR/异常（服务端加载 1969 个进度，含本模组 8 个）。
  实机待确认：发射台火箭模型与升空动画、转台缓动与音效、进度树显示、Jade 管道/控制器提示。

## P4 修复记录（2026-12-31）

第五轮文档与交付物卫生，处理接手复查中的 3 项 P4 问题（不改代码逻辑与存档格式）：

- **文档漂移修正**：
  - `META-INF/neoforge.mods.toml` 描述由 “nine multiblock controllers” 更正为 “Five single-block FE machines … eleven
    multiblock controllers …”，并同步修正 `tools/gen_m1.py` 里会写回该描述的模板字符串（避免重新生成时回退）。
  - 过时注释：`ControllerScreen` / `ControllerMenu` 的 “ten multiblock controllers” → “eleven”，`HatchMenu` 的
    “six hatch blocks” → “seven”；`ControllerBlock` 的 “nine” 已在 P2 修正。
  - README 中多人测试服 jar 名改为实际使用的 `mods/ad_astra_dyson-0.21.0-m1.jar`。
  - `docs/M1_REPORT.md` 顶部「规模」表加注：该表是 M1 完成时快照，当前规模见 README（脚本生成）与 CHANGELOG。
- **README 拆分与规模指标脚本化**：
  - 新增 `docs/CHANGELOG.md`：P0–P3 的完整记录从 README 移入（每项保留根因/改法/验证/产物），README 只留一段
    「变更记录」摘要 + 链接；README 继续作为功能规格、构建方式与已知缺口的主文档。
  - 新增 `tools/report_stats.py`：统计 Java 文件/行数、资源 JSON 分类计数、PNG（含 GUI）、中英语言键数，并把结果写入
    README 中 `STATS:BEGIN/END` 标记之间的「规模（脚本生成）」行；`--update` 刷新、`--check` 校验是否过期（不一致返回 1）。
    原先手写的资源计数行（多次出现漂移）已替换为该生成块。
- **仓库与生成器卫生**：
  - 新增 `tools/README.md`：逐个说明 9 个脚本的职责、覆盖范围与依赖，列出**手工维护的资源**（进度 JSON、手工追加的
    语言键、太阳站维度/行星 JSON、控制器配方、除 `LaunchVehicleModel.java`/`ModRegistry.java` 骨架外的 Java 源码）。
  - `tools/generate_data.py` 增加破坏性运行保护：检测到 `assets/` 或 `data/` 已存在时默认拒绝执行并提示会清空
    M1–P4 资源与覆写 `ModRegistry.java` 骨架，需显式 `--force`；文档中明确不要对当前仓库运行。
  - 删除 `tools/__pycache__/`（`.gitignore` 已忽略 `__pycache__/` 与 `*.pyc`）；`run/`、`build/`、`.gradle*/` 保持忽略不入库。
- **产物校验复核**：`dist/ad_astra_dyson-0.21.0-m1.jar` 与同名 `.sha256` 一致（sha256
  `28ebfeaeb22c9326462f12ea05a8824c43f42c94ca0bc269fc55726ccf125164`，因 `mods.toml` 描述修正重新打包，
  1,037,301 字节），`dist/.sha256` 冗余副本已在 P0 删除，测试服 `mods/` 已同步为同一文件；
  `python tools/report_stats.py --check` 通过。
- **验证**：`./gradlew build --offline` 通过（含 `selfTest` 122/122；本轮只改注释/描述/文档与工具脚本，Java 逻辑未变，
  行为与 P3 相同）；`python tools/report_stats.py --check` 输出 “README.md stats block is up to date”。
  客户端与实机行为无变化，无需新增实机项。

### P3 修正（2026-12-31 20:20，实机反馈）

- 用户实机反馈：发射台升空时火箭上下颠倒（底朝上、头朝下），且升空距离太短、来不及看清就消失。
- 原因：`LaunchVehicleModel` 与 Ad Astra 原版火箭模型一样采用实体模型空间（+Y 朝下，头锥在负 Y、喷口在正 Y）；
  物品渲染器里有 `Rz180` 翻转，而新的 `LaunchPadRenderer` 漏了这一步，导致模型以 +Y 朝上渲染（倒立）。
- 修正：
  - `LaunchPadRenderer` 在偏航旋转后补上 `Axis.ZP.rotationDegrees(180)`，模型原点相应抬高到
    `PAD_FLOOR_Y + 3.25`（翻转后喷口在原点下方 3.25 格），火箭竖直、喷口落在台面 y+1、箭尖在控制器上方 11.75 格。
  - 升空动画从 30 tick / 加速度 18 改为 **70 tick（3.5 秒）/ 加速度 16 格/s²**，最高上升约 98 格；上升公式抽为
    `ControllerBlockEntity.liftRise(elapsedTicks)` 供渲染器与服务端粒子共用；升空期间每 tick 在火箭喷口处补火焰与浓烟尾迹
    （`LaunchPadLogic.liftTrail`），便于看清飞行轨迹。
  - `ControllerRenderer` 的发射台渲染包围盒高度由 14 格扩到 122 格，覆盖整个升空轨迹（避免抬头看火箭时被视锥剔除）。
- 验证：`./gradlew build --offline` 通过（`selfTest` 122/122）；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,037,662 字节，
  sha256 `67fdd890182aec0af83d4789cf0a8b6ba8a9a14f19d302eabe210e601cfb90b9`，`.sha256` 与测试服 `mods/` 已同步。
  实机观感（火箭朝向、升空高度与时长、尾迹）待用户确认。

### P3 修正二（2026-12-31 20:30，实机反馈：升空卡顿、返回落地、空间站着陆/返回动画）

- 用户反馈：升空动画一卡一卡；希望火箭飞走后隔几秒再回来并带落地效果；空间站一侧也要有着陆与返回动画。
- **升空卡顿根因与修正**：原先服务端每 2 tick 用方块更新包同步一次 `liftTicks`（10 Hz），渲染器按该值计算高度，
  所以每 100 ms 跳一格。现在服务端只在动画开始与结束时同步；客户端渲染器为每个控制器位置维护本地动画时钟
  （`Anim(startTick, remainingAtStart)`，以客户端 `gameTime + partialTick` 连续计时；服务端计时器被重新置满时
  视为新一次发射/到达并重启本地时钟），逐帧插值位置，运动完全平滑。服务端粒子尾迹仍按 20 Hz 跟随同一公式。
- **发射台完整往返（170 tick / 8.5 秒）**：`LIFT_ASCENT_TICKS=70`（加速上升至约 98 格）→ `LIFT_AWAY_TICKS=50`
  （飞行中，火箭不可见、无尾迹）→ `LIFT_LANDING_TICKS=50`（减速下降回台面，`liftLandingRise` 缓出曲线，落地速度为 0）。
  落地时播放重物落地声 `ANVIL_LAND` + 一圈尘土 `CLOUD` 与 `LARGE_SMOKE`（`LaunchPadLogic.landingEffects`），随后火箭
  重新停回发射台（可复用）。上升与下降阶段每 tick 在喷口处喷火焰/浓烟尾迹。
- **空间站接收模块的着陆与返回动画（150 tick / 7.5 秒）**：`ControllerBlockEntity` 新增 `arrivalTicks`
  （`ARRIVAL_DESCENT_TICKS=50` 从 60 格高空缓出下降 → `ARRIVAL_LANDED_TICKS=40` 停在模块中央卸货 →
  `ARRIVAL_ASCENT_TICKS=60` 加速升空返回），由 `SpaceStationHelper.launch → enqueueRocketCargo` 触发并在开始/结束时同步；
  `StationReceiverLogic` 负责计时、着陆声/尘环、起飞声/烟雾、升降尾迹，并把**货舱卸载改为着陆后才开始**
  （`ARRIVAL_DESCENT_TICKS` 之后才从 `inboundCargo` 取货，发射期间货物不再提前冒出）；动画进行中再次发射只排队、不重启动画。
  着陆点为 7×7 无顶盖接收模块的中心（`stationCenter()` = 控制器前方 3 格），火箭从顶部开口落入模块内部。
- **渲染器合并**：`LaunchPadRenderer` 改为 `RocketAnimationRenderer`，同时负责发射台与空间站接收模块的火箭动画
  （共用一个模型与绘制方法；按火箭当前高度采样光照，夜里高空仍受天光照明）；`ControllerRenderer` 为空间站接收模块
  增加渲染包围盒（高 90 格，覆盖 60 格降落起点与 72 格升空终点）。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.166s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,041,965 字节，sha256
  `bba68e83efbf13b3e69cf0730968cc32c0a7362af32f555df417598f7354a5b9`，`.sha256` 与测试服 `mods/` 已同步，
  README 规模行已刷新。动画平滑度、往返落地与空间站动画的实机观感待用户确认。

### P3 修正三（2026-12-31 20:37，实机反馈：停放的火箭不见了/“收进去”）

- 用户反馈：主世界发射台上的运载火箭应该停在台面上，不应该“收进去”（看不到）。
- 根因：发射台的火箭物品只存在于服务端方块实体的 `rocket` 槽位，`getUpdateTag()` 从未把它是否停放同步给客户端；
  渲染器却用客户端 `be.launchPadRocket()`（客户端该槽位恒为空）判断是否绘制停放的火箭。结果只有在
  `liftTicks > 0` 的升空/降落动画期间能看到火箭，动画结束、或平时停放/从界面/输入仓装入火箭时，火箭在客户端不可见。
- 修正：
  - `ControllerBlockEntity` 的 `getUpdateTag()` / `saveAdditional()` 增加 `HasRocket`（火箭槽是否非空），
    `loadAdditional()` 读入 `syncedHasRocket` 并提供 `hasDockedRocket()`；`rocket` 槽位 `onContentsChanged` 在服务端
    自动 `syncToClient()`（用 `suppressSync` 避免读档时触发），界面放入/取出、右键装入、物品输入仓自动装车都会立即同步。
  - `RocketAnimationRenderer.renderLaunchPad` 改用 `be.hasDockedRocket()` 判断停放状态：平时、装入瞬间以及
    8.5 秒往返动画结束后，火箭都会重新/一直立在发射台中央；升空—飞行间隔—降落期间仍按本地动画时钟隐藏/下降。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122）；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar`
  1,042,310 字节，sha256 `e000f851fa1fd34fa02142ec8795aed0f03669362d2396219c05f0b667f2d3b7`，
  `.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。实机观感（停放可见、装入即出现、降落回来后停在台上）待用户确认。

## 新功能：货运频道（2026-12-31 23:15，实机需求）

需求：主世界的运载火箭发射台与空间站上的接收模块都可以设置频道（0~1000），只有频道相同的发射台才会把货物送到对应的接收模块，
避免多个发射平台都送到同一个接收平台。

- **数据与同步**：`ControllerBlockEntity` 新增 `channel`（`CHANNEL_MIN=0` / `CHANNEL_MAX=1000`，默认 0），随 NBT（`Channel`）与
  方块更新包保存/同步；`GuiLayout` 新增逻辑数据槽 `C_CHANNEL`（`C_DATA_COUNT` 17→18，经 `PackedData` 拆分传输）。
- **配对规则**：`SpaceStationHelper.check/launch` 与 `ControllerBlockEntity.findStationReceiver` 增加频道参数，只匹配同频道的
  已成型空间站接收模块；新增结果 `NO_RECEIVER_CHANNEL`（有接收模块但都不在该频道），与 `NO_RECEIVER`（一个都没有）区分；
  发射台界面状态码新增 7「等待频道 N 的接收模块」，发射成功提示也带上频道号。
- **界面**：发射台与空间站接收模块的控制器界面底部新增频道行（「频道」标签 + 数字输入框 + 「设定」按钮 + 「0~1000」提示），
  输入框只接受 0~1000 的数字，点按钮或按回车提交；客户端通过新的 C2S 包 `SetChannelPayload` 发送，服务端校验距离、控制器类型后
  限幅写入并回显「频道已设为 N」。输入框在结构未成型时隐藏（该行仍显示成型校验原因），已提交的值在服务端回显前保持显示。
  原底部「火箭货物/燃料」与「右侧：载荷槽」提示移到悬停载荷槽的 tooltip 中（不占频道行空间，内容不变）。
- **Jade**：控制器服务端数据增加 `Channel`，客户端提示新增「频道：N」（仅发射台与空间站接收模块显示）。
- **文案**：中英各新增 9 个键（`gui.ad_astra_dyson.channel.*`、`launch_pad.status.no_receiver_channel`、`launch_pad.slot_hint`、
  `message.ad_astra_dyson.channel.set`、`rocket.no_receiver_channel`、`jade.ad_astra_dyson.controller.channel`），
  `rocket.launched` 增加频道参数；发射台/空间站接收模块的 JEI 信息页补充频道说明；语言键现各 365 个。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122，语言键一致性与字面键检查通过）；带 4 前置的
  `./gradlew runServer --offline` 冒烟 `Done (2.143s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar`
  1,048,623 字节，sha256 `3a231077a48424cbcc2e86587729ad2eca7086070878470ec6dc68f427828a86`，`.sha256` 与测试服 `mods/`
  已同步，README 规模行已刷新。界面输入与跨频道配对的实际观感待用户实机确认。

## 修正：火箭碰撞体积与高空尾迹消失（2027-01-01 07:40，实机反馈）

- **停放火箭碰撞体积**：`ControllerBlockEntity.hasParkedRocket()`（成型、已停放且 `liftTicks == 0`；服务端读火箭槽、客户端读同步的 `HasRocket`），
  `ControllerBlock.getCollisionShape` 在发射台停放火箭时返回「控制器整格 + 火箭碰撞箱」的并集（按朝向缓存；半宽 1.125 格 ≈ 助推器外缘，
  高度 10.75 格 = 喷口落在台面 y+1 到箭尖；中心为台面中心 = 控制器前方 2 格）。玩家/实体无法穿过停放或倒计时中的火箭；
  升空/飞行/降落动画期间不启用，落地停稳后恢复；拆结构/取走火箭立即消失。
- **升空尾迹提前消失**：原版 `ServerLevel.sendParticles` 只发给距粒子位置 32 格内的玩家，火箭爬升超过 ~32 格后尾迹就没了。
  新增 `ControllerEffects.sendParticlesAround`：遍历同维度玩家，对距发射台/接收模块中心 128 格（水平距离）内的玩家用
  `ServerLevel.sendParticles(player, type, true, ...)` 逐个直发（不看粒子高度）。发射台倒计时/发射/升空与降落尾迹/落地烟尘、
  空间站接收模块下降/着陆/起飞尾迹全部改走该助手，火箭升到 ~98 格全程可见。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.875s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,050,109 字节，sha256
  `398ac270bd438ed22810e947d788fa98cf81c5b27d213a570cde51d7c258ef6f`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  碰撞手感（能否被火箭挡住、能否站在旁边）与高空尾迹的实机观感待用户确认。

### 修正：火箭碰撞体积未生效（2027-01-01 07:49，实机反馈）

- 用户反馈：加了碰撞体积后仍然没有碰撞。
- 根因：`BlockCollisions` 只遍历与实体 AABB 相交（外加 1 格）的方块，碰撞形状挂在控制器方块上、却伸到前方 2 格的台面中心，
  玩家从台面/侧面走近火箭时 AABB 根本不会覆盖控制器方块所在格，因此 `ControllerBlock.getCollisionShape` 永远不会被查询到。
- 修正：改为独立的不可见碰撞实体（与载荷实体的旋转碰撞箱同一套机制，已验证可挡住玩家）：
  - 新增 `entity/RocketCollisionEntity`（`EntityType` 注册为 `ad_astra_dyson:rocket_collision`，`ModEntities`）：
    包围箱 2.25×2.25×10.75 格，位置在发射台中心（`launchPadCenter`，喷口落在 y+1），`canBeCollidedWith=true`、`isPickable=false`、
    `isPushable=false`、不可推动、无重力；`tick` 每 tick 校验控制器：BE 存在但未成型/无停放火箭时立即 `discard()`，
    BE 暂时缺失（区块加载中）容忍 20 tick；存档保存 `Controller` 坐标。
  - `LaunchPadLogic` 每 5 tick 在 `hasParkedRocket()` 为真时调用 `ensureCollisionEntity` 在台面中心生成/去重碰撞实体；
    动画开始（`liftTicks>0`）后实体自行移除，落地停稳后重新生成。
  - 客户端注册空渲染器 `client/RocketCollisionRenderer`（火箭本体仍由控制器方块实体渲染器绘制）；移除无效的
    `ControllerBlock.getCollisionShape` 覆写。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.165s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,053,575 字节，sha256
  `6789ae941b72b354b1de37b4347b503706a2a50617a6fcd069dbe7875854a785`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  碰撞手感与是否仍能穿过火箭待用户实机确认。

### 修正：Jade 悬停火箭碰撞实体显示注册名（2027-01-01 08:20，实机反馈）

- 用户反馈：玉（Jade）对着停放的运载火箭时，显示的是 `entity.ad_astra_dyson.rocket_collision` 注册名而不是名称。
- 修正：中英文各新增实体名称键 `entity.ad_astra_dyson.rocket_collision` =「运载火箭」/「Launch Vehicle」（与 `payload_module` 一致，
  `Entity.getDisplayName()` 默认读取该键）；语言键现各 366 个。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 含语言键一致性检查通过）；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar`
  1,053,602 字节，sha256 `93d913a2b51b1de2faf1a7305884fa736f66dd06efdd787a3fae067d4152eff4`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

## 新功能：运载火箭携带货运燃料 + 接收模块流体输出（2027-01-01 08:26，实机需求）

需求：发射矩阵在空间站部署模块要消耗火箭燃料，在空间站现产太麻烦；让运载火箭把主世界生产的燃料作为货物带到空间站，
由空间站接收模块的流体输出口输出（运输的燃料，与火箭发射时消耗的自身推进剂分开）；并确保燃料合成塔在太阳空间站可用。

- **货运燃料（与推进剂分开）**：
  - 新增配置 `rocketCargoFuelCapacity`（默认 8000 mB，0 为关闭）与物品组件 `ad_astra_dyson:rocket_cargo_fuel`（`ModComponents.ROCKET_CARGO_FUEL`）。
  - `LaunchPadLogic`：发射台燃料罐先把停放的火箭自身推进剂补满到 `rocketFuelCapacity`（4000 mB），剩余燃料再装入火箭货运燃料罐；
    火箭飞行动画期间（`liftTicks > 0`）不再补油/装货，落地后恢复。
  - `SpaceStationHelper`：`check` 允许“只有货运燃料、没有载荷模块”的发射（`NO_CARGO` 仅在两者皆空时返回），
    新增 `RECEIVER_FUEL_FULL`（接收模块燃料罐 + 排队燃料已满时等待，界面状态 8「接收模块燃料已满」）；
    `launch` 按载荷扣推进剂不变，货运燃料按接收模块剩余空间送达并扣减火箭上的数量（多余留在火箭上）；
    成功提示按“仅燃料 / 载荷+燃料 / 仅载荷”分别显示（`rocket.launched_fuel` / `rocket.launched_both` / `rocket.launched`）。
  - `RocketItem` 提示新增「货运燃料：x / 8000 mB」，`isFoil` 也把货运燃料计入；发射台载荷槽悬停提示新增货运燃料行（`C_AUX6`）。
- **空间站接收模块**：
  - 结构（`MultiblockType.SPACE_STATION_RECEIVER` + `MultiblockBlueprint`）新增必需接口仓 `FLUID_OUTPUT`，位置正面底部右（1,0,0），
    与左侧物品输入仓对称；投影、JEI 结构端口说明同步更新（旧存档需补放该仓才会重新成型）。
  - 控制器为接收模块创建 16000 mB 火箭燃料罐（`STATION_FUEL_CAPACITY`），新增 `inboundFuel` 排队（NBT `InboundFuel`）、`enqueueRocketFuel`、`fuelSpace()`；
    `StationReceiverLogic` 在着陆（`cargoReady`）后把排队燃料卸入燃料罐，并每 tick 推入流体输出仓 / 相邻流体容器；
    界面悬停右侧载荷槽显示「燃料 x / 16000 mB」（复用 `C_TANK3`/`C_TANK3_CAP`）。
  - 只送燃料的发射同样触发接收模块的到达动画。
- **燃料合成塔**：代码中不存在温度/维度限制（排查确认无任何温度判定）；JEI 信息页补充“无温度/维度限制，建在日冕合金甲板上即可正常生产”。
  若实机仍看到温度相关提示，请提供截图以确认是否来自其他模组。
- **文案**：中英各新增 7 键（`tooltip.ad_astra_dyson.rocket_cargo_fuel`、`gui.ad_astra_dyson.launch_pad.cargo_fuel_line`、
  `gui.ad_astra_dyson.station.fuel_line`、`gui.ad_astra_dyson.launch_pad.status.receiver_fuel_full`、
  `message.ad_astra_dyson.rocket.receiver_fuel_full`、`message.ad_astra_dyson.rocket.launched_fuel`、
  `message.ad_astra_dyson.rocket.launched_both`，现各 373 键），并更新发射台 / 空间站接收模块 / 燃料合成塔 / 发射矩阵的 JEI 信息与火箭物品说明；
  `tools/gen_conveyor.py` 模板中的接收模块端口文案同步更新。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.178s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,056,939 字节，sha256
  `4359d7e955aa67c0d36e93c9f715f2cb77234973c91b6fc3489b43b536a72d41`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  实机需确认：发射台装填货运燃料与燃料-only 发射、接收模块补放流体输出仓后重新成型、燃料从输出仓流到发射矩阵。

### 补充：燃料合成塔在太阳空间站“温度过高，无法生产”是功能（2027-01-01 08:43，用户澄清）

- 用户澄清上一轮提到的“燃料合成塔建在太阳空间站会显示温度过高，无法生产”**是想要的功能**（而不是 bug），目的是让玩家在主世界生产燃料、
  由运载火箭作为货运燃料运到空间站，避免在空间站现产。
- 实现：
  - `FuelTowerLogic.tick`：在太阳空间站维度（`SolarStation.isSolarStation(level)`）直接拒绝运行（不抽能量、不消耗液氢/液氧/戴斯粉、不推进进度，
    已有进度清零），控制器界面进度行显示警告色「温度过高，无法生产」（`gui.ad_astra_dyson.fuel_tower.too_hot`，中英各新增 1 键，现各 374 键）。
  - JEI 信息页更新：说明太阳空间站温度过高无法生产，请在主世界生产后用运载火箭作为货运燃料运到空间站接收模块的流体输出仓；
    README 同步更正上一轮的“无温度限制”表述。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 122/122）；带 4 前置的 `./gradlew runServer --offline` 冒烟通过、无 ERROR/异常；
  新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,057,141 字节，sha256 `ecd0de8cd8ff0a71cee0daf9cc026ace30a6117e40170cdf23a3e6127797b851`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

## 功能与打磨：发射条件三模式、接收模块燃料界面、频道唯一、P2/P3（2027-01-01 08:53，用户需求）

- **发射条件三模式（发射台）**：
  - 新增 `util/LaunchRules`（纯逻辑：`MODE_PAYLOAD_FULL=0` 默认 / `MODE_FUEL_FULL=1` / `MODE_BOTH_FULL=2`，`isPayloadFull`（1 框架或 6 帆）、
    `isFuelFull`、`isLaunchReady`、`nextMode`/`clampMode`；燃料罐容量为 0 时燃料模式回退为满载负荷）。
  - `ControllerBlockEntity` 新增 `launchMode`（NBT `LaunchMode`、更新包、逻辑数据槽 `C_LAUNCH_MODE`，`C_DATA_COUNT` 18→19）与 `cycleLaunchMode`；
    `ControllerMenu` 新增 `BUTTON_CYCLE_LAUNCH_MODE`；`ControllerScreen` 在发射台界面频道行右侧加切换按钮（满载负荷 / 满载燃料 / 满载负荷+燃料），
    提示当前条件；`LaunchPadLogic` 只在满足条件时开始倒计时，倒计时中条件被破坏即中止；状态码新增 9/10/11（等待满载负荷/燃料/两者）。
    默认「满载负荷」使空火箭/只有燃料时不再自动发射，解决此前燃料自动往返循环。
- **接收模块燃料界面可见**：`ControllerScreen` 把接收模块原本空置的进度条改为燃料条（`C_TANK3`/`C_TANK3_CAP`），进度行显示「燃料：x / 16,000 mB」，
  悬停进度条显示流体提示；接收模块燃料罐容量改为配置 `stationFuelCapacity`（默认 16000，`ControllerBlockEntity.STATION_FUEL_CAPACITY` 常量移除）。
- **一个频道只能设置一次**：`ControllerIndex` 新增已成型发射台索引与 `controllers(kind)`；`ControllerBlockEntity.findChannelOwner` 按同类控制器
  （发射台之间、接收模块之间，允许一个发射台与一个接收模块共用同一频道配对）检查占用；`SetChannelPayload` 设置前校验，冲突时提示
  「频道 N 已被其他运载火箭发射台/空间站接收模块使用（一个频道只能设置一次）」并拒绝。
- **P2 文档/生成器**：README 更新过时描述（空间站接收模块正面底部右为必需流体输出仓、旧存档需补放）、发射条件/频道唯一/接收模块燃料界面说明、
  已知缺口（自检 143 项、新功能待实机）；`tools/gen_conveyor.py` 的空间站接收模块与燃料塔 JEI 信息模板同步为当前文案；
  JEI 文案中的容量注明默认值与配置项。
- **P3 测试/重构**：`SelfTest` 新增 21 项检查（现 143 项：发射条件三模式与边界、禁用燃料罐回退、接收模块必需流体输出仓、
  发射台必需流体输入仓、`GuiLayout` 数据索引、频道限幅）；`ControllerBlockEntity` 抽出 `pullFluidFromInputs` / `pushFluidToOutputs`
  供发射台、发射矩阵、燃料塔、接收模块共用；删除无调用者的 `SpaceStationHelper.failureMessage`。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 143/143）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.172s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,059,815 字节，sha256
  `961f0766fd2ef7b10f7cabf4c9fa47a2581b9b8195dad4bf7f41807816f799e3`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  界面按钮、等待状态、燃料条与频道冲突提示待玩家实机确认。

### 补充：发射台界面显示运载火箭当前燃料（2027-01-01 09:11，实机反馈）

- 用户反馈：发射台界面看不到运载火箭当前燃料（此前只在悬停右侧火箭槽的 tooltip 里）。
- 修改：
  - `ControllerScreen`：发射台停有火箭且未倒计时时，在右侧栏（频道行上方 y=41/50，x=108）常驻显示两行紧凑读数：
    「推进剂 x/y」（`C_AUX2` / `rocketFuelCapacity`）与「货燃 x/y」（`C_AUX6` / `rocketCargoFuelCapacity`），用 `shortNumber`（如 `4k/4k`、`0/8k`），
    有货运燃料亮色、为空暗色；悬停该区域（`GuiLayout.CONTROLLER_LAUNCH_FUEL_AREA`）显示精确 mB 的两行提示；原火箭槽 tooltip 保留。
  - 状态行限制宽度 78 px（`plainSubstrByWidth`）避免与右侧读数重叠，并精简中英状态文案（如「未装载载荷」「仅主世界可发射」「等待频道 N」「等待两者满载」等），
    状态 5 改用紧凑数字；英文状态同步缩短。
  - 发射条件按钮中文「满载负荷+燃料」缩短为「负荷+燃料」，避免 56 px 按钮文字溢出（完整说明仍在按钮悬停提示里）。
  - 中英各新增 4 键（`launch_pad.propellant_short`、`cargo_fuel_short`、`propellant_line` 等，现各 387 键）。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 143/143）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.030s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,060,240 字节，sha256
  `707f00341eec2893cdb0eee3992f24a0fb43e29cacc46845a1c4c1080894f385`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  界面读数排版与按钮文字待用户实机确认。

### 修复：投影渲染导致客户端崩溃（2027-01-01 09:18，实机崩溃日志）

- 现象：手持投影工具/结构放置器显示多方块投影时游戏立刻崩溃：`java.lang.IllegalStateException: Not building!` at
  `GhostBuffer$AlphaVertexConsumer.addVertex` ← `ProjectionRenderer.onRenderLevel`（`renderSingleBlock`）。
- 根因：P2 优化时为避免每帧新建 `GhostBuffer`，按底层 `MultiBufferSource` 实例复用了同一个 `GhostBuffer`，
  其中按 `RenderType` 缓存的 `VertexConsumer` 是上一帧的 `BufferBuilder`；每帧末尾 `endBatch(RenderType.translucent())`
  会结束该 BufferBuilder，下一帧继续向它写顶点就触发 “Not building!”。
- 修正：`ProjectionRenderer` 每帧新建 `GhostBuffer`（撤销跨帧复用），保留每帧内按 RenderType 的缓存；
  删除 `GhostBuffer.delegate()` 与 `ProjectionRenderer.ghostBuffer` 静态字段/辅助方法；投影扫描快照（每 tick 一次）与动作栏节流保持不变。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 143/143）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (1.966s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,060,104 字节，sha256
  `c96a76a38f958ee6e639d015c5861518af8b30dd55814e45cb1de0fd61b10d1a`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  客户端投影显示待用户实机确认。

## 打磨：侧边信息框、频道自动分配、投影近距离渲染、P2/P3（2027-01-01 09:30，用户需求）

- **侧边信息框（Mekanism 风格）**：新增 `client/ControllerInfoPanel`（118 px 宽、半透明底+青色饰条、自动换行），
  `ControllerScreen` 在发射台/接收模块界面右侧（空间不足时自动放到左侧）绘制：
  发射台显示频道、发射条件完整句、完整状态/倒计时、推进剂 x/y mB、货运燃料 x/y mB（无火箭时显示「未放入运载火箭」）；
  接收模块显示频道、燃料 x/y mB、载荷槽内容。移除面板内右侧的紧凑燃料读数（`GuiLayout.CONTROLLER_LAUNCH_FUEL_AREA` 等常量与相关 tooltip 已删），
  主面板状态行恢复完整文案并按 140 px 截断；中英文状态文案恢复为完整句子（英文不再只显示 `Fuel`/`Overworld` 等缩写），
  新增 `launch_pad.mode.full.*` 完整句键与 `info_panel.channel`、`station.payload_line` 键，删除无引用的 `channel.range` 与临时 `*_short` 键（现各 389 键）。
- **频道自动分配**：新增 `util/ChannelRules.firstFree(max, occupied)`（从 0 依次找第一个空闲值）；
  `ControllerBlockEntity.validate` 在结构每次**新建/重建成型**时，以及加载的已成型控制器与同类其他控制器频道冲突时，
  自动从 0 扫描并把第一个未占用频道设为当前频道（`findChannelOwner` 排除自身）；成型后手动设频道仍走 `SetChannelPayload` 的唯一性校验与冲突提示。
- **投影近距离不渲染修复**：删除 `ProjectionRenderer` 中“玩家与投影原点距离 < 1.5 格直接 return”的判断（`MIN_DISTANCE` 常量一并移除），
  贴近投影或靠近控制器看投影时也会正常渲染；跨帧 `GhostBuffer` 崩溃修复保持不变。
- **P2 文档/生成器**：`tools/gen_conveyor.py` 的 `ZH_UPDATES`/`EN_UPDATES` 模板全部与当前语言文件同步（13 处过时文案）；
  `tools/README.md` 补充 `gen_gui.py` 只画背景框、侧边信息框/频道行/按钮由代码绘制，以及新增手写类（`LaunchRules`、`ChannelRules`、
  `RocketCollisionEntity`、`ControllerInfoPanel`）与容量配置项说明；README 更新侧边信息框、频道自动分配、接收模块界面与已知缺口。
- **P3 测试/重构**：`SelfTest` 新增 5 项 `ChannelRules` 检查（现 148 项通过）；界面信息面板抽为独立类，`ControllerScreen` 只负责组织信息行。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 148/148）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (1.979s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,062,778 字节，sha256
  `c2081bacc8da21318344aae32e81d80542c524b9502a3cf58d1e25d64fd574cb`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  侧边信息框排版、频道自动编号与近距离投影渲染待玩家实机确认。

### 修复：侧边信息框与 JEI 重叠（2027-01-01 09:39，实机反馈）

- 用户反馈：打开 JEI 时侧边信息框被 JEI 物品列表盖住；希望信息框能把 JEI 挤开，而不是缩写/截断信息框。
- 修正：在 `AdAstraJeiPlugin.registerGuiHandlers` 中为 `ControllerScreen` 注册 `IGuiContainerHandler#getGuiExtraAreas`，
  返回 `ControllerScreen.infoPanelArea()`（按当前行数换行计算出的屏幕坐标矩形）；JEI 会把它作为 GUI 排除区域，
  自动移动/收缩自己的物品与书签面板让开（与配方书/状态效果的机制相同）。
- 顺带把 `ControllerInfoPanel` 加宽到 128 px 并把换行/测量拆成 `measure` + `wrap`，`ControllerScreen` 抽出 `infoPanelLines`
  供渲染与 `infoPanelArea` 共用，避免两处计算不一致。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 148/148）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.291s)!`、无 ERROR/异常；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,064,256 字节，sha256
  `0d0b70950924de05d18a13d26b5a8b491c5363c7fc8df0ca21ece59e94162a24`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  JEI 让位效果待玩家实机确认。

### P1–P3 收尾（2027-01-01 12:40–13:00，用户确认 P1 第 1 项后要求做完全部 P1/P2/P3）

- **频道自动分配反馈（P1-2）**：抽出纯逻辑 `ChannelRules.assignOnFormation(current, wasFormed, conflict, max, occupied)`
  （新建/重建从 0 扫描；已成型且无冲突保留原频道；冲突时改到最小空闲频道；无空闲保留原值）。`ControllerBlockEntity.validate`
  在频道因成型/冲突被改动时向 64 格内玩家发送动作栏「频道已自动设为 N」；冲突且无空闲频道时只提示一次
  「没有空闲频道可分配，保留当前频道 N」（新增 `message.ad_astra_dyson.channel.auto` / `channel.no_free`）。
  旧存档不冲突的控制器仍保留原频道，重建则按需求从 0 重扫。
- **侧边信息框收尾（P1-3）**：
  - 几何常量移入 `GuiLayout`（`INFO_PANEL_WIDTH/PAD/LINE_HEIGHT/TEXT_WIDTH/infoPanelHeight/infoPanelX/infoPanelY`）：
    右侧放不下放左侧，两侧都放不下时夹回屏幕内（纵向同理），`ControllerScreen.infoPanelArea()` 与 `ControllerInfoPanel` 共用。
  - 接收模块侧边信息框新增「到达阶段（到达中 / 正在卸货 / 返航中）」与「待卸载荷 ×N / 待卸燃料 x mB」行；
    发射台侧边信息框在升降动画期间新增「运载火箭升空/返航中」行。容器数据新增 `C_ANIM_TICKS=19`、`C_INBOUND_CARGO=20`、
    `C_INBOUND_FUEL=21`（`C_DATA_COUNT` 19→22），`ControllerGuiData` 统一提供。
  - 主面板状态行（140 px 截断）悬停时显示完整文本：发射台状态/倒计时、燃料塔「温度过高，无法生产」。
- **Jade 补充（P1-3）**：`ProjectionJadePlugin.ControllerDataProvider` 新增服务端数据 `LaunchMode`、`Propellant/PropellantCap`、
  `CargoFuel/CargoFuelCap`、`Fuel/FuelCap`、`InboundCargo`、`InboundFuel`、`TooHot`；`JadeControllerCompat` 显示发射条件、
  发射台火箭推进剂/货运燃料、接收模块燃料与待卸队列、燃料塔在太阳空间站的「温度过高，无法生产」（新增
  `jade.ad_astra_dyson.controller.inbound_cargo/inbound_fuel`）。
- **发射条件与配置（P1-4）**：`gui.ad_astra_dyson.launch_pad.mode.tooltip` 与 JEI 发射台信息页补充说明「满载燃料」只检查货运燃料罐、
  带部分载荷也会发射，「满载负荷+燃料」要求两者都满（中英同步）；接收模块燃料罐容量 `stationFuelCapacity` 由
  `ControllerBlockEntity.serverTick` 每 tick 对比并 `setCapacity`，改配置后已建好的接收模块下一 tick 生效（`rocketCargoFuelCapacity`
  原本就在装油/判定时实时读取）。顺手删除 `getUpdateTag` 中重复写入的 `Channel`/`LaunchMode`。
- **P2 文档/生成器**：`tools/gen_gui.py` 头部注释列出代码绘制控件（频道框 50,59 36×12、设定按钮 88,59 24×12、
  发射条件按钮 116,59 56×12、进度条复用为燃料条/倒计时、128 px 侧边信息框与 JEI 排除区域）及坐标来源；
  `tools/README.md` 补充 `ControllerInfoPanel`/JEI 排除区域、`ChannelRules.assignOnFormation`、`ReceiverFuelRules`、
  `ControllerGuiData`/`ControllerInfoContent`/`JeiCategories`/`JeiTransferHandlers`、22 个容器数据槽与 Jade 服务端数据键；
  README 更新侧边信息框/频道提示/Jade/接收模块界面描述与已知缺口（实机确认项、本轮待确认项、长期缺口、重构行数）。
- **P3 测试/重构**：新增纯逻辑 `util/ReceiverFuelRules`（剩余空间/卸货量/单次可送达量）并让 `fuelSpace()`、`StationReceiverLogic` 卸油、
  `SpaceStationHelper.launch` 送达量统一走它；`SelfTest` 新增 `channelAssignment`（8 项）、`receiverFuelRules`（10 项）、
  `infoPanelGeometry`（12 项）并更新容器数据布局检查、语言键扫描扩展到 `message.*`（现 176 项通过）。
  类拆分：`ControllerBlockEntity` 1412→1362 行（`ControllerGuiData` 承担 `containerData()` 与 aux 分支）、
  `ControllerScreen` 582→513 行（`ControllerInfoContent` 承担侧边信息框/载荷槽/状态行文本）、
  `AdAstraJeiPlugin` 631→250 行（`JeiCategories` 承担配方分类，`JeiTransferHandlers` 承担 + 按钮传输处理器）。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 176/176）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.457s)!`、0 ERROR；中英文各 399 键且键集一致；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,073,591 字节，
  sha256 `f51993be9ddeb9ae05b8aedb6f663fef80b541f762a9ab85e7649773d982bd57`，`.sha256` 与测试服 `mods/` 已同步，
  README 规模行已刷新。仍无 gametest，EMI 未实测，新增 UI/Jade 文案待玩家客户端确认。

### 转台与传送带齐平（2027-01-01 13:06，实机反馈）

- 用户反馈：转台的控制器与传送带在同一层，整个 7×7×1 底座把圆盘顶高一整格，接上传送带很突兀；希望把控制器/底座放到传送带下一格，让传送带直接与圆盘对齐。
- 改法：把转台的「轨道层」从控制器所在层改为**控制器上方一层**（`PayloadRouting.TURNTABLE_RAIL_OFFSET = 1`，
  `turntableRailY(turntable)`），7×7×1 底座与控制器放在传送带下一格（下沉一格）即可让圆盘与带面齐平：
  - 圆盘高度：`DISC_OFFSET_Y` 1.0→1.10（`ControllerRenderer.DISC_Y` 直接取它），圆盘顶面 `1.10 + 0.15 = 1.25` 与轨道层带面 `1 + 0.25 = 1.25` 完全一致；
    载荷在圆盘上的停靠高度（`+0.02`）与传送带上（`+0.25`）只差 0.02 格，不再向上跳一格。
  - `ControllerBlockEntity.turntableCells()`：7×7 占位索引改在 `controller Y + 1`（轨道层），传送带/对接口在 `y+1` 指向圆盘、贴边判定都按该层匹配；
    `PayloadRouting` 的 `sideRailPos`/`exitRailPositions`/`entrySide`/`rimSide`/`railPointsInto`/`turntableBeside(Any)`/`outputSideStatus`/
    `turntableAhead`/`nextBeltStep`/`neighbours` 全部改用 `turntableRailY`。
  - 旧存档里底座与传送带铺在同一层的转台不再连通：`turntableAtDifferentY` 会检测到并把 `y_mismatch` 提示改为圆盘所在高度
    「圆盘在 y=…，请把传送带铺在圆盘所在高度（或把转台整体下移一格）」；把转台整体下移一格（或把传送带抬到圆盘层）即可恢复。
  - 文案：中英同步更新 `gui.ad_astra_dyson.turntable.hint`、`jei.ad_astra_dyson.info.maglev_turntable_core`、
    `jei.ad_astra_dyson.structure.ports.maglev_turntable`、`message.ad_astra_dyson.turntable.y_mismatch`，`tools/gen_conveyor.py` 模板同步；
    README 转台章节补充摆放说明。
  - 自检：`SelfTest` 新增 `turntableAlignment` 3 项（轨道层偏移 = 1、圆盘顶面与带面齐平、圆盘/传送带停靠高度差 ≤ 0.02），现 179 项通过。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 179/179）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.034s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,074,074 字节，sha256
  `60cd4779fa5e2ad2aa03365e66f4b4f13f560382d7c15bf52a819576e728e14b`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  转台下沉摆放后的实际观感与旧存档迁移待玩家客户端确认。

### 转台收尾：侧边信息框、圆盘碰撞与高度、提示溢出（2027-01-01 13:34，用户确认上一轮 P1–P3 与转台齐平后）

- **转台侧边信息框（P1-1/P1-3）**：`ControllerScreen.infoPanelArea()` 现在也覆盖磁悬浮转台（JEI 排除区域随之生效），
  新增 `ControllerInfoContent.turntableInfoLines`，显示「输入 → 输出」「输出侧：传送带就绪 / 箭头朝内无法出料 / 没有传送带」
  「转向耗能 x FE / 90° 或 能量不足，无法转向（需要 x FE）」；新增 `PayloadRouting.legacyBeltsOnControllerLayer`
  检测旧摆放（底座与传送带同层）并在信息框中显示红色警告「传送带与底座同层：请把转台整体下移一格（或把传送带抬到圆盘层）」。
  `PayloadRouting.outputSideStatus` / `railPointsInto` 参数由 `ServerLevel` 放宽为 `Level`，客户端界面可直接计算。
- **圆盘高度与碰撞（P1-2）**：`DISC_OFFSET_Y` 1.10→1.0、`DISC_THICKNESS` 0.15→0.25（圆盘底面贴在底座顶面，顶面 1.25 = 轨道层带面 `1 + RAIL_TOP`）；
  `nodeSurface` 的圆盘停靠高度改为 `轨道层 + RAIL_TOP`（与传送带完全相同，去掉原 +0.02 偏差）。
  新增不可见碰撞实体 `entity/TurntableCollisionEntity`（`ad_astra_dyson:turntable_collision`，7×7×0.25，`HALF = 3.5`）
  + `client/TurntableCollisionRenderer`，`ModEntities`/`ClientRenderers` 注册，`TurntableLogic` 每 5 tick 维护并去重，
  实体自身校验成型状态/跟随中心/结构破坏立即移除；玩家可从传送带平滑走上圆盘并站在盘面上（与传送带同为 0.25 格高），不再脚穿盘面；
  语言键 `entity.ad_astra_dyson.turntable_collision`（磁悬浮转台圆盘 / Maglev Turntable Disc）。
- **按钮提示超出屏幕修复（用户反馈）**：`gui.ad_astra_dyson.turntable.hint` 从数百字长文缩短为一句操作说明
  （完整规则在 JEI 信息页与转台侧边信息框）；`gui.ad_astra_dyson.launch_pad.mode.tooltip` 同步缩短（细节在侧边信息框与 JEI）；
  主面板转台「输入 → 输出」行按 140 px 截断（完整内容见侧边信息框）。中英文各 406 键，`tools/gen_conveyor.py` 模板同步。
- **P2 文档**：`tools/README.md` 补充转台几何常量（`RAIL_TOP`/`TURNTABLE_RAIL_OFFSET`/`DISC_OFFSET_Y`/`DISC_THICKNESS`）、
  `TurntableCollisionEntity`/渲染器、`legacyBeltsOnControllerLayer` 与转台侧边信息框/JEI 排除说明；
  `MultiblockType.MAGLEV_TURNTABLE` 注释补充「底座与控制器放在传送带下一格」；`PayloadRouting.isRailNode/isTurntable` 注释说明
  转台节点是底座层控制器方块、索引/贴边在轨道层；核对 `gen_conveyor.py`/`gen_m1.py` 的 `ZH_UPDATES`/`EN_UPDATES`（各 70 项）与当前语言文件 0 处不一致；
  README 转台章节、已知缺口更新（上一轮 P1–P3 与转台齐平记为已实机确认，列出本轮待确认项，自检 176→183）。
- **自检**：`turntableAlignment` 扩展为 6 项（轨道层偏移、圆盘贴底座顶面、厚度等于传送带、顶面齐平、停靠高度一致、碰撞板尺寸），
  新增转台碰撞实体名语言键检查，现 183 项通过。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 183/183）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.058s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,080,221 字节，sha256
  `fc2574ef7aa887e4e5baeafc71509355786320ebf0b7edac4d797d3945c83c1d`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  转台侧边信息框、圆盘碰撞手感与缩短后的提示待玩家客户端确认。

### P3：转台路由拆分、纯几何自检与载荷提示拆分（2027-01-01 13:46）

- **拆分 `world/TurntableRouting`**：把转台几何/连通/提示规则从 `PayloadRouting`（752→424 行）整体迁出到 `TurntableRouting`（427 行）：
  `TURNTABLE_RAIL_OFFSET`/`DISC_OFFSET_Y`/`DISC_THICKNESS`/`turntableRailY`/`turntableSurfaceOffset`、`sideDirection`/`sideRailPos`/`entryRailPositions`/
  `exitRailPositions`/`entrySide`/`rimSide`/`railPointsInto`/`turntableBeside(Any)`/`gapCellsToTurntable`/`turntableAtDifferentY`/
  `outputSideStatus`/`legacyBeltsOnControllerLayer`/`turntableAhead`/`turntableYaw`；`PayloadRouting` 只保留节点判定、节点表面、路由缓存、BFS、载荷生成与
  `nextBeltStep/neighbours`，调用方（`PayloadModuleEntity`、`ControllerScreen`、`ControllerRenderer`、`TurntableLogic`、`TurntableCollisionEntity`、
  `ControllerBlockEntity`、`HeavyRailBlockEntity`、`SelfTest`）同步改引用。
- **纯几何函数（可无世界测试）**：`sideDirection(facing, side)`、`sideRailOffset(facing, side)`、`outerRowOffsets(facing, side)`、
  `entrySideFor(relX, relZ, facing)`、`rimSideFor(relX, relZ, outward, facing)`、`outputSideStatusFor(anyBelt, anyOutward)`、
  `turntableSurfaceOffset()`；世界方法改为校验高度后委托这些纯函数，行为不变。
- **`SelfTest` 扩展到 213 项**：新增 `turntableGeometry`（30 项）覆盖各朝向的侧边轨道偏移（北/东朝向四侧）、外圈 7 格与边缘格、负数侧别回绕、
  `entrySideFor` 进料侧识别/偏心 ±3 容忍/距离 5 与边缘距离 3 与切向越界拒绝/随控制器朝向变化、`rimSideFor` 边缘格与 outward 校验、
  `outputSideStatusFor` 就绪/仅朝内/无传送带/朝外优先、以及「轨道层传送带带面 = 下一层控制器圆盘表面」的载荷高度连续性（`railY + RAIL_TOP == (railY-1) + turntableSurfaceOffset()`）。
- **拆分 `entity/PayloadHints`**：把载荷卡住原因提示（`hintStuck`/`hintNearby`，约 100 行）从 `PayloadModuleEntity`（542→454 行）拆出，
  实体只保留移动、转向、交互与存档；顺带清理实体未使用的导入。
- **长期缺口复核（P3-13）**：EMI 未在带 EMI 的客户端实测、仅中/英文、完整生存数值节奏待反馈、更早旧存档批量迁移未逐一测试、
  无独立游戏内手册（规则靠 JEI 信息页/侧边信息框/Jade/README）——这些仍记录在 README「已知缺口」，本轮未改变；gametest 仍缺。
- **文档**：`tools/README.md` 更新转台常量归属 `TurntableRouting`、纯几何函数清单与 `PayloadHints`；README 转台章节引用与已知缺口（自检 183→213、
  重构记录补 `TurntableRouting`/`PayloadHints`、说明真实世界连通/旧层提示仍无自动化测试）。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 213/213）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.749s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,083,861 字节，sha256
  `adb6784a5ff9419d0bc3eb0339a12b0ffde0ad8ed79b8f87ebb38fd26dda40a8`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### P2+P3 收尾：清理、载荷恢复增强、控制器持久化/频道拆分与自检扩展（2027-01-01 13:59，用户确认转台界面正常后）

- **载荷失去支撑后的恢复增强**：新增纯函数 `PayloadRouting.findRecoveryNode(near, isRailNode)`（自身格 → 6 邻格 → 同层半径 2~4 圆环与上下各一层），
  `PayloadModuleEntity.plan()` 改用它：圆盘上的载荷在控制器被拆后会重新落到 4 格外的外圈传送带上，孤立传送带被拆时也能吸附到附近轨道；
  4 格内无轨道节点时仍原地保留，可用载荷拆解器右键拆除回收（用户指出已有该工具）。
- **P2 清理**：`TurntableRouting` 复用 `outerRowOffsets` 重写 `entryRailPositions`/`exitRailPositions`/`legacyBeltsOnControllerLayer`（去掉三处重复外圈计算），
  `turntableYaw` 改用正常 `MultiblockType` 导入；`ModEntities` 类注释更新为载荷模块 + 发射车/转台碰撞实体；
  `ControllerScreen` 的转台侧边信息框按客户端游戏刻缓存（`turntableInfoTick`/`turntableInfoCache`，避免渲染与 JEI 每帧重复扫世界）。
- **P3 拆分**：
  - `blockentity/ControllerPersistence`（127 行）：控制器 `saveAdditional`/`loadAdditional` 的全部 NBT 存取（能量、进度、动画计时、频道/发射条件、
    转台侧别/角度、载荷/火箭槽、待输出/待卸队列、流体罐）迁出，相关字段改包内可见；
  - `world/ControllerChannels`（70 行）：`clamp`、`findOwner`（同类频道占用者）、`findStationReceiver`、`hasStationReceiver` 迁出，
    `ControllerBlockEntity` 保留同名静态委托保持调用方不变；`ControllerBlockEntity` 1372→1244 行。
  - `SelfTest` 扩展到 220 项：新增 `payloadRecovery`（7 项：合法节点、相邻格、下一层、圆盘外圈 4 格、半径 3 对角、超距返回空、无节点返回空）。
- **P3-11 长期缺口按用户意见收敛**：不再要求旧存档批量迁移（模组尚未正式发布）与独立游戏内手册；仅保留 EMI 未实测、只有中/英文、
  生存数值节奏待玩家反馈；gametest 仍未引入（离线 ModDevGradle 未配置 gameTestServer 与结构模板），真实世界连通/旧层提示仍靠实机验证。
- **文档**：`tools/README.md` 补 `ControllerPersistence`/`ControllerChannels`/`findRecoveryNode`；README 载荷恢复说明、确认状态（转台侧边信息框/碰撞板/缩短提示已确认正常）、
  缺口收敛与重构行数更新。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 220/220）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.084s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,087,608 字节，sha256
  `4b92f4b5051f1d2cd175c5e365d463a0ec5796aea4c5a80da1358a43cf53e009`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### P1+P2+P3：客户端输出侧判定修复、Jade 转台信息、恢复阻挡、交互拆分（2027-01-01 14:10）

- **P1-1 客户端转台输出侧误判修复**：`TurntableRouting.pointsIntoDisc(rail, beltFacing, center, railY)` 纯几何判断传送带前方一格是否落在圆盘 7×7 footprint 内，
  `railPointsInto` 改用它（不再依赖只在服务端填充的 `ControllerIndex`）；客户端侧边信息框现在能正确区分「传送带就绪 / 箭头朝内无法出料 / 没有传送带」。
- **P1-2 Jade 转台信息**：`ProjectionJadePlugin.ControllerDataProvider` 为已成型转台写入 `TurntableInput`/`TurntableOutput`/`TurntableOutputStatus`/`TurntableLegacyBelts`，
  `JadeControllerCompat` 显示「输入 → 输出」「输出侧：传送带就绪 / 箭头朝内无法出料 / 没有传送带」与旧层警告。
- **P1-3 恢复搜索阻挡检查**：`PayloadRouting.findRecoveryNode(near, isRail, isBlocked)` 三参重载按 X→Z→Y 路径检查中间格，
  `PayloadModuleEntity` 传入 `isSolidRender` 判定，载荷不会隔墙/穿地板吸附到 4 格外的轨道节点；邻格（含上下）仍直接接受。
- **P1-4 碰撞板破坏场景**：逻辑不变（实体每 tick 校验成型/控制器缺失即自删），待实机拆一次转台确认；本轮未新增自动化。
- **P2 清理**：删除 `ControllerBlockEntity` 的 `clampChannel`/`findChannelOwner`/`findStationReceiver`/`hasStationReceiver` 静态委托，
  调用方（`SetChannelPayload`、`SpaceStationHelper`、`ControllerPersistence`、`SelfTest`、`validate`/`setChannel`）改用 `ControllerChannels`；
  `launchModeKey`/`launchModeFullKey` 迁到 `LaunchRules.modeLabelKey/modeFullKey`，客户端/Jade 同步更新；
  JEI 信息页末尾追加实时配置行 `jei.ad_astra_dyson.info.current_config`（`IntegrationContent.infoComponents` 读取 `Config` 当前值，中英各 407 键）；
  `ControllerScreen` 转台面板的世界状态（输出侧/旧层）改为每 5 游戏刻重扫一次，不再每 tick 扫方块。
- **P3 拆分**：新增 `blockentity/ControllerInteraction`（203 行）：`canLoadIntoRocket`、`onLaunchPadCargoLoaded`、`getPayload/setPayload`、
  `canAcceptPayload`、`acceptPayload`、`onPlayerUseItem` 从 `ControllerBlockEntity` 迁出（后者 1244→1058 行），BE 保留同名方法委托；
  `validate` 改包内可见供交互逻辑调用。
- **自检 220→231 项**：新增 `pointsIntoDisc` 6 项（指向圆盘/背离/侧向指向/平行/错层/过远）、恢复路径阻挡 3 项（墙阻挡/路径畅通/邻格不受阻）、
  `LaunchRules` 模式短名/完整句语言键 2 项。
- **gametest 说明**：离线 ModDevGradle 仍未配置 `gameTestServer` 与结构模板，本轮未引入世界级自动测试；真实世界连通/旧层提示/恢复落点仍靠实机验证。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 231/231）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.305s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,091,369 字节，sha256
  `56e66c16669565e5dcc78e65e9f84026b4bb006d2deb49ac118e416557d3365c`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  转台 Jade 新行与客户端输出侧状态、碰撞板破坏场景待玩家客户端确认。

### EMI 兼容：侧边信息框排除区域与配方查看回退（2027-01-01 14:32，实机反馈）

- 用户反馈：使用 EMI 时发射台侧边信息框被 EMI 物品列表盖住，要求按 JEI 同样的方式修复，并排查其他兼容性问题。
- **EMI 排除区域**：`AdAstraEmiPlugin.register` 新增 `registry.addExclusionArea(ControllerScreen.class, ...)`，把
  `ControllerScreen.infoPanelArea()` 转为 `dev.emi.emi.api.widget.Bounds` 交给 EMI（覆盖发射台、空间站接收模块、磁悬浮转台三个带侧边信息框的界面）；
  EMI 据此把物品/配方面板让开，与 JEI 的 `getGuiExtraAreas` 共用同一块区域计算，改 `GuiLayout.INFO_PANEL_*` 两边一起变。
- **其他兼容性排查与修复**：
  - 进度条点击跳转原来只在 `ModList.isLoaded("jei")` 时调用 JEI；仅装 EMI 时点击无反应。新增 `compat/RecipeViewerCompat`
    （`isAvailable` / `openStructureRecipes` / `openMachineRecipes`，先 JEI 后 EMI）与 `compat/emi/EmiCompat`，
    `AdAstraEmiPlugin.openStructureRecipes/openMachineRecipes` 通过 `EmiApi.displayRecipeCategory` 打开对应分类；
    `ControllerScreen` / `MachineScreen` 改用该兼容层，可选模组类仍只在各自 `isLoaded` 分支内加载。
  - 进度条悬停提示 `gui.ad_astra_dyson.structure_recipes.hint` 由「在 JEI 中查看配方」改为通用「点击进度条查看配方」/「Click the progress bar to view recipes」，
    且 JEI 或 EMI 任一安装即显示提示（原仅在 JEI 安装时显示）。
  - 复核 EMI 配方处理器/拖拽处理器/信息页注册：`MachineFillHandler`、`HatchFillHandler`、`MachineDragDropHandler`、`HatchDragDropHandler`、
    `EmiInfoRecipe`（信息页现含实时配置行）、`ProcessEmiRecipe` 与 `StructureEmiRecipe` 均无类加载或空指针问题；EMI 拖拽/填充按钮仍待实机确认。
- **文档**：README JEI/EMI 集成段落补充双向排除区域、进度条跳转回退与通用提示；已知缺口更新 EMI 状态；`tools/README.md` 补充 EMI 排除区域与 `RecipeViewerCompat`。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 231/231）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.126s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,094,661 字节，sha256
  `ed15dda5b73d454a358deafe45d53f555d0e9b833739cc3cd0ccaa99c8a77ef4`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。
  EMI 让位效果、仅 EMI 时的进度条跳转与拖拽/填充待玩家客户端确认。

### P1+P2+P3 收尾：绕行恢复、面板即时刷新、EMI/控制器类拆分（2027-01-01 14:59，用户确认 P1 全部项后）

- **P1-3 恢复搜索支持 L 形绕行**：`PayloadRouting.pathClear` 依次尝试 X→Z→Y 与 Z→X→Y 两条直角路径，
  一面墙挡住直线但可绕行的圆环候选现在会被接受；自检新增「recovery allows L-shaped detour」。
- **P1-4 转台面板即时刷新**：新增 `PayloadRouting.routeEpoch()`（`invalidateRoutes` 递增的拓扑纪元），
  `ControllerScreen` 的转台世界状态除每 5 tick 外，在纪元变化（传送带/控制器放置、拆除、邻居变化都会调用 `invalidateRoutes`）时立即重扫；
  自检新增「route epoch advances」。
- **P2-5 拆分 `AdAstraEmiPlugin`**（565→216 行）：配方页拆到 `compat/emi/EmiCategories`（`ProcessEmiRecipe`、`StructureEmiRecipe`，158 行），
  拖拽/填充处理器与辅助方法拆到 `compat/emi/EmiHandlers`（`MachineDragDropHandler`、`HatchDragDropHandler`、`MachineFillHandler`、`HatchFillHandler`，240 行）；
  插件入口保留分类注册、`EmiApi` 跳转与 `EmiInfoRecipe` 注册，清理 30 个未用导入。
- **P2-6 拆分 `ControllerStructure`**（195 行）：`turntableCells`、`updateIndex`、`removeIndex`、`updateChunkForce`、`validate`、`notifyNearbyChannel`
  从 `ControllerBlockEntity`（1058→909 行）迁出；相关字段改包内可见，BE 保留同名包内方法委托；清理 8 个未用导入。
- **P2-7 拆分 `ControllerTooltips`**（105 行）：`renderBarTooltips`（能量条、进度条/倒计时/燃料条、燃料塔罐、状态行完整文本、未成型原因）从
  `ControllerScreen`（544→473 行）迁出。
- **P2-8/9 清理**：`ControllerPersistence` 改用正常 import 的 `ControllerChannels.clamp`；`ControllerScreen`/`AdAstraEmiPlugin` 清理未用导入；
  README/tools/README 更新拆分记录、恢复绕行与拓扑纪元说明。
- **P3-10 gametest 说明**：离线 ModDevGradle 仍未配置 `gameTestServer` 与结构模板，本轮未引入世界级自动测试；
  已把 `ControllerStructure` 抽离并新增纯逻辑自检（现 233 项通过），真实世界连通/旧层提示/恢复落点仍靠实机验证。
- **P3-11 长期项**：EMI 拖拽/填充按钮实测、仅中/英文、完整生存数值节奏待玩家反馈（旧存档迁移与独立手册不再列为缺口）。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 233/233）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.118s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,100,673 字节，sha256
  `be2e0cffb3eba6c5f83d8cd391935d3d105d90bb21d88c339db789f04f9bae1a`；`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### P2：恢复 BFS 绕行、按维度纪元、控制器/界面进一步拆分（2027-01-01 15:30，用户确认 P1 与 EMI 拖拽填充正常后）

- **P2-8 恢复搜索改为小范围 BFS**：`PayloadRecovery.pathClear` 在两端点包围盒各外扩 1 格内做 6 向 BFS（不穿方块），
  支持 L 形与多步绕行；整面墙（含上下各 1 格）仍拒绝。自检相应更新为「整面墙拒绝 / 单格与两格墙绕行 / L 形绕行 / 超距返回空」。
- **P2-6 拆分 `PayloadRecovery`**（111 行）：`findRecoveryNode`（两个重载）与 `pathClear` 从 `PayloadRouting`（537→452 行）迁出，
  `PayloadModuleEntity`/`SelfTest` 改引用新类。
- **P2-9 路由纪元按维度**：`PayloadRouting` 增加 `invalidateRoutes(Level)` 与 `routeEpoch(Level)`（全局纪元 + 每维度纪元），
  `findRoute` 用维度纪元校验缓存；传送带/控制器/接口仓/结构校验/转台控制调用改为传 `level`，卸载维度时清理该维度纪元；
  无参 `invalidateRoutes()`/`routeEpoch()` 保留（测试/无上下文调用）。`ControllerScreen` 用 `routeEpoch(level)` 触发转台面板即时刷新。
- **P2-5 拆分 `ControllerTanks`（107 行）与 `ControllerTurntableControl`（80 行）**：能量/流体罐创建、接收模块燃料剩余空间与入队方法、
  转台输入/输出侧切换与旋转耗能从 `ControllerBlockEntity`（909→805 行）迁出，BE 保留同名公开方法委托。
- **P2-7 拆分 `ControllerPanelRenderer`**（197 行）：`renderBg`（能量条、进度/燃料条、燃料塔三罐）与 `renderLabels`（各 kind 文字标签）
  从 `ControllerScreen`（473→332 行）迁出，使用 `Context` 记录传递屏幕参数；`ControllerScreen` 只保留控件、侧边信息框、提示与输入。
- **P2-10 信息框换行缓存**：`ControllerInfoPanel` 增加单条换行缓存（相同行列表复用 `font.split` 结果），JEI/EMI 每帧多次询问区域时不再重复换行；
  清理各拆分类的未用导入。
- **P3-10 gametest 说明**：离线 ModDevGradle 仍未配置 `gameTestServer` 与结构模板，本轮未引入世界级自动测试；
  纯逻辑自检 233→236 项。长期项仅剩只有中/英文、完整生存数值节奏待玩家反馈（EMI 拖拽/填充已确认正常）。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 236/236）；带 4 前置的 `./gradlew runServer --offline` 冒烟
  `Done (2.063s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,109,499 字节，sha256
  `c1bc280a46837779345b245815c2b4b7fc60d44305b8267df0429c83d9cc1185`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### 世界级 GameTests、过时文档修正与 P2 收尾（2027-01-01 16:22）

- **世界级自动测试（GameTests）**：`build.gradle` 新增 `gameTestServer` 运行配置（`run/gametest` 目录，`./gradlew runGameTestServer --offline`），
  新增 `src/main/java/com/adastra/dyson/gametest/DysonGameTests.java` 与最小平台模板 `data/ad_astra_dyson/structure/gametest_platform.nbt`（11×6×11 石台），
  4 项真实服务端测试全部通过（`All 4 required tests passed :)`）：
  - `turntableFormsWithCollisionAndAlignedHeight`：按蓝图生成 7×7×1 转台 → 成型、圆盘/传送带节点表面高度完全一致、
    碰撞板恰好 1 个、输出侧朝内传送带状态为 1、`getUpdateTag` 携带 `Formed`/`TurntableInput`；
  - `payloadRidesFromInputBeltToOutputBelt`：载荷从东侧输入带驶上圆盘、停留转向后从正面输出带离开（`currentNode` 到达输出带）；
  - `legacyLayerBeltIsDetectedButDoesNotFeed`：旧摆放（底座层）传送带被 `legacyBeltsOnControllerLayer` 检出、不算进料轨、
    `turntableAtDifferentY` 能定位到上方转台；
  - `brokenTurntableReseatsPayloadAndRemovesCollision`：拆掉控制器后圆盘上载荷自动落座到 4 格外传送带、碰撞板在宽限期后移除。
  运行前需把 4 个前置放入 `run/gametest/mods` 并放 `eula.txt`；模板放在 `data/ad_astra_dyson/structure/`，测试用模板相对坐标（结构底层相对 y=1，底座在 y=2、轨道层 y=3）。
- **过时文档修正**：README 把 EMI 排除区域/进度条跳转/配方信息页/拖拽填充/填充按钮标为已实机确认正常；长期缺口收敛为「只有中/英文、完整生存数值节奏待反馈」；
  载荷悬停不再提出自动掉落等改进（保持可用载荷拆解器回收的现状）；构建章节加入 `runGameTestServer` 命令；已知缺口改为「纯逻辑自检 236 项 + 世界级 GameTests 4 项」并列出未覆盖项（客户端渲染/界面、能量网络、JEI/EMI 页面）。
- **P2 收尾**：
  - 拆 `blockentity/ControllerInventory`（58 行：载荷/火箭单槽 `ItemStackHandler`）与 `entity/PayloadInteractions`（81 行：拆解/装车右键交互），
    `ControllerBlockEntity` 805→777 行、`PayloadModuleEntity` 448→394 行；
  - `ControllerBlock.neighborChanged` 请求下一 tick 立即校验（`requestValidation()`，周期校验保留 20 tick 兜底远处结构改动）；
  - `ControllerInfoContent` 接管转台侧边信息框的世界状态缓存与组装（`ControllerScreen` 332→308 行），`ControllerScreen` 不再保留 kind 特判分支；
  - `ControllerTurntableControl` 缩进整理、`TurntableRouting.sideRailPos` 复用 `sideRailOffset` 并补注释、清理未用导入。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 236/236）；`./gradlew runGameTestServer --offline` 4/4 通过；
  带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.144s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar`
  1,117,805 字节，sha256 `0e25ad97752d736b56c587f9cbc8ab77ecb1c03951dfcccc152c90857393ec6c`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### GameTests 扩展到 9 项与前置检查（2027-01-01 16:45）

- **P1-1 GameTests 扩展**：新增 15×11×15 平台模板 `data/ad_astra_dyson/structure/gametest_large.nbt`，`DysonGameTests` 由 4 项扩到 9 项（全部通过）：
  - `launchPadLoadsRocketAndFuel`：发射台按蓝图成型；能量 50,000 FE、燃料罐 8,000 mB 后装入运载火箭与框架模块，推进剂补满 4000 mB、剩余 4000 mB 进入货运燃料罐、罐清空；无空间站接收模块时 `C_MAX_PROGRESS == 1` 不开始倒计时；
  - `stationReceiverUnloadsCargoAndReportsBackpressure`：空间站接收模块成型；入队 4000 mB 燃料与 2 个框架，80 tick 后首个模块进入载荷槽、第二个留在队列，燃料卸入燃料罐并推入正面底部右流体输出仓（合计 4000 mB），满罐加排队时 `fuelSpace() == 0`；
  - `channelAutoAssignAndRebuild`：两个接收模块自动取得互不相同的空闲频道（同批其他测试的接收模块也计入占用），拆掉一个重建后重新取得当前最低空闲频道；
  - `controllerNbtRoundTrip`：`saveWithId` → `BlockEntity.loadStatic` 往返保持成型状态、转台输入侧、内部 FE 与载荷槽（期间发现并规避了 `BlockEntity.loadStatic` 需要 `id`、`Config.get()` 装箱整数不能用 `==`、容器数据需经 `PackedData.view` 读取等测试细节）；
  - `payloadInteractionsDismantleAndLoadRocket`：用 `makeMockPlayer` 右键拆解框架返还 32 特殊钢框架 + 6 凛冰固化能量管道；手持运载火箭装入 1 个框架后第二枚框架被拒绝并留在传送带上。
- **P1-2 GameTest 前置自动检查**：`build.gradle` 新增 `checkGameTestPrerequisites` 任务并让 `runGameTestServer` 依赖它，
  检查 `run/gametest/mods` 是否含 `adastra-`/`resourcefullib-`/`resourcefulconfig-`/`common-storage-lib-neoforge-` 四个前置及 `run/gametest/eula.txt`，缺失时给出明确报错。
- **文档**：README 构建章节与自动化测试段更新为 9 项 GameTests 并逐项列出；长期缺口注明「其他语言欢迎玩家通过 issue 提交翻译/本地化建议」；
  历史文档与 P2 按用户意见不做改动。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 236/236）；`./gradlew runGameTestServer --offline` 9/9 通过；
  `./gradlew checkGameTestPrerequisites --offline` 通过；带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.091s)!`、0 ERROR；
  新产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 1,124,310 字节，sha256
  `3bb035e94123db45ef90aca36cd9963a884f3bab6fad5da2452b5173d10f3861`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### 测试覆盖继续扩展：GameTests 9→21 项（2027-01-01 16:58）

- **新增 12 项世界级 GameTests**（`DysonGameTests`，全部通过）：
  - 8 个其它多方块结构按蓝图生成并成型：框架组装机、太阳帆组装机、燃料合成塔、高级工程师装配台、拆解机、激光接收器、高级激光接收器、发射矩阵；
  - `fuelTowerRunsInOverworld`：主世界燃料合成塔填入 1000 mB 液氢 + 1000 mB 液氧 + 戴斯粉 + 100,000 FE 后进度正常推进；
  - `launchMatrixRefusesInOverworld`：发射矩阵在主世界拒绝接受载荷；
  - `payloadRidesAcrossMultipleBelts`：载荷连续经过 3 段传送带到达末端（BFS/nextBeltStep）；
  - `energyPipeTransmitsBetweenHatches`：能量输出仓 → 红石能量管道 → 能量输入仓实际传输能量（源减少、汇增加）。
- **太阳空间站维度限制**：GameTestServer 只加载原版三个维度（overworld/nether/end），`server.getLevel(SolarStation.DIMENSION)` 为 null，
  因此燃料塔「温度过高」停机、发射矩阵在空间站部署、跨维度发射台→接收模块货运发射这 3 项无法在 GameTest 中运行；
  已改为把 `SolarStation.isSolarStation(ResourceKey<Level>)` 抽成纯维度键判断并在 `SelfTest` 覆盖（237 项），其余太阳空间站维度链路仍靠实机验证，并在 README 如实说明。
- **文档**：README 自动化测试段更新为「237 项纯逻辑自检 + 21 项世界级 GameTests」并逐项列出，注明太阳空间站维度限制；`tools/README.md` 同步。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 237/237）；`./gradlew runGameTestServer --offline` 21/21 通过；
  带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.051s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0-m1.jar`
  1,126,953 字节，sha256 `8c29b410699e69956ff5288f36607a4b13e19e5a1ec315d46d531f58aa68d590`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### 发布准备：MIT 协议、0.21.0beta 版本与项目更名（2027-01-01 17:19）

- **项目名称**：英文 `Ad Astra: Dyson`，中文 `Ad Astra：戴森`；`mods.toml` 的 `displayName` 写为 `Ad Astra: Dyson`，`description` 中英双语，`gradle.properties` 的 `mod_name`/`mod_description` 同步；模组 ID 保持 `ad_astra_dyson` 不变。
- **协议**：新增根目录 `LICENSE`（MIT License，Copyright (c) 2027 sdfalt），`mods.toml` 的 `license` 改为 `MIT`，`build.gradle` 的 `processResources` 把 `LICENSE` 打进 jar 的 `META-INF/LICENSE`。
- **版本与作者**：`gradle.properties` 的 `mod_version` 与 `mods.toml` 的 `version` 改为 `0.21.0beta`，`authors`/`mod_authors` 改为 `sdfalt`；产物改名为 `dist/ad_astra_dyson-0.21.0beta.jar`，清理旧的 `m0`/`m1` 产物与测试服旧 jar。
- **元数据**：`mods.toml` 新增可选联动依赖声明：`jade [15.0.0,)`、`jei [19.0.0,)`、`emi [1.0.0,)`（`type = "optional"`、`side = "CLIENT"`），未安装不影响加载。
- **README**：标题改为 `Ad Astra: Dyson v0.21.0beta（Ad Astra：戴森）`，补充作者/协议/版本与测试概况，产物路径更新为 `dist/ad_astra_dyson-0.21.0beta.jar`。
- **验证**：`./gradlew build --offline` 通过（`selfTest` 237/237）；`./gradlew runGameTestServer --offline` 21/21 通过；
  带 4 前置的 `./gradlew runServer --offline` 冒烟 `Done (2.351s)!`、0 ERROR；新产物 `dist/ad_astra_dyson-0.21.0beta.jar`
  1,128,000 字节，sha256 `175a4fe648cb571a8b16253226bd8c2d5314ef58f95c6b0b4a1ed3c0a82953b2`，`.sha256` 与测试服 `mods/` 已同步，README 规模行已刷新。

### 中文名调整：Ad Astra：戴森（2027-01-01 17:27）

- 按用户意见，中文名不再使用「阿斯特拉」，统一保留 `Ad Astra`：项目名英文 `Ad Astra: Dyson`、中文 `Ad Astra：戴森`；
  `mods.toml` 的 `displayName` 改为 `Ad Astra: Dyson`，`description` 中文行、`gradle.properties` 的 `mod_description`、README 标题同步；
  进度树根节点标题改为 `Ad Astra: Dyson`（en_us）/ `Ad Astra：戴森`（zh_cn）。
- 重新构建产物：`dist/ad_astra_dyson-0.21.0beta.jar` 1,127,978 字节，sha256
  `da97946ca0d1f6b1f5087a654317afec8801d8bafc90eb41ab697cbf5a4756af`，`.sha256` 与测试服 `mods/` 已同步；`selfTest` 237/237，README 规模行已刷新。

### 项目名补充「球」：Ad Astra: Dyson Sphere / Ad Astra：戴森球（2027-01-01 17:29）

- 按用户意见，中文名在「戴森」后补「球」，英文同步为 `Dyson Sphere`：项目名英文 `Ad Astra: Dyson Sphere`、中文 `Ad Astra：戴森球`；
  `mods.toml` 的 `displayName`、`description` 中英行、`gradle.properties` 的 `mod_name`/`mod_description`、README 标题、
  进度树根节点标题（en_us `Ad Astra: Dyson Sphere` / zh_cn `Ad Astra：戴森球`）同步；模组 ID 保持 `ad_astra_dyson` 不变。
- 重新构建产物：`dist/ad_astra_dyson-0.21.0beta.jar` 1,127,993 字节，sha256
  `825106cd627decc35ec1a1d953bd62da71db5d263be573d3e8210d4bb01918b1`，`.sha256` 与测试服 `mods/` 已同步；`selfTest` 237/237，README 规模行已刷新。
