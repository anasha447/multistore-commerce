"use client";

// The product description editor: the whole text in a box that grows with it, a toolbar that marks the selected words
// bold, italic or struck through or turns the selected lines into bullets. The product page draws the marks
// (components/ui/RichText.tsx). What is saved is plain text with the marks (lib/utils/richText.ts).
import { useEffect, useId, useRef } from "react";

const MAX = 4000; // the contract's limit on a product or variation description

type Mark = { label: string; title: string; open: string; close: string; style?: React.CSSProperties };

const MARKS: Mark[] = [
  { label: "B", title: "Bold", open: "**", close: "**", style: { fontWeight: 800 } },
  { label: "I", title: "Italic", open: "*", close: "*", style: { fontStyle: "italic" } },
  { label: "S", title: "Strike through", open: "~~", close: "~~", style: { textDecoration: "line-through" } },
];

const PLACEHOLDER = "What it's made of, how it fits, where it has been. A blank line starts a new paragraph.";

export function DescriptionEditor({ value, onChange, placeholder = PLACEHOLDER }: {
  value: string;
  onChange: (value: string) => void;
  placeholder?: string;
}) {
  const ref = useRef<HTMLTextAreaElement>(null);
  const id = useId();

  // grow with the text, so the whole description is always in view
  useEffect(() => {
    const box = ref.current;
    if (!box) return;
    box.style.height = "auto";
    box.style.height = `${box.scrollHeight + 2}px`;
  }, [value]);

  /** Replace the selection with `next`, keeping these characters selected afterwards. */
  const apply = (next: string, selectFrom: number, selectTo: number) => {
    onChange(next);
    requestAnimationFrame(() => {
      const box = ref.current;
      if (!box) return;
      box.focus();
      box.setSelectionRange(selectFrom, selectTo);
    });
  };

  const wrap = ({ open, close }: Mark) => {
    const box = ref.current;
    if (!box) return;
    const { selectionStart: a, selectionEnd: b } = box;
    const chosen = value.slice(a, b);
    // marked already: take the marks off again
    if (value.slice(a - open.length, a) === open && value.slice(b, b + close.length) === close) {
      apply(value.slice(0, a - open.length) + chosen + value.slice(b + close.length), a - open.length, b - open.length);
      return;
    }
    const word = chosen || "text";
    apply(value.slice(0, a) + open + word + close + value.slice(b), a + open.length, a + open.length + word.length);
  };

  const bullets = () => {
    const box = ref.current;
    if (!box) return;
    const start = value.lastIndexOf("\n", box.selectionStart - 1) + 1;
    const endAt = value.indexOf("\n", box.selectionEnd);
    const end = endAt === -1 ? value.length : endAt;
    const lines = value.slice(start, end).split("\n");
    const allBullets = lines.every((l) => /^\s*-\s+/.test(l));
    const next = lines.map((l) => (allBullets ? l.replace(/^\s*-\s+/, "") : `- ${l.replace(/^\s*-\s+/, "")}`)).join("\n");
    apply(value.slice(0, start) + next + value.slice(end), start, start + next.length);
  };

  return (
    <div className="desc-editor">
      <div className="desc-toolbar" role="toolbar" aria-label="Format the description" aria-controls={id}>
        {MARKS.map((m) => (
          <button key={m.title} type="button" className="desc-tool" title={m.title} aria-label={m.title} style={m.style} onClick={() => wrap(m)}>
            {m.label}
          </button>
        ))}
        <button type="button" className="desc-tool" title="Bullet list" aria-label="Bullet list" onClick={bullets}>
          •
        </button>
        <span className="desc-count">
          {value.length} / {MAX}
        </span>
      </div>
      <textarea
        id={id}
        ref={ref}
        className="text-input desc-text"
        value={value}
        maxLength={MAX}
        rows={6}
        onChange={(e) => onChange(e.target.value)}
        placeholder={placeholder}
      />
    </div>
  );
}
