# 产品电子说明书系统 Demo（Java 21 + Swing + Spring）

依据《产品电子说明书系统软件设计说明书》（第8组 · 实验五）实现的 **UC-01「查阅电子说明书」桌面版**。
技术栈：**Java 21 · Swing（FlatLaf 社区主题）· Spring（IoC 容器管理领域服务分层）· Jackson**。

## 运行

```bash
# 打包（首次需联网拉取依赖；仓库已内置便携 Maven 与本地仓库）
export JAVA_HOME=$(/usr/libexec/java_home)
./.tools/maven/bin/mvn -Dmaven.repo.local=.tools/repo package -DskipTests

# 启动图形界面
java -jar target/product-manual-demo-1.0.0.jar

# 可选参数
java -jar target/product-manual-demo-1.0.0.jar --dark          # 深色主题
java -jar target/product-manual-demo-1.0.0.jar --lang=en       # 英文界面
java -jar target/product-manual-demo-1.0.0.jar --chapter=c-faq # 启动后打开指定章节
java -jar target/product-manual-demo-1.0.0.jar --smoke         # 无界面自检（11项 PASS）
java -jar target/product-manual-demo-1.0.0.jar --shot=out.png  # 截取主窗口保存 PNG 后退出
```

## 与设计说明书的对照

| 设计章节 | Demo 落实 |
|---|---|
| 2.1 分层组件化 | `ReaderFrame`(界面) → 编排(打开章节/切语言/检索) → `ChapterService`/`SearchService`/`I18nService`/`AnalyticsService`(领域服务 @Service) → `DataAdapter`(数据适配 @Repository)；容器：`AnnotationConfigApplicationContext(AppConfig)` |
| 2.4 统一接口契约 | `Result<T>`：`ok=true → {data, releaseId}`；`ok=false → {code, message, retryable}`（NOT_FOUND / EMPTY_QUERY / CONTENT_LOAD_FAILED） |
| 3.3 目录与定位 | JTree 三级目录、面包屑、程序化选中抑制反向事件、块定位 + 闪烁高亮 |
| 3.4 检索 | 250ms 防抖 + Enter 立即、`5×标题+2×步骤FAQ+正文+10×完整短语` 排序、摘要 ±30 字、无结果词频推荐 1–5 条、requestId 过期丢弃 |
| 3.5 多语言 | 中/EN 一键切换、视口相对比例锚点恢复位置、FAQ 展开状态按 blockId 保持、缺译文回退中文并显示提示条（BR-02，样例：`b-im-text` 英文缺失） |
| 3.6 媒体 | 图片点击放大模态层（Esc/点击关闭）、部件图热点跳转部件说明、视频封面点击加载 + 六项控制（播放/暂停、±10秒、拖动、重播、音量、全屏；Timer 计时模拟）、动画帧序列循环（anim_0..3） |
| 3.7 指引/反馈/统计 | GuideDialog 复用正文步骤（重进从头、边界禁用、进度条）；FeedbackDialog 10–500 字校验 → `logs/feedback.json`（pending → acked）；事件追加 `logs/events.jsonl`（eventId 幂等） |
| 3.8/3.9 界面 | FlatLaf 顶栏（品牌、搜索、语言、指引、反馈、主题、releaseId 徽章）、三级警示条（图标+文字+左色条）、深色/浅色主题（偏好持久化） |
| 4 数据设计 | `content/release.json` 与说明书 4.3 结构一致（schemaVersion/manual/chapters/blocks/media/i18n/chapterTitleDict/uiDict/features）；支持外部文件覆盖内置发布包（模拟发布新版本） |

## 无界面自检

```bash
java -Djava.awt.headless=true -jar target/product-manual-demo-1.0.0.jar --smoke
```

覆盖：发布包加载、中文/英文检索排序、摘要边界、空查询契约、无结果推荐 1–5 条、
BR-02 缺译文回退标记、完整语料无回退标记、统计落盘、反馈落盘并 acked。共 11 项，全部 PASS。

## 验证截图

`.shots/` 内为 `--shot` 模式输出：`main.png`（浅色概述）、`install.png`（步骤卡）、
`safety_light.png`（三级警示）、`faq_dark.png`（深色 FAQ）、`media_dark.png`（视频/动画）、`en_install.png`（英文）。

## 说明

- 图片为 Pillow 生成的占位 PNG（`src/main/resources/assets/`）；视频为演示模式计时模拟，实际应接入 MP4 H.264（Swing 侧可用 JavaFX/JMF 或外部播放器）。
- Maven 与依赖仓库已本地化于 `.tools/`（apache-maven-3.9.9 + repo），离线可重建。
- 事件与反馈写入运行目录 `logs/`；日志写入失败不影响阅读（非阻断统计）。
- Web 版 demo（HTML/Tailwind）保留于同级 `../demo/`，两版共用同一发布包数据契约。
