# M1 报告 — v0.21 全量实现（Java 逻辑 + 数据）

M1 在 M0 数据骨架上补齐了 v0.21 设计总表里的全部 Java 逻辑，并用 `tools/gen_m1.py`
重生成/新增了对应资源。本机离线完整构建通过，并已在真实 NeoForge 1.21.1 服务端完成
加载冒烟测试（零报错、零告警）。

## 规模

> 注：下表为 M1 完成时（v0.21.0-m1 初版）的快照，保留作历史记录。之后 P0–P4 的修改与当前规模见
> [README.md](../README.md)（规模行由 `tools/report_stats.py` 生成）与 [CHANGELOG.md](CHANGELOG.md)。

| 项目 | 数量 |
|---|---:|
| Java 源文件 / 行数 | 72 / 8731 |
| 方块注册 | 57 |
| 物品注册（28 独立物品 + 7 桶 + 57 方块物品） | 92 |
| 创造模式条目（标签页显示） | 92 |
| 资源 JSON（含模型/配方/掉落表/方块状态/语言） | 577 |
| 配方 JSON | 82 |
| 掉落表 | 57 |
| 模型 JSON | 352 |
| 贴图 PNG（128 张 16×16 + 11 张 GUI + 1 张 112×112 圆盘） | 140 |

配方类型分布：`minecraft:crafting_shaped` 53、`ad_astra_dyson:crushing` 10（自定义）、
`minecraft:smelting` 9、`minecraft:blasting` 7、`minecraft:crafting_shapeless` 2、
`ad_astra_dyson:shapeless_remainder` 1（自定义）。

## 已实现的游戏逻辑

- **材料链**：本模组自有银/锡/铂矿及深板岩变种，银/锡/铂锭与各类粉末、末影粉/末影锭、
  特种钢粉/特种钢锭/特种钢块/特种钢框架等，矿脉用 `neoforge:biome_modifier` 注入主世界；
  钢/戴斯材料链由前置 Ad Astra 提供（第九轮起不再注册重复物品），本模组配方通过 `c:` 标签引用。
- **粉碎锤**：`ad_astra_dyson:crushing` 自定义配方（`CustomRecipe`），使用扣 1 耐久。
  10 条粉碎配方（金/银/锡/铂/钢/戴斯/煤/木炭/钻石/黑曜石）。
- **单方块机器**（`MachineBlockEntity`，均有 FE 与物品/流体能力）：
  - 框架切割机：特种钢块 → 9 特种钢框架（40t / 20FE）。
  - 熔岩炉：红石块→熔融红石 900mB、末影珍珠→谐振末影 250mB、凛冰粉→凛冰溶液 500mB、
    凛冰→极寒之凛冰 1000mB（各 80–100t / 20FE）。
  - 流体转置机：空桶灌装 7 种流体桶；空红石管道 + 200mB 熔融红石 → 红石能量管道；
    空凛冰管道 + 500mB 凛冰溶液/极寒之凛冰 → 凛冰固化能量管道。
  - 电解机：水 1000mB 或冰 → 液氢 1000mB + 液氧 1000mB（100t / 40FE）。
- **7 种自定义流体**：熔融红石、谐振末影珍珠熔液、凛冰溶液、极寒之凛冰、液氢、液氧、
  高级火箭燃料。均有 `FluidType`、源/流动流体、`LiquidBlock`、桶物品与客户端贴图。
- **能量管道链**：红石（1024 FE/t）、谐振（16384 FE/t）、凛冰固化（无上限）三档；
  满管为 `EnergyConduitBlock`，每 tick 由 `EnergyNetwork` 从相邻可抽取储能直连抽取并
  推入相邻可接收储能，吞吐取网络管道最小值，无输出不抽取。
- **21 个部件 + 9 个独立控制器 + 7 种接口仓**：
  - 多方块验证器 `MultiblockValidator` 按“控制器在底面中心前侧”的约定扫描 W×D×H 盒子，
    壳层/内部允许方块、必需仓种类与部件数量均可配置；每 20 tick 复检。
  - 接口仓 `HatchBlockEntity`：27 格物品、200000 FE、16000 mB 储罐，按种类只暴露对应能力。
    第 7 种接口仓「轨道对接口模块」已注册为 `HatchKind.ORBITAL_DOCKING_PORT` 的 `HatchBlock`
    （带方块实体，暴露 27 格双向物品仓：可进可出，用作结构与重载轨道之间的 3×3 过渡口）。
  - 9 个结构尺寸按总表“宽×高×深”换算为 `(width, depth, height)`：
    轨道框架组装机 5×7×5、太阳帆组装机 3×3×3、轨道燃料合成塔 3×3×10、高级工程师装配台 7×7×7、
    戴森模块拆解机 5×8×5、激光接收器 3×3×3、空间站接收模块 7×7×7、发射矩阵 5×8×5、
    磁悬浮转台 7×7×3；必需部件同步总表：空间站接收模块 5×5 缓冲垫 = 25 块对接缓冲垫，
    发射矩阵 3×3 中心通道 = 9 块轨道对接口，轨道框架组装机 9 块轨道对接口，
    转台 4 导轨 + 2 凛冰管道；空间站接收模块的缓冲垫允许铺在壳层/内部任意位置。
  - 自检（临时服务端 `DevMultiblockSmokeTest`，测完已删除）：在真实服务端逐座搭建 9 个结构，
    `MultiblockValidator.validate` 全部成型（9/9），每个结构拆掉一个必需部件后均正确判定未成型，
    轨道对接口模块的插入/取出能力通过（SUMMARY ok=10 fail=0）。
  - 9 种控制器逻辑：
    1. 轨道框架组装机：32 特种钢框架 + 6 凛冰管道 → 轨道框架模块（200t / 25FE）。
    2. 太阳帆组装机：4 轻型帆框 + 4 聚光帆膜 + 1 帆面集能核心 → 太阳帆模块（150t / 20FE）。
    3. 燃料合成塔：1000 液氢 + 1000 液氧 + 1 戴斯粉 → 2000 高级火箭燃料（200t / 50FE）。
    4. 高级工程师装配台：按总表材料合成运载火箭（带满箱燃料，400t / 50FE）。
    5. 模块拆解机：框架模块 → 24 特种钢框架 + 4 凛冰管道（75%）；帆模块 →
       2 轻型帆框 + 2 聚光帆膜（60%）（100t / 20FE）。
    6. 激光接收器：输出 = 效率 × 4096 FE/t，从太阳环共享预算取电送往输出仓/邻居。
    7. 空间站接收模块：接收模块并沿重载轨道送出。
    8. 发射矩阵：把模块部署到太阳环（2000 FE/次）。
    9. 磁悬浮转台：自带 FE 端口，红石强度 1–7 每 20 tick 转 90°、8–15 转 180°，
       每次 90° 消耗 200 FE（180° 400 FE），FE 不足停转，角度决定载荷离开方向。
- **模块与运载轨道**：`orbital_frame_module`、`solar_sail_module`、重载轨道直段
  （`HeavyRailBlockEntity` 实现 `PayloadHolder`，每 4 tick 用 BFS 沿轨道/转台寻找可接收
  目标并逐段转运）。
- **太阳环与发电**：`DysonRingData`（SavedData）维护 4 阶段进度（64/128/256/512 框架，
  128/256/512/1024 帆）与总发电 4096/5120/6144/7168 FE/t，合计 22528 FE/t；
  每 tick 预算由 `requestPower` 分配。
- **激光接收效率**：人造太阳 1.0；夜晚 0；上方 2 格露天为晴天 1.0、雨天 0.10、被遮挡 0。
  人造太阳方块点亮时向 `DysonRingData` 登记。
- **运载火箭**：可复用；燃料容量 4000 mB，随载荷扣费（框架 1000 mB/个、帆 500 mB/个，
  可在配置中调整）；主世界 ↔ `ad_astra_dyson:space_station` 维度传送，首次抵达在
  (0,128,0) 上方生成 5×5 硬化玻璃平台。
- **配置**：`Config.java` 暴露管道吞吐、激光接收上限、火箭燃料容量与单位消耗、
  太阳环单次发射燃料、转台旋转耗能等 10 项。

## 验证

- `./gradlew build --offline`：BUILD SUCCESSFUL，产物 `build/libs/ad_astra_dyson-0.21.0.jar`。
- 静态校验（第九轮更新后计数）：577 个 JSON 全部可解析；92 个物品模型、57 个方块状态与方块模型、
  57 个掉落表、82 个配方、352 个模型 JSON；中英文语言键各 202 键 100% 覆盖；
  资源引用的方块/物品 ID 均在注册表或前置 Ad Astra 中，贴图文件均存在。
- 运行期冒烟：`./gradlew runServer --offline` 启动真实服务端，日志出现
  `Ad Astra Dyson v0.21 0.21.0 (ad_astra_dyson)` 与 `Done (1.143s)!`，
  无 ERROR / Exception / 配方解析失败。期间发现并修复了末影粉配方 `remainder` 字段
  写成 `item` 而非 `id` 的问题（已同步修到 `tools/gen_m1.py`）。
- 产物：`dist/ad_astra_dyson-0.21.0-m1.jar`，sha256
  `f78eb8e05d96e3afb5404c91e8e9972e169c1f3ec5ff2ec4a5e703df754f3199`（管道第三轮返工后重新构建）。

## GUI 界面（后续补充）

- 新增 `menu` 包：`GuiLayout`（统一布局与 ContainerData 索引）、`MachineMenu`、`HatchMenu`、`ControllerMenu`；
  注册 `ModMenus`（`machine` / `hatch` / `controller` 三个 `MenuType`，带 `writeClientSideData` 位置与种类数据）。
- 新增 `client` 包：`MachineScreen`、`HatchScreen`、`ControllerScreen`、`GuiRenderHelper`、
  `ClientScreens`（`RegisterMenuScreensEvent`）、`ClientPayloadHandler`；`network` 包：
  `SyncControllerStatusPayload` + `ModNetwork`（`RegisterPayloadHandlersEvent`，同步控制器未成型原因）。
- 交互变化：空手右键机器 / 接口仓 / 控制器打开 GUI；手持物品右键仍保留快速插入、流体交互与载荷部署。
- 机器界面：能量条、进度条、流体槽（熔岩炉 1 槽、转置机 1 槽、电解机水/液氢/液氧 3 槽），
  输入/输出槽位按机器种类限制可放入物品；悬停能量条/进度条/流体槽显示精确数值。
- 接口仓界面：物品仓 27 格（输入仓可放、输出仓只取）；能量仓能量条；流体仓流体槽（输入仓带能量条）。
- 控制器界面：成型状态与未成型原因（悬停状态行看完整原因）、能量、进度、燃料塔三槽、
  激光接收器效率与总发电、发射矩阵太阳环阶段/框架/帆进度；空间站接收模块与发射矩阵带载荷槽；
  磁悬浮转台带"旋转 90°"/"旋转 180°"按钮并显示当前角度（经 `clickMenuButton` 在服务端执行）。
- 11 张 256×256 GUI 面板贴图由 `tools/gen_gui.py` 生成，预览见 `docs/M1_gui_preview.png`。
- 顺带修复：`ControllerBlockEntity` 的内部储能构造参数原为 `(capacity, 0, 0)`，导致 `receiveInternal`
  永远收 0、`extractInternal` 永远取 0，控制器实际无法充能也无法运行；已改为
  `(capacity, capacity, capacity)` 并保持外部访问关闭。该 bug 由临时服务端菜单自检（116 项断言）发现。

## 渲染与外观修复（反馈轮）

- **放置后方块透明**：根因是 `MachineBlock`、`HatchBlock`、`ControllerBlock`、`HeavyRailBlock`
  都继承 `BaseEntityBlock`，其 `getRenderShape` 默认返回 `RenderShape.INVISIBLE`（留给纯方块实体渲染），
  而本模组使用普通烘焙模型。四个类均覆写 `getRenderShape` 返回 `RenderShape.MODEL`，
  覆盖 4 台机器、7 种接口仓、9 个控制器与重载轨道直段。其余方块（人造太阳、管道等）
  直接继承 `Block`，不受影响。
- **管道模型（第四轮返工：透明玻璃 + 窗口花纹延伸）**：以 `tools/art/cryo_infused_energy_pipe_panels.json` 的 6 块 8×8 面板为源，
  由 `tools/pipe_models.py` 直接生成（第二轮的 64 变体八角大管方案已废弃）：
  - 封闭态：6 块面板 + 12 条 45° 棱斜面 + 8 个顶点各 3 片台阶式 45° 三角斜面收口（顶点在距角 2px 处汇合，
    无方块角块，`CORNER_STEPS=8`）；**已移除内塞盒**，管道是中空玻璃管。
  - **透明玻璃**：`tools/draw_textures.py` 的 `draw_fluxduct()` 改为 RGBA，4 个 5×5 窗口像素保留原花纹 RGB、
    alpha 设为 `GLASS_ALPHA=100`（约 39% 不透明），边框/棱/暗缝仍为不透明；面板与棱斜面同时输出内侧面
    （`back_face` / 面板 6 面），因此透过近侧玻璃可看到管内与对侧玻璃；面板/延伸面板/物品模型使用
    `"render_type": "translucent"`，骨架（棱/角/延伸棱）保持 solid。
  - 每个面一个三值方块状态 `north/east/south/west/up/down ∈ {closed, open, pipe}`：
    `closed` 显示面板；`open` 仅在该管为满管且相邻方块提供 `EnergyStorage` 能力（机器/接口仓）时出现，
    去掉面板露出开口；`pipe` 在相邻方块也是管道（空管或满管）时出现。
  - 管对管直连：`pipe` 面去掉该端封口（端面板、面内 4 条棱斜面、该端 4 个角斜面），把八角截面的 4 块侧面板与
    4 条棱斜面平直延伸到方块边界（`ext_panel_*` / `ext_edge_*`）；**延伸段保留窗口花纹**：`_continuation_uv()`
    按原版 `BlockFaceUV` 规则推导面板面沿延伸轴的 UV 变化率，延伸 4px 时采样同一 8×8 瓦片的另一半
    （`shift>0 → 低半 [lo, lo+4]`，`shift<0 → 高半 [lo+4, hi]`），使 8px 周期的窗口瓦片无缝循环、不拉伸，
    两管接缝处图案连续；两管在接缝处是一条连续的八角直管，没有向下斜面；L/T/十字由同一规则叠加成斜接转角。
  - blockstate 为 multipart（每根管 38 项：棱 12 + 角 8 + 延伸棱 6 + 面板 6 + 延伸面板 6，无 core 项），
    条件用 `"!pipe"` / `"pipe"` / `"closed"`；每种管 39 个模型文件（含 `*_inventory.json` 封闭态物品模型），
    5 条管共 195 个模型文件；方块状态 3^6=729 个/管（原 12 布尔方案为 4096）。
  - **清理旧文件**：已按“被 blockstate / 模型 / 物品模型引用”的白名单删除 `models/block/pipes/` 下 549 个
    前几轮遗留的无引用旧模型（含 5 个旧 `*_core.json`），目录现为 195 个文件、全部被引用、无缺失。
  - 静态校验：195 个被引用模型全部存在、贴图引用有效、每根管 multipart 38 项（12 个 translucent 部件）、
    inventory 210 个元素、`render_type` 仅 `translucent`。预览见 `docs/M1_pipes_preview.png`
    （封闭、朝机器开放、两管直连、L 转角、T 三通等 8 个场景，等距视角）。
- **流体桶贴图重做**：`tools/gen_m1.py` 的 `bucket_texture(base, high)` 以原版 `bucket.png`
  （`tools/art/vanilla_bucket.png`）为底，只把原版水桶（`tools/art/vanilla_water_bucket.png`）
  中装液体的桶口像素（y3..5）按各流体主色/亮色重新着色，桶身保持铁桶原样——即“原版铁桶装着本模组液体”，
  与第一版整桶染色不同。7 张 `*_bucket.png` 已重新生成，预览见 `docs/M1_buckets_preview.png`。
- 回归验证（第四轮）：`./gradlew build --offline` 成功；`./gradlew runServer --offline` 启动至
  `Done (1.148s)!`，日志 0 个 ERROR / Exception；静态校验 195 个管道模型引用无缺失、无残留旧模型。
- 说明：`tools/generate_data.py` 重新生成全部资源时会清空并重建 `assets`/`data`，本轮只单独调用了
  `pipe_models.write_pipe_assets()` 覆盖管道文件，未执行清空目录的完整生成流程。

## 内置多方块投影（第六轮）

参照外部投影模组 `itprojection`（`E:/workspace/itprojection`，只读复制到本工程 `reference/itprojection/`，
未修改原始目录；同批复制的 `reference/campusdeco/` 经查为装饰方块模组、无投影代码，仅作参考保留），
把“投影所有多方块结构”内置到本模组，不依赖沉浸工程：

- **蓝图生成** `multiblock/MultiblockBlueprint.java`：按 `MultiblockValidator` 的坐标系
  （控制器在底面中心前侧、`right = facing.getClockWise()`）为 9 个 `MultiblockType` 生成方块清单：
  控制器 + 外壳（`casing`）+ `requiredCounts` 必需部件（仅内部允许的部件放内部）+ `requiredHatches`
  接口仓，剩余外壳用外壳方块补齐，内部留空；按 `y,x,z` 排序，`plan(type, origin, facing)` 映射到世界坐标
  并把控制器 `FACING` 对齐朝向；结果按结构缓存在 `EnumMap`。
- **物品与交互**：`projection_tool`（多方块投影仪，右键打开结构选择界面，PROJECT 模式只显示最低未完成层）
  与 `creative_structure_placer`（创造一键放置结构器，带附魔光效，PLACE 模式显示完整结构），均已注册并加入
  创造标签；物品模型 `models/item/*.json`、贴图 `textures/item/*.png`（复制自参照模组）、
  配方 `data/ad_astra_dyson/recipe/projection_tool.json`（钢锭 + 粉碎锤）。
- **客户端**：`client/ProjectionState`（选中结构/模式）、`ProjectionScreen`（结构列表按钮、✔ 当前选中、
  清除、滚轮翻页）、`ProjectionRenderer`（`ClientTickEvent.Post` 由准心命中面计算 origin/facing；
  `RenderLevelStageEvent` `AFTER_PARTICLES` 阶段用 `GhostBuffer` 半透明（alpha=120）渲染幽灵方块；
  锁定后 `LevelRenderer.renderLineBox` 画绿色包围框；action bar 显示已摆放/总数、层数、跟随/锁定状态）、
  `ProjectionKeys`（`G` 键：PROJECT 模式锁定/解锁；PLACE 模式 5 秒内连按两次发放置包）。
- **服务端**：`network/PlaceStructurePayload`（`structure` 字符串 + `origin` + `facing`）经
  `ModNetwork` `playToServer` 注册；`network/StructurePlacer` 仅创造模式执行、`MAX_CELLS=20000`，
  逐格 `setBlock(..., 3)` 放置。
- **语言**：`zh_cn` / `en_us` 追加 2 个物品名、按键分类/按键名、全部投影提示消息及 9 个结构显示名。
- **Jade（玉）兼容**：`compat/ProjectionJadePlugin`（`@WailaPlugin` 实现 `IWailaPlugin`，由 Jade
  注解扫描自动发现；未安装 Jade 时不会被加载）在 `registerClient` 中委托 `client/JadeProjectionCompat`
  调用 `IWailaClientRegistration.addRayTraceCallback(100, ...)`：当准心射线先命中当前渲染的幽灵方块
  （`ProjectionRenderer.targetedGhost()` 按当前层/完整结构与玩家方块交互距离做 `VoxelShape.clip` 检测，
  且比 Jade 真实命中更近）时，用 `blockAccessor().blockState(幽灵状态).hit(幽灵命中)` 替换访问器，
  玉即显示该幽灵方块的名字、模组名与图标等原版方块信息。Jade 仅作为编译期依赖
  （`libs/jade-1.21.1-neoforge-15.10.6.jar`，`compileOnly`），运行时可选。
- **验证（第六轮）**：`./gradlew compileJava --offline`、`./gradlew build --offline` 成功；
  临时服务端自检对 9 个结构 × 4 个朝向执行“蓝图 plan → 世界放置 → `MultiblockValidator.validate`”，
  结果 **36/36 成型**（测完已删除临时类）；`./gradlew runServer --offline` 启动至 `Done (0.569s)!`，
  日志 0 ERROR；将 Jade 15.10.6 临时放入开发服务端 `mods/` 再跑冒烟，日志确认
  `Start loading plugin from com.adastra.dyson.compat.ProjectionJadePlugin` 并
  `Loaded plugin ... in 43.64 ms`、服务端 `Done (0.630s)!` 无报错（测完已移走 Jade 副本）；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `cbd388c9e89cc10b6b2e7d36ef7cca6a6152f285dc1a80cc3e2418a2e4ee3fcf`）。

## JEI / EMI 集成（第八轮）

同时提供 JEI（19.71）与 EMI（1.1.24）的可选集成，两者均只作为编译期依赖
（`libs/jei-1.21.1-neoforge-19.71.0.475.jar`、`libs/emi-1.1.24+1.21.1+neoforge.jar`，`compileOnly`），
未安装对应模组时插件类不会被加载：

- **共享数据** `compat/IntegrationContent.java`：与 `MachineBlockEntity` 内置表一致的机器加工数据
  （框架切割机 1 条、熔岩炉 4 条、流体转置机 16 条含 7 桶灌装 + 2 管道灌装 + 7 桶倒回、电解机 3 条），
  以及 32 条信息页条目（4 台机器、9 个控制器、7 种接口仓、5 种管道、投影仪/创造放置器、运载火箭、
  人造太阳、重载轨道直段、两种模块），文本键 `jei.ad_astra_dyson.info.<id>`。
- **JEI** `compat/jei/AdAstraJeiPlugin.java`（`@JeiPlugin` 实现 `IModPlugin`）：
  - 自定义分类「粉碎（粉碎锤）」：从客户端 `RecipeManager` 筛选 `CrushingRecipe`，显示原料 + 粉碎锤 → 产物；
    催化剂为粉碎锤。
  - 4 个机器加工分类（框架切割机 / 熔岩炉 / 流体转置机 / 电解机）：物品与流体槽位（`setFluidRenderer`）
    左右布局，各自注册对应机器为催化剂。
  - 32 条信息页通过 `addIngredientInfo` 挂到对应物品/方块上。
- **EMI** `compat/emi/AdAstraEmiPlugin.java`（`@EmiEntrypoint` 实现 `EmiPlugin`）：
  - 与 JEI 相同的 5 个分类（`EmiRecipeCategory`）与工作台（`addWorkstation`），
    自定义 `ProcessEmiRecipe` 用槽位/储罐控件绘制物品与流体输入输出。
  - 信息页用 `EmiInfoRecipe` 注册，ID 为 `ad_astra_dyson:emi/info/<id>`。
- **语言**：`zh_cn` / `en_us` 各追加 5 个分类名与 32 条信息页文本（共 207 键，完全对齐）。
- **验证（第八轮）**：`./gradlew compileJava --offline`、`./gradlew build --offline` 成功；
  将 Jade + JEI + EMI + mezz_config 临时放入开发服务端 `mods/` 跑冒烟：日志 0 ERROR / Exception，
  服务端 `Done (0.571s)!`，Jade 仍正常加载 `ProjectionJadePlugin`（JEI/EMI 为客户端插件，服务端不加载其插件类）；
  移除副本后无 mod 冒烟 `Done (0.528s)!`、0 ERROR；语言文件 JSON 校验通过、32 条信息键无缺失；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `ea683f15bf7ddd47036f341def103aa8168fbc6057b8404f152625915d5c9aeb`）。
  JEI/EMI 的分类界面、槽位渲染与信息页实际显示尚未在带显示器的客户端中目视验证。

## 第九轮：末影粉配方可见性修复 + 去除重复物品 + 前置声明

针对反馈“末影粉没有配方，以及为什么与前置有物品重复（如钢锭），我们不是附属模组吗？”：

- **末影粉配方在 JEI/EMI 不可见的根因**：`ShapelessRemainderRecipe` 原先继承 `CustomRecipe`，
  而 `CustomRecipe.isSpecial()` 默认返回 `true`，JEI 的 `CraftingCategoryExtension.isHandled` 返回
  `!recipe.isSpecial()`、EMI 的 `VanillaPlugin` 直接跳过 `CustomRecipe`，导致该配方被当作特殊配方隐藏。
  服务端实测配方本身加载与匹配均正常（末影珍珠 + 粉碎锤 → 4 末影粉 + 返还空桶）。
  修复：`ShapelessRemainderRecipe` 改为直接 `implements CraftingRecipe`（实现 `matches/assemble/
  canCraftInDimensions/getResultItem/getIngredients/getRemainingItems/getSerializer/category`，
  `category()` 返回 `MISC`），序列化 ID 仍为 `ad_astra_dyson:shapeless_remainder`。
  修复后服务端日志显示配方 `type=crafting`、`serializer=ShapelessRemainderRecipe$Serializer` 且匹配正常，
  JEI/EMI 按无序合成显示。
- **删除与前置重复的物品**：从 `ModRegistry` 删除 `steel_ingot`、`steel_rod`、`steel_plate`、
  `desh_ingot`、`steel_block` 共 5 个注册；同步删除其模型（5 个物品模型 + 方块状态 + 方块模型）、
  贴图（4 个物品贴图 + 1 个方块贴图）、`steel_block` 掉落表、6 个兜底/转换配方
  （`steel_block`、`steel_ingot_fallback`、`steel_ingot_from_block`、`steel_plate`、`steel_rod`、
  `desh_ingot_fallback`）、5 个空的 `c:` 标签文件（`ingots/steel`、`ingots/desh`、`plates/steel`、
  `rods/steel`、`storage_blocks/steel`）、`pickaxe` 标签中的 `steel_block` 以及 5 个语言键。
  共删除 24 个资源文件；本模组配方继续通过 `c:ingots/steel`、`c:rods/steel`、`c:plates/steel`、
  `c:ingots/desh`、`c:storage_blocks/steel` 等标签引用 Ad Astra 的物品，无需改动配方文本。
- **前置依赖声明**：`META-INF/neoforge.mods.toml` 追加
  `[[dependencies.ad_astra_dyson]] modId = "ad_astra" type = "required" versionRange = "[1.16.0,)" ordering = "AFTER" side = "BOTH"`。
- **生成脚本同步**：`tools/gen_m1.py` 移除上述 5 个物品/方块的贴图、模型、掉落表、标签、语言键与 6 个兜底配方生成；
  `tools/generate_data.py` 移除写空 `c:` 钢/戴斯标签的循环，避免重新生成时把重复物品或空标签覆盖回来。
- **验证（第九轮）**：`./gradlew compileJava --offline`、`./gradlew build --offline` 成功；
  将 Ad Astra 及其依赖（resourcefullib / resourcefulconfig / common_storage_lib）临时放入开发服务端 `mods/`
  跑 `runServer` 冒烟：日志确认 `c:ingots/steel -> 1`、`c:ingots/desh -> 1`、`c:rods/steel -> 1`、
  `c:plates/steel -> 1`、`c:storage_blocks/steel -> 1` 均由 Ad Astra 提供，`hardened_glass` 配方正确解析到
  Ad Astra 钢锭，`ender_powder` 匹配并产出 4 个末影粉且返还空桶，0 ERROR；
  测试后已清空 `run/server/mods/` 临时副本，语言文件 `zh_cn`/`en_us` 各 202 键完全对齐；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `c0efdbc3612380dd681988d0866a4ba7427843b53da2d73fa91941678e0446ca`）。
