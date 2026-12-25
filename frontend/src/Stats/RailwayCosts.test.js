import { render, screen } from "@testing-library/react";
import RailwayCosts from "./RailwayCosts";

test("shows this month's costs by service", async () => {
	const load = () =>
		Promise.resolve({
			from: "2026-12-10",
			until: "2027-01-10",
			soFar: 2.516,
			projected: 4.28,
			lastMonth: 6.54,
			services: [
				{ name: "leaderboard", dollars: 2.05 },
				{ name: "frontend", dollars: 0.004 },
			],
		});
	render(<RailwayCosts load={load} />);
	expect(await screen.findByText("$2.52")).toBeInTheDocument();
	expect(screen.getByText("billing month 10 Dec – 10 Jan")).toBeInTheDocument();
	expect(screen.getByText("under $0.01")).toBeInTheDocument();
});

test("explains itself when there's no token, or Railway can't be reached", async () => {
	const none = () => Promise.resolve(null);
	const { rerender } = render(<RailwayCosts load={none} />);
	expect(await screen.findByText(/APP_RAILWAY_TOKEN/)).toBeInTheDocument();
	const failing = () => Promise.reject(new Error("Couldn't get costs"));
	rerender(<RailwayCosts load={failing} />);
	expect(await screen.findByText("Couldn't get costs")).toBeInTheDocument();
});
