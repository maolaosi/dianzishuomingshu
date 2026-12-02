/* 产品电子说明书 Demo — 按《软件设计说明书》UC-01 设计实现（UI v2：Tailwind CSS 社区方案）
 * 分层：ReaderView(界面) / ReaderController(应用协调) / Chapter·Search·Media·I18n·Analytics(领域服务) / DataAdapter(数据适配) */
"use strict";

/* ---------- 数据适配层 ---------- */
const DataAdapter = {
  release: null,
  load() {
    const d = window.PUBLISHED_DATA;
    if (!d || !d.releaseId) return Result.fail("CONTENT_LOAD_FAILED", "发布数据缺失");
    this.release = d;
    return Result.ok(d);
  },
  blockById(id) { return this.release.blocks.find(b => b.blockId === id) || null; },
  chapterById(id) { return this.release.chapters.find(c => c.chapterId === id) || null; },
  mediaById(id) { return this.release.media.find(m => m.mediaId === id) || null; },
  buildTree() {
    const roots = this.release.chapters.filter(c => !c.parentId).sort((a, b) => a.orderNo - b.orderNo);
    return roots.map(r => ({ ...r, children: this.release.chapters.filter(c => c.parentId === r.chapterId).sort((a, b) => a.orderNo - b.orderNo) }));
  },
  text(blockId, lang) { return this.release.i18n.find(t => t.blockId === blockId && t.lang === lang) || null; }
};

/* ---------- 统一 Result 契约 ---------- */
function Result(ok, data, error) { return ok ? { ok: true, data, releaseId: DataAdapter.release && DataAdapter.release.releaseId } : { ok: false, error }; }
Result.ok = (d) => Result(true, d);
Result.fail = (code, message, retryable = true) => Result(false, null, { code, message, retryable });

/* ---------- 领域服务：章节 → 视图模型 ---------- */
const ChapterService = {
  title(chapter, lang) {
    const d = DataAdapter.release.chapterTitleDict[lang] || {};
    return d[chapter.titleKey] || DataAdapter.release.chapterTitleDict["zh-CN"][chapter.titleKey] || chapter.titleKey;
  },
  render(chapterId, lang) {
    const ch = DataAdapter.chapterById(chapterId);
    if (!ch) return Result.fail("NOT_FOUND", "章节不存在", false);
    return Result.ok({ chapter: ch, title: this.title(ch, lang), blocks: DataAdapter.release.blocks.filter(b => b.chapterId === chapterId).sort((a, b) => a.orderNo - b.orderNo) });
  }
};

/* ---------- 领域服务：检索（3.4 设计） ---------- */
const SearchService = {
  _cache: {},
  _normZh(s) { return s.toLowerCase().replace(/\s+/g, ""); },
  index(releaseId, lang) {
    const key = releaseId + "|" + lang;
    if (this._cache[key]) return this._cache[key];
    const items = [];
    const rel = DataAdapter.release;
    for (const ch of rel.chapters) {
      const chTitle = ChapterService.title(ch, lang);
      for (const b of rel.blocks.filter(b => b.chapterId === ch.chapterId)) {
        const t = DataAdapter.text(b.blockId, lang) || DataAdapter.text(b.blockId, "zh-CN");
        if (!t) continue;
        let kind = "body", weight = 1;
        if (b.type === "faq") { kind = "faq", weight = 2; }
        else if (b.type === "step") { kind = "step", weight = 2; }
        items.push({ block: b, chapter: ch, chapterTitle: chTitle, kind, weight, raw: t.content, norm: this._normZh(t.content) });
      }
      items.push({ block: null, chapter: ch, chapterTitle: chTitle, kind: "title", weight: 5, raw: chTitle, norm: this._normZh(chTitle) });
    }
    this._cache[key] = items;
    return items;
  },
  search(q, lang) {
    q = (q || "").trim().replace(/\s+/g, " ").slice(0, 100);
    if (!q) return Result.fail("EMPTY_QUERY", "请输入关键词", false);
    const idx = this.index(DataAdapter.release.releaseId, lang);
    const qn = this._normZh(q);
    const terms = lang === "en" ? q.toLowerCase().split(/\s+/).filter(Boolean) : qn.split("").slice(0, -1).map((_, i) => qn.substr(i, 2)).concat([qn]);
    const hits = [];
    for (const it of idx) {
      let score = 0, count = 0, firstRaw = -1;
      if (it.norm.includes(qn)) score += 10;
      const probe = it.norm.indexOf(terms[0] || qn);
      if (probe !== -1) firstRaw = Math.min(probe, Math.max(0, it.raw.length - 1));
      for (const term of terms) {
        let pos = 0, c = 0;
        while ((pos = it.norm.indexOf(term, pos)) !== -1) { c++; pos += term.length; }
        if (c) { score += it.weight * c; count += c; }
      }
      if (score > 0) hits.push({ item: it, score, count, first: firstRaw });
    }
    hits.sort((a, b) => b.score - a.score || a.item.chapter.orderNo - b.item.chapter.orderNo ||
      (a.item.block ? a.item.block.orderNo : 0) - (b.item.block ? b.item.block.orderNo : 0));
    return Result.ok(hits.slice(0, 20).map(h => ({
      chapterId: h.item.chapter.chapterId, blockId: h.item.block ? h.item.block.blockId : null,
      title: h.item.chapterTitle, kind: h.item.kind, hitCount: h.count, score: h.score,
      snippet: this._snippet(h.item.raw, h.first)
    })));
  },
  _snippet(text, first) {
    if (first < 0) first = 0;
    const S = 30;
    const start = Math.max(0, first - S), end = Math.min(text.length, first + S + 20);
    return (start > 0 ? "…" : "") + text.slice(start, end) + (end < text.length ? "…" : "");
  },
  suggest(q, lang) {
    const idx = this.index(DataAdapter.release.releaseId, lang);
    const chars = [...new Set(this._normZh(q).split(""))];
    const freq = {};
    for (const it of idx) {
      if (!it.item || !it.item.block) continue;
      let n = 0;
      for (const w of chars) { let pos = 0; while ((pos = it.norm.indexOf(w, pos)) !== -1) { n++; pos += w.length; } }
      if (n) freq[it.item.chapter.chapterId] = (freq[it.item.chapter.chapterId] || 0) + n;
    }
    return Object.entries(freq).sort((a, b) => b[1] - a[1]).slice(0, 5)
      .map(([cid]) => ({ chapterId: cid, title: ChapterService.title(DataAdapter.chapterById(cid), lang) }));
  }
};