- **说明**：Mekanism 也注册了 `tin_ore` / `deepslate_tin_ore`，但命名空间不同
  （`mekanism:tin_ore` vs `ad_astra_dyson:tin_ore`），属于同名不同模组物品，并非重复注册，未做处理。

## 第十轮：磁悬浮转台 90°/180°

按设计表“转弯圆盘 7×3×7：控制器为磁悬浮转台核心，90°/180°转台，自带 FE 端口，断电停转”补全：

- **独立旋转状态**：原先旋转直接改控制器方块的 `FACING`，而多方块验证器按控制器朝向扫描，
  转 90° 后结构会立即失效并停转。现改为在 `ControllerBlockEntity` 内维护 `turntableAngle`
  （0/90/180/270，持久化到 NBT `TurntableAngle`），控制器朝向与结构保持不变。
- **90°/180° 操作**：
  - 控制器界面两个按钮「旋转 90°」「旋转 180°」（`ControllerMenu.BUTTON_ROTATE_90` / `BUTTON_ROTATE_180`），
    状态行显示当前角度（`C_AUX1`）。
  - 红石信号每 20 tick 触发一次：信号强度 1–7 转 90°，8–15 转 180°（`getBestNeighborSignal`）。
  - 角度按顺时针累加并对 360 取模；180° 等价于连续两次 90°。
- **自带 FE 端口与断电停转**：转台控制器构造时开启内部储能的外部接收
  （`energy.external(true, false)`），并在 `ModCapabilities` 注册控制器的能量能力
  （`getEnergyHandler()` 仅对转台返回储能，其余控制器返回 null）。每次 90° 消耗
  `Config.turntableRotateEnergy`（默认 200 FE，180° 为 2 倍即 400 FE，0 可关闭消耗）；
  FE 不足时不旋转（红石自动旋转静默停转，手动点击提示所需 FE）。
- **转向语义**：`PayloadRouting.exitDirection(turntable)` 以“控制器朝向顺时针旋转当前角度”为出口方向；
  载荷可从任意一侧进入转台，但只能朝瞄准方向离开（直接交付相邻接收方与 BFS 路径扩展均受此约束），
  使转台真正起到重载轨道转向作用。
- **文本与信息页**：中英文新增/更新 `gui.ad_astra_dyson.turntable.{rotate,rotate_180,hint,line}`、
  `message.ad_astra_dyson.turntable.{rotated,no_energy}` 与 JEI/EMI 信息页
  `jei.ad_astra_dyson.info.maglev_turntable_core`（中英文各 205 键对齐）；`tools/gen_m1.py`
  同步更新 `turntable.rotated` 为带 `%s` 占位符。
- **验证（第十轮）**：临时服务端自检 `DevTurntableSmokeTest` 35 项断言全部通过
  （结构成型、FE 端口收电、手动 90/180 与耗能、角度/出口方向换算、控制器朝向不变且结构保持成型、
  红石强度 15 转 180°、9 格红石线提供强度 7 转 90°、无 FE 时手动与红石均停转、经端口补电后恢复、
  载荷在角度 0 时不会从非瞄准侧离开、转到 180° 后载荷离开并进入相邻接收方）；
  测后已删除临时自检类并清空 `run/server/mods/` 副本。`./gradlew build --offline` 成功，
  带 Ad Astra 前置的服务端冒烟 0 ERROR；产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `31beb4d766a7380abe8e146bf0c504bc169751dec935bea4a21d1e6b6e6176c0`）。
  转台的 3D 圆盘外观/旋转动画尚未制作（仍为控制器单方块模型）。

## 第十一轮：实体载荷运输 + 转盘可见旋转

按用户勾选方向，把重载轨道载荷从“物品槽内逐段传递”改为实体结构，并给成型转台加上可见旋转圆盘：

- **实体载荷**：新增实体 `ad_astra_dyson:payload_module`（`PayloadModuleEntity`，`ModEntities` 注册，
  尺寸 6.0×3.0、`clientTrackingRange=10`、`updateInterval=1`，同步模块类型 `DATA_MODULE`：0 框架 / 1 帆）。
  `PayloadModules` 定义两种实体布局：框架 3×3×6（6 层 z=0..5：中心 6 根管道、两端各 8 个端框、四角柱中段 16 个，
  共 32 个 `SPECIAL_STEEL_FRAME` 单元）、帆 3×1×3（中心 `SAIL_ENERGY_CORE`、四边 `SOLAR_SAIL_MEMBRANE`、
  四角 `LIGHTWEIGHT_SAIL_FRAME`）。
- **轨道与转台移动**：`PayloadRouting` 重写为实体路由：节点 = `HeavyRailBlock` 直段 + 成型转台控制器；
  轨道段水平四邻连接，若邻格落在某成型转台 7×7 足印（`ControllerBlockEntity.turntableContaining` 静态索引）则连到该转台；
  转台为有向节点，只朝瞄准出口（控制器朝向顺时针转 `turntableAngle`）离开，出口外 1 格须为同 y 轨道节点。
  实体每 4 tick 规划一次 BFS 路线（相邻可接收发射矩阵直接交付，否则逐节点行走），以 0.1 格/tick 插值移动并朝行进方向偏航；
  在转台上停留 10 tick 并随转台角度改变朝向；到达可接收发射矩阵时 `acceptPayload` 并移除实体；
  节点被占用时（`isNodeOccupied`）拒绝重复生成；空手右键实体可收回对应物品（`payload.picked_up` 提示）。
- **轨道/空间站接收交互**：`HeavyRailBlockEntity` 不再实现 `PayloadHolder`，右键手持模块物品在轨道上生成实体载荷
  （占用提示 `rail.occupied`），旧存档 NBT `Payload` 首 tick 迁移为实体；空间站接收模块出料改为在相邻空轨道节点生成实体。
- **渲染**：新增客户端 `ClientRenderers`、`PayloadModuleRenderer`（按模块布局逐方块渲染，偏航插值跟随实体朝向）、
  `TurntableRenderer`（仅对成型转台在 7×7 圆盘上方渲染：外圈特种钢、十字电磁加速导轨、中心凛冰固化能量管道、
  其余强化玻璃，按 `TurntableAngle` 以 720°/s 平滑旋转，`(0,+3)` 位置用特种钢框架作朝向标记）；
  `ControllerBlockEntity` 覆写 `getUpdateTag`/`getUpdatePacket` 并在结构变化与旋转后同步角度到客户端。
- **其他**：新增 `ModServerEvents`（服务器停止时清理转台索引）；朝向角 `yawFromDir` 归一化到 `[0, 360)`，
  修正朝北时 `atan2(-0.0, -1.0)` 得 -180° 的问题；中英文各 207 键对齐（新增 `rail.occupied`、`payload.picked_up`，
  更新转台与重载轨道信息页）。
- **验证（第十一轮）**：临时服务端自检 `DevPayloadSmokeTest` 18 项断言全部通过（转台/发射矩阵/空间站接收成型、
  轨道放置、实体生成与节点占用拒绝、实体抵达转台停留且偏航随 90° 旋转变化、四次旋转回到 0°、
  经转台定向出口送达发射矩阵并部署到太阳环、发射矩阵扣 2000 FE、太阳帆实体生成与空手收回、空间站接收出料生成实体）；
  测后已删除临时自检类并清空 `run/server/mods/` 副本。`./gradlew build --offline` 成功，
  带 Ad Astra 前置的服务端冒烟 0 ERROR；产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `7c155c5ef795ed45f61394efba0be9eff688aba42bb62f1d3cb658cdd2a689a0`）。
  实体与圆盘渲染尚未在带显示器的客户端中目视验证。

## 第十二轮：输入输出口合理化 + 传送带 + 7×7×1 转台 + 方向配置

按用户反馈对多方块端口、重载轨道、转台结构与控制方式整体重构：

- **固定输入/输出口**：`MultiblockBlueprint` 增加固定端口槽位（`FixedSlot`），不再随机占用外壳格：
  - 框架组装机：正面底部左物品输入仓、右能量输入仓；背面底部 3×3 轨道对接口（9 格）。
  - 太阳帆组装机：正面底部左物品输入仓、右能量输入仓；背面底部 3×1 轨道对接口（3 格）。
  - 发射矩阵：正面底部左物品输入仓、右能量输入仓；背面底部 3×3 轨道对接口。
  - 拆解机：正面底部左物品输出仓、右能量输入仓，正面中部物品输入仓；背面底部 3×3 轨道对接口。
  - 空间站接收模块：正面底部左物品输入仓、右物品输出仓；背面底部 3×3 轨道对接口。
  - 燃料合成塔：正面底部左流体输入仓、右流体输出仓，正面中部物品输入仓。
  - 高级装配台：正面底部左物品输入仓、右物品输出仓，正面中部能量输入仓。
  - 激光接收器：正面中部能量输出仓。
  - 转台：无接口仓（自带 FE 端口）。
  产出/消耗模块的结构经背面轨道对接口自动进出：`ControllerBlockEntity` 新增端口索引 `PORTS` 与
  `portOwner`；`PayloadRouting.spawnAtPort` 在端口相邻空传送带节点生成实体（组装机成品、空间站出料），
  `findAcceptingConsumer` 支持经端口识别发射矩阵/拆解机；拆解机可从载荷槽接收模块并拆解，界面暴露载荷槽。
- **重载传送带**：`HeavyRailBlock` 增加 `FACING` 水平朝向属性（放置时取玩家朝向，blockstate 四向旋转）；
  `heavy_load_track_straight` 改为 1 层高（带面 4/16 高、两侧钢轨）的自定义模型，带面使用 4 帧竖向滚动动画贴图
  （`heavy_load_track_belt.png` + `.mcmeta`），`tools/gen_conveyor.py` 生成传送带贴图/模型/blockstate；
  `PayloadRouting.RAIL_TOP` 改为 0.25，载荷贴带面移动。
- **转台 7×7×1**：`MultiblockType.MAGLEV_TURNTABLE` 高度 3→1，蓝图 7×7 单层（4 导轨 + 2 管道 + 特种钢框架/强化玻璃），
  `turntableContaining` 仅匹配同 y 层；圆盘渲染改为单张 112×112 贴图薄板（顶面 + 四侧），
  位于基座顶面上方 1.01 格、厚 0.15 格，以 720°/s 平滑旋转，修复原方块拼凑台面的渲染问题。
- **转台方向配置（移除红石）**：控制器保存 `TurntableInput`/`TurntableOutput`（相对朝向 0 后/1 右/2 前/3 左，
  默认输入 2 前、输出 0 后，`TurntableAngle = Output × 90`）；界面按钮改为「切换输入侧」「切换输出侧」；
  输入侧切换免费，输出侧每 90° 消耗 `turntableRotateEnergy`（默认 200 FE），FE 不足拒绝；
  `PayloadRouting` 仅允许从输入侧外侧节点进入、只向输出侧外侧节点离开，红石信号不再触发旋转。
  中英文各 212 键（新增转台方向/侧名/提示与输入输出设定消息，更新 9 个结构信息页）。
- **验证（第十二轮）**：临时服务端自检 `DevConveyorSmokeTest` 39 项断言全部通过（9 个蓝图成型与端口数量/位置、
  转台 1 层高、默认输入/输出侧与出入口节点、传送带朝向属性、载荷贴带面/圆盘面高度、
  经转台默认方向送达发射矩阵并部署太阳环、切换输出侧扣 200 FE 并改走东侧路径、切换输入侧免费且旧入口断开、
  新入口进入并从输出侧离开、无 FE 拒绝切换、红石不再旋转、组装机经 3×3 端口出料、拆解机经端口入料并输出 24 框架、
  空间站接收经端口出料）；测后已删除临时自检类并清空 `run/server/mods/` 副本。
  `./gradlew build --offline` 成功，带 Ad Astra 前置的服务端冒烟 0 ERROR；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `ffed58f592935d7fde82f87d669c4704ed505aa3478d0ecc6ce20c5872eb84cd`）。
  传送带滚动动画与圆盘渲染尚未在带显示器的客户端中目视验证。

## 第十三轮：投影列表补充传送带 + 转台 GUI 重叠修复 + 对接口外观

按用户截图反馈修正三处：

- **投影列表加入重载传送带**：`MultiblockType` 新增 `HEAVY_LOAD_TRACK_CONVEYOR`（Kind.CONVEYOR，
  尺寸 3×3×1），`MultiblockBlueprint` 为其生成 3×3 共 9 个 `heavy_load_track_straight`（统一朝向）蓝图；
  投影工具/创造放置器列表现在显示 10 项（9 个多方块 + 重载传送带 3×3 段），`ProjectionScreen.VISIBLE_ROWS`
  提高到 10 无需翻页；`ControllerBlockEntity.serverTick` 为 CONVEYOR 增加空分支。
- **转台 GUI 按钮不再重叠**：转台界面隐藏无意义的进度条/进度行，输入→输出侧信息行移到 y=41，
  两个按钮改为底部并排各 80×16（y=54），不再压住文字或物品栏标题；侧名缩短为「后/右/前/左」，
  悬停提示说明其相对控制器朝向（后=朝向侧、前=控制器侧）。
- **轨道对接口外观**：`orbital_docking_port_module.png` 重绘为深色气闸/对接口（钢框 + 警示条 + 青色内环 +
  琥珀中心），不再像木箱；3×3 拼接为深色对接口阵列。`HeavyRailBlock` 增加 5/16 高的低碰撞形状（贴合传送带模型）。
- **验证（第十三轮）**：临时 `DevConveyorProjectionTest` 验证投影传送带蓝图生成 9 个带方块、朝向随投影方向、
  尺寸 3×3×1 通过后删除；`./gradlew build --offline` 成功，带 Ad Astra 前置 `runServer` 冒烟 0 ERROR；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `b0e378db209ec5abd4cb8782a0de25b8f772e8577096ac107a6bf27821cc5d47`）；中英文各 213 键。
  新对接口贴图与转台 GUI 布局尚未在带显示器的客户端中目视验证。

## 第十四轮：转盘渲染裁剪修复 + 传送带改为单方块整条大轨道 + JEI/EMI 结构需求

按用户截图反馈修正三处：

- **转盘偶发不显示**：`TurntableRenderer` 基于控制器方块实体做视锥裁剪，而圆盘中心在控制器前方 3 格、
  半径 3.5 格，控制器方块本体位于视锥外时整盘被裁掉。覆写 NeoForge 的
  `getRenderBoundingBox(ControllerBlockEntity)`，把渲染包围盒扩大为整个 7×7 圆盘区域
  （`center ± 3.5`、高度 2 格），任意角度/位置只要圆盘在视野内即渲染。
- **传送带改为单方块整条 3 格宽大轨道**：移除 `MultiblockType.HEAVY_LOAD_TRACK_CONVEYOR`、
  `Kind.CONVEYOR`、`MultiblockBlueprint` 的 CONVEYOR 分支、`ControllerBlockEntity` 的 CONVEYOR 空分支、
  投影列表条目与语言键（投影恢复为 9 个多方块，`ProjectionScreen.VISIBLE_ROWS` 改回 9）。
  `heavy_load_track_straight` 重做为单方块模型：横向跨 3 格（x -16..32，三条满格无缝带面 lane）、
  纵向 1 格（z 0..16），外缘 1px 高钢轨；带面贴图全宽无接缝（16×64 四帧动画，肋条铺满 0..15、
  三个箭头避开边缘），首尾/并排相接均无透明缝隙；物品模型用 `display` 缩小以适配物品栏。
  放置朝向仍取玩家水平朝向（`getStateForPlacement → context.getHorizontalDirection()`），
  blockstate 四向旋转使模型/滚动方向与 `FACING` 一致；`PayloadRouting.spawnOnNode` 让载荷在轨道上
  生成时的偏航对齐轨道 `FACING`。
- **JEI / EMI 结构需求**：`IntegrationContent` 新增 `StructureRecipe`（按 `MultiblockBlueprint.blueprint`
  统计每个多方块结构的全部方块及数量，控制器单列，材料数量与投影蓝图完全一致）、
  `structureRequirements(type)`（结构尺寸、外壳可用方块、必需部件及数量、必需接口仓、固定接口布局、共需方块数）
  与 `infoComponents(entry)`（控制器信息页追加该需求页）。
  - JEI：新增 `multiblock_structure` 分类（6×2 材料格 + 控制器输出槽 + 尺寸/总方块数文字），
    9 个控制器注册为催化剂；信息页改为多页（原说明 + 需求页）。
  - EMI：新增同名分类与 `StructureEmiRecipe`（布局与 JEI 一致），9 个控制器注册为工作站；
    `EmiInfoRecipe` 接收多页组件。
  - 中英文各 230 键（新增结构需求/端口布局/分类等键，删除传送带多方块投影键）。
- **验证（第十四轮）**：临时服务端自检 `DevRound14Test` 130 项断言全部通过（9 个多方块类型/蓝图/投影数量、
  9 个结构配方材料总数与蓝图一致、控制器与结构互查、需求文本无未替换占位符、转台配方 49 块、
  9 个控制器信息页均为 2 页、四向放置朝向映射（南/西/北/东）、载荷在轨道上生成时偏航随 `FACING`）；
  测后已删除临时自检类并清空 `run/server/mods/` 与 `run/server/world`。`./gradlew build --offline` 成功，
  带 Ad Astra 前置 `runServer` 冒烟 0 ERROR；产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `9f507818b9652835e827a7a90e5d9630c728ecaa35996be5c7862dcd07cde0f1`）。
  3 格宽传送带模型/动画、转盘渲染包围盒与 JEI/EMI 页面尚未在带显示器的客户端中目视验证。

## 第十五轮：载荷碰撞体积 + 传送带上自动前进 + 模块生产配方（JEI/EMI）

按用户截图反馈修正三处：

- **载荷实体碰撞体积**：`PayloadModuleEntity` 覆写 `makeBoundingBox()`，按模块类型与偏航生成旋转包围盒
  （框架 3 宽 × 6 长 × 3 高、帆 3×3×1），并让 `canBeCollidedWith()` 返回 `true`，玩家无法再穿过放置的
  3×3×6 框架 / 3×1×3 帆模块；`spawnOnNode` 先设偏航再 `setPos` 以立即刷新包围盒，`startMove` 转向后也刷新包围盒。
- **传送带上不动问题**：`PayloadRouting` 新增 `nextBeltStep`，当没有可达的发射矩阵/拆解机时，
  载荷沿当前轨道方块的 `FACING` 方向继续前进（到转台则从配置的输出侧离开），遇到轨道尽头或下一节点被占用才停；
  有接收目标时仍走原 BFS 路径。
- **模块生产输入（JEI/EMI）**：`IntegrationContent` 新增 `frameAssemblerRecipes`（32 特殊钢框架 + 6 凛冰固化能量管道
  → 1 轨道框架模块）、`sailAssemblerRecipes`（4 轻量化帆框架 + 4 太阳帆薄膜 + 1 帆能量核心 → 1 太阳帆模块）、
  `deconstructorRecipes`（框架模块 → 24 框架 + 4 管道；太阳帆模块 → 2 帆框架 + 2 帆薄膜）。
  JEI/EMI 新增「轨道框架组装机」「太阳帆组装机」「戴森模块拆解机」三个配方分类（控制器为催化剂/工作站）；
  轨道框架模块与太阳帆模块的信息页补充生产输入、耗时、耗电与接口说明。中英文各 233 键。
- **验证（第十五轮）**：临时服务端自检 `DevRound15Test` 24 项断言全部通过（框架/帆/拆解配方数量与输入输出、
  模块信息页包含输入、载荷 `canBeCollidedWith`、东向/南向旋转包围盒尺寸、帆模块 3×3×1 包围盒、
  无接收者时载荷沿朝东的轨道从首节点移动到末端节点）；测后已删除临时自检类并清空 `run/server/mods/` 与
  `run/server/world`。`./gradlew build --offline` 成功，带 Ad Astra 前置 `runServer` 冒烟 0 ERROR；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `29395175627430c0c484a8cd90ec282dbf6a55bf5b00e43b2d6422b3499e2f67`）。
  碰撞手感、移动观感与 JEI/EMI 页面尚未在带显示器的客户端中目视验证。

## 第十六轮：模块只以实体进出（组装机输出实体 / 发射矩阵与拆解机实体输入）

按用户要求把模块的输入输出彻底实体化，不再以物品形式进出：

- **组装机直接输出实体**：`ControllerBlockEntity.pushAssemblerOutput` 对载荷产物只走
  `PayloadRouting.spawnAtPort`（不再要求 `portPositions()` 非空、也不再回退物品输出仓）；
  端口旁无空传送带节点时保持 `pendingOutput` 下一 tick 重试，绝不产出物品。
  框架组装机输出 3×3×6 轨道框架模块实体、太阳帆组装机输出 3×1×3 太阳帆模块实体，
  经背面底部 3×3 / 3×1 轨道对接口直接落到相邻重载传送带节点上（非载荷产物如装配台的运载火箭仍走物品输出仓）。
- **发射矩阵 / 拆解机只接收传送带实体**：
  - 移除两者的物品形式输入通道：`tickLaunchMatrix` 只保留 `pullEnergy()`，模块实体抵达时由
    `acceptPayload` 直接扣 2000 FE 并部署进太阳环；`tickDeconstructor` 删除从物品输入仓抽取模块物品的分支，
    只消费 `acceptPayload` 存入内部缓冲的模块实体（拆解完成后材料仍从物品输出仓输出）。
  - `getPayloadHandler()` 仅对空间站接收模块返回载荷仓（发射矩阵/拆解机不再暴露物品能力），
    `ControllerMenu` 载荷槽只保留给空间站接收模块（其余控制器 36 格、空间站接收 37 格），
    `onPlayerUseItem` 移除发射矩阵手持模块直接部署（删除 `deployHeld`/`showRingStatus`），
    仅保留空间站接收模块手持存入。
  - `MultiblockType` 与 `MultiblockBlueprint` 移除发射矩阵、拆解机的 `ITEM_INPUT` 必需接口仓与固定槽位：
    发射矩阵 = 正面底部右能量输入仓 + 背面底部 3×3 轨道对接口；拆解机 = 正面底部左物品输出仓、
    右能量输入仓 + 背面底部 3×3 轨道对接口。旧存档中多放的物品输入仓仍在壳体允许范围内，不影响成型。
  - 空间站接收模块作为传送带供料端保留物品输入仓、界面载荷槽与手持存入，输出仍为实体。
- **JEI/EMI 信息页与语言**：`tools/gen_conveyor.py` 更新中英文接口布局与信息页（组装机“成品不进入物品槽，
  直接以实体输出”、发射矩阵/拆解机“没有物品输入仓/物品槽，只认传送带实体”、模块信息页同步），中英文各 233 键；
  结构需求页与结构配方材料由蓝图自动推导，发射矩阵/拆解机材料中不再包含物品输入仓。
- **验证（第十六轮）**：临时服务端自检 `DevRound16Test` 64 项断言全部通过（9 类型蓝图壳体完整、
  发射矩阵/拆解机蓝图无物品输入仓且分别保留 1 能量仓/1 输出仓、空间站接收保留输入/输出仓、
  结构配方材料无物品输入仓、框架/太阳帆组装机耗材耗电后 `pendingOutput` 清空且可在端口轨道生成对应类型实体、
  发射矩阵/拆解机 `getPayloadHandler()==null` 且菜单无载荷槽、手持模块对发射矩阵无效、
  发射矩阵经轨道实体部署 1 框架并扣 2000 FE、拆解机经轨道实体接收后返还 24 框架 + 4 管道）；
  测后已删除临时自检类并清空 `run/server/mods/` 与 `run/server/world`。
  `./gradlew build --offline` 成功，带 Ad Astra 前置 `runServer` 冒烟 0 ERROR；
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `974e5d073d1e5a0668db6f639eed631b724cbe46ca27d4ce5925ed82d3418c1a`）。
  组装机出料与发射矩阵/拆解机入料的实际观感尚未在带显示器的客户端中目视验证。

## 第十七轮：转台侧边任意格接入 + 删除自带人造太阳并联动 Mekanism: Sun + 移除实体右键拾取

按用户截图与要求修正三处：

- **旋转台无法输入修复**：根因是 `PayloadRouting.neighbours` 只把输入侧正中间那一格（`entryRailPos`）
  当作入口，且默认输入侧为控制器所在侧、输出侧为远离控制器一侧；传送带接在圆盘侧边偏置位置时载荷找不到进入路径。
  现在输入侧/输出侧边缘的任意一格（沿边偏移 ±3 格，共 7 个位置）都可视作对应侧接口：`isEntryRail` 按侧方向
  与沿边偏移判定（`along == 4 && |tangent| <= 3`），`neighbours` / `nextBeltStep` 支持传送带直接指向圆盘时
  驶入转台并从输出侧离开；传送带指向转台但该侧不是当前输入侧时，向附近玩家发送
  `message.ad_astra_dyson.turntable.wrong_side` 提示去控制器界面切换输入侧。中英文界面提示与信息页同步说明。
- **删除本模组独立人造太阳**：移除 `ArtificialSunBlock`、`ModRegistry.ARTIFICIAL_SUN`、`DysonRingData` 的
  `artificialSuns` 坐标集合及 `addArtificialSun/removeArtificialSun/hasArtificialSun`、`IntegrationContent` 信息条目、
  全部资源（blockstate、模型、贴图、配方、掉落表、`pickaxe` 标签条目）、`tools/gen_m1.py` 生成项及中英文语言键
  （`block.ad_astra_dyson.artificial_sun`、`message.ad_astra_dyson.artificial_sun.on/off`、
  `jei.ad_astra_dyson.info.artificial_sun`）。
- **联动 Mekanism: Sun（`mekanismsun`）**：新增 `compat/MekanismSunCompat`，仅在 `ModList.isLoaded("mekanismsun")` 时
  启用，全反射读取 `mekanismsun:artificial_sun_casing/port` 方块实体的 `getMultiblock()` → `isFormed()` 且
  `lastBurnRate > 0`（正在燃烧），每 40 tick 扫描玩家周围已加载区块并缓存结果，服务器停止时清缓存；
  未安装该模组或反射失败时安全降级。`DysonRingData.receiverEfficiency` 改为：主世界检测到已成型且正在燃烧的
  Mekanism 人造太阳 → 100%，否则仍按晴天 100% / 雨天 10% / 夜晚 0% / 遮挡 0%。
- **删除右键载荷实体拿回物品**：移除 `PayloadModuleEntity.interact/interactAt` 的空手拾取逻辑（现在右键返回 PASS，
  实体不消失、不产出物品），删除 `message.ad_astra_dyson.payload.picked_up` 语言键、信息页“空手右键可收回载荷”
  与 README/M1_REPORT 相关描述。
- **验证（第十七轮）**：临时服务端自检 `DevRound17Test` 55 项断言全部通过（偏置传送带经转台送达发射矩阵并部署框架、
  输入/输出侧各方向切换与边界判定、传送带指向非输入侧提示、本模组人造太阳方块已注销、MekanismSunCompat 反射真假用例、
  昼夜/天气效率表、右键不可拾取、语言键清理）；测后已删除临时自检类与解包目录并清空 `run/server/mods/` 与 `run/server/world`。
  `./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (8.730s)`）；
  另装 Mekanism 10.7.19.85 + `mekanismsun 1.2.0` 共存冒烟通过（`Done (8.842s)`，仅 mekanismsun 自带
  `evolvedmekanism` 战利品表 2 条无关报错）。产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `51b6b3eb44ff924eb2f2398bf040654565bcea5de43c78f2ee83dd35aa923273`）。资源规模：571 JSON
  （81 配方 / 56 掉落表 / 349 模型）、139 贴图、中英文各 229 键。
  转台实际接带手感与 Mekanism 人造太阳实机燃烧联动尚未在带显示器的客户端中目视验证。

