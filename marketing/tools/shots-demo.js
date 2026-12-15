// App screenshots of the demo boards for the marketing media.
// Usage: node shots-demo.js <outdir> [pro]
const { chromium, devices } = require("playwright");
const fs = require("fs");
const path = require("path");

const OUT = process.argv[2];
const PRO = process.argv[3] === "pro";
const BASE = "http://localhost:3000";
const POOL = `${BASE}/leaderboard/${encodeURIComponent("Thursday Pool Club")}`;
fs.mkdirSync(OUT, { recursive: true });

const ctxFor = async (browser, kind, theme = "dark") => {
	const opts =
		kind === "phone"
			? { ...devices["iPhone 13"] }
			: kind === "tv"
				? { viewport: { width: 1920, height: 1080 }, deviceScaleFactor: 1 }
				: { viewport: { width: 1440, height: 900 }, deviceScaleFactor: 2 };
	const ctx = await browser.newContext(opts);
	await ctx.addInitScript((t) => {
		localStorage.setItem("theme", t);
		localStorage.setItem("player-name", "Jade");
		localStorage.setItem("lb_favourites", JSON.stringify(["Thursday Pool Club"]));
	}, theme);
	return ctx;
};

const settle = (page) => page.waitForTimeout(700);

(async () => {
	const browser = await chromium.launch();
	const shoot = async (name, kind, theme, fn) => {
		const ctx = await ctxFor(browser, kind, theme);
		const page = await ctx.newPage();
		page.on("pageerror", (e) => console.log(name, "PAGE ERROR", e.message));
		await fn(page);
		await settle(page);
		await page.screenshot({ path: path.join(OUT, `${name}.png`) });
		await ctx.close();
		console.log("shot", name);
	};
	const board = async (page, url = POOL) => {
		await page.goto(url);
		await page.locator(".standings-section").waitFor();
		await page.waitForLoadState("networkidle");
	};

	if (!PRO) {
		await shoot("phone-standings", "phone", "dark", (p) => board(p));
		await shoot("phone-standings-light", "phone", "light", (p) => board(p));
		await shoot("phone-feed", "phone", "dark", async (p) => {
			await board(p);
			await p.locator(".matches-section").scrollIntoViewIfNeeded();
			await p.evaluate(() => {
				const el = document.querySelector(".matches-section");
				const head = document.querySelector(".drill-header").offsetHeight;
				window.scrollTo(0, el.getBoundingClientRect().top + window.scrollY - head - 12);
			});
			await p.locator(".matches-section img").first().waitFor();
			await p.waitForLoadState("networkidle");
		});
		await shoot("phone-predictor", "phone", "dark", async (p) => {
			await board(p);
			await p.evaluate(() => {
				const el = document.querySelector(".predictor-section");
				const head = document.querySelector(".drill-header").offsetHeight;
				window.scrollTo(0, el.getBoundingClientRect().top + window.scrollY - head - 12);
			});
		});
		await shoot("phone-add-game", "phone", "dark", async (p) => {
			await board(p);
			await p.locator(".fab").click();
			const dlg = p.getByRole("dialog");
			await dlg.waitFor();
			const names = dlg.getByPlaceholder("Name");
			const scores = dlg.getByPlaceholder("0");
			await names.nth(0).fill("Jade");
			await scores.nth(0).fill("3");
			await names.nth(1).fill("Priya");
			await scores.nth(1).fill("2");
			await dlg.getByPlaceholder("e.g. Final of the season").fill("Revenge is sweet");
			await dlg.waitFor();
		});
		await shoot("phone-profile", "phone", "dark", async (p) => {
			await p.goto(`${POOL}/player/Priya`);
			await p.waitForLoadState("networkidle");
		});
		await shoot("phone-home", "phone", "dark", async (p) => {
			await p.goto(BASE);
			await p.waitForLoadState("networkidle");
		});
		await shoot("phone-tournament", "phone", "dark", async (p) => {
			await board(p);
			await p.locator(".tournament-list a, .tournament-list button, a[href*='tournament']").first().click();
			await p.waitForLoadState("networkidle");
		});
		await shoot("desktop-board", "desktop", "dark", (p) => board(p));
		await shoot("desktop-board-light", "desktop", "light", (p) => board(p));
		await shoot("desktop-home", "desktop", "dark", async (p) => {
			await p.goto(BASE);
			await p.waitForLoadState("networkidle");
		});
		await shoot("tv", "tv", "dark", async (p) => {
			await p.goto(`${POOL}/tv`);
			await p.locator(".tv-row").first().waitFor();
			await p.mouse.move(5, 5);
			await p.waitForTimeout(3600);
		});
		await shoot("tv-office", "tv", "dark", async (p) => {
			await p.goto(`${BASE}/leaderboard/${encodeURIComponent("Office Table Tennis")}/tv`);
			await p.locator(".tv-row").first().waitFor();
			await p.waitForTimeout(3600);
		});
	} else {
		await shoot("pro-phone-board", "phone", "dark", (p) => board(p));
		await shoot("pro-phone-board-light", "phone", "light", (p) => board(p));
		await shoot("pro-tv", "tv", "dark", async (p) => {
			await p.goto(`${POOL}/tv`);
			await p.locator(".tv-qr img").waitFor();
			await p.waitForTimeout(3600);
		});
		await shoot("pro-phone-upgrade", "phone", "dark", async (p) => {
			await board(p, `${BASE}/leaderboard/${encodeURIComponent("Darts Night")}`);
			await p.getByRole("button", { name: "Manage" }).click();
			await p.getByText("Upgrade to Pro").click();
			await p.getByRole("dialog", { name: "Leaderboards Pro" }).waitFor();
		});
	}
	await browser.close();
})();
