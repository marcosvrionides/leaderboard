import { computeEloRatings, STARTING_RATING } from "./elo";

// Two names refer to the same player if they only differ in capitals or
// spacing ("Marcos", "marcos", "Marcos "). Mirrors PlayerNames on the backend.
export const cleanName = (name) => (name || "").trim().replace(/\s+/g, " ");
export const playerKey = (name) => cleanName(name).toLowerCase();

/**
 * Rewrites every player name to one consistent spelling per player: the
 * most used spelling, ties going to the most recent. Old data entered
 * before names were matched automatically then shows as a single player.
 */
export const normaliseMatches = (matches) => {
	if (!matches) return matches;
	const usage = new Map(); // key -> Map(spelling -> { count, last })
	matches.forEach((m) =>
		m.participants.forEach((p) => {
			const spelling = cleanName(p.playerName);
			const key = playerKey(spelling);
			if (!usage.has(key)) usage.set(key, new Map());
			const u = usage.get(key).get(spelling) || {
				count: 0,
				last: -Infinity,
			};
			usage.get(key).set(spelling, {
				count: u.count + 1,
				last: Math.max(u.last, m.timestamp),
			});
		}),
	);
	const canonical = new Map();
	usage.forEach((spellings, key) => {
		const [best] = [...spellings.entries()].sort(
			([, a], [, b]) => b.count - a.count || b.last - a.last,
		)[0];
		canonical.set(key, best);
	});
	return matches.map((m) => ({
		...m,
		participants: m.participants.map((p) => ({
			...p,
			playerName: canonical.get(playerKey(p.playerName)),
		})),
	}));
};

// A match win is only credited when there's a single, outright top score.
// A tie for the top score means nobody gets credited for that match.
export const getMatchWinnerNames = (participants) => {
	if (!participants || participants.length === 0) return [];
	const maxScore = Math.max(...participants.map((p) => p.gamesWon));
	const topScorers = participants.filter((p) => p.gamesWon === maxScore);
	return topScorers.length === 1 ? [topScorers[0].playerName] : [];
};

export const newestFirst = (matches) =>
	[...(matches || [])].sort(
		(a, b) => b.timestamp - a.timestamp || (b.id ?? 0) - (a.id ?? 0),
	);

/**
 * The ways a board can order its standings (the board's `rankBy` setting).
 * Mirrors RankBy on the backend. `value` reads the measure off a ranking row;
 * ties fall back to the other measures in `then` order, and finally the name.
 */
export const RANK_BY = {
	elo: {
		id: "elo",
		title: "Elo rating",
		short: "Elo",
		description:
			"Skill rating that rewards beating stronger players. Everyone starts at 1000.",
		value: (r) => Math.round(r.elo),
		then: ["matchWins"],
	},
	matchWins: {
		id: "matchWins",
		title: "Matches won",
		short: "Wins",
		description:
			"Most matches won. Ties are split by games won, then Elo.",
		value: (r) => r.matchWins,
		then: ["gameWins", "elo"],
	},
	gameWins: {
		id: "gameWins",
		title: "Games won",
		short: "Games",
		description:
			"Most individual games won across all matches. Ties are split by matches won, then Elo.",
		value: (r) => r.gameWins,
		then: ["matchWins", "elo"],
	},
};
export const DEFAULT_RANK_BY = "elo";

// Unknown or missing settings (older servers) fall back to Elo.
export const rankOption = (rankBy) =>
	RANK_BY[rankBy] || RANK_BY[DEFAULT_RANK_BY];

const compareBy = (rankBy) => {
	const option = rankOption(rankBy);
	const measures = [option, ...option.then.map((id) => RANK_BY[id])];
	return (a, b) => {
		for (const m of measures) {
			const diff = m.value(b) - m.value(a);
			if (diff !== 0) return diff;
		}
		return a.player.localeCompare(b.player);
	};
};

/**
 * Standings for a list of matches, best first by `rankBy` (see RANK_BY).
 * Returns { rankings, elo } where elo is the full computeEloRatings result.
 */
export const computeStandings = (matches, rankBy = DEFAULT_RANK_BY) => {
	const elo = computeEloRatings(matches);
	const stats = new Map();

	(matches || []).forEach((match) => {
		const winners = getMatchWinnerNames(match.participants);
		match.participants.forEach((p) => {
			const s = stats.get(p.playerName) || {
				matchWins: 0,
				gameWins: 0,
				played: 0,
			};
			s.gameWins += p.gamesWon;
			s.played += 1;
			if (winners.includes(p.playerName)) s.matchWins += 1;
			stats.set(p.playerName, s);
		});
	});

	const rankings = [...stats.entries()]
		.map(([player, s]) => ({
			player,
			...s,
			elo: elo.ratings.get(player) ?? STARTING_RATING,
		}))
		.sort(compareBy(rankBy));

	return { rankings, elo };
};

export const plural = (count, singular, pluralForm = `${singular}s`) =>
	`${count} ${count === 1 ? singular : pluralForm}`;

// A ranking row's score for the board's ranking: "1043 Elo", "12 wins", "1 game".
export const scoreText = (rankBy, row) => {
	const option = rankOption(rankBy);
	const n = option.value(row);
	if (option.id === "matchWins") return plural(n, "win");
	if (option.id === "gameWins") return plural(n, "game");
	return `${n} Elo`;
};

export const formatDate = (ts) =>
	new Date(ts).toLocaleDateString("en-GB", {
		day: "numeric",
		month: "short",
		year: "numeric",
	});

