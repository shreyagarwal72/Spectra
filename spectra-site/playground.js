/* =====================================================================
   playground.js — live, in-browser versions of Spectra tools.
   Every demo feature-detects and fails soft. No network calls.
   ===================================================================== */
(function () {
  "use strict";
  var $ = function (s) { return document.querySelector(s); };
  var toast = function (m) { if (window.spToast) window.spToast(m); };
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;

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
