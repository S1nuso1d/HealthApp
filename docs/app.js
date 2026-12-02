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

  const order = ["home", "sleep", "food", "move", "ai"];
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

  // Filter project updates without reloading the page.
  const newsSection = document.querySelector("#news");
  if (newsSection) {
    const filterButtons = newsSection.querySelectorAll("[data-news-filter]");
    const newsCards = newsSection.querySelectorAll("[data-news-category]");
    const emptyState = newsSection.querySelector(".news-empty");
    filterButtons.forEach(function (button) {
      button.addEventListener("click", function () {
        const category = button.dataset.newsFilter;
        filterButtons.forEach(function (item) {
          const active = item === button;
          item.classList.toggle("is-active", active);
          item.setAttribute("aria-pressed", active ? "true" : "false");
        });
        let visibleCount = 0;
        newsCards.forEach(function (card) {
          const visible = category === "all" || card.dataset.newsCategory === category;
          card.hidden = !visible;
          if (visible) visibleCount += 1;
        });
        if (emptyState) emptyState.hidden = visibleCount > 0;
      });
    });
  }
})();
