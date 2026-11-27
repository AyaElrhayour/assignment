import { cpLength, cpToUtf16 } from "./codePoints";

describe("cpToUtf16", () => {
  it("counts a character outside the BMP as one code point and two UTF-16 units", () => {
    expect(cpToUtf16("😀ab", 1)).toBe(2);
    expect(cpToUtf16("😀ab", 2)).toBe(3);
  });

  it("is the identity on plain text", () => {
    expect(cpToUtf16("abc", 0)).toBe(0);
    expect(cpToUtf16("abc", 3)).toBe(3);
  });

  it("handles several astral characters and accents before the offset", () => {
    const text = "é😀𝄞x";
    expect(cpToUtf16(text, 3)).toBe(text.indexOf("x"));
  });

  it("clamps offsets outside the text", () => {
    expect(cpToUtf16("😀ab", 99)).toBe(4);
    expect(cpToUtf16("😀ab", -1)).toBe(0);
  });
});

describe("cpLength", () => {
  it("counts code points", () => {
    expect(cpLength("😀 Age: 54")).toBe(9);
    expect(cpLength("")).toBe(0);
  });
});
