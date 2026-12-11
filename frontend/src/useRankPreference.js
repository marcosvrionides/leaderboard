import { useCallback, useState } from "react";
import { rankOption } from "./stats";

/**
 * A viewer's own sort order for a board's standings. It isn't saved
 * anywhere: it lasts while the page is open and resets to the board's
 * default (set by the owner from Manage) when they leave or reload.
 *
 * Returns { rankBy, boardDefault, isDefault, setRankBy }. Choosing the
 * board's default clears the override, so the viewer follows the default.
 */
const useRankPreference = (boardRankBy) => {
	const boardDefault = rankOption(boardRankBy).id;
	const [own, setOwn] = useState(null);
	const rankBy = own || boardDefault;

	const setRankBy = useCallback(
		(value) => setOwn(value === boardDefault ? null : rankOption(value).id),
		[boardDefault],
	);

	return {
		rankBy,
		boardDefault,
		isDefault: rankBy === boardDefault,
		setRankBy,
	};
};

export default useRankPreference;
