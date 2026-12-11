import {
	computePlayerProfile,
	computeStandings,
	computeTrends,
	headToHead,
	playerResult,
	getMatchWinnerNames,
	normaliseMatches,
	playerKey,
	plural,
	scoreText,
	timeAgo,
} from "./stats";

const match = (id, timestamp, scores) => ({
	id,
	timestamp,
	participants: Object.entries(scores).map(([playerName, gamesWon]) => ({
		playerName,
		gamesWon,
	})),
});

test("playerKey ignores capitals and spacing", () => {
	expect(playerKey("  Marcos  V ")).toBe("marcos v");
	expect(playerKey("marcos v")).toBe(playerKey("MARCOS   V"));
});

test("normaliseMatches merges spellings into the most used one", () => {
	const matches = normaliseMatches([
		match(1, 100, { Marcos: 3, Sam: 1 }),
		match(2, 200, { "marcos ": 3, sam: 1 }),
		match(3, 300, { Marcos: 2, Sam: 3 }),
	]);
	const names = new Set(
		matches.flatMap((m) => m.participants.map((p) => p.playerName)),
	);
	expect([...names].sort()).toEqual(["Marcos", "Sam"]);
});

test("normaliseMatches breaks ties with the most recent spelling", () => {
	const matches = normaliseMatches([
		match(1, 100, { jo: 3, Sam: 1 }),
		match(2, 200, { Jo: 3, Sam: 1 }),
	]);
	expect(matches[0].participants[0].playerName).toBe("Jo");
});

test("normaliseMatches doesn't modify its input", () => {
	const input = [match(1, 100, { "sam ": 3, Sam: 1 })];
	normaliseMatches(input);
	expect(input[0].participants[0].playerName).toBe("sam ");
});

test("standings treat differently-typed names as one player", () => {
	const { rankings } = computeStandings(
		normaliseMatches([
			match(1, 100, { Marcos: 3, Sam: 1 }),
			match(2, 200, { marcos: 3, Sam: 1 }),
			match(3, 300, { Marcos: 3, Sam: 1 }),
		]),
	);
	expect(rankings).toHaveLength(2);
	expect(rankings[0]).toMatchObject({
		player: "Marcos",
		matchWins: 3,
		played: 3,
	});
});

// Same scenario as RANKING_SCENARIO in the backend's EloTests: A beats B
// narrowly twice, C thrashes D once.
const rankingScenario = [
	match(1, 1, { A: 5, B: 4 }),
	match(2, 2, { A: 5, B: 4 }),
	match(3, 3, { C: 7, D: 0 }),
];
const order = (rankBy) =>
	computeStandings(rankingScenario, rankBy).rankings.map((r) => r.player);

test("standings are ranked by Elo by default", () => {
	expect(order()).toEqual(order("elo"));
	expect(order("elo")[0]).toBe("A");
});

test("standings can be ranked by matches won (games won break ties)", () => {
	expect(order("matchWins")).toEqual(["A", "C", "B", "D"]);
});

test("standings can be ranked by games won", () => {
	expect(order("gameWins")).toEqual(["A", "B", "C", "D"]);
});

test("an unknown ranking falls back to Elo", () => {
	expect(order("height")).toEqual(order("elo"));
});

test("scoreText describes the ranked measure", () => {
	const row = { elo: 1043.4, matchWins: 1, gameWins: 12 };
	expect(scoreText("elo", row)).toBe("1043 Elo");
	expect(scoreText("matchWins", row)).toBe("1 win");
	expect(scoreText("gameWins", row)).toBe("12 games");
});

test("weekly movement compares like with like", () => {
	const now = 10 * 24 * 60 * 60 * 1000;
	const old = now - 8 * 24 * 60 * 60 * 1000;
	const matches = [
		match(1, old, { A: 1, B: 0 }),
		match(2, old + 1, { B: 9, C: 8 }),
	];
	const { rankings } = computeStandings(matches, "gameWins");
	const trends = computeTrends(matches, rankings, now, "gameWins");
	// Nothing was played this week, so nobody moved.
	rankings.forEach((r) =>
		expect(trends.get(r.player).movement).toEqual({ change: 0 }),
	);
});

test("match winner needs an outright top score", () => {
	expect(
		getMatchWinnerNames(match(1, 1, { A: 3, B: 1 }).participants),
	).toEqual(["A"]);
	expect(
		getMatchWinnerNames(match(1, 1, { A: 2, B: 2 }).participants),
	).toEqual([]);
});

test("plural", () => {
	expect(plural(1, "match", "matches")).toBe("1 match");
	expect(plural(0, "match", "matches")).toBe("0 matches");
	expect(plural(3, "game")).toBe("3 games");
});

