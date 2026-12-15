// Seeds an empty local backend with fictional demo boards for marketing
// screenshots. Usage: node demo-seed.js [api]
const fs = require("fs");
const path = require("path");
const API = process.argv[2] || "http://localhost:8080";
const PW = "demo-pass-1234";
const HOUR = 3600000;
const DAY = 24 * HOUR;
const NOW = Date.now();

let state = 2026;
const rand = () => {
	state = (state * 1103515245 + 12345) % 2147483648;
	return state / 2147483648;
};
const pick = (arr) => arr[Math.floor(rand() * arr.length)];

const req = async (method, p, { body, raw, type, headers = {} } = {}) => {
	const res = await fetch(API + p, {
		method,
		headers: {
			...(body ? { "Content-Type": "application/json" } : {}),
			...(raw ? { "Content-Type": type } : {}),
			"X-Leaderboard-Password": PW,
			...headers,
		},
		body: raw || (body ? JSON.stringify(body) : undefined),
	});
	const text = await res.text();
	if (!res.ok) throw new Error(`${method} ${p} -> ${res.status} ${text}`);
	return text ? JSON.parse(text) : null;
};
const seg = encodeURIComponent;

const board = (name) => req("POST", "/api/leaderboards", { body: { name, password: PW } });
const match = (b, timestamp, scores, note) =>
	req("POST", "/api/matches", {
		body: {
			participants: Object.entries(scores).map(([playerName, gamesWon]) => ({ playerName, gamesWon })),
			note: note || null,
			timestamp,
			leaderboard: { name: b },
		},
	});
const photo = (matchId, file) =>
	req("POST", `/api/matches/${matchId}/photos`, {
		raw: fs.readFileSync(path.join(__dirname, "demo-photos", file)),
		type: "image/jpeg",
	});
const comment = (matchId, author, body) => req("POST", `/api/matches/${matchId}/comments`, { body: { author, body } });
const react = async (matchId, emoji, count) => {
	for (let i = 0; i < count; i++) {
		await req("POST", `/api/matches/${matchId}/reactions`, {
			body: { emoji },
			headers: { "X-Device-Id": `demo-device-${emoji.codePointAt(0)}-${i}` },
		});
	}
};

const race = (skills, a, b, firstTo) => {
	let sa = 0;
	let sb = 0;
	const pa = skills[a] / (skills[a] + skills[b]);
	while (sa < firstTo && sb < firstTo) {
		if (rand() < pa) sa++;
		else sb++;
	}
	return { [a]: sa, [b]: sb };
};

// Evening times, spread over the given days (oldest first).
const schedule = (count, fromDaysAgo, toDaysAgo, hours = [18, 22]) => {
	const out = [];
	for (let i = 0; i < count; i++) {
		const daysAgo = fromDaysAgo - ((fromDaysAgo - toDaysAgo) * i) / Math.max(1, count - 1);
		const day = NOW - daysAgo * DAY;
		const d = new Date(day);
		d.setHours(hours[0] + Math.floor(rand() * (hours[1] - hours[0])), Math.floor(rand() * 60), 0, 0);
		out.push(Math.min(d.getTime(), NOW - HOUR));
	}
	return out;
};

const pair = (players) => {
	const a = pick(players);
	let b = pick(players);
	while (b === a) b = pick(players);
	return [a, b];
};

