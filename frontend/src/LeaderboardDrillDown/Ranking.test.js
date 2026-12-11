import {
	render,
	screen,
	within,
	fireEvent,
	waitFor,
} from "@testing-library/react";
import { MemoryRouter } from "react-router-dom";
import App from "../App";

// A beats B narrowly twice (most match wins and Elo); C thrashes D once.
// By games won: A 10, B 8, C 7, D 0. By match wins: A, C, then B before D.
const match = (id, scores) => ({
	id,
	timestamp: id * 1000,
	season: 1,
	participants: Object.entries(scores).map(([playerName, gamesWon]) => ({
		playerName,
		gamesWon,
	})),
});
const matches = [
	match(1, { A: 5, B: 4 }),
	match(2, { A: 5, B: 4 }),
	match(3, { C: 7, D: 0 }),
];

let board;
const respond = (data, status = 200) =>
	Promise.resolve({
		ok: status < 400,
		status,
		json: () => Promise.resolve(data),
	});

beforeEach(() => {
	board = { name: "Club", currentSeason: 1, unlisted: false, rankBy: "elo" };
	sessionStorage.clear();
	global.fetch = jest.fn((url, options = {}) => {
		if (url.endsWith("/api/matches/leaderboard/Club")) return respond(matches);
		if (url.endsWith("/tournaments")) return respond([]);
		if (url.endsWith("/api/leaderboards/Club/ranking")) {
			if (options.headers["X-Leaderboard-Password"] !== "secret") {
				return respond({ error: "Missing or incorrect leaderboard password" }, 403);
			}
			board = { ...board, rankBy: JSON.parse(options.body).rankBy };
			return respond(board);
		}
		if (url.endsWith("/api/leaderboards/Club")) return respond(board);
		return respond([]);
	});
});

afterEach(() => {
	delete global.fetch;
});

const renderBoard = () =>
	render(
		<MemoryRouter initialEntries={["/leaderboard/Club"]}>
			<App />
		</MemoryRouter>,
	);

const sortOption = (label) =>
	screen.getByRole("radio", { name: new RegExp(`^${label}`) });

// Player names in standings order, with each row's main number and its label.
const standings = () =>
	[...document.querySelectorAll(".standing-row")].map((row) => [
		row.querySelector(".standing-name").textContent,
		row.querySelector(".elo-value").textContent,
		row.querySelector(".elo-label").textContent,
	]);

test("standings are ranked by Elo by default", async () => {
	renderBoard();
	await screen.findByText("Standings");
	expect(standings().map(([p, , label]) => [p, label])).toEqual([
		["A", "Elo"],
		["C", "Elo"],
		["D", "Elo"],
		["B", "Elo"],
	]);
	expect(sortOption("Elo")).toHaveAttribute("aria-checked", "true");
	expect(screen.queryByText("Only changes your view")).not.toBeInTheDocument();
});

test("boards set to games won are ranked by games won", async () => {
	board.rankBy = "gameWins";
	renderBoard();
	await waitFor(() =>
		expect(sortOption("Games")).toHaveAttribute("aria-checked", "true"),
	);
	expect(standings()).toEqual([
		["A", "10", "Games"],
		["B", "8", "Games"],
		["C", "7", "Games"],
		["D", "0", "Games"],
	]);
	// Elo moves to the small print.
	const firstRow = document.querySelector(".standing-row");
	expect(within(firstRow).getByText(/Elo$/)).toBeInTheDocument();
});

test("the ranking can be changed from Manage", async () => {
	renderBoard();
	await screen.findByText("Standings");

	fireEvent.click(screen.getByRole("button", { name: "Manage" }));
	fireEvent.click(
		await screen.findByRole("button", { name: /Default ranking: Elo rating/ }),
	);
	fireEvent.click(screen.getByRole("radio", { name: /Matches won/ }));

	// Wrong password first: the dialog stays open with the error.
	const password = screen.getByPlaceholderText("Enter the leaderboard password");
	fireEvent.change(password, { target: { value: "wrong" } });
	fireEvent.click(screen.getByRole("button", { name: "Save" }));
	expect(await screen.findByText("Incorrect leaderboard password.")).toBeInTheDocument();
	expect(board.rankBy).toBe("elo");

	fireEvent.change(password, { target: { value: "secret" } });
	fireEvent.click(screen.getByRole("button", { name: "Save" }));

	await waitFor(() =>
		expect(sortOption("Matches")).toHaveAttribute("aria-checked", "true"),
	);
	expect(board.rankBy).toBe("matchWins");
	expect(standings()).toEqual([
		["A", "2", "Wins"],
		["C", "1", "Wins"],
		["B", "0", "Wins"],
		["D", "0", "Wins"],
	]);
});

test("anyone can re-sort the standings for themselves", async () => {
	renderBoard();
	await screen.findByText("Standings");

	fireEvent.click(sortOption("Games"));
	expect(standings().map(([p, n]) => [p, n])).toEqual([
		["A", "10"],
		["B", "8"],
		["C", "7"],
		["D", "0"],
	]);
	expect(screen.getByText("Only changes your view")).toBeInTheDocument();
	// Nothing is saved to the board, so nobody else is affected.
	expect(global.fetch).not.toHaveBeenCalledWith(
		expect.stringContaining("/ranking"),
		expect.anything(),
	);
	expect(board.rankBy).toBe("elo");

	// Going back to the board's default clears the override.
	fireEvent.click(sortOption("Elo"));
	expect(standings()[0]).toEqual(["A", expect.any(String), "Elo"]);
	expect(screen.queryByText("Only changes your view")).not.toBeInTheDocument();
});

test("a viewer's sort isn't kept after they leave", async () => {
	const { unmount } = renderBoard();
	await screen.findByText("Standings");
	fireEvent.click(sortOption("Games"));
	expect(sortOption("Games")).toHaveAttribute("aria-checked", "true");

	unmount();
	renderBoard();
	await screen.findByText("Standings");
	expect(sortOption("Elo")).toHaveAttribute("aria-checked", "true");
	// Nothing about the sort was saved in the browser.
	const saved = JSON.stringify({ ...localStorage, ...sessionStorage });
	expect(saved).not.toMatch(/gameWins/);
});

test("the board's default is marked in the sort control", async () => {
	board.rankBy = "matchWins";
	renderBoard();
	await waitFor(() =>
		expect(sortOption("Matches")).toHaveAttribute("aria-checked", "true"),
	);
	expect(sortOption("Matches")).toHaveAccessibleName("Matches (default)");
	expect(sortOption("Elo")).toHaveAccessibleName("Elo");
});
