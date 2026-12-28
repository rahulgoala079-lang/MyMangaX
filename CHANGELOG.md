# Changelog

## v3.2.1 — pull to refresh on Explore
- Explore grid is wrapped in Material 3 PullToRefreshBox: pull down at the top to reload page 1 (pagination resets,
  the list stays on screen while the indicator spins, theme-coloured PullToRefreshDefaults.Indicator).
- Version 3.2.1 (versionCode 248).

## v3.2.0 — update sources automatically
- New switch in Manga sources: "Update sources automatically" — get repaired and new manga sources as soon as
  they are published, without updating the app (default on).
- Parsers bundle updater: reads the signed manifest from the kotatsu-parsers-redo `parsers-bundle` release,
  verifies the ECDSA signature, downloads the dex bundle, checks size + sha256, installs it under
  files/parsers/v<version> and loads it with a PathClassLoader that prefers the downloaded parsers.
- The app loads an installed bundle at start and checks for a newer one in the background; the source list,
  catalog and the About revision follow the bundle in use.
- Version 3.2.0 (versionCode 247).

## v3.1.0 — kotatsu-parsers-redo
- Parser dependency moved from the archived `KotatsuApp:kotatsu-parsers:4d1e521aef` to the maintained
  fork `Kotatsu-Redo:kotatsu-parsers-redo:df7873874d` (JitPack, org.json excluded as before).
- `AppMangaLoaderContext` now supplies the fork's `ParsersBundle` (ParsersBundleImpl) and the new
  `evaluateJs(baseUrl, script, timeout)` signature.
- About screen shows the parser revision / date from the library (`ParsersBundle.revision` / `.version`)
  instead of a hardcoded commit.
- Version 3.1.0 (versionCode 246).

## v3.0.5 — stricter Hide NSFW
- Source level: while "Hide NSFW" is on, adult sources are dropped from the source list and the All-sources
  feed (name / id keywords: hentai, adult, 18+, nsfw, porn, erotica, doujin, milf, xxx, jav, toomics,
  manhwa18, hiperdex, omega, webtoon18, plus kotatsu-parsers ContentType.HENTAI).
- Item level: the filter now also reads tags (MangaDex tags, kotatsu tags, Omega tags) and title markers
  like [18+], (18+), Uncensored.
- MangaDex queries send contentRating[]=safe + suggestive while NSFW is hidden, and add erotica +
  pornographic only when the toggle is off (browse, search and chapter feed).
- Version 3.0.5 (versionCode 245).

## v3.0.4 — Hide NSFW works for every source
- The NSFW filter now also catches titles that carry no adult flag: a word check on the title / synopsis
  (hentai, nsfw, sex, milf, smut, ecchi, yaoi, uncensored, …) hides adult manhwa from Omega and from
  kotatsu-parsers sources without a content rating.
- Version 3.0.4 (versionCode 244).

## v3.0.3 — NSFW toggle on Explore
- Explore header has a one-tap "Hide NSFW" chip: it hides adult titles from the list (same flag as
  Settings → Manga sources → Disable NSFW) and reloads the grid with normal manga/manhwa.
- Version 3.0.3 (versionCode 243).

## v3.0.2 — About screen like Kotatsu
- About screen rebuilt: Version + "Check for updates" (opens releases), "Allow unstable updates" switch,
  "Manga sources" (kotatsu-parsers version + last update) which **updates the sources on tap**
  (parsers, details and page caches dropped, enabled source list re-read), Changelog dialog,
  and link rows (User manual, Source code, Report an issue, Support MangaDost).
- Version 3.0.2 (versionCode 242).

## v3.0.1 — captcha solver on every screen
- Explore / Search / Details also show the "This source requires solving a captcha to continue" dialog on
  403/503/Cloudflare errors (kotatsu-parsers "Status=403, URL=[...]" messages give the URL to solve).
- After the WebView closes the failed load retries automatically; the cached WebView cookies are cleared so the
  fresh cf_clearance is used immediately.
- Version 3.0.1 (versionCode 241).

