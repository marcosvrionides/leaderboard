// The latest game on the demo board with its photo loaded and all comments open.
// Usage: node raw-comments.js <outdir> [dark|light]
const { chromium, devices } = require("playwright");
const path = require("path");

const OUT = process.argv[2];
const THEME = process.argv[3] === "light" ? "light" : "dark";
const POOL = `http://localhost:3000/leaderboard/${encodeURIComponent("Thursday Pool Club")}`;

(async () => {
	const browser = await chromium.launch();
	const ctx = await browser.newContext({ ...devices["iPhone 13"] });
	await ctx.addInitScript((theme) => {
		localStorage.setItem("theme", theme);
		localStorage.setItem("player-name", "Jade");
	}, THEME);
	const page = await ctx.newPage();
	await page.goto(POOL);
	await page.locator(".standings-section").waitFor();
	await page.waitForLoadState("networkidle");
	const more = page.locator(".comments-more").first();
	await more.scrollIntoViewIfNeeded();
	await more.click();
	await page.waitForTimeout(400);
	const card = page.locator(".matches-section .comments").first().locator("xpath=ancestor::*[contains(@class,'match')][1]");
	await card.scrollIntoViewIfNeeded();
	await page.locator(".matches-section img").first().waitFor();
	await page.waitForLoadState("networkidle");
	await page.waitForTimeout(800);
	const box = await card.boundingBox();
	const scrollY = await page.evaluate(() => window.scrollY);
	console.log(JSON.stringify({ ...box, scrollY }));
	await page.screenshot({ path: path.join(OUT, "comments-full.png"), fullPage: true });
	await browser.close();
})();
