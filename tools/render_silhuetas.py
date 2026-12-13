import asyncio, glob
from playwright.async_api import async_playwright
async def main():
    async with async_playwright() as p:
        b = await p.chromium.launch(); pg = await b.new_page(viewport={'width':2000,'height':840})
        for f in sorted(glob.glob('*.svg')):
            await pg.goto('file:///home/claude/silhuetas/'+f)
            await pg.screenshot(path=f.replace('.svg','.png'), omit_background=True)
        await b.close()
asyncio.run(main())