## 第十八轮：转台必须对准正中 + 圆盘中心才转向 + 载荷回收与火箭逐件计费

按用户反馈修正转台转向时机与载荷回收规则：

- **转台输入/输出必须对准正中**：撤销上一轮“侧边任意一格”的放宽，`PayloadRouting.entryRailPositions/exitRailPositions`
  只返回输入/输出侧边缘正中一格（`entryRailPos`/`exitRailPos`，即圆盘中心轴线上 `center ± 4`），`isEntryRail`
  要求 `along == 4 && tangent == 0`。传送带偏离正中或接在非输入侧时，载荷停住并通过
  `message.ad_astra_dyson.turntable.wrong_side` 提示对准正中或切换输入侧；界面提示与信息页同步改为“正中一格”。
- **到圆盘中心才转向**：载荷从输入侧正中沿直线驶入圆盘中心（行进中偏航保持输入方向，不再一上圆盘就斜向/提前转向），
  抵达中心后才在 10 tick 停留时间内由 `turnFromYaw` 平滑插值到出口方向（`lerpYaw` 取最短夹角），
  随后沿出口方向直线驶向输出侧正中一格。
- **载荷回收与防绕过运载火箭**：
  - 恢复空手右键收回载荷实体（`PayloadModuleEntity.interact/interactAt`），但仅在非空间站维度（主世界等）可收回成模块物品；
    在空间站维度内右键会被拒绝并提示 `message.ad_astra_dyson.payload.locked_in_station`（请用拆解机拆解或送到发射矩阵），
    避免在太空站里徒手把载荷变物品绕过轨道/发射矩阵流程。
  - `SpaceStationHelper.payloadFuelCost` 由“按物品种类各收一次”改为**按实际携带数量逐件计费**
    （遍历背包与副手，每个框架 1000 mB、每个太阳帆 500 mB，往返均计费），堵住“一次带任意多个只扣一次燃料”的绕过漏洞：
    回收的载荷想上太空仍必须乘运载火箭并按个扣燃料，无法绕过。
  - 恢复 `message.ad_astra_dyson.payload.picked_up`，新增 `message.ad_astra_dyson.payload.locked_in_station`，
    更新火箭提示 `tooltip.ad_astra_dyson.rocket_usage`（每携带 1 个框架/帆的耗油）与模块信息页说明；中英文各 231 键。
- **验证（第十八轮）**：临时服务端自检 `DevRound18Test` 52 项断言全部通过（仅正中入口/出口被接受，偏置与边缘格被拒绝；
  偏置传送带上的载荷不移动、不转向且 `turntableAhead` 能触发提示；输出侧切到东侧后，载荷从输入侧正中直线驶入、
  行进中偏航始终为输入方向、到中心后才出现 180°→270° 的中间角度并最终停在出口方向、离开时沿 z=177.5 直线到达东侧正中出口；
  主世界空手右键收回 1 个框架物品且实体移除；太空站维度右键被拒绝、实体保留且不产出物品；
  3 框架 + 2 帆计费 4000 mB、副手 1 框架追加 1000 mB、空包 0 mB；相关中英文键存在）。测后已删除临时自检类并清空
  `run/server/mods/` 与 `run/server/world`。`./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR
  （`Done (8.085s)`）。产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `438082e3f31d3d76615603df84f58a006b7cd8ce88da886bf8fff656c4d93526`）。转台转向动画观感与太空站回收提示
  尚未在带显示器的客户端中目视验证。

## 第十九轮：转台任意侧正中接入并自动记录输入侧 + 纯货运运载火箭 + 载荷拆解器

按用户截图与要求修正三处：

- **转台任意侧正中驶入并自动记录输入侧**：`PayloadRouting.entryRailPositions` 改为返回四个侧边正中节点
  （`sideRailPos`，圆盘中心轴线上 `center ± 4`），新增 `entrySide(turntable, node)` 返回节点对应侧（0 后/1 右/2 前/3 左，非正中返回 -1），
  `isEntryRail` = `entrySide >= 0`；`neighbours` / `nextBeltStep` 对四侧正中传送带一律放行，
  偏置格仍被拒绝并通过 `message.ad_astra_dyson.turntable.wrong_side` 提示。载荷经 `adoptEntrySide` 在进入转台前调用
  `ControllerBlockEntity.setTurntableInputSide(side)` 把驶入侧自动记为转台输入侧；输出仍只从配置输出侧正中
  （`exitRailPositions` 仅一格）离开，输出侧无正中带时提示 `message.ad_astra_dyson.turntable.no_exit`。
  界面提示与信息页同步改为“任意一侧正中驶入、驶入侧自动记录为输入侧”。
- **运载火箭改为纯货运（玩家不能乘坐）**：新增数据组件 `ModComponents.ROCKET_CARGO`（0 空 / 1 一个框架 / -N 个太阳帆，
  `PayloadModules.ROCKET_MAX_FRAMES=1`、`ROCKET_MAX_SAILS=6`）。`PayloadModuleEntity.interact` 手持运载火箭右键载荷即装载
  （框架满 1 或帆满 6 或混装时提示 `rocket.cargo_full` 且不消耗实体，成功时提示 `rocket.loaded` 并移除实体）。
  `SpaceStationHelper` 重写为 `cargoFuelCost(code)`（框架 1000 mB/个、帆 500 mB/个）与 `launchCargo(player, rocket)`：
  仅主世界发射，要求空间站维度存在已成型的空间站接收模块（`ControllerBlockEntity.findStationReceiver`），
  按个扣燃料、清空 `ROCKET_CARGO`，通过 `enqueueRocketCargo` 把模块加入接收模块的 `inboundCargo` 队列，
  由 `tickStationReceiver` 逐个经轨道对接口输出为实体（队列随 NBT `InboundCargo` 持久化）。
  `RocketItem` 改为 `use` 调用 `launchCargo`，tooltip 显示燃料与当前载荷；移除玩家传送、往返、5×5 平台生成与
  `payloadFuelCost`/`launch`/`PLATFORM_ORIGIN`。
- **新增载荷拆解器工具**（`ad_astra_dyson:payload_dismantler`，`PayloadDismantlerItem`，注册并加入创造标签页与 JEI/EMI 信息条目）：
  主世界与太空站内手持右键载荷实体即可拆解并返还全部原材料——框架 → 32 特殊钢框架 + 6 凛冰固化能量管道，
  帆 → 4 轻量化帆框架 + 4 太阳帆薄膜 + 1 帆能量核心（`PayloadModules.materialsFor`，与组装机配方完全一致），
  不产出模块物品（无法绕过运载火箭），拆解后移除实体、提示 `message.ad_astra_dyson.payload.dismantled` 并给 10 tick 冷却；
  空手或手持其他物品右键返回 PASS，不再支持空手拾取/收回，移除上一轮的太空站维度锁定与 `payload.picked_up`/`locked_in_station`/
  `rocket.arrived_station`/`rocket.arrived_overworld` 语言键。资源新增模型、16×16 贴图与合成配方（`netherite_blade` + 钢杆 + 特殊钢框架）。
- **验证（第十九轮）**：临时服务端自检 `DevRound19Test` 109 项断言全部通过（转台四侧正中均被接受、偏置/错高被拒、
  输出侧无正中带时无法离开、仅从配置输出侧正中离开；载荷从非默认东侧正中驶入并自动把输入侧记为 1、行进中偏航不变且沿 z=177.5 直线、
  到中心才出现 90°→180° 中间角度并最终停在出口方向、沿 x=100.5 直线到达北侧正中出口；第二座转台从西侧驶入自动记录输入侧 3；
  拆解器拆框架返还 32 框架 + 6 管道、拆帆返还 4 帆框架 + 4 薄膜 + 1 核心且均无模块物品，空手/木棍右键 PASS，太空站内同样可拆；
  火箭装 1 框架后第 2 个被拒、连续装 6 帆后第 7 个被拒、框架与帆不可混装；燃料计费 0/1000/500/3000 mB；
  无接收模块/燃料不足/空载/太空站维度发射均失败且不消耗；搭建空间站接收模块后发射 1 框架扣 1000 mB、6 帆扣 3000 mB 并清空载荷，
  接收模块逐 tick 把队列中 1 框架 / 6 帆全部输出；`RocketItem.use` 成功发射并清空载荷/燃料；注册、信息条目与中英文键断言）。
  测后已删除临时自检类与临时文件并清空 `run/server/mods/` 与 `run/server/world`。`./gradlew build --offline` 成功；
  带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (9.006s)`）。产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `ceb77112dc26f8ecfaee6f93e7cbf71bd89ebabb26d90a02611071511971b19d`）。资源规模：573 JSON
  （82 配方 / 56 掉落表 / 350 模型）、128 张方块/物品贴图 + 11 张 GUI 贴图（共 139 张 PNG）、中英文各 239 键；
  物品注册 92 个（创造条目 92）。转台实际接带手感、拆解器右键反馈与火箭装载发射尚未在带显示器的客户端中目视验证。

## 第二十轮：组装机/接收模块轨道对接口可直接贴着转台圆盘边缘正中出料

用户反馈“还是无法输入到旋转台上面，接口也是对齐的”，并附上组装机与转台紧贴布置的截图。根因：

- **轨道对接口直接对转台圆盘时无法出料**：`PayloadRouting.spawnAtPort` 只把紧贴端口的 `isRailNode`
  节点当作可落料位置，而转台只有控制器所在那一格是轨道节点，其余 48 格圆盘边缘格都不是；当组装机/空间站接收模块的
  3×3 轨道对接口直接贴住转台的**非控制器侧**边缘正中时，端口周围找不到轨道节点，模块实体永远不会生成
  （`pendingOutput` 每 tick 重试但一直失败），表现为“载荷无法输入转台”。上一轮只测了传送带接转台，
  未覆盖“端口直接贴圆盘”的接法。
- **修复**：`PayloadRouting` 新增 `edgeCentreSide(turntable, cell)`，判定某格是否为圆盘四条边正中的边缘格
  （相对圆盘中心 `along == 3 && tangent == 0`，角格/偏置格/错高格返回 -1）；`spawnAtPort` 在检查端口相邻格时，
  除轨道节点外，若相邻格属于已成型转台圆盘且是边缘正中格，则把该侧自动记为转台输入侧
  （`setTurntableInputSide`）并在转台圆盘节点（视觉上的圆盘中心）生成载荷实体，随后载荷按配置输出侧正常离开；
  端口偏置（只碰到非正中边缘格）时仍不出料。组装机与空间站接收模块共用该路径，传送带接转台的逻辑保持不变。
- **验证（第二十轮）**：临时服务端自检 `DevRound20Test` 36 项断言全部通过：按截图朝向（控制器在东侧、朝向 WEST，
  南侧与控制器侧各接一条传送带）验证两侧正中传送带均可进入转台并从西侧输出正中离开、载荷在南侧驶入时自动记录输入侧 3、
  到达中心才由北向 180° 平滑转向西向 90°；组装机 3×3 轨道对接口紧贴转台非控制器侧边缘正中时 `spawnAtPort` 成功
  在圆盘中心生成载荷、自动记录输入侧 0、切输出到东侧后从东侧正中轨道离开；`edgeCentreSide` 对角格/偏置格/错高格返回 -1；
  端口偏移到只碰非正中边缘格时不出料。测后已删除临时自检类与截图裁剪文件并清空 `run/server/mods/` 与 `run/server/world`。
  `./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (8.299s)`）。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `dcfa9044ef0bc513e1fd3f3bce5b85af7b665abec713fa9d09a47874eb6135e0`）。
  组装机直接贴转台的实际出料观感尚未在带显示器的客户端中目视验证。

## 第二十一轮：转台方向标签按控制器朝向修正（前 = 控制器正前方）

用户指出 GUI 中“前/后”应与控制器朝向一致。检查确认：控制器 `FACING` 为放置时玩家面朝方向，圆盘从控制器向
`FACING` 方向延伸 6 格（控制器位于圆盘后方边缘正中）；代码内部 side 0 = `FACING`（控制器正前方、远离控制器一侧），
side 2 = `FACING` 反向（控制器背后、控制器所在侧），但界面把 side 0 标成了“后”、side 2 标成了“前”，前后正好颠倒。

- **语言修正**：中英文 `gui.ad_astra_dyson.turntable.side.0` 改为“前 / Front”、`side.2` 改为“后 / Back”
  （`side.1` 右 / Right、`side.3` 左 / Left 不变）；默认输入侧（2）现在显示为“后”（控制器所在侧），默认输出侧（0）显示为“前”（控制器正前方）。
  界面提示 `gui.ad_astra_dyson.turntable.hint` 与 JEI 信息页 `jei.ad_astra_dyson.info.maglev_turntable_core` 同步改写为：
  方向以控制器朝向为基准（放置控制器时面朝的方向为前，圆盘向控制器前方延伸），前 = 控制器正前方/远离控制器一侧，
  后 = 控制器背后/控制器所在一侧，左/右 = 站在控制器后方面向圆盘时的左/右；`tools/gen_conveyor.py` 中英字典同步更新。
  `ControllerBlockEntity` 与 `PayloadRouting.sideDirection` 注释同步修正；README 增加转台五步使用说明。
- **验证（第二十一轮）**：中英文语言文件 JSON 校验通过（各 239 键，side 0/1/2/3 = 前/右/后/左、Front/Right/Back/Left）；
  `./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (8.099s)`）。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `3728abf2f7bd0ed27af0b35a58898c8c9baaf12ab5ab7f83c8e31d8beb127143`）。界面标签显示尚未在带显示器的客户端中目视确认。

## 第二十二轮（转台输入容错与反馈修复）

用户反馈“无论用哪个方向都输入不了转台”。用服务端自检复现用户截图场景（控制器位于圆盘东侧边缘、朝向正西，
南侧接一条箭头朝北的传送带，东侧接一条箭头朝东的传送带，组装机贴在圆盘西侧）：居中且箭头朝向圆盘的传送带可以正常
进料、在圆盘中心停留转向并从输出侧离开，说明路由主逻辑可用；问题在于“只认正中一格”的严格判定与失败时无任何提示。

- **输入容错（`PayloadRouting`）**：
  - `entrySide` 由“必须正中一格（along==4 且 tangent==0）”放宽为“紧贴某一侧外沿任意一格（along==4 且 |tangent|<=3）”，
    传送带只要紧贴圆盘边缘且箭头朝向圆盘即可进料；`entryRailPositions` 同步返回四侧外沿全部 7 格。
  - 新增 `rimSide(turntable, cell, outward)`：圆盘边缘任意一格都可被判定为某一侧（替代只认边缘正中的 `edgeCentreSide`）；
    `spawnAtPort` 改为只要轨道对接口贴住圆盘边缘任意一格，就把载荷放到圆盘中心并把该侧记为输入侧，修复“对接口对齐但偏一格时静默不出货”。
  - 新增 `railPointsInto`：传送带→转台的连接（BFS 邻接与 `nextBeltStep`）必须要求传送带箭头指向圆盘，
    修复侧向/背向传送带在寻路时被“吸”进转盘的问题；转台出口列表 `exitRailPositions` 改为输出侧外沿 7 格（正中优先），
    并排除箭头朝回转盘的传送带，避免“出口传送带把载荷推回转盘”的死循环。
  - `isNodeOccupied` 跳过已 `isRemoved()` 的载荷实体（拆解/发射矩阵消耗后同一 tick 内不再占位）。
- **提示与反馈**：
  - 组装机成品无法输出时每 40 tick 向附近玩家提示 `message.ad_astra_dyson.assembler.output_blocked`（成品输出受阻）。
  - 新增 `message.ad_astra_dyson.turntable.belt_away`（传送带箭头未朝向转盘）：在贴着转盘但箭头背向的传送带上装载载荷时立即提示，
    以及载荷停在圆盘旁时提示；新增 `message.ad_astra_dyson.turntable.occupied`（圆盘已有载荷）。
  - `gui.ad_astra_dyson.turntable.hint`、`jei.ad_astra_dyson.info.maglev_turntable_core`、`wrong_side`、`no_exit` 同步改写为新的容错规则；
    中英文各新增 3 个键（共 242 键），`tools/gen_conveyor.py` 中英字典同步。
- **验证（第二十二轮）**：临时 `DevRound22Test`（24 项）在 `runServer` 全部通过：正对/偏一格/偏到角格的进料传送带均能进盘；
  箭头背向的东侧传送带不进入；输出侧正中/偏心传送带均能出料；输出侧传送带朝回转盘时不作为出口（不死循环）；
  组装机对接口对齐、偏一格都能把载荷放到圆盘中心并记录输入侧，隔一格（有空隙）则无法输出。
  `./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (7.339s)`）；测试用临时文件已删除。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `99c9713fb5a92a88ab4827a856d3ee33da0584585d2de06ffea7573bea11a0ca`）。

## 第二十三轮（按截图复现转台进料 + 输出侧误配与卡死诊断）

用户再次反馈“还是没用，依旧进不去”，并给出三张截图（俯视布局、控制器界面、载荷停在转盘北侧的传送带上）。

- **截图判读**：俯视图量测确认——圆盘为 7×7 贴图（每格 28px），控制器在圆盘**北侧边缘正中**、朝南（由圆盘贴图旋转
  90°、黄色朝向标记指向西侧输出侧、界面“输入 后 → 输出 右”三者互证）；北侧传送带严格对准中列（列中心 783px ≈ 传送带中心
  782.5px）、箭头朝南（V 形朝下）、最南一格与圆盘北缘齐平无空隙（传送带暗色像素止于 y=376，圆盘起于 y=377）；
  西侧传送带对准中行（带面 433..519px，行中心 475px）、箭头朝**东**（> 形）即朝向圆盘；界面显示“输入 后（北）→ 输出 右（西）”，
  而输出侧（西）的传送带箭头是朝向圆盘的输入带。载荷框架 3×3×6 位于北侧传送带中段（节点在圆盘外 3~4 格）。
- **服务端复现**：用 `DevRound23Test` 按截图 1:1 搭建（控制器北缘正中朝南、北带居中朝南紧贴控制器格、西带在输出侧朝东），
  载荷可正常沿带驶入圆盘中心（`node=控制器格`，位置=圆盘中心 (x+0.5, y+1.17, z+0.5)），说明第二十二轮的进料逻辑在标准布局下可用；
  但进入圆盘后因输出侧唯一的传送带箭头朝内、被判定为“不是出口”，载荷会永远停在圆盘中心，后续载荷则被“圆盘已占用”挡在带尾——
  即用户看到的“进不去”。
- **修复与诊断**：
  - `PayloadRouting.outputSideStatus(level, turntable)`：0 = 输出侧有箭头背离圆盘的可用传送带，1 = 输出侧只有箭头朝向圆盘的传送带，2 = 输出侧无传送带。
  - `ControllerBlockEntity.cycleTurntableOutput`：切换输出侧后立即检查新输出侧状态，1/2 时追加动作栏提示
    `turntable.output_inward`（该侧传送带箭头朝向转盘，无法输出）/ `turntable.output_empty`（该侧没有传送带）。
  - `PayloadRouting.turntableBeyondGap`：传送带沿箭头方向 1..3 格内没有别的轨道/控制器、却存在已成型转台时判定为“隔了一格”，
    提示 `turntable.belt_gap`；`PayloadModuleEntity.hintStuck` 统一分发：圆盘上 → `no_exit_inward`/`no_exit`；带尾 → `wrong_side`/`occupied`/`belt_away`/`belt_gap`/`belt_end`（传送带在此断开）。
  - `isNodeOccupied` 增加幽灵占位保护：已移除、位置 NaN 或距节点中心超过 6 格的载荷不再占位；`plan` 在所在传送带/控制器被拆掉时
    自动重新落到脚下或相邻的轨道节点，不再永久冻结。
  - `gui.ad_astra_dyson.turntable.hint`、`jei.ad_astra_dyson.info.maglev_turntable_core` 补充“输出侧必须是箭头背离圆盘的传送带，
    箭头朝向圆盘的传送带只能作为输入”；中英文各新增 5 个键（共 247 键），`tools/gen_conveyor.py` 中英字典同步（各 69 项，AST 校验通过）。
- **验证（第二十三轮）**：`DevRound23Test` 22/22 通过：截图布局进盘 + `outputSideStatus==1` + `nextBeltStep(转台)==null`；
  西带改朝西（背离）后载荷进盘并从西侧离开（`outputSideStatus==0`）；控制器在圆盘西缘朝东、北带贴边缘格进盘（`outputSideStatus==2`）；
  隔一格空隙时载荷停在缺口前且 `turntableBeyondGap` 命中；输出侧偏心但朝外的传送带可出料；7 格外的幽灵占位不再挡住圆盘。
  `./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (8.342s)`）；临时测试类与裁剪文件已删除。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `5a19b7ae6ba1bf3ef15be63db38658e22105f2ca9147578e89875f2b0a69a697`）。

## 第二十四轮（按截图定位传送带与转盘间的空隙并细化卡住提示）

用户发来一张截图：一条 3 格宽传送带从左侧延伸到转盘平台左侧，带面箭头朝右（朝转盘方向），但**传送带末端与转盘平台之间还能看到绿色草地**
（带子没有贴到转台）；载荷框架停在传送带中段；动作栏只有旧的“传送带在此断开：载荷无法继续前进，请把传送带接到转盘或设备上”。

- **问题**：旧提示 `belt_end` 在“带尾离转台还差几格”时只笼统说“断开”，不告诉玩家差几格、该往哪补；另外
  “带子贴着转台边缘但平行/箭头不朝圆盘”和“带子与转盘不在同一层”两类情况会落到模糊的 `belt_away` 或 `belt_end`，难以自查。
- **修复与诊断**（`PayloadRouting`、`PayloadModuleEntity.hintStuck`）：
  - 删除 `turntableBeyondGap`，新增 `gapCellsToTurntable(level, current)`：沿带面箭头方向 1..9 格探测，若先遇到已成型转台则返回
    中间空着的格数（0 = 紧贴），若先遇到别的轨道或探测不到则返回 -1。
  - 新增 `turntableBesideAny(level, rail)`：轨道四邻只要贴到成型转台的 footprint（不要求位于入口侧外沿）即返回该转台，
    用于识别“带子贴着圆盘边缘但在平行/斜向走”的情况。
  - 新增 `turntableAtDifferentY(level, current)`：探测轨道四邻及其上方/下方、以及沿箭头方向 1..3 格的上/下方，找到不同 y 的成型转台。
  - `hintStuck` 按 8 级优先级分发：① 载荷在转台上 → `outputSideStatus==1` ? `no_exit_inward` : `no_exit`；
    ② `gapCellsToTurntable > 0` → `belt_gap`（带参数 = 差几格）；③ 正前方有转台但不满足入口条件 → `wrong_side`；
    ④ 正前方转台圆盘被占 → `occupied`；⑤ 紧贴入口侧但箭头不朝圆盘 → `belt_away`；
    ⑥ 贴到转台任意边缘格 → 箭头朝内 ? `wrong_side` : `belt_away`；⑦ 不同层 → `y_mismatch`（带参数 = 转台 y）；
    ⑧ 都不是 → `belt_end`（带参数 = 带尾坐标 “x, y, z”）。
  - `hintNearby(level, key, args...)` 改为可带参数，删除旧单参重载；每 40 tick 提示一次，32 格内玩家动作栏可见。
  - 中英文各 248 键：改写 `turntable.belt_gap`（“传送带末端距离转盘边缘还差 %s 格：请把传送带一直铺到紧贴圆盘边缘（不能留空隙）”）、
    `turntable.belt_end`（“传送带在此断开（%s）：…”），新增 `turntable.y_mismatch`（“传送带与转盘不在同一层：转盘在 y=%s，…”）；
    `tools/gen_conveyor.py` 的 `ZH_UPDATES`/`EN_UPDATES` 各 70 项同步，`ast.parse`/`ast.literal_eval` 校验通过。
- **验证（第二十四轮）**：`DevRound24Test` 19/19 通过：
  A 控制器朝南、北带带尾距圆盘 3 格 → `gapCellsToTurntable==3`、载荷停在带尾、`turntableBeside`/`turntableBesideAny` 均为 null；
  B 带尾距 1 格 → `gap==1`；C 贴边平行带（`FACING=EAST`）→ `gap==-1`、`turntableBesideAny==转台`、`!railPointsInto`；
  D 转台在 y+1 而带在 y → `gap==-1`、`turntableBeside`/`turntableBesideAny` 为 null、`turntableAtDifferentY==转台`；
  E 正常紧贴朝内带 → `gap==0` 且载荷进入圆盘（`node=控制器格`）。
  自检日志 0 ERROR；`./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (8.878s)`，仅离线 Yggdrasil 噪声）；
  临时测试类与裁剪文件已删除；jar 内 129 个 class、无 `Dev*` 类、中英文各 248 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `219042a4f34e1003165c79579af034c4d09db96d8ac2cb973ef9c435cc9ca833`）。

## 第二十五轮（太阳空间站维度：4 阶火箭 + 高级宇航服 + 日冕合金耐热与融化规则）

用户提出“注册一个新维度作为太阳上面的空间站，只能坐 4 阶火箭到达，必须穿高级宇航服否则被烫伤，主体材料是一种新的耐热材料，放其他方块会被融化”。

- **维度与行星注册**：
  - 新维度 `ad_astra_dyson:solar_station`（`dimension/solar_station.json` + `dimension_type/solar_station.json`）：
    `minecraft:flat` 平坦世界，y=0 整层为 `ad_astra_dyson:solar_alloy_block` 甲板，自定义生物群系
    `ad_astra_dyson:solar_station`（无降水、橙红天空/雾），固定正午（`fixed_time: 6000`）、`minecraft:overworld` 天空效果、无自然生成；
    另注册轨道维度 `ad_astra_dyson:solar_orbit`（纯虚空，防止坠入虚空时 orbit 缺失）。
  - Ad Astra 行星数据（`data/ad_astra_dyson/planets/solar_station.json`）：
    `tier: 4`、`temperature: 1000`、`oxygen: false`、`gravity: 1.0`、`solar_power: 128`、`solar_system: ad_astra:solar_system`、
    `orbit: ad_astra_dyson:solar_orbit`（有 orbit 才被 `Planet.isSpace()` 判为行星并出现在火箭目的地列表）；
    `solar_orbit.json` 无 orbit 字段（`isSpace()==true`）。Ad Astra 的 `PlanetsMenu.getSortedPlanets` 过滤 `menu.tier() >= planet.tier()`、
    `ModUtils.canTeleportToPlanet` 校验 `rocket.tier() >= planet.tier()`，因此只有 4 阶火箭能到达；行星名 `planet.ad_astra_dyson.solar_station`。
  - 原不可达的 `space_station` 虚空维度已删除并由太阳空间站取代，`SpaceStationHelper.STATION` 改为 `SolarStation.DIMENSION`，
    运载火箭货运目标同步改为太阳空间站（接收模块需建在太阳空间站内）。
- **高温与高级宇航服**：沿用 Ad Astra 原生温度系统（行星温度 1000 > 70 判为炎热）。未穿齐
  `ad_astra:netherite_space_suit_items`（下界合金航天服 4 件套，标签内含喷气式航天服 4 件套）且无抗火效果的生物
  每秒受 6 点火焰伤害并着火；普通航天服不防热（仍需航天服供氧）。新增 `SolarStation.isHeatProtected`
  （按标签检查 4 个护甲槽）与每 20 tick 的动作栏提示 `message.ad_astra_dyson.solar_station.burn`。
