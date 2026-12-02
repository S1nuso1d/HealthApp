(function () {
  const menuBtn = document.querySelector(".menu-btn");
  const nav = document.querySelector(".nav");
  if (menuBtn && nav) {
    menuBtn.addEventListener("click", function () {
      const open = nav.classList.toggle("is-open");
      menuBtn.setAttribute("aria-expanded", open ? "true" : "false");
    });
    nav.querySelectorAll("a").forEach(function (link) {
      link.addEventListener("click", function () {
        nav.classList.remove("is-open");
        menuBtn.setAttribute("aria-expanded", "false");
      });
    });
  }

  const screens = Array.prototype.slice.call(document.querySelectorAll("[data-screen]"));
  const chips = Array.prototype.slice.call(document.querySelectorAll("[data-demo]"));
  const navButtons = Array.prototype.slice.call(document.querySelectorAll(".nav-bar [data-demo]"));

  function showScreen(name) {
    screens.forEach(function (el) {
      el.classList.toggle("is-on", el.getAttribute("data-screen") === name);
    });
    chips.concat(navButtons).forEach(function (el) {
      el.classList.toggle("is-on", el.getAttribute("data-demo") === name);
      el.classList.toggle("is-active", el.getAttribute("data-demo") === name);
    });
  }

  document.querySelectorAll("[data-demo]").forEach(function (el) {
    el.addEventListener("click", function () {
      showScreen(el.getAttribute("data-demo"));
    });
  });

  const order = ["home", "sleep", "food", "move", "profile", "ai"];
  let index = 0;
  const demoRoot = document.getElementById("demo-phone");
  setInterval(function () {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    if (document.hidden) return;
    if (demoRoot && demoRoot.matches(":hover")) return;
    index = (index + 1) % order.length;
    showScreen(order[index]);
  }, 5000);

  // Reveal sections as they enter the viewport.
  document.documentElement.classList.add("js-ready");
  const revealTargets = document.querySelectorAll(".section-kicker, .section h2, .section > .wrap > .muted, .card, .scheme-card, .shot");
  revealTargets.forEach(function (el, i) {
    if (el.closest(".hero")) return;
    el.classList.add("reveal");
    if (i % 4 === 1) el.classList.add("reveal-delay-1");
    if (i % 4 === 2) el.classList.add("reveal-delay-2");
    if (i % 4 === 3) el.classList.add("reveal-delay-3");
  });
  if ("IntersectionObserver" in window) {
    const revealObserver = new IntersectionObserver(function (entries, observer) {
      entries.forEach(function (entry) {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12, rootMargin: "0px 0px -35px 0px" });
    revealTargets.forEach(function (el) {
      if (!el.closest(".hero")) revealObserver.observe(el);
    });
  } else {
    revealTargets.forEach(function (el) { el.classList.add("is-visible"); });
  }

  // Slim page reading progress.
  const progress = document.createElement("div");
  progress.className = "page-progress";
  progress.setAttribute("aria-hidden", "true");
  document.body.appendChild(progress);
  let progressTicking = false;
  function updateProgress() {
    const max = document.documentElement.scrollHeight - window.innerHeight;
    const value = max > 0 ? (window.scrollY / max) * 100 : 0;
    progress.style.width = Math.min(100, Math.max(0, value)) + "%";
    progressTicking = false;
  }
  window.addEventListener("scroll", function () {
    if (!progressTicking) {
      window.requestAnimationFrame(updateProgress);
      progressTicking = true;
    }
  }, { passive: true });
  updateProgress();



  // Version tabs for the real-device showcase (v2 is enabled when its captures are ready).
  const versionTabs = document.querySelectorAll("[data-version]");
  const versionPanels = document.querySelectorAll("[data-version-panel]");
  versionTabs.forEach(function (tab) {
    tab.addEventListener("click", function () {
      if (tab.disabled) return;
      const version = tab.dataset.version;
      versionTabs.forEach(function (item) {
        const active = item === tab;
        item.classList.toggle("is-active", active);
        item.setAttribute("aria-pressed", active ? "true" : "false");
      });
      versionPanels.forEach(function (panel) {
        panel.hidden = panel.dataset.versionPanel !== version;
        panel.classList.toggle("is-active", !panel.hidden);
      });
      const label = document.getElementById("prototype-version-label");
      const description = document.getElementById("prototype-version-description");
      if (label) label.textContent = version === "v1" ? "1.0" : "2.0";
      if (description) description.textContent = version === "v1"
        ? "Текущий интерфейс HealthApp на Android. Выберите экран, чтобы рассмотреть его подробнее."
        : "Новая версия интерфейса HealthApp.";
    });
  });

  // Screenshot lightbox.
  const lightbox = document.getElementById("prototype-lightbox");
  if (lightbox) {
    const lightboxImage = lightbox.querySelector("img");
    const closeLightbox = lightbox.querySelector(".lightbox-close");
    document.querySelectorAll(".device-shot-open").forEach(function (button) {
      button.addEventListener("click", function () {
        lightboxImage.src = button.dataset.image;
        lightbox.hidden = false;
        document.body.classList.add("lightbox-open");
        if (closeLightbox) closeLightbox.focus();
      });
    });
    function hideLightbox() {
      lightbox.hidden = true;
      lightboxImage.removeAttribute("src");
      document.body.classList.remove("lightbox-open");
    }
    if (closeLightbox) closeLightbox.addEventListener("click", hideLightbox);
    lightbox.addEventListener("click", function (event) {
      if (event.target === lightbox) hideLightbox();
    });
    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && !lightbox.hidden) hideLightbox();
    });
  }

  // Custom compact video controls without browser fullscreen, volume or overflow menu.
  document.querySelectorAll(".video-device").forEach(function (wrapper) {
    const video = wrapper.querySelector("video");
    const play = wrapper.querySelector(".video-play");
    const seek = wrapper.querySelector(".video-seek");
    const current = wrapper.querySelector(".video-current");
    const duration = wrapper.querySelector(".video-duration");
    if (!video || !play || !seek) return;
    video.removeAttribute("controls");
    video.disablePictureInPicture = true;
    function fitPhoneToVideo() {
      if (video.videoWidth && video.videoHeight) wrapper.style.aspectRatio = video.videoWidth + " / " + video.videoHeight;
    }
    video.addEventListener("loadedmetadata", fitPhoneToVideo);
    fitPhoneToVideo();
    video.controlsList = "nofullscreen noremoteplayback nodownload";
    function timeLabel(value) {
      if (!Number.isFinite(value)) return "0:00";
      const mins = Math.floor(value / 60);
      const secs = Math.floor(value % 60).toString().padStart(2, "0");
      return mins + ":" + secs;
    }
    function syncVideo() {
      const total = video.duration || 0;
      seek.value = total ? Math.round((video.currentTime / total) * 1000) : 0;
      if (current) current.textContent = timeLabel(video.currentTime);
      if (duration) duration.textContent = timeLabel(total);
      const playing = !video.paused && !video.ended;
      play.innerHTML = playing ? '<span class="pause-icon">Ⅱ</span>' : '<span class="play-icon">▶</span>';
      play.setAttribute("aria-label", playing ? "Пауза" : "Воспроизвести видео");
    }
    play.addEventListener("click", function () {
      if (video.paused) video.play().catch(function () {});
      else video.pause();
    });
    video.addEventListener("click", function () {
      if (video.paused) video.play().catch(function () {});
      else video.pause();
    });
    video.addEventListener("play", syncVideo);
    video.addEventListener("pause", syncVideo);
    video.addEventListener("timeupdate", syncVideo);
    video.addEventListener("loadedmetadata", syncVideo);
    video.addEventListener("ended", syncVideo);
    seek.addEventListener("input", function () {
      if (video.duration) video.currentTime = (Number(seek.value) / 1000) * video.duration;
    });
    syncVideo();
  });

})();
