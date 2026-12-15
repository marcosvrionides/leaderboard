import { matchesToCsv } from "./billing";

const match = (id, timestamp, participants, extra = {}) => ({
	id,
	timestamp,
	participants: participants.map(([playerName, gamesWon]) => ({
		playerName,
		gamesWon,
	})),
	...extra,
});

test("exports one row per player per game, oldest first", () => {
	const csv = matchesToCsv([
		match(2, Date.UTC(2026, 5, 2, 18, 0), [
			["Sam", 1],
			["Alex", 3],
		]),
		match(
			1,
			Date.UTC(2026, 5, 1, 18, 0),
			[
				["Alex", 2],
				["Sam", 0],
			],
			{ season: 2, note: "Final, best of 3" },
		),
	]);
	const lines = csv.trim().split("\r\n");
	expect(lines[0]).toBe("Date,Time,Season,Game,Player,Score,Note");
	expect(lines).toHaveLength(5);
	expect(lines[1]).toMatch(
		/^2026-06-01,\d\d:\d\d,2,1,Alex,2,"Final, best of 3"$/,
	);
	expect(lines[3]).toMatch(/^2026-06-02,\d\d:\d\d,1,2,Sam,1,$/);
});

test("names can't run as spreadsheet formulas", () => {
	const csv = matchesToCsv([
		match(1, 0, [
			['=HYPERLINK("x")', 1],
			['Bob "the cat"', 0],
		]),
	]);
	expect(csv).toContain(`"'=HYPERLINK(""x"")"`);
	expect(csv).toContain(`"Bob ""the cat"""`);
});
