/**
 * L1 阅读界面组件层（覆盖增量 1 UR-01~04 与增量 2 UR-05~07）
 * - 目录面板、面包屑、首页 Hero 与 10 项无框参数表
 * - 三级安全警示色带（警告置顶 + 矢量图标 + 3px 色条）
 * - 结构图与坐标驱动可点击部件引线标注（UR-05 联动 UR-02 闪烁定位）
 * - 图文分步功能卡片（自动轮播 + 步骤同步高亮）
 * - 图片放大查看模态层（UR-07 缩放 / 拖动 / 关闭恢复原位置）
 */
(function (global) {
  'use strict';

  const ICONS = {
    warning: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><path d="M10.29 3.86 1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z"/><line x1="12" y1="9" x2="12" y2="13"/><line x1="12" y1="17" x2="12.01" y2="17"/></svg>',
    caution: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9.5"/><line x1="12" y1="8" x2="12" y2="12.5"/><line x1="12" y1="16" x2="12.01" y2="16"/></svg>',
    note: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="9.5"/><line x1="12" y1="11" x2="12" y2="16"/><line x1="12" y1="8" x2="12.01" y2="8"/></svg>',
    zoom: '<svg width="13" height="13" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7"/><line x1="21" y1="21" x2="16.65" y2="16.65"/><line x1="11" y1="8" x2="11" y2="14"/><line x1="8" y1="11" x2="14" y2="11"/></svg>',
    arrowRight: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><line x1="5" y1="12" x2="19" y2="12"/><polyline points="12 5 19 12 12 19"/></svg>'
  };

  function el(tag, className, textContent) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (textContent !== undefined && textContent !== null) node.textContent = textContent;
    return node;
  }

  /** 安全构建带 <mark> 高亮的文本片段（设计说明书 3.4：不拼接 HTML，防止注入） */
  function appendHighlightedText(container, text, terms) {
    if (!text) return;
    const cleanTerms = (terms || []).filter(Boolean).map(t => t.toLowerCase());
    if (!cleanTerms.length) {
      container.appendChild(document.createTextNode(text));
      return;
    }
    const lower = text.toLowerCase();
    let cursor = 0;
    while (cursor < text.length) {
      let bestIdx = -1;
      let bestLen = 0;
      for (const term of cleanTerms) {
        const idx = lower.indexOf(term, cursor);
        if (idx !== -1 && (bestIdx === -1 || idx < bestIdx || (idx === bestIdx && term.length > bestLen))) {
          bestIdx = idx;
          bestLen = term.length;
        }
      }
      if (bestIdx === -1) {
        container.appendChild(document.createTextNode(text.slice(cursor)));
        break;
      }
      if (bestIdx > cursor) {
        container.appendChild(document.createTextNode(text.slice(cursor, bestIdx)));
      }
      const mark = document.createElement('mark');
      mark.className = 'kw-mark';
      mark.textContent = text.slice(bestIdx, bestIdx + bestLen);
      container.appendChild(mark);
      cursor = bestIdx + bestLen;
    }
  }

  /** 在目标 DOM 块内对文本节点执行命中词 <mark> 高亮 */
  function highlightBlockDom(rootEl, terms) {
    if (!rootEl || !terms || !terms.length) return;
    const walker = document.createTreeWalker(rootEl, NodeFilter.SHOW_TEXT, null);
    const textNodes = [];
    let n;
    while ((n = walker.nextNode())) {
      if (n.parentElement && !['SCRIPT', 'STYLE', 'MARK', 'BUTTON'].includes(n.parentElement.tagName)) {
        textNodes.push(n);
      }
    }
    textNodes.forEach(node => {
      const val = node.nodeValue;
      if (!val || !val.trim()) return;
      const lower = val.toLowerCase();
      if (!terms.some(t => t && lower.includes(t.toLowerCase()))) return;
      const frag = document.createDocumentFragment();
      appendHighlightedText(frag, val, terms);
      node.parentNode.replaceChild(frag, node);
    });
  }

  /** UR-07 图片放大查看灯箱（模态层） */
  class ImageLightbox {
    constructor(i18n, getLang) {
      this.i18n = i18n;
      this.getLang = getLang;
      this.scale = 1;
      this.tx = 0;
      this.ty = 0;
      this.dragging = false;
      this.startX = 0;
      this.startY = 0;
      this.lastTrigger = null;
      this._mount();
    }

    _mount() {
      this.root = document.getElementById('lightbox');
      this.captionEl = document.getElementById('lb-caption');
      this.canvasEl = document.getElementById('lb-canvas');
      this.imgEl = document.getElementById('lb-img');
      this.btnIn = document.getElementById('lb-zoom-in');
      this.btnOut = document.getElementById('lb-zoom-out');
      this.btnReset = document.getElementById('lb-reset');
      this.btnClose = document.getElementById('lb-close');

      this.btnIn.addEventListener('click', () => this._setScale(this.scale + 0.25));
      this.btnOut.addEventListener('click', () => this._setScale(this.scale - 0.25));
      this.btnReset.addEventListener('click', () => { this.scale = 1; this.tx = 0; this.ty = 0; this._apply(); });
      this.btnClose.addEventListener('click', () => this.close());

      this.root.addEventListener('click', (e) => {
        if (e.target === this.root || e.target === this.canvasEl) this.close();
      });

      document.addEventListener('keydown', (e) => {
        if (!this.root.hidden && e.key === 'Escape') this.close();
      });

      this.canvasEl.addEventListener('wheel', (e) => {
        e.preventDefault();
        this._setScale(this.scale + (e.deltaY < 0 ? 0.18 : -0.18));
      }, { passive: false });

      this.canvasEl.addEventListener('pointerdown', (e) => {
        if (e.target.closest('button')) return;
        this.dragging = true;
        this.startX = e.clientX - this.tx;
        this.startY = e.clientY - this.ty;
        this.canvasEl.classList.add('dragging');
        this.canvasEl.setPointerCapture(e.pointerId);
      });

      this.canvasEl.addEventListener('pointermove', (e) => {
        if (!this.dragging) return;
        this.tx = e.clientX - this.startX;
        this.ty = e.clientY - this.startY;
        this._apply();
      });

      const endDrag = () => {
        this.dragging = false;
        this.canvasEl.classList.remove('dragging');
      };
      this.canvasEl.addEventListener('pointerup', endDrag);
      this.canvasEl.addEventListener('pointercancel', endDrag);
    }

    open(src, caption, triggerEl) {
      const lang = this.getLang();
      this.btnIn.textContent = this.i18n.ui('lightboxZoomIn', lang);
      this.btnOut.textContent = this.i18n.ui('lightboxZoomOut', lang);
      this.btnReset.textContent = this.i18n.ui('lightboxReset', lang);
      this.btnClose.textContent = this.i18n.ui('lightboxClose', lang) + ' ✕';
      this.lastTrigger = triggerEl || document.activeElement;
      this.imgEl.src = src;
      this.imgEl.alt = caption || '';
      this.captionEl.textContent = caption || '';
      this.scale = 1;
      this.tx = 0;
      this.ty = 0;
      this._apply();
      this.root.hidden = false;
      this.btnClose.focus();
    }

    close() {
      this.root.hidden = true;
      this.imgEl.src = '';
      if (this.lastTrigger && typeof this.lastTrigger.focus === 'function') {
        this.lastTrigger.focus({ preventScroll: true });
      }
    }

    _setScale(next) {
      this.scale = Math.max(0.6, Math.min(3.2, next));
      this._apply();
    }

    _apply() {
      this.imgEl.style.transform = `translate(${this.tx}px, ${this.ty}px) scale(${this.scale})`;
    }
  }

  /** UR-20 交互式分步操作向导（退出后重新进入从第 1 步开始，边界按钮自动禁用） */
  class StepWizard {
    constructor(i18n, getLang) {
      this.i18n = i18n;
      this.getLang = getLang;
      this.steps = [];
      this.frames = [];
      this.tip = '';
      this.title = '';
      this.idx = 0;
      this.lastTrigger = null;
      this._mount();
    }

    _mount() {
      this.root = document.getElementById('step-wizard');
      this.tagEl = document.getElementById('wz-step-tag');
      this.titleEl = document.getElementById('wz-title');
      this.barEl = document.getElementById('wz-bar');
      this.imgEl = document.getElementById('wz-img');
      this.textEl = document.getElementById('wz-text');
      this.tipEl = document.getElementById('wz-tip');
      this.prevBtn = document.getElementById('wz-prev');
      this.nextBtn = document.getElementById('wz-next');
      this.exitBtn = document.getElementById('wz-exit');
      this.exitTopBtn = document.getElementById('wz-exit-top');

      this.prevBtn.addEventListener('click', () => {
        if (this.idx > 0) { this.idx--; this._renderStep(); }
      });
      this.nextBtn.addEventListener('click', () => {
        if (this.idx < this.steps.length - 1) {
          this.idx++;
          this._renderStep();
        } else {
          this.close();
        }
      });
      this.exitBtn.addEventListener('click', () => this.close());
      this.exitTopBtn.addEventListener('click', () => this.close());
      this.root.addEventListener('click', (e) => { if (e.target === this.root) this.close(); });
      document.addEventListener('keydown', (e) => {
        if (!this.root.hidden && e.key === 'Escape') this.close();
      });
    }

    open(config, triggerEl) {
      this.title = config.title || '';
      this.steps = config.steps || [];
      this.frames = config.frames || [];
      this.tip = config.tip || '';
      this.idx = 0; // UR-20：退出后重新进入从第 1 步开始
      this.lastTrigger = triggerEl || document.activeElement;
      this._renderStep();
      this.root.hidden = false;
      this.nextBtn.focus();
    }

    close() {
      this.root.hidden = true;
      if (this.lastTrigger && typeof this.lastTrigger.focus === 'function') {
        this.lastTrigger.focus({ preventScroll: true });
      }
    }

    _renderStep() {
      const lang = this.getLang();
      const total = Math.max(1, this.steps.length);
      this.tagEl.textContent = `${this.i18n.ui('stepBadge', lang)} ${this.idx + 1} / ${total}`;
      this.titleEl.textContent = this.title;
      this.barEl.style.width = (((this.idx + 1) / total) * 100) + '%';

      const src = this.frames[Math.min(this.idx, this.frames.length - 1)] || '';
      this.imgEl.src = src;
      this.imgEl.alt = this.steps[this.idx] || '';
      this.textEl.textContent = `${this.idx + 1}. ${this.steps[this.idx] || ''}`;

      if (this.tip && this.idx === total - 1) {
        this.tipEl.textContent = this.i18n.ui('cautionPrefix', lang) + this.tip;
        this.tipEl.hidden = false;
      } else {
        this.tipEl.hidden = true;
      }

      this.prevBtn.textContent = this.i18n.ui('wizardPrev', lang);
      this.prevBtn.disabled = this.idx === 0;
      this.exitBtn.textContent = this.i18n.ui('wizardExit', lang);
      this.exitTopBtn.textContent = '✕';
      this.nextBtn.textContent = this.idx === total - 1
        ? this.i18n.ui('wizardDone', lang)
        : this.i18n.ui('wizardNext', lang);
    }
  }

  /** 正文渲染器 */
  class ContentRenderer {
    constructor(data, chapters, i18n, lightbox, callbacks) {
      this.data = data;
      this.chapters = chapters;
      this.i18n = i18n;
      this.lightbox = lightbox;
      this.wizard = callbacks.wizard;
      this.feedback = callbacks.feedback;
      this.onNavigate = callbacks.onNavigate;
      this.onAnchor = callbacks.onAnchor;
      this.expandedFaqIds = callbacks.expandedFaqIds;
      this._timers = [];
      this._videos = [];
    }

    dispose() {
      this._timers.forEach(id => clearInterval(id));
      this._timers = [];
      this._videos.forEach(v => {
        try { v.pause(); v.removeAttribute('src'); v.load(); } catch (_) {}
      });
      this._videos = [];
    }

    render(view, lang) {
      this.dispose();
      const col = el('div', 'reading-column');
      const cid = view.chapter.chapterId;

      col.appendChild(this._buildEyebrow(cid, lang));

      const manual = this.i18n.manual(lang);
      if (cid === 'c-overview') {
        col.appendChild(this._buildOverviewHero(manual, lang));
        col.appendChild(el('hr', 'hairline'));
        col.appendChild(this._buildSpecs(manual.parameters, lang));
        col.appendChild(el('hr', 'hairline'));
      } else {
        col.appendChild(el('h1', 'chapter-h1', view.title));
      }

      const blocks = view.blocks;
      const partBlocks = blocks.filter(b => b.type === 'part');
      const diagramBlock = blocks.find(b => b.type === 'diagram');
      const faqBlocks = blocks.filter(b => b.type === 'faq');

      if (diagramBlock) {
        col.appendChild(this._buildDiagram(diagramBlock, lang));
      }

      if (partBlocks.length > 0) {
        col.appendChild(this._buildPartQuickIndex(partBlocks, lang));
        col.appendChild(el('hr', 'hairline'));
      }

      if (faqBlocks.length > 0) {
        col.appendChild(this._buildFaqSection(faqBlocks, lang));
      }

      const multiCard = blocks.filter(b => b.type === 'func_card').length > 1;
      let anyFallback = false;
      blocks.forEach(b => {
        if (b.type === 'diagram' || b.type === 'faq') return;
        const tv = this.i18n.text(b.blockId, lang);
        if (tv.fallback) anyFallback = true;
        const node = this._renderBlock(b, lang, multiCard);
        if (node) {
          node.id = 'block-' + b.blockId;
          if (tv.fallback) {
            node.insertBefore(el('div', 'fallback-pill', this.i18n.ui('fallbackBadge', lang)), node.firstChild);
          }
          col.appendChild(node);
        }
      });

      col.appendChild(this._buildChapterFooter(cid, view.title, lang, anyFallback));
      return col;
    }

    _buildEyebrow(chapterId, lang) {
      const chain = this.chapters.breadcrumbs(chapterId, lang);
      const bar = el('div', 'eyebrow-bar');
      if (chain.length <= 1) {
        bar.appendChild(el('span', 'eyebrow-brand', 'CLOUDPURE ' + this.data.release().manual.model));
        bar.appendChild(el('span', 'eyebrow-sep', '·'));
        bar.appendChild(el('span', 'eyebrow-current', chain[0] ? chain[0].title : ''));
        return bar;
      }
      chain.forEach((crumb, idx) => {
        if (idx > 0) bar.appendChild(el('span', 'eyebrow-sep', '/'));
        if (idx < chain.length - 1) {
          const btn = el('button', 'eyebrow-link', crumb.title);
          btn.type = 'button';
          btn.addEventListener('click', () => this.onNavigate(crumb.chapterId, null));
          bar.appendChild(btn);
        } else {
          bar.appendChild(el('span', 'eyebrow-current', crumb.title));
        }
      });
      return bar;
    }

    _buildOverviewHero(manual, lang) {
      const wrap = el('section', 'hero-section');
      const head = el('div', 'hero-header');
      head.appendChild(el('h1', 'hero-title', manual.productName));
      head.appendChild(el('span', 'hero-model', manual.model + ' · ' + manual.version));
      wrap.appendChild(head);

      wrap.appendChild(el('p', 'hero-purpose', manual.purpose));

      if (manual.highlights && manual.highlights.length) {
        const strip = el('div', 'kpi-strip');
        manual.highlights.forEach(h => {
          const item = el('div', 'kpi-item');
          item.appendChild(el('div', 'kpi-value', h.value));
          item.appendChild(el('div', 'kpi-label', h.label));
          strip.appendChild(item);
        });
        wrap.appendChild(strip);
      }

      const actions = el('div', 'hero-actions');
      const primary = el('button', 'primary-pill');
      primary.type = 'button';
      primary.innerHTML = `<span>${this.i18n.ui('jumpParts', lang)}</span>${ICONS.arrowRight}`;
      primary.addEventListener('click', () => this.onNavigate('c-parts', null));

      const secondary = el('button', 'inline-link', this.i18n.ui('jumpSafety', lang));
      secondary.type = 'button';
      secondary.addEventListener('click', () => this.onNavigate('c-safety', null));

      actions.appendChild(primary);
      actions.appendChild(secondary);
      wrap.appendChild(actions);
      return wrap;
    }

    _buildSpecs(params, lang) {
      const sec = el('section', 'specs-section');
      const head = el('div', 'specs-head');
      head.appendChild(el('h2', 'specs-title', this.i18n.ui('paramsTitle', lang)));
      head.appendChild(el('span', 'specs-sub', this.i18n.ui('paramsSub', lang)));
      sec.appendChild(head);

      const grid = el('div', 'specs-grid');
      (params || []).forEach(p => {
        const row = el('div', 'spec-row');
        row.appendChild(el('span', 'spec-name', p.name));
        row.appendChild(el('span', 'spec-val', p.value));
        grid.appendChild(row);
      });
      sec.appendChild(grid);
      return sec;
    }

    /** UR-05 结构图与坐标驱动部件标注（点击定位到 UR-02 部件段落并闪烁高亮） */
    _buildDiagram(block, lang) {
      const wrap = el('section', 'diagram-card wash-block');
      wrap.appendChild(el('p', 'diagram-hint', this.i18n.ui('diagramHint', lang)));

      const stage = el('div', 'diagram-stage');
      const src = (block.frames && block.frames[0]) || 'media/filter/ref.png';
      const tv = this.i18n.text(block.blockId, lang);

      const img = el('img');
      img.src = src;
      img.alt = tv.title || '整机结构图';
      img.addEventListener('click', () => this.lightbox.open(src, tv.title, img));
      stage.appendChild(img);

      const svgNS = 'http://www.w3.org/2000/svg';
      const svg = document.createElementNS(svgNS, 'svg');
      svg.setAttribute('class', 'diagram-svg');
      svg.setAttribute('viewBox', '0 0 1000 562.5');
      svg.setAttribute('preserveAspectRatio', 'none');

      (block.hotspots || []).forEach(hs => {
        const partTv = this.i18n.text(hs.targetBlockId, lang);
        const x1 = hs.x * 1000, y1 = hs.y * 562.5;
        const x2 = hs.lx * 1000, y2 = hs.ly * 562.5;

        const line = document.createElementNS(svgNS, 'line');
        line.setAttribute('class', 'diagram-line');
        line.setAttribute('x1', String(x1));
        line.setAttribute('y1', String(y1));
        line.setAttribute('x2', String(x2));
        line.setAttribute('y2', String(y2));
        svg.appendChild(line);

        const dotBtn = el('button', 'hotspot-dot-btn', hs.num);
        dotBtn.type = 'button';
        dotBtn.style.left = (hs.x * 100) + '%';
        dotBtn.style.top = (hs.y * 100) + '%';
        dotBtn.title = hs.num + ' ' + partTv.title;
        dotBtn.addEventListener('click', (e) => {
          e.stopPropagation();
          this.onAnchor(hs.targetBlockId);
        });
        stage.appendChild(dotBtn);

        const pin = el('button', 'hotspot-pin');
        pin.type = 'button';
        pin.style.left = (hs.lx * 100) + '%';
        pin.style.top = (hs.ly * 100) + '%';
        pin.innerHTML = `<span class="hotspot-num">${hs.num}</span><span>${partTv.title}</span>`;
        pin.addEventListener('click', (e) => {
          e.stopPropagation();
          this.onAnchor(hs.targetBlockId);
        });
        stage.appendChild(pin);
      });

      stage.appendChild(svg);

      const zoomBtn = el('button', 'zoom-pill-btn');
      zoomBtn.type = 'button';
      zoomBtn.innerHTML = `${ICONS.zoom}<span>${this.i18n.ui('zoomHint', lang)}</span>`;
      zoomBtn.addEventListener('click', () => this.lightbox.open(src, tv.title, zoomBtn));
      stage.appendChild(zoomBtn);

      wrap.appendChild(stage);
      return wrap;
    }

    _buildPartQuickIndex(partBlocks, lang) {
      const sec = el('div', 'quick-index');
      sec.appendChild(el('div', 'quick-index-label', this.i18n.ui('quickAnchor', lang)));
      const grid = el('div', 'quick-index-grid');
      partBlocks.forEach(b => {
        const tv = this.i18n.text(b.blockId, lang);
        const idx = String(b.partIndex || b.orderNo).padStart(2, '0');
        const btn = el('button', 'quick-index-btn', `${idx}  ${tv.title}`);
        btn.type = 'button';
        btn.addEventListener('click', () => this.onAnchor(b.blockId));
        grid.appendChild(btn);
      });
      sec.appendChild(grid);
      return sec;
    }

    _renderBlock(b, lang, multiCard) {
      const tv = this.i18n.text(b.blockId, lang);
      if (b.warningLevel) {
        return this._buildCallout(b.warningLevel, tv, lang);
      }
      switch (b.type) {
        case 'func_card':
          return this._buildFunctionCard(b, tv, lang, multiCard);
        case 'part':
          return this._buildPartItem(b, tv, lang);
        case 'list':
          return this._buildBulletList(tv);
        default: {
          const p = el('div', 'wash-block');
          p.style.marginBottom = '18px';
          p.textContent = tv.content;
          return p;
        }
      }
    }

    _buildCallout(level, tv, lang) {
      const l = lang || 'zh-CN';
      const map = {
        warning: { label: this.i18n.ui('warnTitle', l), icon: ICONS.warning, cls: 'callout-warning' },
        caution: { label: this.i18n.ui('cautionTitle', l), icon: ICONS.caution, cls: 'callout-caution' },
        note: { label: this.i18n.ui('noteTitle', l), icon: ICONS.note, cls: 'callout-note' }
      };
      const cfg = map[level] || map.note;
      const box = el('div', `wash-block callout ${cfg.cls}`);
      const head = el('div', 'callout-head');
      head.innerHTML = `${cfg.icon}<span>${cfg.label}${tv.title ? '  ·  ' + tv.title : ''}</span>`;
      box.appendChild(head);
      box.appendChild(el('div', 'callout-body', tv.content));
      return box;
    }

    _buildPartItem(b, tv, lang) {
      const item = el('div', 'wash-block part-item');
      const idx = String(b.partIndex || b.orderNo).padStart(2, '0');
      const head = el('div', 'part-head');
      head.appendChild(el('span', 'part-idx', idx));
      head.appendChild(el('h3', 'part-title', tv.title));
      item.appendChild(head);

      const meta = el('div', 'part-meta');
      [
        [this.i18n.ui('posLabel', lang), tv.position],
        [this.i18n.ui('roleLabel', lang), tv.role],
        [this.i18n.ui('tipLabel', lang), tv.tip]
      ].forEach(([k, v]) => {
        meta.appendChild(el('div', 'part-key', k));
        meta.appendChild(el('div', 'part-val', v));
      });
      item.appendChild(meta);
      return item;
    }

    _buildBulletList(tv) {
      const sec = el('div', 'wash-block bullet-section');
      if (tv.title) sec.appendChild(el('h3', 'bullet-title', tv.title));
      const ul = el('ul', 'bullet-list');
      (tv.bullets || []).forEach(line => ul.appendChild(el('li', '', line)));
      sec.appendChild(ul);
      return sec;
    }

    /** UR-06 / UR-09 ~ UR-12 图文分步与 HTML5 六项控制视频演示卡片 */
    _buildFunctionCard(b, tv, lang, showTitle) {
      const card = el('section', 'wash-block func-card');
      const hasVideo = Boolean(b.video && b.video.src);

      if (showTitle && tv.title && !hasVideo) {
        card.appendChild(el('h2', 'func-card-title', tv.title));
      }

      const frames = b.frames || [];
      const steps = tv.bullets || [];
      const count = Math.max(1, frames.length, steps.length);
      let current = 0;
      let timerId = null;
      let activeMode = hasVideo ? 'video' : 'slides';

      // 若本卡片含视频演示（UR-09 / UR-11），顶部提供“视频演示 | 图文分步”切换栏
      let tabVideoBtn = null, tabSlidesBtn = null;
      if (hasVideo) {
        const modeBar = el('div', 'card-mode-bar');
        if (showTitle && tv.title) {
          const h2 = el('h2', 'func-card-title', tv.title);
          h2.style.margin = '0';
          modeBar.appendChild(h2);
        } else {
          modeBar.appendChild(el('span', ''));
        }
        const tabs = el('div', 'mode-tabs');
        tabVideoBtn = el('button', 'mode-tab active', this.i18n.ui('modeVideo', lang));
        tabSlidesBtn = el('button', 'mode-tab', this.i18n.ui('modeSlides', lang));
        tabVideoBtn.type = 'button';
        tabSlidesBtn.type = 'button';
        tabs.appendChild(tabVideoBtn);
        tabs.appendChild(tabSlidesBtn);
        modeBar.appendChild(tabs);
        card.appendChild(modeBar);
      }

      // 1) 图文分步舞台
      const slidesWrap = el('div', 'slides-container');
      const stage = el('div', 'frame-stage' + (showTitle ? ' compact' : ''));
      const img = el('img');
      const badge = el('div', 'step-badge');
      const zoomBtn = el('button', 'zoom-pill-btn');
      zoomBtn.type = 'button';
      zoomBtn.innerHTML = `${ICONS.zoom}<span>${this.i18n.ui('zoomHint', lang)}</span>`;

      const openCurrentZoom = (trigger) => {
        const src = frames[Math.min(current, frames.length - 1)];
        const cap = `${tv.title || ''} · ${this.i18n.ui('stepBadge', lang)} ${current + 1}/${count}：${steps[current] || ''}`;
        if (src) this.lightbox.open(src, cap, trigger);
      };
      img.addEventListener('click', () => openCurrentZoom(img));
      zoomBtn.addEventListener('click', () => openCurrentZoom(zoomBtn));

      const dotsWrap = el('div', 'frame-dots');
      const dots = [];
      for (let i = 0; i < count; i++) {
        const d = el('button', 'frame-dot');
        d.type = 'button';
        d.setAttribute('aria-label', `步骤 ${i + 1}`);
        d.addEventListener('click', () => { pauseSlides(); show(i); });
        dots.push(d);
        dotsWrap.appendChild(d);
      }

      stage.appendChild(img);
      stage.appendChild(badge);
      stage.appendChild(zoomBtn);
      stage.appendChild(dotsWrap);
      slidesWrap.appendChild(stage);

      const controls = el('div', 'card-controls');
      const playBtn = el('button', 'ghost-btn', this.i18n.ui('stepPause', lang));
      const prevBtn = el('button', 'ghost-btn', this.i18n.ui('stepPrev', lang));
      const nextBtn = el('button', 'ghost-btn', this.i18n.ui('stepNext', lang));
      const replayBtn = el('button', 'ghost-btn', this.i18n.ui('stepReplay', lang));
      [playBtn, prevBtn, nextBtn, replayBtn].forEach(btn => { btn.type = 'button'; controls.appendChild(btn); });

      const appendWizardBtn = (host) => {
        if (this.wizard && steps.length > 0) {
          const wzBtn = el('button', 'ghost-btn wizard-trigger-btn', '✦ ' + this.i18n.ui('wizardOpenBtn', lang));
          wzBtn.type = 'button';
          wzBtn.addEventListener('click', () => {
            pauseSlides();
            if (videoCtrl) videoCtrl.pause();
            this.wizard.open({ title: tv.title, steps: steps, frames: frames, tip: tv.tip }, wzBtn);
          });
          host.appendChild(wzBtn);
        }
      };
      appendWizardBtn(controls);
      slidesWrap.appendChild(controls);

      // 2) 步骤文字列表（同时与图文轮播及视频进度双向联动高亮！）
      const stepList = el('div', 'step-list');
      const rows = [];

      // 3) 视频播放器（UR-09 封面懒加载 + UR-12 六项控制）
      let videoCtrl = null;
      if (hasVideo) {
        videoCtrl = this._buildVideoSection(b.video, tv, lang, showTitle, (stepIdx) => {
          rows.forEach((r, i) => r.classList.toggle('active', i === stepIdx));
        }, appendWizardBtn);
        card.appendChild(videoCtrl.el);
        slidesWrap.hidden = true;
      }
      card.appendChild(slidesWrap);

      steps.forEach((line, idx) => {
        const row = el('div', 'step-row');
        row.appendChild(el('div', 'step-num', String(idx + 1)));
        row.appendChild(el('div', 'step-text', line));
        row.addEventListener('click', () => {
          if (activeMode === 'video' && videoCtrl) {
            videoCtrl.seekToStep(idx);
          } else {
            pauseSlides();
            show(idx);
          }
        });
        rows.push(row);
        stepList.appendChild(row);
      });
      card.appendChild(stepList);

      if (tv.tip) {
        const tipBox = this._buildCallout('caution', { title: '', content: this.i18n.ui('cautionPrefix', lang) + tv.tip }, lang);
        tipBox.classList.add('card-tip');
        card.appendChild(tipBox);
      }

      const show = (idx) => {
        current = idx;
        if (frames.length) {
          img.src = frames[Math.min(idx, frames.length - 1)];
          img.alt = steps[idx] || tv.title || '';
        }
        badge.textContent = `${this.i18n.ui('stepBadge', lang)} ${idx + 1} / ${count}`;
        dots.forEach((d, i) => d.classList.toggle('active', i === idx));
        rows.forEach((r, i) => r.classList.toggle('active', i === idx));
      };

      const playSlides = () => {
        if (timerId || count <= 1 || activeMode !== 'slides') return;
        timerId = setInterval(() => show((current + 1) % count), 2600);
        this._timers.push(timerId);
        playBtn.textContent = this.i18n.ui('stepPause', lang);
      };

      const pauseSlides = () => {
        if (timerId) {
          clearInterval(timerId);
          timerId = null;
        }
        playBtn.textContent = this.i18n.ui('stepPlay', lang);
      };

      playBtn.addEventListener('click', () => { if (timerId) pauseSlides(); else playSlides(); });
      prevBtn.addEventListener('click', () => { pauseSlides(); show(Math.max(0, current - 1)); });
      nextBtn.addEventListener('click', () => { pauseSlides(); show(Math.min(count - 1, current + 1)); });
      replayBtn.addEventListener('click', () => { pauseSlides(); show(0); playSlides(); });

      if (hasVideo) {
        tabVideoBtn.addEventListener('click', () => {
          activeMode = 'video';
          tabVideoBtn.classList.add('active');
          tabSlidesBtn.classList.remove('active');
          pauseSlides();
          slidesWrap.hidden = true;
          videoCtrl.el.hidden = false;
        });
        tabSlidesBtn.addEventListener('click', () => {
          activeMode = 'slides';
          tabSlidesBtn.classList.add('active');
          tabVideoBtn.classList.remove('active');
          videoCtrl.pause();
          videoCtrl.el.hidden = true;
          slidesWrap.hidden = false;
          playSlides();
        });
      }

      show(0);
      if (!hasVideo) playSlides();
      return card;
    }

    /** UR-09 / UR-11 / UR-12 HTML5 视频播放器组件（点击封面才加载 + 六项控制） */
    _buildVideoSection(vcfg, tv, lang, compact, onStepSync, appendWizardBtn) {
      const wrap = el('div', 'video-container');
      const stage = el('div', 'video-stage' + (compact ? ' compact' : ''));

      const video = document.createElement('video');
      video.className = 'video-el';
      video.playsInline = true;
      video.preload = 'none';
      video.poster = vcfg.poster || '';
      this._videos.push(video);
      stage.appendChild(video);

      const fmtTime = (sec) => {
        const s = Math.max(0, Math.floor(Number.isFinite(sec) ? sec : 0));
        const m = Math.floor(s / 60);
        return `${String(m).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;
      };

      // UR-09：播放前展示封面图、时长与提示文案，点击封面后才加载视频资源
      const cover = el('div', 'video-cover');
      const coverImg = el('img');
      coverImg.src = vcfg.poster || '';
      coverImg.alt = tv.title || '';
      const playCircle = el('button', 'video-play-circle');
      playCircle.type = 'button';
      playCircle.setAttribute('aria-label', this.i18n.ui('vidPlay', lang));
      playCircle.innerHTML = '<svg width="26" height="26" viewBox="0 0 24 24" fill="currentColor"><polygon points="6 3 20 12 6 21 6 3"></polygon></svg>';
      const coverMeta = el('div', 'video-cover-meta',
        `MP4 · ${fmtTime(vcfg.durationSec || 12)} · ${this.i18n.ui('vidCoverHint', lang)}`);
      cover.appendChild(coverImg);
      cover.appendChild(playCircle);
      cover.appendChild(coverMeta);
      stage.appendChild(cover);

      // UR-12 六项播放控制：1播放/暂停 2进度拖动 3快进快退(±10s) 4重播 5音量调节 6全屏
      const ctrlBar = el('div', 'video-ctrl-bar');
      const seekRow = el('div', 'vid-seek-row');
      const seekSlider = document.createElement('input');
      seekSlider.type = 'range';
      seekSlider.className = 'vid-slider';
      seekSlider.min = '0';
      seekSlider.max = '1000';
      seekSlider.value = '0';
      const timeLabel = el('span', 'vid-time', `00:00 / ${fmtTime(vcfg.durationSec || 12)}`);
      seekRow.appendChild(seekSlider);
      seekRow.appendChild(timeLabel);
      ctrlBar.appendChild(seekRow);

      const btnRow = el('div', 'vid-btn-row');
      const leftBtns = el('div', 'vid-btn-left');
      const rightBtns = el('div', 'vid-btn-right');

      const btnPlay = el('button', 'ghost-btn', '▶ ' + this.i18n.ui('vidPlay', lang));
      const btnBack10 = el('button', 'ghost-btn', this.i18n.ui('vidBack10', lang));
      const btnFwd10 = el('button', 'ghost-btn', this.i18n.ui('vidFwd10', lang));
      const btnReplay = el('button', 'ghost-btn', '↺ ' + this.i18n.ui('vidReplay', lang));
      [btnPlay, btnBack10, btnFwd10, btnReplay].forEach(b => { b.type = 'button'; leftBtns.appendChild(b); });

      const btnMute = el('button', 'ghost-btn', '🔊');
      btnMute.type = 'button';
      btnMute.title = this.i18n.ui('vidMute', lang);
      const volSlider = document.createElement('input');
      volSlider.type = 'range';
      volSlider.className = 'vid-vol-slider';
      volSlider.min = '0';
      volSlider.max = '1';
      volSlider.step = '0.05';
      volSlider.value = '0.8';
      const btnFull = el('button', 'ghost-btn', '⛶ ' + this.i18n.ui('vidFullscreen', lang));
      btnFull.type = 'button';

      rightBtns.appendChild(btnMute);
      rightBtns.appendChild(volSlider);
      rightBtns.appendChild(btnFull);
      if (appendWizardBtn) appendWizardBtn(rightBtns);

      btnRow.appendChild(leftBtns);
      btnRow.appendChild(rightBtns);
      ctrlBar.appendChild(btnRow);

      const errBanner = el('div', 'video-err-banner');
      errBanner.hidden = true;
      const errText = el('span', '', this.i18n.ui('vidError', lang));
      const retryBtn = el('button', 'ghost-btn', this.i18n.ui('vidRetry', lang));
      retryBtn.type = 'button';
      errBanner.appendChild(errText);
      errBanner.appendChild(retryBtn);

      wrap.appendChild(stage);
      wrap.appendChild(ctrlBar);
      wrap.appendChild(errBanner);

      let loaded = false;
      let scrubbing = false;
      const ensureLoaded = () => {
        if (!loaded) {
          video.src = vcfg.src;
          video.volume = parseFloat(volSlider.value);
          video.load();
          loaded = true;
        }
        cover.hidden = true;
        errBanner.hidden = true;
      };

      const startPlay = () => {
        ensureLoaded();
        const p = video.play();
        if (p && typeof p.catch === 'function') {
          p.catch(() => {});
        }
      };

      cover.addEventListener('click', startPlay);

      btnPlay.addEventListener('click', () => {
        if (!loaded || video.paused || video.ended) startPlay();
        else video.pause();
      });

      video.addEventListener('play', () => {
        btnPlay.textContent = '⏸ ' + this.i18n.ui('vidPause', lang);
      });

      video.addEventListener('pause', () => {
        btnPlay.textContent = '▶ ' + this.i18n.ui('vidPlay', lang);
      });

      video.addEventListener('ended', () => {
        btnPlay.textContent = '▶ ' + this.i18n.ui('vidPlay', lang);
      });

      const syncUiTime = () => {
        const dur = Number.isFinite(video.duration) && video.duration > 0 ? video.duration : (vcfg.durationSec || 12);
        const cur = video.currentTime || 0;
        if (!scrubbing) {
          seekSlider.value = String(Math.round((cur / dur) * 1000));
        }
        timeLabel.textContent = `${fmtTime(cur)} / ${fmtTime(dur)}`;
        if (Array.isArray(vcfg.stepSeconds) && vcfg.stepSeconds.length && onStepSync) {
          let sIdx = 0;
          for (let i = 0; i < vcfg.stepSeconds.length; i++) {
            if (cur >= vcfg.stepSeconds[i] - 0.05) sIdx = i;
          }
          onStepSync(sIdx);
        }
      };

      video.addEventListener('loadedmetadata', syncUiTime);
      video.addEventListener('timeupdate', syncUiTime);

      // 2. 进度拖动
      seekSlider.addEventListener('input', () => {
        scrubbing = true;
        ensureLoaded();
        const dur = Number.isFinite(video.duration) && video.duration > 0 ? video.duration : (vcfg.durationSec || 12);
        const target = (parseFloat(seekSlider.value) / 1000) * dur;
        video.currentTime = Math.max(0, Math.min(dur, target));
        timeLabel.textContent = `${fmtTime(video.currentTime)} / ${fmtTime(dur)}`;
      });
      seekSlider.addEventListener('change', () => { scrubbing = false; });

      // 3. 快进快退 ±10 秒（设计说明书 2.4 I05：seek 限制至 0 至 duration）
      const seekDelta = (delta) => {
        ensureLoaded();
        const applyDelta = () => {
          const dur = Number.isFinite(video.duration) && video.duration > 0 ? video.duration : (vcfg.durationSec || 12);
          video.currentTime = Math.max(0, Math.min(dur, (video.currentTime || 0) + delta));
          syncUiTime();
        };
        if (video.readyState >= 1) applyDelta();
        else video.addEventListener('loadedmetadata', applyDelta, { once: true });
      };
      btnBack10.addEventListener('click', () => seekDelta(-10));
      btnFwd10.addEventListener('click', () => seekDelta(10));

      // 4. 重播
      btnReplay.addEventListener('click', () => {
        ensureLoaded();
        video.currentTime = 0;
        startPlay();
      });

      // 5. 音量调节与静音（立即生效）
      volSlider.addEventListener('input', () => {
        const v = parseFloat(volSlider.value);
        video.volume = v;
        video.muted = v === 0;
        btnMute.textContent = video.muted ? '🔇' : '🔊';
      });
      btnMute.addEventListener('click', () => {
        video.muted = !video.muted;
        btnMute.textContent = video.muted ? '🔇' : '🔊';
        if (!video.muted && video.volume === 0) {
          video.volume = 0.6;
          volSlider.value = '0.6';
        }
      });

      // 6. 全屏与退出全屏
      btnFull.addEventListener('click', () => {
        const fsEl = document.fullscreenElement || document.webkitFullscreenElement;
        if (fsEl) {
          if (document.exitFullscreen) document.exitFullscreen();
          else if (document.webkitExitFullscreen) document.webkitExitFullscreen();
        } else if (stage.requestFullscreen) {
          stage.requestFullscreen();
        } else if (stage.webkitRequestFullscreen) {
          stage.webkitRequestFullscreen();
        } else if (video.webkitEnterFullscreen) {
          ensureLoaded();
          video.webkitEnterFullscreen();
        }
      });

      const updateFsLabel = () => {
        const isFs = Boolean(document.fullscreenElement || document.webkitFullscreenElement);
        btnFull.textContent = '⛶ ' + this.i18n.ui(isFs ? 'vidExitFullscreen' : 'vidFullscreen', lang);
      };
      document.addEventListener('fullscreenchange', updateFsLabel);
      document.addEventListener('webkitfullscreenchange', updateFsLabel);

      // 异常恢复（设计说明书 3.9 表 3-2：失败时保留文字和重试）
      video.addEventListener('error', () => {
        if (!loaded) return;
        errBanner.hidden = false;
      });
      retryBtn.addEventListener('click', () => {
        loaded = false;
        startPlay();
      });

      return {
        el: wrap,
        pause: () => { try { video.pause(); } catch (_) {} },
        seekToStep: (idx) => {
          const ts = (vcfg.stepSeconds && vcfg.stepSeconds[idx]) || 0;
          ensureLoaded();
          const jump = () => {
            video.currentTime = ts;
            startPlay();
          };
          if (video.readyState >= 1) jump();
          else video.addEventListener('loadedmetadata', jump, { once: true });
        }
      };
    }

    /** UR-16 FAQ 按主题分组折叠面板（展开状态在会话内保持） */
    _buildFaqSection(faqBlocks, lang) {
      const wrap = el('section', 'faq-section');
      const toolbar = el('div', 'faq-toolbar');
      toolbar.appendChild(el('p', 'faq-intro', this.i18n.ui('faqIntro', lang)));

      const btnGroup = el('div');
      const expandAllBtn = el('button', 'ghost-btn', this.i18n.ui('faqExpandAll', lang));
      const collapseAllBtn = el('button', 'ghost-btn', this.i18n.ui('faqCollapseAll', lang));
      expandAllBtn.type = 'button';
      collapseAllBtn.type = 'button';
      btnGroup.appendChild(expandAllBtn);
      btnGroup.appendChild(collapseAllBtn);
      toolbar.appendChild(btnGroup);
      wrap.appendChild(toolbar);

      const groups = new Map();
      faqBlocks.forEach(b => {
        const tv = this.i18n.text(b.blockId, lang);
        const topic = tv.tip || b.faqTopic || '常见问题';
        if (!groups.has(topic)) groups.set(topic, []);
        groups.get(topic).push({ block: b, tv: tv });
      });

      const itemEls = [];
      groups.forEach((entries, topic) => {
        const gEl = el('div', 'faq-group');
        gEl.appendChild(el('h2', 'faq-group-title', topic));

        entries.forEach(({ block, tv }) => {
          const isOpen = this.expandedFaqIds && this.expandedFaqIds.has(block.blockId);
          const item = el('div', 'wash-block faq-item' + (isOpen ? ' open' : ''));
          item.id = 'block-' + block.blockId;

          const qBtn = el('button', 'faq-q-btn');
          qBtn.type = 'button';
          qBtn.setAttribute('aria-expanded', String(Boolean(isOpen)));
          const qSpan = el('span', '', tv.title);
          const chev = el('span', 'faq-chevron', isOpen ? '−' : '+');
          qBtn.appendChild(qSpan);
          qBtn.appendChild(chev);

          const ans = el('div', 'faq-answer', tv.content);

          qBtn.addEventListener('click', () => {
            const nextOpen = !item.classList.contains('open');
            item.classList.toggle('open', nextOpen);
            qBtn.setAttribute('aria-expanded', String(nextOpen));
            chev.textContent = nextOpen ? '−' : '+';
            if (this.expandedFaqIds) {
              if (nextOpen) this.expandedFaqIds.add(block.blockId);
              else this.expandedFaqIds.delete(block.blockId);
            }
          });

          item.appendChild(qBtn);
          item.appendChild(ans);
          gEl.appendChild(item);
          itemEls.push({ item, qBtn, chev, blockId: block.blockId });
        });

        wrap.appendChild(gEl);
      });

      expandAllBtn.addEventListener('click', () => {
        itemEls.forEach(({ item, qBtn, chev, blockId }) => {
          item.classList.add('open');
          qBtn.setAttribute('aria-expanded', 'true');
          chev.textContent = '−';
          if (this.expandedFaqIds) this.expandedFaqIds.add(blockId);
        });
      });

      collapseAllBtn.addEventListener('click', () => {
        itemEls.forEach(({ item, qBtn, chev, blockId }) => {
          item.classList.remove('open');
          qBtn.setAttribute('aria-expanded', 'false');
          chev.textContent = '+';
          if (this.expandedFaqIds) this.expandedFaqIds.delete(blockId);
        });
      });

      return wrap;
    }

    /** UR-15 / UR-17 顶栏搜索弹出浮层面板（点击输入框即弹出热门词，输入即实时刷新命中结果或无结果推荐） */
    buildSearchPanel(searchResult, lang, callbacks) {
      const panel = el('div', 'search-panel-inner');
      const isIdle = !searchResult.query;
      const head = el('div', 'search-panel-head');
      const titleText = isIdle
        ? this.i18n.ui('searchRecommendKeywords', lang)
        : `${this.i18n.ui('searchResultTitle', lang)}：“${searchResult.query}”（${searchResult.hits.length}）`;
      const title = el('h2', 'search-panel-title', titleText);
      const backBtn = el('button', 'ghost-btn', '✕');
      backBtn.type = 'button';
      backBtn.addEventListener('click', () => callbacks.onClose());
      head.appendChild(title);
      head.appendChild(backBtn);
      panel.appendChild(head);

      if (!isIdle && searchResult.hits.length > 0) {
        const list = el('div', 'search-result-list');
        searchResult.hits.slice(0, 12).forEach(hit => {
          const card = el('button', 'search-hit-card');
          card.type = 'button';

          const top = el('div', 'search-hit-top');
          top.appendChild(el('span', 'search-hit-chapter', hit.chapterTitle));
          top.appendChild(el('span', 'search-hit-count', `${hit.hitCount} ${this.i18n.ui('searchHitUnit', lang)}`));
          card.appendChild(top);

          const hTitle = el('div', 'search-hit-title');
          appendHighlightedText(hTitle, hit.title, searchResult.terms);
          card.appendChild(hTitle);

          const snip = el('div', 'search-hit-snippet');
          appendHighlightedText(snip, hit.snippet, searchResult.terms);
          card.appendChild(snip);

          card.addEventListener('click', () => callbacks.onSelectHit(hit, searchResult.terms));
          list.appendChild(card);
        });
        panel.appendChild(list);
      } else {
        const empty = el('div', 'search-empty');
        if (!isIdle) {
          empty.appendChild(el('p', 'search-empty-title', this.i18n.ui('searchEmptyTitle', lang)));
          empty.appendChild(el('p', 'search-empty-hint', this.i18n.ui('searchEmptyHint', lang)));
        }

        const sug = searchResult.suggestions || { keywords: [], chapters: [] };
        if (sug.keywords && sug.keywords.length) {
          const kwRow = el('div', 'search-rec-group');
          kwRow.appendChild(el('span', 'search-rec-label', this.i18n.ui('searchRecommendKeywords', lang) + '：'));
          sug.keywords.forEach(kw => {
            const chip = el('button', 'rec-chip', kw);
            chip.type = 'button';
            chip.addEventListener('click', () => callbacks.onApplyKeyword(kw));
            kwRow.appendChild(chip);
          });
          empty.appendChild(kwRow);
        }

        if (sug.chapters && sug.chapters.length) {
          const chRow = el('div', 'search-rec-group');
          chRow.appendChild(el('span', 'search-rec-label', this.i18n.ui('searchRecommendChapters', lang) + '：'));
          sug.chapters.forEach(ch => {
            const chip = el('button', 'rec-chip', ch.title);
            chip.type = 'button';
            chip.addEventListener('click', () => callbacks.onOpenChapter(ch.chapterId));
            chRow.appendChild(chip);
          });
          empty.appendChild(chRow);
        }
        panel.appendChild(empty);
      }

      return panel;
    }

    /** C12 ~ C14 章节底部栏与 UR-21 使用反馈提交（10~500 字校验 + 本地保存与 CSV 导出） */
    _buildChapterFooter(chapterId, chapterTitle, lang, anyFallback) {
      const foot = el('footer', 'chapter-footer');
      const bar = el('div', 'chapter-footer-bar');

      const left = el('div', 'footer-left');
      const fbBtn = el('button', 'feedback-link-btn', this.i18n.ui('feedbackBtn', lang));
      fbBtn.type = 'button';
      left.appendChild(fbBtn);

      const savedCountSpan = el('span', '');
      const exportBtn = el('button', 'ghost-btn', this.i18n.ui('feedbackExport', lang));
      exportBtn.type = 'button';

      const refreshCount = () => {
        const count = this.feedback ? this.feedback.list().length : 0;
        savedCountSpan.textContent = count > 0 ? `${this.i18n.ui('feedbackSavedCount', lang)} (${count})` : '';
        exportBtn.hidden = count === 0;
      };
      refreshCount();

      exportBtn.addEventListener('click', () => {
        if (!this.feedback) return;
        const blob = new Blob([this.feedback.toCsv()], { type: 'text/csv;charset=utf-8' });
        const url = URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = `manual-feedback-${this.data.releaseId()}.csv`;
        document.body.appendChild(a);
        a.click();
        a.remove();
        URL.revokeObjectURL(url);
      });

      left.appendChild(savedCountSpan);
      left.appendChild(exportBtn);

      const right = el('div', 'footer-right');
      const statusStr = anyFallback
        ? `${this.i18n.ui('langCurrentStatus', lang)} · ${this.i18n.ui('fallbackBadge', lang)}`
        : this.i18n.ui('langCurrentStatus', lang);
      right.appendChild(el('span', '', statusStr));
      right.appendChild(el('span', '', `${this.i18n.manual(lang).version} · ${this.data.releaseId()}`));

      bar.appendChild(left);
      bar.appendChild(right);
      foot.appendChild(bar);

      const formBox = el('div', 'feedback-panel');
      formBox.hidden = true;
      formBox.appendChild(el('h3', '', `${this.i18n.ui('feedbackTitle', lang)} · ${chapterTitle}`));
      formBox.appendChild(el('p', 'feedback-hint', this.i18n.ui('feedbackHint', lang)));

      const ta = el('textarea', 'feedback-textarea');
      ta.maxLength = 500;
      ta.placeholder = this.i18n.ui('feedbackPlaceholder', lang);
      formBox.appendChild(ta);

      const actions = el('div', 'feedback-actions');
      const counter = el('span', 'feedback-counter', '0 / 500');
      const btnWrap = el('div');
      const cancelBtn = el('button', 'ghost-btn', this.i18n.ui('feedbackCancel', lang));
      cancelBtn.type = 'button';
      const submitBtn = el('button', 'primary-pill', this.i18n.ui('feedbackSubmit', lang));
      submitBtn.type = 'button';
      btnWrap.appendChild(cancelBtn);
      btnWrap.appendChild(submitBtn);
      actions.appendChild(counter);
      actions.appendChild(btnWrap);
      formBox.appendChild(actions);

      const msg = el('div', 'feedback-msg');
      msg.hidden = true;
      formBox.appendChild(msg);

      ta.addEventListener('input', () => {
        counter.textContent = `${Array.from(ta.value.trim()).length} / 500`;
        msg.hidden = true;
      });

      fbBtn.addEventListener('click', () => {
        formBox.hidden = !formBox.hidden;
        if (!formBox.hidden) ta.focus();
      });

      cancelBtn.addEventListener('click', () => { formBox.hidden = true; });

      submitBtn.addEventListener('click', () => {
        if (!this.feedback) return;
        const res = this.feedback.submit(ta.value, chapterId, lang);
        msg.hidden = false;
        if (!res.ok) {
          msg.className = 'feedback-msg err';
          msg.textContent = `${this.i18n.ui('feedbackErrLen', lang)}${res.error.message})`;
          return;
        }
        ta.value = '';
        counter.textContent = '0 / 500';
        msg.className = 'feedback-msg ok';
        msg.textContent = this.i18n.ui('feedbackSuccess', lang);
        refreshCount();
      });

      foot.appendChild(formBox);
      return foot;
    }
  }

  global.ManualApp = global.ManualApp || {};
  global.ManualApp.ImageLightbox = ImageLightbox;
  global.ManualApp.StepWizard = StepWizard;
  global.ManualApp.ContentRenderer = ContentRenderer;
  global.ManualApp.highlightBlockDom = highlightBlockDom;
})(window);
