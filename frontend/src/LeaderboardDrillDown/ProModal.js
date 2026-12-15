import React, { useState } from "react";
import Modal, { PasswordField } from "../Modal/Modal";
import { apiFetch, seg } from "../api";
import useBoardPassword from "../useBoardPassword";
import { PRO_FEATURES } from "../billing";

const longDate = (ms) =>
	new Date(ms).toLocaleDateString("en-GB", {
		day: "numeric",
		month: "long",
		year: "numeric",
	});

// Upgrade a board to Pro (Stripe Checkout), or manage its subscription
// (Stripe's customer portal). Both need the board password.
const ProModal = ({ board, details, config, onClose }) => {
	const { savedPassword, remember, forget } = useBoardPassword(board);
	const [password, setPassword] = useState(savedPassword);
	const intervals = [
		config.yearly && {
			id: "year",
			label: config.yearly,
			hint: config.monthly ? "Best value" : null,
		},
		config.monthly && { id: "month", label: config.monthly, hint: null },
	].filter(Boolean);
	const [interval, setPeriod] = useState(intervals[0]?.id);
	const [busy, setBusy] = useState(false);
	const [error, setError] = useState(null);
	const pro = details.pro;

	const go = async (path, body) => {
		if (!password) {
			setError("Enter the leaderboard password.");
			return;
		}
		setError(null);
		setBusy(true);
		try {
			const { url } = await apiFetch(
				`/api/leaderboards/${seg(board)}/billing/${path}`,
				{ method: "POST", password, body },
			);
			remember(password);
			window.location.assign(url);
		} catch (e) {
			if (e.status === 403) forget();
			setError(e.message);
			setBusy(false);
		}
	};

	return (
		<Modal title="Leaderboards Pro" onClose={onClose}>
			<div className="modal-body">
				{pro ? (
					<p className="pro-status">
						<span className="pro-badge">PRO</span>{" "}
						{details.proUntil
							? `${board} has Pro until ${longDate(details.proUntil)}. It won't renew.`
							: `${board} has Pro. Thanks for supporting Leaderboards!`}
					</p>
				) : (
					<p className="pro-intro">
						Everything you use today stays free. Pro adds a few
						extras for clubs, pubs and offices, for this board.
					</p>
				)}
				<ul className="pro-features">
					{PRO_FEATURES.map((f) => (
						<li key={f.title}>
							<span
								className="pro-feature-icon"
								aria-hidden="true"
							>
								{f.icon}
							</span>
							<span>
								<strong>{f.title}</strong>
								<span>{f.text}</span>
							</span>
						</li>
					))}
				</ul>
				{!pro && intervals.length > 0 && (
					<div
						className="choice-list pro-intervals"
						role="radiogroup"
						aria-label="Billing period"
					>
						{intervals.map((o) => (
							<label
								key={o.id}
								className={`choice${interval === o.id ? " selected" : ""}`}
							>
								<input
									type="radio"
									name="interval"
									checked={interval === o.id}
									onChange={() => setPeriod(o.id)}
								/>
								<span>
									<strong>{o.label}</strong>
									{o.hint && <span>{o.hint}</span>}
								</span>
							</label>
						))}
					</div>
				)}
				{(!pro || details.hasSubscription) && (
					<PasswordField value={password} onChange={setPassword} />
				)}
				{!pro && (
					<p className="pro-small">
						Payments are handled by Stripe. Cancel any time and Pro
						stays on until the end of the period you've paid for.
					</p>
				)}
				{error && <div className="modal-error">{error}</div>}
			</div>
			{!pro ? (
				<button
					type="button"
					className="modal-submit"
					onClick={() => go("checkout", { interval })}
					disabled={busy}
				>
					{busy ? "Opening checkout…" : "Continue to payment"}
				</button>
			) : details.hasSubscription ? (
				<button
					type="button"
					className="modal-submit"
					onClick={() => go("portal")}
					disabled={busy}
				>
					{busy ? "Opening…" : "Manage subscription"}
				</button>
			) : (
				<button
					type="button"
					className="modal-submit"
					onClick={onClose}
				>
					Done
				</button>
			)}
		</Modal>
	);
};

export default ProModal;
