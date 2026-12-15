// Renders every frame in media-src/media.html to PNG. Usage: node render-media.js <outdir> [only-prefix]
const { chromium } = require("playwright");
const fs = require("fs");
const path = require("path");
const OUT = process.argv[2];
const ONLY = process.argv[3] || "";
const SRC = "file://" + path.join(__dirname, "media-src", "media.html");
fs.mkdirSync(OUT, { recursive: true });
(async () => {
	const browser = await chromium.launch();
	const probe = await browser.newPage();
	await probe.goto(`${SRC}?frame=__list`);
	const frames = JSON.parse(await probe.title());
	await probe.close();
	for (const [id, [w, h]] of Object.entries(frames)) {
		if (!id.startsWith(ONLY)) continue;
		const page = await browser.newPage({ viewport: { width: w, height: h }, deviceScaleFactor: 1 });
		page.on("pageerror", (e) => console.log(id, "ERROR", e.message));
		page.on("requestfailed", (r) => console.log(id, "MISSING", r.url()));
		await page.goto(`${SRC}?frame=${id}`);
		await page.evaluate(() => document.fonts.ready);
		await page.evaluate(() => Promise.all([...document.images].map((i) => (i.complete ? null : new Promise((r) => (i.onload = i.onerror = r))))));
		await page.waitForTimeout(150);
		await page.screenshot({ path: path.join(OUT, `${id}.png`), omitBackground: id.startsWith("vid-") });
		await page.close();
		console.log("rendered", id, `${w}x${h}`);
	}
	await browser.close();
})();
