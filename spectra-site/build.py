#!/usr/bin/env python3
"""Assemble Spectra site pages: wraps src/<page>.html (the <main> content)
in the shared <head> and script tags. Run: python3 build.py
Header, dock, sheets and footer are injected at runtime by page.js."""
import datetime, html, json, pathlib, re

ROOT = pathlib.Path(__file__).parent
SITE = "https://spectra-tweaker.pages.dev"  # change to your deployed domain
TODAY = datetime.date.today().isoformat()

TOUR = ("Spectra Tour: See the App in Action", "A scrolling tour of Spectra: the tools, Control Center, volume styles, themes and a short video.")

PAGES = {
    # page id: (title, description, extra scripts)
    "index": ("Spectra: Free Android Tweaks & Utilities, No Root (Shizuku)",
              "Spectra packs 56 Android tweaks and utilities into one free, open-source Material 3 Expressive app: gestures, audio, Shizuku tools, Control Center, blur and more.", ["features.js"]),
    "features": ("All Spectra Features: 56 Android Tweaks & Tools", "Search and filter every Spectra tool by category and the permission it needs: gestures, audio, display, privacy, Shizuku power tools and widgets.", ["features.js"]),
    "playground": ("Live Playground: Try Spectra Tools in Your Browser", "Try web versions of Spectra tools right in your browser: soundscapes, sensors, charging animation, screensaver and more. No install needed.", ["playground.js"]),
    "download": ("Download Spectra APK for Android (Free, Open Source)", "Download the latest Spectra APK for Android 12+ from GitHub Releases, verify the file and keep it updated with the built-in updater.", []),
    "changelog": ("Spectra Changelog: New Features & Fixes", "Every Spectra release with its new tools, fixes and improvements, fetched live from GitHub Releases. See what changed in the latest version.", ["changelog.js"]),
    "reviews": ("Rate Spectra · Ratings & Reviews", "Loving Spectra? Leave an honest rating and review, no account needed. Read what others think of the free Material 3 Expressive Android tweak app.", ["reviews-config.js"]),
    "faq": ("Spectra FAQ: Shizuku, Root, Permissions & Safety", "Answers about Spectra: supported Android versions, whether you need root, setting up Shizuku, permissions, safety, battery use and features.", []),
    "permissions": ("Spectra Permissions & Shizuku Setup Guide", "What each Spectra permission does, which features need it, and a step-by-step guide to setting up Shizuku over wireless debugging, no root needed.", []),
    "support": ("Spectra Support: Get Help & Report Bugs", "Get help with Spectra, report bugs on GitHub, request features and join the Telegram community. What to include for a fast fix.", []),
    "design": ("Spectra Design Language: Material 3 Expressive", "Spectra's Material 3 Expressive and Petal design language, live: shapes, colour palettes, typography, motion and components you can try.", []),
    "architecture": ("Spectra Architecture: How the App Is Built", "How Spectra is built: Kotlin and Jetpack Compose UI, background services, Shizuku, root and wireless ADB privilege bridges.", []),
    "privacy": ("Spectra Privacy Policy", "Spectra has no ads, analytics or tracking and keeps your data on your phone. The only exception is an optional public review you choose to post.", []),
    "terms": ("Spectra Terms of Use", "Terms of use for the Spectra Android app and website: GPL-3.0 licence, no warranty, acceptable use of power tools and how to contact us.", []),
    "licenses": ("Spectra Licenses & Open-Source Credits", "Spectra's GPL-3.0-or-later licence and the open-source projects, libraries and fonts it builds on, with credits to their authors.", []),
    "code-of-conduct": ("Spectra Community Code of Conduct", "How we work together in the Spectra community on GitHub and Telegram: expected behaviour, unacceptable behaviour and how to report problems.", []),
    "404": ("Page not found · Spectra", "That page does not exist.", []),
}

