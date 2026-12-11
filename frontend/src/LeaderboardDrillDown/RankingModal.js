import React, { useState } from "react";
import Modal, { PasswordField } from "../Modal/Modal";
import { apiFetch, seg } from "../api";
import useBoardPassword from "../useBoardPassword";
import { RANK_BY, rankOption } from "../stats";

// Owner setting: the order everyone sees the standings in by default.
// Viewers can still re-sort for themselves (SortPicker).
const RankingModal = ({ board, rankBy, onClose, onSaved }) => {
	const current = rankOption(rankBy).id;
	const { savedPassword, remember, forget } = useBoardPassword(board);
	const [choice, setChoice] = useState(current);
	const [password, setPassword] = useState(savedPassword);
	const [saving, setSaving] = useState(false);
	const [error, setError] = useState(null);
	const changed = choice !== current;

	const save = async () => {
		if (!changed) {
			onClose();
			return;
		}
		if (!password) {
			setError("Enter the leaderboard password.");
			return;
		}
		setError(null);
		setSaving(true);
		try {
			await apiFetch(`/api/leaderboards/${seg(board)}/ranking`, {
				method: "PUT",
				password,
				body: { rankBy: choice },
			});
			remember(password);
			onSaved(choice);
		} catch (e) {
			if (e.status === 403) forget();
			setError(e.message);
			setSaving(false);
		}
	};

	return (
		<Modal title="Default ranking" onClose={onClose}>
			<div className="modal-body">
				<p className="modal-text">
					How everyone sees the standings, the leader on the home
					page, TV mode and season champions. Anyone can still
					re-sort the standings for themselves.
				</p>
				<div
					className="choice-list"
					role="radiogroup"
					aria-label="Default ranking"
				>
					{Object.values(RANK_BY).map((o) => (
						<label
							key={o.id}
							className={`choice${choice === o.id ? " selected" : ""}`}
						>
							<input
								type="radio"
								name="rank-by"
								checked={choice === o.id}
								onChange={() => setChoice(o.id)}
							/>
							<span>
								<strong>{o.title}</strong>
								<span>{o.description}</span>
							</span>
						</label>
					))}
				</div>
				{changed && (
					<PasswordField value={password} onChange={setPassword} />
				)}
				{error && <div className="modal-error">{error}</div>}
			</div>
			<button
				type="button"
				className="modal-submit"
				onClick={save}
				disabled={saving}
			>
				{saving ? "Saving…" : changed ? "Save" : "Done"}
			</button>
		</Modal>
	);
};

export default RankingModal;
