# Spectra website

Material 3 Expressive marketing + docs site for [Spectra](https://github.com/shreyagarwal72/Spectra), built on the same Petal design system as the Switcher 5G site. Static HTML, CSS and vanilla JS. No build tools needed to host.

## Pages
Home · Features (live search/filter) · Playground (in-browser tool demos) · Download (live GitHub release) · Changelog (live GitHub Releases) · FAQ · Permissions & Shizuku · Support · Design language · Architecture · Privacy · Terms · Licenses · Code of conduct · 404

## Editing
- Page content lives in `src/<page>.html` (just the `<main>` contents). Run `python3 build.py` to regenerate the root HTML files and `sitemap.xml`.
- The tour lives in `src/tour.html` (a full page); `build.py` fills in its meta tags. New visitors to the home page see it once (`sp-tour` in localStorage).
- Header, dock, menus, appearance sheet and footer: `page.js`.
- Feature catalog, mirrors the app's `FeatureItem` list (shared by Home preview and Features page): `features.js`, array `F`.
- Set your domain in `build.py` (`SITE`) and `robots.txt`.

## Deploy
Drop the folder on Vercel (uses `vercel.json`), Netlify, or GitHub Pages. All links are relative, so it also works from a subfolder or opened locally.
