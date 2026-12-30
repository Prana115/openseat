import { describe, expect, it } from "vitest";
import { formatCountdown, formatDuration } from "./format";
import { availability, seatMap } from "./seats";

const event = (confirmed: number, offered: number, waitlisted: number) =>
  ({ capacity: 3, confirmed, offered, waitlisted });

describe("seatMap", () => {
  it("draws one square per seat, then the line behind them", () => {
    expect(seatMap(event(1, 1, 0))).toEqual(["confirmed", "offered", "open"]);
    expect(seatMap(event(3, 0, 2))).toEqual(["confirmed", "confirmed", "confirmed", "waiting", "waiting"]);
  });
});

describe("availability", () => {
  it("does not count a seat on offer as free", () => {
    expect(availability(event(2, 0, 0))).toBe("1 seat left");
    expect(availability(event(2, 1, 0))).toBe("Full, you would be first in line");
    expect(availability(event(2, 1, 4))).toBe("Full, 4 in line");
  });
});

describe("time", () => {
  it("counts down in the two largest units and stops at zero", () => {
    expect(formatCountdown(3_900_000)).toBe("1 h 05 min");
    expect(formatCountdown(249_000)).toBe("4 min 09 s");
    expect(formatCountdown(-5)).toBe("0 s");
  });
  it("names durations in hours when they are whole", () => {
    expect(formatDuration(60)).toBe("1 hour");
    expect(formatDuration(120)).toBe("2 hours");
    expect(formatDuration(90)).toBe("90 minutes");
  });
});
