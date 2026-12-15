import { useEffect, useState } from "react";
import { apiFetch, apiUrl, seg } from "./api";

// Leaderboards Pro. Everything here stays hidden unless the server says
// billing is switched on (GET /api/billing/config).

let configPromise = null;
const loadConfig = () => {
	if (!configPromise) {
		configPromise = apiFetch("/api/billing/config").catch(() => ({
			enabled: false,
		}));
	}
	return configPromise;
};

/** { enabled, monthly, yearly }: enabled is false until the server says otherwise. */
export const useBillingConfig = () => {
	const [config, setConfig] = useState({ enabled: false });
	useEffect(() => {
		let live = true;
		loadConfig().then((c) => live && setConfig(c || { enabled: false }));
		return () => {
			live = false;
		};
	}, []);
	return config;
};

// Accent colours a Pro board can pick. "gold" is the default look.
export const ACCENTS = [
	{ id: "gold", label: "Gold", swatch: "#e8c96d" },
	{ id: "coral", label: "Coral", swatch: "#f2896b" },
	{ id: "teal", label: "Teal", swatch: "#4cc7b6" },
	{ id: "violet", label: "Violet", swatch: "#b9a0f7" },
	{ id: "green", label: "Green", swatch: "#86d27a" },
	{ id: "blue", label: "Blue", swatch: "#72b2f2" },
];

/** Applies a board's accent colour to the whole page while it's shown. */
export const useBoardAccent = (accent) => {
	useEffect(() => {
		const root = document.documentElement;
		if (accent && accent !== "gold")
			root.setAttribute("data-accent", accent);
		else root.removeAttribute("data-accent");
		return () => root.removeAttribute("data-accent");
	}, [accent]);
};

export const logoUrl = (board, version) =>
	apiUrl(`/api/leaderboards/${seg(board)}/logo?v=${version}`);

export const PRO_FEATURES = [
	{
		icon: "🎨",
		title: "Your logo and colours",
		text: "Put your club, pub or office logo on the board and TV screen.",
	},
	{
		icon: "📺",
		title: "Scan-to-play QR on the TV",
		text: "Anyone in the room can scan the screen to add a game.",
	},
	{
		icon: "📸",
		title: "2,000 photos",
		text: "Free boards keep 100 match photos; Pro keeps 2,000.",
	},
	{
		icon: "📄",
		title: "Export every result",
		text: "Download all your games as a spreadsheet (CSV).",
	},
];

const csvCell = (value) => {
	const text = value === null || value === undefined ? "" : String(value);
	// Quote anything with commas, quotes or line breaks, and anything a
	// spreadsheet could mistake for a formula.
	const safe = /^[=+\-@\t\r]/.test(text) ? `'${text}` : text;
	return /[",\n\r]/.test(safe) || safe !== text
		? `"${safe.replace(/"/g, '""')}"`
		: safe;
};

/** One row per player per game, which sorts and filters well in a spreadsheet. */
export const matchesToCsv = (matches) => {
	const rows = [
		["Date", "Time", "Season", "Game", "Player", "Score", "Note"],
	];
	[...matches]
		.sort((a, b) => a.timestamp - b.timestamp)
		.forEach((m, i) => {
			const when = new Date(m.timestamp);
			const date = when.toISOString().slice(0, 10);
			const time = when.toLocaleTimeString("en-GB", {
				hour: "2-digit",
				minute: "2-digit",
			});
			m.participants.forEach((p) =>
				rows.push([
					date,
					time,
					m.season || 1,
					i + 1,
					p.playerName,
					p.gamesWon,
					m.note || "",
				]),
			);
		});
	return rows.map((r) => r.map(csvCell).join(",")).join("\r\n") + "\r\n";
};

export const downloadFile = (filename, text, type = "text/csv") => {
	const blob = new Blob(["﻿", text], { type: `${type};charset=utf-8` });
	const url = URL.createObjectURL(blob);
	const a = document.createElement("a");
	a.href = url;
	a.download = filename;
	document.body.appendChild(a);
	a.click();
	a.remove();
	setTimeout(() => URL.revokeObjectURL(url), 1000);
};

/**
 * An SVG QR code for `text`, as a data URL usable in <img src>. The QR
 * library is loaded only when needed (the TV screen of a Pro board).
 */
export const qrDataUrl = async (text) => {
	const lib = await import("qrcode-generator");
	const qrcode = lib.default || lib;
	const qr = qrcode(0, "M");
	qr.addData(text);
	qr.make();
	const svg = qr.createSvgTag({ cellSize: 8, margin: 2, scalable: true });
	return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
};
