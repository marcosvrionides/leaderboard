import React, { useCallback, useEffect, useState } from "react";
import "./Stats.css";
import { apiFetch } from "../api";
import RailwayCosts from "./RailwayCosts";
import TimelineChart from "./TimelineChart";
import {
	actionLabel,
	countryLabel,
	formatDuration,
	pageLabel,
	plural,
	sourceLabel,
} from "./labels";

const PASSWORD_KEY = "stats-password";
// Must match StatsPeriod on the backend.
const PERIODS = [
	["today", "Today"],
	["past-24-hours", "Past 24 hours"],
	["this-week", "This week"],
	["past-week", "Past week"],
	["this-month", "This month"],
	["past-month", "Past month"],
	["this-year", "This year"],
	["past-year", "Past year"],
	["max", "Max"],
];
const VISITS_SHOWN = 20;

// Kept for this browser tab only, so a refresh doesn't ask again.
const readPassword = () => {
	try {
		return sessionStorage.getItem(PASSWORD_KEY) || "";
	} catch (e) {
		return "";
	}
};
const writePassword = (value) => {
	try {
		if (value) sessionStorage.setItem(PASSWORD_KEY, value);
		else sessionStorage.removeItem(PASSWORD_KEY);
	} catch (e) {}
};

// Request headers can't carry every character, so send UTF-8 bytes as Base64.
const encodePassword = (password) =>
	btoa(String.fromCharCode(...new TextEncoder().encode(password)));

const authorise = (password) => ({
	headers: { "X-Admin-Password": encodePassword(password) },
});

const forPeriod = (path, password, period) =>
	apiFetch(
		`${path}?period=${period}&timeZone=${encodeURIComponent(
			Intl.DateTimeFormat().resolvedOptions().timeZone || "UTC",
		)}`,
		authorise(password),
	);

const fetchStats = (password, period) =>
	forPeriod("/api/admin/stats", password, period);

const Login = ({ onLogin, error, busy }) => {
	const [value, setValue] = useState("");
	return (
		<form
			className="stats-login"
			onSubmit={(e) => {
				e.preventDefault();
				if (value) onLogin(value);
			}}
		>
			<h1>Site usage</h1>
			<label htmlFor="stats-password">Dashboard password</label>
			<input
				id="stats-password"
				type="password"
				autoComplete="current-password"
				autoFocus
				value={value}
				onChange={(e) => setValue(e.target.value)}
			/>
			{error && (
				<div className="stats-error" role="alert">
					{error}
				</div>
			)}
			<button type="submit" disabled={busy || !value}>
				{busy ? "Checking…" : "Open dashboard"}
			</button>
		</form>
	);
};

const Tile = ({ label, value, note }) => (
	<div className="stats-tile">
		<span className="stats-tile-label">{label}</span>
		<span className="stats-tile-value">{value}</span>
		<span className="stats-tile-note">{note}</span>
	</div>
);

/** Ranked bars. by: which number to rank and show; the other goes in the tooltip. */
const Breakdown = ({ title, items, label, by = "devices", unit, empty }) => {
	const rows = [...items].sort((a, b) => b[by] - a[by]);
	const max = Math.max(...rows.map((r) => r[by]), 1);
	return (
		<section className="stats-card">
			<h2>
				{title} <span className="stats-card-unit">{by === "devices" ? "devices" : unit + "s"}</span>
			</h2>
			{rows.length === 0 ? (
				<p className="stats-empty">{empty}</p>
			) : (
				<ul className="stats-bars">
					{rows.map((r) => (
						<li
							key={r.label ?? ""}
							title={`${label(r.label)}: ${plural(r.count, unit)} on ${plural(r.devices, "device")}`}
						>
							<span className="stats-bar-name">{label(r.label)}</span>
							<span className="stats-bar-value">
								{r[by].toLocaleString("en-GB")}
							</span>
							<span className="stats-bar-track">
								<span
									className="stats-bar-fill"
									style={{ width: `${(r[by] / max) * 100}%` }}
								/>
							</span>
						</li>
					))}
				</ul>
			)}
		</section>
	);
};

