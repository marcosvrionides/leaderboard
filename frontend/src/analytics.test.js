import { actionFor, sourceOf } from "./analytics";
import { countryLabel, formatDuration, pageLabel } from "./Stats/labels";

beforeEach(() => {
	jest.resetModules();
	jest.useFakeTimers();
	localStorage.clear();
	global.fetch = jest.fn(() => Promise.resolve({ ok: true }));
});
afterEach(() => jest.useRealTimers());

const reports = () =>
	global.fetch.mock.calls.map(([, options]) => JSON.parse(options.body));

test("names the action behind an API call, and ignores the rest", () => {
	expect(actionFor("POST", "/api/matches")).toBe("match-added");
	expect(actionFor("POST", "/api/matches/4/comments")).toBe("comment-added");
	expect(actionFor("DELETE", "/api/matches/4")).toBe("match-deleted");
	expect(
		actionFor("POST", "/api/leaderboards/A/tournaments/1/rounds/1/slots/0"),
	).toBe("tournament-result-added");
	expect(actionFor("GET", "/api/matches/leaderboard/A")).toBeUndefined();
});

test("works out where a visitor came from", () => {
	const source = (referrer) => sourceOf(referrer, "me.app", "api.me.app");
	expect(source("https://www.google.com/")).toBe("google.com");
	expect(source("https://api.me.app/share/Pool")).toBe("share-link");
	expect(source("https://me.app/share/Pool")).toBe("share-link");
	expect(source("https://me.app/")).toBeNull();
	expect(source("")).toBeNull();
});

test("records nothing until started", () => {
	const analytics = require("./analytics");
	analytics.trackPage("/");
	analytics.trackAction("searched");
	jest.advanceTimersByTime(60000);
	expect(global.fetch).not.toHaveBeenCalled();
});

test("reports pages, actions and active time, but not the dashboard", () => {
	const analytics = require("./analytics");
	analytics.startAnalytics();
	analytics.trackPage("/stats");
	jest.advanceTimersByTime(30000);
	expect(global.fetch).not.toHaveBeenCalled();

	analytics.trackPage("/leaderboard/Pool");
	analytics.trackApiCall("POST", "/api/matches");
	// Left untouched for an hour: only the first two minutes count.
	jest.advanceTimersByTime(60 * 60 * 1000);
	const sent = reports();
	expect(sent.flatMap((r) => r.events)).toEqual([
		{ name: "page-view", path: "/leaderboard/Pool" },
		{ name: "match-added", path: "/leaderboard/Pool" },
	]);
	const seconds = sent.reduce((sum, r) => sum + r.activeSeconds, 0);
	expect(seconds).toBeLessThanOrEqual(120);
	expect(seconds).toBeGreaterThan(60);
	expect(new Set(sent.map((r) => r.visitId)).size).toBe(1);

	// Coming back after that long is a new visit by the same device.
	window.dispatchEvent(new Event("pointerdown"));
	jest.advanceTimersByTime(20000);
	const latest = reports().at(-1);
	expect(latest.visitId).not.toBe(sent[0].visitId);
	expect(latest.visitorId).toBe(sent[0].visitorId);
	expect(latest.events).toEqual([
		{ name: "page-view", path: "/leaderboard/Pool" },
	]);
});

test("describes pages, countries and durations", () => {
	expect(pageLabel("/")).toBe("Home page");
	expect(pageLabel("/leaderboard/Office%20Pool/player/Ana%2FB")).toBe(
		"Office Pool › Ana/B",
	);
	expect(pageLabel("/leaderboard/%E0%A4%A")).toBe("%E0%A4%A");
	expect(countryLabel(null)).toBe("Unknown");
	expect(formatDuration(59)).toBe("59s");
	expect(formatDuration(3700)).toBe("1h 1m");
});
