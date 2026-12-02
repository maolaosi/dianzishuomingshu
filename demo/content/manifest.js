/* 发布数据包（演示样例，模拟 releases/{releaseId}.json）
 * 结构遵循设计说明书 4.2/4.3：schemaVersion、manual、chapters、blocks、media、i18n、chapterTitleDict、uiDict、features
 * 直接文件兼容模式：以 data-bundle.js（window.PUBLISHED_DATA）形式载入 */
window.PUBLISHED_DATA = {
  schemaVersion: "1.0",
  releaseId: "r-demo-01",
  manual: {
    manualId: "m-demo",
    productName: "云净智能空气净化器",
    model: "AC-500 Pro",
    purpose: "适用于家用场景的空气过滤与净化",
    version: "V1.2",
    status: "published",
    parameters: [
      { name: "额定电压", value: "220 V ~/50 Hz" },
      { name: "额定功率", value: "45 W" },
      { name: "适用面积", value: "30–45 m²" },
      { name: "颗粒物 CADR", value: "400 m³/h" },
      { name: "甲醛 CADR", value: "180 m³/h" },
      { name: "噪音", value: "32–54 dB(A)" },
      { name: "整机尺寸", value: "300 × 300 × 680 mm" },
      { name: "净重", value: "7.5 kg" }
    ]
  },
  features: { search: true, i18n: true, guide: true, feedback: true, media: true },
  chapters: [
    { chapterId: "c-overview", parentId: null, titleKey: "overview", orderNo: 1 },
    { chapterId: "c-parts", parentId: "c-overview", titleKey: "parts", orderNo: 1 },
    { chapterId: "c-safety", parentId: null, titleKey: "safety", orderNo: 2 },
    { chapterId: "c-install", parentId: null, titleKey: "install", orderNo: 3 },
    { chapterId: "c-install-media", parentId: "c-install", titleKey: "installMedia", orderNo: 1 },
    { chapterId: "c-install-guide", parentId: "c-install", titleKey: "installGuide", orderNo: 2 },
    { chapterId: "c-faq", parentId: null, titleKey: "faq", orderNo: 4 },
    { chapterId: "c-trouble", parentId: null, titleKey: "trouble", orderNo: 5 }
  ],
  blocks: [
    /* 概述 */
    { blockId: "b-ov-1", chapterId: "c-overview", type: "text", orderNo: 1 },
    { blockId: "b-ov-2", chapterId: "c-overview", type: "text", orderNo: 2 },
    { blockId: "b-ov-img", chapterId: "c-overview", type: "image", orderNo: 3, mediaId: "img-product" },
    /* 部件 */
    { blockId: "b-part-1", chapterId: "c-parts", type: "text", orderNo: 1 },
    { blockId: "b-part-img", chapterId: "c-parts", type: "image", orderNo: 2, mediaId: "img-parts" },
    { blockId: "b-part-2", chapterId: "c-parts", type: "text", orderNo: 3 },
    /* 安全 */
    { blockId: "b-sf-warn", chapterId: "c-safety", type: "text", orderNo: 1, warningLevel: "warning" },
    { blockId: "b-sf-caution", chapterId: "c-safety", type: "text", orderNo: 2, warningLevel: "caution" },
    { blockId: "b-sf-note", chapterId: "c-safety", type: "text", orderNo: 3, warningLevel: "note" },
    { blockId: "b-sf-2", chapterId: "c-safety", type: "text", orderNo: 4 },
    /* 安装 */
    { blockId: "b-in-step1", chapterId: "c-install", type: "step", orderNo: 1, stepId: "s1", mediaId: "img-step1" },
    { blockId: "b-in-step2", chapterId: "c-install", type: "step", orderNo: 2, stepId: "s2" },
    { blockId: "b-in-step3", chapterId: "c-install", type: "step", orderNo: 3, stepId: "s3" },
    { blockId: "b-in-step4", chapterId: "c-install", type: "step", orderNo: 4, stepId: "s4", mediaId: "img-step3" },
    /* 安装视频 */
    { blockId: "b-im-text", chapterId: "c-install-media", type: "text", orderNo: 1 },
    { blockId: "b-im-video", chapterId: "c-install-media", type: "video", orderNo: 2, mediaId: "vid-install" },
    { blockId: "b-im-anim", chapterId: "c-install-media", type: "animation", orderNo: 3, mediaId: "anim-filter", stepId: "s2" },
    /* 安装指引（向导复用正文步骤 stepId） */
    { blockId: "b-ig-text", chapterId: "c-install-guide", type: "text", orderNo: 1 },
    /* FAQ */
    { blockId: "b-faq-1", chapterId: "c-faq", type: "faq", orderNo: 1, topic: "filter", answerBlockId: "b-faq-1a" },
    { blockId: "b-faq-1a", chapterId: "c-faq", type: "text", orderNo: 11 },
    { blockId: "b-faq-2", chapterId: "c-faq", type: "faq", orderNo: 2, topic: "filter", answerBlockId: "b-faq-2a" },
    { blockId: "b-faq-2a", chapterId: "c-faq", type: "text", orderNo: 12 },
    { blockId: "b-faq-3", chapterId: "c-faq", type: "faq", orderNo: 3, topic: "noise", answerBlockId: "b-faq-3a" },
    { blockId: "b-faq-3a", chapterId: "c-faq", type: "text", orderNo: 13 },
    { blockId: "b-faq-4", chapterId: "c-faq", type: "faq", orderNo: 4, topic: "wifi", answerBlockId: "b-faq-4a" },
    { blockId: "b-faq-4a", chapterId: "c-faq", type: "text", orderNo: 14 },
    /* 排障 */
    { blockId: "b-tr-1", chapterId: "c-trouble", type: "text", orderNo: 1 },
    { blockId: "b-tr-video", chapterId: "c-trouble", type: "video", orderNo: 2, mediaId: "vid-trouble" },
    { blockId: "b-tr-2", chapterId: "c-trouble", type: "step", orderNo: 3, stepId: "t1" }
  ],
  media: [
    { mediaId: "img-product", url: "assets/svg/product.svg", format: "svg", width: 640, height: 420, alt: true },
    { mediaId: "img-parts", url: "assets/svg/parts.svg", format: "svg", width: 640, height: 420, alt: true, hotspots: [
      { x: 0.24, y: 0.42, targetBlockId: "b-part-2" },
      { x: 0.72, y: 0.30, targetBlockId: "b-part-2" }
    ]},
    { mediaId: "img-step1", url: "assets/svg/step1.svg", format: "svg", width: 480, height: 320, alt: true },
    { mediaId: "img-step3", url: "assets/svg/step3.svg", format: "svg", width: 480, height: 320, alt: true },
    { mediaId: "vid-install", url: "", poster: "assets/svg/video-poster.svg", format: "mp4", duration: 185, demo: true },
    { mediaId: "anim-filter", url: "assets/svg/anim.svg", format: "svg", width: 480, height: 320, segments: [
      { stepId: "s2", from: 0, to: 100, loop: true }
    ]},
    { mediaId: "vid-trouble", url: "", poster: "assets/svg/video-poster.svg", format: "mp4", duration: 96, demo: true }
  ],
  chapterTitleDict: {
    "zh-CN": { overview: "产品概述", parts: "部件说明", safety: "安全事项", install: "安装步骤", installMedia: "安装视频与动画", installGuide: "安装指引", faq: "常见问题", trouble: "故障排除" },
    "en": { overview: "Overview", parts: "Parts", safety: "Safety", install: "Installation", installMedia: "Installation Video & Animation", installGuide: "Guided Installation", faq: "FAQ", trouble: "Troubleshooting" }
  },
  uiDict: {
    "zh-CN": {
      searchPlaceholder: "搜索关键词，如：滤网、安装", searchBtn: "搜索", searchResults: "搜索结果", backToReading: "返回阅读",
      noResults: "未找到相关内容", suggestions: "您可能想找：", hits: "处命中",
      missingTranslation: "该段暂未翻译", feedback: "使用反馈", feedbackPlaceholder: "请描述您的问题或建议（10–500字）",
      feedbackSubmit: "提交反馈", feedbackSaved: "已保存，待同步", feedbackAcked: "提交成功", feedbackLenErr: "内容长度须为10至500字",
      guide: "分步指引", guidePrev: "上一步", guideNext: "下一步", guideExit: "退出指引", guideStart: "开始安装指引",
      play: "播放", videoTip: "点击封面加载视频", videoFail: "视频资源加载异常，请稍后重试", imgFail: "图片加载失败，请刷新重试",
      step: "步骤", newVersionTip: "检测到新版本，点击刷新", langTip: "本语言下部分内容暂未翻译，已显示中文",
      close: "关闭", params: "技术参数", demoVideo: "演示模式：此处为视频占位，实际为 MP4 H.264 文件"
    },
    "en": {
      searchPlaceholder: "Search, e.g. filter, install", searchBtn: "Search", searchResults: "Search results", backToReading: "Back to reading",
      noResults: "No results found", suggestions: "You may want:", hits: "hits",
      missingTranslation: "Not yet translated in this language", feedback: "Feedback", feedbackPlaceholder: "Describe your issue (10–500 chars)",
      feedbackSubmit: "Submit", feedbackSaved: "Saved, pending sync", feedbackAcked: "Submitted", feedbackLenErr: "Length must be 10–500 characters",
      guide: "Guided install", guidePrev: "Previous", guideNext: "Next", guideExit: "Exit guide", guideStart: "Start guided install",
      play: "Play", videoTip: "Click poster to load video", videoFail: "Video failed to load, please retry", imgFail: "Image failed to load, please refresh",
      step: "Step", newVersionTip: "New version available, click to reload", langTip: "Some content is not translated yet; Chinese shown instead",
      close: "Close", params: "Specifications", demoVideo: "Demo mode: video placeholder, actual file is MP4 H.264"
    }
  },
  /* 正文双语（blockId + lang 唯一；缺失时按 BR-02 回退默认语言） */
  i18n: [
    { textId: "t-001", blockId: "b-ov-1", lang: "zh-CN", content: "感谢您购买云净智能空气净化器。本机采用四层复合滤网与直流无刷电机，可高效去除颗粒物、甲醛及异味，适用于30至45平方米的家居环境。使用前请完整阅读本说明书。" },
    { textId: "t-001e", blockId: "b-ov-1", lang: "en", content: "Thank you for purchasing the CloudPure Air Purifier. With a four-layer composite filter and a DC brushless motor, it removes particulates, formaldehyde and odors efficiently in rooms of 30–45 m². Please read this manual before use." },
    { textId: "t-002", blockId: "b-ov-2", lang: "zh-CN", content: "本说明书包含产品概述、部件说明、安全事项、安装步骤、常见问题与故障排除。您可通过左侧目录导航，或使用顶部搜索框快速定位内容。" },
    { textId: "t-002e", blockId: "b-ov-2", lang: "en", content: "This manual covers overview, parts, safety, installation, FAQ and troubleshooting. Navigate via the table of contents on the left, or use the search box on top." },
    { textId: "t-003", blockId: "b-part-1", lang: "zh-CN", content: "整机主要部件如下：机身外壳、显示屏与触控面板、四层复合滤网（初效滤层、HEPA滤层、活性炭滤层、精效滤层）、直流无刷电机、涡轮风道、底座与万向轮、遥控器。" },
    { textId: "t-003e", blockId: "b-part-1", lang: "en", content: "Main parts: housing, display and touch panel, four-layer composite filter (pre-filter, HEPA, activated carbon, fine filter), DC brushless motor, turbo duct, base with casters, and remote control." },
    { textId: "t-004", blockId: "b-part-2", lang: "zh-CN", content: "滤网仓位于机身背部：按住两侧卡扣向外拉出后盖即可取出滤网。万向轮便于移动；触控面板可切换风速、模式与定时。图中的标注点可点击查看部件说明。" },
    { textId: "t-004e", blockId: "b-part-2", lang: "en", content: "The filter compartment is at the rear: press the two clips and pull out the rear cover to remove the filter. Casters make it easy to move; the touch panel controls fan speed, mode and timer. Click the hotspots on the image for part details." },
    { textId: "t-005", blockId: "b-sf-warn", lang: "zh-CN", content: "警告：禁止在浴室等潮湿环境或易燃气体附近使用本机；严禁自行拆解电机舱，否则可能导致触电或火灾。" },
    { textId: "t-005e", blockId: "b-sf-warn", lang: "en", content: "WARNING: Do not use in humid places such as bathrooms or near flammable gases. Never disassemble the motor compartment; risk of electric shock or fire." },
    { textId: "t-006", blockId: "b-sf-caution", lang: "zh-CN", content: "注意：移动机器前请先断电；请勿将异物插入出风口；儿童应在成人看护下使用。" },
    { textId: "t-006e", blockId: "b-sf-caution", lang: "en", content: "CAUTION: Unplug before moving the unit. Keep foreign objects out of the air outlet. Children should use under adult supervision." },
    { textId: "t-007", blockId: "b-sf-note", lang: "zh-CN", content: "提示：首次使用或更换滤网后，屏幕上的滤网寿命将自动重新计算；建议每隔3至6个月检查滤网状态。" },
    { textId: "t-007e", blockId: "b-sf-note", lang: "en", content: "NOTE: Filter life recalculates automatically after first use or filter replacement. Check the filter every 3–6 months." },
    { textId: "t-008", blockId: "b-sf-2", lang: "zh-CN", content: "若电源线破损，请停止使用并联系售后服务更换专用软线，不可自行接线。" },
    { textId: "t-008e", blockId: "b-sf-2", lang: "en", content: "If the power cord is damaged, stop using the unit and contact after-sales service for a replacement cord. Do not rewire it yourself." },
    { textId: "t-009", blockId: "b-in-step1", lang: "zh-CN", content: "开箱检查：取出主机、滤网、遥控器与电源线，核对装箱清单；将机器放置在平稳地面，四周预留至少30厘米空间。" },
    { textId: "t-009e", blockId: "b-in-step1", lang: "en", content: "Unpack: take out the unit, filter, remote control and power cord, and check the packing list. Place the unit on level ground with at least 30 cm clearance around it." },
    { textId: "t-010", blockId: "b-in-step2", lang: "zh-CN", content: "安装滤网：按住背部两侧卡扣取下后盖，撕开滤网包装袋，将滤网沿导轨推入机身后扣紧后盖。" },
    { textId: "t-010e", blockId: "b-in-step2", lang: "en", content: "Install the filter: press the clips to remove the rear cover, unwrap the filter, slide it into the rails and reattach the cover." },
    { textId: "t-011", blockId: "b-in-step3", lang: "zh-CN", content: "连接电源：将电源线一端插入机身底部插孔，另一端接入220 V插座，此时屏幕亮起并发出提示音。" },
    { textId: "t-011e", blockId: "b-in-step3", lang: "en", content: "Connect power: plug one end into the socket at the bottom of the unit and the other into a 220 V outlet. The display lights up with a beep." },
    { textId: "t-012", blockId: "b-in-step4", lang: "zh-CN", content: "开机设置：触控电源键开机，选择模式（自动/睡眠/强劲），配对遥控器后即可正常使用。" },
    { textId: "t-012e", blockId: "b-in-step4", lang: "en", content: "Power on: touch the power key, choose a mode (Auto / Sleep / Turbo), pair the remote control and the unit is ready." },
    { textId: "t-013", blockId: "b-im-text", lang: "zh-CN", content: "以下视频完整演示安装过程（约3分钟），动画演示滤网安装片段。点击封面开始加载。" },
    /* 演示缺译文样例：t-013e 故意缺失，验证 BR-02 回退与提示 */
    { textId: "t-014", blockId: "b-ig-text", lang: "zh-CN", content: "如果您是首次安装，可以点击下方按钮，按分步指引逐步完成安装；指引与正文步骤使用同一套编号与配图。" },
    { textId: "t-014e", blockId: "b-ig-text", lang: "en", content: "If this is your first installation, start the guided wizard below. The wizard reuses the same step numbers and images as the manual text." },
    { textId: "t-015", blockId: "b-faq-1", lang: "zh-CN", content: "滤网多久更换一次？" },
    { textId: "t-015e", blockId: "b-faq-1", lang: "en", content: "How often should the filter be replaced?" },
    { textId: "t-016", blockId: "b-faq-1a", lang: "zh-CN", content: "一般情况下每6至12个月更换一次；屏幕滤网图标闪烁时提示需要更换。更换后长按滤网键3秒复位寿命计数。" },
    { textId: "t-016e", blockId: "b-faq-1a", lang: "en", content: "Usually every 6–12 months; replace it when the filter icon blinks. After replacement, hold the filter key for 3 seconds to reset the counter." },
    { textId: "t-017", blockId: "b-faq-2", lang: "zh-CN", content: "可以使用第三方滤网吗？" },
    { textId: "t-017e", blockId: "b-faq-2", lang: "en", content: "Can I use third-party filters?" },
    { textId: "t-018", blockId: "b-faq-2a", lang: "zh-CN", content: "建议使用原装复合滤网。第三方滤网可能影响净化效率并产生异响，且不在保修范围内。" },
    { textId: "t-018e", blockId: "b-faq-2a", lang: "en", content: "We recommend original composite filters. Third-party filters may reduce efficiency, cause noise, and are not covered by the warranty." },
    { textId: "t-019", blockId: "b-faq-3", lang: "zh-CN", content: "机器运行噪音变大怎么办？" },
    { textId: "t-019e", blockId: "b-faq-3", lang: "en", content: "The unit is noisier than usual. What should I do?" },
    { textId: "t-020", blockId: "b-faq-3a", lang: "zh-CN", content: "请检查滤网是否到期或受潮、后盖是否扣紧、机器是否放置平稳；若仍异常请参考故障排除章节。" },
    { textId: "t-020e", blockId: "b-faq-3a", lang: "en", content: "Check whether the filter is due or damp, the rear cover is latched, and the unit stands level. If it persists, see Troubleshooting." },
    { textId: "t-021", blockId: "b-faq-4", lang: "zh-CN", content: "如何连接手机App？" },
    { textId: "t-021e", blockId: "b-faq-4", lang: "en", content: "How do I connect the mobile app?" },
    { textId: "t-022", blockId: "b-faq-4a", lang: "zh-CN", content: "长按Wi-Fi键5秒进入配对模式，在App中选择设备并按提示输入家庭Wi-Fi密码即可。" },
    { textId: "t-022e", blockId: "b-faq-4a", lang: "en", content: "Hold the Wi-Fi key for 5 seconds to enter pairing mode, select the device in the app and enter your home Wi-Fi password." },
    { textId: "t-023", blockId: "b-tr-1", lang: "zh-CN", content: "常见故障包括：无法开机、风量明显变小、异味未去除、App连接失败。先按下方步骤自检，也可观看排障视频。" },
    { textId: "t-023e", blockId: "b-tr-1", lang: "en", content: "Common issues: no power, weak airflow, lingering odor, app connection failure. Follow the self-check below or watch the troubleshooting video." },
    { textId: "t-024", blockId: "b-tr-2", lang: "zh-CN", content: "自检步骤：① 检查电源插座与电源线连接；② 断电后取出滤网检查是否堵塞；③ 重新通电开机，若指示灯仍为红色请联系售后。" },
    { textId: "t-024e", blockId: "b-tr-2", lang: "en", content: "Self-check: 1) check outlet and cord; 2) unplug and inspect the filter for clogging; 3) power on again; if the indicator stays red, contact after-sales." }
  ]
};