const time = (ms, options) => new Date(ms).toLocaleString("en-GB", options);

const Visit = ({ visit }) => {
	const views = visit.events.filter((e) => e.name === "page-view").length;
	const actions = visit.events.length - views;
	return (
		<li>
			<details>
				<summary>
					<span className="stats-visit-when">
						{time(visit.startedAt, {
							day: "numeric",
							month: "short",
							// Only visits from other years need the year.
							...(new Date(visit.startedAt).getFullYear() !==
								new Date().getFullYear() && { year: "numeric" }),
							hour: "2-digit",
							minute: "2-digit",
						})}
					</span>
					<span className="stats-visit-who">
						Device {visit.visitor}
						{visit.newDevice && <span className="stats-new">New</span>}
						<span className="stats-visit-sub">
							{countryLabel(visit.country)} · {visit.device} ·{" "}
							{visit.browser} on {visit.os}
						</span>
					</span>
					<span className="stats-visit-what">
						{formatDuration(visit.activeSeconds)}
						<span className="stats-visit-sub">
							{plural(views, "page")}
							{actions > 0 && `, ${plural(actions, "action")}`}
						</span>
					</span>
				</summary>
				<div className="stats-visit-detail">
					<p>
						Came from: {sourceLabel(visit.source)}
						{visit.timeZone && <> · Time zone: {visit.timeZone}</>}
					</p>
					<ol>
						{visit.events.map((e, i) => (
							<li key={i}>
								<time>
									{time(e.at, {
										hour: "2-digit",
										minute: "2-digit",
										second: "2-digit",
									})}
								</time>
								{e.name === "page-view" ? (
									<span>Viewed {pageLabel(e.path)}</span>
								) : (
									<span>
										<strong>{actionLabel(e.name)}</strong> (
										{pageLabel(e.path)})
									</span>
								)}
							</li>
						))}
					</ol>
				</div>
			</details>
		</li>
	);
};

const Dashboard = ({ stats, costs }) => {
	const [showAll, setShowAll] = useState(false);
	const visits = showAll
		? stats.recentVisits
		: stats.recentVisits.slice(0, VISITS_SHOWN);
	return (
		<>
			<div className="stats-tiles">
				<Tile
					label="Devices"
					value={stats.devices.toLocaleString("en-GB")}
					note={`${stats.newDevices.toLocaleString("en-GB")} for the first time`}
				/>
				<Tile
					label="Visits"
					value={stats.visits.toLocaleString("en-GB")}
					note={
						stats.devices > 0
							? `${(stats.visits / stats.devices).toFixed(1)} per device`
							: "None yet"
					}
				/>
				<Tile
					label="Average time per visit"
					value={formatDuration(stats.averageVisitSeconds)}
					note={`${formatDuration(stats.totalSeconds)} in total`}
				/>
				<Tile
					label="Actions taken"
					value={stats.actionCount.toLocaleString("en-GB")}
					note="Matches added, comments, shares…"
				/>
			</div>

			<section className="stats-card">
				<h2>Devices per {stats.barSize}</h2>
				<TimelineChart
					key={`${stats.barSize}-${stats.timeline.length}`}
					timeline={stats.timeline}
					barSize={stats.barSize}
				/>
			</section>

			<div className="stats-grid">
				<Breakdown
					title="Countries"
					items={stats.countries}
					label={countryLabel}
					unit="visit"
					empty="No visits yet"
				/>
				<Breakdown
					title="How they got here"
					items={stats.sources}
					label={sourceLabel}
					unit="visit"
					empty="No visits yet"
				/>
				<Breakdown
					title="What they did"
					items={stats.actions}
					label={actionLabel}
					by="count"
					unit="time"
					empty="Nobody has done anything but look around yet"
				/>
				<Breakdown
					title="Most viewed pages"
					items={stats.pages}
					label={pageLabel}
					by="count"
					unit="view"
					empty="No pages viewed yet"
				/>
				<Breakdown
					title="Kind of device"
					items={stats.deviceTypes}
					label={(v) => v || "Unknown"}
					unit="visit"
					empty="No visits yet"
				/>
				<Breakdown
					title="Browsers"
					items={stats.browsers}
					label={(v) => v || "Unknown"}
					unit="visit"
					empty="No visits yet"
				/>
			</div>

			<section className="stats-card">
				<h2>Latest visits</h2>
				{visits.length === 0 ? (
					<p className="stats-empty">No visits yet</p>
				) : (
					<ul className="stats-visits">
						{visits.map((v) => (
							<Visit key={v.id} visit={v} />
						))}
					</ul>
				)}
				{!showAll && stats.recentVisits.length > VISITS_SHOWN && (
					<button
						type="button"
						className="stats-more"
						onClick={() => setShowAll(true)}
					>
						Show {stats.recentVisits.length - VISITS_SHOWN} more
					</button>
				)}
			</section>

			{costs}

			<p className="stats-footnote">
				A device is one browser: the same person on a phone and a laptop
				counts as two, and clearing the browser's data makes it new again.
				Time counts only while the site is on screen and in use. Countries
				come from the device's time zone.
			</p>
		</>
	);
};

