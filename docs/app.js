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

  // Interactive prototype showcase: independent screen rotation for v1 and v2.
  const versionTabs = Array.prototype.slice.call(document.querySelectorAll("[data-version]"));
  const versionPanels = Array.prototype.slice.call(document.querySelectorAll("[data-version-panel]"));
  let activeVersion = "v1";
  const screenOrder = ["home", "sleep", "food", "move", "profile", "ai"];
  const screenIndexes = { v1: 0, v2: 0 };

  function showDemoScreen(panel, name) {
    if (!panel) return;
    panel.querySelectorAll("[data-demo-screen]").forEach(function (img) {
      img.classList.toggle("is-on", img.dataset.demoScreen === name);
    });
    panel.querySelectorAll("[data-demo]").forEach(function (button) {
      const active = button.dataset.demo === name;
      button.classList.toggle("is-on", active);
      button.setAttribute("aria-pressed", active ? "true" : "false");
    });
    screenIndexes[panel.dataset.versionPanel] = Math.max(0, screenOrder.indexOf(name));
  }

  function activateVersion(version) {
    activeVersion = version;
    versionTabs.forEach(function (tab) {
      const active = tab.dataset.version === version;
      tab.classList.toggle("is-active", active);
      tab.setAttribute("aria-pressed", active ? "true" : "false");
    });
    versionPanels.forEach(function (panel) {
      panel.hidden = panel.dataset.versionPanel !== version;
      panel.classList.toggle("is-active", !panel.hidden);
    });
  }

  versionTabs.forEach(function (tab) {
    tab.addEventListener("click", function () {
      if (!tab.disabled) activateVersion(tab.dataset.version);
    });
  });

  versionPanels.forEach(function (panel) {
    panel.querySelectorAll("[data-demo]").forEach(function (button) {
      button.addEventListener("click", function () {
        showDemoScreen(panel, button.dataset.demo);
      });
    });
    panel.querySelectorAll(".demo-screen-shot").forEach(function (img) {
      img.addEventListener("click", function () {
        const lightbox = document.getElementById("demo-lightbox");
        if (!lightbox) return;
        const enlarged = lightbox.querySelector("img");
        enlarged.src = img.src;
        enlarged.alt = img.alt;
        lightbox.hidden = false;
        document.body.classList.add("lightbox-open");
      });
    });
  });

  const demoLightbox = document.getElementById("demo-lightbox");
  if (demoLightbox) {
    function closeDemoLightbox() {
      demoLightbox.hidden = true;
      const img = demoLightbox.querySelector("img");
      if (img) img.removeAttribute("src");
      document.body.classList.remove("lightbox-open");
    }
    const closeButton = demoLightbox.querySelector(".demo-lightbox-close");
    if (closeButton) closeButton.addEventListener("click", closeDemoLightbox);
    demoLightbox.addEventListener("click", function (event) {
      if (event.target === demoLightbox) closeDemoLightbox();
    });
    document.addEventListener("keydown", function (event) {
      if (event.key === "Escape" && !demoLightbox.hidden) closeDemoLightbox();
    });
  }

  setInterval(function () {
    if (window.matchMedia("(prefers-reduced-motion: reduce)").matches || document.hidden) return;
    const panel = document.querySelector('[data-version-panel="' + activeVersion + '"]');
    if (!panel) return;
    const phone = panel.querySelector(".demo-phone-frame");
    if (phone && phone.matches(":hover")) return;
    const next = (screenIndexes[activeVersion] + 1) % screenOrder.length;
    showDemoScreen(panel, screenOrder[next]);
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
