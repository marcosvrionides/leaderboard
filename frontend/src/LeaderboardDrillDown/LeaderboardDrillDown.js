import React, { useCallback, useEffect, useMemo, useState } from "react";
import {
	Link,
	useNavigate,
	useParams,
	useSearchParams,
} from "react-router-dom";
import {
	computeStandings,
	computeTrends,
	newestFirst,
	plural,
	rankOption,
	scoreText,
} from "../stats";
import { boardPath, playerPath } from "../paths";
import {
	filterBySeason,
	pastChampions,
	seasonLabel,
	useSeasonSelection,
} from "../seasons";
import useBoard from "../useBoard";
import useBoardMatches from "../useBoardMatches";
import { useBoardSocial } from "../social";
import { useFavourites } from "../useFavourites";
import EloInfoModal from "./EloInfoModal";
import AddMatchModal from "./AddMatchModal";
import DeleteMatchModal from "./DeleteMatchModal";
import MatchCard from "./MatchCard";
import Standings from "./Standings";
import Predictor from "./Predictor";
import ShareButton from "./ShareButton";
import ManageBoardModal from "./ManageBoardModal";
import RenamePlayerModal from "./RenamePlayerModal";
import { PastChampions, SeasonPicker, StartSeasonModal } from "./Seasons";
import VisibilityModal from "./VisibilityModal";
import RankingModal from "./RankingModal";
import SortPicker from "./SortPicker";
import useRankPreference from "../useRankPreference";
import CreateTournamentModal from "../Tournament/CreateTournamentModal";
import TournamentList from "../Tournament/TournamentList";
import "../Tournament/Tournament.css";
import { apiFetch, seg } from "../api";
import {
	downloadFile,
	logoUrl,
	matchesToCsv,
	useBillingConfig,
	useBoardAccent,
} from "../billing";
import ProModal from "./ProModal";
import BrandingModal from "./BrandingModal";
import "./LeaderboardDrillDown.css";

// Links can open the board with ?add=1 (the TV's QR code: opens "Add Game")
// or ?pro=welcome (back from Stripe Checkout). Read once, then tidied away.
const useEntryParams = () => {
	const [params, setParams] = useSearchParams();
	const [entry] = useState(() => ({
		add: params.get("add") === "1",
		welcome: params.get("pro") === "welcome",
	}));
	useEffect(() => {
		if (!entry.add && !entry.welcome) return;
		setParams(
			(p) => {
				p.delete("add");
				p.delete("pro");
				return p;
			},
			{ replace: true },
		);
		// eslint-disable-next-line react-hooks/exhaustive-deps
	}, []);
	return entry;
};

// After Checkout: show a thank-you and check until Stripe's webhook has
// switched Pro on (usually a second or two).
const useProWelcome = (welcome, isPro, reloadBoard) => {
	useEffect(() => {
		if (!welcome || isPro) return;
		let tries = 0;
		const timer = setInterval(() => {
			tries += 1;
			reloadBoard();
			if (tries >= 15) clearInterval(timer);
		}, 2000);
		return () => clearInterval(timer);
	}, [welcome, isPro, reloadBoard]);
	return welcome;
};