/* ---------- 领域服务：多语言（3.5） ---------- */
const I18nService = {
  t(blockId, lang) {
    const t = DataAdapter.text(blockId, lang);
    if (t) return { content: t.content, missing: false };
    const fb = DataAdapter.text(blockId, "zh-CN");
    return fb ? { content: fb.content, missing: lang !== "zh-CN" } : { content: "", missing: false };
  },
  ui(key, lang) {
    const rel = DataAdapter.release;
    return (rel.uiDict[lang] && rel.uiDict[lang][key]) || rel.uiDict["zh-CN"][key] || key;
  }
};

/* ---------- 领域服务：媒体 ---------- */
const MediaController = { pauseAll() { document.querySelectorAll("video").forEach(v => v.pause()); } };

/* ---------- 领域服务：统计（3.7，本地队列演示） ---------- */
const AnalyticsService = {
  queueKey: "pes_event_queue",
  sessionKey: "pes_session",
  init() {
    if (!sessionStorage.getItem(this.sessionKey)) sessionStorage.setItem(this.sessionKey, "s-" + Math.random().toString(36).slice(2, 10));
    try { if (!localStorage.getItem(this.queueKey)) localStorage.setItem(this.queueKey, "[]"); } catch (e) { /* 配额不足：非阻断 */ }
  },
  recordEvent(eventType, payload = {}) {
    const evt = { eventId: "e-" + Math.random().toString(36).slice(2, 12), eventType, sessionId: sessionStorage.getItem(this.sessionKey), releaseId: DataAdapter.release.releaseId, ts: new Date().toISOString(), ...payload };
    try {
      const q = JSON.parse(localStorage.getItem(this.queueKey) || "[]");
      q.push(evt); localStorage.setItem(this.queueKey, JSON.stringify(q.slice(-200)));
    } catch (e) { console.warn("[analytics] 本地写入失败", evt); }
    console.debug("[event]", evt);
  },
  dump() { try { return JSON.parse(localStorage.getItem(this.queueKey) || "[]"); } catch (e) { return []; } }
};

const ReaderState = {
  releaseId: null, lang: "zh-CN", chapterId: null, blockId: null,
  relativeRatio: 0, searchQuery: "", expandedFaqIds: [], activeMediaId: null, requestId: 0
};

/* ---------- UI 工具 ---------- */
const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];
/* innerHTML 模板中的动态字符串统一转义（5.1：不拼接未转义内容） */
function esc(s) { return String(s).replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c])); }
/* 搜索摘要高亮：转义后按关键词 split 构建 mark 节点 */
function hlSnippet(snippet, q) {
  const s = esc(snippet), k = esc(q);
  if (!s.includes(k)) return s;
  return s.split(k).join("<mark class='hl'>" + k + "</mark>");
}
const icons = {
  warning: '<svg class="h-5 w-5" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2 1 21h22L12 2zm1 14h-2v-2h2v2zm0-4h-2V8h2v4z"/></svg>',
  caution: '<svg class="h-5 w-5" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2 1 21h22L12 2zm1 14h-2v-2h2v2zm0-4h-2V8h2v4z"/></svg>',
  note: '<svg class="h-5 w-5" fill="currentColor" viewBox="0 0 24 24"><path d="M12 2a10 10 0 1 0 0 20 10 10 0 0 0 0-20zm1 15h-2v-6h2v6zm0-8h-2V7h2v2z"/></svg>',
  zoom: '<svg class="h-4 w-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><circle cx="11" cy="11" r="7"/><path stroke-linecap="round" d="m20 20-3.5-3.5M8 11h6m-3-3v6"/></svg>',
  play: '<svg class="h-8 w-8" fill="currentColor" viewBox="0 0 24 24"><path d="M8 5.5v13l11-6.5z"/></svg>',
  video: '<svg class="h-5 w-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><rect x="3" y="5" width="18" height="14" rx="3"/><path stroke-linejoin="round" d="m10 9 5 3-5 3z"/></svg>',
  anim: '<svg class="h-5 w-5" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="M4 5h16v14H4z"/><path stroke-linecap="round" d="M9 9.5v5l4.5-2.5z"/></svg>',
  doc: '<svg class="h-4 w-4" fill="none" stroke="currentColor" stroke-width="2" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="M6 3h8l4 4v14H6z"/><path stroke-linecap="round" d="M9 12h6M9 16h6"/></svg>',
  chevron: '<svg class="faq-chevron h-4 w-4 transition-transform" fill="none" stroke="currentColor" stroke-width="2.5" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" d="m6 9 6 6 6-6"/></svg>'
};

/* FAQ 答案块 ID 集合（答案由手风琴渲染，不作为正文段落输出） */
function answerIdsOf(view) {
  return new Set(view.blocks.filter(b => b.type === "faq").map(b => b.answerBlockId));
}

