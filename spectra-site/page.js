/* =====================================================================
   page.js — injects the shared header, mobile dock, menu + appearance
   sheets and footer so every Spectra page stays consistent.
   Runs before app.js. Pattern adapted from the Switcher 5G site.
   ===================================================================== */
(function () {
  "use strict";
  var REPO = "shreyagarwal72/Spectra";
  var I = {
    spark: '<path d="M12 3v4M12 17v4M3 12h4M17 12h4"/><path d="m6 6 2.5 2.5M15.5 15.5 18 18M6 18l2.5-2.5M15.5 8.5 18 6"/>',
    chev: '<path d="m6 9 6 6 6-6"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>',
    copy: '<rect x="8" y="8" width="12" height="12" rx="3"/><path d="M16 8V6a2 2 0 0 0-2-2H6a2 2 0 0 0-2 2v8a2 2 0 0 0 2 2h2"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 8h.01"/>',
    check: '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
    home: '<path d="M3 11.5 12 4l9 7.5"/><path d="M5 10v10h5v-6h4v6h5V10"/>',
    grid: '<rect x="3" y="3" width="8" height="8" rx="3"/><rect x="13" y="3" width="8" height="8" rx="3"/><rect x="3" y="13" width="8" height="8" rx="3"/><rect x="13" y="13" width="8" height="8" rx="3"/>',
    download: '<path d="M12 3v12"/><path d="m7 10 5 5 5-5"/><path d="M5 20h14"/>',
    log: '<path d="M6 3h9l4 4v14H6z"/><path d="M9 12h7M9 16h7M9 8h3"/>',
    faq: '<circle cx="12" cy="12" r="9"/><path d="M9.5 9.5a2.5 2.5 0 1 1 3.6 2.2c-.7.4-1.1 1-1.1 1.8"/><path d="M12 17h.01"/>',
    support: '<path d="M4 12a8 8 0 0 1 16 0v5a2 2 0 0 1-2 2h-2v-6h4"/><path d="M4 13h4v6H6a2 2 0 0 1-2-2z"/>',
    menu: '<path d="M4 7h16M4 12h16M4 17h10"/>',
    palette: '<path d="M12 3a9 9 0 1 0 0 18c1.2 0 1.8-.8 1.8-1.7 0-1.3-1.1-1.5-1.1-2.7 0-1 .8-1.6 1.8-1.6H17a4 4 0 0 0 4-4C21 6.7 17 3 12 3z"/><circle cx="7.5" cy="11" r="1"/><circle cx="10.5" cy="7.5" r="1"/><circle cx="15" cy="7.5" r="1"/>',
    close: '<path d="M6 6l12 12M18 6 6 18"/>',
    shield: '<path d="M12 3 5 6v6c0 4.5 3 7.6 7 9 4-1.4 7-4.5 7-9V6z"/><path d="m9 12 2 2 4-4"/>',
    key: '<circle cx="8" cy="15" r="4"/><path d="m11 12 9-9M16 7l3 3"/>',
    doc: '<path d="M6 3h9l4 4v14H6z"/><path d="M14 3v5h5"/>',
    scale: '<path d="M12 4v16M6 20h12M5 8h14"/><path d="m5 8-3 7a3 3 0 0 0 6 0zM19 8l-3 7a3 3 0 0 0 6 0z"/>',
    brush: '<path d="M18.4 3.6a2 2 0 0 1 0 2.8L11 14l-3-3 7.6-7.4a2 2 0 0 1 2.8 0z"/><path d="M8 11c-2.5 0-4 1.5-4 4 0 2-1 3-2 3.5 3 1 7 0 7.5-3.5A3 3 0 0 0 8 11z"/>',
    flow: '<rect x="3" y="3" width="7" height="6" rx="2"/><rect x="14" y="15" width="7" height="6" rx="2"/><path d="M10 6h4a3 3 0 0 1 3 3v6"/>',
    play: '<circle cx="12" cy="12" r="9"/><path d="m10 8 6 4-6 4z"/>',
    star: '<path d="m12 3 2.7 5.6 6.1.9-4.4 4.3 1 6.1L12 17l-5.4 2.9 1-6.1-4.4-4.3 6.1-.9z"/>',
    heart: '<path d="M12 20s-8-4.6-8-10.2A4.3 4.3 0 0 1 12 7.6a4.3 4.3 0 0 1 8 2.2C20 15.4 12 20 12 20z"/>',
    sun: '<circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/>',
    moon: '<path d="M20 14.5A8 8 0 0 1 9.5 4 8 8 0 1 0 20 14.5z"/>',
    auto: '<circle cx="12" cy="12" r="9"/><path d="M12 3v18"/><path d="M12 3a9 9 0 0 1 0 18z" fill="currentColor"/>',
    github: '<path d="M9 19c-4 1.3-4-2-6-2.5m12 4.5v-3.2a2.8 2.8 0 0 0-.8-2.2c2.7-.3 5.5-1.3 5.5-6a4.6 4.6 0 0 0-1.3-3.2 4.3 4.3 0 0 0-.1-3.2s-1-.3-3.4 1.3a11.7 11.7 0 0 0-6.2 0C6.8 2.8 5.8 3.1 5.8 3.1a4.3 4.3 0 0 0-.1 3.2A4.6 4.6 0 0 0 4.4 9.5c0 4.6 2.8 5.6 5.5 6a2.8 2.8 0 0 0-.8 2.2V21"/>'
  };
  window.SP_ICONS = I;
  function svg(name, cls) {
    return '<svg class="icon ' + (cls || "") + '" viewBox="0 0 24 24" aria-hidden="true" focusable="false">' + (I[name] || "") + "</svg>";
  }
  window.spIcon = svg;

  var PAGES = [
    ["index.html", "Home", "home", "index"],
    ["features.html", "Features", "grid", "features"],
    ["tour.html", "Tour", "play", "tour"],
    ["download.html", "Download", "download", "download"],
    ["playground.html", "Playground", "spark", "playground"],
    ["reviews.html", "Reviews", "star", "reviews"]
  ];
  var MORE = [
    ["changelog.html", "Changelog", "log", "changelog"],
    ["faq.html", "FAQ", "faq", "faq"],
    ["permissions.html", "Permissions & Shizuku", "key", "permissions"],
    ["support.html", "Support", "support", "support"],
    ["design.html", "Design language", "brush", "design"],
    ["architecture.html", "Architecture", "flow", "architecture"],
    ["privacy.html", "Privacy", "shield", "privacy"],
    ["terms.html", "Terms", "doc", "terms"],
    ["licenses.html", "Licenses and credits", "scale", "licenses"],
    ["code-of-conduct.html", "Code of conduct", "heart", "code-of-conduct"]
  ];
  var current = document.documentElement.getAttribute("data-page") || "index";
  function cur(id) { return id === current ? ' aria-current="page"' : ""; }

  var scrollBar =
    '<div class="scroll-progress" id="scroll-progress" aria-hidden="true">' +
    '<div class="scroll-progress__bar" id="scroll-progress-bar"></div>' +
    "</div>";

  var header =
    scrollBar +
    '<header class="site-header" id="top-bar"><div class="site-header__bar">' +
    '<a class="brand" href="index.html" aria-label="Spectra home"><img src="assets/icons/icon-192.png" width="44" height="44" alt="" decoding="async"><span>Spectra</span></a>' +
    '<nav class="nav" aria-label="Main">' +
    PAGES.map(function (p) { return '<a href="' + p[0] + '"' + cur(p[3]) + ">" + p[1] + "</a>"; }).join("") +
    "</nav>" +
    '<div class="header-actions">' +
    (current === "download" ? "" : '<a class="hdr-get" href="download.html">' + svg("download") + "<span>Get app</span></a>") +
    '<button class="icon-btn" type="button" data-open="appearance" aria-label="Appearance: theme and colors">' + svg("palette") + "</button>" +
    '<button class="icon-btn" type="button" data-open="menu" aria-label="More pages">' + svg("menu") + "</button>" +
    "</div></div></header>";

  var dock =
    '<nav class="dock" aria-label="Quick navigation">' +
    PAGES.filter(function (p) { return p[3] !== "playground"; }).map(function (p) {
      return '<a href="' + p[0] + '"' + cur(p[3]) + ">" + p[1] + "</a>";
    }).join("") +
    "</nav>";

  /* "All pages" sheet: main pages as tiles, the rest grouped as rows. */
  function item(p) { return '<li><a href="' + p[0] + '"' + cur(p[3]) + '><span class="mi">' + svg(p[2]) + "</span><span>" + p[1] + "</span></a></li>"; }
  function pick(ids) { return MORE.filter(function (p) { return ids.indexOf(p[3]) !== -1; }); }
  var menu =
    '<dialog class="sheet sheet--menu" id="sheet-menu" aria-labelledby="menu-title"><div class="sheet__head"><h2 id="menu-title">All pages</h2>' +
    '<button class="icon-btn" type="button" data-close aria-label="Close menu">' + svg("close") + "</button></div>" +
    '<div class="sheet__body"><ul class="menu-tiles">' + PAGES.map(item).join("") + "</ul>" +
    [["Help", ["faq", "permissions", "support"]], ["Project", ["changelog", "design", "architecture"]], ["Legal", ["privacy", "terms", "licenses", "code-of-conduct"]]].map(function (g) {
      return '<h3 class="sheet__label">' + g[0] + '</h3><ul class="menu-list">' + pick(g[1]).map(item).join("") + "</ul>";
    }).join("") +
    '<div class="menu-cta"><a href="download.html">' + svg("download") + 'Get Spectra</a><a href="https://github.com/' + REPO + '" rel="noopener">' + svg("github") + "GitHub</a></div>" +
    "</div></dialog>";

  var appearance =
    '<dialog class="sheet" id="sheet-appearance" aria-labelledby="app-title"><div class="sheet__head"><h2 id="app-title">Appearance</h2>' +
    '<button class="icon-btn" type="button" data-close aria-label="Close appearance">' + svg("close") + "</button></div>" +
    '<div class="sheet__body">' +
    '<p class="sheet__label" id="lbl-mode">Theme</p>' +
    '<div class="tbg" role="group" aria-labelledby="lbl-mode">' +
    '<button type="button" data-mode="light" aria-pressed="false">' + svg("sun") + "Light</button>" +
    '<button type="button" data-mode="dark" aria-pressed="false">' + svg("moon") + "Dark</button>" +
    '<button type="button" data-mode="system" aria-pressed="false">' + svg("auto") + "Auto</button></div>" +
    '<p class="sheet__label" id="lbl-pal">Color palette</p>' +
    '<div class="swatches" role="group" aria-labelledby="lbl-pal">' +
    [["tide", "Spectra", "cookie"], ["zen", "Zen", "sunny"], ["ember", "Ember", "clover"], ["forest", "Forest", "flower"]].map(function (p) {
      return '<button type="button" class="swatch" data-palette="' + p[0] + '" aria-pressed="false"><span class="shape shape--' + p[2] + '" data-swatch="' + p[0] + '" aria-hidden="true"></span>' + p[1] + "</button>";
    }).join("") +
    "</div>" +
    '<p class="sheet__label">Dark options</p>' +
    '<label class="switch-row"><span>AMOLED black<small>Pure black background in dark mode, like the app</small></span><input type="checkbox" id="amoled-toggle"><span class="switch" aria-hidden="true"></span></label>' +
    "</div></dialog>";

  var footer =
    '<footer class="site-footer"><div class="container"><div class="footer-grid">' +
    '<div class="footer-brand"><a class="brand" href="index.html"><img src="assets/icons/icon-192.png" width="44" height="44" alt="" loading="lazy"><span>Spectra</span></a>' +
    '<p>A Material 3 Expressive tweak and utility suite for Android. 56 tools, one app. Free and open source under GPL-3.0-or-later.</p></div>' +
    '<div class="footer-col"><h2>App</h2><ul><li><a href="features.html">All features</a></li><li><a href="playground.html">Live playground</a></li><li><a href="download.html">Download</a></li><li><a href="changelog.html">Changelog</a></li><li><a href="permissions.html">Permissions &amp; Shizuku</a></li></ul></div>' +
    '<div class="footer-col"><h2>Project</h2><ul><li><a href="design.html">Design language</a></li><li><a href="architecture.html">Architecture</a></li><li><a href="licenses.html">Licenses and credits</a></li><li><a href="code-of-conduct.html">Code of conduct</a></li></ul></div>' +
    '<div class="footer-col"><h2>Help</h2><ul><li><a href="reviews.html">Ratings &amp; reviews</a></li><li><a href="faq.html">FAQ</a></li><li><a href="support.html">Support</a></li><li><a href="https://github.com/' + REPO + '" rel="noopener">Source on GitHub</a></li><li><a href="privacy.html">Privacy</a> · <a href="terms.html">Terms</a></li></ul></div>' +
    "</div>" +
    '<div class="footer-base"><span>&copy; <span data-year>2026</span> Spectra contributors. GPL-3.0-or-later.</span>' +
    "<span>Built with Material 3 Expressive and the Petal design language.</span></div></div></footer>";

  var loader =
    '<div class="page-loader" id="page-loader" role="status" aria-live="polite"><div class="loader loader--lg"></div><span class="sr-only">Loading</span></div>';

  var body = document.body;
  var main = document.getElementById("main");
  body.insertAdjacentHTML("afterbegin", header);
  body.insertAdjacentHTML("afterbegin", '<a class="skip-link" href="#main">Skip to content</a>');
  if (main) main.insertAdjacentHTML("afterend", footer); else body.insertAdjacentHTML("beforeend", footer);
  body.insertAdjacentHTML("beforeend", dock + menu + appearance + '<div class="toast" id="toast" role="status" aria-live="polite"></div>');
  if (!document.getElementById("page-loader")) body.insertAdjacentHTML("afterbegin", loader);

  /* ── M3E Scroll Progress Indicator ──────────────────────────────────── */
  (function () {
    var spEl  = document.getElementById("scroll-progress");
    var spBar = document.getElementById("scroll-progress-bar");
    if (!spEl || !spBar) return;
    var ticking = false;
    function update() {
      ticking = false;
      var doc = document.documentElement;
      var max = doc.scrollHeight - window.innerHeight;
      var p   = max > 1 ? Math.min(1, Math.max(0, window.scrollY / max)) : 0;
      spBar.style.transform = "scaleX(" + p.toFixed(4) + ")";
      spEl.classList.toggle("is-active", window.scrollY > 2);
    }
    window.addEventListener("scroll", function () {
      if (!ticking) { ticking = true; requestAnimationFrame(update); }
    }, { passive: true });
    window.addEventListener("resize", update, { passive: true });
    update();
  })();

  /* "Take the tour" card for first-time visitors who arrive on another page. */
  (function () {
    var seen; try { seen = localStorage.getItem("sp-tour"); } catch (e) { return; }
    if (seen || current === "index" || current === "404") return;
    body.insertAdjacentHTML("beforeend", '<aside class="tour-card" aria-label="Spectra tour"><a href="tour.html">' + svg("play") + 'Take the tour</a><button type="button" aria-label="Dismiss">' + svg("close") + "</button></aside>");
    var card = body.querySelector(".tour-card");
    card.querySelector("button").addEventListener("click", function () { try { localStorage.setItem("sp-tour", "1"); } catch (e) {} card.remove(); });
  })();

  /* Connects the secondary pages: a chip switcher under the hero and
     "Keep exploring" cards above the footer. */
  (function () {
    var GROUPS = [
      ["Help", ["faq", "permissions", "support"]],
      ["Project", ["changelog", "design", "architecture", "licenses", "code-of-conduct"]],
      ["Legal", ["privacy", "terms", "licenses"]]
    ];
    var BLURB = {
      changelog: "What changed in each release.", faq: "Setup, safety and how tools behave.",
      permissions: "What each permission is for.", support: "Get help or report a bug.",
      design: "Colors, shapes and motion.", architecture: "How the app is put together.",
      privacy: "What is collected, and what is not.", terms: "The rules for using Spectra.",
      licenses: "Open-source work Spectra builds on.", "code-of-conduct": "How we treat each other."
    };
    var by = {}; MORE.forEach(function (p) { by[p[3]] = p; });
    var group = GROUPS.filter(function (g) { return g[1].indexOf(current) !== -1; })[0];
    if (!main || (!group && current !== "404" && current !== "playground")) return;

    var hero = main.querySelector(".page-hero");
    if (group && hero) {
      hero.insertAdjacentHTML("afterend", '<nav class="subnav container" aria-label="' + group[0] + ' pages">' +
        group[1].map(function (id) { return '<a href="' + by[id][0] + '"' + cur(id) + ">" + svg(by[id][2]) + by[id][1] + "</a>"; }).join("") + "</nav>");
      var on = main.querySelector('.subnav [aria-current]');
      if (on) on.parentNode.scrollLeft = on.offsetLeft - 16;
    }

    var ids = MORE.map(function (p) { return p[3]; });
    var at = ids.indexOf(current), next = [];
    if (at === -1) next = ["faq", "changelog", "support"];
    else for (var i = 1; i <= 3; i++) next.push(ids[(at + i) % ids.length]);
    main.insertAdjacentHTML("beforeend", '<section class="next-pages container" aria-labelledby="next-h"><h2 id="next-h">Keep exploring</h2><div class="next-pages__grid">' +
      next.map(function (id) { return '<a href="' + by[id][0] + '">' + svg(by[id][2]) + "<strong>" + by[id][1] + "</strong><span>" + BLURB[id] + "</span></a>"; }).join("") +
      "</div></section>");
  })();

  // Fill inline icon placeholders: <i data-i="name"></i>
  Array.prototype.forEach.call(document.querySelectorAll("i[data-i]"), function (el) { el.outerHTML = svg(el.getAttribute("data-i"), el.className); });
})();
