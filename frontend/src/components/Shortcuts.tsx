const KEYS: [string, string][] = [
  ["j", "Next field"],
  ["k", "Previous field"],
  ["a", "Accept the selected field and move on"],
  ["r", "Reject the selected field and move on"],
  ["?", "Show or hide this list"],
  ["Esc", "Close"],
];

export function Shortcuts({ onClose }: { onClose: () => void }) {
  return (
    <div className="shortcuts" role="dialog" aria-modal="true" aria-label="Keyboard shortcuts">
      <h2>Keyboard shortcuts</h2>
      <dl>
        {KEYS.map(([key, action]) => (
          <div key={key} className="shortcut">
            <dt>
              <kbd>{key}</kbd>
            </dt>
            <dd>{action}</dd>
          </div>
        ))}
      </dl>
      <p className="shortcuts-note">Click a highlighted quote to select its field. Keys do nothing while you type.</p>
      <button type="button" className="button" onClick={onClose} autoFocus>
        Close
      </button>
    </div>
  );
}