export const LeaderboardDrillDown = () => {
	const { name } = useParams();
	const navigate = useNavigate();
	const {
		matches: allMatches,
		error: loadError,
		reload: fetchMatches,
	} = useBoardMatches(name);
	const { social, reload: reloadSocial, setReactions } = useBoardSocial(name);
	const { board, notFound, reload: reloadBoard } = useBoard(name);
	const currentSeason = board.currentSeason;
	const billing = useBillingConfig();
	useBoardAccent(board.pro ? board.accent : null);
	const entry = useEntryParams();
	const welcome = useProWelcome(entry.welcome, board.pro, reloadBoard);
	// The board's default order (set from Manage) is used for anything
	// shared: the leader, champions, share text. The standings follow the
	// viewer's own choice, which only changes their view and isn't saved.
	const rankBy = rankOption(board.rankBy).id;
	const view = useRankPreference(board.rankBy);
	const season = useSeasonSelection(currentSeason);
	const { isFavourite, toggleFavourite } = useFavourites();
	const starred = isFavourite(name);
	const [addOpen, setAddOpen] = useState(entry.add);
	const [matchToDelete, setMatchToDelete] = useState(null);
	const [eloInfoOpen, setEloInfoOpen] = useState(false);
	const closeEloInfo = useCallback(() => setEloInfoOpen(false), []);
	const closeAdd = useCallback(() => setAddOpen(false), []);
	const closeDelete = useCallback(() => setMatchToDelete(null), []);
	// Owner dialogs: null, "manage" (the menu) or one of its actions.
	const [manageDialog, setManageDialog] = useState(null);
	const closeManage = useCallback(() => setManageDialog(null), []);
	const [tournaments, setTournaments] = useState([]);
	const loadTournaments = useCallback(
		() =>
			apiFetch(`/api/leaderboards/${seg(name)}/tournaments`)
				.then(setTournaments)
				.catch(() => setTournaments([])),
		[name],
	);
	useEffect(() => {
		loadTournaments();
	}, [loadTournaments]);

	// Everything below the header is for the selected season.
	const matches = useMemo(
		() => filterBySeason(allMatches, season.selected),
		[allMatches, season.selected],
	);
	const { rankings, elo } = useMemo(
		() => computeStandings(matches, view.rankBy),
		[matches, view.rankBy],
	);
	const trends = useMemo(
		() => computeTrends(matches, rankings, undefined, view.rankBy),
		[matches, rankings, view.rankBy],
	);
	// Players from every season, for renaming and name suggestions.
	const allPlayers = useMemo(
		() => computeStandings(allMatches).rankings,
		[allMatches],
	);
	const currentSeasonMatches = useMemo(
		() => filterBySeason(allMatches, currentSeason) || [],
		[allMatches, currentSeason],
	);
	const currentSeasonStandings = useMemo(
		() => computeStandings(currentSeasonMatches, rankBy).rankings,
		[currentSeasonMatches, rankBy],
	);
	const currentLeader = currentSeasonStandings[0];
	const champions = useMemo(
		() => pastChampions(allMatches, currentSeason, rankBy),
		[allMatches, currentSeason, rankBy],
	);
	const sortedMatches = newestFirst(matches);
	const knownPlayerNames = allPlayers
		.map((r) => r.player)
		.sort((a, b) => a.localeCompare(b));
	const hasSeasons = currentSeason > 1;
	const viewingPast = !season.isCurrent && season.selected !== "all";
	const toPlayer = (p) => playerPath(name, p) + season.query;

	if (notFound) {
		return (
			<div className="drill-container">
				<div className="drill-header">
					<div className="drill-header-top">
						<Link className="drill-back" to="/">
							← All leaderboards
						</Link>
					</div>
					<h1 className="drill-title">{name}</h1>
				</div>
				<div className="empty-state">
					<div className="empty-icon">🔍</div>
					<h2 className="empty-title">Leaderboard not found</h2>
					<p className="empty-subtitle">
						There's no leaderboard called "{name}". It may have been
						deleted or renamed.
					</p>
				</div>
			</div>
		);
	}

	return (
		<div className="drill-container">
			<div className="drill-header">
				<div className="drill-header-top">
					<Link className="drill-back" to="/">
						← All leaderboards
					</Link>
					<div className="drill-actions">
						<button
							type="button"
							className={`drill-manage drill-star${starred ? " starred" : ""}`}
							onClick={() => toggleFavourite(name)}
							aria-pressed={starred}
							title={
								starred
									? "Remove from favourites"
									: "Add to favourites (pins it on the home page)"
							}
						>
							{starred ? "★" : "☆"}
						</button>
						<ShareButton
							board={name}
							text={
								currentLeader
									? `${currentLeader.player} leads ${name} with ${scoreText(rankBy, currentLeader)}`
									: `Join ${name} and get on the board`
							}
						/>
						<button
							type="button"
							className="drill-manage"
							onClick={() => setManageDialog("manage")}
						>
							Manage
						</button>
					</div>
				</div>
				<div className="drill-title-row">
					{board.pro && board.logoVersion && (
						<img
							className="drill-logo"
							src={logoUrl(name, board.logoVersion)}
							alt=""
						/>
					)}
					<h1 className="drill-title">{name}</h1>
				</div>
				<div className="drill-subtitle-row">
					{hasSeasons && (
						<SeasonPicker
							currentSeason={currentSeason}
							selected={season.selected}
							onSelect={season.select}
						/>
					)}
					{board.pro && (
						<span
							className="pro-badge"
							title="This board has Leaderboards Pro"
						>
							PRO
						</span>
					)}
					{board.unlisted && (
						<span
							className="unlisted-badge"
							title="Hidden from the home page. Anyone with the link can view it."
						>
							Unlisted
						</span>
					)}
					<p className="drill-subtitle">
						{matches
							? `${plural(matches.length, "match", "matches")} played`
							: loadError
								? " "
								: "Loading..."}
					</p>
				</div>
			</div>

			{welcome && (
				<div className="season-banner pro-welcome" role="status">
					<span>
						{board.pro
							? "🎉 Pro is on. Add your logo and colours from Manage → Branding."
							: "Thanks! Your payment went through. Pro switches on in a few seconds…"}
					</span>
					{board.pro && (
						<button
							type="button"
							onClick={() => setManageDialog("branding")}
						>
							Add branding
						</button>
					)}
				</div>
			)}

			{viewingPast && (
				<div className="season-banner">
					<span>
						{seasonLabel(season.selected)} is finished. These are
						its final standings.
					</span>
					<button
						type="button"
						onClick={() => season.select(currentSeason)}
					>
						Back to {seasonLabel(currentSeason)}
					</button>
				</div>
			)}
			{season.selected === "all" && (
				<div className="season-banner">
					<span>
						All-time ratings run across every season without
						resetting.
					</span>
					<button
						type="button"
						onClick={() => season.select(currentSeason)}
					>
						Back to {seasonLabel(currentSeason)}
					</button>
				</div>
			)}

			{loadError && (
				<div className="empty-state">
					<div className="empty-icon">⚠️</div>
					<h2 className="empty-title">Something went wrong</h2>
					<p className="empty-subtitle">{loadError}</p>
				</div>
			)}

			{!loadError && matches && matches.length === 0 && (
				<div className="empty-state">
					<div className="empty-icon">🏆</div>
					<h2 className="empty-title">
						{hasSeasons && season.isCurrent
							? `${seasonLabel(currentSeason)} has begun`
							: "No games yet"}
					</h2>
					<p className="empty-subtitle">
						Hit the <span className="empty-highlight">+</span>{" "}
						button to record the first game
						{hasSeasons && season.isCurrent ? " of the season" : ""}
						.
					</p>
				</div>
			)}

			{rankings.length > 0 && (
				<section className="standings-section">
					<div className="section-header">
						<h2 className="section-label">
							{viewingPast ? "Final standings" : "Standings"}
						</h2>
						<SortPicker
							rankBy={view.rankBy}
							boardDefault={view.boardDefault}
							onChange={view.setRankBy}
						/>
						<button
							type="button"
							className="info-link"
							onClick={() => setEloInfoOpen(true)}
						>
							How Elo works <span aria-hidden="true">ⓘ</span>
						</button>
					</div>
					<Standings
						board={name}
						rankings={rankings}
						trends={viewingPast ? new Map() : trends}
						query={season.query}
						rankBy={view.rankBy}
					/>
				</section>
			)}

			{rankings.length >= 2 && !viewingPast && (
				<section className="predictor-section">
					<div className="section-header">
						<h2 className="section-label">Who'd win?</h2>
						<span className="section-hint">
							Based on current Elo
						</span>
					</div>
					<Predictor rankings={rankings} matches={matches} />
				</section>
			)}

			{tournaments.length > 0 && (
				<section className="predictor-section">
					<h2 className="section-label">Tournaments</h2>
					<TournamentList board={name} tournaments={tournaments} />
				</section>
			)}

			{champions.length > 0 && !viewingPast && (
				<section className="predictor-section">
					<h2 className="section-label">Past champions</h2>
					<PastChampions
						champions={champions}
						onSelect={season.select}
						rankBy={rankBy}
					/>
				</section>
			)}

			{sortedMatches.length > 0 && (
				<section className="matches-section">
					<h2 className="section-label">Feed</h2>
					<div className="matches-list">
						{sortedMatches.map((match, i) => (
							<MatchCard
								key={match.id}
								match={match}
								index={i}
								eloChanges={elo.changesByMatchId.get(match.id)}
								onDelete={setMatchToDelete}
								onPlayerClick={(p) => navigate(toPlayer(p))}
								board={name}
								social={social[match.id]}
								onSocialChange={reloadSocial}
								onReactions={setReactions}
							/>
						))}
					</div>
				</section>
			)}

			{!matches && !loadError && (
				<div className="loading-state">
					<div className="spinner" />
					<p>Loading matches…</p>
				</div>
			)}

			{!viewingPast && (
				<button
					className="fab"
					onClick={() => setAddOpen(true)}
					title="Add Game"
				>
					+
				</button>
			)}

			{eloInfoOpen && <EloInfoModal onClose={closeEloInfo} />}

			{addOpen && (
				<AddMatchModal
					board={name}
					knownPlayerNames={knownPlayerNames}
					onClose={closeAdd}
					onSaved={() => {
						setAddOpen(false);
						fetchMatches();
						reloadSocial();
					}}
				/>
			)}

			{manageDialog === "manage" && (
				<ManageBoardModal
					onClose={closeManage}
					actions={[
						...(billing.enabled
							? [
									{
										id: "pro",
										title: board.pro
											? "Leaderboards Pro ✓"
											: "Upgrade to Pro",
										description: board.pro
											? board.hasSubscription
												? "Manage your subscription, payment card and invoices."
												: "Pro is on for this board."
											: "Your logo and colours, a scan-to-play QR on the TV, more photos and CSV export.",
										onSelect: () => setManageDialog("pro"),
									},
									{
										id: "branding",
										title: "Branding",
										description: board.pro
											? "Add your logo and pick an accent colour."
											: "Pro: add your logo and pick an accent colour.",
										onSelect: () =>
											setManageDialog(
												board.pro ? "branding" : "pro",
											),
									},
									{
										id: "export",
										title: "Export results (CSV)",
										description: board.pro
											? "Download every game as a spreadsheet."
											: "Pro: download every game as a spreadsheet.",
										disabled:
											board.pro &&
											!(allMatches?.length > 0),
										onSelect: () => {
											if (!board.pro) {
												setManageDialog("pro");
												return;
											}
											downloadFile(
												`${name.replace(/[^\w -]+/g, "").trim() || "leaderboard"} results.csv`,
												matchesToCsv(allMatches),
											);
											setManageDialog(null);
										},
									},
								]
							: []),
						{
							id: "tv",
							title: "TV display",
							description:
								"Full-screen standings and latest results for a big screen. Refreshes automatically.",
							onSelect: () => navigate(`${boardPath(name)}/tv`),
						},
						{
							id: "tournament",
							title: "Start a tournament",
							description:
								"A knockout bracket for any group of players. Games count towards Elo.",
							onSelect: () => setManageDialog("tournament"),
						},
						{
							id: "rename",
							title: "Rename or merge a player",
							description:
								allPlayers.length > 0
									? "Fix a typo, or combine two names for the same person."
									: "Available once games have been played.",
							disabled: allPlayers.length === 0,
							onSelect: () => setManageDialog("rename"),
						},
						{
							id: "ranking",
							title: `Default ranking: ${rankOption(rankBy).title}`,
							description:
								"How everyone sees the standings unless they pick their own order.",
							onSelect: () => setManageDialog("ranking"),
						},
						{
							id: "visibility",
							title: board.unlisted
								? "Visibility: Unlisted"
								: "Visibility: Listed",
							description: board.unlisted
								? "Hidden from the home page; anyone with the link can view it."
								: "Shown on the home page. Make it unlisted to hide it.",
							onSelect: () => setManageDialog("visibility"),
						},
						{
							id: "season",
							title: `Start Season ${currentSeason + 1}`,
							description:
								currentSeasonMatches.length > 0
									? `End ${seasonLabel(currentSeason)}, crown its champion and reset ratings to 1000. Past seasons are kept.`
									: `${seasonLabel(currentSeason)} needs at least one game first.`,
							disabled: currentSeasonMatches.length === 0,
							onSelect: () => setManageDialog("season"),
						},
					]}
				/>
			)}

			{manageDialog === "pro" && (
				<ProModal
					board={name}
					details={board}
					config={billing}
					onClose={closeManage}
				/>
			)}

			{manageDialog === "branding" && (
				<BrandingModal
					board={name}
					details={board}
					onClose={closeManage}
					onSaved={() => {
						setManageDialog(null);
						reloadBoard();
					}}
				/>
			)}

			{manageDialog === "rename" && (
				<RenamePlayerModal
					board={name}
					players={allPlayers}
					onClose={closeManage}
					onRenamed={() => {
						setManageDialog(null);
						fetchMatches();
					}}
				/>
			)}

			{manageDialog === "tournament" && (
				<CreateTournamentModal
					board={name}
					players={[
						...currentSeasonStandings.map((r) => r.player),
						...knownPlayerNames.filter(
							(p) =>
								!currentSeasonStandings.some(
									(r) => r.player === p,
								),
						),
					]}
					onClose={closeManage}
					onCreated={(t) =>
						navigate(`${boardPath(name)}/tournament/${t.id}`)
					}
				/>
			)}

			{manageDialog === "visibility" && (
				<VisibilityModal
					board={name}
					unlisted={board.unlisted}
					onClose={closeManage}
					onSaved={() => {
						setManageDialog(null);
						reloadBoard();
					}}
				/>
			)}

			{manageDialog === "ranking" && (
				<RankingModal
					board={name}
					rankBy={rankBy}
					onClose={closeManage}
					onSaved={() => {
						setManageDialog(null);
						reloadBoard();
					}}
				/>
			)}

			{manageDialog === "season" && (
				<StartSeasonModal
					board={name}
					currentSeason={currentSeason}
					leader={currentLeader}
					rankBy={rankBy}
					onClose={closeManage}
					onStarted={() => {
						setManageDialog(null);
						// Back to "current", which becomes the new season once reloaded.
						season.select(currentSeason);
						reloadBoard();
						fetchMatches();
					}}
				/>
			)}

			{matchToDelete && (
				<DeleteMatchModal
					board={name}
					match={matchToDelete}
					onClose={closeDelete}
					onDeleted={() => {
						setMatchToDelete(null);
						fetchMatches();
						loadTournaments();
						reloadSocial();
					}}
				/>
			)}
		</div>
	);
};
