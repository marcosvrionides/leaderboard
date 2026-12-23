// Turns what's stored about visits into words for the dashboard.

const ACTIONS = {
	"match-added": "Added a match",
	"match-deleted": "Deleted a match",
	"photo-added": "Added a photo",
	"photo-deleted": "Deleted a photo",
	"comment-added": "Commented",
	"comment-deleted": "Deleted a comment",
	"reaction-changed": "Reacted to a match",
	"season-started": "Started a new season",
	"visibility-changed": "Changed who can see a board",
	"ranking-changed": "Changed a board's ranking",
	"player-renamed": "Renamed a player",
	"tournament-started": "Started a tournament",
	"tournament-result-added": "Added a tournament result",
	"tournament-deleted": "Deleted a tournament",
	"board-created": "Created a board",
	"board-shared": "Shared a board",
	"favourite-added": "Favourited a board",
	"favourite-removed": "Unfavourited a board",
	searched: "Searched for a board",
};

export const actionLabel = (name) => ACTIONS[name] || name;

const decode = (part) => {
	try {
		return decodeURIComponent(part);
	} catch (e) {
		return part;
	}
};

export const pageLabel = (path) => {
	const [, root, board, kind, id] = path.split("/").map(decode);
	if (path === "/") return "Home page";
	if (root === "create-leaderboard") return "Create a leaderboard";
	if (root !== "leaderboard" || !board) return path;
	if (kind === "player" && id) return `${board} › ${id}`;
	if (kind === "tv") return `${board} › TV display`;
	if (kind === "tournament") return `${board} › Tournament`;
	return board;
};

export const countryLabel = (code) => {
	if (!code) return "Unknown";
	try {
		return new Intl.DisplayNames(["en"], { type: "region" }).of(code);
	} catch (e) {
		return code;
	}
};

export const sourceLabel = (source) =>
	source === "share-link" ? "Share link" : source || "Direct or unknown";

export const formatDuration = (seconds) => {
	if (seconds < 60) return `${seconds}s`;
	const minutes = Math.floor(seconds / 60);
	if (minutes < 60) return `${minutes}m ${seconds % 60}s`;
	return `${Math.floor(minutes / 60)}h ${minutes % 60}m`;
};

export const plural = (n, word) =>
	`${n.toLocaleString("en-GB")} ${word}${n === 1 ? "" : "s"}`;
