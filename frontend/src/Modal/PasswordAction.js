import React, { useState } from "react";
import Modal, { PasswordField } from "./Modal";
import useBoardPassword from "../useBoardPassword";

// A dialog for any action that needs the board password: shows `children`,
// a password field (pre-filled if remembered this session) and a submit
// button that calls run(password). Remembers the password when it works.
const PasswordAction = ({
	board,
	title,
	children,
	submitLabel,
	danger,
	validate,
	run,
	onClose,
	onDone,
}) => {
	const { savedPassword, remember, forget } = useBoardPassword(board);
	const [password, setPassword] = useState(savedPassword);
	const [saving, setSaving] = useState(false);
	const [error, setError] = useState(null);

	const submit = async () => {
		const problem = validate ? validate() : null;
		if (problem) {
			setError(problem);
			return;
		}
		if (!password) {
			setError("Enter the leaderboard password.");
			return;
		}
		setError(null);
		setSaving(true);
		try {
			const result = await run(password);
			remember(password);
			onDone(result);
		} catch (e) {
			if (e.status === 403) forget();
			setError(e.message);
			setSaving(false);
		}
	};

	return (
		<Modal title={title} onClose={onClose}>
			<div className="modal-body">
				{children}
				<PasswordField value={password} onChange={setPassword} />
				{error && <div className="modal-error">{error}</div>}
			</div>
			<button
				type="button"
				className={`modal-submit${danger ? " danger" : ""}`}
				onClick={submit}
				disabled={saving}
			>
				{saving ? "Saving…" : submitLabel}
			</button>
		</Modal>
	);
};

export default PasswordAction;
