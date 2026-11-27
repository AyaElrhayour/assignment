/** Provenance offsets are Unicode code points; JavaScript strings index UTF-16 units. */
export function cpToUtf16(text: string, cp: number): number {
  let units = 0;
  let seen = 0;
  for (const ch of text) {
    if (seen >= cp) {
      return units;
    }
    units += ch.length;
    seen++;
  }
  return units;
}

export function cpLength(text: string): number {
  return [...text].length;
}