- **耐热材料与融化规则**：
  - 新增物品 `solar_alloy_ingot`（日冕合金锭，配方 3×3：DSD/SNS/DSD = 4 戴斯锭 + 4 特种钢锭 + 1 下界合金锭 → 4 个）
    与方块 `solar_alloy_block`（日冕合金块，9 锭合成，可拆回 9 锭；镐挖掘标签、掉落表、方块/物品模型与贴图齐全）。
  - `SolarStation.isHeatResistant`：仅日冕合金块与 `ad_astra_dyson` 命名空间的方块（本模组控制器/接口仓/机器/管道/传送带/转台等，
    保证空间站接收模块可在该维度搭建）视为耐热；其余方块（原版与其他模组）在玩家周围 16×18×16 范围内每 10 tick 扫描一次，
    每次最多融化 48 个：容器先掉落内容物、方块移除、生成火焰与浓烟粒子并播放熄灭音效，动作栏提示
    `message.ad_astra_dyson.solar_station.melt`（40 tick 节流）。
  - `ModServerEvents` 新增 `ServerTickEvent.Post` 钩子调用 `SolarStation.serverTick`，停服时清理提示缓存。
  - JEI/EMI 信息页新增 `solar_alloy_block`，并在空间站接收模块信息页补充“需建在太阳空间站（4 阶火箭可达）”。
  - 中英文各 255 键（新增 7 个键、改写 1 个键）。
- **验证（第二十五轮）**：`DevRound25Test` 38/38 通过：太阳空间站与轨道维度均加载；行星注册为 tier 4 / 温度 1000 / 无氧 / 非 space /
  orbit=solar_orbit / 太阳系正确，轨道维度为 space；y=0 为日冕合金块且生物群系正确；高级宇航服判定
  （裸装不防护、下界合金 4 件套防护、普通航天服头盔不防护、喷气式全套防护、标签归属正确）；调用 Ad Astra
  `TemperatureApi.API.entityTick` 实测：无防护实体 20→14 掉血、穿齐下界合金套 20 不掉血、混入普通航天服头盔仍掉血；
  融化测试：泥土/石头/箱子 3 个外来方块全部消失（箱子内钻石掉落为物品实体）、日冕合金块/本模组切割机/甲板存活；
  运载火箭目标为太阳空间站，空间站接收模块在该维度按蓝图成型成功；两条新配方已注册。
  `./gradlew build --offline` 成功；带 Ad Astra 前置 `runServer` 冒烟 0 ERROR（`Done (8.136s)`，仅离线 Yggdrasil 噪声）；
  临时测试类已删除；jar 内 130 个 class、无 `Dev*` 类、中英文各 255 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `67bf8758ef3efe70279d571e55b5ff573d88d30ab602358cd45b33b7be084ed5`）。
  未验证：带显示器客户端的行星列表界面、橙色天空/甲板/新方块贴图显示，以及实机乘坐 4 阶火箭降落的完整流程。

## 第二十六轮（太阳空间站改为小型浮空站台，不再是无限大陆）

用户反馈“空间站应该参考原版的空间站，只是一个站而已，而不是一个大陆”。原版 Ad Astra 的空间站是 31×32×31 模板中仅约 1150 个非空气方块的小型结构，因此本轮把太阳空间站从“平坦世界整层甲板”改为虚空中的单座浮空站台。

- **维度生成**：`data/ad_astra_dyson/dimension/solar_station.json` 的 `minecraft:flat` 生成器改为 `layers: []`（纯虚空，无基岩/甲板/湖泊/特征），生物群系、固定正午、橙红天空与 `dimension_type` 不变。
- **浮空站台**（`SolarStation.ensureStation`，代码生成而非 NBT 模板）：
  - y=64 甲板 15×15（`HALF = 7`）：`|dx|<=1 && |dz|<=1` 的中心 3×3 为硬化玻璃（`hardened_glass`），其余为日冕合金块；
  - y=65 围边：四边除正中 3 格开口外各 12 块日冕合金（共 44 块）；
  - 四角 (±7, 64, ±7) 立柱各 3 格高（y=65..67，共 12 块）；
  - 用静态 `stationBuilt` 标记 + 中心/立柱已有方块检测避免重复生成，停服 `clear()` 时重置。
- **着陆与救援**：
  - `ModServerEvents` 新增 `EntityJoinLevelEvent` 钩子：`ad_astra:lander` 着陆舱进入太阳空间站维度时调用 `ensureStation` 并把位置改到站台正上方 `(0.5, 原y, 0.5)`、清零速度（4 阶火箭降落后不再落到虚空里）；
  - `SolarStation.serverTick` 每 tick 对所有玩家调用 `rescuePlayer`：`y < 58`（`DECK_Y - 6`）时停止骑乘、传送回 `(0.5, 65, 0.5)`、重置摔落距离与速度；
  - 高温烫伤、高级宇航服判定、动作栏灼烧提示、每 10 tick 的外来方块融化规则全部保留不变（站台本身为日冕合金块/硬化玻璃，其中硬化玻璃属于 `ad_astra_dyson` 命名空间故不会被融化）。
- **验证（第二十六轮）**：`DevRound26Test` 50/50 通过：太阳空间站与轨道维度加载、行星 tier 4/温度 1000/无氧/orbit 正确；站台形状（225 块甲板、中心 3×3 玻璃、44 块围边、四边开口、4 根 3 格高立柱、站台外为空气）；重复调用不重建；着陆舱实体进入后被移到 (0.5, 700, 0.5)；y<58 的玩家被传送回站台顶；无防护实体受热掉血、全套下界合金套免疫；融化测试中 3 个外来方块消失而站台 0 块被融化；空间站接收模块成型成功；两条日冕合金配方已注册。
  `./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (9.184s)`）；临时测试类已删除；jar 内 130 个 class、无 `Dev*` 类、中英文各 255 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `39b225b66f976f815fcd673154500897b23f568ece4ceb5adfd9b9a04c2bc6c2`）。
  未验证：带显示器客户端的浮空站台/着陆舱降落实机画面与橙红天空渲染；旧存档中已加载过的太阳空间站区块可能残留上一轮的 y=0 甲板方块（新维度生成器已不再产生，建议清理旧区块或新建存档测试）。

## 第二十七轮（去掉云、移除防坠落、融化改为“必须坐落在日冕合金块上”、近景巨大太阳）

用户反馈四点：维度里还有云；防坠落太吃性能要去掉；融化规则应改为“不在日冕合金块上面的方块才融化”（不再只豁免本模组方块）；太阳空间站的太阳应该看起来就在上空约 10 km，而不是很远。

- **去掉云 + 自定义天空**：新增客户端 `SolarStationEffects extends DimensionSpecialEffects`（经 `ClientDimensionEffects` 用 `RegisterDimensionSpecialEffectsEvent` 注册为 `ad_astra_dyson:solar_station`，`dimension_type/solar_station.json` 的 `effects` 改为该 ID）：
  - `renderClouds(...)` 返回 `true`（NeoForge 扩展约定 true = 已接管/跳过原版云），`getCloudHeight()` 返回 `NaN`，`renderSnowAndRain` / `tickRain` 也返回 `true` —— 维度内完全无云无降水（原来用 `minecraft:overworld` 特效所以有原版云）；
  - `getBrightnessDependentFogColor` 返回橙红高温雾霭色（1.0, 0.48, 0.30）× 亮度；
  - `renderSky(...)`：先执行 `setupFog.run()`，再以加色混合（`SRC_ALPHA, ONE`）绘制两层朝向相机的公告板：外层光晕 `solar_station_glow.png`（145 大小）与内层太阳盘 `solar_station_sun.png`（38 大小），世界方向 `(0.22, 0.92, 0.32)`（仰角约 67°，几乎就在头顶），角直径约 42°，视觉上像空间站就在太阳上空约 10 km；两张 512×512 贴图用纯 Python（zlib/struct）生成。
- **移除防坠落**：删除 `SolarStation.rescuePlayer`、`RESCUE_BELOW_Y` 常量以及 `serverTick` 中每 tick 的玩家传送循环；掉入虚空不再被拉回站台（着陆舱仍由 `onEntityJoin` 移到站台正上方，高温提示与融化扫描保留）。
- **融化规则改为“必须坐落在日冕合金块上”**：
  - 删除 `isHeatResistant`（不再按命名空间豁免本模组方块）；新增 `isSolarAlloy` 与 `isOnSolarAlloy(Level, BlockPos)`：日冕合金块自身永不融化；其他方块仅当从其下方起沿竖直方向是一串连续非空气方块、且最终连到日冕合金块时才不融化（`isConnectedBelow` 逐格向下，遇到空气即断开）。
  - `meltForeignBlocks` 改为按 (x,z) 列自下而上扫描：维护 `anchored` 状态（合金块置 true，空气置 false，非合金方块在 `anchored==false` 时融化），每列起始锚定状态由 `isConnectedBelow(x, minY-1, z)` 求得；仍限制每次最多融化 48 块、火焰/浓烟粒子、熄灭音效、容器掉落内容物与 40 tick 节流提示。
  - 站台甲板中心 3×3 硬化玻璃核心去掉，整层 15×15 全部为日冕合金块（否则玻璃下方是虚空会被融化）；围边、立柱仍为合金。
  - 语言更新：`jei.ad_astra_dyson.info.solar_alloy_block` 与 `message.ad_astra_dyson.solar_station.melt` 改为说明“只有日冕合金块本身及坐落在合金块上的建筑不会融化，悬空或放在其他方块上的方块都会融化”（中英文各 255 键不变）。
- **验证（第二十七轮）**：`DevRound27Test` 38/38 通过：维度 `effectsLocation()` 为 `ad_astra_dyson:solar_station`；15×15 甲板 225 块全部为日冕合金且无玻璃核心、围边开口与立柱正常、站台外仍为虚空；`rescuePlayer` 方法已不存在且 y=30 的玩家调用 `serverTick` 后不会被传送；着陆舱仍被移到站台正上方；融化测试：甲板上直接放石头 / 石头上再叠石头 / 甲板上放本模组切割机均存活，悬空石头、悬空本模组切割机、悬空箱子（内容物钻石掉落）被融，第二次扫描融 0 块；远处“合金底座 + 石头 + 泥土链”存活，旁边悬空泥土、其上的箱子、空气间隙上方的泥土被融（共 3 块）；高级宇航服判定与 Ad Astra 温度 API 实测（无防护掉血、全套下界合金不掉血）不变；空间站接收模块仍可成型。
  `./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (8.878s)`）；临时测试类已删除；jar 内 132 个 class（新增 `SolarStationEffects`、`ClientDimensionEffects`）、无 `Dev*` 类、中英文各 255 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `8577ff98a2ea9329864b35cad847232cacb0395f1e749acdb18978b493911ecf`）。
  未验证：带显示器客户端中无云天空、巨大太阳/光晕的实际画面与混合效果（`renderSky` 为客户端渲染，服务端自检只能确认效果注册与维度绑定）；旧存档中已生成的玻璃核心会按新规则被融化，属于预期。

## 第二十八轮（传送带碰撞箱与模型一致 + 太阳环发射火箭燃料消耗）

用户确认客户端画面无误后，要求完成剩余两项：传送带碰撞箱、太阳环发射燃料消耗。

- **传送带碰撞箱（`HeavyRailBlock`）**：
  - 原来碰撞/轮廓箱只有方块本体 1×1×0.3125；现在按模型（沿行进方向 1 格长、垂直方向横跨 3 格、带面高 4/16）给出两个朝向形状：
    `facing=north/south` 为 x∈[-1,2]、z∈[0,1]、y∈[0,0.25]；`facing=east/west` 为 z∈[-1,2]、x∈[0,1]、y∈[0,0.25]。
  - `getShape` 与 `getCollisionShape` 均返回同一旋转形状（选择轮廓、碰撞、落地高度都与视觉一致；原版 `BlockCollisions` 会把实体 AABB 外扩 1 格收集方块，越出本格的形状正常生效）。
  - 说明：`Shapes.or` 会裁掉越界部分，因此碰撞箱用单个越界 `Shapes.box` 表达（不含外缘 1px 钢轨凸起，站上去高度为带面 0.25，与 `PayloadRouting.RAIL_TOP` 一致）。
- **太阳环发射燃料消耗（发射矩阵）**：
  - `Config.RING_FRAME_LAUNCH_FUEL`（`ringLaunchFuelPerFrame`）默认值由 0 改为 250 mB，注释改为“每个部署的载荷模块（框架或太阳帆）消耗的火箭燃料，0 关闭”。
  - `ControllerBlockEntity` 为 `LAUNCH_MATRIX` 也创建 8000 mB 火箭燃料罐（只接受 `rocket_fuel`）；`tickLaunchMatrix` 每 tick 把结构内 `FLUID_INPUT` 接口仓中的火箭燃料抽入内部罐；NBT 存读将 `Fuel` 与燃料塔的 H2/O2 分开处理，发射矩阵燃料可持久化。
  - `canAcceptPayload` 在能量之外要求 `hasLaunchFuel()`；`acceptPayload` 先确认戴森环能接收，再扣 2000 FE 与配置的燃料（燃料不足时拒绝且不扣能量/燃料/不部署）。
  - `MultiblockBlueprint` 的 `LAUNCH_MATRIX` 固定槽位在正面底部左 (-1,0,0) 增加 `FLUID_INPUT`（能量流体输入仓），正面底部右仍是 `ENERGY_INPUT`；校验仍只强制要求能量输入仓与轨道对接口，旧存档已有的矩阵结构不会失效，补一个流体输入仓即可供油。
  - 提示与界面：新增 `message.ad_astra_dyson.launch.no_fuel`（燃料不足时动作栏显示需要/当前 mB）；`PayloadModuleEntity.hintStuck` 在载荷卡在已成型发射矩阵前时按原因依次提示“太阳环无法接收 / 能量不足 / 火箭燃料不足”（启用原有未使用的 `launch.rejected`、`launch.no_energy` 键）；发射矩阵控制器界面把原进度条位置改为橙色火箭燃料条（`GuiRenderHelper.drawBar`），进度文字行显示“火箭燃料 x / y mB”（配置为 0 时显示“燃料消耗已禁用”），悬停显示流体信息。
  - JEI/EMI 信息与端口说明更新为“正面底部左：能量流体输入仓（火箭燃料）；正面底部右：能量输入仓”，并写明每模块 2000 FE + 250 mB（可配置）；中英文各 258 键。
- **验证（第二十八轮）**：`DevRound28Test` 49/49 通过：四个朝向的传送带碰撞箱均为“行进方向 1 格厚、垂直方向 3 格宽（-1..2）、高 0.25、单个板形”，轮廓箱与碰撞箱一致；发射矩阵蓝图含 1 个流体输入仓并能成型；初始无燃料时拒收框架、不扣 FE、不改变太阳环；流体输入仓加入 4000 mB 火箭燃料后 `serverTick` 将其抽入内部罐；部署 1 个框架消耗 2000 FE 与 250 mB（4000→3750）且环进度 +1；框架未完成时太阳帆被拒且不扣燃料；燃料仅剩 100 mB 时拒收且不扣能量/燃料；燃料罐 NBT 存读还原为 1000 mB。
  `./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (8.163s)`）；临时测试类已删除；jar 内 132 个 class、无 `Dev*` 类、中英文各 258 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `df1e55747c9e7c3bc024c6f270194d0fde75807f01ff723d4cac2eae444e45b7`）。
  未验证：带显示器客户端中踩上传送带 3 格宽碰撞箱的行走手感、发射矩阵 GUI 燃料条与燃料不足动作栏提示的实际画面（仅服务端逻辑与编译验证）；服务端测试环境重新生成了默认配置（`ringLaunchFuelPerFrame = 250`），旧实例的 `ad_astra_dyson-common.toml` 若已写入 0 需手动改为 250 或删除配置让默认值生效。

## 第二十九轮（修复创造标签缺少运载火箭与破碎锤）

用户反馈创造模式物品栏里找不到“运载火箭”。原因：`ModRegistry` 中 `CRUSHER_HAMMER` 与 `LAUNCH_VEHICLE` 通过 `ITEMS.registerItem` 直接注册，而 `simpleItem()` 才会自动加入 `CREATIVE_ITEMS`；`static` 块里只手动补了投影工具、创造放置器、载荷拆解器，漏了这两个，因此它们虽已注册但不在本模组创造标签页中。

- **修复**：`ModRegistry` 静态块补上 `CREATIVE_ITEMS.add(CRUSHER_HAMMER::get)` 与 `CREATIVE_ITEMS.add(LAUNCH_VEHICLE::get)`；`ModCreativeTabs` 已有对 `LAUNCH_VEHICLE` 的特殊处理，创造标签里的运载火箭自带满燃料（4000 mB，`ModComponents.ROCKET_FUEL`）。
- **验证**：`DevRound29Test` 6/6 通过：`ad_astra_dyson:main` 创造标签可构建，恰好包含 1 个运载火箭且燃料为 4000 mB，包含破碎锤、投影工具、载荷拆解器；标签总条目 94（87 个创造条目 + 7 个桶，与 README 统计一致）。`./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (8.917s)`）；临时测试类已删除；jar 内 132 个 class、无 `Dev*` 类。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `fc61ac060ff36bdd6b15c945a8a95466826adf37066c61deb24f64ca75267442`）。

## 第三十轮（替换破碎锤贴图 + 重绘运载火箭物品贴图）

用户提供了新的破碎锤贴图，并要求重绘运载火箭物品贴图（参考原版风格）。

- **破碎锤（`textures/item/crusher_hammer.png`）**：直接替换为用户提供的 16×16 RGBA 贴图（315 字节，金黄色手柄 + 灰色锤头）；物品模型 `minecraft:item/generated` 无需改动。
- **运载火箭（`textures/item/launch_vehicle.png`）**：参考原版 `minecraft:textures/item/firework_rocket.png` 的像素画风格（宽鼻锥帽 + 细长机身、少量饱和色、用同色系深色做边缘阴影而非纯黑描边）重绘为 16×16 RGBA（195 字节），用纯 Python（`struct`/`zlib`）生成：
  - 红色鼻锥（第 1–4 行，2→4→6 像素逐级加宽，高光在左侧第 7 列）；
  - 银白细机身（第 5–11 行，4 像素宽 `d W w d` 四阶明暗），第 6 行为青色环带、第 9 行为红色环带；
  - 两侧红色后掠尾翼（第 10–13 行，外缘深红、内侧主红，左右对称）；
  - 深灰喷口（第 12–13 行，4 像素宽）与橙黄尾焰（第 14–15 行，外橙内黄）；
  - 配色共 16 色（红 3、银灰 4、青 3、喷口 2、尾焰 3、高光复用），透明背景，无新增/删除资源文件（贴图总数不变）。
- **验证（第三十轮）**：`./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (8.161s)`）；jar 内 `crusher_hammer.png` 315 字节、`launch_vehicle.png` 195 字节，均为 16×16 RGBA；jar 内 132 个 class、无 `Dev*` 类、中英文各 258 键；临时脚本仅放在 `build/tmp/`，未进入 jar。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `e7d7db7a706d1e7aee544c64f33a74caba8252a928a991a075e7713f3204174a`）。
  未验证：带显示器客户端中两张物品贴图在物品栏/手持状态下的实际观感（仅像素级放大预览确认）。

## 第三十一轮（新增运载火箭发射台多方块结构）

用户反馈创造模式物品栏里有运载火箭，却没有任何用于发射它的多方块结构（此前 `RocketItem.use` 是在主世界右键空气直接发射）。本轮新增第 10 个多方块结构「运载火箭发射台」。

- **新结构 `LAUNCH_PAD`（`launch_pad_controller`，5×5×5，W×H×D）**：
  - 底层 25 格全部铺满：控制器位于底面正面正中（局部 0,0,0），其余 22 格为 `rocket_docking_pad`，正面底部左右各 1 个固定接口仓（左 = 物品输入仓、右 = 物品输出仓）。
  - 内部地板（y=1）固定 9 个必需部件：4 `cargo_transfer_arm`、1 `fuel_quick_docking_valve`、4 `launch_focusing_ring`；其余壳层为 `special_steel_frame` / `hardened_glass`。
  - 正面固定接口仓（`MultiblockBlueprint.fixedSlots`）：`(-1,0,0)` 物品输入、`(1,0,0)` 物品输出、`(0,1,0)` 能量输入、`(0,2,0)` 能量流体输入；蓝图总数 107 块（25 地板 + 9 内部部件 + 73 壳层，含 4 接口仓）。
  - 已接入：`MultiblockType`（第 10 个，`Kind.LAUNCH_PAD`）、`ModRegistry.LAUNCH_PAD_CONTROLLER`、`ModBlockEntities.CONTROLLER`、控制器方块/物品模型与贴图（`launch_pad_controller.png`，红橙火箭徽标）、掉落表、合成配方（`LPL/VEV/SCS`）、镐标签、投影仪列表（自动列出 10 个结构）、JEI/EMI 结构分类与信息页。
- **发射流程**（`ControllerBlockEntity.tickLaunchPad`）：
  - 每 tick 先尝试从能量输入仓抽 2000 FE 入控制器缓冲，再从能量流体输入仓把 `ROCKET_FUEL` 抽入控制器自带的 8000 mB 燃料罐（仅发射台与发射矩阵使用该罐）。
  - 火箭槽空时自动从物品输入仓取出 1 个 `LAUNCH_VEHICLE`；若停放火箭的燃料低于 `Config.ROCKET_FUEL_CAPACITY`（4000 mB）且罐内有燃料，自动补满。
  - 空闲时若“有火箭 + 燃料足够本次货物 + 能量 ≥ 2000 FE + `SpaceStationHelper.check` 返回 OK”，则开始 100 tick 倒计时（`progress` 从 1 到 `maxProgress`）；倒计时中若火箭被取走或 cargo 归零则中止复位。
  - 倒计时结束时再次校验能量与 `check`，通过则调用 `SpaceStationHelper.launch`：货物入队到太阳空间站的第一个成型空间站接收模块、按个扣火箭燃料（框架 1000 mB/个、帆 500 mB/个）、cargo 归零；同时扣 2000 FE、播放 `FIREWORK_ROCKET_LAUNCH` 音效与烟雾/火焰/烟花粒子，并向 48 格内玩家提示发射结果。
  - 失败原因（`SpaceStationHelper.LaunchResult`：`NO_CARGO`/`WRONG_DIMENSION`/`NO_STATION`/`NO_FUEL`/`NO_RECEIVER`）通过 `AUX5` 状态码送到界面显示，并在倒计时不启动时给出对应文案。
- **运载火箭改为必须用发射台发射**：`RocketItem.use` 不再直接发射，右键空气只提示“需要放入运载火箭发射台”；放入方式三种：右键发射台控制器（槽空时消耗手持 1 个，满时提示已满）、控制器界面右侧载荷槽（仅接受 `LAUNCH_VEHICLE`）、或投入正面物品输入仓由发射台自动吸取。
- **界面（`ControllerScreen`）**：`LAUNCH_PAD` 显示火箭状态行（空/已装载 + 货物类型与数量 + 当前燃料/4000 mB + 所需燃料）、倒计时进度（`progress/maxProgress`）与 7 种状态（就绪、无货物、维度不符、无空间站、燃料不足（当前/所需 mB）、无接收模块、空闲）；进度条仅在倒计时中显示悬停提示。
- **数据与掉落**：火箭槽 NBT 存读（`"Rocket"`）、`onControllerRemoved` 掉落火箭、`canAcceptPayload` 为 false（发射台不接受传送带载荷实体）、`getPayloadHandler` 返回火箭槽。
- **验证（第三十一轮）**：临时自检 `DevRound31Test` **69/69 通过**（类型/尺寸/控制器注册、蓝图 107 块与各部件计数、底层铺满、4 接口仓、10 个结构配方与信息页、实际搭建成型/拆一块失败/恢复再成型、正面四个固定接口仓类型、右键存入与已满提示、GUI 5 项 AUX 数值、无能量不倒计时、倒计时 100 tick 中途不发射、发射后扣 1000 mB 与 2000 FE 并清 cargo、接收模块收到框架模块、太阳帆 cargo=-2 扣 1000 mB 并分两次收到 2 个帆、流体仓补燃料 2000 mB、燃料不足状态 NO_FUEL 且不倒计时、输入仓自动吸取火箭、控制器罐 1500 mB 存读与 NBT 恢复、右键空气 FAIL 且不消耗、拆控制器掉落火箭）。`./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (8.028s)`）；自检类已删除；jar 内 134 个 class、无 `Dev*` 类，含 `launch_pad_controller` 的 blockstate/模型/贴图/掉落表/配方；中英文各 277 键；资源 591 个 JSON（86 配方、58 掉落表、355 模型）、144 张 PNG。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `0b974e8e6cc76971222254a9798a8624d932144124a19d27f539a3865e754773`）。
  未验证：带显示器客户端中发射台控制器贴图、界面状态文案与倒计时、发射音效与粒子的实际画面（仅服务端逻辑、自检与像素级贴图预览确认）。

## 第三十二轮（发射台集成载荷输入：把载荷装入运载火箭并自动发射）

用户澄清上一轮理解偏差：要的不是只能发射已装好货的火箭，而是**能把载荷输入到运载火箭里、并集合发射功能**的多方块结构（之前发射台明确不接受传送带载荷模块实体）。

- **结构改造（仍为 5×5×5，蓝图总数 107 块不变）**：背面底部新增 3×3 轨道对接口（9 块 `orbital_docking_port_module`，`MultiblockBlueprint.fixedSlots` 调用 `addPorts(slots, 9, depth)`）；底层 25 格改为 19 块 `rocket_docking_pad` + 控制器 + 正面底部左物品输入仓/右物品输出仓 + 背面底部 3 格轨道对接口（仍整层铺满）；`MultiblockType.LAUNCH_PAD` 的 `requiredCounts` 改为 `rocket_docking_pad 19 + orbital_docking_port_module 9`，`requiredHatches` 增加 `ORBITAL_DOCKING_PORT`。
- **自动装货**：
  - `PayloadRouting.isConsumer` 加入 `LAUNCH_PAD`：传送带上的载荷模块实体（框架/太阳帆）经背面 3×3 接口自动路由到发射台。
  - `ControllerBlockEntity.canAcceptPayload` / `acceptPayload` 支持 `LAUNCH_PAD`：只有已成型且停放着运载火箭、且货舱可装该模块（框架：cargo==0；太阳帆：cargo<=0 且未满 6）时才接受；接受后直接修改停放火箭的 `ROCKET_CARGO` 组件（框架 +1、太阳帆 -1），不混装。
  - 新增 `canLoadIntoRocket(ItemStack)` 与 `onLaunchPadCargoLoaded()`：每装入 1 个载荷把倒计时重置为 1/100，保证陆续到达的多个太阳帆都能赶上同一班。
  - `tickLaunchPad` 新增 2b 步：从正面物品输入仓把载荷模块物品自动装入停放火箭（无火箭时留在仓内等待）；`onPlayerUseItem` 新增手持载荷模块右键控制器直接装入（无火箭/已满时给出提示），原有“火箭右键载荷实体”装载方式保留。
  - `PayloadModuleEntity.hintStuck`：载荷停在发射台接口前时按原因提示“发射台上没有运载火箭”或“运载火箭载荷已满”（新增语言键 `message.ad_astra_dyson.launch_pad.no_rocket`）。
