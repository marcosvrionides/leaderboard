import React, { useEffect, useRef, useState } from "react";
import PasswordAction from "../Modal/PasswordAction";
import { apiFetch } from "../api";
import { timeAgo } from "../stats";
import {
	getCommenterName,
	getDeviceId,
	MAX_PHOTOS_PER_MATCH,
	photoUrl,
	REACTIONS,
	setCommenterName,
	uploadPhotos,
} from "../social";
import useBoardPassword from "../useBoardPassword";
import "./Social.css";

const COMMENTS_SHOWN = 2;

// ── Photos ──────────────────────────────────────────────────────────────

const PhotoGrid = ({ photos, onOpen }) => {
	const shown = photos.slice(0, 4);
	const extra = photos.length - shown.length;
	return (
		<div className={`photo-grid count-${shown.length}`}>
			{shown.map((p, i) => (
				<button
					type="button"
					key={p.id}
					className="photo-tile"
					onClick={() => onOpen(i)}
					aria-label={`Open photo ${i + 1} of ${photos.length}`}
				>
					<img
						src={photoUrl(p.id)}
						alt=""
						width={p.width}
						height={p.height}
						loading="lazy"
						decoding="async"
					/>
					{extra > 0 && i === shown.length - 1 && (
						<span className="photo-more">+{extra}</span>
					)}
				</button>
			))}
		</div>
	);
};

const PhotoLightbox = ({ photos, start, onClose, onDelete }) => {
	const [index, setIndex] = useState(start);
	const photo = photos[Math.min(index, photos.length - 1)];

	useEffect(() => {
		const onKey = (e) => {
			if (e.key === "Escape") onClose();
			if (e.key === "ArrowRight")
				setIndex((i) => Math.min(i + 1, photos.length - 1));
			if (e.key === "ArrowLeft") setIndex((i) => Math.max(i - 1, 0));
		};
		window.addEventListener("keydown", onKey);
		return () => window.removeEventListener("keydown", onKey);
	}, [photos.length, onClose]);

	if (!photo) return null;
	return (
		<div
			className="lightbox"
			role="dialog"
			aria-modal="true"
			aria-label="Photo"
			onClick={onClose}
		>
			<img
				className="lightbox-img"
				src={photoUrl(photo.id)}
				alt=""
				onClick={(e) => e.stopPropagation()}
			/>
			<div className="lightbox-bar" onClick={(e) => e.stopPropagation()}>
				<button type="button" onClick={onClose}>
					✕ Close
				</button>
				{photos.length > 1 && (
					<span className="lightbox-nav">
						<button
							type="button"
							onClick={() => setIndex((i) => Math.max(i - 1, 0))}
							disabled={index === 0}
							aria-label="Previous photo"
						>
							‹
						</button>
						{index + 1} / {photos.length}
						<button
							type="button"
							onClick={() =>
								setIndex((i) =>
									Math.min(i + 1, photos.length - 1),
								)
							}
							disabled={index >= photos.length - 1}
							aria-label="Next photo"
						>
							›
						</button>
					</span>
				)}
				<button
					type="button"
					className="lightbox-delete"
					onClick={() => onDelete(photo)}
				>
					Delete
				</button>
			</div>
		</div>
	);
};

