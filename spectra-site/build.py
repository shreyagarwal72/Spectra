#!/usr/bin/env python3
"""Assemble Spectra site pages: wraps src/<page>.html (the <main> content)
in the shared <head> and script tags. Run: python3 build.py
Header, dock, sheets and footer are injected at runtime by page.js."""
import pathlib, re

ROOT = pathlib.Path(__file__).parent
SITE = "https://spectra-m3e.vercel.app"  # change to your deployed domain

PAGES = {
    # page id: (title, description, extra scripts)
    "index": ("Spectra: Material 3 Expressive tweak & utility suite for Android",
              "Spectra packs 41 Android tweaks and utilities into one Material 3 Expressive app: gestures, audio, Shizuku tools, benchmarks, privacy and more.", ["features.js"]),
    "features": ("All features · Spectra", "Search and filter every Spectra tool by category and the permissions it needs.", ["features.js"]),
    "playground": ("Live playground · Spectra", "Try web versions of Spectra tools right in your browser: eye dropper, soundscapes, sensors, benchmark, touch tester and more.", ["playground.js"]),
    "download": ("Download · Spectra", "Get the latest Spectra APK from GitHub Releases, check the file and keep it updated.", []),
    "changelog": ("Changelog · Spectra", "Every Spectra release, fetched live from GitHub.", ["changelog.js"]),
    "faq": ("FAQ · Spectra", "Answers about installing Spectra, Shizuku, permissions, safety and features.", []),
    "permissions": ("Permissions & Shizuku · Spectra", "What each Spectra permission does, which features need it, and how to set up Shizuku.", []),
    "support": ("Support · Spectra", "Get help with Spectra, report bugs and request features.", []),
    "design": ("Design language · Spectra", "Spectra's Material 3 Expressive and Petal design language, live.", []),
    "architecture": ("Architecture · Spectra", "How Spectra is built: Compose UI, services, privilege bridges and the Hail freeze engine.", []),
    "privacy": ("Privacy · Spectra", "Spectra collects nothing. Here is exactly what stays on your phone.", []),
    "terms": ("Terms · Spectra", "Terms of use for the Spectra app and website.", []),
    "licenses": ("Licenses and credits · Spectra", "Spectra's license and the open-source projects it builds on.", []),
    "code-of-conduct": ("Code of conduct · Spectra", "How we work together in the Spectra community.", []),
    "404": ("Page not found · Spectra", "That page does not exist.", []),
}

HEAD = """<!doctype html>
<html lang="en" data-page="{id}" data-theme-mode="light" data-palette="tide" data-amoled="false">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>{title}</title>
<meta name="description" content="{desc}">
<link rel="canonical" href="{url}">
<meta name="theme-color" content="#ebf3f0">
<meta name="color-scheme" content="light dark">
<link rel="manifest" href="site.webmanifest">
<link rel="icon" type="image/png" sizes="48x48" href="assets/icons/icon-48.png">
<link rel="icon" type="image/svg+xml" href="assets/icons/icon.svg">
<link rel="apple-touch-icon" href="assets/icons/icon-180.png">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Spectra">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{desc}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{site}/assets/icons/icon-512.png">
<meta name="twitter:card" content="summary">
<script>/* apply saved theme before paint */(function(){{window.__spT0=performance.now();var d=document.documentElement,g=function(k){{try{{return localStorage.getItem(k)}}catch(e){{return null}}}};var m=g("sp-mode")||"system";if(m==="system")m=matchMedia("(prefers-color-scheme: dark)").matches?"dark":"light";d.setAttribute("data-theme-mode",m);d.setAttribute("data-palette",g("sp-palette")||"tide");d.setAttribute("data-amoled",g("sp-amoled")==="true"?"true":"false")}})();</script>
<link rel="preload" href="assets/fonts/outfit.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="styles.css">
<link rel="stylesheet" href="pages.css">
<link rel="stylesheet" href="spectra.css">
</head>
<body>
<main id="main" tabindex="-1">
"""

TAIL = """</main>
<noscript><p style="padding:24px;text-align:center">Spectra&rsquo;s site works best with JavaScript on. Pages: <a href="index.html">Home</a>, <a href="features.html">Features</a>, <a href="download.html">Download</a>, <a href="faq.html">FAQ</a>.</p></noscript>
<script src="page.js"></script>
{extra}<script src="app.js" defer></script>
</body>
</html>
"""

def main():
    for pid, (title, desc, extra) in PAGES.items():
        body = (ROOT / "src" / f"{pid}.html").read_text()
        url = SITE + ("/" if pid == "index" else f"/{pid}")
        out = HEAD.format(id=pid, title=title, desc=desc, url=url, site=SITE) + body.strip() + "\n" + \
            TAIL.format(extra="".join(f'<script src="{s}" defer></script>\n' for s in extra))
        (ROOT / f"{pid}.html").write_text(out)
    urls = "".join(f"  <url><loc>{SITE}{'/' if p=='index' else '/'+p}</loc></url>\n" for p in PAGES if p != "404")
    (ROOT / "sitemap.xml").write_text(f'<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n{urls}</urlset>\n')
    print("built", len(PAGES), "pages")

if __name__ == "__main__":
    main()
