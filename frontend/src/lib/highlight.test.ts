import { segments } from "./highlight";

describe("segments", () => {
  it("turns code-point spans into UTF-16 slices", () => {
    expect(segments("😀 Age: 54", [{ start: 2, end: 9, key: "age" }])).toEqual([
      { text: "😀 ", keys: [] },
      { text: "Age: 54", keys: ["age"] },
    ]);
  });

  it("returns the whole text as one plain segment without spans", () => {
    expect(segments("plain text", [])).toEqual([{ text: "plain text", keys: [] }]);
  });

  it("gives overlapping parts every key that covers them", () => {
    expect(
      segments("500 mg daily", [
        { start: 0, end: 6, key: "dose" },
        { start: 4, end: 12, key: "unit" },
      ]),
    ).toEqual([
      { text: "500 ", keys: ["dose"] },
      { text: "mg", keys: ["dose", "unit"] },
      { text: " daily", keys: ["unit"] },
    ]);
  });

  it("joins the pieces back into the original text", () => {
    const text = "a😀b𝄞c d";
    const parts = segments(text, [
      { start: 1, end: 3, key: "x" },
      { start: 2, end: 6, key: "y" },
    ]);
    expect(parts.map((p) => p.text).join("")).toBe(text);
  });

  it("ignores empty, reversed and out-of-range spans", () => {
    expect(
      segments("abc", [
        { start: 1, end: 1, key: "empty" },
        { start: 2, end: 1, key: "reversed" },
        { start: 2, end: 50, key: "clamped" },
      ]),
    ).toEqual([
      { text: "ab", keys: [] },
      { text: "c", keys: ["clamped"] },
    ]);
  });

  it("keeps a key once when the same key covers a part twice", () => {
    expect(
      segments("abcd", [
        { start: 0, end: 3, key: "k" },
        { start: 1, end: 4, key: "k" },
      ]),
    ).toEqual([{ text: "abcd", keys: ["k"] }]);
  });
});
