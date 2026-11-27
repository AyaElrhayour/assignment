# UI design prompt

Used for the design pass of the review screen (Task 15). Saved verbatim for `NOTES.md`.

---

Design a single-screen review tool for pharmacovigilance case intake. A safety reviewer checks values that a
language model extracted from adverse-reaction reports, field by field, against the source text. They use it for
hours, so it must be calm, dense and fast to scan, not decorative.

Data the screen shows (all of it comes from an API; nothing is hard-coded):
- A list of source documents: title, id, number of cases, document flags (for example "multiple patients",
  "no adverse event", "possible prompt injection", "unsupported format").
- The selected document's full plain text (letters, emails, discharge summaries; up to a few pages).
- For the selected case of that document, every field of a catalog, grouped into catalog sections in catalog
  order. Each field has a label, a type (text, whole number, decimal, date, single choice, multiple choice,
  list of text), a status (extracted, unknown, conflict), for extracted values a confidence (high, medium, low),
  one or more quotes with character offsets into the text, and sometimes a note.
- A document can have several cases (one per patient), or none.

Layout: three columns on a laptop screen: document list (narrow), document text (widest, readable line length),
field panel (medium). Below 900px wide, the three become tabs. Case tabs sit at the top of the field panel only
when there is more than one case.

Interaction: selecting a field highlights all of its quotes in the text and scrolls the first one into view.
Quotes of every field are faintly marked so the reviewer sees what has been cited; the selected field's quotes are
strongly marked. The selection lives in the URL so a reviewer can share a link to one field.

Visual rules:
- Risk first. A reviewer must spot conflict, unknown and low-confidence values at a glance. Status is shown by
  text plus shape (an icon or outline style), never by colour alone; must pass WCAG AA contrast in light and dark.
- Values are shown with controls that match their type (select, multi-choice chips, date input, number input,
  tag list, text input), read-only for now, so editing can be added later without a redesign.
- Design tokens: a type scale (4 to 5 steps), a spacing scale, a neutral palette and a status palette, each with
  light and dark values. System font stack; tabular numerals for numbers and dates; the document text in a
  readable serif or the system UI font at a comfortable line height.
- The highlight colour must keep the document text readable in both themes.
- Motion only for state changes, 150ms or less, and none under prefers-reduced-motion.
- Document text is shown as plain text exactly as given (no HTML rendering), preserving line breaks.

Deliver: the token set, the layout, and the look of a field row in each state (extracted high / medium / low,
unknown with note, conflict with candidates in the note), of a document list item with flags, and of the
highlighted text.
