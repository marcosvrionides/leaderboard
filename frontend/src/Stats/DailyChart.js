import React, { useLayoutEffect, useRef, useState } from "react";
import { plural } from "./labels";

const HEIGHT = 200;
const PAD = { top: 12, right: 4, bottom: 26, left: 32 };

const niceStep = (max) =>
	[1, 2, 5, 10, 20, 25, 50, 100, 200, 250, 500, 1000, 2000, 5000].find(
		(s) => max / s <= 4,
	) || Math.ceil(max / 4);

// Dates come as "2026-03-01"; noon avoids shifting a day in any time zone.
const day = (date, options) =>
	new Date(`${date}T12:00`).toLocaleDateString("en-GB", options);

/** Column chart of devices per day. daily: [{ date, devices, visits }] oldest first. */
const DailyChart = ({ daily }) => {
	const ref = useRef(null);
	const [width, setWidth] = useState(640);
	const [active, setActive] = useState(null);

	useLayoutEffect(() => {
		const el = ref.current;
		setWidth(el.clientWidth || 640);
		if (typeof ResizeObserver === "undefined") return undefined;
		const observer = new ResizeObserver(([entry]) =>
			setWidth(Math.round(entry.contentRect.width) || 640),
		);
		observer.observe(el);
		return () => observer.disconnect();
	}, []);

	const step = niceStep(Math.max(...daily.map((d) => d.devices), 1));
	const top = Math.max(
		Math.ceil(Math.max(...daily.map((d) => d.devices)) / step) * step,
		step,
	);
	const innerH = HEIGHT - PAD.top - PAD.bottom;
	const band = (width - PAD.left - PAD.right) / daily.length;
	const bar = Math.max(Math.min(band - 2, 24), 1);
	const y = (v) => PAD.top + (1 - v / top) * innerH;
	const centre = (i) => PAD.left + band * (i + 0.5);
	const last = daily.length - 1;
	// Enough room for "28 Dec" under each labelled day, always including today.
	const labelEvery = Math.max(1, Math.ceil(56 / band));

	const ticks = [];
	for (let v = 0; v <= top; v += step) ticks.push(v);

	const column = (i, value) => {
		const x = centre(i) - bar / 2;
		const r = Math.min(4, bar / 2, y(0) - y(value));
		return `M${x},${y(0)}V${y(value) + r}q0,${-r} ${r},${-r}h${bar - 2 * r}q${r},0 ${r},${r}V${y(0)}Z`;
	};

	const onPointerMove = (e) => {
		const left = ref.current.getBoundingClientRect().left;
		const i = Math.floor((e.clientX - left - PAD.left) / band);
		setActive(Math.min(Math.max(i, 0), last));
	};
	const onKeyDown = (e) => {
		const to = {
			ArrowLeft: Math.max((active ?? last) - 1, 0),
			ArrowRight: Math.min((active ?? last) + 1, last),
			Home: 0,
			End: last,
		}[e.key];
		if (to === undefined) return;
		e.preventDefault();
		setActive(to);
	};

	const shown = active !== null ? daily[active] : null;

	return (
		<>
			<div
				className="stats-chart"
				ref={ref}
				tabIndex={0}
				role="group"
				aria-label="Devices per day. Use the left and right arrow keys to step through days."
				onKeyDown={onKeyDown}
				onFocus={() => setActive((i) => i ?? last)}
				onBlur={() => setActive(null)}
			>
				<svg
					width={width}
					height={HEIGHT}
					onPointerMove={onPointerMove}
					onPointerLeave={() => setActive(null)}
					aria-hidden="true"
				>
					<rect width={width} height={HEIGHT} fill="transparent" />
					{ticks.map((v) => (
						<g key={v}>
							<line
								className={`stats-chart-grid${v === 0 ? " base" : ""}`}
								x1={PAD.left}
								x2={width - PAD.right}
								y1={y(v)}
								y2={y(v)}
							/>
							<text
								className="stats-chart-tick"
								x={PAD.left - 8}
								y={y(v)}
								dy="0.32em"
								textAnchor="end"
							>
								{v.toLocaleString("en-GB")}
							</text>
						</g>
					))}
					{daily.map((d, i) => (
						<g key={d.date}>
							{d.devices > 0 && (
								<path
									className={`stats-chart-bar${i === active ? " active" : ""}`}
									d={column(i, d.devices)}
								/>
							)}
							{(last - i) % labelEvery === 0 && (
								<text
									className="stats-chart-tick"
									x={Math.min(
										Math.max(centre(i), PAD.left + 18),
										width - 20,
									)}
									y={HEIGHT - 6}
									textAnchor="middle"
								>
									{day(d.date, {
										day: "numeric",
										month: "short",
									})}
								</text>
							)}
						</g>
					))}
				</svg>
				{shown && (
					<div
						className="stats-tooltip"
						role="status"
						style={{
							left: centre(active),
							top: Math.max(y(shown.devices) - 8, 60),
							transform: `translate(${active > last / 2 ? "calc(-100% - 10px)" : "10px"}, -100%)`,
						}}
					>
						<strong>{plural(shown.devices, "device")}</strong>
						<span>{plural(shown.visits, "visit")}</span>
						<span>
							{day(shown.date, {
								weekday: "short",
								day: "numeric",
								month: "short",
							})}
						</span>
					</div>
				)}
			</div>
			<details className="stats-table-toggle">
				<summary>Show as a table</summary>
				<table className="stats-table">
					<thead>
						<tr>
							<th>Day</th>
							<th>Devices</th>
							<th>Visits</th>
						</tr>
					</thead>
					<tbody>
						{[...daily].reverse().map((d) => (
							<tr key={d.date}>
								<td>
									{day(d.date, {
										weekday: "short",
										day: "numeric",
										month: "short",
									})}
								</td>
								<td>{d.devices}</td>
								<td>{d.visits}</td>
							</tr>
						))}
					</tbody>
				</table>
			</details>
		</>
	);
};

export default DailyChart;
