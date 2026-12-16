/**
 * L2 应用协调层（软件设计说明书 2.1 / 3.1 / 3.3）
 * - ReaderController 统一协调章节路由、URL hash、目录抽屉、深浅色主题与锚点闪烁定位
 */
(function (global) {
  'use strict';

  class ReaderController {
    constructor() {
      this.data = new global.ManualApp.DataAdapter();
      this.i18n = new global.ManualApp.I18nService(this.data);
      this.chapters = new global.ManualApp.ChapterService(this.data, this.i18n);
      this.searchService = new global.ManualApp.SearchService(this.data, this.i18n, this.chapters);
      this.feedbackService = new global.ManualApp.FeedbackService(this.data);

      let initLang = 'zh-CN';
      try {
        const savedLang = sessionStorage.getItem('manual_lang');
        if (savedLang === 'en' || savedLang === 'zh-CN') initLang = savedLang;
      } catch (_) {}

      this.state = {
        lang: initLang,
        chapterId: null,
        dark: false,
        searchQuery: '',
        expandedFaqIds: new Set(['b-faq-01'])
      };
      this._searchDebounce = null;
      this._searchPanelEl = null;

      this.shellEl = document.getElementById('app-shell');
      this.tocNavEl = document.getElementById('toc-nav');
      this.tocFootEl = document.getElementById('toc-footer');
      this.viewportEl = document.getElementById('reading-viewport');
      this.brandTitleEl = document.getElementById('brand-title');
      this.brandSubEl = document.getElementById('brand-sub');
      this.verTagEl = document.getElementById('ver-tag');
      this.themeBtnEl = document.getElementById('theme-btn');

      this.lightbox = new global.ManualApp.ImageLightbox(this.i18n, () => this.state.lang);
      this.wizard = new global.ManualApp.StepWizard(this.i18n, () => this.state.lang);
      this.renderer = new global.ManualApp.ContentRenderer(
        this.data, this.chapters, this.i18n, this.lightbox,
        {
          wizard: this.wizard,
          feedback: this.feedbackService,
          onNavigate: (cid, anchor) => this.openChapter(cid, anchor),
          onAnchor: (blockId) => this.scrollToBlock(blockId),
          expandedFaqIds: this.state.expandedFaqIds
        }
      );
    }

    async init() {
      const res = await this.data.loadRelease();
      if (!res.ok) {
        this.viewportEl.innerHTML = `<div class="reading-column"><div class="callout callout-warning"><div class="callout-head">${res.error.code}</div><div>${res.error.message}</div></div></div>`;
        return;
      }

      try {
        const savedTheme = localStorage.getItem('manual_theme');
        if (savedTheme === 'dark') this.setDark(true);
      } catch (_) {}

      this._bindShellEvents();
      this._mountSearchBar();
      this._mountLangSwitch();
      this._renderHeaderAndToc();

      const initial = this._parseHash() || { chapterId: this.data.rootChapters()[0].chapterId, anchor: null };
      if (initial.lang && (initial.lang === 'en' || initial.lang === 'zh-CN')) {
        this.state.lang = initial.lang;
        this._renderHeaderAndToc();
      }
      this.openChapter(initial.chapterId, initial.anchor, false);
      if (initial.query) {
        this.searchInputEl.value = initial.query;
        this.runSearch(initial.query);
      }
    }

    _mountLangSwitch() {
      const slot = document.getElementById('topbar-lang-slot');
      const btn = document.createElement('button');
      btn.id = 'lang-switch-btn';
      btn.type = 'button';
      btn.className = 'lang-btn';
      btn.addEventListener('click', () => {
        const nextLang = this.state.lang === 'zh-CN' ? 'en' : 'zh-CN';
        this.switchLanguage(nextLang);
      });
      slot.innerHTML = '';
      slot.appendChild(btn);
      this.langBtnEl = btn;
    }

    /** UR-18 / UR-19 切换语言并恢复当前章节与相对滚动位置（偏差 < 1 屏） */
    switchLanguage(nextLang) {
      if (nextLang === this.state.lang) return;
      const docEl = document.documentElement;
      const maxScroll = Math.max(1, docEl.scrollHeight - window.innerHeight);
      const relativeRatio = Math.min(1, Math.max(0, window.scrollY / maxScroll));
      const curChapter = this.state.chapterId || this.data.rootChapters()[0].chapterId;
      const activeQuery = this.state.searchQuery;

      this.state.lang = nextLang;
      docEl.lang = nextLang;
      try { sessionStorage.setItem('manual_lang', nextLang); } catch (_) {}

      this._renderHeaderAndToc();
      this.openChapter(curChapter, null, false);

      if (activeQuery) {
        this.searchInputEl.value = activeQuery;
        this.runSearch(activeQuery);
      }

      requestAnimationFrame(() => {
        const nextMax = Math.max(0, docEl.scrollHeight - window.innerHeight);
        window.scrollTo(0, Math.round(relativeRatio * nextMax));
      });
    }

    _mountSearchBar() {
      const slot = document.getElementById('topbar-search-slot');
      slot.innerHTML = `
        <div class="search-box">
          <span class="search-icon">
            <svg width="15" height="15" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><circle cx="11" cy="11" r="7.5"></circle><line x1="21" y1="21" x2="16.65" y2="16.65"></line></svg>
          </span>
          <input id="search-input" class="search-input" type="text" maxlength="100" autocomplete="off" />
          <button id="search-clear" class="search-clear-btn" type="button" hidden aria-label="清除搜索">✕</button>
          <button id="search-submit" class="search-submit-btn" type="button"></button>
        </div>
        <div id="search-dropdown" class="search-dropdown" hidden></div>
      `;
      this.searchSlotEl = slot;
      this.searchInputEl = document.getElementById('search-input');
      this.searchClearEl = document.getElementById('search-clear');
      this.searchSubmitEl = document.getElementById('search-submit');
      this.searchDropdownEl = document.getElementById('search-dropdown');
      this._updateSearchTexts();

      const triggerLive = () => {
        const val = this.searchInputEl.value;
        this.searchClearEl.hidden = !val;
        clearTimeout(this._searchDebounce);
        this._searchDebounce = setTimeout(() => this.runSearch(val, true), 60);
      };

      this.searchInputEl.addEventListener('focus', () => {
        this.runSearch(this.searchInputEl.value, true);
      });
      this.searchInputEl.addEventListener('input', triggerLive);
      this.searchInputEl.addEventListener('compositionend', triggerLive);
      this.searchInputEl.addEventListener('keyup', (e) => {
        if (e.key !== 'Escape') triggerLive();
      });

      this.searchInputEl.addEventListener('keydown', (e) => {
        if (e.key === 'Enter') {
          e.preventDefault();
          clearTimeout(this._searchDebounce);
          this.runSearch(this.searchInputEl.value, true);
        } else if (e.key === 'Escape') {
          this.hideSearchDropdown();
          this.searchInputEl.blur();
        }
      });

      this.searchSubmitEl.addEventListener('click', () => {
        clearTimeout(this._searchDebounce);
        this.runSearch(this.searchInputEl.value, true);
      });

      this.searchClearEl.addEventListener('click', () => {
        this.searchInputEl.value = '';
        this.searchClearEl.hidden = true;
        this.runSearch('', true);
        this.searchInputEl.focus();
      });

      document.addEventListener('pointerdown', (e) => {
        if (this.searchDropdownEl && !this.searchDropdownEl.hidden && !this.searchSlotEl.contains(e.target)) {
          this.hideSearchDropdown();
        }
      });
    }

    _updateSearchTexts() {
      if (this.searchInputEl) {
        this.searchInputEl.placeholder = this.i18n.ui('searchPlaceholder', this.state.lang);
      }
      if (this.searchSubmitEl) {
        this.searchSubmitEl.textContent = this.i18n.ui('searchBtn', this.state.lang);
      }
    }

    runSearch(rawQuery, showEmptySuggestions = true) {
      const q = (rawQuery || '').trim();
      this.state.searchQuery = q;
      if (this.searchClearEl) this.searchClearEl.hidden = !q;

      if (!q && !showEmptySuggestions) {
        this.hideSearchDropdown();
        return;
      }

      const res = this.searchService.search(q, this.state.lang);
      if (!res.ok || !this.searchDropdownEl) return;

      this.searchDropdownEl.innerHTML = '';
      this.searchDropdownEl.appendChild(
        this.renderer.buildSearchPanel(res.data, this.state.lang, {
          onClose: () => this.hideSearchDropdown(),
          onSelectHit: (hit, terms) => {
            if (hit.blockType === 'faq' && hit.blockId) {
              this.state.expandedFaqIds.add(hit.blockId);
            }
            this.hideSearchDropdown();
            this.openChapter(hit.chapterId, hit.blockId);
            requestAnimationFrame(() => {
              const target = hit.blockId
                ? document.getElementById('block-' + hit.blockId)
                : this.viewportEl.querySelector('.reading-column');
              if (target) global.ManualApp.highlightBlockDom(target, terms);
            });
          },
          onApplyKeyword: (kw) => {
            this.searchInputEl.value = kw;
            this.runSearch(kw, true);
          },
          onOpenChapter: (cid) => {
            this.hideSearchDropdown();
            this.openChapter(cid, null);
          }
        })
      );
      this.searchDropdownEl.hidden = false;
    }

    hideSearchDropdown() {
      if (this.searchDropdownEl) {
        this.searchDropdownEl.hidden = true;
      }
    }

    clearSearch() {
      this.state.searchQuery = '';
      if (this.searchInputEl) this.searchInputEl.value = '';
      if (this.searchClearEl) this.searchClearEl.hidden = true;
      this.hideSearchDropdown();
    }

    _bindShellEvents() {
      document.getElementById('toc-toggle').addEventListener('click', () => {
        if (window.innerWidth <= 768) {
          this.shellEl.classList.toggle('mobile-toc-open');
        } else {
          this.shellEl.classList.toggle('toc-collapsed');
        }
      });

      document.getElementById('toc-backdrop').addEventListener('click', () => {
        this.shellEl.classList.remove('mobile-toc-open');
      });

      document.getElementById('brand-home').addEventListener('click', () => {
        this.openChapter('c-overview', null);
      });

      this.themeBtnEl.addEventListener('click', () => this.setDark(!this.state.dark));

      window.addEventListener('hashchange', () => {
        const parsed = this._parseHash();
        if (parsed && parsed.chapterId !== this.state.chapterId) {
          this.openChapter(parsed.chapterId, parsed.anchor, false);
        }
      });
    }

    setDark(dark) {
      this.state.dark = dark;
      document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light');
      try { localStorage.setItem('manual_theme', dark ? 'dark' : 'light'); } catch (_) {}
      if (this.data.release()) {
        const label = dark ? this.i18n.ui('themeLight', this.state.lang) : this.i18n.ui('themeDark', this.state.lang);
        this.themeBtnEl.innerHTML = (dark ? '☀ ' : '☾ ') + label;
      }
    }

    _renderHeaderAndToc() {
      const lang = this.state.lang;
      const m = this.i18n.manual(lang);
      const suffix = this.i18n.ui('brandSubSuffix', lang);
      const incTag = this.i18n.ui('verIncrement', lang);
      document.title = `${m.productName} ${m.model} · ${suffix}`;
      this.brandTitleEl.textContent = m.productName;
      this.brandSubEl.textContent = `${m.model} ${suffix}`;
      this.verTagEl.textContent = `${m.version} · ${incTag}`;
      if (this.langBtnEl) {
        this.langBtnEl.textContent = this.i18n.ui('langSwitchBtn', lang);
      }
      this._updateSearchTexts();
      this.setDark(this.state.dark);

      this.tocNavEl.innerHTML = '';
      this.chapters.flatTree(lang).forEach(node => {
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'toc-item' + (node.chapterId === this.state.chapterId ? ' active' : '');
        btn.dataset.chapterId = node.chapterId;
        btn.dataset.depth = String(node.depth);
        btn.textContent = node.title;
        btn.addEventListener('click', () => {
          this.shellEl.classList.remove('mobile-toc-open');
          this.openChapter(node.chapterId, null);
        });
        this.tocNavEl.appendChild(btn);
      });

      this.tocFootEl.textContent = `${incTag} · ${this.data.releaseId()} · ${this.i18n.ui('offlineReady', lang)}`;
    }

    openChapter(chapterId, anchorBlockId, pushHash = true) {
      const res = this.chapters.getChapterView(chapterId, this.state.lang);
      if (!res.ok) return;

      this.state.chapterId = chapterId;
      this.tocNavEl.querySelectorAll('.toc-item').forEach(el => {
        el.classList.toggle('active', el.dataset.chapterId === chapterId);
      });

      this.viewportEl.innerHTML = '';
      this.viewportEl.appendChild(this.renderer.render(res.data, this.state.lang));

      if (pushHash) {
        const nextHash = anchorBlockId ? `#${chapterId}:${anchorBlockId}` : `#${chapterId}`;
        try {
          if (location.hash !== nextHash) history.replaceState(null, '', nextHash);
        } catch (_) {
          location.hash = nextHash;
        }
      }

      if (anchorBlockId) {
        requestAnimationFrame(() => this.scrollToBlock(anchorBlockId));
      } else {
        window.scrollTo(0, 0);
      }
    }

    scrollToBlock(blockId) {
      const target = document.getElementById('block-' + blockId);
      if (!target) return;
      target.scrollIntoView({ behavior: 'smooth', block: 'start' });
      target.classList.remove('flashing');
      void target.offsetWidth;
      target.classList.add('flashing');
      setTimeout(() => target.classList.remove('flashing'), 1400);
    }

    _parseHash() {
      const raw = (location.hash || '').replace(/^#/, '').trim();
      if (!raw) return null;
      const [mainPart, qPart] = raw.split('?');
      const [cid, anchor] = mainPart.split(':');
      let query = null;
      let lang = null;
      if (qPart) {
        const params = new URLSearchParams(qPart);
        if (params.get('q')) query = params.get('q');
        if (params.get('lang')) lang = params.get('lang');
      }
      const validCid = this.data.chapter(cid) ? cid : this.data.rootChapters()[0].chapterId;
      return { chapterId: validCid, anchor: anchor || null, query: query, lang: lang };
    }
  }

  document.addEventListener('DOMContentLoaded', () => {
    const app = new ReaderController();
    global.__MANUAL_APP__ = app;
    app.init();
  });
})(window);