/** The owner's usage dashboard. The server refuses the numbers without the password. */
const StatsPage = () => {
	const [password, setPassword] = useState(readPassword);
	const [period, setPeriod] = useState("past-month");
	const [stats, setStats] = useState(null);
	const [error, setError] = useState(null);
	const [loading, setLoading] = useState(false);
	const [refresh, setRefresh] = useState(0);

	const signOut = useCallback(() => {
		writePassword("");
		setPassword("");
		setStats(null);
		setError(null);
	}, []);

	const loadCosts = useCallback(
		() => forPeriod("/api/admin/costs", password, period),
		[password, period],
	);
	const loadBillingMonth = useCallback(
		() => apiFetch("/api/admin/costs/billing-month", authorise(password)),
		[password],
	);

	useEffect(() => {
		if (!password) return undefined;
		let current = true;
		setLoading(true);
		setError(null);
		fetchStats(password, period)
			.then((data) => {
				if (!current) return;
				writePassword(password);
				setStats(data);
			})
			.catch((e) => {
				if (!current) return;
				if (e.status === 401) signOut();
				setError(e.message);
			})
			.finally(() => current && setLoading(false));
		return () => {
			current = false;
		};
	}, [password, period, refresh, signOut]);

	if (!stats)
		return (
			<main className="stats-page">
				<Login
					onLogin={(value) => {
						setPassword(value);
						setRefresh((n) => n + 1);
					}}
					error={error}
					busy={loading}
				/>
			</main>
		);

	return (
		<main className="stats-page">
			<header className="stats-header">
				<h1>Site usage</h1>
				<button type="button" onClick={signOut}>
					Sign out
				</button>
			</header>
			<div className="stats-filters">
				<div role="group" aria-label="Period">
					{PERIODS.map(([id, label]) => (
						<button
							key={id}
							type="button"
							aria-pressed={period === id}
							onClick={() => setPeriod(id)}
						>
							{label}
						</button>
					))}
				</div>
				<button
					type="button"
					onClick={() => setRefresh((n) => n + 1)}
					disabled={loading}
				>
					Refresh
				</button>
			</div>
			{error && (
				<div className="stats-error" role="alert">
					{error}
				</div>
			)}
			<div className={`stats-body${loading ? " loading" : ""}`}>
				<Dashboard
					stats={stats}
					costs={
						<RailwayCosts
							periodLabel={PERIODS.find(([id]) => id === period)[1]}
							loadPeriod={loadCosts}
							loadBillingMonth={loadBillingMonth}
						/>
					}
				/>
			</div>
		</main>
	);
};

export default StatsPage;
