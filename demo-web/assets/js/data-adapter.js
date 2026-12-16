/**
 * L4 数据与平台适配层（软件设计说明书 2.1 / 2.3 / 2.4）
 * - 统一 Result<T> 契约：{ ok, data, releaseId, error }
 * - 同时兼容 HTTP 静态托管（fetch release.json）与本地双击 file:// 离线打开（data-bundle.js）
 */
(function (global) {
  'use strict';

  function okResult(data, releaseId) {
    return { ok: true, data: data, releaseId: releaseId, error: null };
  }

  function errResult(code, message) {
    return { ok: false, data: null, releaseId: null, error: { code: code, message: message, retryable: false } };
  }

  class DataAdapter {
    constructor() {
      this._release = null;
      this._chaptersById = new Map();
    }

    async loadRelease() {
      try {
        if (global.location && global.location.protocol !== 'file:') {
          const resp = await fetch('content/release.json', { cache: 'no-cache' });
          if (resp.ok) {
            this._init(await resp.json());
            return okResult(this._release, this._release.releaseId);
          }
        }
      } catch (_) {
        // 回退至直接文件兼容模式 data-bundle.js
      }

      if (global.__RELEASE_DATA__) {
        this._init(global.__RELEASE_DATA__);
        return okResult(this._release, this._release.releaseId);
      }
      return errResult('CONTENT_LOAD_FAILED', '未找到已发布的说明书数据包');
    }

    _init(raw) {
      if (!raw || !raw.manual || raw.manual.status !== 'published') {
        throw new Error('Release is not in published state');
      }
      this._release = raw;
      this._chaptersById.clear();
      (raw.chapters || []).forEach(c => this._chaptersById.set(c.chapterId, c));
    }

    release() { return this._release; }
    releaseId() { return this._release ? this._release.releaseId : ''; }

    chapter(chapterId) {
      return this._chaptersById.get(chapterId) || null;
    }

    rootChapters() {
      return (this._release.chapters || [])
        .filter(c => !c.parentId)
        .slice()
        .sort((a, b) => a.orderNo - b.orderNo);
    }

    childrenOf(parentId) {
      return (this._release.chapters || [])
        .filter(c => c.parentId === parentId)
        .slice()
        .sort((a, b) => a.orderNo - b.orderNo);
    }

    blocksOf(chapterId) {
      return (this._release.blocks || [])
        .filter(b => b.chapterId === chapterId)
        .slice()
        .sort((a, b) => {
          const wa = a.warningLevel === 'warning' ? 0 : 1;
          const wb = b.warningLevel === 'warning' ? 0 : 1;
          if (wa !== wb) return wa - wb;
          return a.orderNo - b.orderNo;
        });
    }
  }

  global.ManualApp = global.ManualApp || {};
  global.ManualApp.Result = { ok: okResult, err: errResult };
  global.ManualApp.DataAdapter = DataAdapter;
})(window);
