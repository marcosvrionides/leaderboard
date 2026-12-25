// Anonymous usage statistics for the site's owner (shown at /stats). Reports
// a random id for this browser, the pages viewed, the actions taken (never
// what was typed) and how long the site was in use.
import { apiUrl } from "./api";

const VISITOR_KEY = "visitor-id";
const VISIT_KEY = "current-visit";
// Coming back after this long counts as a new visit.
const VISIT_GAP_MS = 30 * 60 * 1000;
// A page left open but untouched for this long stops counting as time on site.
const IDLE_MS = 2 * 60 * 1000;
const REPORT_EVERY_S = 15;
const MAX_EVENTS_PER_REPORT = 20; // matches VisitService on the backend

export const STATS_PATH = "/stats";

let started = false;
let page = null; // null while on the dashboard, which isn't counted
let source = null;
let events = [];
let activeSeconds = 0;
let lastInput = 0;
let sendTimer = null;
const fallback = {}; // used when the browser blocks storage

const read = (key) => {
	try {
		return localStorage.getItem(key) ?? fallback[key] ?? null;
	} catch (e) {
		return fallback[key] ?? null;
	}
};
const write = (key, value) => {
	fallback[key] = value;
	try {
		localStorage.setItem(key, value);
	} catch (e) {
		// Storage unavailable: remembered until the page closes.
	}
};

const newId = () =>
	typeof crypto !== "undefined" && crypto.randomUUID
		? crypto.randomUUID()
		: `v-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;

const visitorId = () => {
	let id = read(VISITOR_KEY);
	if (!id) {
		id = newId();
		write(VISITOR_KEY, id);
	}
	return id;
};

// The visit in progress (shared between tabs), or a new one.
const currentVisit = () => {
	const [id, lastAt] = (read(VISIT_KEY) || "").split("|");
	const isNew = !id || Date.now() - Number(lastAt) > VISIT_GAP_MS;
	const visit = isNew ? newId() : id;
	write(VISIT_KEY, `${visit}|${Date.now()}`);
	return { id: visit, isNew };
};

/** Where the visitor came from: a host name, "share-link", or null. */
export const sourceOf = (referrer, ownHost, apiHost) => {
	let host;
	let pathname;
	try {
		({ host, pathname } = new URL(referrer));
	} catch (e) {
		return null;
	}
	// Share links pass through /share/ on their way here (older ones, on the
	// backend's own address).
	if (host === apiHost || (host === ownHost && pathname.startsWith("/share/")))
		return "share-link";
	return !host || host === ownHost ? null : host.replace(/^www\./, "");
};

const send = ({ leaving = false } = {}) => {
	clearTimeout(sendTimer);
	sendTimer = null;
	if (events.length === 0 && activeSeconds === 0) return;
	const visit = currentVisit();
	// Someone returned to a page that was left open: they're viewing it again.
	if (visit.isNew && page && !events.some((e) => e.name === "page-view"))
		events.unshift({ name: "page-view", path: page });
	const body = JSON.stringify({
		visitId: visit.id,
		visitorId: visitorId(),
		timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone,
		source,
		touch: navigator.maxTouchPoints > 1,
		activeSeconds,
		events: events.splice(0, MAX_EVENTS_PER_REPORT),
	});
	activeSeconds = 0;
	// A string body goes as text/plain, which needs no CORS preflight. A
	// request started while the page closes is dropped unless it's a beacon.
	const url = apiUrl("/api/visits");
	if (!(leaving && navigator.sendBeacon?.(url, body)))
		fetch(url, { method: "POST", body, keepalive: true }).catch(() => {});
	if (events.length > 0) queueSend();
};

const queueSend = () => {
	if (!sendTimer) sendTimer = setTimeout(() => send(), 1000);
};

const add = (name, path) => {
	events.push({ name, path });
	queueSend();
};

export const trackPage = (path) => {
	if (!started) return;
	const next = path === STATS_PATH ? null : path;
	if (next === page) return;
	page = next;
	if (page) add("page-view", page);
};

/** Records that something was done, e.g. "match-added". Never pass personal details. */
export const trackAction = (name, path = page) => {
	if (started && path) add(name, path);
};

// Which action a successful API call was. First match wins.
const API_ACTIONS = [
	["POST", /^\/api\/matches$/, "match-added"],
	["DELETE", /^\/api\/matches\/[^/]+$/, "match-deleted"],
	["POST", /^\/api\/matches\/[^/]+\/photos$/, "photo-added"],
	["DELETE", /^\/api\/photos\//, "photo-deleted"],
	["POST", /^\/api\/matches\/[^/]+\/comments$/, "comment-added"],
	["DELETE", /^\/api\/comments\//, "comment-deleted"],
	["POST", /^\/api\/matches\/[^/]+\/reactions$/, "reaction-changed"],
	["POST", /\/seasons$/, "season-started"],
	["PUT", /\/visibility$/, "visibility-changed"],
	["PUT", /\/ranking$/, "ranking-changed"],
	["POST", /\/players\/rename$/, "player-renamed"],
	["POST", /\/tournaments$/, "tournament-started"],
	["POST", /\/tournaments\/[^/]+\/rounds\//, "tournament-result-added"],
	["DELETE", /\/tournaments\/[^/]+$/, "tournament-deleted"],
];

export const actionFor = (method, path) =>
	API_ACTIONS.find(([m, pattern]) => m === method && pattern.test(path))?.[2];

export const trackApiCall = (method, path) => {
	const action = actionFor(method, path);
	if (action) trackAction(action);
};

const hostOf = (url) => {
	try {
		return new URL(url).host;
	} catch (e) {
		return null;
	}
};

/** Call once, before the app renders. Nothing is recorded until then. */
export const startAnalytics = () => {
	if (started) return;
	started = true;
	source = sourceOf(
		document.referrer,
		window.location.host,
		hostOf(process.env.REACT_APP_API_URL),
	);

	const onInput = () => {
		lastInput = Date.now();
	};
	onInput();
	["pointerdown", "pointermove", "keydown", "scroll", "touchmove"].forEach(
		(type) =>
			window.addEventListener(type, onInput, {
				passive: true,
				capture: true,
			}),
	);

	setInterval(() => {
		if (
			!page ||
			document.visibilityState !== "visible" ||
			Date.now() - lastInput > IDLE_MS
		) {
			// Report what's left now, so it isn't added to a later visit.
			if (activeSeconds > 0) send();
			return;
		}
		activeSeconds += 1;
		if (activeSeconds >= REPORT_EVERY_S) send();
	}, 1000);

	document.addEventListener("visibilitychange", () => {
		if (document.visibilityState === "hidden") send({ leaving: true });
		else onInput();
	});
	window.addEventListener("pagehide", () => send({ leaving: true }));
};
