export const FLAG = {
  noAdverseEvent: "no_adverse_event",
  possiblePromptInjection: "possible_prompt_injection",
  unsupportedFormat: "unsupported_format",
  extractionFailed: "extraction_failed",
} as const;

const REASON_PREFIX = "no_case_reason:";

export interface SplitFlags {
  codes: string[];
  reason: string | null;
}

/** The backend writes the model's no-case reason as a free-text flag; show it as a sentence, not a chip. */
export function splitFlags(flags: string[]): SplitFlags {
  const reasonFlag = flags.find((f) => f.startsWith(REASON_PREFIX));
  return {
    codes: flags.filter((f) => f !== reasonFlag),
    reason: reasonFlag ? reasonFlag.slice(REASON_PREFIX.length).trim() || null : null,
  };
}

export function flagLabel(flag: string): string {
  return flag.replaceAll("_", " ");
}