## v3.0.0 — Kotatsu-style UX
- Explore: endless pagination — next page loads when you scroll within 6 cards of the bottom, duplicates are
  dropped, a bottom spinner shows while loading; page state resets on source / sort / filter change.
  (MangaDex offset, Atsu Typesense page / home offset, Omega page, kotatsu-parsers getList offset.)
- Details: docked bottom action bar with drag handle — Chapters list (bottom sheet), Chapter overview grid
  (dialog), Bookmark toggle (filled/outlined), and a split Read / Incognito button with a dropdown to switch
  mode. Incognito reading does not record history.
- Captcha solver dialog: on HTTP 403/503 or Cloudflare HTML the reader shows "This source requires solving a
  captcha to continue" with Close / Solve; the WebView uses the same User-Agent, JS + DOM storage, shares
  CookieManager cookies with OkHttp, closes itself once cf_clearance is captured (or via Done) and retries.
- Version 3.0.0 (versionCode 240).

## v2.3.9 — kotatsu chapters open instantly
- Kotatsu-style lazy page resolution: for kotatsu-parsers sources the reader now gets the page list
  immediately and each page image URL resolves in the background (4 at a time) into a snapshot list.
  A page shows its spinner until its own URL is ready, so a 30-page gallery chapter opens at once
  instead of waiting for every page HTML first.
- Version 2.3.9 (versionCode 239).

## v2.3.8 — faster kotatsu chapter pages
- Page URLs resolve 16 at a time (was 6) and direct image URLs skip the extra getPageUrl request.
- Resolved page lists are cached for 5 minutes, so reopening a chapter is instant.
- Version 2.3.8 (versionCode 238).

## v2.3.7 — one getDetails per chapter
- Opening a kotatsu-parsers chapter starts four loads at once (pages, chapter, manga, chapters); each of
  them called getDetails() → four identical requests to the site (Cloudflare / rate limits / slow). A mutex
  now makes them share a single getDetails call.
- Version 2.3.7 (versionCode 237).

## v2.3.6 — kotatsu-parsers page loading
- Chapter pages of kotatsu-parsers sources are resolved in parallel (6 at a time) instead of one by one:
  gallery parsers (HentaiFox, NHentai, …) fetch the page HTML for every page, so a 30-page chapter used to
  make 30 sequential requests and sit on "loading" until the 60s guard fired.
- Version 2.3.6 (versionCode 236).

## v2.3.5 — MangaDex covers, full Atsu chapter list
- All MangaDex hosts (api, uploads CDN, *.mangadex.network) now use the app User-Agent without a Referer,
  same as the API fix — the browser-like headers were making the CDN answer with a Cloudflare challenge
  (blank covers).
- Atsu chapter list now de-duplicates by chapter id instead of chapter number, so chapters uploaded by
  several scanlators all show up (the list used to stop at the first one).
- Atsu title fallback also checks `otherNames`.
- Version 2.3.5 (versionCode 235).

## v2.3.4 — Kotatsu-parser speed & reliability
- DNS is now system-first for every host, with DoH only as a fallback and 3s DoH timeouts — the DoH
  round-trips on every new host were what made kotatsu-parsers (non-MangaDex) sources crawl and time out.
- kotatsu-parsers details are built with an absolute `publicUrl` (parsers that fetch from publicUrl work again)
  and `getDetails()` is cached for 2 minutes so the details + chapter list share one request.
- UI load guard raised from 30s to 60s for slow parsers.
- Details chapter error box now offers "Verify in WebView" for kotatsu sources (Cloudflare clearance).
- Version 2.3.4 (versionCode 234).

## v2.3.3 — MangaDex unblocked, Atsu details cover, Omega chapters, speed
- MangaDex API requests now use a plain app User-Agent without a Referer (browser-looking requests to
  api.mangadex.org triggered a Cloudflare HTML challenge) and an HTML response is retried once before erroring.
- Atsu details cover now uses the search-index poster (the same URL the Explore grid loads), with the
  page poster only as fallback.
- Omega chapters: per-page try/catch and a fallback to the chapter list embedded in `/series/{slug}`.
- Speed: DNS answers cached for 5 minutes, WebView cookies read at most once per 30s and no `flush()`
  per response (the homepage was slowed down by a CookieManager round-trip on every request).
