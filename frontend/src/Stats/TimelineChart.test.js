import { render, screen } from "@testing-library/react";
import TimelineChart from "./TimelineChart";

// The sizes the backend sends (UsageStats.barName).
test.each([
	["hour", /^Mon,? 2 Mar,? 14:00$/],
	["day", /^Mon,? 2 Mar 2026$/],
	["month", "March 2026"],
])("charts and tabulates devices per %s", (barSize, label) => {
	const start = new Date(2026, 2, 2, 14).getTime();
	render(
		<TimelineChart
			barSize={barSize}
			timeline={[{ start, devices: 3, visits: 5 }]}
		/>,
	);
	expect(
		screen.getByLabelText(new RegExp(`Devices per ${barSize}`)),
	).toBeInTheDocument();
	expect(screen.getByText(label)).toBeInTheDocument();
});
