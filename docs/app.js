(() => {
  const header = document.querySelector('.site-header');
  const menu = document.querySelector('#site-nav');
  const toggle = header.querySelector('.menu-btn');
  const links = [...menu.querySelectorAll('a')];
  const sections = links.map(link => document.querySelector(link.hash));

  function setOpen(open) {
    menu.classList.toggle('open', open);
    toggle.setAttribute('aria-expanded', String(open));
    toggle.setAttribute('aria-label', open ? 'Закрыть меню' : 'Открыть меню');
  }
  toggle.addEventListener('click', () => setOpen(!menu.classList.contains('open')));
  document.addEventListener('keydown', event => {
    if (event.key === 'Escape' && menu.classList.contains('open')) {
      setOpen(false);
      toggle.focus();
    }
  });
  for (const name of ['click', 'focusin']) {
    document.addEventListener(name, event => {
      if (!header.contains(event.target) && menu.classList.contains('open')) setOpen(false);
    });
  }
  matchMedia('(min-width:1060px)').addEventListener('change', () => setOpen(false));
  header.addEventListener('click', event => {
    const link = event.target.closest('a');
    if (!link) return;
    setOpen(false);
    const target = document.querySelector(link.hash);
    target.tabIndex = -1;
    target.focus({preventScroll:true});
  });

  let active, queued;
  function refresh() {
    queued = false;
    const current = sections.findLastIndex(section => section.getBoundingClientRect().top <= innerHeight * .35 + 60);
    header.classList.toggle('scrolled', scrollY > 8);
    if (current === active) return;
    links[active]?.removeAttribute('aria-current');
    links[current]?.setAttribute('aria-current', 'location');
    active = current;
  }
  function schedule() {
    if (!queued) requestAnimationFrame(refresh);
    queued = true;
  }
  addEventListener('scroll', schedule, {passive:true});
  addEventListener('resize', schedule);
  refresh();

  if ('IntersectionObserver' in window && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const observer = new IntersectionObserver(entries => {
      for (const {target, isIntersecting} of entries) {
        if (!isIntersecting) continue;
        target.classList.add('arrived');
        observer.unobserve(target);
      }
    });
    document.querySelectorAll('main section h2, .habit-grid article, .source-list > *, .assistant-story > div').forEach(el => observer.observe(el));
  }
})();

// Keep the keyboard, swipe and enlarged views on the same screen.
(() => {
  const gallery = document.getElementById('gallery');
  if (!gallery) return;
  const versions = [...gallery.querySelectorAll('[data-version]')];
  const choices = [...gallery.querySelectorAll('[data-demo]')];
  const phone = gallery.querySelector('.demo-phone');
  const dialog = gallery.querySelector('dialog');
  const zoom = dialog.querySelector('img');
  const video = dialog.querySelector('video');
  const controls = dialog.querySelector('.demo-controls');
  const caption = gallery.querySelector('.demo-caption');
  const images = {
    v2: ['healthapp-main-screen.jpg', '2.jpg', '3.jpg', '4.jpg', '5.jpg', '6.jpg'],
    v1: ['home', 'sleep', 'nutrition', 'activity', 'profile', 'ai'].map(name => 'device-' + name + '.png')
  };
  let version = 'v2';
  let index = 0;

  function render(next) {
    index = (next + choices.length) % choices.length;
    const label = choices[index].textContent;
    const src = 'assets/' + images[version][index];
    choices.forEach((button, i) => button.setAttribute('aria-pressed', i === index));
    versions.forEach(button => {
      const active = button.dataset.version === version;
      button.setAttribute('aria-pressed', active);
      const screen = document.getElementById('demo-phone-' + button.dataset.version);
      screen.hidden = !active;
      if (active) {
        screen.src = src;
        screen.alt = 'HealthApp ' + version + ' — ' + label;
        if (dialog.open) {
          zoom.src = src;
          zoom.alt = screen.alt;
        }
      }
    });
    caption.textContent = '0' + (index + 1) + ' / 06 · ' + label;
    controls.querySelector('span').textContent = caption.textContent;
  }

  versions.forEach(button => button.addEventListener('click', () => {
    version = button.dataset.version;
    render(index);
  }));
  choices.forEach((button, i) => button.addEventListener('click', () => render(i)));
  gallery.querySelectorAll('[data-step]').forEach(button => {
    button.addEventListener('click', () => render(index + Number(button.dataset.step)));
  });

  gallery.addEventListener('keydown', event => {
    if (!video.hidden || event.altKey || event.metaKey || event.ctrlKey) return;
    if (event.key !== 'ArrowLeft' && event.key !== 'ArrowRight') return;
    event.preventDefault();
    render(index + (event.key === 'ArrowRight' ? 1 : -1));
    if (choices.includes(event.target)) choices[index].focus();
  });

  for (const target of [phone, zoom]) {
    let start;
    target.addEventListener('touchstart', event => {
      start = event.touches.length === 1 ? event.touches[0] : null;
    }, { passive: true });
    target.addEventListener('touchend', event => {
      if (!start) return;
      const dx = event.changedTouches[0].clientX - start.clientX;
      const dy = event.changedTouches[0].clientY - start.clientY;
      if (Math.abs(dx) > Math.max(38, Math.abs(dy) * 1.5)) {
        event.preventDefault();
        render(index + (dx < 0 ? 1 : -1));
      }
      start = null;
    }, { passive: false });
  }

  function openViewer(playVideo) {
    zoom.hidden = controls.hidden = playVideo;
    video.hidden = !playVideo;
    dialog.setAttribute('aria-label', playVideo ? 'Видеообзор HealthApp' : 'Просмотр экрана');
    dialog.showModal();
    if (playVideo) {
      video.play().catch(() => video.focus());
    } else {
      render(index);
    }
  }

  phone.addEventListener('click', () => openViewer(false));
  gallery.querySelector('.demo-watch').addEventListener('click', () => openViewer(true));
  dialog.querySelector('.demo-close').addEventListener('click', () => dialog.close());
  dialog.addEventListener('click', event => {
    if (event.target === dialog) dialog.close();
  });
  dialog.addEventListener('close', () => {
    video.pause();
    video.hidden = true;
  });
})();
