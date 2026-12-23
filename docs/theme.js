(() => {
  const root = document.documentElement;
  const key = "healthapp-site-theme";
  let theme = "dark";
  try {
    if (localStorage.getItem(key) === "light") theme = "light";
  } catch {
    // The theme still works for this page when browser storage is unavailable.
  }
  root.dataset.theme = theme;

  document.addEventListener("DOMContentLoaded", () => {
    const button = document.querySelector(".theme-toggle");
    const themeColor = document.querySelector('meta[name="theme-color"]');
    function apply() {
      const action = theme === "dark" ? "Включить светлую тему" : "Включить тёмную тему";
      root.dataset.theme = theme;
      themeColor?.setAttribute("content", theme === "dark" ? "#101b19" : "#10ac84");
      button?.setAttribute("aria-label", action);
      button?.setAttribute("title", action);
    }
    apply();
    if (button) {
      button.hidden = false;
      button.addEventListener("click", () => {
        theme = theme === "dark" ? "light" : "dark";
        apply();
        try { localStorage.setItem(key, theme); } catch { /* use the current view */ }
      });
    }
  }, { once: true });
})();
