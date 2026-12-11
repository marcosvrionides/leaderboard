import React from "react";
import { RANK_BY } from "../stats";

// Short names for the buttons; RANK_BY titles are used for hover text.
const LABELS = { elo: "Elo", matchWins: "Matches", gameWins: "Games" };

/**
 * Lets any viewer re-sort the standings for themselves. The board's default
 * (set by the owner from Manage) is marked; other choices only affect this
 * viewer, and reset when they leave the page.
 */
const SortPicker = ({ rankBy, boardDefault, onChange }) => (
	<div className="sort-picker">
		<span className="sort-picker-label" id="sort-picker-label">
			Sort by
		</span>
		<div
			className="sort-picker-options"
			role="radiogroup"
			aria-labelledby="sort-picker-label"
		>
			{Object.values(RANK_BY).map((o) => {
				const selected = rankBy === o.id;
				const isDefault = boardDefault === o.id;
				return (
					<button
						key={o.id}
						type="button"
						role="radio"
						aria-checked={selected}
						className={`sort-option${selected ? " selected" : ""}`}
						onClick={() => onChange(o.id)}
						title={`${o.title}${isDefault ? " (this board's default)" : ""}`}
					>
						{LABELS[o.id]}
						{isDefault && (
							<span className="sort-default-dot" aria-hidden="true" />
						)}
						{isDefault && (
							<span className="visually-hidden"> (default)</span>
						)}
					</button>
				);
			})}
		</div>
		{rankBy !== boardDefault && (
			<span className="sort-picker-note">Only changes your view</span>
		)}
	</div>
);

export default SortPicker;
