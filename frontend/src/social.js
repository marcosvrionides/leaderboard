import { useCallback, useEffect, useState } from "react";
import { apiFetch, apiUrl, seg } from "./api";

// Must match SocialService.REACTIONS on the backend.
export const REACTIONS = ["🔥", "👏", "😂", "😮", "😢", "🏆"];
export const MAX_PHOTOS_PER_MATCH = 6;
// Keep in step with PhotoProcessor.MAX_SIDE on the backend.
const MAX_SIDE = 1280;

export const photoUrl = (id) => apiUrl(`/api/photos/${seg(id)}`);

const read = (key) => {
	try {
		return localStorage.getItem(key);
	} catch (e) {
		return null;
	}
};
const write = (key, value) => {
	try {
		localStorage.setItem(key, value);
	} catch (e) {
		// Storage unavailable: carry on without remembering.
	}
};

/**
 * A random id for this browser, so reactions can be toggled without an
 * account. Not personal data: it's only used to stop double-reacting.
 */
export const getDeviceId = () => {
	let id = read("device-id");
	if (!id) {
		id =
			typeof crypto !== "undefined" && crypto.randomUUID
				? crypto.randomUUID()
				: `d-${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;
		write("device-id", id);
	}
	return id;
};

// The name this browser comments as (asked for once).
export const getCommenterName = () => read("commenter-name") || "";
export const setCommenterName = (name) => write("commenter-name", name);

/**
 * Shrinks a photo in the browser before upload: longest side 1280px, saved
 * as JPEG. Drawing it onto a canvas also drops its hidden metadata (like GPS
 * location) and applies the phone's rotation.
 */
export const preparePhoto = async (file) => {
	let source;
	try {
		source = await createImageBitmap(file, {
			imageOrientation: "from-image",
		});
	} catch (e) {
		throw new Error(
			`"${file.name}" isn't a photo this browser can read. Try a JPEG or PNG.`,
		);
	}
	const scale = Math.min(1, MAX_SIDE / Math.max(source.width, source.height));
	const canvas = document.createElement("canvas");
	canvas.width = Math.max(1, Math.round(source.width * scale));
	canvas.height = Math.max(1, Math.round(source.height * scale));
	const ctx = canvas.getContext("2d");
	ctx.fillStyle = "#ffffff";
	ctx.fillRect(0, 0, canvas.width, canvas.height);
	ctx.drawImage(source, 0, 0, canvas.width, canvas.height);
	if (source.close) source.close();
	return new Promise((resolve, reject) =>
		canvas.toBlob(
			(blob) =>
				blob
					? resolve(blob)
					: reject(new Error("Couldn't prepare that photo.")),
			"image/jpeg",
			0.8,
		),
	);
};

/** Prepares and uploads photos to a match one at a time. */
export const uploadPhotos = async (matchId, files, password) => {
	for (const file of files) {
		const blob = await preparePhoto(file);
		await apiFetch(`/api/matches/${matchId}/photos`, {
			method: "POST",
			file: blob,
			password,
		});
	}
};

/**
 * Photos, comments and reactions for every match on a board, keyed by
 * match id. Boards on an older server without this simply have none.
 */
export const useBoardSocial = (board) => {
	const [social, setSocial] = useState({});

	const reload = useCallback(
		() =>
			apiFetch(`/api/leaderboards/${seg(board)}/social`, {
				headers: { "X-Device-Id": getDeviceId() },
			})
				.then((data) => setSocial(data || {}))
				.catch(() => {}),
		[board],
	);

	useEffect(() => {
		reload();
	}, [reload]);

	// Replace one match's reactions after a toggle, without refetching.
	const setReactions = useCallback(
		(matchId, reactions) =>
			setSocial((prev) => ({
				...prev,
				[matchId]: {
					photos: [],
					comments: [],
					...prev[matchId],
					reactions,
				},
			})),
		[],
	);

	return { social, reload, setReactions };
};