(async () => {
	// ── Thursday Pool Club: the hero board ──────────────────────────────
	const POOL = "Thursday Pool Club";
	await board(POOL);
	const poolSkills = { Priya: 1.5, Marcus: 1.35, Jade: 1.25, Tom: 1.0, Aisha: 1.1, Dev: 0.9, Callum: 0.8, Niamh: 1.0 };
	const poolPlayers = Object.keys(poolSkills);
	for (const ts of schedule(34, 84, 36)) {
		const [a, b] = pair(poolPlayers);
		await match(POOL, ts, race({ ...poolSkills, Marcus: 1.6 }, a, b, 3));
	}
	await req("POST", `/api/leaderboards/${seg(POOL)}/seasons`, { body: {} });
	const poolIds = [];
	const poolTimes = schedule(30, 30, 0.2);
	for (let i = 0; i < poolTimes.length; i++) {
		const [a, b] = pair(poolPlayers);
		const notes = { 22: "Won it on the black 🎱", 27: "Best game of the night" };
		const m = await match(POOL, poolTimes[i], race(poolSkills, a, b, 3), notes[i]);
		poolIds.push(m.id);
	}
	// Make the latest game a Priya win for her streak.
	const last = await match(POOL, NOW - 40 * 60000, { Priya: 3, Jade: 2 }, "What a finish");
	await photo(last.id, "pool-table.jpg");
	await photo(last.id, "trophy.jpg");
	await comment(last.id, "Jade", "So close. Rematch next Thursday?");
	await comment(last.id, "Priya", "Any time 😄");
	await comment(last.id, "Marcus", "Clearance of the season 😮");
	await react(last.id, "🔥", 6);
	await react(last.id, "👏", 3);
	await react(last.id, "😂", 2);
	await photo(poolIds[22], "pool-table.jpg");
	await comment(poolIds[22], "Tom", "Never in doubt");
	await react(poolIds[22], "😮", 4);
	await react(poolIds[27], "👏", 3);

	await req("POST", `/api/leaderboards/${seg(POOL)}/tournaments`, {
		body: { name: "Christmas Cup", players: poolPlayers, seeding: "elo" },
	}).catch((e) => console.log("tournament:", e.message));

	// ── Office Table Tennis ─────────────────────────────────────────────
	const TT = "Office Table Tennis";
	await board(TT);
	const ttSkills = { Ben: 1.4, Sofia: 1.45, Kwame: 1.2, Hannah: 1.0, Ollie: 1.05, Mei: 1.3, Raj: 0.9, Ellie: 0.85, Sean: 1.0, Zara: 1.1 };
	const ttPlayers = Object.keys(ttSkills);
	let ttLast;
	for (const ts of schedule(58, 42, 0.1, [12, 14])) {
		const [a, b] = pair(ttPlayers);
		ttLast = await match(TT, ts, race(ttSkills, a, b, 3));
	}
	await photo(ttLast.id, "table-tennis.jpg");
	await comment(ttLast.id, "Kwame", "Lunchtime league is getting serious");
	await react(ttLast.id, "🔥", 4);

	// ── Darts Night ─────────────────────────────────────────────────────
	const DARTS = "Darts Night";
	await board(DARTS);
	const dartsSkills = { Gary: 1.3, Lauren: 1.4, Mo: 1.15, Chris: 1.0, Becky: 1.1, Steve: 0.9 };
	let dartsLast;
	for (const ts of schedule(36, 35, 0.3, [19, 23])) {
		const [a, b] = pair(Object.keys(dartsSkills));
		dartsLast = await match(DARTS, ts, race(dartsSkills, a, b, 3));
	}
	await photo(dartsLast.id, "darts.jpg");
	await comment(dartsLast.id, "Lauren", "Treble 20, three times. Just saying.");
	await react(dartsLast.id, "🔥", 3);

	// ── Chess Club ──────────────────────────────────────────────────────
	const CHESS = "Chess Club";
	await board(CHESS);
	const chessSkills = { Anya: 1.5, Felix: 1.3, Tobi: 1.2, Grace: 1.1, Leo: 1.0, Ruth: 0.95, Jonah: 0.9 };
	for (const ts of schedule(40, 50, 0.5, [18, 21])) {
		const [a, b] = pair(Object.keys(chessSkills));
		const p = chessSkills[a] / (chessSkills[a] + chessSkills[b]);
		const r = rand();
		const scores = r < 0.15 ? { [a]: 1, [b]: 1 } : r < 0.15 + 0.85 * p ? { [a]: 1, [b]: 0 } : { [a]: 0, [b]: 1 };
		await match(CHESS, ts, scores);
	}

	// ── Family Games Night: several players per game ────────────────────
	const FAM = "Family Games Night";
	await board(FAM);
	const fam = ["Mum", "Dad", "Ella", "Sam", "Grandad"];
	for (const ts of schedule(18, 60, 1, [19, 21])) {
		const players = fam.filter(() => rand() < 0.8);
		if (players.length < 3) players.push(...fam.filter((p) => !players.includes(p)).slice(0, 3 - players.length));
		const scores = {};
		players.forEach((p) => (scores[p] = Math.floor(rand() * 8) + (p === "Grandad" ? 3 : 2)));
		await match(FAM, ts, scores);
	}
	console.log("seeded");
})().catch((e) => {
	console.error(e);
	process.exit(1);
});