HEAD = """<!doctype html>
<html lang="en" data-page="{id}" data-theme-mode="light" data-palette="tide" data-amoled="false">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>{title}</title>
<meta name="description" content="{desc}">
<meta name="keywords" content="Spectra, Android tweaks, Material 3 Expressive, M3E, Shizuku, Control Center, Android utility, Jetpack Compose, open source, battery health, equalizer">
<meta name="author" content="Vanshu (@shreyagarwal72)">
<meta name="application-name" content="Spectra">
<meta name="robots" content="{robots}">
<link rel="canonical" href="{url}">
<meta name="theme-color" content="#fff6f3" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#000000" media="(prefers-color-scheme: dark)">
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
<meta property="og:image:alt" content="Spectra — Every shade of control.">
<meta name="twitter:card" content="{tw_card}">
<meta name="twitter:title" content="{title}">
<meta name="twitter:description" content="{desc}">
<meta name="twitter:image" content="{site}/{og_img}">
<meta name="twitter:image:alt" content="Spectra — Every shade of control.">
<script type="application/ld+json">{json_ld}</script>
<script>/* apply saved theme before paint */(function(){{window.__spT0=performance.now();var d=document.documentElement,g=function(k){{try{{return localStorage.getItem(k)}}catch(e){{return null}}}};var m=g("sp-mode")||"system";if(m==="system")m=matchMedia("(prefers-color-scheme: dark)").matches?"dark":"light";d.setAttribute("data-theme-mode",m);d.setAttribute("data-palette",g("sp-palette")||"tide");d.setAttribute("data-amoled",g("sp-amoled")==="true"?"true":"false")}})();</script>
{first_visit}<link rel="preload" href="assets/fonts/gsflex.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="styles.css">
<link rel="stylesheet" href="pages.css">
<link rel="stylesheet" href="spectra.css">
<link rel="stylesheet" href="m3e.css">
<link rel="stylesheet" href="dock.css">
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

# A new visitor who lands on the home page sees the tour once. Bots, in-site
# navigation, deep links with #anchors and blocked storage are left alone.
FIRST_VISIT = """<script>(function(){try{if(localStorage.getItem("sp-tour")||location.hash||/bot|crawl|spider|slurp|lighthouse|preview|facebookexternalhit/i.test(navigator.userAgent))return;if(document.referrer&&new URL(document.referrer).origin===location.origin)return;localStorage.setItem("sp-tour","1");location.replace("tour.html")}catch(e){}})();</script>
"""


def build_tour():
    title, desc = TOUR
    meta = f"""<meta name="viewport" content="width=device-width,initial-scale=1,viewport-fit=cover">