- **语言**：中英文各 278 键；重写 `jei.ad_astra_dyson.info.launch_pad_controller`、`jei.ad_astra_dyson.structure.ports.launch_pad`、`jei.ad_astra_dyson.info.launch_vehicle`、`tooltip.ad_astra_dyson.rocket_usage`、`message.ad_astra_dyson.rocket.need_launch_pad`。
- **验证（第三十二轮）**：临时自检 `DevRound32Test` **76/76 通过**（蓝图 107 块 / 19 缓冲垫 / 9 轨道对接口 / 底层 25 格铺满 / 背面 3×3；成型与 9 个端口索引；`isConsumer`；无火箭不接受载荷；右键放火箭；框架 1 个、太阳帆 6 个逐个装入与超限/混装拒绝；传送带载荷实体经背面接口被吸收并写入 cargo；已满或无火箭时实体不被吸收；输入仓模块物品自动装入、与火箭同 tick 取出并装入；手持模块右键控制器装入/无火箭不消耗；GUI AUX 数值与状态；无能量不倒计时；装入第 2 个载荷重置倒计时；2 帆发射扣 1000 mB + 2000 FE 并分两次送达接收模块；框架发射扣 1000 mB + 2000 FE 并送达；燃料不足状态与流体仓补燃料；NBT 存读火箭 cargo/燃料；拆背面接口破坏结构、恢复后重新成型；拆控制器掉落火箭）。`./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (7.845s)`）；自检类已删除；jar 内 134 个 class、无 `Dev*` 类；中英文各 278 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `a8cbd8737d8f2e92cd115bb384949e77b5ab46c3c53e248b73b5176baba46d5b`）。
  未验证：带显示器客户端中发射台界面（载荷/燃料/倒计时/状态文案）、背面轨道对接口外观、载荷实体经接口被吸收的视觉表现与发射音效粒子画面（仅服务端逻辑、自检与蓝图数据验证）。

## 第三十三轮（火箭相关多方块改为开放式无顶盖，修复空间站接收模块屋顶被烈日融化）

用户反馈：建在太阳空间站的接收模块多方块有屋顶，屋顶悬空在镂空内部上方，烈日融化判定（`SolarStation.isConnectedBelow` 沿竖直方向连续方块链向下找日冕合金块，遇空气即断）检测不到它与日冕合金甲板连通，导致屋顶被烧毁；要求直接把接收模块改成开放式（它本来就要发射/着陆火箭），其他类似（火箭发射/装配）的多方块也改成开放式，但**不是全部结构**，也不新增“顶部开放”属性。

- **改法（不新增类型字段，直接在蓝图与验证逻辑中处理）**：`MultiblockBlueprint.openTop(MultiblockType)` 返回 true 的仅有 4 个火箭相关结构：`LAUNCH_PAD`、`LAUNCH_MATRIX`、`ADVANCED_ENGINEER_ASSEMBLY_TABLE`、`SPACE_STATION_RECEIVER`；其余 6 个结构（框架组装机、太阳帆组装机、燃料合成塔、拆解机、激光接收器、转台）保持原样。
  - `MultiblockBlueprint.build`：这 4 个结构跳过 `ly == height - 1` 整层，蓝图与投影不再包含屋顶方块。
  - `MultiblockValidator.validate`：这 4 个结构跳过最顶层校验（旧存档残留的屋顶方块被忽略，结构不会因此失效；在太阳空间站上这些悬空屋顶会被烈日自然融化）。
  - `IntegrationContent.structureRequirements`：开放式结构的需求页追加一行“顶部开放：没有顶盖，最顶层整层留空”（新增语言键 `jei.ad_astra_dyson.structure.open_top`）。
- **蓝图方块数变化**：运载火箭发射台 107 → 82；发射矩阵 156 → 116；高级工程师装配台 224 → 175；空间站接收模块 221 → 172（各减少最顶层 25/40/49/49 块外壳）。
- **语言**：中英文各 279 键；4 个结构的信息页说明补充“顶部开放、无顶盖”，空间站接收模块信息页补充“建在日冕合金甲板上时让底部直接贴住甲板，顶部开放后整座结构与甲板连通，不会被烈日融化”。
- **验证（第三十三轮）**：临时自检 `DevRound33Test` **30/30 通过**（4 个结构为开放式、其余 6 个仍封闭；4 个开放式蓝图最顶层无方块且数量为 82/116/175/172，框架组装机蓝图仍有屋顶；主世界搭建发射台无顶盖成型、顶层全空气、9 个轨道对接口仍在；在顶层放满旧式屋顶方块仍保持成型、清空后仍成型；框架组装机拆掉一块屋顶仍会失效；太阳空间站日冕合金甲板上搭建接收模块无顶盖成型、顶层全空气、蓝图每一块 `isOnSolarAlloy` 均为 true、`meltForeignBlocks` 融化为 0 且结构保持成型；手动放一块悬空屋顶时 `isOnSolarAlloy` 为 false 且会被烈日融化，复现旧 bug）。`./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (7.805s)`）；自检类已删除；jar 内 134 个 class、无 `Dev*` 类；中英文各 279 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `c423935dc7dc5e049950f26956fbfcc1e3858fe92fa77974ae16e4603b465103`）。
  未验证：带显示器客户端中无顶盖结构的外观、投影预览与 JEI“顶部开放”文案（仅服务端逻辑、自检与蓝图数据验证）。

## 第三十四轮（空间站接收模块增加能量输入仓 + 日冕合金保护规则改为“只要在其上方就安全”）

用户两个问题/要求：① 空间站接收模块为什么没有能源输入口；② 把太阳空间站日冕合金块的保护规则改成“只要方块放置在日冕合金块上方就没事，无论距离多远”。

- **空间站接收模块能量输入仓**：此前该结构按纯被动接收设计，发射模块不消耗 FE，因此 `requiredHatches` 只有物品输入/输出仓与轨道对接口，没有能量输入仓（界面能量条也就一直为 0）。本轮在正面第 2 层中部新增固定能量输入仓（`MultiblockBlueprint.fixedSlots`：`(0,1,0)` `ENERGY_INPUT`；`MultiblockType.SPACE_STATION_RECEIVER.requiredHatches` 增加 `ENERGY_INPUT`），并在 `tickStationReceiver` 开头调用 `pullEnergy()`，把能量输入仓的 FE 抽入控制器缓冲供界面能量条显示。接收模块仍为被动接收，不强制消耗 FE（避免旧存档/无供电空间站失效）。蓝图总数仍为 172 块（新增 1 个接口仓、少 1 块外壳）。
- **烈日融化规则**：`SolarStation.isConnectedBelow`（沿竖直方向连续方块链、遇空气即断）替换为 `hasSolarAlloyBelow`：从方块正下方一直扫描到世界底部，**只要同一竖直列下方任意位置存在日冕合金块就判定为受保护**，中间有多少空气、距离多远都不影响；日冕合金块自身仍受保护；正下方同一竖直列没有日冕合金块的方块仍会被烈日融化。`meltForeignBlocks` 的逐列锚定同步改为“见过合金块之后该列上方全部受保护”，空气不再重置锚定。
- **语言**：中英文各 279 键（键数不变，重写 `jei.ad_astra_dyson.info.solar_alloy_block`、`message.ad_astra_dyson.solar_station.melt`、`jei.ad_astra_dyson.info.space_station_receiving_module_controller`、`jei.ad_astra_dyson.structure.ports.space_station_receiver`）。
- **验证（第三十四轮）**：临时自检 `DevRound34Test` **25/25 通过**（接收模块蓝图 172 块且含 1 个能量输入仓、9 个轨道对接口与物品仓不变、`requiredHatches` 含 `ENERGY_INPUT`；日冕合金甲板上搭建成型、正面第 2 层中部为能量输入仓、向仓内充 5000 FE 后 `serverTick` 抽入控制器缓冲 5000；仍可接收火箭送来的框架模块；新融化规则：合金块上方 16 格/40 格隔空气的石头 `isOnSolarAlloy` 为 true，合金块下方的石头与无合金列石头为 false，融化扫描只融掉这 2 块、上方远处石头与合金块保留；甲板列上方 30 格石头受保护且扫描融化 0；接收模块每一块都受保护、融化扫描为 0 且结构保持成型）。`./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (8.502s)`）；自检类已删除；jar 内 134 个 class、无 `Dev*` 类；中英文各 279 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `f3bfa0ae4a79d8d1a4d6a3a0eb60b5d883c3f997b1f66188dba868a1faa4aa94`）。
  未验证：带显示器客户端中接收模块界面能量条与更新后的 JEI/提示文案（仅服务端逻辑、自检与语言文件校验）。

## 第三十五轮（发射台与空间站接收模块所在区块自动强加载，修复跨维度时无法发射/接收）

用户反馈：人在太阳空间站维度时，主世界已装好货、准备发射的运载火箭发射台一直显示“等待空间站接收模块”，不会发射也不会被接收。原因：控制器是方块实体 tick 逻辑，玩家离开维度后区块卸载，主世界发射台不再 tick；同时主世界与太阳空间站分处两个维度，发射台校验 `SpaceStationHelper.check → findStationReceiver` 依赖接收模块已加载并登记到索引，玩家在主世界时接收模块区块卸载同样查不到（反之亦然）。

- **修复**：`ControllerBlockEntity` 为已成型并加载过的 `LAUNCH_PAD` 与 `STATION_RECEIVER` 调用 `ServerLevel.setChunkForced(chunkX, chunkZ, true)` 强加载自身所在区块，使其在没有玩家附近/玩家在另一维度时仍保持实体 tick：
  - `updateChunkForce(ServerLevel)`：在 `validate()` 中随成型状态同步，按维度+区块引用计数（`FORCED_CHUNKS`），同一区块多个控制器只在计数 0↔1 时真正 `setChunkForced`，避免重复/提前释放；结构破坏或控制器被拆除（`onControllerRemoved`）时释放引用。`setRemoved`（区块卸载/停服）不释放，强加载标记由原版 `ForcedChunksSavedData` 按维度持久化，重启后区块加载、控制器重新校验时再次登记。
  - 效果：人在太阳空间站时，主世界发射台区块保持加载并自动倒计时发射；人在主世界时，太阳空间站接收模块区块保持加载、保持索引登记并继续接收货物/经对接口出料。
- **验证（第三十五轮）**：临时自检 `DevRound35Test` **22/22 通过**，其中包含真实服务端 tick（无任何玩家在线、结构放在远离出生点的区块 (12,12)）：
  - 搭建前远处区块未被强加载/非实体 tick；搭建成型后进入 `getForcedChunks()`；同区块两座发射台引用计数正确（拆一座仍强加载，全拆才释放）。
  - 太阳空间站远处接收模块成型后同样强加载；`SpaceStationHelper.check` 跨维度返回 OK。
  - 不手动调用任何 tick：服务端自然 tick 102 后，主世界远处发射台自动完成 100 tick 倒计时并发射（货物清空、燃料 4000→3000、电量 10000→8000），太阳空间站接收模块自动收到框架模块；两处区块 `isPositionEntityTicking` 均为 true。
  - 拆掉接收模块背面接口后结构失效并释放强加载；恢复接口并重新校验后再次成型并重新强加载。
  `./gradlew build --offline` 成功；带前置 `runServer` 冒烟 0 ERROR（`Done (9.945s)`）；自检类已删除；jar 内 134 个 class、无 `Dev*` 类；中英文各 279 键。
  产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`
  （sha256 `a2ceccb3a14b4e95a6f85cc178267ecc41df8014a54b996352da0524384cb72d`）。
  说明：旧存档更新后，发射台/接收模块需要各加载一次（玩家靠近或进入对应维度）才会登记强加载；之后离开维度也会持续运行。
  未验证：带显示器客户端中跨维度发射的实际画面（仅服务端真实 tick 自检验证）。

## 第三十六轮（修复激光接收器效率恒 0/不接收，新增戴森环天空渲染与进度同步）

用户反馈：① 戴森环已完成一环（激光接收器 GUI 显示“效率 0% · 总发电 4096 FE/t”“待机”“FE 0/200k”），但主世界放置的激光接收器不接收；② 完善视觉：每发射一个框架/帆就渲染一个，在太阳空间站能看到太阳上出现明确结构，回到主世界看太阳也能看到，全部发射完自动合并为一个环以减少卡顿，主世界看太阳也是一个环。

- **根因（接收器不接收）**：`DysonRingData.receiverEfficiency` 用 `level.canSeeSky(pos.above(2))` 判断露天，而激光接收器是封闭 3×3×3 结构、控制器位于底层，`pos.above(2)` 正是结构自身的屋顶方块（1.21.1 的 `canSeeSky` 判定该位置天空光是否为 15），因此成型后永远被判“遮挡 0%”。此外原实现把预算直接送进输出仓/邻居，控制器 200000 FE 内部缓冲从不参与，界面 FE 条恒为 0、进度行恒为“待机”，即使发电也看不出来。
- **修复**：
  - `DysonRingData.receiverEfficiency` 露天探测改为 `pos.above(3)`（屋顶上方一格）；结构自身屋顶不再遮挡，另在其上盖方块仍为遮挡 0%。
  - `ControllerBlockEntity.tickLaserReceiver`：每 tick 先按 `min(cap, 剩余缓冲)` 向太阳环申请预算（缓冲满则不申请，不浪费总发电），充入内部 200000 FE 缓冲，再从缓冲推送至正面 `ENERGY_OUTPUT` 仓与相邻可接收方块；界面 FE 条可见（输出受阻时储能，恢复后一次送出）。
  - `ControllerScreen` 激光接收器进度行：效率 >0 显示“发电中 X FE/t”（新语言键 `gui.ad_astra_dyson.laser.generating`，中英文各 +1，共 280 键），效率 0 显示“待机”。
- **戴森环视觉与同步**：
  - `DysonRingData` 增加 `revision`（每次成功部署框架/帆 +1）；新 `SyncDysonRingPayload`（4 阶段 frames/sails VarInt + 完成位掩码）在 `ModNetwork` 注册；新 `DysonRingSync` 在 `ModServerEvents` 每 tick 检查 revision 变化即向所有玩家广播，玩家登录/切换维度时补发，停服重置；客户端 `ClientPayloadHandler.handleDysonRing → ClientDysonRingState`，登出世界时清空。
  - 新 `DysonRingSkyRenderer`：与太阳公告板同一局部坐标系（距离 100）围绕太阳绘制 4 条环（半径 1.18/1.40/1.62/1.84 × 太阳半径，倾角 48/62/40/70°，滚转 24/-42/68/-14°，缓慢自转）：未完成的环按已部署数量逐段绘制框架（钢带贴图）与太阳帆（青色半透明膜贴图）并留分段缝隙；完成的环（`complete` 位）自动合并为一条连续环带网格（96 段四边形、单次绘制，`dyson_ring.png` 含内外帆带 + 中间钢带）；同一层所有零散段也合并为一次绘制（帆、框架各至多 1 次），四环全完成时仅 4 次绘制。
  - `SolarStationEffects.renderSky` 在太阳与光晕之后调用渲染器（空间站固定太阳方向 `SUN_DIR`）；新 `ClientSkyEvents` 监听 `RenderLevelStageEvent.AFTER_SKY`，仅主世界：按 `timeOfDay` 计算原版太阳方向 `(-sin, cos, 0)`、太阳半径 30 调用同一渲染器，绘制后恢复原版 `renderSky` 结束时的混合/深度/颜色状态；登出清空客户端缓存。
  - 三张环境贴图 `dyson_frame.png`（16×16）、`dyson_sail.png`（16×16）、`dyson_ring.png`（64×16）由 `tools/gen_dyson_sky.py`（纯 Python `struct/zlib` 写 PNG）生成。
- **验证（第三十六轮）**：临时自检 `DevRound36Test` 基于真实服务端 tick 分阶段运行，**35/35 通过**（连跑两次稳定）：
  - 出生点附近 y=200 按蓝图搭建激光接收器并强制加载区块，20 tick 后成型；确认 `above(2)` 为实体方块、`above(3)` 为空气；旧探测 `canSeeSky(above(2))` 为 false、新探测 `canSeeSky(above(3))` 为 true；晴天 100%、夜晚 0%、雨天 10%、恢复晴天 100%；屋顶上方放石头后 0%、移除后恢复 100%。
  - `acceptPayload` 部署满 64 框架 + 128 帆 → 环 1 完成、当前环 2、总发电 4096 FE/t、revision 增量 = 192。
  - 真实 tick 10 tick 内能量输出仓恰好增加 40960 FE（4096 FE/t）；输出仓填满后控制器内部缓冲按 4096 FE/t 累积（3 tick = 12288）；腾空输出仓后下一 tick 缓冲全部送出（12288 + 4096）。
  - `SyncDysonRingPayload` 编解码往返一致；`DysonRingSync.tick` 无玩家时安全；`ClientDysonRingState` + `DysonRingSkyRenderer` 几何统计：1 框架→1 段框架、64 框架 + 1 帆→64 + 1 段、环完成→96 段单环且零散段为 0、环 4 差 1 帆仍为 1023 段、四环全完成→4×96 段且零散段为 0、清空复位。
  - `./gradlew build --offline` 成功；带 4 个前置 `runServer` 冒烟 0 ERROR（`Done (8.920s)`）；自检类已删除；jar 内 140 个 class（新增 6 个）、无 `Dev*` 类；中英文各 280 键；3 张新环境贴图已打包。
  - 产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`（sha256 `b76660f83e8ce8c5b0d41f5c9ee2dcf4b7ffb2c64a0ebefac152982fb71c0cda`）。
  - 未验证：带显示器客户端中空间站/主世界的戴森环实际渲染画面与新的“发电中”界面行（仅编译、网络同步数据与几何统计验证）。

### 第三十七轮（戴森环带渲染错位修复与视觉定型）

- **渲染错位根因（JOML 验证）**：旧代码把 `new Matrix4f().lookAt(eye=0, center=dir*100, up)` 直接 `modelViewMatrix.mul(lookAt)` 后交给 `BufferUploader.drawWithShader`：
  1. JOML 的 `lookAt` 生成的是**世界→相机**的 view 矩阵，直接使用会把公告板放到 `lookAt*(0,0,-100)` 而不是 `dir*100`（空间站偏到地平线以下、主世界完全不可见）；修正为 `lookAt(...).invert()`；
  2. `BufferUploader.drawWithShader` 会再乘一次 `RenderSystem.getModelViewMatrix()`（=相机旋转），造成双重旋转；绘制前 `pushIdentityModelView()`（`pushMatrix + identity + applyModelViewMatrix`），`finally` 中 `popModelView` 还原；
  3. 基向量上方向取错（原按 `|dir.z|>0.99` 选 `(0,0,1)`，主世界太阳 `dir.z=0` 恒走 `(0,0,1)`），导致局部 +X 映射到屏幕竖直方向，带子被画成竖条；改为按 `|dir.y|>0.995` 才用 `(0,0,1)`，否则用世界 +Y，使局部 +X=屏幕右、+Y=屏幕上（与无滚转的相机一致，`modelViewMatrix * billboardPose ≈ I`）。
- **最终视觉样式**：戴森结构改为一条矩形带（不再绘制多条环/弧形面板/立体环）：
  - 贴在太阳正面的轨道球面上（球心=太阳中心，距离 100 的天空壳层），轨道半径 `1.30 × 太阳可视半径`（主世界 6.6 → 8.58，空间站 13.95 → 18.14），带子横跨整个太阳并略微超出日面边缘（“包住太阳”的外观）；
  - 只绘制朝向玩家的半圈（`c.z()>0`），背面半圈整段不画（此前按“太阳圆盘遮挡”裁剪会把背面半圈画在太阳边缘外侧、与正面半圈叠在一起，看起来是“本该被挡住的部分出现在正面”）；两端在 ±π 处按 `|sin a|/0.20` 收窄成收口，像绕到太阳后面；
  - 贴图沿轨道滚动：`u = (a - phase) * 5 / 2π`，`phase = time * 0.018`（约 17 s 一圈），带子上的甲板/接缝/等离子通道从太阳一侧边缘滚到另一侧消失再从另一侧出现；
  - 带子宽度 2×8°（约 0.36 × 太阳半径），倾角 `POLE_TILT=5°`（轻微 3D 弯曲）、滚转 `ROLL=-18°`（斜跨太阳）。
- **贴图**：`tools/gen_dyson_sky.py` 的 `make_ring()` 重写为“人造太阳机械带”：钢制上下导轨（深灰蓝 + 高光边）、两条青色等离子通道（(70,190,240)/(176,240,255)）、中间钢制甲板（每 8 px 一道暗缝 + 高光倒角、金色铆钉 (236,196,92)、甲板通风槽），全部不透明，保证在白色太阳上可见。
- **开发客户端实测（`runClient` + 临时 `-Ddyson.diag=ow` 自动转向太阳并截图）**：主世界太阳上可见一条斜跨太阳、两端略微超出日面并收窄的钢制带（`diag_ow.png`，854×480，太阳白核约 45 px、带子约 57×8 px），验证过程中定位并修复了两处仅靠编译无法发现的问题：
  1. 自检截图早于登录同步包到达（`synced=false`）→ 改为等待 `ClientDysonRingState.synced() && anyProgress()` 后再计时截图；
  2. 带子四边形两侧边用了同一个 `sinB`（退化零面积）→ 改为 `-sinW*t` 与 `+sinW*t`（期间用临时红色大四边形确认绘制管线与矩阵正常）。
- **清理与验证**：已移除 `ClientSkyEvents` 中的临时诊断代码（`dyson.diag`、自动截图/转向）与 `build.gradle` 的 `--quickPlaySingleplayer/TestWorld/-Ddyson.diag`，删除 `run/client` 下测试用 mods/存档/截图；`./gradlew build --offline` 成功；带 4 个前置的 `runServer` 冒烟 **0 ERROR**（`Done (9.326s)`）；jar 内 139 个 class、无 `Dev*` 类，`dyson_ring.png`（234 字节）已打包；产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`（sha256 `0419f82c26ba40a5a47e40bb5e63b55ff56656953b7f49c6c70af891bbc279e6`）。
- 未验证：空间站维度（`SolarStationEffects` 同一渲染器、太阳方向 `(0.22,0.92,0.32)`、半径 13.95）的实际画面未在开发客户端中目视确认；用户真实客户端中的画面需用户实测确认。

### 第三十七轮补充（空间站与主世界分用不同渲染方式）

- 用户反馈：空间站维度里太阳位置变了、戴森外观变得和主世界一样；要求两处渲染方式不同——空间站的太阳位置和戴森球外观恢复为之前（第三十六轮）的样子，主世界保持新的矩形带不变。
- 原因：本轮把 `billboardPose` 改成 `.invert()` 并统一用 `pushIdentityModelView()`，同时把空间站也切到了新的矩形带渲染器；而第三十六轮空间站的太阳公告板与 4 环渲染器都是用未取逆的 `lookAt` + 未压单位矩阵绘制的（太阳因此出现在视野正前方、4 条大环围绕太阳），所以视觉上“位置变了、样式也变了”。
- 处理：拆成两个渲染器：
  - 主世界：`DysonRingSkyRenderer`（本轮新的矩形带，`dyson_ring.png` 机械带贴图，已修复的矩阵与上方向），`ClientSkyEvents` 调用不变；
  - 空间站：新增 `StationDysonRenderer`（恢复第三十六轮的 4 条倾斜环代码：半径 1.18/1.40/1.62/1.84 × 太阳公告板半尺寸 38，倾角 48/62/40/70°，滚转 24/-42/68/-14°，慢速漂移；未完成环逐段绘制框架/太阳帆，完成环合并为 96 段环带；沿用第三十六轮的变换写法以保持太阳位置与旧画面一致），`SolarStationEffects` 恢复第三十六轮的 `drawBillboard`（`lookAt` 不取逆、不压单位矩阵）并在太阳/光晕之后调用 `StationDysonRenderer.render(modelViewMatrix, SUN_DIR, SUN_SIZE, ticks + partialTick, 1.0F)`。
  - 贴图：`tools/gen_dyson_sky.py` 恢复第三十六轮的 `make_frame()`（钢带框架）、`make_sail()`（青色半透明太阳帆）、新增 `make_station_ring()`（青色帆带 + 钢脊，旧环带）；本轮的机械带生成函数改名 `make_belt()` 仍输出 `dyson_ring.png` 给主世界用；新贴图 `dyson_station_ring.png`（64×16）。
- 验证：`./gradlew build --offline` 成功（141 class，新增 `StationDysonRenderer` 及其内部类 `RingBasis`，无 `Dev*`）；jar 内 4 张环境贴图（dyson_frame 157 B、dyson_sail 244 B、dyson_ring 234 B、dyson_station_ring 237 B）；带 4 个前置的 `runServer` 冒烟 **0 ERROR**（`Done (7.800s)`）；产物 `dist/ad_astra_dyson-0.21.0-m1.jar` 与 `.sha256`（sha256 `e40e7d789258b19678289ecefd3f644a45b5621302c7646ab0cda981c10f9f00`）。
- 未验证：空间站维度实际画面未在本轮重新跑带显示器客户端确认（测试存档已清理）；主世界带子沿用上一版已实测代码未改动。

### 第三十七轮补充二（主世界按环数量绘制多条带子）

- 用户反馈：实际有两个环（存档里环 0、1 已完成），但主世界太阳上只显示一条带子。原因：`DysonRingSkyRenderer.render` 只按单一常量 `RADIUS/ROLL_DEGREES/POLE_TILT_DEGREES` 画一条带，没有遍历各环进度。
- 改法：改为按环遍历 `DysonRingData.STAGES`，凡“已开工”（`complete(ring)` 或 `frames(ring)>0` 或 `sails(ring)>0`）的环各画一条带：
  - 每环参数：轨道半径 `{1.30, 1.36, 1.42, 1.48} × 太阳可视半径`、交叉角（roll）`{-18°, +16°, -36°, +34°}`、极轴倾角 `{5°, -6°, 8°, -9°}`、贴图相位 `{0, 2.1, 4.2, 1.3}` rad；几何算法与裁剪（只画 `c.z()>0` 的近半圈、两端收窄、贴图滚动）沿用上一版，抽出为 `appendBelt(...)`，所有带子写进同一个 `BufferBuilder` 一次绘制。
  - 两个已完成的环（0、1）在太阳上显示为两条交叉的钢制带（离线预览 `build/tmp/ringpreview.py` 两条带参数验证通过）。
- 验证：`./gradlew build --offline` 成功（141 class，无 `Dev*`）；带 4 前置的 `runServer` 冒烟 **0 ERROR**（`Done (9.432s)`）；`dist/ad_astra_dyson-0.21.0-m1.jar` sha256 `9b377be160a615a945dc3e8d3905119d7ae7116306a6ff46671fb98f62579577`；README 已更新。
- 未验证：本轮未启动开发客户端目视确认（几何与绘制管线与已实测的单带版一致，仅循环次数变化）；请用户在客户端实测。

### 第三十七轮补充三（主世界未完成环只渲染已建造部分）

- 用户要求：主世界中一个环没建完时，只渲染它已建造的部分，而不是整条环。
- 改法：`DysonRingSkyRenderer` 新增 `ringProgress(ring)`（完成返回 1；否则 `(min(frames,FRAMES[ring]) + min(sails,SAILS[ring])) / (FRAMES[ring]+SAILS[ring])`），`appendBelt(..., built)` 的大圆角度改为以太阳正面中心 `a=-π/2` 为中点、半弧长 `built*π`：`aStart=-π/2-built*π`、`aEnd=-π/2+built*π`，段数 `max(1, ceil(built*SEGMENTS))`。因此：
  - 半成品环是一条以日面中心为中点、向两侧日面边缘对称生长的短带（`built=0.25` 约覆盖日面中间一半宽度）；
  - `built=0.5` 时正好铺满可见的正面半圈，两端到达日面边缘并收窄；
  - `built>0.5` 后多出的部分绕到背面（被 `c.z()>0` 裁剪不画），`built=1` 即完整一条带；
  - 未开工（`built=0`）的环不画。贴图滚动、带子半径/角度/相位错开等其余逻辑不变。
- 验证：`./gradlew build --offline` 成功（141 class，无 `Dev*`）；离线预览 `build/tmp/ringpreview.py` 以“环 0 完成（built=1）+ 环 1 完成 35%（built=0.35）”验证，可见一条完整带 + 一条只占日面中段的短带；带 4 前置的 `runServer` 冒烟 **0 ERROR**（`Done (7.876s)`）；`dist/ad_astra_dyson-0.21.0-m1.jar` sha256 `c3d2210c7190dc962b93028b570a76fa44d059d4785fb26f8c21aa5e12801007`；README 已更新。
- 未验证：本轮未启动开发客户端目视（绘制管线不变，仅顶点角度范围随进度变化）；请用户在客户端实测半成品环的效果。

### 第三十七轮补充四（空间站环转速可见化）

- 用户反馈：空间站（截图，近距离大太阳 + 4 条环）里只建了一点点的环看起来不转。查 `StationDysonRenderer.SPIN` 原为 `{0.00035, -0.00028, 0.00022, -0.00018}` rad/tick，一圈要 15~24 分钟，几秒内肉眼看不出位移；半成品环的已部署段（`a = basis.phase + k*step`）其实随 `phase` 一起转，只是太慢。
- 改法：`SPIN` 提到 `{0.010, -0.008, 0.006, -0.005}` rad/tick（约 31 / 39 / 52 / 63 秒一圈，相邻环反向），半成品环的已部署段与完成的整环都会明显绕太阳公转；其余（半径/倾角/滚转/分段/贴图）不变。
- 验证：`./gradlew build --offline` 成功（141 class）；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (7.467s)`）；`dist/ad_astra_dyson-0.21.0-m1.jar` sha256 见交付记录；README 已更新。
- 未验证：未启动开发客户端目视转速观感（仅常量调整）；若觉得太快/太慢可再调 `SPIN`。

