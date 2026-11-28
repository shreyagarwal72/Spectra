/* =====================================================================
   playground.js — live, in-browser versions of Spectra tools.
   Every demo feature-detects and fails soft. No network calls.
   ===================================================================== */
(function () {
  "use strict";
  var $ = function (s) { return document.querySelector(s); };
  var toast = function (m) { if (window.spToast) window.spToast(m); };
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;

  /* ---------- Eye Dropper ---------- */
  (function () {
    var hex = "#006960", chip = $("#dp-chip"), out = $("#dp-hex"), msg = $("#dp-msg");
    function set(h) { hex = h.toUpperCase(); chip.style.background = hex; out.textContent = hex; }
    $("#dp-pick").addEventListener("click", function () {
      if (!("EyeDropper" in window)) {
        var i = document.createElement("input"); i.type = "color"; i.value = hex.toLowerCase();
        i.addEventListener("input", function () { set(i.value); }); i.click();
        msg.textContent = "Your browser has no screen picker, so here is a color chooser instead."; return;
      }
      new window.EyeDropper().open().then(function (r) { set(r.sRGBHex); msg.textContent = "Picked from your screen."; }).catch(function () {});
    });
    $("#dp-copy").addEventListener("click", function () { navigator.clipboard && navigator.clipboard.writeText(hex).then(function () { toast("Copied " + hex); }); });
    $("#dp-seed").addEventListener("click", function () {
      var r = document.documentElement.style;
      r.setProperty("--primary", hex); r.setProperty("--on-primary", lum(hex) > .5 ? "#000" : "#fff");
      r.setProperty("--primary-container", "color-mix(in srgb," + hex + " 26%, var(--sc))");
      toast("Seed color applied to this page");
    });
    function lum(h) { var n = parseInt(h.slice(1), 16); return (0.299 * (n >> 16) + 0.587 * (n >> 8 & 255) + 0.114 * (n & 255)) / 255; }
  })();

  /* ---------- Focus Soundscapes (Web Audio) ---------- */
  (function () {
    var btn = $("#snd-toggle"), ctx = null, gains = {}, playing = false;
    function noise(ctx, type) {
      var len = ctx.sampleRate * 2, buf = ctx.createBuffer(1, len, ctx.sampleRate), d = buf.getChannelData(0), last = 0, b = [0, 0, 0, 0, 0, 0, 0];
      for (var i = 0; i < len; i++) {
        var w = Math.random() * 2 - 1;
        if (type === "brown") { last = (last + 0.02 * w) / 1.02; d[i] = last * 3.5; }
        else if (type === "pink") {
          b[0] = .99886 * b[0] + w * .0555179; b[1] = .99332 * b[1] + w * .0750759; b[2] = .969 * b[2] + w * .153852;
          b[3] = .8665 * b[3] + w * .3104856; b[4] = .55 * b[4] + w * .5329522; b[5] = -.7616 * b[5] - w * .016898;
          d[i] = (b[0] + b[1] + b[2] + b[3] + b[4] + b[5] + b[6] + w * .5362) * .11; b[6] = w * .115926;
        } else d[i] = w;
      }
      var s = ctx.createBufferSource(); s.buffer = buf; s.loop = true; return s;
    }
    function build() {
      ctx = new (window.AudioContext || window.webkitAudioContext)();
      var master = ctx.createGain(); master.gain.value = .5; master.connect(ctx.destination);
      ["brown", "pink"].forEach(function (t) { var s = noise(ctx, t), g = ctx.createGain(); s.connect(g).connect(master); s.start(); gains[t] = g; });
      // rain: filtered white noise with slow amplitude flutter
      var r = noise(ctx, "white"), f = ctx.createBiquadFilter(); f.type = "highpass"; f.frequency.value = 900;
      var rg = ctx.createGain(); r.connect(f).connect(rg).connect(master); r.start(); gains.rain = rg;
      var lfo = ctx.createOscillator(), lg = ctx.createGain(); lfo.frequency.value = .3; lg.gain.value = .08; lfo.connect(lg).connect(rg.gain); lfo.start();
      // binaural: 200 Hz left, 210 Hz right
      var bg = ctx.createGain(), merger = ctx.createChannelMerger(2);
      [200, 210].forEach(function (hz, ch) { var o = ctx.createOscillator(); o.frequency.value = hz; o.connect(merger, 0, ch); o.start(); });
      merger.connect(bg).connect(master); gains.bin = bg;
      sync();
    }
    function sync() {
      document.querySelectorAll("[data-snd]").forEach(function (el) {
        var k = el.dataset.snd, v = el.value / 100, scale = k === "bin" ? .25 : k === "rain" ? .35 : 1;
        if (gains[k]) gains[k].gain.setTargetAtTime(v * scale, ctx.currentTime, .1);
      });
    }
    document.querySelectorAll("[data-snd]").forEach(function (el) { el.addEventListener("input", function () { if (ctx) sync(); }); });
    btn.addEventListener("click", function () {
      if (!ctx) build();
      playing = !playing; playing ? ctx.resume() : ctx.suspend();
      btn.textContent = playing ? "Pause" : "Play"; btn.setAttribute("aria-pressed", String(playing));
    });
  })();

  /* ---------- Device Info ---------- */
  (function () {
    var kv = $("#dev-kv"), n = navigator, rows = [];
    function add(k, v) { if (v !== undefined && v !== null && v !== "") rows.push("<dt>" + k + "</dt><dd>" + String(v).replace(/</g, "&lt;") + "</dd>"); }
    function render() { kv.innerHTML = rows.join(""); }
    var ua = n.userAgentData;
    add("Platform", (ua && ua.platform) || n.platform);
    add("Browser", ua && ua.brands ? ua.brands.filter(function (b) { return !/Not/.test(b.brand); }).map(function (b) { return b.brand + " " + b.version; }).slice(-1)[0] : null);
    add("CPU threads", n.hardwareConcurrency);
    add("Memory", n.deviceMemory ? "≥ " + n.deviceMemory + " GB" : null);
    add("Screen", screen.width + " × " + screen.height + " @" + (devicePixelRatio || 1).toFixed(2) + "x");
    add("Color depth", screen.colorDepth + "-bit");
    add("Touch points", n.maxTouchPoints);
    add("Network", n.connection ? (n.connection.effectiveType || "").toUpperCase() + (n.connection.downlink ? " · " + n.connection.downlink + " Mb/s" : "") : null);
    add("Language", n.language);
    add("Time zone", Intl.DateTimeFormat().resolvedOptions().timeZone);
    render();
    if (ua && ua.getHighEntropyValues) ua.getHighEntropyValues(["model", "platformVersion"]).then(function (h) {
      if (h.model) { rows.unshift("<dt>Model</dt><dd>" + h.model.replace(/</g, "&lt;") + "</dd>"); }
      if (h.platformVersion && /Android/i.test(ua.platform)) rows.splice(1, 0, "<dt>Android</dt><dd>" + h.platformVersion + "</dd>");
      render();
    }).catch(function () {});
  })();

  /* ---------- Charging animation + Battery API ---------- */
  (function () {
    var el = $("#chg"), pct = $("#chg-pct"), note = $("#chg-note");
    $("#chg-style").addEventListener("click", function (e) {
      var b = e.target.closest("button"); if (!b) return;
      this.querySelectorAll("button").forEach(function (o) { o.setAttribute("aria-pressed", String(o === b)); });
      el.dataset.style = b.dataset.s;
    });
    if (!navigator.getBattery) { pct.textContent = "78%"; note.textContent = "Battery info is not available in this browser, so this is a sample level."; return; }
    navigator.getBattery().then(function (b) {
      function up() { pct.textContent = Math.round(b.level * 100) + "%"; note.textContent = b.charging ? "Charging now. In Spectra this plays when you plug in." : "Not charging. Plug in to see it react."; el.style.opacity = b.charging ? 1 : .75; }
      b.addEventListener("levelchange", up); b.addEventListener("chargingchange", up); up();
    });
  })();

  /* ---------- Sensor Lab ---------- */
  (function () {
    var btn = $("#sens-start"), needle = $("#cmp-needle"), bub = $("#lvl-bubble"), read = $("#sens-read");
    function on(e) {
      var h = e.webkitCompassHeading != null ? e.webkitCompassHeading : (e.alpha != null ? 360 - e.alpha : null);
      var tilt = e.gamma || 0;
      if (h != null) needle.style.rotate = -h + "deg";
      bub.style.left = (50 + Math.max(-45, Math.min(45, tilt))) + "%";
      read.textContent = "Heading " + (h != null ? Math.round(h) : "—") + "°, tilt " + Math.round(tilt) + "°";
    }
    btn.addEventListener("click", function () {
      if (!("DeviceOrientationEvent" in window)) { read.textContent = "No motion sensors available here."; return; }
      var go = function () { window.addEventListener("deviceorientationabsolute" in window ? "deviceorientationabsolute" : "deviceorientation", on); btn.textContent = "Sensors running"; btn.disabled = true;
        setTimeout(function () { if (/—/.test(read.textContent)) read.textContent = "No sensor data. Open this page on a phone."; }, 2500); };
      if (typeof DeviceOrientationEvent.requestPermission === "function") DeviceOrientationEvent.requestPermission().then(function (s) { if (s === "granted") go(); }).catch(function () {});
      else go();
    });
    // idle demo sway
    if (!reduce) { var t = 0, idle = setInterval(function () { if (btn.disabled) return clearInterval(idle); t += .05; needle.style.rotate = Math.sin(t) * 25 + "deg"; bub.style.left = 50 + Math.sin(t * 1.3) * 12 + "%"; }, 60); }
  })();

  /* ---------- Benchmark ---------- */
  (function () {
    var btn = $("#bench-run"), out = $("#bench-score"), bar = $("#bench-bar"), note = $("#bench-note");
    function pass() { var t0 = performance.now(), x = 0; for (var i = 1; i < 6e6; i++) { x += Math.sqrt(i) * Math.sin(i) / i; } var dt = performance.now() - t0; return { dt: dt, x: x }; }
    btn.addEventListener("click", function () {
      btn.setAttribute("aria-busy", "true"); out.textContent = "…"; bar.style.width = "0";
      var times = [], k = 0;
      (function step() {
        setTimeout(function () {
          times.push(pass().dt); k++; bar.style.width = (k / 3 * 100) + "%";
          if (k < 3) return step();
          var best = Math.min.apply(null, times), score = Math.round(600000 / best);
          out.textContent = score.toLocaleString(); btn.removeAttribute("aria-busy");
          note.textContent = "Best pass " + best.toFixed(0) + " ms. Flagship phones score about 8,000+. The app also tests RAM and storage.";
        }, 60);
      })();
    });
  })();

  /* ---------- Touch Hz + dead pixel ---------- */
  (function () {
    var pad = $("#touch-pad"), hz = $("#touch-hz"), stamps = [];
    pad.addEventListener("pointermove", function (e) {
      var evs = e.getCoalescedEvents ? e.getCoalescedEvents() : [e];
      evs.forEach(function (c) { stamps.push(c.timeStamp); });
      var now = e.timeStamp; while (stamps.length && now - stamps[0] > 500) stamps.shift();
      hz.textContent = Math.round(stamps.length * 2) + " Hz";
    });
    pad.addEventListener("pointerleave", function () { stamps = []; setTimeout(function () { hz.textContent = "0 Hz"; }, 400); });
    $("#pixel-btn").addEventListener("click", function () {
      var cols = ["#ff0000", "#00ff00", "#0000ff", "#ffffff", "#000000"], i = 0, d = document.createElement("div");
      d.style.cssText = "position:fixed;inset:0;z-index:999;cursor:pointer;background:" + cols[0];
      d.setAttribute("role", "button"); d.setAttribute("aria-label", "Dead pixel test. Tap to change color, Escape to close.");
      function close() { d.remove(); document.removeEventListener("keydown", key); if (document.fullscreenElement) document.exitFullscreen(); }
      function key(e) { if (e.key === "Escape") close(); }
      d.addEventListener("click", function () { i++; if (i >= cols.length) close(); else d.style.background = cols[i]; });
      document.addEventListener("keydown", key); document.body.appendChild(d);
      if (d.requestFullscreen) d.requestFullscreen().catch(function () {});
    });
  })();

  /* ---------- Screensaver ---------- */
  (function () {
    var cv = $("#saver-cv"), cx = cv.getContext("2d"), clock = $("#saver-clock"), theme = "orbs", W, H, pts = [], cols = [];
    function size() { var r = cv.getBoundingClientRect(); W = cv.width = r.width * devicePixelRatio; H = cv.height = r.height * devicePixelRatio; seed(); }
    function seed() {
      pts = []; for (var i = 0; i < 60; i++) pts.push({ x: Math.random() * W, y: Math.random() * H, r: Math.random(), vx: (Math.random() - .5) * .6, vy: (Math.random() - .5) * .6, h: [220, 265, 320][i % 3] });
      cols = []; for (var c = 0; c < W / (14 * devicePixelRatio); c++) cols.push(Math.random() * H);
    }
    function frame() {
      if (theme === "matrix") {
        cx.fillStyle = "rgba(6,7,13,.12)"; cx.fillRect(0, 0, W, H); cx.fillStyle = "#7cf9b0"; var fs = 14 * devicePixelRatio; cx.font = fs + "px monospace";
        cols.forEach(function (y, i) { cx.fillText(String.fromCharCode(0x30A0 + Math.random() * 96), i * fs, y); cols[i] = y > H + Math.random() * 1e4 ? 0 : y + fs; });
      } else if (theme === "space") {
        cx.fillStyle = "rgba(6,7,13,.35)"; cx.fillRect(0, 0, W, H);
        pts.forEach(function (p) { var dx = p.x - W / 2, dy = p.y - H / 2; p.x += dx * .02; p.y += dy * .02; if (Math.abs(dx) > W / 2 || Math.abs(dy) > H / 2) { p.x = W / 2 + (Math.random() - .5) * 40; p.y = H / 2 + (Math.random() - .5) * 40; }
          cx.fillStyle = "#fff"; cx.fillRect(p.x, p.y, 1.5 * devicePixelRatio, 1.5 * devicePixelRatio); });
      } else {
        cx.fillStyle = "#06070d"; cx.fillRect(0, 0, W, H);
        pts.slice(0, 9).forEach(function (p) { p.x += p.vx * 3; p.y += p.vy * 3; if (p.x < 0 || p.x > W) p.vx *= -1; if (p.y < 0 || p.y > H) p.vy *= -1;
          var g = cx.createRadialGradient(p.x, p.y, 0, p.x, p.y, (40 + p.r * 60) * devicePixelRatio); g.addColorStop(0, "hsla(" + p.h + ",90%,65%,.55)"); g.addColorStop(1, "hsla(" + p.h + ",90%,65%,0)");
          cx.fillStyle = g; cx.fillRect(0, 0, W, H); });
      }
      var d = new Date(); clock.textContent = String(d.getHours()).padStart(2, "0") + ":" + String(d.getMinutes()).padStart(2, "0");
      if (!reduce) requestAnimationFrame(frame);
    }
    $("#saver-theme").addEventListener("click", function (e) {
      var b = e.target.closest("button"); if (!b) return; theme = b.dataset.t;
      this.querySelectorAll("button").forEach(function (o) { o.setAttribute("aria-pressed", String(o === b)); });
      cx.fillStyle = "#06070d"; cx.fillRect(0, 0, W, H); if (reduce) frame();
    });
    size(); addEventListener("resize", size); frame();
  })();

  /* ---------- Fake call ---------- */
  (function () {
    var call = $("#call"), name = $("#call-name"), input = $("#call-input"), t = null;
    input.addEventListener("input", function () { name.textContent = input.value || "Unknown"; });
    function stop(msg) { call.classList.remove("is-ringing"); if (navigator.vibrate) navigator.vibrate(0); if (msg) toast(msg); }
    $("#call-ring").addEventListener("click", function () {
      clearTimeout(t); toast("Call incoming in 3 seconds");
      t = setTimeout(function () { call.classList.add("is-ringing"); if (navigator.vibrate) navigator.vibrate([400, 200, 400, 200, 400]); }, 3000);
    });
    $("#call-end").addEventListener("click", function () { stop("Declined"); });
    $("#call-ok").addEventListener("click", function () { stop("Answered. Time to go!"); });
  })();
})();