/* ---------- 控制器 ---------- */
const App = {
  lang: "zh-CN",
  hadMissing: false,

  boot() {
    const r = DataAdapter.load();
    if (!r.ok) { this.renderFatal(r.error.message); return; }
    ReaderState.releaseId = r.data.releaseId;
    AnalyticsService.init();
    ReaderState.lang = (navigator.language || "").startsWith("en") ? "en" : "zh-CN";
    /* URL 支持：#chapter/anchor/lang 与 ?theme=dark|light（演示/分享用） */
    const params = new URLSearchParams(location.search);
    if (params.get("lang") === "en") ReaderState.lang = "en";
    this.lang = ReaderState.lang;
    if (params.get("theme")) localStorage.setItem("pes_theme", params.get("theme"));
    this.initTheme();
    this.renderShell();
    this.renderToc();
    /* hash 记录可公开的章节、块与语言（3.3） */
    const hashParts = location.hash.replace(/^#/, "").split("/").filter(Boolean);
    const start = DataAdapter.chapterById(hashParts[0]) ? hashParts[0] : "c-overview";
    this.openChapter(start, hashParts[1] || undefined);
    this.applyLang();
    if (params.get("q")) { this.syncSearchInput(params.get("q")); this.doSearch(params.get("q")); } // 演示：?q= 直接展示搜索
  },

  /* ---- 深色模式（社区惯例：class 策略 + localStorage 持久化） ---- */
  initTheme() {
    const saved = localStorage.getItem("pes_theme");
    const dark = saved ? saved === "dark" : window.matchMedia("(prefers-color-scheme: dark)").matches;
    document.documentElement.classList.toggle("dark", dark);
    $("#theme-toggle").addEventListener("click", () => {
      const nowDark = document.documentElement.classList.toggle("dark");
      localStorage.setItem("pes_theme", nowDark ? "dark" : "light");
    });
  },

  renderShell() {
    const m = DataAdapter.release.manual;
    $("#product-name").textContent = m.productName;
    $("#product-model").textContent = m.model;
    $("#release-id").textContent = ReaderState.releaseId;
    $("#brand").addEventListener("click", e => { e.preventDefault(); this.openChapter("c-overview"); });

    const doSearch = () => this.doSearch($("#search-input").value);
    $("#search-input").addEventListener("keydown", e => { if (e.key === "Enter") { clearTimeout(this._deb); this.doSearch(e.target.value); } });
    $("#search-input").addEventListener("input", e => { clearTimeout(this._deb); this._deb = setTimeout(() => this.doSearch(e.target.value), 250); });
    document.addEventListener("keydown", e => {
      if (e.key === "Escape") { this.closeSearch(); this.closeModal(); }
      if (e.key === "/" && document.activeElement.tagName !== "INPUT" && document.activeElement.tagName !== "TEXTAREA") { e.preventDefault(); $("#search-input").focus(); }
    });
    $("#lang-zh").addEventListener("click", () => this.switchLanguage("zh-CN"));
    $("#lang-en").addEventListener("click", () => this.switchLanguage("en"));

    /* 移动端目录抽屉 / 桌面端折叠（C1） */
    $("#toc-toggle").addEventListener("click", () => {
      if (window.matchMedia("(min-width:1024px)").matches) {
        document.documentElement.classList.toggle("sidebar-collapsed");
      } else {
        this.toggleDrawer($("#sidebar").classList.contains("-translate-x-full"));
      }
    });
    $("#sidebar-mask").addEventListener("click", () => this.toggleDrawer(false));

    /* 移动端搜索 */
    $("#search-btn-mobile").addEventListener("click", () => {
      const ms = $("#mobile-search");
      ms.classList.toggle("hidden");
      if (!ms.classList.contains("hidden")) $("#search-input-mobile").focus();
    });
    $("#search-input-mobile").addEventListener("input", e => { clearTimeout(this._debM); this._debM = setTimeout(() => { this.syncSearchInput(e.target.value); this.doSearch(e.target.value); }, 250); });
    $("#search-input-mobile").addEventListener("keydown", e => { if (e.key === "Enter") this.doSearch(e.target.value); });

    $("#feedback-btn").addEventListener("click", () => this.openFeedback());
    $("#guide-btn").addEventListener("click", () => this.openGuide());
    $("#modal-close").addEventListener("click", () => this.closeModal());
    $("#modal").addEventListener("click", e => { if (e.target === e.currentTarget) this.closeModal(); });
  },

  toggleDrawer(open) {
    $("#sidebar").classList.toggle("-translate-x-full", !open);
    $("#sidebar-mask").classList.toggle("hidden", !open);
  },

  syncSearchInput(v) { $("#search-input").value = v; $("#search-input-mobile").value = v; },

  /* ---- 三级目录（3.3 / C5） ---- */
  renderToc() {
    const L = this.lang;
    const sectionLabel = L === "en" ? "Contents" : "目录";
    let html = `<p class="px-3 pb-2 pt-1 text-[11px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">${esc(sectionLabel)}</p>`;
    for (const root of DataAdapter.buildTree()) {
      html += `
      <button data-chapter-id="${esc(root.chapterId)}" class="toc-link toc-l1 w-full rounded-lg px-3 py-2 text-left text-sm font-semibold text-slate-700 transition hover:bg-brand-50 hover:text-brand-700 dark:text-slate-300 dark:hover:bg-slate-800/70 dark:hover:text-brand-300">
        ${esc(ChapterService.title(root, L))}</button>`;
      for (const child of root.children) {
        html += `
        <button data-chapter-id="${esc(child.chapterId)}" class="toc-link toc-l2 w-full rounded-lg py-1.5 pl-8 pr-3 text-left text-[13px] text-slate-500 transition hover:bg-brand-50 hover:text-brand-700 dark:text-slate-400 dark:hover:bg-slate-800/70 dark:hover:text-brand-300">
          ${esc(ChapterService.title(child, L))}</button>`;
      }
    }
    $("#toc").innerHTML = html;
    $$("#toc .toc-link").forEach(b => b.addEventListener("click", () => { this.openChapter(b.dataset.chapterId); this.toggleDrawer(false); }));
    this.markToc(ReaderState.chapterId);
  },

  markToc(chapterId) {
    $$("#toc .toc-link").forEach(b => {
      const on = b.dataset.chapterId === chapterId;
      b.classList.toggle("toc-active", on);
      b.classList.toggle("bg-brand-50", on); b.classList.toggle("text-brand-700", on);
      b.classList.toggle("dark:bg-slate-800", on); b.classList.toggle("dark:text-brand-300", on);
    });
  },

  breadcrumb(chapterId) {
    const chain = [];
    let cur = DataAdapter.chapterById(chapterId);
    while (cur) { chain.unshift(ChapterService.title(cur, this.lang)); cur = cur.parentId ? DataAdapter.chapterById(cur.parentId) : null; }
    return chain;
  },

  /* ---- 打开章节 ---- */
  openChapter(chapterId, anchorBlockId) {
    const reqId = ++ReaderState.requestId;
    const r = ChapterService.render(chapterId, this.lang);
    if (!r.ok) { this.toast(r.error.message); return; }
    if (reqId !== ReaderState.requestId) return; // 过期结果不渲染

    AnalyticsService.recordEvent("read_start", { chapterId });
    ReaderState.chapterId = chapterId;
    ReaderState.blockId = null;
    this.hadMissing = false;
    this.closeSearch();

    const bc = $("#breadcrumb");
    const chain = this.breadcrumb(chapterId);
    bc.innerHTML = chain.map((t, i) =>
      i === chain.length - 1
        ? `<span class="font-semibold text-slate-700 dark:text-slate-200">${esc(t)}</span>`
        : `<span class="cursor-pointer transition hover:text-brand-600" data-crumb="${esc(chain.slice(0, i + 1).join("/"))}">${esc(t)}</span><span class="text-slate-300 dark:text-slate-600">/</span>`
    ).join("");
    $$("#breadcrumb [data-crumb]").forEach(n => n.addEventListener("click", () => {
      /* 返回上级章节：按链路最后一个已知章节 */
      const parts = n.dataset.crumb.split("/");
      const last = DataAdapter.release.chapters.find(c => ChapterService.title(c, this.lang) === parts[parts.length - 1]);
      if (last) this.openChapter(last.chapterId);
    }));

    this.renderContent(r.data);

    this.markToc(chapterId);
    if (anchorBlockId) requestAnimationFrame(() => this.scrollToBlock(anchorBlockId));
    else $("#content-wrap").scrollTop = 0;
    history.replaceState(null, "", "#" + [chapterId, anchorBlockId || "", this.lang].filter(Boolean).join("/"));
  },

  /* ---- 内容渲染（v2 Tailwind 视图） ---- */
  renderContent(view) {
    const L = this.lang;
    const c = $("#content");
    const chapter = view.chapter;

    /* 章头 */
    let html = `<header class="fade-up mb-8 border-b border-slate-100 pb-6 dark:border-slate-800">
      <h1 class="text-[28px] font-extrabold tracking-tight text-slate-900 dark:text-white">${esc(view.title)}</h1>`;
    if (chapter.chapterId === "c-overview") {
      const m = DataAdapter.release.manual;
      html += `<p class="mt-2 text-[15px] leading-relaxed text-slate-500 dark:text-slate-400">${esc(m.purpose)} · ${esc(m.version)}</p>`;
    }
    html += `</header>`;
    c.innerHTML = html;

    const root = document.createElement("div");
    root.className = "fade-up";

    /* 技术参数卡片 */
    if (chapter.chapterId === "c-overview") {
      const p = DataAdapter.release.manual.parameters;
      root.insertAdjacentHTML("beforeend", `
        <section class="mb-8">
          <h3 class="mb-3 flex items-center gap-2 text-base font-bold text-slate-900 dark:text-white">
            <span class="h-4 w-1 rounded-full bg-gradient-to-b from-brand-400 to-brand-600"></span>${esc(I18nService.ui("params", L))}</h3>
          <div class="grid grid-cols-1 overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm sm:grid-cols-2 dark:border-slate-800 dark:bg-slate-900">
            ${p.map((it, i) => `
            <div class="flex items-center justify-between gap-4 px-5 py-3 ${i % 2 ? "sm:border-l" : ""} border-b border-slate-100 ${i >= p.length - 2 ? "max-sm:border-b-0" : ""} border-slate-100 dark:border-slate-800">
              <span class="text-[13px] text-slate-500 dark:text-slate-400">${esc(it.name)}</span>
              <span class="text-[13px] font-semibold text-slate-800 dark:text-slate-200">${esc(it.value)}</span>
            </div>`).join("")}
          </div>
        </section>`);
    }

    /* 指引入口 */
    if (chapter.chapterId === "c-install") {
      root.insertAdjacentHTML("beforeend", `
        <div class="mb-8 overflow-hidden rounded-2xl bg-gradient-to-r from-brand-500 to-brand-700 p-[1px] shadow-lg shadow-brand-500/20">
          <div class="flex items-center justify-between gap-4 rounded-2xl bg-white px-5 py-4 dark:bg-slate-900">
            <div>
              <p class="text-sm font-bold text-slate-900 dark:text-white">${esc(I18nService.ui("guide", L))}</p>
              <p class="mt-0.5 text-xs text-slate-500 dark:text-slate-400">${esc(I18nService.t("b-ig-text", L).content.slice(0, 40))}…</p>
            </div>
            <button id="guide-start" class="shrink-0 rounded-full bg-brand-600 px-4 py-2 text-xs font-bold text-white shadow-md shadow-brand-500/30 transition hover:bg-brand-700 hover:shadow-lg">${esc(I18nService.ui("guideStart", L))}</button>
          </div>
        </div>`);
    }

    const faqBlocks = [];
    const answerIds = answerIdsOf(view);
    for (const b of view.blocks) {
      if (answerIds.has(b.blockId)) continue; // FAQ 答案块由手风琴渲染，不作为正文段落
      if (b.type === "faq") { faqBlocks.push(b); continue; }
      root.insertAdjacentHTML("beforeend", this.renderBlock(b));
    }

    /* FAQ 分组（3.7 / C5） */
    if (faqBlocks.length) {
      const groups = {};
      for (const f of faqBlocks) (groups[f.topic] = groups[f.topic] || []).push(f);
      const topicDict = { filter: L === "en" ? "Filter" : "滤网", noise: L === "en" ? "Noise" : "噪音", wifi: L === "en" ? "Connectivity" : "连接" };
      let fh = `<section class="mt-10"><h3 class="mb-3 flex items-center gap-2 text-base font-bold text-slate-900 dark:text-white">
        <span class="h-4 w-1 rounded-full bg-gradient-to-b from-brand-400 to-brand-600"></span>FAQ</h3>`;
      for (const [topic, fs] of Object.entries(groups)) {
        fh += `<div class="mb-1.5 mt-4 text-[11px] font-bold uppercase tracking-widest text-slate-400 dark:text-slate-500">${esc(topicDict[topic] || topic)}</div>`;
        for (const f of fs) {
          const q = I18nService.t(f.blockId, L);
          const ans = I18nService.t(f.answerBlockId, L);
          const open = ReaderState.expandedFaqIds.includes(f.blockId);
          fh += `
          <div data-block-id="${esc(f.blockId)}" data-faq="${esc(f.blockId)}" class="scroll-target faq-item mb-2 overflow-hidden rounded-xl border border-slate-200 bg-white transition dark:border-slate-800 dark:bg-slate-900 ${open ? "faq-open ring-1 ring-brand-300 dark:ring-brand-800" : ""}">
            <button class="faq-head flex w-full items-center justify-between gap-3 px-4 py-3 text-left">
              <span class="text-sm font-semibold text-slate-800 dark:text-slate-200">${esc(q.content)}</span>
              <span class="text-slate-400">${icons.chevron}</span>
            </button>
            <div class="faq-body ${open ? "open" : ""}"><div class="px-4 pb-4 text-[13.5px] leading-relaxed text-slate-600 dark:text-slate-400">
              ${ans.missing ? `<p class="missing-tip">⚠ ${esc(I18nService.ui("missingTranslation", L))}</p>` : ""}
              ${esc(ans.content)}</div></div>
          </div>`;
        }
      }
      fh += `</section>`;
      root.insertAdjacentHTML("beforeend", fh);
    }

    c.appendChild(root);
    $$("#content .faq-head").forEach(h => h.addEventListener("click", () => {
      const item = h.closest(".faq-item");
      const id = item.dataset.faq;
      const open = item.querySelector(".faq-body").classList.toggle("open");
      item.classList.toggle("faq-open", open);
      item.classList.toggle("ring-1", open); item.classList.toggle("ring-brand-300", open);
      item.classList.toggle("dark:ring-brand-800", open);
      h.querySelector(".faq-chevron").style.transform = open ? "rotate(180deg)" : "";
      ReaderState.expandedFaqIds = open ? ReaderState.expandedFaqIds.concat(id) : ReaderState.expandedFaqIds.filter(x => x !== id);
    }));
    const gs = $("#guide-start");
    if (gs) gs.addEventListener("click", () => this.openGuide());
    if (this.hadMissing) this.toast(I18nService.ui("langTip", L));
  },

  /* ---- 内容块 ---- */
  renderBlock(b) {
    const L = this.lang;
    const t = I18nService.t(b.blockId, L);
    if (t.missing) this.hadMissing = true; // BR-02

    let inner = "";
    if (b.warningLevel) {
      const cfg = {
        warning: { icon: icons.warning, label: L === "en" ? "WARNING" : "警告", ring: "border-l-red-500 bg-red-50 dark:bg-red-950/40", head: "text-red-700 dark:text-red-400" },
        caution: { icon: icons.caution, label: L === "en" ? "CAUTION" : "注意", ring: "border-l-amber-400 bg-amber-50 dark:bg-amber-950/30", head: "text-amber-700 dark:text-amber-400" },
        note: { icon: icons.note, label: L === "en" ? "NOTE" : "提示", ring: "border-l-emerald-500 bg-emerald-50 dark:bg-emerald-950/30", head: "text-emerald-700 dark:text-emerald-400" }
      }[b.warningLevel];
      inner = `<div class="callout scroll-target rounded-xl ${cfg.ring} px-5 py-4" data-block-id="${esc(b.blockId)}">
        <p class="mb-1 flex items-center gap-2 text-[13px] font-black uppercase tracking-wide ${cfg.head}">${cfg.icon}<span>${esc(cfg.label)}</span></p>
        <p class="text-[15px] leading-relaxed text-slate-700 dark:text-slate-300">${esc(t.content)}</p>
        ${t.missing ? `<p class="missing-tip mt-2">⚠ ${esc(I18nService.ui("missingTranslation", L))}</p>` : ""}
      </div>`;
    } else if (b.type === "step") {
      inner = `<div class="scroll-target mb-5 rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md dark:border-slate-800 dark:bg-slate-900" data-block-id="${esc(b.blockId)}" data-step-id="${esc(b.stepId || "")}">
        <div class="flex items-center gap-3">
          <span class="flex h-8 w-8 shrink-0 items-center justify-center rounded-xl bg-gradient-to-br from-brand-400 to-brand-700 text-sm font-bold text-white shadow-md shadow-brand-500/30">${b.orderNo}</span>
          <span class="text-[11px] font-bold uppercase tracking-widest text-brand-600 dark:text-brand-400">${esc(I18nService.ui("step", L))}</span>
        </div>
        <p class="mt-3 text-[15px] leading-relaxed text-slate-700 dark:text-slate-300">${esc(t.content)}</p>
        ${b.mediaId ? this.renderMedia(b.mediaId, false) : ""}
      </div>`;
    } else if (b.type === "image") {
      inner = `<div class="scroll-target my-6" data-block-id="${esc(b.blockId)}">${this.renderMedia(b.mediaId, true)}</div>`;
    } else if (b.type === "video") {
      inner = `<div class="scroll-target my-6" data-block-id="${esc(b.blockId)}">${this.renderVideo(b.mediaId)}</div>`;
    } else if (b.type === "animation") {
      inner = `<div class="scroll-target my-6" data-block-id="${esc(b.blockId)}">${this.renderAnimation(b.mediaId, b.stepId)}</div>`;
    } else {
      inner = `<p class="scroll-target mb-5 text-[15.5px] leading-[1.8] text-slate-700 dark:text-slate-300" data-block-id="${esc(b.blockId)}">
        ${t.missing ? `<span class="missing-tip">⚠ ${esc(I18nService.ui("missingTranslation", L))}</span><br>` : ""}${esc(t.content)}</p>`;
    }
    return inner;
  },

  /* ---- 图片 / 热点 / 模态层（C8） ---- */
  renderMedia(mediaId, zoomable) {
    const m = DataAdapter.mediaById(mediaId);
    const hotspots = (m.hotspots || []).map((h, i) =>
      `<button data-hotspot="${esc(h.targetBlockId)}" title="查看部件说明"
        class="hotspot-pulse absolute z-10 flex h-6 w-6 -translate-x-1/2 -translate-y-1/2 items-center justify-center rounded-full bg-brand-600 text-[11px] font-bold text-white shadow-lg ring-2 ring-white transition hover:scale-110 hover:bg-brand-700 dark:ring-slate-900"
        style="left:${h.x * 100}%;top:${h.y * 100}%">${i + 1}</button>`).join("");
    return `
    <figure class="media-fig group relative overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm dark:border-slate-800 dark:bg-slate-900">
      <img src="${esc(m.url)}" alt="${m.alt ? "示意图" : ""}" loading="lazy" ${zoomable ? "data-zoomable" : ""}
        class="media-img block w-full ${zoomable ? "cursor-zoom-in transition duration-300 group-hover:scale-[1.015]" : ""}"
        style="aspect-ratio:${m.width || 4}/${m.height || 3};object-fit:cover">
      ${hotspots}
      ${zoomable ? `<span class="pointer-events-none absolute right-3 top-3 flex items-center gap-1 rounded-full bg-slate-900/60 px-2.5 py-1 text-[11px] font-medium text-white backdrop-blur-sm">${icons.zoom}${esc(App.lang === "en" ? "Click to zoom" : "点击放大")}</span>` : ""}
    </figure>`;
  },

  bindMedia(rootEl) {
    /* 部件标注热点：跳转部件说明并高亮 */
    $$("[data-hotspot]", rootEl).forEach(d => d.addEventListener("click", e => {
      e.stopPropagation();
      this.scrollToBlock(d.dataset.hotspot, true);
    }));
    /* 图片加载失败：仅替换失败媒体（3.9 表3-2） */
    $$(".media-img", rootEl).forEach(img => img.addEventListener("error", () => {
      const fig = img.closest(".media-fig");
      if (fig) fig.innerHTML = `<div class="media-fail">${esc(I18nService.ui("imgFail", App.lang))}</div>`;
    }));
    /* 图片放大模态层 */
    $$("img[data-zoomable]", rootEl).forEach(img => img.addEventListener("click", () => {
      this.openModal(ChapterService.title(DataAdapter.chapterById(ReaderState.chapterId), this.lang),
        `<img src="${esc(img.getAttribute("src"))}" class="mx-auto max-h-[72vh] rounded-xl shadow-lg" alt="">`);
    }));
  },

  /* ---- 视频播放器（C9/C10） ---- */
  renderVideo(mediaId) {
    const L = this.lang;
    const m = DataAdapter.mediaById(mediaId);
    return `
    <div class="video-player overflow-hidden rounded-2xl bg-slate-950 shadow-lg ring-1 ring-slate-800" data-video data-media-id="${esc(mediaId)}" data-duration="${m.duration}">
      <div class="video-poster relative cursor-pointer">
        <img src="${esc(m.poster || "")}" class="block w-full opacity-80" style="aspect-ratio:16/9;object-fit:cover" alt="">
        <div class="absolute inset-0 flex items-center justify-center bg-gradient-to-t from-slate-950/70 via-transparent">
          <span class="flex h-16 w-16 items-center justify-center rounded-full bg-white/15 backdrop-blur-md ring-2 ring-white/40 transition hover:scale-110 hover:bg-white/25">
            <span class="ml-1 text-white">${icons.play}</span>
          </span>
        </div>
        <span class="absolute bottom-3 right-3 rounded-md bg-slate-900/80 px-2 py-0.5 font-mono text-[11px] text-white">${this.fmt(m.duration)}</span>
        <span class="absolute bottom-3 left-3 rounded-md bg-slate-900/80 px-2 py-0.5 text-[11px] text-white">${esc(I18nService.ui("videoTip", L))}</span>
      </div>
      <div class="video-screen hidden px-4 pb-2 pt-6 text-center text-[13px] text-slate-400">
        <span class="mb-2 inline-flex h-12 w-12 items-center justify-center rounded-full bg-brand-600/20 text-brand-400">${icons.video}</span><br>
        ${esc(I18nService.ui("demoVideo", L))}
      </div>
      <div class="video-controls hidden items-center gap-2 px-3 py-2.5">
        <button class="vc-play flex h-8 w-8 items-center justify-center rounded-lg text-white transition hover:bg-slate-800" title="播放/暂停"><span class="text-sm">▶</span></button>
        <span class="vc-time font-mono text-[11px] text-slate-400">0:00 / ${this.fmt(m.duration)}</span>
        <input type="range" class="vc-bar mx-1 min-w-0 flex-1" min="0" max="${m.duration}" value="0" step="1">
        <button class="vc-back flex h-8 w-8 items-center justify-center rounded-lg text-white transition hover:bg-slate-800" title="-10s"><span class="text-xs">⏪</span></button>
        <button class="vc-fwd flex h-8 w-8 items-center justify-center rounded-lg text-white transition hover:bg-slate-800" title="+10s"><span class="text-xs">⏩</span></button>
        <button class="vc-replay flex h-8 w-8 items-center justify-center rounded-lg text-white transition hover:bg-slate-800" title="重播"><span class="text-xs">↻</span></button>
        <button class="vc-mute flex h-8 w-8 items-center justify-center rounded-lg text-white transition hover:bg-slate-800" title="音量"><span class="text-xs">🔊</span></button>
        <button class="vc-fs flex h-8 w-8 items-center justify-center rounded-lg text-white transition hover:bg-slate-800" title="全屏"><span class="text-xs">⛶</span></button>
      </div>
    </div>`;
  },

  bindVideo(rootEl) {
    $$("[data-video]", rootEl).forEach(p => {
      const dur = Number(p.dataset.duration);
      const mediaId = p.dataset.mediaId;
      const poster = p.querySelector(".video-poster");
      const screen = p.querySelector(".video-screen");
      const ctl = p.querySelector(".video-controls");
      const bar = p.querySelector(".vc-bar");
      const time = p.querySelector(".vc-time");
      const playBtn = p.querySelector(".vc-play");
      const muteBtn = p.querySelector(".vc-mute");
      let t = 0, playing = false, timer = null;
      const draw = () => {
        bar.value = t; time.textContent = this.fmt(t) + " / " + this.fmt(dur);
        playBtn.querySelector("span").textContent = playing ? "⏸" : "▶";
      };
      const tick = () => { t = Math.min(dur, t + 1); if (t >= dur) { playing = false; clearInterval(timer); } draw(); };
      const start = () => { playing = true; clearInterval(timer); timer = setInterval(tick, 1000); draw(); };
      poster.addEventListener("click", () => { // 点击封面才加载
        poster.classList.add("hidden"); screen.classList.remove("hidden");
        ctl.classList.remove("hidden"); ctl.classList.add("flex");
        AnalyticsService.recordEvent("media_load", { mediaId });
      });
      playBtn.addEventListener("click", () => { if (playing) { playing = false; clearInterval(timer); draw(); } else start(); });
      p.querySelector(".vc-back").addEventListener("click", () => { t = Math.max(0, t - 10); draw(); });
      p.querySelector(".vc-fwd").addEventListener("click", () => { t = Math.min(dur, t + 10); draw(); });
      p.querySelector(".vc-replay").addEventListener("click", () => { t = 0; start(); });
      muteBtn.addEventListener("click", () => { muteBtn.querySelector("span").textContent = muteBtn.querySelector("span").textContent === "🔊" ? "🔇" : "🔊"; });
      p.querySelector(".vc-fs").addEventListener("click", () => {
        p.classList.toggle("video-fullscreen");
        document.body.classList.toggle("overflow-hidden");
      });
      bar.addEventListener("input", () => { t = Math.max(0, Math.min(dur, Number(bar.value))); draw(); });
    });
  },

  /* ---- 动画占位（UR-10） ---- */
  renderAnimation(mediaId, stepId) {
    const L = this.lang;
    return `
    <div class="relative overflow-hidden rounded-2xl border border-slate-200 bg-slate-900 shadow-sm dark:border-slate-800" data-block-id="">
      <img src="${esc(DataAdapter.mediaById(mediaId).url)}" class="anim-frame block w-full opacity-90" style="aspect-ratio:3/2;object-fit:cover" alt="">
      <span class="absolute left-3 top-3 flex items-center gap-1.5 rounded-full bg-brand-600/90 px-2.5 py-1 text-[11px] font-semibold text-white">
        ${icons.anim} ${esc(L === "en" ? "Animation · loops current segment" : "动画演示 · 循环当前片段")}
      </span>
    </div>`;
  },

  /* ---- 分步指引（C11） ---- */
  openGuide() {
    const L = this.lang;
    const steps = DataAdapter.release.blocks.filter(b => b.chapterId === "c-install" && b.type === "step").sort((a, b) => a.orderNo - b.orderNo);
    let i = 0;
    const paint = () => {
      const s = steps[i];
      const t = I18nService.t(s.blockId, L);
      const img = s.mediaId ? `<img src="${esc(DataAdapter.mediaById(s.mediaId).url)}" class="mx-auto mt-4 max-h-52 rounded-xl border border-slate-200 dark:border-slate-700" alt="">` : "";
      this.openModal(I18nService.ui("guide", L), `
        <div class="pop">
          <div class="mx-auto mb-4 flex w-full max-w-xs items-center gap-2">
            ${steps.map((_, k) => `<span class="h-1.5 flex-1 rounded-full ${k <= i ? "bg-brand-500" : "bg-slate-200 dark:bg-slate-700"}"></span>`).join("")}
          </div>
          <p class="mb-3"><span class="inline-flex h-9 w-9 items-center justify-center rounded-xl bg-gradient-to-br from-brand-400 to-brand-700 text-base font-bold text-white shadow-md shadow-brand-500/30">${s.orderNo}</span></p>
          <p class="mx-auto max-w-md text-left text-[15px] leading-relaxed text-slate-700 dark:text-slate-300">${esc(t.content)}</p>
          ${img}
          <div class="mt-6 flex items-center justify-center gap-2">
            <button data-g="prev" ${i === 0 ? "disabled" : ""} class="rounded-full border border-slate-200 px-5 py-2 text-xs font-semibold text-slate-600 transition hover:border-brand-400 hover:text-brand-600 disabled:cursor-not-allowed disabled:opacity-40 dark:border-slate-700 dark:text-slate-300">${esc(I18nService.ui("guidePrev", L))}</button>
            <button data-g="exit" class="rounded-full px-4 py-2 text-xs font-semibold text-slate-400 transition hover:text-slate-600 dark:hover:text-slate-200">${esc(I18nService.ui("guideExit", L))}</button>
            <button data-g="next" ${i === steps.length - 1 ? "disabled" : ""} class="rounded-full bg-brand-600 px-5 py-2 text-xs font-bold text-white shadow-md shadow-brand-500/30 transition hover:bg-brand-700 disabled:cursor-not-allowed disabled:opacity-40">${esc(I18nService.ui("guideNext", L))}</button>
          </div>
        </div>`);
      const body = $("#modal-body");
      const [prev, exit, next] = ["prev", "exit", "next"].map(k => body.querySelector(`[data-g="${k}"]`));
      prev && prev.addEventListener("click", () => { i--; paint(); });
      next && next.addEventListener("click", () => { i++; paint(); });
      exit && exit.addEventListener("click", () => this.closeModal());
      AnalyticsService.recordEvent("guide_step", { stepId: s.stepId, index: i });
    };
    paint(); // 重进从第1步开始
  },

  /* ---- 搜索浮层（C3） ---- */
  doSearch(q) {
    q = (q || "").trim();
    if (!q) { this.closeSearch(); return; }
    const r = SearchService.search(q, this.lang);
    const area = $("#search-area");
    AnalyticsService.recordEvent("search", { keyword: q, chapterId: ReaderState.chapterId });
    const L = this.lang;
    let html = `<div class="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-2xl dark:border-slate-700 dark:bg-slate-900">
      <div class="flex items-center justify-between border-b border-slate-100 px-4 py-2.5 dark:border-slate-800">
        <span class="text-xs font-bold text-slate-500 dark:text-slate-400">${esc(I18nService.ui("searchResults", L))} · “${esc(q)}”</span>
        <button id="search-back" class="text-xs font-semibold text-brand-600 transition hover:text-brand-700 dark:text-brand-400">${esc(L === "en" ? "Close" : "关闭")}</button>
      </div>`;
    if (!r.ok) {
      html += `<div class="px-4 py-8 text-center">
        <p class="text-sm font-medium text-slate-400">${esc(I18nService.ui("noResults", L))}</p>`;
      const sugg = SearchService.suggest(q, L);
      if (sugg.length) {
        html += `<div class="mt-3 flex flex-wrap justify-center gap-2">` +
          sugg.map(s => `<button data-sugg="${esc(s.chapterId)}" class="rounded-full border border-slate-200 px-3 py-1 text-xs font-medium text-slate-600 transition hover:border-brand-400 hover:text-brand-600 dark:border-slate-700 dark:text-slate-300">${esc(s.title)}</button>`).join("") +
          `</div>`;
      }
      html += `</div>`;
    } else {
      html += `<ul class="max-h-[52vh] overflow-y-auto p-1.5">` + r.data.map(it => `
        <li><button data-goto-ch="${esc(it.chapterId)}" data-goto-blk="${esc(it.blockId || "")}"
          class="w-full rounded-xl px-3.5 py-2.5 text-left transition hover:bg-brand-50 dark:hover:bg-slate-800">
          <span class="flex items-center justify-between gap-2">
            <span class="text-[13px] font-bold text-slate-800 dark:text-slate-200">${esc(it.title)}</span>
            <span class="shrink-0 rounded-full bg-brand-50 px-2 py-0.5 text-[10px] font-semibold text-brand-700 dark:bg-brand-900/50 dark:text-brand-300">${it.hitCount} ${esc(I18nService.ui("hits", L))}</span>
          </span>
          <span class="mt-0.5 block truncate text-[12.5px] text-slate-500 dark:text-slate-400">${hlSnippet(it.snippet, q)}</span>
        </button></li>`).join("") + `</ul>`;
    }
    html += `</div>`;
    area.innerHTML = html;
    area.classList.remove("hidden");

    $("#search-back").addEventListener("click", () => this.closeSearch());
    $$("[data-goto-ch]", area).forEach(b => b.addEventListener("click", () => {
      const blk = b.dataset.gotoBlk;
      const target = DataAdapter.blockById(blk);
      if (target && target.type === "faq") {
        if (!ReaderState.expandedFaqIds.includes(blk)) ReaderState.expandedFaqIds.push(blk); // 搜索直达自动展开
        this.openChapter(b.dataset.gotoCh, blk);
      } else {
        this.openChapter(b.dataset.gotoCh, blk || undefined);
      }
    }));
    $$("[data-sugg]", area).forEach(b => b.addEventListener("click", () => { this.closeSearch(); this.openChapter(b.dataset.sugg); }));
  },

  closeSearch() {
    const area = $("#search-area");
    area.classList.add("hidden");
    area.innerHTML = "";
  },

  /* ---- 多语言切换（C4：位置锚点恢复） ---- */
  switchLanguage(lang) {
    if (lang === this.lang) return;
    const wrap = $("#content-wrap");
    const max = Math.max(1, wrap.scrollHeight - wrap.clientHeight);
    const ratio = max > 0 ? Math.min(1, wrap.scrollTop / max) : 0;
    const faqOpen = [...ReaderState.expandedFaqIds];
    this.lang = lang; ReaderState.lang = lang;
    this.renderToc();
    this.renderContent(ChapterService.render(ReaderState.chapterId, lang).data);
    ReaderState.expandedFaqIds = faqOpen; // FAQ 展开状态按条目 ID 保持
    this.applyLang();
    this.markToc(ReaderState.chapterId);
    requestAnimationFrame(() => {
      const m2 = Math.max(1, wrap.scrollHeight - wrap.clientHeight);
      wrap.scrollTop = ratio * m2; // 位置偏差 ≤ 一屏
    });
    AnalyticsService.recordEvent("lang_switch", { lang });
  },

  applyLang() {
    const L = this.lang;
    $("#search-input").placeholder = I18nService.ui("searchPlaceholder", L);
    $("#search-input-mobile").placeholder = I18nService.ui("searchPlaceholder", L);
    const zh = $("#lang-zh"), en = $("#lang-en");
    zh.classList.toggle("bg-white", L === "zh-CN"); zh.classList.toggle("shadow-sm", L === "zh-CN");
    zh.classList.toggle("text-slate-900", L === "zh-CN"); zh.classList.toggle("dark:bg-slate-700", L === "zh-CN"); zh.classList.toggle("dark:text-white", L === "zh-CN");
    en.classList.toggle("bg-white", L === "en"); en.classList.toggle("shadow-sm", L === "en");
    en.classList.toggle("text-slate-900", L === "en"); en.classList.toggle("dark:bg-slate-700", L === "en"); en.classList.toggle("dark:text-white", L === "en");
    $$("[data-i18n='guide']").forEach(n => n.textContent = I18nService.ui("guide", L));
    $$("[data-i18n='feedback']").forEach(n => n.textContent = I18nService.ui("feedback", L));
  },

  /* ---- 反馈（C12） ---- */
  openFeedback() {
    const L = this.lang;
    this.openModal(I18nService.ui("feedback", L), `
      <div class="text-left">
        <textarea id="fb-text" maxlength="600" placeholder="${esc(I18nService.ui("feedbackPlaceholder", L))}"
          class="w-full resize-y rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-sm leading-relaxed outline-none transition focus:border-brand-400 focus:bg-white focus:ring-4 focus:ring-brand-500/10 dark:border-slate-700 dark:bg-slate-800 dark:focus:bg-slate-800" rows="5"></textarea>
        <div class="mt-1.5 flex items-center justify-between">
          <span id="fb-msg" class="text-xs"></span>
          <span id="fb-count" class="font-mono text-xs text-slate-400">0 / 500</span>
        </div>
        <button id="fb-submit" class="mt-3 w-full rounded-full bg-brand-600 py-2.5 text-sm font-bold text-white shadow-md shadow-brand-500/30 transition hover:bg-brand-700 hover:shadow-lg">${esc(I18nService.ui("feedbackSubmit", L))}</button>
      </div>`);
    const ta = $("#fb-text"), count = $("#fb-count"), msg = $("#fb-msg");
    ta.focus();
    ta.addEventListener("input", () => {
      count.textContent = ta.value.length + " / 500";
      const bad = ta.value.length < 10 || ta.value.length > 500;
      count.classList.toggle("text-red-500", bad);
    });
    $("#fb-submit").addEventListener("click", () => {
      const n = ta.value.length;
      if (n < 10 || n > 500) { msg.textContent = I18nService.ui("feedbackLenErr", L); msg.className = "text-xs text-red-500"; return; }
      let okLocal = true;
      try {
        const fb = JSON.parse(localStorage.getItem("pes_feedback") || "[]");
        fb.push({ feedbackId: "f-" + Date.now(), chapterId: ReaderState.chapterId, content: ta.value, submitTime: new Date().toISOString(), syncState: "pending" });
        localStorage.setItem("pes_feedback", JSON.stringify(fb));
      } catch (e) { okLocal = false; }
      msg.textContent = okLocal ? I18nService.ui("feedbackSaved", L) : I18nService.ui("feedbackLenErr", L);
      msg.className = "text-xs " + (okLocal ? "text-emerald-600 dark:text-emerald-400" : "text-red-500");
      if (okLocal) {
        ta.value = ""; count.textContent = "0 / 500";
        AnalyticsService.recordEvent("feedback_submit", { chapterId: ReaderState.chapterId });
        setTimeout(() => { msg.textContent = I18nService.ui("feedbackAcked", L); }, 1100);
      }
    });
  },

  /* ---- 模态层 / 定位 / Toast ---- */
  openModal(title, bodyHtml) {
    $("#modal-title").textContent = title;
    $("#modal-body").innerHTML = bodyHtml;
    $("#modal").classList.remove("hidden");
    $("#modal").classList.add("open", "flex");
    $("#modal").focus();
  },
  closeModal() {
    const m = $("#modal");
    m.classList.add("hidden"); m.classList.remove("open", "flex");
    MediaController.pauseAll();
  },
  scrollToBlock(blockId, flash) {
    const node = document.querySelector('[data-block-id="' + blockId + '"]');
    if (!node) return;
    node.scrollIntoView({ behavior: "smooth", block: "start" });
    if (flash !== false) {
      node.classList.add("block-flash");
      setTimeout(() => node.classList.remove("block-flash"), 1700);
    }
  },
  toast(text) {
    const t = $("#toast");
    t.textContent = text;
    t.classList.add("show");
    clearTimeout(this._toast);
    this._toast = setTimeout(() => t.classList.remove("show"), 2600);
  },
  fmt(s) { s = Math.round(s || 0); return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0"); },
  renderFatal(msg) {
    document.body.innerHTML = "<div class='p-24 text-center'><h1 class='text-xl font-bold text-red-500'>加载失败</h1><p class='mt-2 text-slate-500'>" + esc(msg) + "</p></div>";
  }
};

/* 渲染后统一绑定动态交互 */
const _origOpen = App.openChapter.bind(App);
App.openChapter = function (chapterId, anchorBlockId) {
  _origOpen(chapterId, anchorBlockId);
  requestAnimationFrame(() => {
    this.bindMedia($("#content"));
    this.bindVideo($("#content"));
  });
};

window.addEventListener("DOMContentLoaded", () => App.boot());