### 第三十七轮补充五（Mekanism: Sun 联动改为真正“已成型且正在燃烧”）

- 用户指出：`MekanismSunCompat` 实际只判定了“已成型”，并没有判定“正在燃烧”。核对 `mekanismsun-1.21.1-1.2.0` 的字节码（`ArtificialSunMultiblockData.tick`）确认属实：
  - 该模组的 tick 为 `lastBurnRate = clamp(min(max(fuelTank.getStored(), lastBurnRate), rateLimit))`，氢烧完后 `lastBurnRate` 仍保持旧值（只有调低 rateLimit 才会变小），因此旧的 `lastBurnRate > 0` 判定在燃料耗尽后仍为 true，等价于“曾经烧过/已成型”；
  - 它真正消耗氢并发电的条件是：`fuelTank.getStored() > 0` 且 `energyContainer.getNeeded() > 0`（能量容器还能接收）。
- 改法：`isActiveArtificialSun` 现在要求 `isFormed()` 为真，且同时满足 `lastBurnRate > 0`、`fuelTank.getStored() > 0`、`energyContainer.getNeeded() > 0`（字段/方法名按真实 jar 校验：`lastBurnRate`/`fuelTank`/`energyContainer` 为 public 字段，`IChemicalTank.getStored()`、`IEnergyContainer.getNeeded()` 为 public 接口方法，已用离线小程序反射解析通过）。
- 验证：`./gradlew build --offline` 成功；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (7.003s)`）；README 已同步；dist 已更新。
- 未验证：未在装有 mekanismsun 的客户端里实测“有氢/无氢/能量容器已满”三种状态下的效率切换；逻辑依据为对真实 jar 字节码的核对。

### 第三十七轮补充六（空间站环深度遮挡 + 四环成型总发电 21 亿）

- **空间站环的前后遮挡**：用户反馈截图里内环会错画在外环上面。原因：`StationDysonRenderer` 绘制时未写深度（`depthMask(false)` 且深度缓冲为空），环之间只按固定顺序（帆→框架→完整环）叠加，谁后画谁盖住别人。
  改法：绘制环前 `RenderSystem.enableDepthTest(); RenderSystem.depthMask(true);`，三层（帆/框架/完整环）都写深度，近处弧段自然盖住远处弧段；画完立即 `RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false)` 清空深度并 `depthMask(false)`，因此环不会遮挡之后绘制的云与地形（与太阳一致）。主世界 `DysonRingSkyRenderer` 带子交叉处同样处理。
  说明：`RenderSystem.clear(mask, checkError)` 的第二个参数是“是否检查 GL 错误”，传 `false`（1.21.1 无 `Minecraft.ON_OSI`）。
- **总发电量**：`DysonRingData` 新增 `ALL_RINGS_GENERATION = 2_100_000_000`；`totalGeneration()` 在四环全部完成时直接返回 21 亿 FE/t（仍在 32 位有符号 int 范围内），部分完成时仍为已完成环的 4096/5120/6144/7168 之和。`requestPower` 的每 tick 预算为 int，2.1e9 不会溢出；单个激光接收器输出仍受 `laserReceiverMaxOutput`（默认 4096 FE/t）限制，界面“总发电”显示 2100000000。
- 验证：`./gradlew build --offline` 成功；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (8.389s)`）；README 已更新；dist 已更新。
- 未验证：深度测试改动未在客户端目视确认（已核对深度缓冲在天空阶段为 1.0、画完清空恢复，不会影响后续地形/云）；21 亿显示与预算未在客户端界面目视确认。

### 第三十七轮补充七（高级激光接收器：5×5×5、单台 2 亿 FE/t 与新材料链）

- **新多方块 `ADVANCED_LASER_RECEIVER`**（第 11 个结构）：5×5×5，控制器 `advanced_laser_receiver_controller` 位于底面正面正中，
  外壳可用 `photon_alloy_block` / `hardened_glass`，固定对称布局（蓝图 111 块）：屋顶 2×2 `advanced_laser_lens`（4）、
  正中 `advanced_photon_core`（1）、核心四周十字 `cryo_infused_energy_pipe`（4）、内部上下两层四角 `photon_radiator`（8）、
  上层外壳一圈 `hardened_glass` 观察窗（16）、正面第 2 层中部 `energy_output_hatch`，其余 `photon_alloy_block`（76）。
  固定槽位写在 `MultiblockBlueprint.fixedSlots`，蓝图/JEI 结构页/投影/一键放置共用同一份计划；校验器只按“外壳允许集合 + 内部允许集合 + 数量”判定，因此固定布局与校验一致。
- **发电能力**：`Config.ADVANCED_LASER_RECEIVER_MAX_OUTPUT`（`advancedLaserReceiverMaxOutput`，默认 200,000,000，范围 1..Integer.MAX_VALUE）；
  `ControllerBlockEntity.receiverMaxOutput(Kind)` 按类型返回上限，`tickLaserReceiver` 与界面进度行共用；效率规则与普通接收器相同
  （人造太阳燃烧中 100%、晴天 100%、雨天 10%、夜晚 0%、遮挡 0%），仍从太阳环每 tick 共享预算申请（四环全成型 2,100,000,000 FE/t）。
  `ControllerBlockEntity.ADVANCED_ENERGY_CAPACITY = 200_000_000`（构造函数按 kind 决定容量），
  `HatchBlockEntity.ENERGY_OUTPUT_CAPACITY = 200_000_000`（`energyCapacity()`，界面 FE 条按实际容量显示）。
- **新材料链**：`corona_crystal`（2 日冕合金锭 + 凛冰 + 末影锭 + 铂锭 → 2）、`photon_alloy_ingot`（2 日冕晶体 + 2 特种钢锭 → 2）、
  `photon_alloy_block`（9 锭，可拆回 9 锭）、`advanced_laser_lens`（GLG/ACA/GLG）、`advanced_photon_core`（ACA/CPC/AGA）、
  `photon_radiator`（RAR/ACA/RAR）、控制器（ALA/RPR/ACA）；共 7 张贴图、5 个方块（blockstate/模型/掉落表）、8 个配方、7 个 JEI 信息页，
  中英文各 +16 键（296 键对齐）。
- **验证**：临时服务端自检 `dev/AdvSelfTest`（测完已删除）在出生点旁搭建 5×5×5 蓝图，
  输出 `blueprint cells=111 counts={photon_alloy_block=76, advanced_laser_lens=4, advanced_photon_core=1, photon_radiator=8, cryo_infused_energy_pipe=4, hardened_glass=16, energy_output_hatch=1, controller=1}`，
  逐层打印布局确认对称，控制器 `formed=true`、`energyCap=200000000`，能量输出仓 `kind=ENERGY_OUTPUT energyCap=200000000`，
  `receiverMaxOutput(advanced)=200000000 / normal=4096`。
  最终 `./gradlew build --offline` 成功（141 class，无自检残留）；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (8.094s)`，无配方/解析异常）；dist 已更新（sha256 `24bf6429…`）。
- 未验证：高级接收器 2 亿 FE/t 的实际吞吐与界面显示未在客户端目视确认；`ControllerScreen` 复用普通接收器界面（同一贴图、同一行文本），
  仅进度行上限改为按 kind 读取配置；投影/一键放置的 5×5×5 幽灵预览未在客户端目视确认。

### 第三十七轮补充八（修复高级激光接收器露天检测高度写死为 3 导致 0 发电）

- **现象**：用户实测 5×5×5 高级激光接收器已成型、戴森环正常，但能量输出仓一直是 `0FE / 200MFE`，没有能量输出。
- **原因**：`DysonRingData.receiverEfficiency` 里露天检测写死 `level.canSeeSky(pos.above(3))`（按 3×3×3 接收器的屋顶高度写死）。高级接收器高 5 格，`above(3)` 落在结构内部空气，`canSeeSky` 返回 false → 效率被判为 0% → `tickLaserReceiver` 直接 return，永远不申请预算、不发电。
- **修复**：`receiverEfficiency` 增加带高度参数的重载 `receiverEfficiency(level, pos, height)`（旧三参方法委托 height=3 保持兼容），探测点改为 `pos.above(height)`；`ControllerBlockEntity.tickLaserReceiver` 与 `aux(1)`（界面效率百分比）都传入 `type.height`。
- **验证**（临时 `dev/AdvSelfTest`，测完已删除）：出生点旁 (16,100,16) 搭 5×5×5 → tick 80 `formed=true`；补满四环（960 框架 + 1920 帆，generation=2,100,000,000）后 `efficiency above(3)=0.0 / above(5)=1.0`；tick 100 后到 tick 120 控制器缓冲 `stored=200000000`、输出仓 `hatch=200000000`（1 tick 内充到上限，说明 2 亿 FE/t 通道打通）。
- 最终 `./gradlew build --offline` 成功（141 class、无自检残留）；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (9.378s)`）；dist 已更新（sha256 `7e275060…`）。
- 未验证：客户端界面里“发电中 200000000 FE/t”文案与 FE 条未目视确认；接入凛冰固化能量管道后的实际吞吐未实测。

### 第三十七轮补充九（界面发电量显示负数修复 + 凛冰固化能量管道每节 1 亿 FE 缓存）

- **界面发电量负数**：`ControllerScreen` 进度行 `receiverMaxOutput(kind) * efficiency / 100.0F` 中前两项是 int，`200,000,000 * 100` 溢出 int（得 `-1,474,836,480`）再除 100 得到 `-14,748,365`（与用户截图一致）。
  改为先用 long 计算 `(long) receiverMaxOutput(kind) * efficiency / 100L` 再与总发电取小，200,000,000 显示正常。
- **凛冰固化能量管道缓存**：`Config.CRYO_PIPE_BUFFER`（`cryoPipeBuffer`，默认 100,000,000，0 可关闭）；`EnergyPipeBlockEntity` 增加 `ModEnergyStorage` 缓存（仅 `cryo_infused_energy_pipe`，`hasEnergyBuffer()` 判定，`external(true,true)`，`saveAdditional/loadAdditional` 持久化 `Energy`）；
  `ModCapabilities` 为 `ModBlockEntities.ENERGY_PIPE` 注册 `EnergyStorage.BLOCK`（非凛冰管道返回 null，红石/谐振仍无缓存）。
  `EnergyNetwork.tick` 收集管网内凛冰管道的缓存，每 tick 三段式：① 外部电源均匀填缓存（受吞吐与缓存余量限制）→ ② 缓存均匀放给外部负载（模拟接收量后再抽取，避免丢能量）→ ③ 缓存满时剩余吞吐直连推送；无负载时缓存充到每节 1 亿并保持。
- **验证**（临时 `dev/AdvSelfTest`，测完已删除）：出生点旁建高级接收器 + 四环全成型（2,100,000,000 FE/t），输出仓旁接 2 节凛冰管道并挂一个能量输入仓（200,000 FE）作负载：
  `controller=200000000 outHatch=200000000 pipe1=100000000 pipe2=100000000 sink=200000`，`pipe1 cap=100000000 buffer=true`；
  重置负载后缓存再次放出 200,000 并自动补满（连续两次运行结果一致）。
- 最终 `./gradlew build --offline` 成功（141 class、无自检残留）；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (8.239s)`）；dist 已更新（sha256 `f73eaead…`）。
- 未验证：界面“发电中 200000000 FE/t”文字未在客户端目视确认；管道缓存无 GUI 显示（可用 Jade 看方块信息，或接输出仓 FE 条观察）；拆管道缓存能量丢失为设计取舍。

### 第三十七轮补充十（转台界面按钮遮挡进度条修复）

- **现象**：用户反馈磁悬浮转台控制器界面里「切换输入侧 / 切换输出侧」两个按钮盖住了进度条（以及左侧能量条底部）。
- **原因**：按钮原本固定在 `(leftPos+8, topPos+54, 80, 16)` 与 `(leftPos+88, topPos+54, 80, 16)`，即 y=54..70、x=8..168；
  而 `GuiLayout.CONTROLLER_PROGRESS` 进度条在 (28,52,76,6)（y=52..58），能量条在 (12,18,10,48)（到 y=66），两者都被压住。
- **修复**：按钮改到进度条下方、能量条右侧：输入 `(leftPos+26, topPos+60, 69, 16)`、输出 `(leftPos+99, topPos+60, 69, 16)`（y=60..76，仍在玩家物品栏分隔线 y≈80 之上）；
  转台界面的进度条不再留空，改为复用为当前输出朝向指示 `drawProgress(C_AUX3, 360)`（0° 不画、90° 约 1/4、180° 半条、270° 3/4）。
- 验证：用贴图合成预览（`build/tmp/gui_turntable_mock.png`）核对无重叠；`./gradlew build --offline` 成功；带 4 前置 `runServer` 冒烟 **0 ERROR**（`Done (8.615s)`）；dist 已更新（sha256 `de039017…`）。
- 未验证：按钮文字在游戏内实际渲染宽度（「切换输入侧」5 字约 45px，69px 宽足够）与转台进度条填充观感，需客户端目视。

### 第三十七轮补充十一（E 盘专用多人测试服搭建，NeoForge 21.1.265）

- 用户要求：把 `D://NFV26 8 62\NeoF20261122`（原服务端）复制到 E 盘作为本模组专用测试服，不动 D 盘；NeoForge 版本保持原样不升级（用户口误 268，后更正为 256/不升级，实际复制件为 21.1.265）。
- 操作：`robocopy` 复制到 `E://adastra_test_server`（排除 `world`、`logs`、`crash-reports`、`.mixin.out`、`verify265`、`deploy-verify.log` 与两个旧安装器），共 1.06 GB；`mods/` 放入 `ad_astra_dyson-0.21.0.jar`（即 dist 的 m1 包，sha256 `de039017…`）；`server.properties` 改 `motd=Ad Astra Dyson Test Server (NeoForge 21.1.265)`、`spawn-protection=0`，其余保持（`online-mode=false`、`server-port=25565`、`max-players=20`、`level-seed` 同原服）；新建 `logs/`（`user_jvm_args.txt` 的 gc 日志需要）。
- 验证：用 `D://java1` Java 21 直接按 `win_args.txt` 启动 → `Done (20.074s)!`（含 172 个 mod 文件扫描、152+1 个模组，启动加载 85s）；日志确认 `Ad Astra Dyson v0.21 loaded`、本模组太阳空间站维度被 Sable 正常建物理管线；用 Python 实现 Minecraft Server List Ping 查询返回 `1.21.1 / protocol 767 / 0-20 人 / MOTD` 正常；随后停止进程、删除未正常保存的 `world`、保留 `logs/first_boot_verify.log`。
- 模组包内已含 `mekanismsun-1.21.1-1.2.0增添配方版.jar`、Mekanism、Ad Astra、Jade、JEI，多人测试可顺带验证 Mekanism: Sun 联动。启动期 499 条 ERROR 全部来自其它模组（Sable/copycats、simplebedrockmodel、MultiBlockManager、AlmostUnified 等），与原服一致，与本模组无关。
- 交付说明：`E://adastra_test_server//README_TEST.md`（启动、op/creative 命令、双客户端要求、9 项多人测试清单、已知说明）。D 盘原服务端仅被只读复制，未改动。
- 未完成：真正的双客户端进服测试需用户用两台客户端（离线模式、不同用户名、模组列表与服务端一致）完成；当前只验证到服务端可启动、可被状态查询、模组加载无错。若客户端为 21.1.256 与 265 之间出现网络不兼容提示，可将服务端换为 21.1.256 或把客户端升到 265。

### 第三十七轮补充十二（发射矩阵限定太阳空间站维度）

- 用户反馈：主世界里也能用发射矩阵把戴森环框架/帆部署上去，不符合设计（设计总表中“发射矩阵”属**空间站**结构，斜向太阳发射；主世界结构表无发射矩阵）。
- 原因：发射矩阵的 `tickLaunchMatrix` / `canAcceptPayload` / `acceptPayload` 只校验成型、能量与燃料，没有校验所在维度；运载火箭发射台有 `SpaceStationHelper` 主世界校验，发射矩阵漏了对应限制。
- 修复：
  - `ControllerBlockEntity.canAcceptPayload` 的 `LAUNCH_MATRIX` 分支增加 `if (!SolarStation.isSolarStation(serverLevel)) return false;`（即 `level.dimension()` 必须等于 `ad_astra_dyson:solar_station`），实体路由与直接交付都不会在主世界等维度部署；`acceptPayload` 复用该校验，不会扣 FE/燃料。
  - `PayloadModuleEntity` 消费者提示处对非太阳空间站维度改为提示 `message.ad_astra_dyson.launch.wrong_dimension` 并退回实体（不再静默停在矩阵上）。
  - `ControllerScreen` 的 `LAUNCH_MATRIX` 行在非太阳空间站维度显示警告 `gui.ad_astra_dyson.launch_matrix.wrong_dimension`（“只能在太阳空间站维度发射（此处无法向戴森环发射）”，`COLOR_WARN`），不再显示环进度/状态。
  - 语言：zh_cn/en_us 各 298 键（新增上述 2 条），`jei.ad_astra_dyson.info.launch_matrix_controller` 中英文都补充“只能在太阳空间站维度（ad_astra_dyson:solar_station）使用”的说明。
- 不影响：主世界的运载火箭发射台（本身限定主世界发射到太阳空间站）与空间站接收模块、高级工程师装配台等其余结构均未改动；已有存档中主世界建成的发射矩阵保留方块，但不再发射。
- 验证：`./gradlew compileJava --offline -q` 与 `./gradlew build --offline -q` 通过（141 class、无 dev 残留）；带 4 前置（adastra/resourcefullib/resourcefulconfig/common-storage-lib）`runServer` 冒烟 `Done (7.937s)!`、ERROR 0 条；新 dist sha256 `e267b07264cb166989e58e81ac54b0e15ca83f8e1a2193ff3a2900a6c6bfbfa3`。
- 未验证：带显示器客户端中主世界发射矩阵界面的警告文本与模块实体退回提示的实际画面；未单独跑主世界发射矩阵拒收的自检脚本（逻辑上由同一 `SolarStation.isSolarStation` 判定拦截）。

### 第三十七轮补充十三（JEI/EMI 配方填充；多人联机与管道吞缓存确认）

- 用户确认（2026-12-27）：多人联机清单与发射矩阵维度限制的界面警告/实体退回提示均正常；完整生存通关流程待收集玩家反馈；拆除凛冰管道时缓存能量直接吞掉为预期行为，不做返还。
- 需求：实现此前列为缺口的 JEI/EMI 配方填充（打开机器/接口仓界面后，从配方页把物品原料填入机器输入槽或物品输入仓）。
- 新增 `util/RecipeFill`（共享逻辑）与 `network/RecipeFillPayload`（C2S 填充请求，注册在 `ModNetwork`）：
  - 配方 id 映射：`frame_cutter`/`lava_furnace`/`fluid_transposer`/`electrolyzer` → 对应单方块机器输入槽 0；`frame_assembler`/`sail_assembler` → 物品输入仓/轨道对接口 27 格。`indexOf` 按物品/流体内容比较（配方表每次调用会重建 ItemStack，不能靠引用相等）。
  - 服务端 `apply` 校验：玩家距目标 ≤ 8 格、打开的菜单类型与方块位置/机器种类一致（`MachineMenu.kind()` / `HatchMenu.kind()` 为可插入接口仓）、机器输入槽 `mayPlace` 通过、背包原料足够；`fill` 先模拟容量（单组/Shift 多组，受 64 堆叠与 27 格限制）再扣背包并写入，容量不足时回退到能放下的最大组数，不会吞物品；完成后同步背包与菜单。
- JEI（`AdAstraJeiPlugin`）：覆写 `registerRecipeTransferHandlers`，为 4 个机器配方类别与 2 个组装机类别注册 `MachineTransferHandler` / `HatchTransferHandler`（同时实现旧版抽象方法与新版 `IRecipeTransferContext` 入口），点击配方页的 + 按钮发送 `RecipeFillPayload`；错误提示键 `gui.ad_astra_dyson.fill.wrong_machine / wrong_hatch / no_item_input / slot_occupied / missing`。
- EMI（`AdAstraEmiPlugin`）：`ProcessEmiRecipe` 记录配方 id 与索引；注册 `MachineFillHandler` / `HatchFillHandler`（`EmiRecipeHandler`），填充按钮发送同一 `RecipeFillPayload`（Shift 为尽量多组），`canCraft`/`getTooltip` 处理机器不匹配、缺少原料与接口仓类型错误。
- 语言：中英文各 303 键（+5）。
- 验证：`compileJava` 通过（仅 JEI 旧接口 deprecation 注）；临时服务端自检 `FillSelfTest` 40/40 通过（框架切割机单组/多组/补满 64/槽位被占用/原料不足、框架组装机 32+6 单组与 3 组、仅剩 2 格可放 2 组、仅剩 1 格无法放完整一组、太阳帆组装机 4+4+1×2、配方内容索引匹配）；测后已删除临时自检类。`build` 通过（147 class、无 dev 残留）；带 4 前置 `runServer` 冒烟 `Done (7.392s)!`、ERROR 0 条。新 dist sha256 `97ad52c77495983b3cc7bc4bd2e6437a7ba85f80177544c9556fbe1c538322a9`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步为该包。
- 未验证：JEI/EMI 填充按钮与错误提示在带显示器客户端中的实际画面（JEI 19.71 / EMI 1.1.24 仅编译期验证）；流体原料不随填充转移，仍需管道或桶供给。

### 第三十七轮补充十四（新增单方块机器：粉碎机）

- 用户要求：新增一个单方块结构「粉碎机」，用于把锭等可粉碎物品磨成粉末，替代前期工具粉碎锤（粉碎锤仍保留为前期手段）。
- 实现：
  - `MachineBlock.Kind` 新增 `CRUSHER("crusher")`；`ModRegistry.CRUSHER` 注册方块 `ad_astra_dyson:crusher`（自动进入创造标签页与 `mineable/pickaxe` 标签）；`ModBlockEntities.MACHINE` 加入该方块。
  - `MachineBlockEntity`：`findCrushingRecipe(level, stack)` 从服务端 `RecipeManager` 的 `ad_astra_dyson:crushing` 数据配方（与粉碎锤共用 10 条 JSON）按 `ingredient.test` 匹配；`tickCrusher` 40 tick / 20 FE/t（每次 800 FE）消耗 1 个原料产出配方结果（1 个粉末），产物进输出槽并像其它机器一样自动推向相邻容器；`crushResult` 写入 NBT（`CrushResult`）避免中途重载丢产物；空手右击取产物、手持可粉碎物品右击放入、无效物品提示 `message.ad_astra_dyson.crusher.input`。
  - `MachineMenu` / `GuiLayout`：输入槽 (48,35)、输出槽 (100,35)、进度条 (70,41,24,6)、无流体槽；`isOutputSlot` 含 CRUSHER；`canPlaceInInput` 用 `findCrushingRecipe(level, stack) != null` 校验。
  - 资源：`crusher` 方块状态/模型/物品模型/掉落表/合成配方（3 钢锭 + 2 红石 + 3 铁锭 + 熔炉：`SSS/RFR/III`）；6 张 16×16 方块贴图（正面为双齿辊 + 粉末，纯 Python 生成）与 256×256 界面贴图 `machine_crusher.png`（沿用框架切割机布局、青色强调色改琥珀色）；中英文各 307 键（+4：方块名、JEI 分类、JEI 信息页、右击提示）。
  - JEI：新增分类「粉碎机」（`ad_astra_dyson:crusher`，原料→粉末、无粉碎锤），催化剂为粉碎机方块；EMI：新增同名分类与工作站；`IntegrationContent` 信息页新增 `jei.ad_astra_dyson.info.crusher`。
  - 配方填充：`RecipeFill.CRUSHER` 走数据配方路径（`sortedCrushingHolders` 按配方 id 排序保证客户端/服务端索引一致；`crushingIndex`/`canSupply`/`ingredientName`；`applyCrusher` 把匹配原料的 1 种物品移入输入槽，Shift 尽量多放）；JEI `CrusherTransferHandler` 与 EMI `MachineFillHandler`（`ProcessEmiRecipe` 增加 `crushingIngredient`）共用 `RecipeFillPayload`。
- 验证：`compileJava` 通过；临时服务端自检 `CrusherSelfTest` 13/13 通过（10 条粉碎配方加载、金锭匹配/泥土不匹配、放置后进度推进且只消耗 1 个原料、140 tick 后产出 2 个金粉且耗电 1600 FE、泥土不消耗不出粉无进度）；测后已删除自检类。`build` 通过（149 class、无 dev 残留）；带 4 前置 `runServer` 冒烟 `Done (7.869s)!`、ERROR 0 条；JSON 资源全部可解析、方块贴图引用齐全。新 dist sha256 `3b1c117a93879310b477f4e53a5ddf9cddc30b795be6821ba1ff3714b2c94e58`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步。
- 未验证：带显示器客户端中的方块模型/贴图观感、界面布局与文字（机器贴图与 GUI 面板为程序生成）、JEI/EMI 粉碎机分类与填充按钮的实际画面；`RecipeFill.applyCrusher` 的菜单/网络路径未单独跑自检（依赖的排序、匹配与通用填充逻辑已测）。

