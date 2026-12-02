# 产品电子说明书系统 Demo

依据《产品电子说明书系统软件设计说明书》（第8组 · 实验五）实现的 UC-01「查阅电子说明书」静态演示，纯 HTML/CSS/JavaScript + 静态 JSON（以 `content/manifest.js` 模拟发布包），零依赖、无需构建。

## 运行方式

- **直接打开**：双击 `index.html`（对应说明书 2.3 的"直接文件兼容模式"，数据以 `data-bundle.js` 形式脚本载入）。
- **推荐 HTTP 方式**：在本目录执行 `python3 -m http.server 8080`，浏览器访问 `http://localhost:8080`。

## 已实现的设计要点

| 设计章节 | Demo 落实 |
|---|---|
| 2.1 分层组件化 | DataAdapter → Chapter/I18n/Search/Media/Analytics 服务 → App 控制器 → 视图 |
| 2.4 统一接口契约 | `Promise<Result<T>>` 风格：`{ok, data, releaseId}` / `{ok:false, error:{code,message,retryable}}` |
| 3.3 目录与定位 | 三级目录树、面包屑、`scroll-margin-top` 预留顶栏、点击高亮、URL hash 记录章节/语言 |
| 3.4 检索 | 当前发布包索引、250ms 防抖 + Enter 立即、`5×标题+2×步骤FAQ+正文+10×短语` 排序、±30字摘要、`mark` 高亮（textContent 构建，不拼 HTML）、无结果编辑距离/词频推荐 1–5 条 |
| 3.5 多语言 | 中文/English、PositionAnchor 相对比例恢复位置、缺失译文回退中文并段内提示（BR-02，演示样例：`b-im-text` 英文故意缺失） |
| 3.6 媒体 | 图片模态层放大（Esc/关闭退出）、结构标注热点跳转部件说明、视频封面延迟加载 + 六项控制（演示模式模拟计时）、动画占位 |
| 3.7 指引/反馈/统计 | 分步指引复用正文步骤（重进从头）、反馈 10–500 字校验 + "已保存，待同步"、事件先写本地队列（localStorage 简化 IndexedDB）并在控制台打印 |
| 3.8/3.9 界面 | 顶栏固定、左目录可折叠、正文 max-width 40em、行距 1.6、三级警示（色条+图标+文字）、窄屏目录抽屉 + 控件换行 |
| 4 数据设计 | schemaVersion / manual / chapters / blocks / media / i18n / chapterTitleDict / uiDict 与说明书 4.3 示例结构一致；releaseId 显示在顶栏（C14） |

## 说明

- 所有图片、视频均为占位素材（SVG）；视频为演示模式计时模拟，实际应替换为 MP4 H.264 文件。
- 演示数据无真实产品参数对应关系，仅验证契约（说明书 4.3）。
- 统计队列可用控制台执行 `AnalyticsService.dump()` 查看；反馈保存在 `localStorage` 的 `pes_feedback`。
