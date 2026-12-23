import "./App.css";
import { useEffect, useState } from "react";
import { Routes, Route, useLocation, useNavigate } from "react-router-dom";
import Leaderboards from "./Leaderboards/Leaderboards";
import { LeaderboardDrillDown } from "./LeaderboardDrillDown/LeaderboardDrillDown";
import CreateLeaderboard from "./CreateLeaderboard/CreateLeaderboard";
import PlayerProfile from "./PlayerProfile/PlayerProfile";
import TvMode from "./TvMode/TvMode";
import TournamentPage from "./Tournament/TournamentPage";
import StatsPage from "./Stats/StatsPage";
import useTheme from "./useTheme";
import { STATS_PATH, trackAction, trackPage } from "./analytics";

const App = () => {
	const navigate = useNavigate();
	const { pathname } = useLocation();
	const [searchOpen, setSearchOpen] = useState(false);
	const [searchTerm, setSearchTerm] = useState("");
	const { theme, toggleTheme } = useTheme();

	useEffect(() => trackPage(pathname), [pathname]);

	const handleSearchToggle = () => {
		setSearchOpen((prev) => {
			if (prev) setSearchTerm("");
			return !prev;
		});
	};

	return (
		<Routes>
			<Route
				path="/"
				element={
					<div className="app-container">
						<div className="app-header">
							{!searchOpen && (
								<span id="header-name">Leaderboards</span>
							)}
							{searchOpen && (
								<input
									className="search-input"
									type="text"
									placeholder="Search leaderboards..."
									autoFocus
									value={searchTerm}
									onChange={(e) => {
										if (!searchTerm) trackAction("searched");
										setSearchTerm(e.target.value);
									}}
								/>
							)}
							<div className="create-search-container">
								{!searchOpen && (
									<button
										className="icon-button create-leaderboard-button"
										onClick={(e) => {
											e.stopPropagation();
											navigate(`/create-leaderboard`);
										}}
										title="Create leaderboard"
									>
										+
									</button>
								)}
								<button
									className="icon-button search-leaderboard-button"
									onClick={handleSearchToggle}
									title={
										searchOpen ? "Close search" : "Search"
									}
								>
									{searchOpen ? "✕" : "🔍"}
								</button>
								<button
									className="icon-button theme-toggle"
									onClick={toggleTheme}
									title={`Switch to ${theme === "dark" ? "light" : "dark"} mode`}
								>
									{theme === "dark" ? "☀️" : "🌙"}
								</button>
							</div>
						</div>

						<div className="homescreen-body">
							<Leaderboards searchTerm={searchTerm} />
						</div>
					</div>
				}
			/>
			<Route
				path="/leaderboard/:name"
				element={<LeaderboardDrillDown />}
			/>
			<Route
				path="/leaderboard/:name/player/:player"
				element={<PlayerProfile />}
			/>
			<Route path="/leaderboard/:name/tv" element={<TvMode />} />
			<Route
				path="/leaderboard/:name/tournament/:id"
				element={<TournamentPage />}
			/>
			<Route path="/create-leaderboard" element={<CreateLeaderboard />} />
			{/* Not linked from anywhere: the owner opens it by address. */}
			<Route path={STATS_PATH} element={<StatsPage />} />
		</Routes>
	);
};

export default App;
