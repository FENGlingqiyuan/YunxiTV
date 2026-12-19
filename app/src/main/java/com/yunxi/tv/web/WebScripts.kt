package com.yunxi.tv.web

/**
 * Injected once per document (and per frame when document-start scripts are
 * available). It watches standard HTML5 videos and lifts the playing one to a
 * full-viewport fixed layer when the current webpage item has auto-fullscreen on.
 *
 * Cross-origin iframes are handled with a tiny postMessage protocol: each frame
 * enlarges its own playing video, and tells its parent to enlarge the matching
 * iframe; the message is forwarded up the chain so nested players work too.
 */
const val YUNXI_WEB_SCRIPT = """
(function () {
  if (window.__yunxiAutoScriptLoaded) return;
  window.__yunxiAutoScriptLoaded = true;

  var savedVideoStyles = new WeakMap();
  var savedFrameStyles = new WeakMap();
  var activeVideo = null;
  var videoNodes = [];
  var activeFrame = null;
  var activeFrameWindow = null;
  var frameNodes = [];
  var suppressed = new WeakSet();
  var wasEnabled = false;
  var lastReported = false;
  var scrollX = 0, scrollY = 0, hasSavedScroll = false;

  function isTop() {
    try { return window.top === window; } catch (e) { return true; }
  }
  function bridgeEnabled() {
    try { return !!(window.YunxiNative && window.YunxiNative.isAutoFullscreenEnabled()); }
    catch (e) { return false; }
  }
  function desktopMode() {
    try {
      return !!(window.YunxiNative && window.YunxiNative.isDesktopMode && window.YunxiNative.isDesktopMode());
    } catch (e) { return false; }
  }
  function report(force) {
    if (!isTop()) return;
    var active = !!(activeVideo || activeFrame);
    if (force || active !== lastReported) {
      lastReported = active;
      try {
        if (window.YunxiNative && window.YunxiNative.onFullscreenState) {
          window.YunxiNative.onFullscreenState(active);
        }
      } catch (e) {}
    }
  }
  function isPlaying(v) {
    return !!v && !v.paused && !v.ended;
  }
  function isVisibleVideo(v) {
    if (!isPlaying(v) || v.readyState < 2) return false;
    try {
      var vr = v.getBoundingClientRect();
      return v.videoWidth > 0 && vr.width > 40 && vr.height > 30;
    } catch (e) { return v.videoWidth > 0; }
  }

  function saveAndForce(el, map, prop, value) {
    var m = map.get(el);
    if (!m) { m = {}; map.set(el, m); }
    if (!Object.prototype.hasOwnProperty.call(m, prop)) {
      m[prop] = [el.style.getPropertyValue(prop), el.style.getPropertyPriority(prop)];
    }
    el.style.setProperty(prop, value, 'important');
  }
  function restoreNodes(nodes, map) {
    for (var i = 0; i < nodes.length; i++) {
      var el = nodes[i];
      var m = map.get(el);
      if (!m) continue;
      for (var p in m) {
        try {
          if (m[p][0]) el.style.setProperty(p, m[p][0], m[p][1] || '');
          else el.style.removeProperty(p);
        } catch (e) {}
      }
      map.delete(el);
    }
  }
  function ensureScrollLockStyle() {
    if (document.getElementById('__yunxi_fs_style')) return;
    try {
      var st = document.createElement('style');
      st.id = '__yunxi_fs_style';
      st.textContent = 'html.__yunxi_fs_active, html.__yunxi_fs_active body { overflow: hidden !important; overscroll-behavior: none !important; }';
      (document.head || document.documentElement).appendChild(st);
    } catch (e) {}
  }
  function updateDocumentStyle() {
    try {
      var on = !!(activeVideo || activeFrame);
      if (on) {
        ensureScrollLockStyle();
        document.documentElement.classList.add('__yunxi_fs_active');
      } else {
        document.documentElement.classList.remove('__yunxi_fs_active');
        var st = document.getElementById('__yunxi_fs_style');
        if (st && st.parentNode) st.parentNode.removeChild(st);
      }
    } catch (e) {}
  }
  function beginVisualSession() {
    if (hasSavedScroll) return;
    try {
      scrollX = window.scrollX || window.pageXOffset || 0;
      scrollY = window.scrollY || window.pageYOffset || 0;
      hasSavedScroll = true;
      window.scrollTo(0, 0);
    } catch (e) {}
  }
  function endVisualSessionIfIdle() {
    updateDocumentStyle();
    if (!activeVideo && !activeFrame && hasSavedScroll) {
      try { window.scrollTo(scrollX, scrollY); } catch (e) {}
      hasSavedScroll = false;
    }
  }

  var VIDEO_PROPS = {
    'position': 'fixed', 'top': '0px', 'left': '0px', 'right': '0px', 'bottom': '0px',
    'width': '100vw', 'height': '100vh', 'max-width': 'none', 'max-height': 'none',
    'min-width': '0px', 'min-height': '0px', 'margin': '0px', 'padding': '0px',
    'border': '0px', 'border-radius': '0px', 'object-fit': 'contain', 'object-position': 'center center',
    'background-color': '#000000', 'transform': 'none', 'translate': 'none', 'rotate': 'none',
    'scale': 'none', 'filter': 'none', 'clip-path': 'none', 'opacity': '1',
    'visibility': 'visible', 'display': 'block', 'z-index': '2147483647',
    'box-shadow': 'none', 'outline': 'none'
  };
  var FRAME_PROPS = {
    'position': 'fixed', 'top': '0px', 'left': '0px', 'right': '0px', 'bottom': '0px',
    'width': '100vw', 'height': '100vh', 'max-width': 'none', 'max-height': 'none',
    'min-width': '0px', 'min-height': '0px', 'margin': '0px', 'padding': '0px',
    'border': '0px', 'border-radius': '0px', 'background-color': '#000000',
    'transform': 'none', 'translate': 'none', 'rotate': 'none', 'scale': 'none',
    'filter': 'none', 'clip-path': 'none', 'opacity': '1', 'visibility': 'visible',
    'display': 'block', 'z-index': '2147483647', 'box-shadow': 'none', 'outline': 'none'
  };
  // Any of these on an ancestor can turn it into a containing block or stacking
  // context and keep a page header/overlay above the enlarged video. We clear
  // them temporarily while the video is in fullscreen mode and restore them on exit.
  var ANCESTOR_PROPS = [
    'transform', 'translate', 'rotate', 'scale', 'perspective', 'filter',
    'backdrop-filter', '-webkit-backdrop-filter', 'contain', 'will-change',
    'clip-path', '-webkit-clip-path', 'mask', '-webkit-mask', 'opacity',
    'isolation', 'mix-blend-mode', 'z-index'
  ];
  var ANCESTOR_VALUES = [
    'none', 'none', 'none', 'none', 'none', 'none', 'none', 'none',
    'none', 'auto', 'none', 'none', 'none', 'none', '1', 'auto', 'normal', 'auto'
  ];

  function getParentNode(el) {
    var p = el.parentNode;
    if (!p) return null;
    if (p.nodeType === 11 && p.host) return p.host;
    if (p === document) return null;
    return p;
  }
  function ancestorList(element) {
    var list = [];
    var el = getParentNode(element);
    while (el && el !== document.documentElement) {
      list.push(el);
      el = getParentNode(el);
    }
    return list;
  }
  /**
   * Hide every sibling branch along the active element's ancestor chain (inside
   * open shadow roots too, when possible). This removes sticky site headers,
   * navigation bars, sidebars and floating widgets from the fullscreen view even
   * when they use very high z-index values.
   */
  function hideSiblingBranches(target, map, nodes) {
    var cur = target;
    while (cur && cur !== document.body && cur !== document.documentElement) {
      var parent = cur.parentNode;
      if (!parent) break;
      var container = null;
      var next = null;
      if (parent.nodeType === 11 && parent.host) {
        container = parent;
        next = parent.host;
      } else if (parent === document || parent === document.documentElement) {
        break;
      } else {
        container = parent;
        next = parent;
      }
      var kids = container.children;
      if (kids) {
        for (var i = 0; i < kids.length; i++) {
          var sibling = kids[i];
          if (sibling !== cur) {
            if (nodes.indexOf(sibling) < 0) nodes.push(sibling);
            saveAndForce(sibling, map, 'display', 'none');
          }
        }
      }
      cur = next;
    }
  }
  function forceAncestorOverrides(ancestors, map) {
    for (var i = 0; i < ancestors.length; i++) {
      for (var j = 0; j < ANCESTOR_PROPS.length; j++) {
        saveAndForce(ancestors[i], map, ANCESTOR_PROPS[j], ANCESTOR_VALUES[j]);
      }
    }
  }
  function fitElementToViewport(el, map) {
    // Explicit CSS-pixel sizes also work on Chromium 66 WebView (TCL TV);
    // resize/reinforcement below keeps them matched to the current viewport.
    var w = window.innerWidth || document.documentElement.clientWidth || 1280;
    var h = window.innerHeight || document.documentElement.clientHeight || 720;
    saveAndForce(el, map, 'width', w + 'px');
    saveAndForce(el, map, 'height', h + 'px');
  }
  function reinforceVideo() {
    if (!activeVideo) return;
    hideSiblingBranches(activeVideo, savedVideoStyles, videoNodes);
    forceAncestorOverrides(ancestorList(activeVideo), savedVideoStyles);
    for (var p in VIDEO_PROPS) saveAndForce(activeVideo, savedVideoStyles, p, VIDEO_PROPS[p]);
    fitElementToViewport(activeVideo, savedVideoStyles);
    updateDocumentStyle();
  }
  function reinforceFrame() {
    if (!activeFrame) return;
    hideSiblingBranches(activeFrame, savedFrameStyles, frameNodes);
    forceAncestorOverrides(ancestorList(activeFrame), savedFrameStyles);
    for (var p in FRAME_PROPS) saveAndForce(activeFrame, savedFrameStyles, p, FRAME_PROPS[p]);
    fitElementToViewport(activeFrame, savedFrameStyles);
    updateDocumentStyle();
  }

  function applyVideo(v) {
    if (!v || activeVideo === v) return;
    if (activeFrame) exitFrame(false);
    if (activeVideo) exitLocalVideo(false);
    var ancestors = ancestorList(v);
    var nodes = [v].concat(ancestors);
    videoNodes = nodes;
    activeVideo = v;
    beginVisualSession();

    hideSiblingBranches(v, savedVideoStyles, nodes);
    forceAncestorOverrides(ancestors, savedVideoStyles);
    for (var p in VIDEO_PROPS) saveAndForce(v, savedVideoStyles, p, VIDEO_PROPS[p]);
    fitElementToViewport(v, savedVideoStyles);
    updateDocumentStyle();
    if (!isTop()) safePost('play');
    report(false);
  }

  function exitLocalVideo(notifyParent) {
    if (!activeVideo) return;
    restoreNodes(videoNodes, savedVideoStyles);
    videoNodes = [];
    activeVideo = null;
    endVisualSessionIfIdle();
    if (!isTop() && notifyParent !== false) safePost('stop');
    report(false);
  }

  function applyFrame(frame) {
    if (!frame || activeFrame === frame) return;
    if (activeVideo) exitLocalVideo(false);
    if (activeFrame) exitFrame(false);
    var ancestors = ancestorList(frame);
    frameNodes = [frame].concat(ancestors);
    activeFrame = frame;
    beginVisualSession();
    hideSiblingBranches(frame, savedFrameStyles, frameNodes);
    forceAncestorOverrides(ancestors, savedFrameStyles);
    for (var p in FRAME_PROPS) saveAndForce(frame, savedFrameStyles, p, FRAME_PROPS[p]);
    fitElementToViewport(frame, savedFrameStyles);
    updateDocumentStyle();
    report(false);
  }

  function exitFrame(notifyParent) {
    if (!activeFrame) return;
    restoreNodes(frameNodes, savedFrameStyles);
    frameNodes = [];
    activeFrame = null;
    activeFrameWindow = null;
    endVisualSessionIfIdle();
    if (!isTop() && notifyParent !== false) safePost('stop');
    report(false);
  }

  function safePost(kind) {
    try {
      if (window.parent && window.parent !== window) {
        window.parent.postMessage({ __yunxiAutoFs: kind }, '*');
      }
    } catch (e) {}
  }
  function postToChildren(kind) {
    var frames = document.querySelectorAll('iframe, frame');
    for (var i = 0; i < frames.length; i++) {
      try { frames[i].contentWindow.postMessage({ __yunxiAutoFs: kind }, '*'); } catch (e) {}
    }
  }
  function findChildFrame(source) {
    var frames = document.querySelectorAll('iframe, frame');
    for (var i = 0; i < frames.length; i++) {
      try { if (frames[i].contentWindow === source) return frames[i]; } catch (e) {}
    }
    return null;
  }
  function onMessage(event) {
    var d = event.data;
    if (!d || typeof d !== 'object' || !d.__yunxiAutoFs) return;
    var kind = d.__yunxiAutoFs;
    if (kind === 'suppress') {
      var vids = document.querySelectorAll('video');
      for (var i = 0; i < vids.length; i++) {
        if (isPlaying(vids[i])) suppressed.add(vids[i]);
      }
      if (activeVideo) suppressed.add(activeVideo);
      exitLocalVideo(false);
      exitFrame(false);
      postToChildren('suppress');
      report(true);
      return;
    }
    if (kind !== 'play' && kind !== 'stop') return;
    var frame = findChildFrame(event.source);
    if (!frame) return;
    if (kind === 'play') {
      if (activeFrame && activeFrame !== frame) exitFrame(false);
      if (activeFrame !== frame) {
        activeFrameWindow = event.source;
        // applyFrame() sets activeFrame itself; do not pre-assign it here or
        // applyFrame() would think the iframe was already enlarged and return.
        applyFrame(frame);
      }
      if (!isTop()) safePost('play');
    } else {
      if (activeFrameWindow !== event.source) return;
      exitFrame(false);
      if (!isTop()) safePost('stop');
    }
    report(false);
  }

  function pickPlayingVideo() {
    var list = document.querySelectorAll('video');
    var found = null;
    for (var i = 0; i < list.length; i++) {
      var v = list[i];
      if (suppressed.has(v) && !isPlaying(v)) suppressed.delete(v);
      if (!found && v !== activeVideo && !suppressed.has(v) && isVisibleVideo(v)) found = v;
    }
    return found;
  }

  function ensureDesktopViewport() {
    if (!isTop() || !desktopMode()) return;
    try {
      // Wait until the parser has created <head>; creating a viewport meta
      // before that makes it live outside head and Chromium ignores it.
      var head = document.head;
      if (!head) return;
      var width = '1280';
      try {
        if (window.YunxiNative && window.YunxiNative.getDesktopViewportWidth) {
          var w = window.YunxiNative.getDesktopViewportWidth();
          if (w > 0) width = String(w);
        }
      } catch (e) {}
      var desired = 'width=' + width;
      var metas = document.querySelectorAll('meta[name="viewport"]');
      var keep = null;
      for (var i = 0; i < metas.length; i++) {
        var m = metas[i];
        if (m.parentNode === head && keep === null && m.getAttribute('content') === desired) {
          keep = m;
        } else if (m.parentNode) {
          m.parentNode.removeChild(m);
        }
      }
      if (!keep) {
        // Replacing the node (instead of only changing its content) makes
        // WebView recompute the layout viewport for our desktop layout width.
        var meta = document.createElement('meta');
        meta.setAttribute('name', 'viewport');
        meta.setAttribute('content', desired);
        head.appendChild(meta);
      }
    } catch (e) {}
  }

  function tick() {
    ensureDesktopViewport();
    var enabled = bridgeEnabled();
    if (!enabled) {
      if (activeVideo) exitLocalVideo(true);
      if (activeFrame) exitFrame(true);
      if (wasEnabled) suppressed = new WeakSet();
      wasEnabled = false;
      report(false);
      return;
    }
    if (!wasEnabled) {
      wasEnabled = true;
      suppressed = new WeakSet();
    }
    if (activeVideo) {
      var videoThere = false;
      try { videoThere = document.documentElement.contains(activeVideo); } catch (e) {}
      if (!videoThere || !isPlaying(activeVideo)) exitLocalVideo(true);
    }
    if (activeFrame) {
      var stillThere = false;
      try { stillThere = document.documentElement.contains(activeFrame); } catch (e) {}
      if (!stillThere) exitFrame(true);
    }
    // Page scripts can rewrite the video style or append a fresh overlay
    // after the first enlarge (especially on old WebView). Re-assert the
    // fullscreen layer and hide fresh siblings on every tick.
    if (activeVideo) reinforceVideo();
    if (activeFrame) reinforceFrame();
    var candidate = pickPlayingVideo();
    if (candidate && candidate !== activeVideo) applyVideo(candidate);
    report(false);
  }

  function userExitFullscreen() {
    if (!wasEnabled) return;
    var vids = document.querySelectorAll('video');
    for (var i = 0; i < vids.length; i++) {
      if (isPlaying(vids[i])) suppressed.add(vids[i]);
    }
    if (activeVideo) suppressed.add(activeVideo);
    exitLocalVideo(false);
    exitFrame(false);
    postToChildren('suppress');
    report(true);
  }

  window.__yunxiAutoSync = function () { tick(); };
  window.__yunxiExitFullscreen = userExitFullscreen;
  window.__yunxiAutoFsActive = function () { return isTop() && !!(activeVideo || activeFrame); };
  window.addEventListener('message', onMessage, false);
  window.addEventListener('resize', function () {
    try { ensureDesktopViewport(); tick(); } catch (e) {}
  }, true);
  window.addEventListener('orientationchange', function () {
    setTimeout(function () { try { ensureDesktopViewport(); tick(); } catch (e) {} }, 120);
  }, true);
  document.addEventListener('DOMContentLoaded', function () {
    try { ensureDesktopViewport(); tick(); } catch (e) {}
  });
  var events = ['play', 'playing', 'pause', 'ended', 'emptied'];
  for (var i = 0; i < events.length; i++) {
    document.addEventListener(events[i], function () {
      setTimeout(tick, 50);
      setTimeout(tick, 450);
    }, true);
  }
  try { tick(); } catch (e) {}
  setInterval(function () { try { tick(); } catch (e) {} }, 650);
})();
"""
