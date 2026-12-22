"""Render the README cover and section banners from docs/brand.html.

Usage: python docs/render.py      (needs: pip install playwright && playwright install chromium)
Writes images/cover.png (1280x640) and images/banners/NN-name.png (1280x150), at 2x for sharp text.
"""
import asyncio
import pathlib
from urllib.parse import urlencode

from playwright.async_api import async_playwright

ROOT = pathlib.Path(__file__).resolve().parent.parent
BRAND = (ROOT / "docs" / "brand.html").as_uri()
MINT, BLUE, AMBER = "#4fe3c1", "#6f9bff", "#f2b34a"

BANNERS = [
    ("01", "what-it-is", "What It Is", "a course and the app it ships", "overview", MINT),
    ("02", "see-it-live", "See It Live", "real screenshots, phone to desktop", "demo", BLUE),
    ("03", "how-it-works", "How It Works", "content to api to browser", "architecture", MINT),
    ("04", "curriculum", "The Curriculum", "26 parts in pipeline order", "roadmap", AMBER),
    ("05", "getting-started", "Getting Started", "run it in two minutes", "quickstart", MINT),
    ("06", "production-choices", "Production Choices", "why it is built this way", "design", BLUE),
    ("07", "troubleshooting", "Troubleshooting", "errors we really hit", "debug", AMBER),
    ("08", "faq", "FAQ", "cost, tools, pace", "questions", BLUE),
    ("09", "series", "Video, Article and Series", "watch, read, follow along", "series", MINT),
]


async def main() -> None:
    (ROOT / "images" / "banners").mkdir(parents=True, exist_ok=True)
    async with async_playwright() as p:
        browser = await p.chromium.launch()
        page = await browser.new_page(viewport={"width": 1280, "height": 640}, device_scale_factor=2)
        await page.goto(BRAND, wait_until="networkidle")
        await page.wait_for_timeout(600)
        await page.locator("#cover").screenshot(path=str(ROOT / "images" / "cover.png"))

        for num, name, title, sub, tag, colour in BANNERS:
            query = urlencode({"mode": "banner", "n": num, "t": title, "s": sub, "tag": tag, "c": colour,
                               "total": len(BANNERS)})
            await page.set_viewport_size({"width": 1280, "height": 150})
            await page.goto(f"{BRAND}?{query}", wait_until="networkidle")
            await page.wait_for_timeout(300)
            await page.locator("#banner").screenshot(path=str(ROOT / "images" / "banners" / f"{num}-{name}.png"))
        await browser.close()
    print("rendered cover and", len(BANNERS), "banners")


if __name__ == "__main__":
    asyncio.run(main())