/** "📷 Add photo" for a match card: pick photos, then upload with the password. */
export const AddPhotoButton = ({ board, matchId, count, onUploaded }) => {
	const inputRef = useRef(null);
	const { savedPassword, remember, forget } = useBoardPassword(board);
	const [pending, setPending] = useState(null); // files waiting for a password
	const [busy, setBusy] = useState(false);
	const [error, setError] = useState(null);
	const left = MAX_PHOTOS_PER_MATCH - count;

	const upload = async (files, password) => {
		await uploadPhotos(matchId, files, password);
		remember(password);
		onUploaded();
	};

	const onPick = async (e) => {
		const files = [...e.target.files].slice(0, Math.max(left, 0));
		e.target.value = "";
		if (files.length === 0) return;
		setError(null);
		if (!savedPassword) {
			setPending(files);
			return;
		}
		setBusy(true);
		try {
			await upload(files, savedPassword);
		} catch (err) {
			if (err.status === 403) {
				forget();
				setPending(files);
			} else {
				setError(err.message);
			}
		} finally {
			setBusy(false);
		}
	};

	if (left <= 0) return null;
	return (
		<>
			<button
				type="button"
				className="match-add-photo"
				onClick={() => inputRef.current.click()}
				disabled={busy}
				title={`Add up to ${left} more ${left === 1 ? "photo" : "photos"}`}
			>
				{busy ? "Uploading…" : "📷 Add photo"}
			</button>
			<input
				ref={inputRef}
				type="file"
				accept="image/*"
				multiple
				hidden
				onChange={onPick}
			/>
			{error && <span className="match-add-photo-error">{error}</span>}
			{pending && (
				<PasswordAction
					board={board}
					title={
						pending.length === 1
							? "Post Photo"
							: `Post ${pending.length} Photos`
					}
					submitLabel="Post"
					onClose={() => setPending(null)}
					run={(password) => upload(pending, password)}
					onDone={() => setPending(null)}
				>
					<p className="modal-text">
						Photos are shrunk and have hidden details like location
						removed before they're posted. Anyone who can see this
						board can see them.
					</p>
				</PasswordAction>
			)}
		</>
	);
};

// ── Reactions ───────────────────────────────────────────────────────────

const ReactionBar = ({ matchId, reactions, onChange }) => {
	const [picking, setPicking] = useState(false);
	const [error, setError] = useState(null);

	const toggle = async (emoji) => {
		setPicking(false);
		setError(null);
		try {
			const updated = await apiFetch(
				`/api/matches/${matchId}/reactions`,
				{
					method: "POST",
					body: { emoji },
					headers: { "X-Device-Id": getDeviceId() },
				},
			);
			onChange(updated);
		} catch (e) {
			setError(e.message);
		}
	};

	return (
		<div className="reaction-bar">
			{reactions.map((r) => (
				<button
					type="button"
					key={r.emoji}
					className={`reaction${r.mine ? " mine" : ""}`}
					onClick={() => toggle(r.emoji)}
					aria-pressed={r.mine}
					title={r.mine ? "Remove your reaction" : "React"}
				>
					<span aria-hidden="true">{r.emoji}</span> {r.count}
				</button>
			))}
			<span className="reaction-add-wrap">
				<button
					type="button"
					className="reaction reaction-add"
					onClick={() => setPicking((p) => !p)}
					aria-expanded={picking}
					aria-label="Add a reaction"
					title="React"
				>
					☺︎+
				</button>
				{picking && (
					<span className="reaction-picker" role="menu">
						{REACTIONS.map((emoji) => (
							<button
								type="button"
								role="menuitem"
								key={emoji}
								onClick={() => toggle(emoji)}
							>
								{emoji}
							</button>
						))}
					</span>
				)}
			</span>
			{error && <span className="match-add-photo-error">{error}</span>}
		</div>
	);
};

// ── Comments ────────────────────────────────────────────────────────────