describe("player profile", () => {
	const matches = [
		match(1, 100, { Alice: 3, Bob: 1 }),
		match(2, 200, { Alice: 3, Bob: 0 }),
		match(3, 300, { Alice: 2, Bob: 2 }),
		match(4, 400, { Bob: 3, Alice: 1, Cat: 0 }),
		match(5, 500, { Alice: 3, Cat: 1 }),
		match(6, 600, { Alice: 3, Cat: 2 }),
	];
	const { elo } = computeStandings(matches);
	const profile = computePlayerProfile(matches, "Alice", elo);

	test("counts results", () => {
		expect(profile).toMatchObject({
			played: 6,
			wins: 4,
			draws: 1,
			losses: 1,
		});
		expect(profile.winRate).toBeCloseTo(4 / 6);
	});

	test("form is the last five results, oldest first", () => {
		expect(profile.form).toEqual(["W", "D", "L", "W", "W"]);
	});

	test("streaks", () => {
		expect(profile.streak).toEqual({ result: "W", count: 2 });
		expect(profile.longestWinStreak).toBe(2);
	});

	test("rating history and peak", () => {
		expect(profile.history).toHaveLength(6);
		expect(profile.peakRating).toBeGreaterThanOrEqual(profile.rating);
		expect(profile.matches[0].id).toBe(6);
	});

	test("head-to-head counts every match both played, including 3-player ones", () => {
		const bob = profile.rivals.find((r) => r.opponent === "Bob");
		expect(bob).toMatchObject({ played: 4, wins: 2, draws: 1, losses: 1 });
		// In match 4 Alice (1) beat Cat (0) head-to-head even though Bob won.
		expect(headToHead(matches, "Alice", "Cat")).toMatchObject({
			wins: 3,
			losses: 0,
		});
	});

	test("unknown player has no profile", () => {
		expect(computePlayerProfile(matches, "Zed", elo)).toBeNull();
	});
});

test("playerResult", () => {
	const m = match(1, 1, { A: 3, B: 3, C: 1 });
	expect(playerResult(m, "A")).toBe("D");
	expect(playerResult(m, "C")).toBe("L");
	expect(playerResult(match(1, 1, { A: 3, B: 1 }), "A")).toBe("W");
});

describe("standings trends", () => {
	const DAY = 24 * 60 * 60 * 1000;
	const now = 100 * DAY;
	const matches = [
		match(1, now - 20 * DAY, { Alice: 3, Bob: 0 }),
		match(2, now - 19 * DAY, { Alice: 3, Bob: 1 }),
		match(3, now - 2 * DAY, { Bob: 3, Alice: 0 }),
		match(4, now - 1 * DAY, { Bob: 3, Alice: 1 }),
		match(5, now - 1 * DAY, { Bob: 3, Cat: 1 }),
		match(6, now, { Bob: 3, Cat: 2 }),
	];
	const { rankings } = computeStandings(matches);
	const trends = computeTrends(matches, rankings, now);

	test("movement compares with the standings a week ago", () => {
		expect(rankings.map((r) => r.player)).toEqual(["Bob", "Alice", "Cat"]);
		expect(trends.get("Bob").movement).toEqual({ change: 1 });
		expect(trends.get("Alice").movement).toEqual({ change: -1 });
		expect(trends.get("Cat").movement).toEqual({ isNew: true });
	});

	test("form and streak", () => {
		expect(trends.get("Bob").form).toEqual(["L", "W", "W", "W", "W"]);
		expect(trends.get("Bob").streak).toEqual({ result: "W", count: 4 });
		expect(trends.get("Alice").streak).toEqual({ result: "L", count: 2 });
	});

	test("no movement when the board is less than a week old", () => {
		const recent = [match(1, now - DAY, { A: 3, B: 1 })];
		const t = computeTrends(recent, computeStandings(recent).rankings, now);
		expect(t.get("A").movement).toBeNull();
	});
});

test("timeAgo", () => {
	const now = new Date(2026, 10, 25, 15, 0).getTime();
	const at = (d, h = 12) => new Date(2026, 10, 25 - d, h, 0).getTime();
	expect(timeAgo(at(0, 9), now)).toBe("today");
	expect(timeAgo(at(1, 23), now)).toBe("yesterday");
	expect(timeAgo(at(3), now)).toBe("3 days ago");
	expect(timeAgo(at(8), now)).toBe("1 week ago");
	expect(timeAgo(at(20), now)).toBe("2 weeks ago");
	expect(timeAgo(at(65), now)).toBe("2 months ago");
});
