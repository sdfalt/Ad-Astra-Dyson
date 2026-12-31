# Campus Deco — 模组开发环境

用于给服务器做**装饰方块**（空调外机、雨棚、配电箱、栏杆等）的独立 NeoForge 模组。

- 目标版本：**Minecraft 1.21.1 / NeoForge 21.1.x**
- 编译用 API：`libs/neoforge-21.1.252.jar`（mojmap，和服务器运行环境一致）
- 输出：`build/libs/campusdeco-1.0.0.jar`（客户端 + 服务端同一份）

---

## 一、目录结构

```
campusdeco/
├── build.ps1                 构建脚本（javac + jar）
├── libs/                     编译用 classpath（88 个 jar，含 NeoForge 开发包）
├── src/main/java/
│   └── com/example/campusdeco/
│       ├── CampusDeco.java           模组入口 @Mod
│       └── registry/
│           ├── ModBlocks.java        方块注册
│           ├── ModItems.java         物品注册（方块物品）
│           └── ModCreativeTabs.java  创造模式标签页
├── src/main/resources/
│   ├── META-INF/neoforge.mods.toml   模组元数据
│   ├── assets/campusdeco/
│   │   ├── blockstates/              方块状态 → 模型
│   │   ├── models/block|item/        模型 JSON
│   │   ├── textures/block/           16×16 贴图
│   │   └── lang/                     中英文
│   └── data/campusdeco/
│       ├── recipe/                   合成配方
│       └── loot_table/blocks/        掉落表
└── build/                    构建产物（自动生成）
```

## 二、构建

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1 -Clean
```

成功后输出：

```
BUILD OK -> E:\workspace\campusdeco\build\libs\campusdeco-1.0.0.jar
```

## 三、安装 / 测试

把 jar **同时**放进：

- 服务端：`D:\NFV26 8 62\NeoF20261122\mods\`
- 客户端：`D:\pcl\.minecraft\versions\1.21.1-26 11 22\mods\`

然后重启服务端和客户端。游戏里创造模式物品栏会多一个「校园装饰」标签页，里面有示例方块。

## 四、新增一个方块的清单

以 `ac_outdoor_unit`（空调外机）为例，需要改 7 个地方：

1. **Java 注册** `ModBlocks.java`
   ```java
   public static final DeferredBlock<Block> AC_OUTDOOR_UNIT = BLOCKS.registerSimpleBlock(
           "ac_outdoor_unit",
           BlockBehaviour.Properties.of().strength(2.0F, 6.0F).noOcclusion());
   ```
2. **物品注册** `ModItems.java`
   ```java
   public static final DeferredItem<BlockItem> AC_OUTDOOR_UNIT = ITEMS.registerSimpleBlockItem(ModBlocks.AC_OUTDOOR_UNIT);
   ```
3. **创造标签页** `ModCreativeTabs.java` 的 `displayItems` 里加一行 `output.accept(...)`
4. **blockstate** `assets/campusdeco/blockstates/ac_outdoor_unit.json`
5. **模型** `assets/campusdeco/models/block/ac_outdoor_unit.json`（自定义形状用 `elements`，可做成半格厚挂墙）
6. **贴图** `assets/campusdeco/textures/block/ac_outdoor_unit.png`（16×16）
7. **掉落表** `data/campusdeco/loot_table/blocks/ac_outdoor_unit.json` + **配方** `data/campusdeco/recipe/ac_outdoor_unit.json`

## 五、为什么不用 Gradle？

`maven.neoforged.net` 在这台机器上**连接超时**（TCP 能连、HTTP 无响应），Gradle 无法解析 ModDevGradle 插件和 NeoForge 依赖。

所以改用**离线方案**：

- 复用旧工程 `E:\workspace\制作我的世界Java版模组\build\moddev\artifacts\neoforge-21.1.252.jar`（这是 MDG 生成好的 mojmap 合并包，含 Minecraft + NeoForge 全部类）
- 加上服务器 `libraries/` 里的依赖 jar
- 直接 `javac` + `jar` 打包

**限制**：没有 datagen、没有 `runClient`、加第三方依赖要手动往 `libs/` 放 jar。做装饰方块完全够用。

> 如果以后网络恢复，可以把 `libs/` 换成正规的 Gradle + ModDevGradle 工程。

## 六、版本说明

- 编译用的是 **21.1.252** 的 API，运行在 **21.1.265** 的服务器上没问题（同一 21.1 线，向后兼容）
- `neoforge.mods.toml` 里声明 `versionRange="[21.1.0,)"`，所以 21.1.x 任何版本都能加载