- Details chapter list shows the real load error + Retry instead of a forever "No chapters" state.
- Version 2.3.3 (versionCode 233).

## v2.3.2 — one shared OkHttpClient, HTML block guard, WebView verify
- Single shared `AppNetwork.client` (DoH Cloudflare + Google, 30s timeouts, WebView-synced cookie jar,
  Chrome UA + source-matched Referer, atsu.moe image -> cdn.atsu.moe rewrite, MangaDex page/cover 404 fallbacks)
  now used by the API layer, the kotatsu-parsers context and Coil.
- MangaDex HTML block guard: an HTML/Cloudflare page instead of JSON now throws a readable
  "ISP/Network blocked MangaDex ..." error instead of a JSON parse crash.
- New "Verify in WebView" screen (Cloudflare cf_clearance) opened from the reader error screen on 403/503.
- Version 2.3.2 (versionCode 232).

## v2.3.1 — timeouts, Madara AJAX chapters, WebView cookies
- All shared OkHttp clients (API, kotatsu-parsers, Coil) now use 30s connect/read/write timeouts and the
  UI load guard was raised from 15s to 30s ("Timed out after 15s" on slow sources).
- Browser Chrome User-Agent + dynamic Referer (`mangadex.org`, `atsu.moe`, else image host) on the API client too.
- Cookie jar now syncs with the Android WebView `CookieManager` so `cf_clearance` cookies work on Cloudflare sources.
- Madara sources with an empty HTML chapter list fall back to `POST {mangaUrl}/ajax/chapters/`
  (`X-Requested-With: XMLHttpRequest`) and those chapters open directly in the reader.
- Version 2.3.1 (versionCode 231).

## v2.3.0 — adult-source pages, shared cookies, more DoH
- Page images for kotatsu-parsers (HTML) sources now send the chapter page URL as `Referer`
  (`PageReferer`, set by ReaderScreen per chapter) — adult manhwa CDNs that reject the homepage referer work.
- Shared cookie jar (`SimpleCookieJar`) across the API client, the kotatsu-parsers client and Coil,
  so Cloudflare clearance cookies carry over to image requests.
- DNS-over-HTTPS now tries Cloudflare `1.1.1.1` and Google `8.8.8.8` before the system resolver.
- Kotatsu page fallback: when a parser returns no pages, the chapter HTML is scraped for images
  (`data-src`, `data-lazy-src`, `data-cfsrc`, `data-original`, `srcset`, `src`), skipping `data:`/spacer URLs.
- Cover failures log with `Log.e("CoilError", ...)` in `MangaCover`.
- Version 2.3.0 (versionCode 230).

## v2.2.9 — all-source audit fixes
- MangaDex chapters: if `translatedLanguage[]=en` returns no chapters, the feed is retried without the
  language filter so titles without English chapters still list something.
- Atsu chapters: chapter number now falls back to parsing "Chapter N" from the title, and the generic
  chapter label no longer shows a raw id ("Chapter 2VgNt:").
- Details screen keeps the cover URL it was opened with when the details response has no cover
  (`CoverCache`, filled from the list cards).
- Version 2.2.9 (versionCode 229).

## v2.2.8 — cover URLs, MangaDex feed, shared sanitizer
- Shared `sanitizeImageUrl(raw, base)` helper used for kotatsu cover + page URLs, Atsu covers/pages and Omega
  covers/pages (`//host/...` → `https://...`, `/path` → base + path, `atsu.moe` → `cdn.atsu.moe`).
- Dynamic Referer on all image requests: `https://mangadex.org/` for MangaDex CDN hosts, `https://atsu.moe/`
  for Atsu, otherwise the image host itself (hotlink protection).
- MangaDex feed now sends `includeExternalUrl=0&includeEmptyPages=0&includeUnavailable=0&includeFuturePublishAt=0`
  so external / empty / unavailable chapters no longer appear ("Chapter not available").
- Titles fall back to altTitles (kotatsu-parsers and MangaDex) before "Untitled".
- Version 2.2.8 (versionCode 228).

