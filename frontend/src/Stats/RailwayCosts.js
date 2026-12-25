import React, { useEffect, useState } from "react";

const dollars = (n) =>
	n > 0 && n < 0.01
		? "under $0.01"
		: `$${n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

// Dates come as "2026-12-10"; noon avoids shifting a day in any time zone.
const day = (date) =>
	new Date(`${date}T12:00`).toLocaleDateString("en-GB", {
		day: "numeric",
		month: "short",
	});

/** What hosting costs this billing month. load() resolves to the costs, or null if there's no Railway token. */
const RailwayCosts = ({ load }) => {
	const [costs, setCosts] = useState(undefined);
	const [error, setError] = useState(null);

	useEffect(() => {
		let current = true;
		setError(null);
		load()
			.then((data) => current && setCosts(data))
			.catch((e) => current && setError(e.message));
		return () => {
			current = false;
		};
	}, [load]);

	const max = costs ? Math.max(...costs.services.map((s) => s.dollars), 0.01) : 1;

	return (
		<section className="stats-card">
			<h2>
				Railway costs{" "}
				{costs && (
					<span className="stats-card-unit">
						billing month {day(costs.from)} – {day(costs.until)}
					</span>
				)}
			</h2>
			{error && <p className="stats-empty">{error}</p>}
			{!error && costs === undefined && (
				<p className="stats-empty">Asking Railway…</p>
			)}
			{!error && costs === null && (
				<p className="stats-empty">
					Not set up yet. Create a project token in Railway (project settings,
					Tokens) and add it to the backend's variables as APP_RAILWAY_TOKEN.
				</p>
			)}
			{!error && costs && (
				<>
					<dl className="stats-costs">
						<div>
							<dt>So far</dt>
							<dd>{dollars(costs.soFar)}</dd>
						</div>
						<div>
							<dt>Projected</dt>
							<dd>{dollars(costs.projected)}</dd>
						</div>
						<div>
							<dt>Last month</dt>
							<dd>{dollars(costs.lastMonth)}</dd>
						</div>
					</dl>
					<ul className="stats-bars">
						{costs.services.map((s) => (
							<li key={s.name}>
								<span className="stats-bar-name">{s.name}</span>
								<span className="stats-bar-value">{dollars(s.dollars)}</span>
								<span className="stats-bar-track">
									<span
										className="stats-bar-fill"
										style={{ width: `${(s.dollars / max) * 100}%` }}
									/>
								</span>
							</li>
						))}
					</ul>
					<p className="stats-empty stats-costs-note">
						Worked out from what this project used, at Railway's listed prices.
						Your bill also includes your plan fee, which covers some usage, and
						any other projects. Updated hourly, and not affected by the period
						above.
					</p>
				</>
			)}
		</section>
	);
};

export default RailwayCosts;