### 第三十七轮补充十五（接口仓去能源、空手开界面、进度条配方页、燃料塔 JEI、溶液桶不可放置）

- 用户提出的 5 项改动：
  1. **流体输入仓去掉能源，只保留流体输入**：用户所说的“液体输出仓同时输入能源和液体”实际对应 `energy_fluid_input_hatch`（原「能源/流体输入仓」，`HatchKind.FLUID_INPUT`）——代码中 `fluid_output_hatch` 本来就只输出流体、没有能源能力；真正同时暴露 FE 与流体的是这个输入仓。现已在 `HatchBlockEntity.getEnergyHandler()` 与 `ControllerBlockEntity.pullEnergy()` 中移除 `FLUID_INPUT` 的能源能力，`GuiLayout.hatchEnergy(FLUID_INPUT)` 返回 null，界面贴图 `hatch_fluid_in.png` 改为仅居中储罐（与输出仓同布局），显示名改为「流体输入仓 / Fluid Input Hatch」，JEI 信息页同步更新。
     - 由于燃料合成塔原本靠该仓同时取电，`MultiblockType.ORBITAL_FUEL_SYNTHESIS_TOWER` 的必需接口仓新增 `ENERGY_INPUT`，`MultiblockBlueprint.fixedSlots` 在正面第 3 层中部 `(0,2,0)` 固定放置能量输入仓；投影蓝图、JEI 结构页与端口说明同步更新（旧塔需补一个能量输入仓）。
     - 发射矩阵/发射台的端口说明中“能量流体输入仓”改为“流体输入仓”（两者本来就另有能量输入仓，不受影响）。
  2. **只有空手才能打开 GUI，手持物品不再只弹能量显示**：删除 `MachineBlockEntity.onPlayerUse` 末尾的 `sendStatus(player)`（此前对任意手持物品右击机器都会在动作栏显示 FE/进度/流体文字，导致看不到界面）。同时统一机器、接口仓、控制器三类工作方块的右键规则：空手 `useWithoutItem` 才打开界面；手持物品时 `HatchBlock.useItemOn` / `ControllerBlock.useItemOn` 不再回落到默认交互或自动 `openMenu`，只执行有效的快捷插入/流体交互（无效物品静默不打开界面）。
  3. **多方块控制器界面点击进度条查看该结构的产物配方**：新增客户端 `client/StructureRecipesScreen`，`ControllerScreen.mouseClicked` 在进度条区域（上下各扩 2px 便于点击）打开；配方数据来自 `IntegrationContent.structureProcesses(MultiblockType)`：框架组装机（框架模块）、太阳帆组装机（帆模块）、燃料合成塔（高级火箭燃料）、高级工程师装配台（运载火箭）、戴森模块拆解机（两种模块拆解）；没有物品/流体产物的结构（激光接收器、空间站接收、发射矩阵、发射台、转台）不可点击。页面以物品/流体槽位 + 箭头列出每条配方的输入与输出，悬停显示物品名或流体名/数量；进度条悬停提示新增「点击进度条查看配方」。
  4. **燃料合成塔兼容 JEI/EMI**：`IntegrationContent` 新增 `fuelTowerRecipes()`（1000 mB 液氢 + 1000 mB 液氧 + 1 戴斯粉 → 2000 mB 高级火箭燃料）与 `assemblyTableRecipes()`（运载火箭配方）；JEI 新增 `FUEL_TOWER` / `ASSEMBLY_TABLE` 分类、配方与控制器催化剂，EMI 新增同名分类、工作站与配方页；中英文新增分类键。
  5. **7 个溶液桶改为不可放置**：新增 `item/NonPlaceableBucketItem extends BucketItem`，覆写 `use` 返回 PASS、两个 `emptyContents` 重载均返回 false（右键空气/方块与发射器都不会倒出液体）；`ModFluids` 的 7 个 `*_bucket` 改用它注册。由于 NeoForge 只对精确的 `BucketItem.class` 自动注册桶物品流体能力，`ModCapabilities` 额外为 7 个桶注册 `Capabilities.FluidHandler.ITEM`（`FluidBucketWrapper`），保证在流体转置机、电解机、接口仓与管道中仍能正常装填/倒出。
- 语言：中英文各 312 键（+5：`jei.ad_astra_dyson.category.fuel_tower / assembly_table`、`gui.ad_astra_dyson.structure_recipes.title / hint / empty`），并更新流体输入仓名称/信息、燃料塔信息与端口说明、发射矩阵/发射台端口说明。`tools/gen_gui.py` 与 `tools/generate_data.py` 中对应条目同步修改（未运行生成器）。
- 验证：`compileJava` 通过；临时服务端自检 `BucketHatchSelfTest` 55/55 通过（7 个桶均为 `NonPlaceableBucketItem` 且 `emptyContents=false`、`FluidUtil.getFluidHandler` 可用且可倒出 1000 mB 并返还空桶、空桶可装成模组桶；流体输入仓无能源能力/可进流体/不可抽出、界面无能量条且储罐居中；流体输出仓无能源能力且拒绝灌入；燃料塔必需接口仓与蓝图端口；燃料塔/装配台/各结构产物配方数据与空列表判断）；测后已删除自检类。`build` 通过（152 class、无 dev 残留）；带 4 前置 `runServer` 冒烟 `Done (6.774s)!`、ERROR 0 条。新 dist sha256 `d4686bd14f60fdcc88e488bcf78c86fccef7af8eaa9fed01bc93556e8b7eacf3`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步。
- 未验证：带显示器客户端中的新配方页布局/点击手感、流体输入仓新界面贴图、JEI/EMI 新分类页面与不可放置桶的实际右键表现（均只做了服务端逻辑/编译验证）；旧存档中已建成的燃料合成塔需按新蓝图补放正面第 3 层中部的能量输入仓才能重新成型。

### 第三十七轮补充十六（修正：无效物品打开界面；进度条改为跳转 JEI）

- 用户澄清两点：
  1. **无效物品应打开界面**：上一版把“手持任意物品不打开 GUI”做过头了。现改为：空手右键打开界面；手持有效原料/流体容器时直接执行快捷插入或流体交互；**手持无效物品时不再静默，也不弹能量/进度动作栏，而是打开对应机器/接口仓/控制器的界面**。
     - `MachineBlockEntity.onPlayerUse` 改为返回 `boolean`：框架切割机（特种钢块）、熔炉（熔炼配方输入）、流体转置机（`isTransposerInput`）、电解机（冰/浮冰）、粉碎机（可粉碎物品）仅在有效且实际插入成功时返回 true，流体交互成功返回 true；否则返回 false。`MachineBlock.useItemOn` 在返回 false 时调用 `serverPlayer.openMenu(machine)`。移除了已无用的 `extractOutput` 与 `frame_cutter.input` / `crusher.input` 动作栏提示调用（语言键保留）。
     - `HatchBlockEntity.onPlayerUse` 返回成功与否：物品仓实际插入成功或流体交互成功才返回 true；否则 `HatchBlock.useItemOn` 打开 `HatchMenu`。`ControllerBlock.useItemOn` 在 `onPlayerUseItem` 返回 false 时恢复 `controller.openMenu(serverPlayer)`。
     - 上一版加入的“仅空手才打开界面”规则作废；仍然保留“手持物品不再弹出能量/进度动作栏文字”。
  2. **进度条直接跳 JEI，而不是自定义界面**：删除上一版新增的 `client/StructureRecipesScreen` 及对应语言键 `structure_recipes.title / empty`；`AdAstraJeiPlugin` 实现 `onRuntimeAvailable / onRuntimeUnavailable` 保存 `IJeiRuntime`，新增 `openStructureRecipes(MultiblockType)`：按结构类型映射到 `FRAME_ASSEMBLER / SAIL_ASSEMBLER / FUEL_TOWER / ASSEMBLY_TABLE / DECONSTRUCTOR` 的 JEI `RecipeType`，调用 `runtime.getRecipesGui().showTypes(List.of(recipeType))` 打开 JEI 配方页。
     - `ControllerScreen.mouseClicked` 点击进度条区域时，仅在 `ModList.isLoaded("jei")` 且 `JeiCompat.openStructureRecipes(menu.type())` 成功时消费点击；新增 `compat/jei/JeiCompat` 隔离 JEI 类引用，未安装 JEI 时不加载 JEI 相关类也不会崩溃。进度条悬停提示改为「点击进度条在 JEI 中查看配方」，且仅在安装 JEI 时显示。
     - `IntegrationContent.structureProcesses` 仍保留，用于判断该结构是否有产物配方（无配方结构进度条不可点）。
- 语言：中英文各 310 键（删 2 个自定义界面键，`structure_recipes.hint` 文案改为跳转 JEI）。
- 验证：`compileJava` 通过；临时服务端自检 `InteractionSelfTest` 23/23 通过（框架切割机/粉碎机/熔炉/流体转置机/电解机对泥土返回 false 且不插入，对特种钢块/金锭/红石块/空桶/冰返回 true 并插入；能量输入仓对泥土 false；流体输入仓对泥土 false、对水桶返回 true 且装入 1000 mB 水并返还空桶；物品输入仓对泥土 true；控制器对泥土走打开界面路径；流体输入仓仍无能源能力）；测后已删除自检类。`build` 通过（153 class、无 dev 残留、无 `StructureRecipesScreen`）；带 4 前置 `runServer` 冒烟 `Done (2.080s)!`、ERROR 0 条（沿用现有世界）。新 dist sha256 `abfebdb705d3237796e5977ce1894726b7387844a592a41eb9b1d844b0e0659a`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步。
- 未验证：带显示器客户端中点击进度条跳转 JEI 的实际画面（JEI 仅编译期验证，`showTypes` 行为需实机确认）；未安装 JEI 时点击进度条无反应（符合“需要 JEI”的设计）。

### 第三十七轮补充十七（修正：燃料合成塔双流体输入仓；逐结构核对接口仓需求）

- 用户指出燃料合成塔需要液氢 + 液氧两种流体，却只有 1 个流体输入仓（单罐 16,000 mB，同一时刻只能装一种流体）；同时要求检查其他多方块结构的接口仓是否也有类似不合理。
- 逐结构核对结果（`MultiblockType.requiredHatches` × 蓝图固定槽位 × `ControllerBlockEntity.tick*` 实际使用）：
  1. **燃料合成塔需要 2 个流体输入仓**：`requiredHatches` 改为 `FLUID_INPUT ×2 + FLUID_OUTPUT + ITEM_INPUT + ENERGY_INPUT`；蓝图固定槽位改为正面底部左/右各 1 个流体输入仓（分别放液氢与液氧），正面第 2 层中部物品输入仓、第 3 层中部能量输入仓、第 4 层中部流体输出仓。`tickFuelTower` 原本就遍历全部 `hatchesOf(FLUID_INPUT)` 并按流体类型分流到液氢/液氧罐，逻辑无需改动。
  2. **接口仓需求支持计数**：`MultiblockType` 新增 `requiredHatchCounts()`（同种接口仓在 `requiredHatches` 中重复出现即表示需要多个）；`MultiblockValidator` 按数量校验（如 `缺少接口仓：energy_fluid_input_hatch 1/2`）；`MultiblockBlueprint` 按数量补齐；`IntegrationContent.structureRequirements` 去重并按数量显示（JEI 信息页显示「流体输入仓 2」）。
  3. **发射矩阵补回必需的流体输入仓**：蓝图一直固定了正面底部左的流体输入仓、`tickLaunchMatrix` 也从它抽火箭燃料，但 `requiredHatches` 漏掉了 `FLUID_INPUT`，导致不建该仓也能成型却无法输入燃料；已补入。
  4. **运载火箭发射台删除无用的物品输出仓**：`tickLaunchPad` 只从物品输入仓取火箭/载荷、火箭留在台内复用，从不向物品输出仓输出；从 `requiredHatches` 与蓝图固定槽位移除（原正面底部右位置改为外壳，旧存档保留该仓仍可通过校验）。
  5. **空间站接收模块删除无用的物品输出仓**：`tickStationReceiver` 只从物品输入仓/内部队列取模块并以实体从轨道对接口输出，从不使用物品输出仓；同样从需求与蓝图移除。
  6. 其余结构核对无误：框架/太阳帆组装机（物品输入 + 能量输入 + 背面轨道对接口出料）、高级工程师装配台（物品输入/输出 + 能量输入）、戴森模块拆解机（物品输出 + 能量输入 + 轨道对接口进料）、激光接收器/高级激光接收器（仅能量输出）、磁悬浮转台（无接口仓，自带 FE 端口）；发射矩阵/发射台/燃料塔所需流体都只有 1 种（火箭燃料），单个流体输入仓足够。
- 语言：中英文各 310 键，更新燃料合成塔、发射矩阵、发射台、空间站接收模块的信息页与端口说明、流体输入仓说明（注明单仓只能装一种流体、燃料塔需要 2 个）。
- 验证：`compileJava` 通过；临时服务端自检 `MultiblockHatchSelfTest` 22/22 通过（11 个结构按蓝图实际放置方块全部成型；燃料塔蓝图流体输入仓 2 / 流体输出仓 1 / 物品输入仓 1 / 能量输入仓 1；拆掉 1 个流体输入仓后校验失败并报 `energy_fluid_input_hatch 1/2`，补回后成型；发射矩阵蓝图含 1 个流体输入仓、拆掉后校验失败并报 `energy_fluid_input_hatch 0/1`；发射台与空间站接收模块蓝图/需求中均无物品输出仓；所有结构 `structureRequirements` 生成不抛异常）；测后已删除自检类。`build` 通过（153 class、无 dev 残留）；带 4 前置 `runServer` 冒烟 `Done (2.012s)!`、ERROR 0 条。新 dist sha256 `ec34d9bf483566ed53154752858f868effd7518375fd7f3f6ca561d7b2fcccb3`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步。
- 未验证：以下均已于 2026-12-27 由用户在客户端/测试服实机确认通过——JEI 信息页的「流体输入仓 2」文案与投影蓝图中燃料塔新端口位置的实际渲染；
  旧存档中只有 1 个流体输入仓的燃料塔按新蓝图补 1 个流体输入仓（并调整流体输出仓位置）后重新成型；发射矩阵补回流体输入仓后的校验提示；
  发射台与空间站接收模块旧存档保留物品输出仓仍可通过校验；与 Mekanism 通用电缆混接时能量传输正常。本轮无剩余未验证项。

### 第三十七轮补充十八（运载火箭改为 3D 货运火箭模型与 Ad 式手持显示）

- 用户要求：运载火箭拿在手里要像 Ad Astra 原版火箭一样直接举在头顶，并且是一整个 3D 模型而不是平面贴图，手持贴图也是立体的；外观要体现它是运载火箭。
- 实现（参照 Ad Astra 火箭物品的 `builtin/entity` + BEWLR 方案）：
  1. 新增 `client/LaunchVehicleModel`（`EntityModel` + `ModelLayerLocation ad_astra_dyson:launch_vehicle`）：用 `CubeListBuilder` 搭建完整 3D 货运火箭——白色芯级（橙色货带 + 青色传感条 + 检修口）、橙色载荷整流罩（黄色/黑色警示带 + 两侧货舱门，门上有货箱与向上箭头标识）、三级头锥、深色级间环与发动机架、三喷口发动机、左右捆绑助推器（橙头锥 + 独立喷口）、4 片尾翼；坐标系与 Ad Astra 火箭一致（根部件 `main` 位于 y=25，负 y 朝上）。
  2. 新增 `client/LaunchVehicleItemRenderer`（`BlockEntityWithoutLevelRenderer`）：懒加载烘焙模型，用 `RenderType.entityCutoutNoCullZOffset` + `textures/entity/rocket/launch_vehicle.png` 渲染，并照搬 Ad Astra 的物品空间变换（`Axis.ZP` 旋转 180°、`translate(0, -1.501, 0)`）。
  3. `client/ClientRenderers` 新增 `EntityRenderersEvent.RegisterLayerDefinitions` 注册模型层，以及 `RegisterClientExtensionsEvent.registerItem` 为 `LAUNCH_VEHICLE` 注册 `IClientItemExtensions.getCustomRenderer()`（懒创建渲染器）。
  4. `models/item/launch_vehicle.json` 改为 `parent: builtin/entity`、`gui_light: front`，`display` 变换照搬 Ad Astra 原版火箭（第三人称 `rotation [-90,0,-90]`、`translation [-25,4.5,-1]`、`scale 0.8`，左右手、第一人称、GUI、地面、展示框、头部均配置）；删除旧的 16×16 `textures/item/launch_vehicle.png` 平面贴图。
  5. 新增 `tools/gen_launch_vehicle.py`：纯 Python（无 PIL）按同一份盒体/UV 规格生成 256×256 实体贴图、`LaunchVehicleModel.java` 与物品模型 JSON，并输出纯 Python 软渲染预览图（`build/tmp/lv_preview_*.png`）用于离线检查造型；`tools/gen_m1.py` 不再生成旧的运载火箭平面贴图与 `item/generated` 模型。
- 验证：`compileJava` 通过；`build` 通过（156 class、无 dev 残留）；带 4 前置 `runServer` 冒烟 `Done (2.134s)!`、ERROR 0 条；物品模型 JSON 通过解析校验；生成脚本已运行并人工查看预览图确认造型（橙色货舱整流罩 + 货舱门/货箱箭头标识 + 捆绑助推器 + 尾翼 + 三喷口）。新 dist sha256 `9d2389cc56aa80eb54b59ecf2573739cc496805ddac12a3497db462d6d83dfad`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步。
- 实机反馈修正：用户在客户端截图确认模型与第一人称显示正常，但第三人称下火箭横举在胸口/肩膀位置（偏低，不是举在头顶）。原因是照搬 Ad Astra 的 `thirdperson` 竖直位移 `4.5` 像素对更粗的货运箭体不够高，已将 `thirdperson_righthand / thirdperson_lefthand` 的 `translation` Y 由 `4.5` 调到 `28` 像素（+约 1.47 格，使整支火箭悬在头顶上方），第一人称/GUI/地面/展示框不变；`tools/gen_launch_vehicle.py` 同步更新。重建后 dist sha256 `b955d96a28069f1e455221bebcc7096e7039d6f5e88247c3254bfaaf3ac6e50e`，测试服已同步。
- 未验证：第三人称抬高后的实际观感（若仍偏高/偏低，继续调 `models/item/launch_vehicle.json` 的 `translation` Y 即可）。

### 第三十七轮补充十九（运载火箭第三人称改为“双手举在头顶”，参照 Ad Astra 原版实现流程）

- 用户反馈：第三人称下火箭横在角色身体前方（胸口位置），不是举在头顶，要求“参考 Ad 原版代码、要双手举在头顶的那种”。
- 复核 Ad Astra 原版：原版火箭**并没有**举到头顶——它只有 `RocketItem`/`VehicleItem` + BEWLR（`RocketRenderer$ItemRenderer`：`Axis.ZP` 180°、`translate(0,-1.501,0)`）和物品模型 `display.thirdperson_*`（`rotation [-90,0,-90]`、`translation [-25,4.5,-1]`、`scale 0.8`），没有任何 `ArmPose`/手臂代码；按 MC 完整渲染链（`HumanoidModel.translateToHand` → `ItemInHandLayer` 的 `RotX(-90)/RotY(180)/translate(±1/16,0.125,-0.625)` → `ItemTransform`（`translation×0.0625`、`rotationXYZ`）→ `ItemRenderer` 的 `translate(-0.5,-0.5,-0.5)` → BEWLR）用 JOML 逐步计算，原版数值把火箭中心放在**胸口高度（模型空间 y≈1.16 格，脚底 y=24）、身前 0.34 格、横向躺倒**，所以单靠 `translation` Y 只能上下/前后挪，做不出“举过头顶”。（此前把 `translation` Y 调到 28 实际把它抬到了身前 1.74 格处，即用户看到的“在身体前面”。）
- 新实现：
  1. 新增 `client/LaunchVehicleArmPose`：用 NeoForge 1.21.1 的枚举扩展（`META-INF/enumextensions.json` 条目 `AD_ASTRA_DYSON_CARRY_VEHICLE`，构造描述 `(ZLnet/neoforged/neoforge/client/IArmPoseTransformer;)V`，参数类 `com/adastra/dyson/client/LaunchVehicleArmPose` 字段 `CARRY_VEHICLE`）注册自定义 `HumanoidModel.ArmPose`；其 `IArmPoseTransformer` 收到整个 `HumanoidModel`，一次把**左右两臂**都设为 `xRot = -3.0 rad`（近乎竖直向上、略前倾）、`yRot = zRot = 0`。这样即使副手为空（`PlayerRenderer.setModelProperties` 会把副手姿势强制成 `EMPTY`），左臂也能随主手姿势一起抬起。
  2. `ClientRenderers` 的 `IClientItemExtensions` 增加 `getArmPose(...)` 返回 `LaunchVehicleArmPose.CARRY_VEHICLE.getValue()`。
  3. `LaunchVehicleItemRenderer.renderByItem` 按 `ItemDisplayContext` 分支：`THIRD_PERSON_RIGHT_HAND/LEFT_HAND` 时在物品空间施加求解好的变换（`translate` 右 `(-0.10000, 0.31824, -1.24436)` / 左 `(0.65000, 0.31824, -1.24436)`、`RotX(-81.8873°)`、`scale 0.55`），再走 Ad Astra 的 `Rz180 + translate(0,-1.501,0)`；其余上下文（GUI/地面/展示框/头部/第一人称）保持原样。左右手分别写死是因为 JSON 的左手镜像（`rotation.y/z` 取反、`translation.x` 取反）还原不了副手手部坐标系的偏移（会横偏 0.55 格）。
  4. `models/item/launch_vehicle.json` 的 `thirdperson_righthand/lefthand` 改为恒等变换（`rotation [0,0,0]`、`translation [0,0,0]`、`scale [1,1,1]`），第三人称定位全部由渲染器接管；`tools/gen_launch_vehicle.py` 的 `ITEM_MODEL_JSON` 同步更新。
- JOML 求解验证（模型空间：脚底 y=24，头顶 y=-8，+Y 向下）：火箭竖直（箭尖方向 `(0,-1,0)`），中心线 `x=0`、`z=-0.10`（正对头顶略前），喷口底 `y=-0.62`（头顶帽层 -0.53 之上留 0.09 格间隙），箭尖 `y=-4.195`（整支约 3.58 格高）；双手（臂长 12/16、`xRot=-3.0`）位于 `x=±0.313, y=-0.617, z=-0.106`，正好托在喷口两侧。左右手分别验证结果一致（中心均为 `x=0`）。
- 验证：`compileJava` 通过；`build` 通过（157 class）；带 4 前置 `runServer` 冒烟 `Done (2.154s)!`、ERROR 0 条（服务端不加载 `HumanoidModel$ArmPose`，枚举扩展仅在客户端生效）。新 dist sha256 `a310ade9a49e86eefd01dc1a35815e2f65266dacb8ecfe6707737abddf3cd051`，测试服 `mods/ad_astra_dyson-0.21.0-m1.jar` 已同步。
- 实机崩溃修正（13:23 用户客户端日志）：`java.lang.NullPointerException: Enum not initialized. Did you forget to configure the field holding this proxy as a parameter in the enum extension config file?`（`EnumProxy.getValue()`）。
  原因：NeoForge 不会自动扫描 `META-INF/enumextensions.json`——`LoadingModList.addEnumExtenders()` 是读 `neoforge.mods.toml` 里 `[[mods]]` 的配置项 `enumExtensions` 得到文件路径，再去 mod 文件里 `findResource`；我们漏了这行声明，枚举扩展未生效。
  修正：`META-INF/neoforge.mods.toml` 的 `[[mods]]` 增加 `enumExtensions = "META-INF/enumextensions.json"`（写法与包里 SuperbWarfare 一致）；同时 `LaunchVehicleArmPose` 改为带缓存的 `pose()`（`getValue()` 抛异常时返回 `null`），`LaunchVehicleItemRenderer` 在姿势不可用时回退到 Ad Astra 式横举变换（`translate(-25,4.5,-1)px`、`rotXYZ(-90,0,-90)`、`scale 0.8`），保证扩展失效时既不崩也不会把火箭放歪。
  重建：`build` 通过（157 class），带 4 前置 `runServer` 冒烟 `Done (2.118s)!`、ERROR 0；新 dist sha256 `409b9a203a5d7389d8aaa4c1ceb4104c87603922e8446e092cc5b9c570d82224`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：本环境无图形客户端，**客户端实际观感（双臂抬起角度、火箭竖直位置/大小、行走/挥臂时跟随、左手持握）需用户实机截图确认**；若偏高/偏低/偏前，改 `LaunchVehicleItemRenderer` 里的 `UPRIGHT_OFFSET_*`（手部坐标系偏移）或 `UPRIGHT_SCALE`；若手臂张合不合适，改 `LaunchVehicleArmPose.ARM_X_ROT`（并把 `LaunchVehicleItemRenderer` 的偏移按同样方法重算）。

### 第三十七轮补充二十（运载火箭改为平放在头顶）

- 用户实机截图反馈（13:31）：双臂已抬起、枚举扩展生效、火箭在头顶，但被立成了竖直的；要求“给他平放，放在头上”。
- 修改：只改 `LaunchVehicleItemRenderer` 的第三人称变换，把目标姿态从“竖直”换成“横躺”：
  - `FLAT_ROT_X_DEG = -81.8873`、`FLAT_ROT_Z_DEG = -90`（`rotationXYZ`，箭尖朝玩家右侧，与 Ad Astra 横举方向一致）、`FLAT_SCALE = 0.55`；
  - 手部坐标系偏移：右 `(-0.99430, 0.26718, -0.53186)`、左 `(-0.24430, 0.26718, -0.53186)`（JOML 求解，左右手分别验证）。
  - 手臂姿势不变（`LaunchVehicleArmPose.ARM_X_ROT = -3.0`，双臂竖直上举）。
- JOML 求解结果（模型空间：脚底 y=24、头顶 y=-8、帽层 -8.5）：火箭沿 X 横躺，箭尖 x=-1.787（右）、喷口 x=+1.787（左），中心线 y=-1.351、z=-0.05；下侧助推器底面 y=-0.56，正好贴在帽层（-0.531）上方 0.03 格；双手 x=±0.313、y=-0.617、z=-0.106 举在箭体下方（左手托助推器底面，右手在芯级下方 0.32 格）。
- 验证：`build` 通过（157 class）；带 4 前置 `runServer` 冒烟 `Done (2.784s)!`、ERROR 0 条；新 dist sha256 `162f9e1d7d024fdd64537580673e6bd536133a6d13fcaf988796b4148b526c89`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：横躺后的实际观感需用户截图确认（如需箭尖朝左/朝前、或想让两手都贴住箭体，可调整 `FLAT_ROT_Z_DEG` / `FLAT_OFFSET_*`，偏移量需重算）。

### 第三十七轮补充二十一（运载火箭放大并压低到头顶）

