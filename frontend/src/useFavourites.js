import { useState, useCallback } from "react";
import { trackAction } from "./analytics";

const STORAGE_KEY = "lb_favourites";

const loadFavourites = () => {
	try {
		const raw = localStorage.getItem(STORAGE_KEY);
		return raw ? JSON.parse(raw) : [];
	} catch {
		return [];
	}
};

export const useFavourites = () => {
	const [favourites, setFavourites] = useState(loadFavourites);

	const toggleFavourite = useCallback(
		(name) => {
			trackAction(
				favourites.includes(name)
					? "favourite-removed"
					: "favourite-added",
			);
			setFavourites((prev) => {
				const next = prev.includes(name)
					? prev.filter((n) => n !== name)
					: [...prev, name];
				localStorage.setItem(STORAGE_KEY, JSON.stringify(next));
				return next;
			});
		},
		[favourites],
	);

	const isFavourite = useCallback(
		(name) => favourites.includes(name),
		[favourites],
	);

	return { favourites, toggleFavourite, isFavourite };
};