## v2.2.7 — cover images
- kotatsu-parsers covers are normalised: `//host/...` → `https://host/...`, `/path` → `https://{parser.domain}/path`,
  and `atsu.moe` → `cdn.atsu.moe`; blank `coverUrl` falls back to `largeCoverUrl`.
- Atsu covers (built-in source) also point to `cdn.atsu.moe`.
- Coil disk cache moved to `image_cache_v2` so stale failed entries are dropped after the update.
- Failed cover URLs + exceptions are logged with the `MangaDostCover` tag.
- Version 2.2.7 (versionCode 227).

## v2.2.6 — AVIF decode + MangaDex node fallbacks
- AVIF decoder: detection now also matches `ftypmif1` and the `image/avif` mime type; decode uses
  `AvifDecoder.getInfo(...)` + `AvifDecoder.decode(directBuffer, bytes.size, bitmap)` with a direct ByteBuffer
  (the previous call passed a wrong length argument).
- MangaDex pages: a 404 from an at-home node (`*.mangadex.network`) is retried on
  `https://uploads.mangadex.org/data/{hash}/{file}` with the same path.
- MangaDex covers: a 404 on the `.256.jpg` thumbnail is retried with the original file name.
- DNS: MangaDex hosts use the system resolver first (DoH as backup); other hosts use DoH first.
- Version 2.2.6 (versionCode 226).

## v2.2.5 — Atsu CDN migration + MangaDex covers
- Atsu: image requests to `atsu.moe` (HTTP 410 Gone) are rewritten to `cdn.atsu.moe`, with a fallback to the
  original URL when the CDN answers 404/410; `Referer` / `Origin: https://atsu.moe` kept for Atsu hosts.
- MangaDex covers: clean URL build `https://uploads.mangadex.org/covers/{mangaId}/{fileName}.256.jpg`
  (fileName trimmed), fallback to `/cover?manga[]=id` when the cover_art relationship is missing.
- DNS-over-HTTPS now falls back to the system resolver if a DoH lookup fails.
- Failing cover URLs + exceptions are logged (`MangaDost` tag).
- Version 2.2.5 (versionCode 225).

## v2.2.3 — image loading root causes
- AVIF decoder now only claims streams whose header bytes contain `ftypavif` / `ftypavis` (peek, never consumes the
  source) so Coil's built-in `BitmapFactoryDecoder` handles JPEG / PNG / WebP as usual.
- Removed the blanket `Referer` interceptor for non-Atsu hosts (`Referer` / `Origin` only for `atsu` hosts).
- Added DNS-over-HTTPS (Cloudflare `1.1.1.1`) via `okhttp-dnsoverhttps` on the shared OkHttp clients
  (API, Coil images, kotatsu-parsers) to bypass ISP DNS blocks.
- MangaDex chapter feed now requests `contentRating[]=safe&suggestive&erotica` and only skips external chapters
  (fixes "Chapters: None yet").
- Reader error box now shows the exception class, message and image host.
- Version 2.2.3 (versionCode 223).

## v2.2.1 — Atsu image & reader fix
- Resolve `parser.getPageUrl(page)` on `Dispatchers.IO` with a `runCatching` fallback to `page.url`
  so indirect kotatsu-parsers page URLs (e.g. Atsu) become real image URLs.
- Coil's OkHttp client now injects `User-Agent`, `Referer` and `Origin` on every image request
  (`https://atsu.moe/` for Atsu hosts, the image host otherwise).
- `ImageRequest`s for covers and reader pages also carry an explicit `Referer` header.
- Reader pages show a loading spinner while downloading and a **Retry** button when an image fails
  instead of a silent black screen.
- Version 2.2.1 (versionCode 221).

## v2.14
- Coil `Referer` / `User-Agent` interceptor for source images.
- Reader page loading spinner and Retry on error.

## v2.13
- WorkManager background chapter updates (every 6 hours), auto-download, Wi-Fi-only downloads,
  delete-after-reading.

## v2.12
- "Check for new chapters" settings screen (dialogs, log screen) and real chapter check + notification.

## v2.11
- Clickable settings rows, source sorting and incognito dialogs, Manage sources and Sources catalog
  screens, real NSFW filter + incognito history.
