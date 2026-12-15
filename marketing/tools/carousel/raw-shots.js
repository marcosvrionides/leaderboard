// Raw phone screenshots of the demo board for the Instagram carousel.
// Usage: node raw-shots.js <outdir> [dark|light]
const { chromium, devices } = require("playwright");
const fs = require("fs");
const path = require("path");

const OUT = process.argv[2];
const THEME = process.argv[3] === "light" ? "light" : "dark";
const BASE = "http://localhost:3000";
const POOL = `${BASE}/leaderboard/${encodeURIComponent("Thursday Pool Club")}`;
fs.mkdirSync(OUT, { recursive: true });

(async () => {
	const browser = await chromium.launch();
	const ctx = await browser.newContext({ ...devices["iPhone 13"] });
	await ctx.addInitScript((theme) => {
		localStorage.setItem("theme", theme);
		localStorage.setItem("player-name", "Jade");
		localStorage.setItem("lb_favourites", JSON.stringify(["Thursday Pool Club"]));
	}, THEME);
	const page = await ctx.newPage();
	page.on("pageerror", (e) => console.log("PAGE ERROR", e.message));
	const board = async () => {
		await page.goto(POOL);
		await page.locator(".standings-section").waitFor();
		await page.waitForLoadState("networkidle");
		await page.waitForTimeout(600);
	};

	// 1. Main screen, whole page.
	await board();
	await page.screenshot({ path: path.join(OUT, "board-full.png"), fullPage: true });
	const boxes = await page.evaluate(() => {
		const r = (s) => {
			const el = document.querySelector(s);
			if (!el) return null;
			const b = el.getBoundingClientRect();
			return { x: b.x, y: b.y + window.scrollY, w: b.width, h: b.height };
		};
		return {
			header: r(".drill-header"),
			standings: r(".standings-section"),
			matches: r(".matches-section"),
			firstMatch: r(".matches-section .match-card, .matches-section article, .matches-section li"),
			comments: r(".comments"),
		};
	});
	console.log(JSON.stringify(boxes));

	// 2. Add a game.
	await board();
	await page.locator(".fab").click();
	const dlg = page.getByRole("dialog");
	await dlg.waitFor();
	const names = dlg.getByPlaceholder("Name");
	const scores = dlg.getByPlaceholder("0");
	await names.nth(0).fill("Jade");
	await scores.nth(0).fill("3");
	await names.nth(1).fill("Priya");
	await scores.nth(1).fill("2");
	await dlg.getByPlaceholder("e.g. Final of the season").fill("Revenge is sweet");
	await page.waitForTimeout(500);
	await page.screenshot({ path: path.join(OUT, "add-game.png") });

	// 3. Comments on the latest game, scrolled into view.
	await board();
	const first = page.locator(".comments").first();
	await first.scrollIntoViewIfNeeded();
	await page.waitForTimeout(800);
	await page.screenshot({ path: path.join(OUT, "comments-view.png") });

	// 4. Home page.
	await page.goto(BASE);
	await page.waitForLoadState("networkidle");
	await page.waitForTimeout(600);
	await page.screenshot({ path: path.join(OUT, "home-full.png"), fullPage: true });

	await browser.close();
})();