<title>{title}</title>
<meta name="description" content="{desc}">
<link rel="canonical" href="{SITE}/tour">
<meta name="theme-color" content="#000000">
<link rel="icon" type="image/png" sizes="48x48" href="assets/icons/icon-48.png">
<meta property="og:type" content="website">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{desc}">
<meta property="og:url" content="{SITE}/tour">
<meta property="og:image" content="{SITE}/assets/icons/icon-512.png">"""
    (ROOT / "tour.html").write_text((ROOT / "src" / "tour.html").read_text().replace("{meta}", meta))


# Per-page social preview images (path, width, height); others use the app icon.
OG_IMAGES = {"reviews": ("assets/og/reviews.png", 1280, 720)}

def app_version():
    m = re.search(r'versionName\s*=\s*"([^"]+)"', (ROOT.parent / "app" / "build.gradle.kts").read_text())
    return m.group(1) if m else ""


def faq_entries():
    """(question, answer) pairs parsed from src/faq.html, for FAQPage schema and llms.txt."""
    src = (ROOT / "src" / "faq.html").read_text()
    out = []
    for q, a in re.findall(r'<span>([^<]+)</span><i data-i="chev"></i></button></h3>\s*<div class="acc-panel"[^>]*><div><div class="acc-body">(.*?)</div></div></div>', src, re.S):
        text = html.unescape(re.sub(r"\s+", " ", re.sub(r"<[^>]+>", " ", a))).strip()
        out.append((html.unescape(q).strip(), text.replace(" .", ".").replace(" ,", ",")))
    return out


def build_json_ld(pid, title, desc, url):
    site = {"@type": "WebSite", "@id": f"{SITE}/#website", "name": "Spectra", "url": f"{SITE}/", "inLanguage": "en"}
    if pid == "index":
        data = [{
            "@context": "https://schema.org",
            "@type": "SoftwareApplication",
            "@id": f"{SITE}/#app",
            "name": "Spectra",
            "description": desc,
            "url": url,
            "image": f"{SITE}/assets/icons/icon-512.png",
            "applicationCategory": "UtilitiesApplication",
            "operatingSystem": "Android 12 or later",
            "softwareVersion": app_version(),
            "license": "https://www.gnu.org/licenses/gpl-3.0.html",
            "isAccessibleForFree": True,
            "downloadUrl": "https://github.com/shreyagarwal72/Spectra/releases/latest",
            "featureList": ["56 Android tweaks and utilities", "Shizuku power tools without root",
                            "Material 3 Expressive Control Center", "Gesture tools", "Audio tools", "Offline Live Caption",
                            "Display scaling with safe auto-revert", "Material 3 Expressive design"],
            "author": {"@type": "Person", "name": "Vanshu", "url": "https://github.com/shreyagarwal72"},
            "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
            "sameAs": ["https://github.com/shreyagarwal72/Spectra"],
        }, {"@context": "https://schema.org", **site, "about": {"@id": f"{SITE}/#app"}}]
    else:
        crumbs = {"@type": "BreadcrumbList", "itemListElement": [
            {"@type": "ListItem", "position": 1, "name": "Home", "item": f"{SITE}/"},
            {"@type": "ListItem", "position": 2, "name": title.split(" · ")[0].split(":")[0], "item": url}]}
        page = {"@context": "https://schema.org", "@type": "FAQPage" if pid == "faq" else "WebPage",
                "name": title, "description": desc, "url": url, "isPartOf": site, "breadcrumb": crumbs}
        if pid == "faq":
            page["mainEntity"] = [{"@type": "Question", "name": q,
                                   "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in faq_entries()]
        data = page
    return json.dumps(data, separators=(",", ":"), ensure_ascii=False)


def build_llms_txt():
    lines = [
        "# Spectra", "",
        "> Spectra is a free, open-source (GPL-3.0-or-later) Android app for Android 12+ that bundles 56 system tweaks and utilities into one Material 3 Expressive interface. Most tools work without root; power tools use Shizuku. No ads, no analytics, no tracking.", "",
        "Key facts:",
        f"- Latest version: {app_version()}",
        "- Platform: Android 12 (SDK 31) or newer; built with Kotlin and Jetpack Compose",
        "- Get it: https://github.com/shreyagarwal72/Spectra/releases/latest (APK)",
        "- Source: https://github.com/shreyagarwal72/Spectra", "",
        "## Pages",
    ]
    for p, (t, d, _) in PAGES.items():
        if p == "404":
            continue
        lines.append(f"- [{t}]({SITE}{'/' if p == 'index' else '/' + p}): {d}")
    lines += ["", "## FAQ"]
    for q, a in faq_entries():
        lines += ["", f"### {q}", a]
    (ROOT / "llms.txt").write_text("\n".join(lines) + "\n")


def main():
    for pid, (title, desc, extra) in PAGES.items():
        body = (ROOT / "src" / f"{pid}.html").read_text()
        url = SITE + ("/" if pid == "index" else f"/{pid}")
        robots = "noindex, nofollow" if pid == "404" else "index, follow"
        json_ld = build_json_ld(pid, title, desc, url)
        og_img, og_w, og_h = OG_IMAGES.get(pid, ("assets/icons/icon-512.png", 512, 512))
        tw_card = "summary_large_image" if pid in OG_IMAGES else "summary"
        out = HEAD.format(id=pid, title=title, desc=desc, url=url, site=SITE, robots=robots, json_ld=json_ld,
                          first_visit=FIRST_VISIT if pid == "index" else "",
                          og_img=og_img, og_w=og_w, og_h=og_h, tw_card=tw_card) + body.strip() + "\n" + \
            TAIL.format(extra="".join(f'<script src="{s}" defer></script>\n' for s in extra) + ('<script type="module" src="reviews.js"></script>\n' if pid == "reviews" else ""))
        (ROOT / f"{pid}.html").write_text(out)
    priorities = {"index": "1.0", "download": "0.9", "features": "0.9", "playground": "0.8", "changelog": "0.8", "permissions": "0.8", "faq": "0.8", "reviews": "0.7"}
    urls = "".join(
        f"  <url><loc>{SITE}{'/' if p=='index' else '/'+p}</loc><lastmod>{TODAY}</lastmod><changefreq>weekly</changefreq><priority>{priorities.get(p, '0.6')}</priority></url>\n"
        for p in list(PAGES)+['tour'] if p != "404"
    )
    (ROOT / "sitemap.xml").write_text(f'<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n{urls}</urlset>\n')
    build_tour()
    build_llms_txt()
    print("built", len(PAGES), "pages")

if __name__ == "__main__":
    main()
