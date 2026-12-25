import { render, screen } from "@testing-library/react";
import RailwayCosts from "./RailwayCosts";

const billingMonth = () =>
	Promise.resolve({
		from: "2026-12-10",
		until: "2027-01-10",
		soFar: 2.516,
		projected: 4.28,
		lastMonth: 6.54,
	});
const none = () => Promise.resolve(null);
const show = (label, loadPeriod, loadBillingMonth = billingMonth) => (
	<RailwayCosts
		periodLabel={label}
		loadPeriod={loadPeriod}
		loadBillingMonth={loadBillingMonth}
	/>
);

test("shows the chosen period's costs, and follows a change of period", async () => {
	const today = () =>
		Promise.resolve({
			from: "2026-12-25T00:00:00Z",
			limited: false,
			total: 0.18,
			services: [{ name: "frontend", dollars: 0.004 }],
		});
	const { rerender } = render(show("Today", today));
	expect(await screen.findByText("$0.18")).toBeInTheDocument();
	expect(screen.getByText("under $0.01")).toBeInTheDocument();
	expect(await screen.findByText("$2.52")).toBeInTheDocument();
	expect(screen.queryByText(/Only since/)).not.toBeInTheDocument();

	const max = () =>
		Promise.resolve({
			from: "2026-09-26T12:00:00Z",
			limited: true,
			total: 21.24,
			services: [{ name: "leaderboard", dollars: 17 }],
		});
	rerender(show("Max", max));
	expect(await screen.findByText("$21.24")).toBeInTheDocument();
	expect(screen.getByText(/Only since 26 Sep/)).toBeInTheDocument();
	expect(screen.queryByText("$0.18")).not.toBeInTheDocument();
});

test("explains itself when there's no token, or Railway can't be reached", async () => {
	const { rerender } = render(show("Today", none, none));
	expect(await screen.findByText(/APP_RAILWAY_TOKEN/)).toBeInTheDocument();
	const failing = () => Promise.reject(new Error("Couldn't get costs"));
	rerender(show("Today", failing, none));
	expect(await screen.findByText("Couldn't get costs")).toBeInTheDocument();
});
