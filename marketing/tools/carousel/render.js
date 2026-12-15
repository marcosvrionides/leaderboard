// Renders carousel.html into one 1080x1350 PNG per slide, plus a preview strip.
// Usage: node render.js <outdir> [dark|light] [debug]
const { chromium } = require("playwright");
const fs = require("fs");
const path = require("path");

const OUT = process.argv[2];
const THEME = process.argv[3] === "light" ? "light" : "dark";
const DEBUG = process.argv.includes("debug");
fs.mkdirSync(OUT, { recursive: true });

(async () => {
	const browser = await chromium.launch();
	const page = await browser.newPage({ viewport: { width: 1080, height: 1350 }, deviceScaleFactor: 1 });
	page.on("pageerror", (e) => console.log("PAGE ERROR", e.message));
	page.on("requestfailed", (r) => console.log("FAILED", r.url()));
	await page.goto("file://" + path.join(__dirname, "carousel.html") + "?theme=" + THEME);
	await page.waitForSelector("body[data-ready='1']");
	if (DEBUG) await page.evaluate(() => document.body.classList.add("debug"));
	const n = await page.evaluate(() => document.querySelectorAll(".card").length);
	console.log(JSON.stringify(await page.evaluate(() => window.geometry())));
	const sizes = await page.evaluate(() => [...document.querySelectorAll(".cap")].map((c) => {
		const b = c.getBoundingClientRect();
		return { h2: c.querySelector("h2").style.fontSize || "100px", bottom: Math.round(b.bottom), right: Math.round(b.left + c.querySelector("h2").scrollWidth) };
	}));
	console.log(JSON.stringify(sizes));
	await page.setViewportSize({ width: 1080 * n, height: 1350 });
	await page.waitForTimeout(300);
	await page.screenshot({ path: path.join(OUT, "panorama.png") });
	for (let i = 0; i < n; i++) {
		await page.screenshot({ path: path.join(OUT, `slide-${i + 1}.png`), clip: { x: i * 1080, y: 0, width: 1080, height: 1350 } });
	}
	await browser.close();
	console.log("rendered", n);
})();
