import React, { useEffect, useState } from "react";
import { apiUrl, seg } from "../api";
import { trackAction } from "../analytics";

// Chat apps can't read this single-page app, so /share/ is answered by the
// backend with a preview (board name, leader and a picture of the top three);
// people who open it land on the board itself. The site's web server passes
// /share/ on (see frontend/Caddyfile). `npm start` doesn't, so links made
// there go to the backend directly.
export const shareLink = (board) =>
	process.env.NODE_ENV === "development"
		? apiUrl(
				`/share/${seg(board)}?from=${encodeURIComponent(window.location.origin)}`,
			)
		: `${window.location.origin}/share/${seg(board)}`;

const ShareButton = ({ board, text }) => {
	const [toast, setToast] = useState(null);

	useEffect(() => {
		if (!toast) return undefined;
		const timer = setTimeout(() => setToast(null), 2500);
		return () => clearTimeout(timer);
	}, [toast]);

	const share = async () => {
		const url = shareLink(board);
		if (navigator.share) {
			try {
				await navigator.share({
					title: `${board} · Leaderboard`,
					text,
					url,
				});
				trackAction("board-shared");
				return;
			} catch (e) {
				if (e.name === "AbortError") return; // closed the share sheet
			}
		}
		try {
			await navigator.clipboard.writeText(url);
			setToast("Link copied");
			trackAction("board-shared");
		} catch (e) {
			window.prompt("Copy this link to share the leaderboard:", url);
		}
	};

	return (
		<>
			<button type="button" className="drill-manage" onClick={share}>
				Share
			</button>
			{toast && (
				<div className="toast" role="status">
					{toast}
				</div>
			)}
		</>
	);
};

export default ShareButton;