const Comments = ({ board, matchId, comments, onChange, onDelete }) => {
	const { savedPassword, remember, forget } = useBoardPassword(board);
	const [expanded, setExpanded] = useState(false);
	const [composing, setComposing] = useState(false);
	const [text, setText] = useState("");
	const [name, setName] = useState(getCommenterName);
	const [password, setPassword] = useState(savedPassword);
	const [needName, setNeedName] = useState(() => !getCommenterName());
	const [needPassword, setNeedPassword] = useState(!savedPassword);
	const [posting, setPosting] = useState(false);
	const [error, setError] = useState(null);

	const shown = expanded ? comments : comments.slice(-COMMENTS_SHOWN);
	const hidden = comments.length - shown.length;

	const post = async (e) => {
		e.preventDefault();
		if (!text.trim()) return;
		if (!name.trim()) {
			setError("Add your name so people know who's commenting.");
			return;
		}
		if (!password) {
			setNeedPassword(true);
			setError("Enter the leaderboard password to comment.");
			return;
		}
		setPosting(true);
		setError(null);
		try {
			await apiFetch(`/api/matches/${matchId}/comments`, {
				method: "POST",
				password,
				body: { author: name.trim(), body: text },
			});
			remember(password);
			setCommenterName(name.trim());
			setNeedName(false);
			setText("");
			setComposing(false);
			setNeedPassword(false);
			setExpanded(true);
			onChange();
		} catch (err) {
			if (err.status === 403) {
				forget();
				setPassword("");
				setNeedPassword(true);
			}
			setError(err.message);
		} finally {
			setPosting(false);
		}
	};

	return (
		<div className="comments">
			{hidden > 0 && (
				<button
					type="button"
					className="comments-more"
					onClick={() => setExpanded(true)}
				>
					View all {comments.length} comments
				</button>
			)}
			{shown.map((c) => (
				<div className="comment" key={c.id}>
					<span className="comment-text">
						<strong>{c.author}</strong> {c.body}
					</span>
					<span className="comment-meta">
						{timeAgo(c.createdAt)}
						<button
							type="button"
							onClick={() => onDelete(c)}
							aria-label={`Delete comment by ${c.author}`}
						>
							Delete
						</button>
					</span>
				</div>
			))}
			<form
				className={`comment-form${composing ? " open" : ""}`}
				onSubmit={post}
			>
				<textarea
					rows={composing ? 2 : 1}
					placeholder="Add a comment…"
					maxLength={500}
					value={text}
					onFocus={() => setComposing(true)}
					onChange={(e) => setText(e.target.value)}
					aria-label="Comment"
				/>
				{composing && (
					<div className="comment-form-row">
						{needName && (
							<input
								type="text"
								placeholder="Your name"
								maxLength={40}
								autoComplete="nickname"
								value={name}
								onChange={(e) => setName(e.target.value)}
								aria-label="Your name"
							/>
						)}
						{needPassword && (
							<input
								type="password"
								placeholder="Board password"
								autoComplete="current-password"
								value={password}
								onChange={(e) => setPassword(e.target.value)}
								aria-label="Leaderboard password"
							/>
						)}
						<button
							type="submit"
							disabled={posting || !text.trim()}
						>
							{posting ? "Posting…" : "Post"}
						</button>
					</div>
				)}
				{error && <div className="comment-error">{error}</div>}
			</form>
		</div>
	);
};

// ── Everything social on one match card ─────────────────────────────────

const MatchSocial = ({ board, matchId, social, onChange, onReactions }) => {
	const photos = social?.photos || [];
	const comments = social?.comments || [];
	const reactions = social?.reactions || [];
	const [viewing, setViewing] = useState(null); // photo index
	const [deleting, setDeleting] = useState(null); // { kind, item }

	return (
		<div className="match-social">
			{photos.length > 0 && (
				<PhotoGrid photos={photos} onOpen={setViewing} />
			)}
			<ReactionBar
				matchId={matchId}
				reactions={reactions}
				onChange={(r) => onReactions(matchId, r)}
			/>
			<Comments
				board={board}
				matchId={matchId}
				comments={comments}
				onChange={onChange}
				onDelete={(c) => setDeleting({ kind: "comment", item: c })}
			/>

			{viewing !== null && photos.length > 0 && (
				<PhotoLightbox
					photos={photos}
					start={viewing}
					onClose={() => setViewing(null)}
					onDelete={(p) => {
						// Close the viewer so the confirmation isn't hidden behind it.
						setViewing(null);
						setDeleting({ kind: "photo", item: p });
					}}
				/>
			)}

			{deleting && (
				<PasswordAction
					board={board}
					title={
						deleting.kind === "photo"
							? "Delete Photo"
							: "Delete Comment"
					}
					submitLabel="Delete"
					danger
					onClose={() => setDeleting(null)}
					run={(password) =>
						apiFetch(
							deleting.kind === "photo"
								? `/api/photos/${deleting.item.id}`
								: `/api/comments/${deleting.item.id}`,
							{ method: "DELETE", password },
						)
					}
					onDone={() => {
						if (deleting.kind === "photo") setViewing(null);
						setDeleting(null);
						onChange();
					}}
				>
					{deleting.kind === "photo" ? (
						<img
							className="delete-preview"
							src={photoUrl(deleting.item.id)}
							alt=""
						/>
					) : (
						<div className="modal-summary">
							<div className="modal-summary-date">
								{deleting.item.author}
							</div>
							<div className="modal-summary-text">
								{deleting.item.body}
							</div>
						</div>
					)}
					<p className="modal-text">This can't be undone.</p>
				</PasswordAction>
			)}
		</div>
	);
};

export default MatchSocial;
