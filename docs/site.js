(() => {
  'use strict';
  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];
  const motion = matchMedia('(prefers-reduced-motion: reduce)');
  const desktop = matchMedia('(min-width: 900px)');
  const assetRoot = new URL('assets/qa-20261223/', document.baseURI);
  document.documentElement.classList.add('js');

  // The only film player, inline by design. Native video controls stay in
  // place until the complete custom control set is available.
  const overview = $('#overview-video');
  const player = $('#video-player');
  const inlineControls = $('#video-controls');
  const playButton = $('#video-play');
  const seek = $('#video-seek');
  const elapsed = $('#video-elapsed');
  const duration = $('#video-duration');
  const fullscreen = $('#video-fullscreen');
  const videoStatus = $('#video-status');
  const videoFallback = $('#video-fallback');
  if (overview && player && inlineControls && playButton && seek && elapsed && duration && fullscreen) {
    overview.controls = false;
    overview.autoplay = false;
    inlineControls.hidden = false;
    const timeLabel = seconds => {
      if (!Number.isFinite(seconds)) return '0:00';
      const total = Math.max(0, Math.floor(seconds));
      return Math.floor(total / 60) + ':' + String(total % 60).padStart(2,'0');
    };
    const hasDuration = () => Number.isFinite(overview.duration) && overview.duration > 0;
    const setLabel = (button, label) => {
      button.setAttribute('aria-label', label);
      button.title = label;
    };
    const sync = () => {
      const playing = !overview.paused && !overview.ended;
      playButton.classList.toggle('is-playing', playing);
      setLabel(playButton, playing ? 'Пауза' : overview.ended ? 'Смотреть заново' : 'Воспроизвести видео');
      const current = timeLabel(overview.currentTime);
      elapsed.textContent = current;
      if (hasDuration()) {
        seek.max = overview.duration;
        seek.value = Math.min(overview.currentTime, overview.duration);
        seek.disabled = false;
        duration.textContent = timeLabel(overview.duration);
        seek.setAttribute('aria-valuetext', current + ' из ' + duration.textContent);
      }
    };
    const report = (message, fallback = false) => {
      if (videoStatus) { videoStatus.textContent = message; videoStatus.hidden = !message; }
      if (videoFallback) videoFallback.hidden = !fallback;
    };
    const togglePlayback = async () => {
      if (!overview.paused && !overview.ended) { overview.pause(); return; }
      try {
        report('');
        if (overview.ended) overview.currentTime = 0;
        await overview.play();
      } catch {
        report('Не удалось начать воспроизведение. Попробуйте ещё раз или откройте видеофайл.', true);
      }
      sync();
    };
    playButton.addEventListener('click', togglePlayback);
    overview.addEventListener('click', togglePlayback);
    seek.addEventListener('input', () => {
      if (!hasDuration()) return;
      overview.currentTime = Math.min(overview.duration, Math.max(0, Number(seek.value)));
      sync();
    });
    ['play','pause','ended','loadedmetadata','durationchange','timeupdate'].forEach(event => overview.addEventListener(event, sync));
    overview.addEventListener('error', () => report('Не удалось загрузить видео.', true));
    const syncFullscreen = () => {
      const active = document.fullscreenElement === player || Boolean(overview.webkitDisplayingFullscreen);
      setLabel(fullscreen, active ? 'Выйти из полноэкранного режима' : 'Полноэкранный режим');
    };
    fullscreen.hidden = typeof player.requestFullscreen !== 'function' && typeof overview.webkitEnterFullscreen !== 'function';
    fullscreen.addEventListener('click', async () => {
      try {
        if (document.fullscreenElement) await document.exitFullscreen();
        else if (overview.webkitDisplayingFullscreen && overview.webkitExitFullscreen) overview.webkitExitFullscreen();
        else if (player.requestFullscreen) await player.requestFullscreen();
        else if (overview.webkitEnterFullscreen) overview.webkitEnterFullscreen();
      } catch {
        report('Полноэкранный режим недоступен. Видео можно смотреть в этом окне.');
      }
      syncFullscreen();
    });
    document.addEventListener('fullscreenchange', syncFullscreen);
    overview.addEventListener('webkitbeginfullscreen', syncFullscreen);
    overview.addEventListener('webkitendfullscreen', syncFullscreen);
    sync();
    syncFullscreen();
  }


  // Native links remain usable without scripting: only upgrade the menu
  // once its controls are available.
  const menu = $('.site-nav');
  const menuButton = $('.nav-toggle');
  if (menu && menuButton) {
    menuButton.hidden = false;
    const setMenu = (open, restore = false) => {
      menu.classList.toggle('is-open', open);
      menuButton.setAttribute('aria-expanded', String(open));
      menuButton.setAttribute('aria-label', open ? 'Закрыть меню' : 'Открыть меню');
      if (restore) menuButton.focus();
    };
    setMenu(false);
    menuButton.addEventListener('click', () => setMenu(!menu.classList.contains('is-open')));
    menu.addEventListener('click', event => { if (event.target.closest('a')) setMenu(false); });
    document.addEventListener('click', event => {
      if (menu.classList.contains('is-open') && !menu.contains(event.target) && !menuButton.contains(event.target)) setMenu(false);
    });
    document.addEventListener('keydown', event => {
      if (event.key === 'Escape' && menu.classList.contains('is-open')) setMenu(false, true);
    });
    desktop.addEventListener('change', () => setMenu(false));
  }

  // Real selections and accessible controls in the featured grid.

  const highlights = $('#highlights');
  if (highlights) {
    const cards = $$('[data-feature]', highlights);
    const output = $('[data-feature-output]', highlights);
    const title = output && $('[data-feature-title]', output);
    const detail = output && $('[data-feature-text]', output);
    const step = (value) => ['prev', 'previous', '-1'].includes(value) ? -1 : 1;
    let selected = Math.max(0, cards.findIndex(card => card.getAttribute('aria-pressed') === 'true'));
    const select = (index, move = false, focus = false) => {
      if (!cards.length) return;
      selected = (index + cards.length) % cards.length;
      const card = cards[selected];
      cards.forEach((item, i) => item.setAttribute('aria-pressed', String(i === selected)));
      if (title && card.dataset.title) title.textContent = card.dataset.title;
      if (detail && card.dataset.summary) detail.textContent = card.dataset.summary;
      if (output) output.dataset.active = card.dataset.feature;
      if (move) card.scrollIntoView({block:'nearest', inline:'center', behavior:motion.matches ? 'instant' : 'smooth'});
      if (focus) card.focus({preventScroll:true});
    };
    cards.forEach((card, index) => {
      card.addEventListener('click', () => select(index));
      card.addEventListener('keydown', event => {
        if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight' && event.key !== 'Home' && event.key !== 'End') return;
        event.preventDefault();
        const target = event.key === 'Home' ? 0 : event.key === 'End' ? cards.length - 1 : index + (event.key === 'ArrowLeft' ? -1 : 1);
        select(target, false, true);
      });
    });
    $$('[data-highlight-step]', highlights).forEach(button => button.addEventListener('click', () => select(selected + step(button.dataset.highlightStep), true)));
    select(selected);
  }

  // Resolve only the local, curated image files. Static image links
  // remain available if a browser does not support native dialogs.
  function localAsset(value) {
    if (!value) return null;
    try {
      const url = new URL(value.includes('/') ? value : assetRoot.href + value, document.baseURI);
      if (url.origin !== assetRoot.origin) return null;
      const archive = new URL('assets/gallery-archive/', document.baseURI);
      if (url.pathname.startsWith(archive.pathname)) {
        const name = decodeURIComponent(url.pathname.slice(archive.pathname.length));
        return /^(?:v1\/device-(?:home|sleep|nutrition|activity|profile|ai)\.jpg|v2\/(?:1-home|[2-6])\.jpg)$/.test(name) ? url.href : null;
      }
      if (!url.pathname.startsWith(assetRoot.pathname)) return null;
      const name = decodeURIComponent(url.pathname.slice(assetRoot.pathname.length));
      const valid = /^[a-z0-9-]+\.png$/i.test(name);
      return valid ? url.href : null;
    } catch { return null; }
  }

  // Static editorial scenes: only add a finite entrance class once a scene
  // is visible. Without JS, observers, or motion, all content stays readable.
  const tour = $('#tour');
  if (tour && 'IntersectionObserver' in window && !motion.matches) {
    const scenes = $$('[data-scene], [data-chapter], .tour-scene, .tour-article, article', tour)
      .filter(scene => !scene.parentElement.closest('[data-scene], [data-chapter], .tour-scene, .tour-article, article'));
    const observer = new IntersectionObserver(entries => {
      entries.forEach(entry => {
        if (!entry.isIntersecting) return;
        entry.target.classList.add('scene-arrived');
        observer.unobserve(entry.target);
      });
    }, {threshold:0.1});
    scenes.forEach(scene => observer.observe(scene));
    motion.addEventListener('change', () => {
      if (!motion.matches) return;
      observer.disconnect();
    }, {once:true});
  }

  // Filtering and browsing changes the central preview, without hiding or
  // destroying any data. Each thumbnail remains a standalone image link.
  const gallery = $('#gallery');
  const viewer = $('#viewer');
  const image = viewer && $('#viewer-image', viewer);
  const captionBox = viewer && $('[data-viewer-caption]', viewer);
  const close = viewer && $('.viewer-close', viewer);
  const controls = viewer ? $$('[data-viewer-step]', viewer) : [];
  const shots = gallery ? $$('[data-gallery-shot]', gallery).filter(anchor => localAsset(anchor.getAttribute('href'))) : [];
  const versionControls = gallery && $('.gallery-versions', gallery);
  const versions = gallery ? $$('[data-gallery-version]', gallery) : [];
  const versionStatus = gallery && $('[data-gallery-status]', gallery);
  const featured = gallery && $('#gallery-featured', gallery);
  const featuredImage = gallery && $('#gallery-featured-image', gallery);
  const featuredCaption = gallery && $('[data-featured-caption]', gallery);
  const featuredCount = gallery && $('[data-featured-count]', gallery);
  const gallerySource = gallery && $('[data-gallery-source]', gallery);
  const stageSteps = gallery ? $$('[data-gallery-stage-step]', gallery) : [];
  const buttonDirection = value => ['prev','previous','-1'].includes(value) ? -1 : 1;
  let version = 'v3';
  let selectedShot = null;
  let displayedShot = null;
  let previewRequest = 0;
  let previewLoading = false;
  const inVersion = anchor => anchor.dataset.version === version;
  const visible = () => shots.filter(inVersion);
  const shotLabel = shot => shot.dataset.title || shot.textContent.trim() || shot.querySelector('img')?.alt || 'Экран приложения';

  function markSelection(shot) {
    shots.forEach(anchor => {
      if (anchor === shot) anchor.setAttribute('aria-current','true');
      else anchor.removeAttribute('aria-current');
      anchor.classList.toggle('is-active', anchor === shot);
    });
  }

  function showFeatured(shot) {
    if (!featured || !featuredImage || !shot) return;
    const url = localAsset(shot.getAttribute('href'));
    if (!url || !visible().includes(shot)) return;
    selectedShot = shot;
    markSelection(shot);
    const currentRequest = ++previewRequest;
    previewLoading = true;
    featured.setAttribute('aria-disabled','true');
    featured.setAttribute('aria-busy','true');
    const next = new Image();
    const commit = () => {
      if (currentRequest !== previewRequest) return;
      displayedShot = shot;
      previewLoading = false;
      const label = shotLabel(shot);
      featuredImage.src = url;
      featuredImage.style.removeProperty('visibility');
      featuredImage.alt = label;
      featured.setAttribute('aria-label','Увеличить экран: ' + label);
      featured.removeAttribute('aria-busy');
      featured.setAttribute('aria-disabled','false');
      if (featuredCaption) featuredCaption.textContent = label;
      if (featuredCount) featuredCount.textContent = (visible().indexOf(shot) + 1) + ' / ' + visible().length;
    };
    const fail = () => {
      if (currentRequest !== previewRequest) return;
      previewLoading = false;
      featured.removeAttribute('aria-busy');
      const usable = displayedShot && visible().includes(displayedShot);
      featured.setAttribute('aria-disabled', String(!usable));
      selectedShot = usable ? displayedShot : shot;
      markSelection(selectedShot);
      if (featuredCount) featuredCount.textContent = usable ? (visible().indexOf(displayedShot) + 1) + ' / ' + visible().length : '— / ' + visible().length;
      if (featuredCaption) featuredCaption.textContent = usable
        ? shotLabel(displayedShot) + ' · Не удалось загрузить новый экран.'
        : 'Не удалось загрузить экран. Выберите другой.';
    };
    next.addEventListener('error', fail, {once:true});
    next.src = url;
    if (typeof next.decode === 'function') next.decode().then(commit, fail);
    else if (next.complete && next.naturalWidth) commit();
    else next.addEventListener('load', commit, {once:true});
  }

  function stepFeatured(direction) {
    const list = visible();
    if (!list.length) return;
    const index = Math.max(0, list.indexOf(selectedShot));
    showFeatured(list[(index + direction + list.length) % list.length]);
  }

  function refreshVersion() {
    const list = visible();
    stageSteps.forEach(button => {button.disabled = list.length < 2;});
    if (list.length) {
      showFeatured(list.includes(selectedShot) ? selectedShot : list[0]);
    } else if (featured && featuredImage) {
      ++previewRequest;
      featured.setAttribute('aria-disabled','true');
      previewLoading = false;
      selectedShot = displayedShot = null;
      featured.removeAttribute('aria-busy');
      markSelection(null);
      if (featuredCaption) featuredCaption.textContent = 'В этой версии нет экранов.';
      if (featuredCount) featuredCount.textContent = '0 / 0';
    }
  }
  const selectVersion = value => {
    if (!versions.some(button => button.dataset.galleryVersion === value)) return;
    if (version !== value) {
      version = value;
      selectedShot = displayedShot = null;
      if (featuredImage) featuredImage.style.visibility = 'hidden';
      if (featuredCount) featuredCount.textContent = '— / ' + visible().length;
    }
    versions.forEach(button => button.setAttribute('aria-pressed', String(button.dataset.galleryVersion === version)));
    if (versionStatus) versionStatus.textContent = 'Версия ' + version + ': ' + visible().length + ' экранов';
    if (versionControls) versionControls.hidden = false;
    refreshVersion();
  };
  versions.forEach((button, index) => {
    button.addEventListener('click', () => selectVersion(button.dataset.galleryVersion));
    button.addEventListener('keydown', event => {
      if (!['ArrowLeft','ArrowRight','Home','End'].includes(event.key)) return;
      event.preventDefault();
      const next = event.key === 'Home' ? 0 : event.key === 'End' ? versions.length - 1
        : (index + (event.key === 'ArrowLeft' ? -1 : 1) + versions.length) % versions.length;
      versions[next].focus();
      selectVersion(versions[next].dataset.galleryVersion);
    });
  });
  stageSteps.forEach(button => button.addEventListener('click', () => stepFeatured(buttonDirection(button.dataset.galleryStageStep))));
  let swipeStart = null;
  let suppressTapUntil = 0;
  if (featured && featuredImage) {
    if (gallerySource) {
      gallerySource.hidden = true;
      gallerySource.inert = true;
    }
    featured.addEventListener('keydown', event => {
      if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
      event.preventDefault();
      stepFeatured(event.key === 'ArrowLeft' ? -1 : 1);
    });
    featured.addEventListener('pointerdown', event => {
      if (!event.isPrimary || event.button !== 0 || event.pointerType === 'mouse') return;
      swipeStart = {id:event.pointerId,x:event.clientX,y:event.clientY};
    });
    featured.addEventListener('pointerup', event => {
      if (!swipeStart || event.pointerId !== swipeStart.id) return;
      const x = event.clientX - swipeStart.x;
      const y = event.clientY - swipeStart.y;
      swipeStart = null;
      if (Math.abs(x) < 52 || Math.abs(x) <= Math.abs(y) * 1.4) return;
      suppressTapUntil = performance.now() + 450;
      stepFeatured(x < 0 ? 1 : -1);
    });
    featured.addEventListener('pointercancel', () => {swipeStart = null;});
  }
  selectVersion('v3');

  if (!viewer || !image || !close || typeof viewer.showModal !== 'function') return;
  let mode = '';
  let index = 0;
  let opener = null;
  let list = [];
  let touch = null;
  const text = value => { if (captionBox) captionBox.textContent = value; };
  function showShot(next) {
    if (!list.length) return;
    index = (next + list.length) % list.length;
    const shot = list[index];
    const label = shotLabel(shot);
    const url = localAsset(shot.getAttribute('href'));
    if (!url) return;
    mode = 'image';
    image.hidden = false;
    image.alt = label;
    image.src = url;
    controls.forEach(button => {button.hidden = false; button.disabled = list.length < 2;});
    text(label + ' · ' + (index + 1) + ' / ' + list.length);
  }
  function openViewer(anchor) {
    if (viewer.open) return true;
    try {
      opener = anchor;
      viewer.showModal();
      close.focus({preventScroll:true});
      return true;
    } catch { opener = null; return false; }
  }
  if (!featured || !featuredImage) shots.forEach(anchor => anchor.addEventListener('click', event => {
    if (event.ctrlKey || event.metaKey || event.shiftKey || event.altKey || event.button !== 0) return;
    list = visible();
    const next = list.indexOf(anchor);
    if (next < 0 || !openViewer(anchor)) return;
    event.preventDefault();
    showShot(next);
  }));
  if (featured && featuredImage) featured.addEventListener('click', event => {
    if (event.detail > 0 && performance.now() < suppressTapUntil) return;
    if (previewLoading || !displayedShot) return;
    list = visible();
    const next = list.indexOf(displayedShot);
    if (next < 0 || !openViewer(featured)) return;
    showShot(next);
  });
  controls.forEach(button => button.addEventListener('click', () => {if (mode === 'image') showShot(index + buttonDirection(button.dataset.viewerStep));}));
  close.addEventListener('click', () => viewer.close());
  viewer.addEventListener('click', event => {if (event.target === viewer) viewer.close();});
  viewer.addEventListener('keydown', event => {
    if (mode !== 'image' || (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight')) return;
    event.preventDefault();
    showShot(index + (event.key === 'ArrowLeft' ? -1 : 1));
  });
  image.addEventListener('touchstart', event => {
    if (event.touches.length === 1) touch = {x:event.touches[0].clientX,y:event.touches[0].clientY};
  }, {passive:true});
  image.addEventListener('touchend', event => {
    if (!touch || event.changedTouches.length !== 1 || mode !== 'image') {touch=null;return;}
    const x = event.changedTouches[0].clientX - touch.x;
    const y = event.changedTouches[0].clientY - touch.y;
    touch = null;
    if (Math.abs(x) > 55 && Math.abs(x) > Math.abs(y) * 1.4) showShot(index + (x < 0 ? 1 : -1));
  }, {passive:true});
  image.addEventListener('touchcancel', () => { touch = null; });
  image.addEventListener('error', () => {if (viewer.open && mode === 'image') text('Не удалось загрузить экран. Закройте окно и попробуйте ещё раз.');});
  viewer.addEventListener('close', () => {
    mode = '';
    touch = null;
    image.hidden = true;
    image.removeAttribute('src');
    if (opener?.isConnected && !opener.closest('[hidden]')) opener.focus({preventScroll:true});
    opener = null;
  });
})();