// A player's result in one match: "W" for an outright top score, "D" for a
// share of the top score, "L" otherwise.
export const playerResult = (match, player) => {
	const me = match.participants.find((p) => p.playerName === player);
	if (!me) return null;
	const top = Math.max(...match.participants.map((p) => p.gamesWon));
	if (me.gamesWon < top) return "L";
	return match.participants.filter((p) => p.gamesWon === top).length === 1
		? "W"
		: "D";
};

// Head-to-head result between two players in a match they both played:
// whoever won more games, regardless of anyone else in the match.
const pairResult = (match, player, opponent) => {
	const me = match.participants.find((p) => p.playerName === player);
	const them = match.participants.find((p) => p.playerName === opponent);
	if (!me || !them) return null;
	return me.gamesWon > them.gamesWon
		? "W"
		: me.gamesWon === them.gamesWon
			? "D"
			: "L";
};

/** Head-to-head record of `player` against `opponent` across all matches. */
export const headToHead = (matches, player, opponent) => {
	const record = { played: 0, wins: 0, draws: 0, losses: 0 };
	(matches || []).forEach((m) => {
		const r = pairResult(m, player, opponent);
		if (!r) return;
		record.played += 1;
		if (r === "W") record.wins += 1;
		else if (r === "D") record.draws += 1;
		else record.losses += 1;
	});
	return record;
};

// The run of identical results ending at the most recent match.
const currentStreak = (results) => {
	if (results.length === 0) return null;
	const latest = results[results.length - 1];
	let count = 0;
	for (let i = results.length - 1; i >= 0 && results[i] === latest; i--) {
		count += 1;
	}
	return { result: latest, count };
};

const longestWinStreak = (results) => {
	let best = 0;
	let run = 0;
	results.forEach((r) => {
		run = r === "W" ? run + 1 : 0;
		best = Math.max(best, run);
	});
	return best;
};

/**
 * Everything shown on a player's profile. `elo` is the computeEloRatings
 * result for the same matches. Returns null if the player has no matches.
 */
export const computePlayerProfile = (matches, player, elo) => {
	const played = (matches || [])
		.filter((m) => m.participants.some((p) => p.playerName === player))
		.sort((a, b) => a.timestamp - b.timestamp || (a.id ?? 0) - (b.id ?? 0));
	if (played.length === 0) return null;

	const results = played.map((m) => playerResult(m, player));
	const count = (r) => results.filter((x) => x === r).length;
	const history = elo.history.get(player) || [];
	const rating = elo.ratings.get(player) ?? STARTING_RATING;

	const opponents = new Set();
	played.forEach((m) =>
		m.participants.forEach((p) => {
			if (p.playerName !== player) opponents.add(p.playerName);
		}),
	);
	const rivals = [...opponents]
		.map((opponent) => ({
			opponent,
			opponentRating: elo.ratings.get(opponent) ?? STARTING_RATING,
			...headToHead(played, player, opponent),
		}))
		.sort(
			(a, b) =>
				b.played - a.played || a.opponent.localeCompare(b.opponent),
		);

	return {
		player,
		rating,
		peakRating: Math.max(STARTING_RATING, ...history.map((h) => h.rating)),
		played: played.length,
		wins: count("W"),
		draws: count("D"),
		losses: count("L"),
		winRate: count("W") / played.length,
		form: results.slice(-5),
		streak: currentStreak(results),
		longestWinStreak: longestWinStreak(results),
		history,
		rivals,
		matches: [...played].reverse(),
	};
};

const WEEK = 7 * 24 * 60 * 60 * 1000;

/**
 * Per-player extras for the standings: last-5 form, current streak, and
 * how many places they've moved since a week ago (compared with the
 * standings from only the matches played before then).
 * Returns Map(player -> { form, streak, movement }) where movement is:
 *   null            nothing to compare (the board is less than a week old)
 *   { isNew: true } no matches before a week ago
 *   { change: n }   places gained (negative = dropped)
 */
export const computeTrends = (
	matches,
	rankings,
	now = Date.now(),
	rankBy = DEFAULT_RANK_BY,
) => {
	const ordered = [...(matches || [])].sort(
		(a, b) => a.timestamp - b.timestamp || (a.id ?? 0) - (b.id ?? 0),
	);
	const cutoff = now - WEEK;
	const before = ordered.filter((m) => m.timestamp < cutoff);
	const previous =
		before.length > 0 ? computeStandings(before, rankBy).rankings : null;
	const previousRank = new Map(
		(previous || []).map((r, i) => [r.player, i + 1]),
	);

	const results = new Map();
	ordered.forEach((m) =>
		m.participants.forEach((p) => {
			if (!results.has(p.playerName)) results.set(p.playerName, []);
			results.get(p.playerName).push(playerResult(m, p.playerName));
		}),
	);

	const trends = new Map();
	rankings.forEach((r, i) => {
		const rs = results.get(r.player) || [];
		let movement = null;
		if (previous) {
			movement = previousRank.has(r.player)
				? { change: previousRank.get(r.player) - (i + 1) }
				: { isNew: true };
		}
		trends.set(r.player, {
			form: rs.slice(-5),
			streak: currentStreak(rs),
			movement,
		});
	});
	return trends;
};

// "today", "yesterday", "3 days ago", "2 weeks ago", "5 months ago", or a date.
export const timeAgo = (ts, now = Date.now()) => {
	const day = 24 * 60 * 60 * 1000;
	const startOfToday = new Date(now).setHours(0, 0, 0, 0);
	const days = Math.ceil((startOfToday - ts) / day);
	if (days <= 0) return "today";
	if (days === 1) return "yesterday";
	if (days < 7) return `${days} days ago`;
	if (days < 30) return `${plural(Math.floor(days / 7), "week")} ago`;
	if (days < 365) return `${plural(Math.floor(days / 30), "month")} ago`;
	return formatDate(ts);
};
