# tools/ — 资源生成器与辅助脚本

`src/main/resources` 下的大部分 JSON / 贴图由这里的 Python 脚本生成，其余为手工维护。修改资源前先确认
**要改的文件归哪个脚本管**，避免被下一次重新生成覆盖；反过来，改生成器后也要记得重跑它并检查 `git diff`。

## 重要警告

- `generate_data.py` 是 **M0 阶段的整体重建脚本**：它会删除并重建整个 `assets/ad_astra_dyson/` 与 `data/`
  目录，并把 `registry/ModRegistry.java` 覆写成 M0 骨架。M1–P4 之后新增的进度、语言键、模型、贴图、配方都会被清掉。
  脚本现在默认拒绝运行（检测到 `assets/` 或 `data/` 已存在时报错退出），只有显式加 `--force` 才会执行。
  **不要对当前仓库运行它**；确需从零重建时，`--force` 之后还要重跑 `gen_m1.py` 等脚本并恢复手工改动。
- 其余生成器只写自己负责的文件（见下表），但都会**覆盖同名文件**；运行前确保工作区干净（`git status`），
  运行后用 `git diff` 检查改动范围。
- 所有脚本使用系统 `python`（Python 3.10+）。`generate_data.py` / `draw_textures.py` 依赖 Pillow（`PIL`），
  其余脚本为纯标准库实现。

## 脚本一览

