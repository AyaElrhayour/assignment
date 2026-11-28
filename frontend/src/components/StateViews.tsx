import { FLAG, flagLabel, splitFlags } from "../lib/flags";

export function Loading({ label }: { label: string }) {
  return (
    <div className="skeleton" role="status" aria-busy="true" aria-label={label}>
      <span className="skeleton-line" />
      <span className="skeleton-line" />
      <span className="skeleton-line skeleton-short" />
    </div>
  );
}

interface ErrorProps {
  title: string;
  message: string;
  onRetry: () => void;
}

export function ErrorState({ title, message, onRetry }: ErrorProps) {
  return (
    <div className="error-state" role="alert">
      <h2>{title}</h2>
      <p>{message}</p>
      <button type="button" className="button" onClick={onRetry}>
        Try again
      </button>
    </div>
  );
}

const EXPLANATIONS: Record<string, string> = {
  [FLAG.unsupportedFormat]: "This file has no text to extract from, so it was not sent to the model.",
  [FLAG.extractionFailed]: "Extraction failed for this document after a retry. Nothing was guessed.",
  [FLAG.noAdverseEvent]: "The document describes no adverse event.",
};
const DEFAULT_EXPLANATION = "The document does not describe a case with all four minimum elements.";

export function NoCases({ flags }: { flags: string[] }) {
  const { codes, reason } = splitFlags(flags);
  const explanation = codes.map((c) => EXPLANATIONS[c]).find(Boolean) ?? DEFAULT_EXPLANATION;
  return (
    <div className="no-case">
      <h3>No reportable case</h3>
      <p>{explanation}</p>
      {reason && <p className="no-case-reason">{reason}</p>}
      {codes.length > 0 && (
        <ul className="flags">
          {codes.map((f) => (
            <li key={f} className="flag">
              {flagLabel(f)}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function InjectionWarning({ flags }: { flags: string[] }) {
  if (!flags.includes(FLAG.possiblePromptInjection)) {
    return null;
  }
  return (
    <div className="banner banner-warning" role="note">
      <strong>Contains text addressed to automated systems.</strong> It was treated as data, not as instructions.
      A value supported only by that text was set to unknown.
    </div>
  );
}
