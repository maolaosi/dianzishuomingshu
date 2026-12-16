/**
 * L3 领域服务层（软件设计说明书 2.1 / 3.1 / 3.5）
 * - ChapterService：三级章节树、面包屑与章节视图组装
 * - I18nService：界面词典与内容块多语言读取（支持 BR-02 缺译文默认语言回退）
 */
(function (global) {
  'use strict';

  class I18nService {
    constructor(dataAdapter) {
      this.data = dataAdapter;
      this.defaultLang = 'zh-CN';
    }

    manual(lang) {
      const rel = this.data.release();
      return (rel.manualI18n && rel.manualI18n[lang]) || rel.manual;
    }

    chapterTitle(titleKey, lang) {
      const dict = (this.data.release().chapterTitleDict || {});
      return (dict[lang] && dict[lang][titleKey])
        || (dict[this.defaultLang] && dict[this.defaultLang][titleKey])
        || titleKey;
    }

    ui(key, lang) {
      const dict = (this.data.release().uiDict || {});
      return (dict[lang] && dict[lang][key])
        || (dict[this.defaultLang] && dict[this.defaultLang][key])
        || key;
    }

    text(blockId, lang) {
      const list = this.data.release().i18n || [];
      let hit = list.find(t => t.blockId === blockId && t.lang === lang);
      let fallback = false;
      if (!hit && lang !== this.defaultLang) {
        hit = list.find(t => t.blockId === blockId && t.lang === this.defaultLang);
        fallback = Boolean(hit);
      }
      if (!hit) {
        return { title: '', content: '', bullets: [], position: '', role: '', tip: '', fallback: false };
      }
      return {
        title: hit.title || '',
        content: hit.content || '',
        bullets: hit.bullets || [],
        position: hit.position || '',
        role: hit.role || '',
        tip: hit.tip || '',
        fallback: fallback
      };
    }
  }

  class ChapterService {
    constructor(dataAdapter, i18nService) {
      this.data = dataAdapter;
      this.i18n = i18nService;
    }

    flatTree(lang) {
      const out = [];
      const walk = (nodes, depth) => {
        nodes.forEach(c => {
          out.push({
            chapterId: c.chapterId,
            title: this.i18n.chapterTitle(c.titleKey, lang),
            depth: depth
          });
          if (depth < 2) {
            walk(this.data.childrenOf(c.chapterId), depth + 1);
          }
        });
      };
      walk(this.data.rootChapters(), 0);
      return out;
    }

    breadcrumbs(chapterId, lang) {
      const chain = [];
      let cur = this.data.chapter(chapterId);
      let guard = 0;
      while (cur && guard++ < 6) {
        chain.unshift({
          chapterId: cur.chapterId,
          title: this.i18n.chapterTitle(cur.titleKey, lang)
        });
        cur = cur.parentId ? this.data.chapter(cur.parentId) : null;
      }
      return chain;
    }

    getChapterView(chapterId, lang) {
      const ch = this.data.chapter(chapterId);
      if (!ch) {
        return global.ManualApp.Result.err('NOT_FOUND', '未知章节: ' + chapterId);
      }
      return global.ManualApp.Result.ok({
        chapter: ch,
        title: this.i18n.chapterTitle(ch.titleKey, lang),
        blocks: this.data.blocksOf(chapterId)
      }, this.data.releaseId());
    }
  }

  /**
   * UR-15 / UR-17 搜索服务（设计说明书 3.4）
   * - 仅检索已发布内容（BR-04）
   * - 排序权重：5*标题命中 + 2*步骤/FAQ问题命中 + 1*正文命中 + 10*完整短语命中
   * - 无结果时按编辑距离与字符重合度返回 <= 5 条推荐词与章节（UR-17）
   */
  class SearchService {
    constructor(dataAdapter, i18nService, chapterService) {
      this.data = dataAdapter;
      this.i18n = i18nService;
      this.chapters = chapterService;
      this._seedTerms = {
        'zh-CN': ['换滤芯', '红灯', 'E1', '睡眠模式', '童锁', '加湿器', '风变小', '日常清洁', '传感器', '遥控器', '水洗', '塑料袋'],
        'en': ['filter', 'red light', 'E1', 'sleep', 'child lock', 'humidifier', 'airflow', 'clean', 'sensor', 'remote']
      };
    }

    search(rawQuery, lang) {
      const q = (rawQuery || '').trim().replace(/\s+/g, ' ').slice(0, 100);
      if (!q) {
        return global.ManualApp.Result.ok({
          query: '',
          terms: [],
          hits: [],
          suggestions: this._recommend('', lang)
        }, this.data.releaseId());
      }

      const lowerQ = q.toLowerCase();
      let terms = lowerQ.split(' ').filter(Boolean);

      let hits = this._runIndexSearch(lowerQ, terms, lang);

      // 若当前语言未命中，跨语言（中/英）自动兜底检索
      if (hits.length === 0) {
        const altLang = lang === 'en' ? 'zh-CN' : 'en';
        hits = this._runIndexSearch(lowerQ, terms, altLang);
      }

      // 若中文复合词未完整命中，剔除虚词后要求至少命中 2 个实义双字词才二次召回
      if (hits.length === 0 && !q.includes(' ') && q.length >= 3 && q.length <= 8 && /[\u4e00-\u9fa5]/.test(q)) {
        const stopBigrams = new Set(['没有', '怎么', '什么', '可以', '不能', '不要', '这个', '那个', '需要', '是否', '如何', '为什么']);
        const bigrams = [];
        for (let i = 0; i < lowerQ.length - 1; i++) {
          const bg = lowerQ.slice(i, i + 2);
          if (/^[\u4e00-\u9fa5]{2}$/.test(bg) && !stopBigrams.has(bg)) bigrams.push(bg);
        }
        if (bigrams.length >= 2) {
          const minMatchedTerms = Math.max(2, Math.ceil(bigrams.length * 0.5));
          const fallbackHits = this._runIndexSearch(lowerQ, bigrams, lang)
            .filter(h => {
              const hay = (h.title + ' ' + h.snippet).toLowerCase();
              return bigrams.filter(bg => hay.includes(bg)).length >= minMatchedTerms;
            });
          if (fallbackHits.length > 0) {
            return global.ManualApp.Result.ok({ query: q, terms: bigrams, hits: fallbackHits, suggestions: null }, this.data.releaseId());
          }
        }
      }

      if (hits.length > 0) {
        return global.ManualApp.Result.ok({ query: q, terms: terms, hits: hits, suggestions: null }, this.data.releaseId());
      }

      return global.ManualApp.Result.ok({
        query: q,
        terms: terms,
        hits: [],
        suggestions: this._recommend(lowerQ, lang)
      }, this.data.releaseId());
    }

    _runIndexSearch(fullPhrase, terms, lang) {
      const rel = this.data.release();
      if (!rel || !rel.manual || rel.manual.status !== 'published') return [];

      const chapterOrder = new Map();
      this.chapters.flatTree(lang).forEach((n, idx) => chapterOrder.set(n.chapterId, idx));

      const results = [];

      // 同时索引产品参数页（UR-01 名称、用途与 10 项技术规格参数）
      const m = this.i18n.manual(lang);
      if (m && this.data.chapter('c-overview')) {
        const ovTitle = this.i18n.chapterTitle(this.data.chapter('c-overview').titleKey, lang);
        const paramText = (m.parameters || []).map(p => `${p.name}: ${p.value}`).join(' · ');
        const hlText = (m.highlights || []).map(h => `${h.label} ${h.value}`).join(' · ');
        const ovBody = [m.productName, m.model, m.purpose, hlText, paramText].filter(Boolean).join('  ');
        const ovHits = this._countHits(ovTitle, terms) + this._countHits(ovBody, terms);
        if (ovHits > 0) {
          results.push({
            chapterId: 'c-overview',
            chapterTitle: ovTitle,
            blockId: null,
            blockType: 'overview',
            title: `${m.productName} · ${this.i18n.ui('paramsTitle', lang)}`,
            snippet: this._makeSnippet(paramText + '  ' + m.purpose, terms),
            hitCount: ovHits,
            score: 3 * this._countHits(ovTitle, terms) + ovHits + (ovBody.toLowerCase().includes(fullPhrase) ? 10 : 0),
            chapterRank: chapterOrder.get('c-overview') || 0,
            orderNo: 0
          });
        }
      }

      (rel.blocks || []).forEach(b => {
        if (b.type === 'diagram') return;
        const ch = this.data.chapter(b.chapterId);
        if (!ch) return;

        const chTitle = this.i18n.chapterTitle(ch.titleKey, lang);
        const tv = this.i18n.text(b.blockId, lang);

        const titleStr = tv.title || chTitle || '';
        const stepStr = (tv.bullets || []).join('  ');
        const faqQuestionStr = b.type === 'faq' ? (tv.title || '') : '';
        const bodyParts = [tv.content, tv.position, tv.role, tv.tip].filter(Boolean);
        const bodyStr = bodyParts.join('  ');

        const titleHits = this._countHits(titleStr, terms);
        const stepHits = this._countHits(stepStr, terms) + (b.type === 'faq' ? this._countHits(faqQuestionStr, terms) : 0);
        const bodyHits = this._countHits(bodyStr, terms);
        const totalHits = titleHits + stepHits + bodyHits;
        if (totalHits === 0) return;

        const combined = [titleStr, stepStr, bodyStr].filter(Boolean).join(' · ');
        const phraseBonus = combined.toLowerCase().includes(fullPhrase) ? 10 : 0;
        const score = 5 * titleHits + 2 * stepHits + bodyHits + phraseBonus;

        const snippetSource = [stepStr, bodyStr, titleStr].find(s => s && this._countHits(s, terms) > 0) || combined;
        results.push({
          chapterId: b.chapterId,
          chapterTitle: chTitle,
          blockId: b.blockId,
          blockType: b.type,
          title: tv.title || chTitle,
          snippet: this._makeSnippet(snippetSource, terms),
          hitCount: totalHits,
          score: score,
          chapterRank: chapterOrder.has(b.chapterId) ? chapterOrder.get(b.chapterId) : 99,
          orderNo: b.orderNo || 0
        });
      });

      results.sort((a, b) => (b.score - a.score) || (a.chapterRank - b.chapterRank) || (a.orderNo - b.orderNo));
      return results;
    }

    _countHits(text, terms) {
      if (!text) return 0;
      const lower = text.toLowerCase();
      let count = 0;
      terms.forEach(t => {
        if (!t) return;
        let pos = 0;
        while ((pos = lower.indexOf(t, pos)) !== -1) {
          count++;
          pos += t.length;
        }
      });
      return count;
    }

    _makeSnippet(text, terms) {
      const lower = text.toLowerCase();
      let firstIdx = -1;
      terms.forEach(t => {
        const idx = lower.indexOf(t);
        if (idx !== -1 && (firstIdx === -1 || idx < firstIdx)) firstIdx = idx;
      });
      if (firstIdx === -1) return text.slice(0, 64);
      const start = Math.max(0, firstIdx - 24);
      const end = Math.min(text.length, firstIdx + 42);
      return (start > 0 ? '…' : '') + text.slice(start, end) + (end < text.length ? '…' : '');
    }

    _recommend(query, lang) {
      const pool = (this._seedTerms[lang] || this._seedTerms['zh-CN']).slice();
      const scored = pool.map(cand => {
        const cLow = cand.toLowerCase();
        const dist = this._editDistance(query, cLow);
        let overlap = 0;
        for (const ch of query) {
          if (cLow.includes(ch)) overlap++;
        }
        return { term: cand, rank: overlap * 4 - dist };
      });
      scored.sort((a, b) => b.rank - a.rank);
      const keywords = scored.slice(0, 3).map(x => x.term);

      const chapters = ['c-faq', 'c-trouble', 'c-func-filter', 'c-func-setup']
        .filter(id => this.data.chapter(id))
        .slice(0, 2)
        .map(id => ({
          chapterId: id,
          title: this.i18n.chapterTitle(this.data.chapter(id).titleKey, lang)
        }));

      return { keywords: keywords, chapters: chapters };
    }

    _editDistance(a, b) {
      const m = a.length, n = b.length;
      const dp = Array.from({ length: m + 1 }, () => new Array(n + 1).fill(0));
      for (let i = 0; i <= m; i++) dp[i][0] = i;
      for (let j = 0; j <= n; j++) dp[0][j] = j;
      for (let i = 1; i <= m; i++) {
        for (let j = 1; j <= n; j++) {
          dp[i][j] = a[i - 1] === b[j - 1]
            ? dp[i - 1][j - 1]
            : 1 + Math.min(dp[i - 1][j], dp[i][j - 1], dp[i - 1][j - 1]);
        }
      }
      return dp[m][n];
    }
  }

  /**
   * UR-21 / BR-05 使用反馈本地持久化与 CSV 导出服务（设计说明书 2.3 / 3.7 / 5.1）
   */
  class FeedbackService {
    constructor(dataAdapter) {
      this.data = dataAdapter;
      this.storageKey = 'manual_feedback_v1';
    }

    list() {
      try {
        const raw = localStorage.getItem(this.storageKey);
        return raw ? JSON.parse(raw) : [];
      } catch (_) {
        return [];
      }
    }

    submit(content, chapterId, lang) {
      const text = (content || '').trim();
      const charLen = Array.from(text).length;
      if (charLen < 10 || charLen > 500) {
        return global.ManualApp.Result.err('VALIDATION_FAILED', String(charLen));
      }
      const record = {
        feedbackId: 'fb-' + Date.now(),
        manualId: this.data.release().manual.manualId,
        releaseId: this.data.releaseId(),
        chapterId: chapterId || '',
        lang: lang || 'zh-CN',
        content: text,
        submitTime: new Date().toISOString()
      };
      const all = this.list();
      all.push(record);
      try {
        localStorage.setItem(this.storageKey, JSON.stringify(all));
      } catch (_) {}
      return global.ManualApp.Result.ok(record, this.data.releaseId());
    }

    toCsv() {
      const safeCell = (val) => {
        let s = String(val == null ? '' : val).replace(/"/g, '""');
        if (/^[=+\-@]/.test(s)) s = "'" + s;
        return `"${s}"`;
      };
      const header = ['feedbackId', 'manualId', 'releaseId', 'chapterId', 'lang', 'submitTime', 'content'].join(',');
      const rows = this.list().map(r =>
        [r.feedbackId, r.manualId, r.releaseId, r.chapterId, r.lang, r.submitTime, r.content].map(safeCell).join(',')
      );
      return '\uFEFF' + [header].concat(rows).join('\n');
    }
  }

  global.ManualApp = global.ManualApp || {};
  global.ManualApp.I18nService = I18nService;
  global.ManualApp.ChapterService = ChapterService;
  global.ManualApp.SearchService = SearchService;
  global.ManualApp.FeedbackService = FeedbackService;
})(window);
