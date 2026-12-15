// Records a phone-sized walkthrough of the demo board for the promo video.
// Writes video-raw/<name>.webm and prints the time (s) each step starts.
const { chromium, devices } = require("playwright");
const fs = require("fs");
const path = require("path");

const BASE = "http://localhost:3000";
const POOL = `${BASE}/leaderboard/${encodeURIComponent("Thursday Pool Club")}`;
const OUT = path.join(__dirname, "video-raw");
fs.rmSync(OUT, { recursive: true, force: true });
fs.mkdirSync(OUT);

// A soft circle wherever the "finger" taps, so viewers can follow along.
const TAPS = () => {
	const style = document.createElement("style");
	style.textContent = `.tap-dot{position:fixed;width:46px;height:46px;margin:-23px 0 0 -23px;border-radius:50%;
		background:rgba(255,255,255,0.35);border:2px solid rgba(255,255,255,0.8);pointer-events:none;z-index:99999;
		animation:tapdot .55s ease-out forwards}@keyframes tapdot{from{transform:scale(.6);opacity:1}to{transform:scale(1.4);opacity:0}}`;
	document.addEventListener("DOMContentLoaded", () => document.head.appendChild(style));
	document.addEventListener("pointerdown", (e) => {
		const d = document.createElement("div");
		d.className = "tap-dot";
		d.style.left = e.clientX + "px";
		d.style.top = e.clientY + "px";
		document.body.appendChild(d);
		setTimeout(() => d.remove(), 600);
	}, true);
};

(async () => {
	const browser = await chromium.launch({ args: ["--force-device-scale-factor=3"] });
	const device = devices["iPhone 13"];
	const ctx = await browser.newContext({ ...device });
	await ctx.addInitScript(() => {
		localStorage.setItem("theme", "dark");
		localStorage.setItem("player-name", "Jade");
	});
	await ctx.addInitScript(TAPS);
	const page = await ctx.newPage();
	// Capture full-resolution frames with the DevTools screencast.
	const cdp = await ctx.newCDPSession(page);
	const frames = [];
	cdp.on("Page.screencastFrame", ({ data, metadata, sessionId }) => {
		const file = path.join(OUT, `frame-${String(frames.length).padStart(5, "0")}.jpg`);
		fs.writeFileSync(file, Buffer.from(data, "base64"));
		frames.push({ file, t: metadata.timestamp });
		cdp.send("Page.screencastFrameAck", { sessionId }).catch(() => {});
	});
	const t0 = Date.now();
	const marks = {};
	const mark = (name) => (marks[name] = (Date.now() - t0) / 1000);
	const wait = (ms) => page.waitForTimeout(ms);
	const smoothScroll = (y) => page.evaluate((top) => window.scrollTo({ top, behavior: "smooth" }), y);

	await page.goto(POOL);
	await page.locator(".standings-section").waitFor();
	await page.waitForLoadState("networkidle");
	await wait(300);
	await cdp.send("Page.startScreencast", { format: "jpeg", quality: 92, maxWidth: 1170, maxHeight: 1992 });
	const start = Date.now();
	mark("standings");
	await wait(2600);

	mark("add");
	await page.locator(".fab").click();
	const dlg = page.getByRole("dialog");
	await dlg.waitFor();
	await wait(500);
	const names = dlg.getByPlaceholder("Name");
	const scores = dlg.getByPlaceholder("0");
	await names.nth(0).click();
	await page.keyboard.type("Jade", { delay: 110 });
	await scores.nth(0).click();
	await page.keyboard.type("3", { delay: 110 });
	await names.nth(1).click();
	await page.keyboard.type("Tom", { delay: 110 });
	await scores.nth(1).click();
	await page.keyboard.type("1", { delay: 110 });
	await dlg.getByPlaceholder("e.g. Final of the season").click();
	await page.keyboard.type("Revenge is sweet", { delay: 60 });
	await dlg.getByPlaceholder("Enter the leaderboard password").fill("demo-pass-1234");
	await wait(400);
	mark("save");
	await dlg.getByRole("button", { name: "Save Game" }).click();
	await dlg.waitFor({ state: "detached" });
	mark("updated");
	await wait(3000);

	mark("feed");
	const feedTop = await page.evaluate(() => {
		const el = document.querySelectorAll(".match-card, .matches-list > *")[1];
		const head = document.querySelector(".drill-header").offsetHeight;
		return el.getBoundingClientRect().top + window.scrollY - head - 10;
	});
	await smoothScroll(feedTop);
	await wait(1800);
	mark("swipe");
	await page.evaluate(() => {
		const track = document.querySelector(".carousel-track");
		track.scrollBy({ left: track.clientWidth, behavior: "smooth" });
	});
	await wait(1600);
	await page.locator(".reaction-bar .reaction").first().click();
	await wait(1600);
	mark("end");
	await cdp.send("Page.stopScreencast");
	const endT = frames[frames.length - 1].t + 0.5;
	// ffmpeg concat list: each frame shown until the next one arrived.
	const list = frames.map((f, i) => `file '${f.file}'\nduration ${((frames[i + 1]?.t ?? endT) - f.t).toFixed(4)}`);
	list.push(`file '${frames[frames.length - 1].file}'`);
	fs.writeFileSync(path.join(OUT, "frames.txt"), list.join("\n") + "\n");
	for (const k of Object.keys(marks)) marks[k] = +(marks[k] - (start - t0) / 1000).toFixed(2);
	marks.firstFrameT = frames[0].t;
	marks.frames = frames.length;
	await ctx.close();
	fs.writeFileSync(path.join(OUT, "marks.json"), JSON.stringify(marks, null, 2));
	console.log(marks);
	await browser.close();
})();