- 用户反馈（13:39 截图）：平放已生效，但①“再向下一点就更好了”；②“运载火箭比原版 4 级火箭还小，不合理，要明显比 4 级火箭大”。
- 对比实测（解析 `adastra-1.21.1-1.16.26-neoforge.jar` 的 `RocketModel` 字节码 + 物品模型 JSON）：原版 4 级火箭模型高 165px（10.31 格）、宽 39px（2.44 格），第三人称 `scale 0.8` → 手持长约 8.25 格、粗约 1.95 格；我们的模型高 104px（6.5 格）、宽 46px（2.9 格），此前 `scale 0.55` → 仅 3.58 格长，确实明显偏小。
- 修改：
  1. `LaunchVehicleItemRenderer`：第三人称 `FLAT_SCALE` 0.55 → **1.5**（长 9.75 格、含助推器宽 4.31 格，长度比 4 级火箭长约 18%、粗约 2.2 倍）；整体下移，下侧助推器底面由 y=-0.56 降到 **y=-0.45**（头顶 y=-0.50、帽层 -0.531，即压在头顶上并略陷入帽层 0.05 格，双手 y=-0.617 托在助推器下方并嵌入 0.17 格）；手部偏移重算为右 `(-2.06400, 0.84759, -1.23764)`、左 `(-1.31400, 0.84759, -1.23764)`（旋转仍 `(-81.8873, 0, -90)`，箭尖朝右）。
  2. `models/item/launch_vehicle.json` 与 `tools/gen_launch_vehicle.py`：其余上下文按新箭体尺寸同步放大——第一人称 `0.45→0.8`（手持约 5.2 格，与原版 4 级 5.15 格相当但更粗）、GUI `0.2→0.27`、地面/展示框 `0.2→0.3`、头部 `0.3→0.45`；旋转与位移不变。
- JOML 验证（模型空间：脚底 y=24、头顶 y=-8）：箭体沿 X 横躺，箭尖 x=-4.875、喷口 x=+4.875，中心线 y=-2.606、z=-0.05；助推器底面 y=-0.45；芯级底面 y=-1.481（头顶上方 0.98 格）；左右手解一致。
- 验证：`build` 通过（157 class）；带 4 前置 `runServer` 冒烟 `Done (2.155s)!`、ERROR 0 条；物品模型 JSON 解析通过；新 dist sha256 `3a6e7d8c0e8ee9cd9206e84d70d6ed1661424c93bf446b2a0f7641d93901ec22`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：放大后的实际观感（是否过大/第一人称是否合适/是否还需再上下微调）需用户截图确认；微调入口：`FLAT_SCALE` 与 `FLAT_OFFSET_*`（重算）、第一人称/GUI 的 JSON `scale`。

### 第三十七轮补充二十二（运载火箭改为调整模型几何，重算头顶平放与第一人称）

- 用户反馈（13:50 截图）：上一轮只是把模型等比例放大到 1.5 倍，“不要单纯的等比例放大，而是要调整模型”，并且“这个模型在第一人称会完全挡住视野”。
- 模型几何重做（`tools/gen_launch_vehicle.py` 的 `BOXES` + 贴图分段，已重新生成 `LaunchVehicleModel.java` 与 `launch_vehicle.png`，预览图 front/side 目视确认）：
  - 芯级 20×100（y -88..12）、级间环 22×6（-94..-88）、橙色载荷整流罩 26×32（-126..-94，前后面各一扇 14×18 货舱门，z=±13..14）、三级头锥 20×8 / 12×7 / 4×4（箭尖 y=-145）、发动机架 20×6（12..18）、三喷口（中心 8×8、两侧 5×6，底 y=26/27）。
  - 左右捆绑助推器 8×66（x -18..-10 / 10..18，y -46..20）+ 两级橙头锥 6×6 / 4×4 + 独立喷口 6×7（底 y=27）；4 片尾翼（x ±18..±24 与 z ±10..±16，y 4..18）。
  - 总包围盒 y -145..+27 → **高 172px（10.75 格）**（旧模型 104px / 6.5 格）；x ±24（含尾翼 48px = 3.0 格，含助推器 36px = 2.25 格）；z ±16。
  - 对比 Ad Astra 原版 4 级火箭：模型 165px、第三人称 `scale 0.8` → 手持长 8.25 格、粗 1.95 格；新模型按 **1.0 倍**直接使用 → 长 10.75 格（+30%）、含助推器粗 2.25 格（+15%）、含尾翼 3.0 格（+54%），不再依赖等比例放大。
- 第三人称平放参数重算（JOML 求解 + 正向验证，`LaunchVehicleItemRenderer`）：
  - `FLAT_SCALE` 1.5 → **1.0**；旋转不变 `(-81.8873, 0, -90)`（箭尖朝右）；手部偏移 右 `(-3.50100, 0.47090, -0.01228)`、左 `(-2.75100, 0.47090, -0.01228)`。
  - 验证结果（模型空间脚底 y=24、头顶 y=-8、帽层 -8.5）：箭尖 x=-5.375、喷口 x=+5.375，中心线 y=-1.090、z=0；**芯级底面 y=-0.465**（压在头顶 y=-0.50 上并陷入 0.035 格，帽层 -0.531 仍高于芯级底面）；助推器底面 y=+0.035（x +0.81..+4.94，位于头左侧下方、不碰肩臂）；尾翼底面 y=+0.41（x +3.94..+4.81）；整流罩底面 y=-0.278（x -4.19..-2.19）。
- 第一人称重做（根因：旧 JSON `scale 0.8 / rot [-10,180,90] / translation [-18,20,0]` 套在新模型上会把火箭横在镜头前 z=-0.26、x 从 -2.36 到 +6.24，完全糊住画面）：
  - `launch_vehicle.json` 与脚本模板的 `firstperson_righthand/lefthand` 改为恒等变换，第一人称改由 `LaunchVehicleItemRenderer` 在手持坐标系中施加（与第三人称同一套解法，左右手分别求解）。
  - 参数：旋转 `(90, 0, -180)`、`FP_SCALE = 0.27`（手持约 2.9 格）、偏移 右 `(-0.14500, -0.11500, -0.50723)`、左 `(-0.12500, -0.11500, -0.50723)`；火箭竖在右肩前、箭尖朝正前方，尾部在画面右下角略出屏。
  - 投影核算（垂直 FOV 70°、16:9，NDC 可见范围 ±1）：整个轮廓 x ∈ [0.083, 1.084]、y ∈ [-1.425, -0.125]，即全部落在屏幕右下半区，离屏幕中心最近的轮廓点在中心右侧 8%、下方 12.5%，准星与画面中心完全无遮挡；左手为镜像位置（x ∈ [-1.084, -0.083]）。
- 其余上下文按新模型重新换算（保持与旧模型相同的视觉大小与位置，按旧/新包围盒中心补偿）：
  - 地面 `scale 0.3 → 0.1814`、`translation [2.95, 5.83, 2.95]`；展示框 `0.3 → 0.1814`、`[1.95, 1.33, 0.95]`；头盔 `0.45 → 0.2721`、`[3.92, 14.74, 3.67]`。
  - GUI：`scale 0.27 → 0.0877`、`translation [1.15, -3.81, 2.10]`（旋转 `[-41, -170, -26]` 不变）；旧值在新模型上投影高度约 2.65 单位（42px）会溢出 16px 格子，新值投影包围盒 0.67×0.86 单位（约 11×14px）正好放进快捷栏格子。
- 验证：`compileJava` 通过；`build` 通过（157 class）；带 4 前置 `runServer` 冒烟 `Done (2.034s)!`、ERROR 0 条；`launch_vehicle.json` 与脚本模板解析一致；新 dist sha256 `2055f95e33179175e2b3ecda7d72e2c608257675e3b365867fa6d85476eb4aa5`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：新模型在第三人称/第一人称/GUI 的实际观感需用户截图确认；微调入口：`LaunchVehicleItemRenderer` 的 `FLAT_SCALE`/`FLAT_OFFSET_*`、`FP_SCALE`/`FP_OFFSET_*`/`FP_ROT_*`，以及 JSON 的 `gui`/`ground`/`fixed`/`head`。

### 第三十七轮补充二十三（修正第一人称渲染链：引擎的 translate(-0.5) 在 renderByItem 之前）

- 用户反馈（13:59 两张截图）：第二、第三人称已正确（火箭平放在头顶、尺寸明显大于 4 级火箭），但第一人称“成啥了都”——火箭落在画面正中下方、几乎贴在准星下，还偏大。
- 排查：对第一人称截图做逐行剪影量测（1366×728，真实视口中心由准星定位为 (684, 375.5)，垂直 FOV 70°、宽高比 1.819）：截图里火箭轴线在 x≈-0.085、y≈-1.135，尾端深度约 1.255，而不是求解器预测的 (0.55, -0.50, -0.62)。
- 根因：`ItemRenderer.render` 的顺序是「应用 JSON 显示变换 → `translate(-0.5, -0.5, -0.5)` → `getCustomRenderer().renderByItem`」，即引擎的 -0.5 平移发生在 `renderByItem` 里的偏移/旋转/缩放**之前**；而上一轮求解器（Sim4）把它当成在缩放之后（`tail()` 里 T(-0.5) 放在 S 之后）。第三人称因为旋转 R_flat 对 (0.5,0.5,0.5) 方向近似不变，误差仅约 0.1 格所以看不出；第一人称旋转为 (90,0,-180)、缩放 0.27，误差被放大成 0.5~0.7 格，火箭被推到画面正中。
- 验证方式：按真实顺序写剪影模拟器（把 24 个盒体逐面投影成逐行 [minx,maxx]），用**旧偏移**模拟的结果与截图逐行吻合（y=510~660 每行左右边界误差 1~2px，宽度 65/71/71/76/119/139/151/162 对截图 66/69/69/75/127/139/150/161），确认引擎顺序判断正确。
- 修改 `LaunchVehicleItemRenderer` 偏移（按真实顺序 `手坐标系 → T(-0.5) → 偏移 → R → S → Rz180 → T(0,-1.501) → 根 (0,25/16)` 重新求解）：
  - 第三人称：右 `(-3.50100, 0.54646, -0.07784)`、左 `(-2.75100, 0.54646, -0.07784)`（旋转 `(-81.8873, 0, -90)`、`FLAT_SCALE = 1.0` 不变）；正向验证箭尖 x=-5.375 / 喷口 +5.375 / 中心线 y=-1.090 / 芯级底 y=-0.465 / 助推器底 +0.035 / 尾翼底 +0.410，与设计值完全一致（比上一版更精确）。
  - 第一人称：右 `(0.49000, 0.52000, 0.12777)`、左 `(0.51000, 0.52000, 0.12777)`（旋转 `(90, 0, -180)`、`FP_SCALE = 0.27` 不变）；正向验证尾端中心 (0.55, -0.50, -0.62)、箭尖 (0.55, -0.50, -3.52)。
  - 剪影复核（真实顺序 + 新偏移，1366×728、FOV 70）：轮廓 NDC x ∈ [0.081, 0.972]、y ∈ [-0.121, -0.936]，全部位于画面右下半区；最靠近画面中心的点是右 8.1%、下 12.1%，准星与画面中心无遮挡；尾部在右下角略出屏。左手为镜像位置（x ∈ [-0.972, -0.081]）。
- 验证：`build` 通过（157 class）；带 4 前置 `runServer` 冒烟 `Done (2.045s)!`、ERROR 0 条；新 dist sha256 `a0771275af0919b84535d77266c0c2f828da722d9767559f6048eb4e9d8055ac`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：修正后的第一人称观感需用户截图确认；若想再往右/往下/调大小，改 `LaunchVehicleItemRenderer` 的 `FP_OFFSET_*` / `FP_SCALE`（注意偏移要按真实顺序求解，即在设计位置基础上加 `(0.5,0.5,0.5)` 再减 `s·R_t·anchor` 相关项，建议直接用求解器重算）。

### 第三十七轮补充二十四（第一人称改为“头顶横放、屏幕上方部分遮挡”，对齐 Ad Astra）

- 用户反馈（14:0x）：第一人称“怎么拿在手上跟手持的一样”——当前竖持在右肩前像普通手持物；第二、三人称没问题，要求第一人称“就在上面有一部分遮挡就可以了，就跟 Ad 的一样，拿火箭的时候整个屏幕上方有部分遮挡”。
- 参照量测：Ad Astra 4 级火箭第一人称（JSON `rotation [80,180,90]`、`translation [-25,20,6]`、`scale 0.5`）按真实渲染链投影，火箭横在头顶上方、贯穿全宽，覆盖屏幕顶部 y 0..286px（共 728px，约 26.4% 面积），NDC y 1.00→0.21。
- 方案：旋转 `rotationXYZ(0, 0, -90)`（模型 x→+Y 上、y→-X 即箭尖朝右、z→+Z 朝观察者），火箭水平横在头顶上方、箭尖朝右；`FP_SCALE = 0.38`（4.1 格）；设计位置 `T0 = (-0.70, 0.68, -1.15)`（火箭中心线高 0.68、距眼 1.15 格，箭尖 x = 1.342 位于屏幕右缘内侧）。
- 按真实第一人称链（手 `translate(±0.56, -0.52, -0.72)` → 引擎 `translate(-0.5)` → 偏移 → 旋转 → 缩放）求解偏移：
  - 右 `(-2.13788, 1.70000, 0.07000)`、左 `(-1.01788, 1.70000, 0.07000)`（左手手位 x 为 -0.56，故偏移 +1.12）。
  - 剪影复核（1366×728、FOV 70°、24 盒体像素级覆盖率）：覆盖率 28.4%，像素范围 x[0..1327]、y[0..258]（顶部约 35% 屏高），NDC x [-1.00..0.94]、y [1.00..0.29]；箭尖 NDC (0.938, 0.845) 完整可见，火箭横贯屏幕上方、下半屏（含准星与中心）完全无遮挡；左右手结果一致。
- 修改 `LaunchVehicleItemRenderer`：`FP_ROT_X_DEG = 0`、`FP_ROT_Z_DEG = -90`、`FP_SCALE = 0.38`、`FP_OFFSET_RIGHT/LEFT` 如上；类 Javadoc 同步更新。第三人称 `FLAT_*` 未动。
- 验证：`build` 通过；带 4 前置 `runServer` 冒烟 `Done (2.012s)!`、ERROR 0 条；新 dist sha256 `48119468e4d85a79b7d0d1c2c009abfd0afe3a1fea51a2453e0af4f3d3b1f5ed`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：新第一人称观感需用户截图确认；微调入口：`LaunchVehicleItemRenderer` 的 `FP_SCALE`/`FP_OFFSET_*`（偏移需按真实顺序重算，或用 `Design.java` 改 `T0` 重新求解）/`FP_ROT_*`。

### 第三十七轮补充二十五（第一人称火箭右移：中点对齐屏幕中心）

- 用户反馈（14:22 截图）：“把火箭再往图片的右方移一点，让火箭的中间部分在屏幕中间应该就差不多了”。截图里火箭中点投影在 x≈376px，屏幕中心 683px，偏左 307px。
- 视口校准：截图 1366×728 顶部约 22px 为窗口标题栏，真实视口 1366×706、准星中心 (683, 375)、垂直 FOV 70° → 焦距 504.1px。用该视口重跑轮廓模拟，与截图逐行误差 ≤1px（如 y=142：截图右缘 1251 vs 预测 1252；y=202：1105 vs 1105；y=252 底部 325 vs 326），确认模拟器与实机一致。
- 方案：只改设计位置 `T0.x`：`-0.70 → 0.00`（`T0 = (0.00, 0.68, -1.15)`，`s = 0.38`、`rotationXYZ(0, 0, -90)` 不变），火箭中点（模型 y=-59）落在视图 x=0 即屏幕水平中心。
- 新偏移（按真实链重解）：右 `(-1.43788, 1.70000, 0.07000)`、左 `(-0.31788, 1.70000, 0.07000)`。
- 复核（1366×706 视口、24 盒体）：覆盖率 32.5%，遮挡范围 x 全宽 [0..1365]、y [22..327]（顶部约 43% 屏高，底部为左侧尾翼/助推器前端）；箭尖与尾端对称出屏（NDC x ±1.427），中点 NDC x = 0；准星 (683,375) 未遮挡，中下部无遮挡。
- 验证：`build` 通过；带 4 前置 `runServer` 冒烟 `Done (2.227s)!`、ERROR 0 条；新 dist sha256 `1a62150479258fbe2334bd4b3c4c6dfc7e82e72a22526cea066b5f1742e5cc0a`，测试服与用户客户端 `mods/` 均已同步。

### 第三十七轮补充二十六（单方块机器点击进度条跳 JEI 配方）

- 用户确认（14:34）：「已知缺口」一中的功能（JEI/EMI 填充按钮与提示、粉碎机、投影选择界面与 G 键、Jade 幽灵方块 HUD、传送带/转台动画、其余多方块搭建、运载火箭 GUI/掉落物/展示框/头盔立体模型）全部实机确认通过。
- 新需求：给单方块工作方块也加上“点击进度条查看该工作方块生产的对应配方”。
- 实现（与控制器点击进度条同一套路径）：
  - `JeiCompat.openMachineRecipes(MachineBlock.Kind)` → `AdAstraJeiPlugin.openMachineRecipes(kind)`：按机器类型映射 JEI 分类并 `runtime.getRecipesGui().showTypes(...)`：FRAME_CUTTER→`frame_cutter`、LAVA_FURNACE→`lava_furnace`、FLUID_TRANSPOSER→`fluid_transposer`、ELECTROLYZER→`electrolyzer`、CRUSHER→`crusher`（均为该机器自己的产物配方分类）。
  - `MachineScreen.mouseClicked`：左键命中进度条矩形（上下各放宽 2px，与控制器一致）且 JEI 已加载/就绪时打开并消费点击；JEI 未安装或未就绪时回退到原逻辑。
  - `MachineScreen` 进度条悬停提示追加 `gui.ad_astra_dyson.structure_recipes.hint`（“点击进度条在 JEI 中查看配方”）。
- 验证：`build` 通过；带 4 前置 `runServer` 冒烟 `Done (1.966s)!`、ERROR 0 条；新 dist sha256 `95df8a6566434b4232d6de88b084deabd75c9fc353efb3d01c317b834f09e507`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：客户端实际点击 5 台机器进度条跳 JEI 的画面需实机确认。

### 第三十七轮补充二十七（修复装配台 JEI 配方页输入/输出重叠：动态列布局）

- 用户反馈（14:45 截图）：高级工程师装配台 JEI 页里“运载火箭的输出与输入材料叠在一起”，并问左上角为什么有控制器图标。
- 根因：JEI `ProcessCategory` 与 EMI `ProcessEmiRecipe` 原为固定 154×56 布局（输入从 x=4 每列 20px、最多按 3 列预留，输出固定在 x=94）；装配台配方有 6 个物品输入（x=4..104），第 6 个“火箭控制核心装配台”正好压在 x=94 的输出槽上。
- 修复（JEI + EMI 同步）：按该分类内最宽配方动态计算列数：`inCols = max(3, 最大输入数)`、`outCols = max(2, 最大输出数)`、`arrowX = 4 + inCols*20 + 2`、`outX = arrowX + 28`、`width = max(154, outX + outCols*20 + 20)`。装配台：inCols 6 → arrowX 126、outX 154、宽 214（输入 x=4..104、箭头 126、输出 154，不再重叠）；其余单输入/单输出分类列数不变，仍为 154×56，观感与原版一致。
- 关于“控制器”图标：JEI 左上角紫色方块是该分类的图标兼“合成站（催化剂）”标签，即搭多方块时放置的“高级工程师装配台控制器”（`registerRecipeCatalysts` 注册），用于标示此配方分类归属的结构，不是配方材料；配方第 6 个材料是“火箭控制核心装配台”（蓝色屏方块）。
- 验证：`build` 通过（EMI 插件仅有过时 API 提示）；带 4 前置 `runServer` 冒烟 `Done (2.108s)!`、ERROR 0 条；新 dist sha256 `34e39e3bab080fa2e0d6db624a19fabf8e83f430abece2f19e448aa4f4260d79`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：JEI 实际画面需用户实机确认（EMI 未安装未实测）。**14:59 用户实机确认：装配台 JEI 页输入/输出不再重叠，OK。**

### 第三十七轮补充二十八（JEI/EMI 拖拽填充、配方页耗时能耗、进度条百分比/剩余时间、EMI 分类名）

- 用户需求（15:05）：① JEI/EMI 拖拽填充；② JEI 配方页补充信息（耗时/能耗）；③ 机器界面进度信息；④ 修 EMI 下本模组分类显示注册名而非名称的问题。
- ① 拖拽填充：
  - 服务端：新增 `SlotFillPayload(pos, stack)`（`ad_astra_dyson:slot_fill`，已注册 playToServer）→ `RecipeFill.applyDragged`：校验距离/打开的菜单/方块实体类型/槽位 `mayPlace`（机器为输入槽 0，可填充接口仓为 27 个物品格），从背包移入该物品**最多一组（64）**，容量按槽位剩余空间模拟，`fillDragged` 复用 `takeFromPool`/`insertInto`；客户端入口 `RecipeFill.requestDragged`。
  - JEI：`JeiGhostFillHandlers`（`IGhostIngredientHandler<MachineScreen>` 目标=输入槽；`IGhostIngredientHandler<HatchScreen>` 目标=每个可接受该物品的物品格，坐标 `guiLeft+slot.x` 绝对屏幕坐标），在 `registerGuiHandlers` 注册。
  - EMI：`AdAstraEmiPlugin` 注册 `addDragDropHandler(MachineScreen.class, MachineDragDropHandler)` / `HatchDragDropHandler`（`EmiDragDropHandler.BoundsBased`，按槽位 Bounds 高亮并回调 `RecipeFill.requestDragged`）。
- ② 配方页补充信息：`IntegrationContent.MachineProcess` 新增 `ticks`、`energyPerTick` 字段（数据取自运行时表：框架切割 40t/20、熔岩炉按 MeltRecipe 100t/20 与 80t/20、转置机 灌桶 20t/10、灌管 40t/10、倒空 20t/0、电解 100t/40、框架组装 200t/25、太阳帆组装 150t/20、燃料塔 200t/50、装配台 400t/50、拆解 100t/20；粉碎机常量 40t/20），并新增 `secondsText`。JEI `ProcessCategory` 高度 56→64、底部 y=52 画“耗时 X · Y FE/t”（不耗电显示“耗时 X（不耗电）”）；`CrusherCategory` 高度 40→46、y=34 画 40t/20。EMI `ProcessEmiRecipe` 同步：有耗时的配方高度 64 并 `addText` 同一文案；粉碎锤页（CRUSHING）不显示。
- ③ 进度条信息：`GuiRenderHelper.progressLines` 生成“进度：45%（18 / 40 t）”“剩余时间：1.1 秒”（`maxProgress<=1` 时“进度：待机”），`MachineScreen` 与 `ControllerScreen` 的进度条 tooltip 均改用该辅助（控制器保留发射矩阵流体/发射台倒计时特例）。新增中英文语言键各 18 个（进度 3 个、配方耗时 2 个、EMI 分类名 12 个、其余对齐），中英各 327 键。
- ④ EMI 分类名：EMI `EmiRecipeCategory.getName()` 读取 `emi.category.<namespace>.<path>`；补全 12 个 `emi.category.ad_astra_dyson.*` 中英文名称（粉碎、粉碎机、框架切割机、熔岩炉、流体转置机、电解机、框架组装机、太阳帆组装机、燃料塔、装配台、拆解机、多方块结构），不再显示注册名。
- 顺带：修正 `MachineBlockEntity`/`MachineScreen`/`MachineMenu` 注释 “four single-block machines” → “five”。
- 验证：`build` 通过；带 4 前置 `runServer` 冒烟 `Done (2.003s)!`、ERROR 0 条；新 dist sha256 `18b7029b9bd3826a0e9181faac4982d2d1e6db992b7151dce6ecd01abf837e8e`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：JEI 拖拽高亮/落点、配方页底部文案排版、进度条提示需用户实机确认；EMI 侧（分类名、拖拽、文案）未装 EMI 未实测。**15:27 用户实机确认：JEI 拖拽填充、配方页耗时/能耗文案、进度条百分比/剩余时间提示全部正常（EMI 侧仍未实测）。**

### 第三十七轮补充二十九（载荷实体显示名：Jade/指针指向显示模块名而非注册名）

- 用户反馈（15:19）：指针指向放下来的框架实体 / 太阳帆实体时显示注册名而非名称。
- 根因：本模组只有 `ad_astra_dyson:payload_module` 一个实体类型（框架/太阳帆共用，`DATA_MODULE` 同步区分），`PayloadModuleEntity` 未重写显示名且没有 `entity.ad_astra_dyson.payload_module` 语言键；Jade `ObjectNameProvider` 取 `entity.getDisplayName()` / `getName()`，默认返回未翻译的 `entity.ad_astra_dyson.payload_module`。
- 修复：`PayloadModuleEntity` 重写 `getDisplayName()` 返回 `moduleStack().getHoverName()`（框架→“轨道框架模块”，太阳帆→“太阳帆模块”）；语言文件补兜底键 `entity.ad_astra_dyson.payload_module`（载荷模块 / Payload Module），中英各 328 键。
- 顺带核查：71 个方块状态、103 个物品模型的语言键全部齐全（7 个缺失的方块状态为流体，使用 `fluid_type.ad_astra_dyson.*` 键已存在）。
- 验证：`build` 通过；带 4 前置 `runServer` 冒烟 `Done (2.024s)!`、ERROR 0 条；新 dist sha256 `232a90a1e5189eee7f7a4e54b5790800b371fc936a1132b4e6ea8acafb5701d7`，测试服与用户客户端 `mods/` 均已同步。
- 未验证：Jade 实际悬停显示需用户实机确认。**15:27 用户实机确认：载荷实体悬停显示模块名正常。**

## 已知缺口 / 未验证项

**已由用户在客户端/测试服实机确认（2026-12-27）**：戴森环主世界/空间站渲染、激光接收器与高级激光接收器界面/发电、
凛冰管道缓存、转台界面布局、多人联机清单（双人同步、太阳环共享进度、21 亿发电预算、跨维度强加载、`stop` 重启持久化、
并发操作、拆结构、日志无异常）、发射矩阵限定太阳空间站维度的界面警告与实体退回提示；燃料合成塔双流体输入仓新布局的
投影/JEI 显示与旧存档补仓重建、发射矩阵流体输入仓校验、发射台/空间站接收模块无物品输出仓及旧存档兼容；
与 Mekanism 通用电缆混接时能量传输正常；客户端界面目视（贴图/文字/按钮/悬停提示）、JEI/EMI 配方填充按钮与提示文本、
粉碎机、投影结构选择界面与 `G` 键、Jade 幽灵方块 HUD、传送带滚动动画与转台圆盘、其余多方块结构实际搭建、
运载火箭非手持场景（GUI 图标/掉落物/展示框/头盔）也均已实机确认（14:34）。以下为仍未验证或待完善的项：

- 机器与仓的右键快速交互保留；JEI/EMI 配方查看、信息页与 +/填充按钮已实现，补充二十八的 JEI 拖拽填充、配方页耗时/能耗文案、进度条百分比/剩余时间与补充二十九的载荷实体显示名已于 15:27 实机确认；EMI 侧（分类名、拖拽、文案）未装 EMI 未实测。
- 单方块机器点击进度条跳 JEI 配方（补充二十六）已在同一版本随装配台修复后确认。
- 旧存档升级未做全面迁移测试（仅确认了本轮涉及的燃料塔补仓重建、发射矩阵补流体仓、发射台/空间站接收旧仓保留）。
- 完整生存通关流程（材料链与数值节奏）待玩家反馈后再调整。
- 没有固化的自动化测试：目前靠临时服务端自检脚本（跑完即删）验证，尚未整理成可重复运行的 gametest/单元测试。
- 语言只有中/英；凛冰管道没有专属缓存显示（设计取舍）；与其它管道/能量模组的混接仅实测了 Mekanism 通用电缆。
