/* =====================================================================
   features.js — Spectra's feature catalog (mirrors FeatureItem list in
   app/src/main/kotlin/app/spectra/tweaker/ui/screens/HomeScreen.kt)
   and the live UIs built on it:
     #catalog       full searchable / filterable catalog (features.html)
     #mini-app      interactive "Spectra Home" inside the hero phone
     [data-count]   live feature / category counts
   ===================================================================== */
(function () {
  "use strict";
  var FI = {
    star: '<path d="m12 3 2.6 5.6 6.1.7-4.5 4.2 1.2 6L12 16.6 6.6 19.5l1.2-6L3.3 9.3l6.1-.7z"/>',
    bolt: '<path d="M13 2 4 14h7l-1 8 9-12h-7z"/>',
    camera: '<path d="M4 8h3l2-3h6l2 3h3v11H4z"/><circle cx="12" cy="13" r="3.5"/>',
    touch: '<path d="M9 11V5a2 2 0 0 1 4 0v6"/><path d="M13 9a2 2 0 0 1 4 0v3a7 7 0 0 1-7 7H9a4 4 0 0 1-3.5-2L3 13a1.8 1.8 0 0 1 3-2l3 3"/>',
    dnd: '<circle cx="12" cy="12" r="9"/><path d="M7 12h10"/>',
    battery: '<rect x="3" y="7" width="16" height="10" rx="3"/><path d="M21 10v4"/><path d="m11 9-2 3h3l-2 3"/>',
    power: '<path d="M12 3v8"/><path d="M6.3 7a8 8 0 1 0 11.4 0"/>',
    lock: '<rect x="5" y="10" width="14" height="11" rx="3"/><path d="M8 10V7a4 4 0 0 1 8 0v3"/>',
    eq: '<path d="M5 20v-6M5 10V4M12 20v-9M12 7V4M19 20v-4M19 12V4"/><path d="M3 14h4M10 7h4M17 16h4"/>',
    volume: '<path d="M4 9h4l5-4v14l-5-4H4z"/><path d="M16 9a4 4 0 0 1 0 6M18.5 6.5a8 8 0 0 1 0 11"/>',
    tune: '<path d="M4 7h10M18 7h2M4 17h4M12 17h8"/><circle cx="16" cy="7" r="2"/><circle cx="10" cy="17" r="2"/>',
    vibe: '<rect x="8" y="4" width="8" height="16" rx="2"/><path d="M4 8v8M20 8v8M2 10v4M22 10v4"/>',
    wave: '<path d="M3 12h2l2-6 3 12 3-9 2 5 2-2h4"/>',
    tiles: '<rect x="3" y="3" width="8" height="8" rx="3"/><rect x="13" y="3" width="8" height="8" rx="3"/><rect x="3" y="13" width="8" height="8" rx="3"/><path d="M17 14v6M14 17h6"/>',
    drop: '<path d="M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"/>',
    compass: '<circle cx="12" cy="12" r="9"/><path d="m15.5 8.5-2 5-5 2 2-5z"/>',
    moonstar: '<path d="M20 14.5A8 8 0 0 1 9.5 4 8 8 0 1 0 20 14.5z"/>',
    magic: '<path d="m4 20 11-11M14 4v3M18 6l-2 2M20 10h-3"/><path d="m15 9 1-1"/>',
    snow: '<path d="M12 2v20M4 6l16 12M20 6 4 18"/>',
    alarm: '<circle cx="12" cy="13" r="7"/><path d="M12 10v3l2 2M5 4 3 6M19 4l2 2"/>',
    chip: '<rect x="6" y="6" width="12" height="12" rx="3"/><path d="M9 2v4M15 2v4M9 18v4M15 18v4M2 9h4M2 15h4M18 9h4M18 15h4"/>',
    term: '<rect x="3" y="4" width="18" height="16" rx="3"/><path d="m7 10 3 2-3 2M12 15h5"/>',
    broom: '<path d="M14 3 9 12"/><path d="M5 13h9l-1 8H6z"/>',
    cast: '<path d="M3 8V6a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-6"/><path d="M3 12a8 8 0 0 1 8 8M3 16a4 4 0 0 1 4 4"/>',
    ratio: '<rect x="3" y="5" width="18" height="14" rx="3"/><path d="M7 9v3M7 9h3M17 15v-3M17 15h-3"/>',
    wifi: '<path d="M2 9a15 15 0 0 1 20 0M5 12.5a10 10 0 0 1 14 0M8.5 16a5 5 0 0 1 7 0"/><path d="M12 19.5h.01"/>',
    key: '<circle cx="8" cy="15" r="4"/><path d="m11 12 9-9M16 7l3 3"/>',
    shield: '<path d="M12 3 5 6v6c0 4.5 3 7.6 7 9 4-1.4 7-4.5 7-9V6z"/><path d="m9 12 2 2 4-4"/>',
    mic: '<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M5 11a7 7 0 0 0 14 0M12 18v3"/>',
    phone: '<path d="M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2z"/>',
    device: '<rect x="6" y="2" width="12" height="20" rx="3"/><path d="M11 18h2"/>',
    speed: '<path d="M4 18a8 8 0 1 1 16 0"/><path d="m12 18 4-6"/>',
    music: '<path d="M9 18V5l11-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="17" cy="16" r="3"/>',
    bars: '<path d="M4 20v-4M9 20v-8M14 20V8M19 20V4"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>'
  };
  window.SP_FI = FI;
  // [name, subtitle, category, icon, hue, privilege, detail]
  var F = [
    ["Shake for Torch", "Shake phone to toggle flashlight", "Gestures", "bolt", "#ff9800", "None", "Instant flashlight toggle with adjustable shake sensitivity."],
    ["Twist for Camera", "Twist wrist to open camera", "Gestures", "camera", "#009688", "None", "A double-twist wrist gesture launches the camera."],
    ["Double Tap Back", "Double-tap back for torch or app", "Gestures", "touch", "#673ab7", "Accessibility", "Double-tap the back of the device to trigger the torch, a screenshot or any app."],
    ["Flip to DND", "Flip face-down to enable Do Not Disturb", "Gestures", "dnd", "#3f51b5", "DND access", "Place the device face-down to toggle Do Not Disturb."],
    ["Charging Animation", "Expressive M3E animation when charger connects", "Gestures", "battery", "#ffb300", "Overlay", "M3E Bloom, M3E Pill, Lightning, Ripple, Pulse and Fire charging overlays."],
    ["Built-in Equalizer", "Tune audio with 5-band EQ", "Audio & Haptics", "eq", "#4caf50", "None", "5-band audio EQ with presets and bass boost."],
    ["Volume Booster", "Amplify audio beyond system limits", "Audio & Haptics", "volume", "#f44336", "None", "Gain boost beyond the default media limits."],
    ["Volume Styles", "Custom volume panel styles", "Audio & Haptics", "tune", "#00bcd4", "Overlay", "Custom on-screen volume panel themes."],
    ["Live Caption", "Offline, private captions for phone audio", "Audio & Haptics", "eq", "#3f51b5", "", "Offline, private captions for phone audio."],
    ["Custom Haptics", "Customize tap & scroll vibration", "Audio & Haptics", "vibe", "#9c27b0", "Accessibility", "Fine-tuned haptic feedback for taps and scrolling."],
    ["Custom Sounds", "Lock, unlock, tap & charging sounds", "Audio & Haptics", "volume", "#ffc107", "Modify settings", "Replace lock, unlock, tap and charger sounds."],
    ["Focus Soundscapes", "Offline noise & binaural beats", "Audio & Haptics", "wave", "#00897b", "None", "Procedural ambient mixer: rain, brown and pink noise, wind and binaural beats."],
    ["Mixed Audio", "Simultaneous media & per-app mute", "Audio & Haptics", "music", "#00bcd4", "Shizuku", "Control PLAY_AUDIO and TAKE_AUDIO_FOCUS per app so multiple media apps play together or stay muted."],
    ["SoundMaster", "Per-app volume, multi-output & EQ", "Audio & Haptics", "eq", "#7c4dff", "Shizuku + Mic", "Independent per-app volume (0–200% boost), multi-device routing, stereo balance, 3-band EQ and auto-profile persistence."],
    ["Flagship Unlocks", "Z Tweaks blur, glow, 120Hz & OEM overrides", "Customization", "star", "#7c4dff", "Shizuku", "Per-OEM and cross-device feature, FPS and AI unlocks, with a SystemUI soft-restart through Shizuku."],
    ["Control Center", "M3E replacement for the quick settings shade", "Customization", "tiles", "#7c4dff", "", "M3E replacement for the quick settings shade."],
    ["Lock Screen Widgets", "Glanceable Pixel lockscreen carousel, quick toggles & Hub", "Customization", "tiles", "#00b8d4", "", "Glanceable Pixel lockscreen carousel, quick toggles & Hub."],
    ["Custom QS Tiles", "Add Spectra Quick Settings tiles", "Customization", "tiles", "#00897b", "Modify settings", "Add Spectra Quick Settings tiles."],
    ["AR Enabler", "Check ARCore support & install it on unlisted phones", "Customization", "tiles", "#00bcd4", "", "Check ARCore support & install it on unlisted phones."],
    ["OS Level Blur", "Toggle system-wide window & compositor blur", "Customization", "tiles", "#7e57c2", "", "Toggle system-wide window & compositor blur."],
    ["Theme Patcher", "Unlock Oppo/Realme/OnePlus Theme Store trials", "Customization", "magic", "#e91e63", "Shizuku", "Monitors trial flags for themes, fonts and live wallpapers on OPlus devices and clears expiration."],
    ["Screensaver", "Beautiful screensaver themes", "Visuals", "moonstar", "#1565c0", "None", "Interactive DreamService: clock, matrix rain, orbs, space and retro themes."],
    ["Media Lab", "Upscale, strip EXIF & compress WebP", "Visuals", "magic", "#7c4dff", "None", "Offline 2×/4×/8× upscaling, EXIF stripper, WebP converter and wallpaper color extractor."],
    ["Universal PiP", "Force Picture-in-Picture for any app", "Visuals", "cast", "#009688", "Shizuku", "Creates a virtual overlay display via Shizuku with a floating media and ad-skip remote."],
    ["Extra Dim", "Dim screen beyond minimum brightness", "Visuals", "moonstar", "#5c6bc0", "", "Dim screen beyond minimum brightness."],
    ["Notification Hub", "History log, auto-dismiss & snooze rules", "Productivity", "star", "#ff6d00", "", "History log, auto-dismiss & snooze rules."],
    ["Spectra Studio", "Customization for your phone's OS", "Productivity", "star", "#00b8d4", "", "Customization for your phone's OS."],
    ["Spectra Flows", "Automate any trigger → action rule", "Productivity", "star", "#6200ea", "", "Automate any trigger → action rule."],
    ["Charge Limit Alarm", "Alert when battery hits your set limit", "Productivity", "alarm", "#ff9800", "Notifications", "Threshold alarms so you can unplug at your chosen charge level."],
    ["Cache Cleaner", "App cache, junk files & scheduled cleaning", "System controls", "broom", "#ff9800", "Shizuku", "One-pass cache cleanup across installed apps."],
    ["Display Scaling (DPI)", "Safe DPI presets with 15s auto-revert", "System controls", "ratio", "#7c4dff", "Shizuku", "DPI and resolution overrides that revert after 15 seconds unless you confirm."],
    ["GPU Renderer", "Switch the system graphics API between Vulkan and OpenGL", "System controls", "tune", "#6a1b9a", "", "Switch the system graphics API between Vulkan and OpenGL."],
    ["OLED Pixel Saver", "Hardware-level subpixel black grid saving 11% to 50% battery", "System controls", "tune", "#2e7d32", "", "Hardware-level subpixel black grid saving 11% to 50% battery."],
    ["Accessibility Manager", "Toggle & keep-alive accessibility services", "System controls", "tune", "#3949ab", "", "Toggle & keep-alive accessibility services."],
    ["System Tuner", "Hidden status bar, QS, display & radio settings with undo", "System controls", "tune", "#00897b", "", "Hidden status bar, QS, display & radio settings with undo."],
    ["Settings Time Machine", "Snapshot, diff & revert every system setting", "System controls", "tune", "#5e35b1", "", "Snapshot, diff & revert every system setting."],
    ["LAN & Wi-Fi Inspector", "Link speed, DNS latency & neighbor scan", "Network", "wifi", "#00897b", "None", "Local network scanner with link speed and DNS latency."],
    ["Hotspot Manager", "Advanced Wi-Fi tethering — SSID, security, MAC randomization, client list", "Network", "wifi", "#00897b", "", "Advanced Wi-Fi tethering — SSID, security, MAC randomization, client list."],
    ["Signal Lock", "Lock Wi-Fi band and mobile network mode", "Network", "wifi", "#00bcd4", "", "Lock Wi-Fi band and mobile network mode."],
    ["Activity Studio", "Launch any activity, pin shortcuts & run with extras", "Developer & Power", "term", "#5e35b1", "", "Launch any activity, pin shortcuts & run with extras."],
    ["Task Manager", "View & kill running processes", "Developer & Power", "chip", "#2196f3", "Shizuku", "Live process and RAM inspector with pull-to-refresh."],
    ["Terminal", "Run local or Shizuku shell commands", "Developer & Power", "term", "#1b5e20", "Optional Shizuku", "Local and Shizuku ADB shell runner with 10 themes."],
    ["Debloater", "UAD-backed disabler & remover with undo", "Developer & Power", "broom", "#f44336", "Shizuku", "Universal Android Debloater database with safety tiers, multi-select batch disable/uninstall and JSON profile export/import."],
    ["Shizuku Bridge", "Manage privileged shell access", "Developer & Power", "key", "#00897b", "Shizuku", "Check, request and manage Shizuku privileges in one place."],
    ["Security Motion Alert", "Alert when device is moved", "Security", "shield", "#f44336", "None", "Anti-theft siren that fires when the phone is moved."],
    ["Intruder Selfie", "Photo of whoever tries to unlock your phone", "Security", "shield", "#c62828", "", "Photo of whoever tries to unlock your phone."],
    ["Fake Shutdown", "Simulate power-off while keeping anti-theft active", "Security", "shield", "#37474f", "", "Simulate power-off while keeping anti-theft active."],
    ["APK & Permission Auditor", "Audit sensitive permissions & export APKs", "Security", "shield", "#00897b", "None", "Inspect APKs for permissions, signatures, SDK targets and security flags."],
    ["Temporary Permissions", "Grant a permission for minutes, auto-revoked after", "Security", "shield", "#00838f", "", "Grant a permission for minutes, auto-revoked after."],
    ["Privacy & Standby Guard", "Clipboard wipe, cam/mic log & standby buckets", "Security", "shield", "#673ab7", "Optional Shizuku", "Clipboard auto-clear, permission audits and FLAG_SECURE screenshot blocking."],
    ["Walkie Talkie", "Push-to-talk over Wi-Fi Direct", "Communication", "mic", "#009688", "None", "Local push-to-talk between nearby phones, no internet needed."],
    ["Fake Call", "Simulate an incoming call", "Communication", "phone", "#4caf50", "None", "OEM-styled simulated incoming calls."],
    ["Sensor Lab", "Compass, magnetometer, level & lux meter", "Sensors", "compass", "#f44336", "None", "Animated compass, magnetometer, bubble level, lux light meter and dB sound meter."],
    ["Battery Health", "Battery stats & OEM data", "Sensors", "battery", "#2e7d32", "Optional Shizuku", "Maximum capacity measurement, cycle count and health stats."],
    ["Music Reactive Light", "Flash & vibrate to music beats", "Music & Light", "music", "#ff5722", "None", "Beat-synced flashlight pulse and vibration."],
    ["Music Leveler", "Animated equalizer bar across screen", "Music & Light", "bars", "#03a9f4", "Overlay", "Animated overlay bars that dance to your music."]
  ];
  window.SP_FEATURES = F;
  var CATS = []; F.forEach(function (f) { if (CATS.indexOf(f[2]) < 0) CATS.push(f[2]); });

  function ic(n) { return '<svg class="icon" viewBox="0 0 24 24" aria-hidden="true" focusable="false">' + (FI[n] || FI.star) + "</svg>"; }
  function esc(s) { return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;"); }
  function slug(s) { return s.toLowerCase().replace(/[^a-z0-9]+/g, "-").replace(/^-|-$/g, ""); }
  var SHAPES = ["cookie", "sunny", "clover", "flower"];
  function badge(f) { return '<span class="shape shape--sm shape--' + SHAPES[CATS.indexOf(f[2]) % 4] + '" aria-hidden="true">' + ic(f[3]) + "</span>"; }

  document.querySelectorAll("[data-count]").forEach(function (e) { e.textContent = e.dataset.count === "cats" ? CATS.length : F.length; });

  /* ---------- Shared filter engine ---------- */
  function filterer(root, opts) {
    var q = "", cat = "All";
    var input = root.querySelector("[data-search]"), chips = root.querySelector("[data-chips]"), out = root.querySelector("[data-list]"), empty = root.querySelector("[data-empty]"), stat = root.querySelector("[data-stat]");
    chips.innerHTML = ["All"].concat(CATS).map(function (c, i) {
      return '<button type="button" class="fchip" aria-pressed="' + (i === 0) + '" data-cat="' + esc(c) + '">' + esc(c) + "</button>";
    }).join("");
    function render() {
      var ql = q.trim().toLowerCase();
      var list = F.filter(function (f) {
        return (cat === "All" || f[2] === cat) && (!ql || (f[0] + " " + f[1] + " " + f[2] + " " + f[6]).toLowerCase().indexOf(ql) > -1);
      });
      var groups = {}; list.forEach(function (f) { (groups[f[2]] = groups[f[2]] || []).push(f); });
      out.innerHTML = Object.keys(groups).map(function (g) {
        return '<section class="fsection"><h3 class="fsection__title">' + esc(g) + '</h3><div class="group">' +
          groups[g].map(opts.row).join("") + "</div></section>";
      }).join("");
      if (empty) empty.hidden = list.length > 0;
      if (stat) stat.textContent = list.length === F.length ? F.length + " tools" : list.length + " of " + F.length + " tools";
      if (opts.after) opts.after(out);
    }
    input.addEventListener("input", function () { q = input.value; render(); });
    chips.addEventListener("click", function (e) {
      var b = e.target.closest(".fchip"); if (!b) return;
      cat = b.dataset.cat;
      chips.querySelectorAll(".fchip").forEach(function (o) { o.setAttribute("aria-pressed", String(o === b)); });
      render();
    });
    render();
    return { set: function (v) { input.value = v; q = v; render(); } };
  }

  /* ---------- Full catalog (features.html) ---------- */
  var cat = document.getElementById("catalog");
  if (cat) {
    filterer(cat, {
      row: function (f) {
        return '<details class="frow" id="' + slug(f[0]) + '"><summary>' + badge(f) +
          '<span class="frow__txt"><strong>' + esc(f[0]) + "</strong><span>" + esc(f[1]) + "</span></span>" +
          (f[5] ? '<span class="priv priv--' + slug(f[5]) + '">' + esc(f[5] === "None" ? "No setup" : f[5]) + "</span>" : "") +
          '<svg class="icon frow__chev" viewBox="0 0 24 24" aria-hidden="true"><path d="m6 9 6 6 6-6"/></svg></summary>' +
          '<div class="frow__body"><p>' + esc(f[6]) + '</p><p class="meta">Category: ' + esc(f[2]) + (f[5] ? " · Needs: " + esc(f[5] === "None" ? "nothing extra" : f[5]) : "") +
          (f[5].indexOf("Shizuku") > -1 || f[5] === "Accessibility" || f[5] === "Overlay" ? ' · <a href="permissions.html">How to grant</a>' : "") + "</p></div></details>";
      }
    });
    if (location.hash) { var t = document.getElementById(location.hash.slice(1)); if (t && t.tagName === "DETAILS") { t.open = true; t.scrollIntoView(); } }
  }

  /* ---------- Mini app in the hero phone (index.html) ---------- */
  var mini = document.getElementById("mini-app");
  if (mini) {
    var screen = mini.querySelector("[data-screen]"), home = mini.querySelector("[data-home]");
    filterer(mini, {
      row: function (f) {
        return '<button type="button" class="mrow" data-open-f="' + esc(f[0]) + '">' + badge(f) + '<span><strong>' + esc(f[0]) + "</strong><span>" + esc(f[1]) + "</span></span></button>";
      }
    });
    mini.addEventListener("click", function (e) {
      var b = e.target.closest("[data-open-f]");
      if (b) {
        var f = F.filter(function (x) { return x[0] === b.dataset.openF; })[0];
        screen.innerHTML = '<div class="mscreen__bar"><button type="button" class="mback" data-back aria-label="Back">' +
          '<svg class="icon" viewBox="0 0 24 24"><path d="m15 5-7 7 7 7"/></svg></button><span>' + esc(f[0]) + "</span></div>" +
          '<div class="mhero">' + badge(f) + "<strong>" + esc(f[0]) + "</strong><span>" + esc(f[6]) + "</span></div>" +
          '<div class="group mgroup"><label class="mtoggle"><span>Enable<small>' + esc(f[1]) + '</small></span><input type="checkbox" checked><span class="switch" aria-hidden="true"></span></label>' +
          (f[5] ? '<div class="mline"><span>Needs</span><b>' + esc(f[5] === "None" ? "No setup" : f[5]) + "</b></div>" : "") +
          '<div class="mline"><span>Category</span><b>' + esc(f[2]) + "</b></div></div>" +
          '<a class="btn btn--sm mmore" href="features.html#' + slug(f[0]) + '">Read more</a>';
        mini.classList.add("is-detail");
      }
      if (e.target.closest("[data-back]")) mini.classList.remove("is-detail");
    });
  }
})();
