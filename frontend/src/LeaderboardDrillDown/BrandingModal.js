import React, { useRef, useState } from "react";
import Modal, { PasswordField } from "../Modal/Modal";
import { apiFetch, seg } from "../api";
import useBoardPassword from "../useBoardPassword";
import { ACCENTS, logoUrl } from "../billing";

const MAX_BYTES = 6 * 1024 * 1024;

// Pro: a board's accent colour and logo.
const BrandingModal = ({ board, details, onClose, onSaved }) => {
	const { savedPassword, remember, forget } = useBoardPassword(board);
	const [password, setPassword] = useState(savedPassword);
	const [accent, setAccent] = useState(details.accent || "gold");
	const [file, setFile] = useState(null);
	const [preview, setPreview] = useState(null);
	const [removeLogo, setRemoveLogo] = useState(false);
	const [saving, setSaving] = useState(false);
	const [error, setError] = useState(null);
	const fileInput = useRef(null);

	const currentLogo =
		!removeLogo && details.logoVersion
			? logoUrl(board, details.logoVersion)
			: null;
	const shownLogo = preview || currentLogo;

	const pick = (e) => {
		const f = e.target.files?.[0];
		e.target.value = "";
		if (!f) return;
		if (!["image/png", "image/jpeg"].includes(f.type)) {
			setError("Choose a PNG or JPEG image.");
			return;
		}
		if (f.size > MAX_BYTES) {
			setError("Logos must be under 6 MB.");
			return;
		}
		setError(null);
		setFile(f);
		setRemoveLogo(false);
		setPreview(URL.createObjectURL(f));
	};

	const save = async () => {
		const accentChanged = accent !== (details.accent || "gold");
		if (!accentChanged && !file && !removeLogo) {
			onClose();
			return;
		}
		if (!password) {
			setError("Enter the leaderboard password.");
			return;
		}
		setError(null);
		setSaving(true);
		const base = `/api/leaderboards/${seg(board)}`;
		try {
			if (accentChanged) {
				await apiFetch(`${base}/branding`, {
					method: "PUT",
					password,
					body: { accent },
				});
			}
			if (file) {
				await apiFetch(`${base}/logo`, {
					method: "PUT",
					password,
					file,
				});
			} else if (removeLogo) {
				await apiFetch(`${base}/logo`, { method: "DELETE", password });
			}
			remember(password);
			onSaved();
		} catch (e) {
			if (e.status === 403) forget();
			setError(e.message);
			setSaving(false);
		}
	};

	return (
		<Modal title="Branding" onClose={onClose}>
			<div className="modal-body">
				<div className="form-field">
					<label>Logo</label>
					<div className="branding-logo-row">
						<div className="branding-logo-preview">
							{shownLogo ? (
								<img src={shownLogo} alt="Board logo" />
							) : (
								<span aria-hidden="true">🏆</span>
							)}
						</div>
						<div className="branding-logo-buttons">
							<button
								type="button"
								className="branding-button"
								onClick={() => fileInput.current?.click()}
							>
								{shownLogo ? "Change logo" : "Upload logo"}
							</button>
							{shownLogo && (
								<button
									type="button"
									className="branding-button subtle"
									onClick={() => {
										setFile(null);
										setPreview(null);
										setRemoveLogo(
											Boolean(details.logoVersion),
										);
									}}
								>
									Remove
								</button>
							)}
						</div>
						<input
							ref={fileInput}
							type="file"
							accept="image/png,image/jpeg"
							hidden
							onChange={pick}
							data-testid="logo-input"
						/>
					</div>
					<span className="branding-hint">
						A square PNG with a transparent background looks best.
					</span>
				</div>
				<div className="form-field">
					<label id="accent-label">Accent colour</label>
					<div
						className="accent-swatches"
						role="radiogroup"
						aria-labelledby="accent-label"
					>
						{ACCENTS.map((a) => (
							<button
								key={a.id}
								type="button"
								role="radio"
								aria-checked={accent === a.id}
								aria-label={a.label}
								title={a.label}
								className={`accent-swatch${accent === a.id ? " selected" : ""}`}
								style={{ "--swatch": a.swatch }}
								onClick={() => setAccent(a.id)}
							/>
						))}
					</div>
				</div>
				<PasswordField value={password} onChange={setPassword} />
				{error && <div className="modal-error">{error}</div>}
			</div>
			<button
				type="button"
				className="modal-submit"
				onClick={save}
				disabled={saving}
			>
				{saving ? "Saving…" : "Save"}
			</button>
		</Modal>
	);
};

export default BrandingModal;
