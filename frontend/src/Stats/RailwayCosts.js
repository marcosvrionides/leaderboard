import React, { useEffect, useState } from "react";

const dollars = (n) =>
	n > 0 && n < 0.01
		? "under $0.01"
		: `$${n.toLocaleString("en-US", { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

const day = (date) =>
	new Date(date).toLocaleDateString("en-GB", { day: "numeric", month: "short" });
// Dates such as "2026-12-10"; noon avoids shifting a day in any time zone.
const calendarDay = (date) => day(`${date}T12:00`);

// Runs load whenever it changes. Keeps the last data while loading, so nothing jumps.
const useLoaded = (load) => {
	const [state, setState] = useState({});
	useEffect(() => {
		let current = true;
		load()
			.then((data) => current && setState({ data, from: load }))
			.catch((e) => current && setState({ error: e.message, from: load }));
		return () => {
			current = false;
		};
	}, [load]);
	const loading = state.from !== load;
	return { data: state.data, error: loading ? null : state.error, loading };
};

/** Both loaders resolve to null if there's no Railway token. */
const RailwayCosts = ({ periodLabel, loadPeriod, loadBillingMonth }) => {
	const { data: costs, error, loading } = useLoaded(loadPeriod);
	const { data: billing } = useLoaded(loadBillingMonth);
	const max = costs
		? Math.max(...costs.services.map((s) => s.dollars), 0.01)
		: 1;

	return (
		<section className="stats-card">
			<h2>
				Railway costs <span className="stats-card-unit">{periodLabel}</span>
			</h2>
			{error && <p className="stats-empty">{error}</p>}
			{loading && (
				<p className="stats-empty" role="status">
					Asking Railway… this can take up to 20 seconds.
				</p>
			)}
			{costs === null && !loading && (
				<p className="stats-empty">
					Not set up yet. Create a project token in Railway (project settings,
					Tokens) and add it to the backend's variables as APP_RAILWAY_TOKEN.
				</p>
			)}
			{costs && (
				<div className={`stats-cost-period${loading ? " loading" : ""}`}>
					<p className="stats-cost-total">{dollars(costs.total)}</p>
					{costs.limited && (
						<p className="stats-empty">
							Only since {day(costs.from)}: Railway keeps 90 days of cost
							history.
						</p>
					)}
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
				</div>
			)}
			{billing && (
				<p className="stats-cost-billing">
					Billing month {calendarDay(billing.from)} –{" "}
					{calendarDay(billing.until)}:{" "}
					<strong>{dollars(billing.soFar)}</strong> so far,{" "}
					<strong>{dollars(billing.projected)}</strong> projected. The month
					before was <strong>{dollars(billing.lastMonth)}</strong>.
				</p>
			)}
			{costs && (
				<p className="stats-empty">
					Worked out from what this project used, at Railway's listed prices.
					Your bill also includes your plan fee, which covers some usage, and any
					other projects.
				</p>
			)}
		</section>
	);
};

export default RailwayCosts;