| 脚本 | 生成 / 更新 | 覆盖范围与注意 |
|---|---|---|
| `generate_data.py` | M0 的 `registry/ModRegistry.java` 骨架、方块/物品模型与方块状态、掉落表、配方、标签、占位贴图、`docs/M0_REPORT.md` | **会清空 assets/ 与 data/**；默认拒绝运行，需 `--force`（见上） |
| `draw_textures.py` | 16×16 方块/物品占位贴图（`astra_style.py` 提供配色） | 被 `generate_data.py` 调用，也可单独 `draw_all()`；纯手工精修的贴图会被覆盖 |
| `astra_style.py` | 共享像素画风格库（配色、面板、描边） | 库文件，不单独运行 |
| `pipe_models.py` | 能量管道的方块模型与方块状态（倒角管体、端口状态） | 被 `generate_data.py` 调用；改管道外观改这里 |
| `gen_m1.py` | M1 资源：M1 贴图/方块状态/模型、语言（合并更新）、配方、掉落表、标签、矿物世界生成、旧空间站维度 | 只替换同名文件；`update_lang()` 以 **合并** 方式写入 `lang/*.json`（保留手工新增键，但会覆盖同名的 ZH/EN 字典键） |
| `gen_conveyor.py` | 重载传送带模型/贴图、转台圆盘贴图 `turntable_disc.png`，并向语言文件合并传送带/转台文案 | 只动传送带、圆盘贴图与 lang；`ZH_UPDATES`/`EN_UPDATES` 被 `gen_m1.update_lang()` 引用；其中的结构/端口 JEI 信息模板已与当前语言文件同步，改语言文案时记得两边一起改 |
| `gen_gui.py` | 12 张 256×256 GUI 面板贴图（`textures/gui/*.png`）与 `docs/M1_gui_preview.png` | 只画背景框/槽位/能量条/进度条；频道输入框、发射条件按钮、发射台/接收模块旁的侧边信息框（`ControllerInfoPanel`）以及文字读数均由代码直接绘制，不需要改贴图；脚本头部的注释列出了这些代码绘制控件的坐标，改位置时需与 `GuiLayout.java` 同步；槽位/进度条等固定框坐标仍需与 `GuiLayout.java` 同步 |
| `gen_dyson_sky.py` | 4 张戴森环天空贴图（`textures/environment/dyson_frame|sail|ring|station_ring.png`） | 纯 Python PNG 写入，无依赖 |
| `gen_launch_vehicle.py` | `client/LaunchVehicleModel.java`、`textures/entity/rocket/launch_vehicle.png`、预览图 | **会重写 Java 源码**；改火箭模型几何/贴图改这里后重跑并编译 |
| `report_stats.py` | 统计 Java/JSON/PNG/语言键数量并维护 README 的规模行 | `--update` 刷新、`--check` 校验（README 过期返回 1）；见下 |

## 手工维护的资源（不要被脚本覆盖）

- `data/ad_astra_dyson/advancement/main/*.json` — 8 个进度节点（P3 新增，无生成器）。
- `assets/ad_astra_dyson/lang/*.json` 中手工追加的键：`gui.ad_astra_dyson.reason.*`、`advancement.ad_astra_dyson.*`、
  `jade.ad_astra_dyson.*` 等。`gen_m1.py` / `gen_conveyor.py` 的语言写入是合并式的，会保留这些键。
- `data/ad_astra_dyson/planets/`、`dimension/`、`dimension_type/` 中太阳空间站相关 JSON（M1 之后按设计改过，与
  `gen_m1.py` 里的旧 `space_station` 维度不同）。
- 配方中新增的控制器/材料配方（P0 之后陆续补充）、`data/ad_astra_dyson/recipe/controllers/` 等子目录。
- Java 源码（除 `LaunchVehicleModel.java` 与 `ModRegistry.java` 的 M0 骨架外）全部手工维护；近期新增的关键手写类：
  `util/LaunchRules`（发射条件纯逻辑）、`util/ChannelRules`（频道空闲查找与成型/冲突时的自动分配 `assignOnFormation`）、
  `util/ReceiverFuelRules`（接收模块燃料罐剩余空间、卸货量、单次可送达量的纯逻辑）、
  `entity/RocketCollisionEntity` + `client/RocketCollisionRenderer`（发射台停放火箭的碰撞实体与空渲染器，需在 `ModEntities`/`ClientRenderers` 注册）、
  `entity/TurntableCollisionEntity` + `client/TurntableCollisionRenderer`（转台 7×7×0.25 圆盘碰撞板与空渲染器，同样注册在 `ModEntities`/`ClientRenderers`，
  由 `TurntableLogic` 每 5 tick 维护，实体名语言键 `entity.ad_astra_dyson.turntable_collision`）、
  `world/TurntableRouting`（转台几何/连通/旧层检测，从 `PayloadRouting` 拆出）、`world/ControllerChannels`（频道限幅/占用者/接收模块查找，
  从 `ControllerBlockEntity` 拆出）、`blockentity/ControllerPersistence`（控制器 NBT 存取，从 `ControllerBlockEntity` 拆出）、
  `blockentity/ControllerInteraction`（载荷装货/接受/部署与右键交互，从 `ControllerBlockEntity` 拆出）、
  `blockentity/ControllerStructure`（结构校验、转台占位/接口仓/接收模块/发射台索引与强加载管理，从 `ControllerBlockEntity` 拆出）、
  `blockentity/ControllerTanks`（能量/流体罐创建与接收模块燃料队列，从 `ControllerBlockEntity` 拆出）、
  `blockentity/ControllerInventory`（载荷/火箭单槽 `ItemStackHandler`，从 `ControllerBlockEntity` 拆出）、
  `blockentity/ControllerTurntableControl`（转台输入/输出侧与旋转耗能，从 `ControllerBlockEntity` 拆出）、
  `client/ControllerTooltips`（控制器界面悬停提示，从 `ControllerScreen` 拆出）、
  `client/ControllerPanelRenderer`（控制器背景条/文字标签按 kind 渲染，从 `ControllerScreen` 拆出）、
  `compat/emi/EmiCategories` + `compat/emi/EmiHandlers`（EMI 配方页与拖拽/填充处理器，从 `AdAstraEmiPlugin` 拆出）、
  `entity/PayloadHints`（载荷卡住原因提示）、`entity/PayloadInteractions`（拆解/装车右键交互，从 `PayloadModuleEntity` 拆出）、
  `gametest/DysonGameTests` + `data/ad_astra_dyson/structure/gametest_platform.nbt` / `gametest_large.nbt`（21 项世界级 GameTests：
  转台成型/高度/碰撞板/载荷过盘/旧层检测/恢复、发射台装车与燃料分配、接收模块卸货与回压、频道自动分配与重建、控制器 NBT 往返、载荷拆解与火箭装货、
  8 个其它多方块结构按蓝图成型、燃料塔主世界运行、发射矩阵主世界拒绝、3 段传送带路由、能量管道传输；太阳空间站维度相关链路因 GameTestServer 只加载原版三维度而未自动测；
  模板 11×6×11 与 15×11×15，`./gradlew runGameTestServer --offline` 运行，`checkGameTestPrerequisites` 任务会先检查 `run/gametest/mods` 的 4 个前置与 `eula.txt`）、
  `world/PayloadRecovery.findRecoveryNode`（载荷失去轨道节点后的恢复搜索，从 `PayloadRouting` 拆出，纯 `Predicate<BlockPos>` 形式可自检，
  三参重载带路径阻挡检查：两端点包围盒外扩 1 格内做小范围 BFS，支持 L 形与多步绕行）、
  `PayloadRouting.routeEpoch()` / `routeEpoch(Level)`（全局与按维度拓扑纪元，转台侧边信息框据此在传送带/控制器变化时立即刷新）、
  `util/LaunchRules.modeLabelKey/modeFullKey`（发射条件模式语言键）、
  `TurntableRouting.pointsIntoDisc`（客户端/服务端通用的传送带是否指向圆盘纯几何判定，不依赖服务端索引）、
  `client/ControllerInfoPanel`（控制器界面旁的信息框，宽 128 px、内边距/行高/换行宽度与摆放位置 `infoPanelX/Y` 定义在 `GuiLayout.INFO_PANEL_*`，
  窗口过窄时先放右侧、再放左侧、最后夹回屏幕内）、`client/ControllerInfoContent`（侧边信息框文字、载荷槽 tooltip、状态行完整提示）、
  `blockentity/ControllerGuiData`（控制器 `containerData()` 与按 kind 的 aux 数值）、
  `compat/jei/JeiCategories` + `compat/jei/JeiTransferHandlers`（JEI 配方分类与 + 按钮传输处理器，从 `AdAstraJeiPlugin` 拆出）。
- **转台几何常量（改高度/碰撞时必须一起改）**：`world/TurntableRouting`（P3 从 `PayloadRouting` 拆出）集中定义
  `TURNTABLE_RAIL_OFFSET = 1`（7×7×1 底座与控制器放在传送带下一格，圆盘/轨道层 = 控制器 Y+1，`turntableRailY(turntable)`）、
  `DISC_OFFSET_Y = 1.0`、`DISC_THICKNESS = 0.25`（圆盘底面贴在底座顶面、顶面 = `1.0 + 0.25 = 1.25` = 轨道层带面 `1 + RAIL_TOP`，
  `turntableSurfaceOffset()` = `TURNTABLE_RAIL_OFFSET + PayloadRouting.RAIL_TOP`），以及 `OUTER_ROW_DISTANCE = 4`、`RIM_DISTANCE = 3`；
  `ControllerRenderer.DISC_Y` 直接取 `DISC_OFFSET_Y`；`TurntableCollisionEntity` 使用 `HALF = 3.5` 与同一厚度；
  `ControllerBlockEntity.turntableCells()` 的 7×7 占位索引与 `TurntableRouting` 的 `sideRailPos/entrySide/rimSide/railPointsInto/
  turntableBeside(Any)/outputSideStatus/turntableAhead/turntableYaw`、`PayloadRouting` 的 `nextBeltStep/neighbours` 全部按 `turntableRailY` 计算。
  旧摆放（底座与传送带同层）由 `TurntableRouting.legacyBeltsOnControllerLayer` 检测，并在转台侧边信息框显示红色警告；
  转台节点仍是控制器方块本身（底座层），`PayloadRouting.nodeSurface` 映射到圆盘表面（轨道层 `+ RAIL_TOP`）。
  纯几何函数（无世界依赖，`SelfTest` 覆盖）：`sideDirection(facing, side)`、`sideRailOffset`、`outerRowOffsets`、`entrySideFor`、`rimSideFor`、
  `outputSideStatusFor`、`pointsIntoDisc`、`turntableSurfaceOffset`；改判定规则时同步更新自检。
  Jade 转台信息（`ProjectionJadePlugin.ControllerDataProvider` → `JadeControllerCompat`）：服务端写入 `TurntableInput`/`TurntableOutput`/
  `TurntableOutputStatus`/`TurntableLegacyBelts`，客户端显示输入→输出、输出侧状态与旧层警告。
  JEI 信息页末尾的实时配置行由 `IntegrationContent.infoComponents` 追加 `jei.ad_astra_dyson.info.current_config`（读取 `Config` 当前值）。
- **控制器侧边信息框**：`ControllerScreen.infoPanelArea()` 现在对发射台、空间站接收模块**和磁悬浮转台**都返回区域（转台行由
  `ControllerInfoContent.turntableInfoLines` 生成：输入/输出侧、输出侧传送带状态、旧层警告、转向耗能与能量是否足够），
  JEI 排除区域因此对转台界面同样生效。
- **JEI 排除区域**：`AdAstraJeiPlugin.registerGuiHandlers` 为 `ControllerScreen` 注册 `IGuiContainerHandler#getGuiExtraAreas`，
  返回 `ControllerScreen.infoPanelArea()`（屏幕坐标 `Rect2i`，按侧边信息框换行后的高度计算），JEI 据此把物品列表让开；
  修改侧边信息框宽度/位置只需改 `GuiLayout.INFO_PANEL_*`，JEI 会跟着变。
- **EMI 排除区域与配方查看兼容**：`AdAstraEmiPlugin.register` 用 `EmiRegistry#addExclusionArea(ControllerScreen.class, ...)` 把同一块
  `infoPanelArea()` 以 `dev.emi.emi.api.widget.Bounds` 报给 EMI；`compat/RecipeViewerCompat` 统一 `isAvailable()` /
  `openStructureRecipes(type)` / `openMachineRecipes(kind)`（先 JEI 后 EMI，EMI 侧由 `compat/emi/EmiCompat` 调用
  `AdAstraEmiPlugin.openStructureRecipes/openMachineRecipes` → `EmiApi.displayRecipeCategory`）；每个可选模组的类只在
  `ModList.isLoaded(...)` 分支里被加载，未安装时不链接。进度条提示文案 `gui.ad_astra_dyson.structure_recipes.hint` 已改为通用表述。
- **控制器容器数据索引**：`GuiLayout.C_DATA_COUNT = 22`，在 `C_CHANNEL=17`、`C_LAUNCH_MODE=18` 之后新增
  `C_ANIM_TICKS=19`（发射台 `liftTicks` / 接收模块 `arrivalTicks`）、`C_INBOUND_CARGO=20`（待卸载荷数）、
  `C_INBOUND_FUEL=21`（待卸燃料 mB）；`ControllerGuiData` 与 `ControllerScreen` 必须同步。
- **Jade 服务端数据键**（`ProjectionJadePlugin.ControllerDataProvider` → `JadeControllerCompat`）：
  `Formed`、`Reason`、`Energy`/`MaxEnergy`、`Channel`、`LaunchMode`、`Propellant`/`PropellantCap`、
  `CargoFuel`/`CargoFuelCap`、`Fuel`/`FuelCap`、`InboundCargo`、`InboundFuel`、`TooHot`（燃料塔在太阳空间站）。
- 配置项 `rocketCargoFuelCapacity`、`stationFuelCapacity` 定义在 `Config.java`，JEI 文案中的容量数字写的是默认值（并注明配置项名），改默认值时要同步语言文件；
  其中 `stationFuelCapacity` 由 `ControllerBlockEntity.serverTick` 每 tick 对比并 `setCapacity`，改配置后已建好的接收模块下一 tick 生效（`rocketCargoFuelCapacity` 在装油/判定时实时读取）。

## 统计脚本

```bash
python tools/report_stats.py            # 打印统计块
python tools/report_stats.py --update   # 刷新 README.md 中 STATS 标记之间的规模行
python tools/report_stats.py --check    # 校验 README.md 是否与磁盘一致（过期返回 1）
```

统计口径：`src/main/java` 的 `.java` 文件数与行数；`src/main/resources` 下全部 `.json`（按所在目录归类）；
`src/main/resources` 下全部 `.png`（`textures/gui` 单独计数）；`lang/zh_cn.json` 与 `lang/en_us.json` 的键数。
