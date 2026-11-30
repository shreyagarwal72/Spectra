#!/usr/bin/env python3
"""Assemble Spectra site pages: wraps src/<page>.html (the <main> content)
in the shared <head> and script tags. Run: python3 build.py
Header, dock, sheets and footer are injected at runtime by page.js."""
import datetime, json, pathlib, re

ROOT = pathlib.Path(__file__).parent
SITE = "https://spectra-tweaker.pages.dev"  # change to your deployed domain
TODAY = datetime.date.today().isoformat()

PAGES = {
    # page id: (title, description, extra scripts)
    "index": ("Spectra: Material 3 Expressive tweak & utility suite for Android",
              "Spectra packs 45+ Android tweaks and utilities into one Material 3 Expressive app: gestures, audio, Shizuku tools, Private DNS, blur, widgets and more.", ["features.js"]),
    "features": ("All features · Spectra", "Search and filter every Spectra tool by category and the permissions it needs.", ["features.js"]),
    "playground": ("Live playground · Spectra", "Try web versions of Spectra tools right in your browser: eye dropper, soundscapes, sensors, benchmark, touch tester and more.", ["playground.js"]),
    "download": ("Download · Spectra", "Get the latest Spectra APK from GitHub Releases, check the file and keep it updated.", []),
    "changelog": ("Changelog · Spectra", "Every Spectra release, fetched live from GitHub.", ["changelog.js"]),
    "reviews": ("Rate Spectra · Ratings & reviews", "Loving Spectra? Leave an honest rating and review, no account needed. Read what others think of the free Material 3 Expressive Android tweak app.", ["reviews-config.js"]),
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
<meta name="keywords" content="Spectra, Android tweaks, Material 3 Expressive, M3E, Shizuku, App Freezer, Android utility, Jetpack Compose, open source, battery health, equalizer">
<meta name="author" content="Vanshu (@shreyagarwal72)">
<meta name="application-name" content="Spectra">
<meta name="robots" content="{robots}">
<link rel="canonical" href="{url}">
<meta name="theme-color" content="#ebf3f0" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#0f1513" media="(prefers-color-scheme: dark)">
<meta name="color-scheme" content="light dark">
<link rel="manifest" href="site.webmanifest">
<link rel="icon" type="image/png" sizes="48x48" href="assets/icons/icon-48.png">
<link rel="icon" type="image/svg+xml" href="assets/icons/icon.svg">
<link rel="apple-touch-icon" href="assets/icons/icon-180.png">
<meta name="google-site-verification" content="PTcxPhKeBFGUU9cI6oSGaxo4LXyPiPPhXth-i85W_x4">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Spectra">
<meta property="og:locale" content="en_US">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{desc}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{site}/{og_img}">
<meta property="og:image:type" content="image/png">
<meta property="og:image:width" content="{og_w}">
<meta property="og:image:height" content="{og_h}">
<meta property="og:image:alt" content="Spectra — Material 3 Expressive Android Tweak & Utility Suite">
<meta name="twitter:card" content="{tw_card}">
<meta name="twitter:title" content="{title}">
<meta name="twitter:description" content="{desc}">
<meta name="twitter:image" content="{site}/{og_img}">
<meta name="twitter:image:alt" content="Spectra — Material 3 Expressive Android Tweak & Utility Suite">
<script type="application/ld+json">{json_ld}</script>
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

# Per-page social preview images (path, width, height); others use the app icon.
OG_IMAGES = {"reviews": ("assets/og/reviews.png", 1280, 720)}

def build_json_ld(pid, title, desc, url):
    if pid == "index":
        data = {
            "@context": "https://schema.org",
            "@type": "SoftwareApplication",
            "name": "Spectra",
            "description": desc,
            "url": url,
            "image": f"{SITE}/assets/icons/icon-512.png",
            "applicationCategory": "UtilitiesApplication",
            "operatingSystem": "Android 12+",
            "softwareVersion": "1.0.0",
            "license": "https://www.gnu.org/licenses/gpl-3.0.html",
            "author": {
                "@type": "Person",
                "name": "Vanshu",
                "url": "https://github.com/shreyagarwal72",
            },
            "offers": {
                "@type": "Offer",
                "price": "0",
                "priceCurrency": "USD",
            },
        }
    else:
        data = {
            "@context": "https://schema.org",
            "@type": "WebPage",
            "name": title,
            "description": desc,
            "url": url,
            "isPartOf": {
                "@type": "WebSite",
                "name": "Spectra",
                "url": SITE,
            },
        }
    return json.dumps(data, separators=(",", ":"))

def main():
    for pid, (title, desc, extra) in PAGES.items():
        body = (ROOT / "src" / f"{pid}.html").read_text()
        url = SITE + ("/" if pid == "index" else f"/{pid}")
        robots = "noindex, nofollow" if pid == "404" else "index, follow"
        json_ld = build_json_ld(pid, title, desc, url)
        og_img, og_w, og_h = OG_IMAGES.get(pid, ("assets/icons/icon-512.png", 512, 512))
        tw_card = "summary_large_image" if pid in OG_IMAGES else "summary"
        out = HEAD.format(id=pid, title=title, desc=desc, url=url, site=SITE, robots=robots, json_ld=json_ld,
                          og_img=og_img, og_w=og_w, og_h=og_h, tw_card=tw_card) + body.strip() + "\n" + \
            TAIL.format(extra="".join(f'<script src="{s}" defer></script>\n' for s in extra) + ('<script type="module" src="reviews.js"></script>\n' if pid == "reviews" else ""))
        (ROOT / f"{pid}.html").write_text(out)
    priorities = {"index": "1.0", "download": "0.9", "features": "0.9", "playground": "0.8", "changelog": "0.8", "permissions": "0.8", "faq": "0.8", "reviews": "0.7"}
    urls = "".join(
        f"  <url><loc>{SITE}{'/' if p=='index' else '/'+p}</loc><lastmod>{TODAY}</lastmod><changefreq>weekly</changefreq><priority>{priorities.get(p, '0.6')}</priority></url>\n"
        for p in PAGES if p != "404"
    )
    (ROOT / "sitemap.xml").write_text(f'<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n{urls}</urlset>\n')
    print("built", len(PAGES), "pages")

if __name__ == "__main__":
    main()
