# 产品电子说明书系统（Java 21 · Swing 极简无框版 · Spring IoC）

依据《需求规格说明书》与《产品电子说明书系统软件设计说明书》采用 **增量模型** 分阶段构建。

## 当前进度：增量 1 — 基础文字说明书（`UR-01 ~ UR-04`）

- **阶段 0（架构与极简无框视觉底座）**：Spring 四层装配（`ReaderFrame` / `ReaderState` / `ChapterService`·`I18nService` / `DataAdapter`）、统一 `Result<T>` 契约、Apple Support / VitePress 无框留白视觉体系（零描边幽灵按钮、1px 细线分隔、3px 侧栏激活指示条）。
- **`UR-01` 产品概述与参数**：顶栏固定展示产品名称与型号；首页展示产品用途、核心性能指标与 **10 项无框细线双列技术规格表**（含电压、功率、面积、CADR、CCM、噪音、温湿度、尺寸、净重）。
- **`UR-02` 功能与部件说明**：覆盖全部 7 大核心部件、触控按键与四色灯环；每项均包含**所在位置、功能作用、操作提示**三要素；支持顶部部件快速索引锚点一键跳转并柔和闪烁高亮。
- **`UR-03` 安全注意事项**：独立成章，按 **警告（WARNING）/ 注意（CAUTION）/ 提示（NOTE）** 三级左色条与纯矢量图标区分，警告级固定排在章首。
- **`UR-04` 文字排版可读性**：章节树 ≤ 3 级，正文 `15px`、`1.6` 倍行距（`> 1.5` 倍标准），关键要点采用圆点列表与左侧细时间轴组织。

## 运行命令

```powershell
$env:JAVA_HOME = "D:\09_Environment\Java\zulujdk21"
.\.tools\maven\bin\mvn.cmd -Dmaven.repo.local=.tools\repo package -DskipTests

# 启动主程序
& "$env:JAVA_HOME\bin\java.exe" -jar target\product-manual-demo-1.0.0.jar

# 可选参数
& "$env:JAVA_HOME\bin\java.exe" -jar target\product-manual-demo-1.0.0.jar --dark
& "$env:JAVA_HOME\bin\java.exe" -jar target\product-manual-demo-1.0.0.jar --chapter=c-parts --anchor=b-part-4
& "$env:JAVA_HOME\bin\java.exe" -jar target\product-manual-demo-1.0.0.jar --smoke
```
