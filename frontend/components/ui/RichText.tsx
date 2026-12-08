// Draws a product description written with the admin editor's marks (lib/utils/richText.ts): paragraphs, bullet
// lists, bold, italic and struck-through words. Only React elements, never HTML, so it is safe for any text.
import { Fragment } from "react";
import { parseRichText, type Run } from "@/lib/utils/richText";

function Runs({ runs }: { runs: Run[] }) {
  return (
    <>
      {runs.map((r, i) => {
        let node: React.ReactNode = r.text;
        if (r.strike) node = <s>{node}</s>;
        if (r.italic) node = <em>{node}</em>;
        if (r.bold) node = <strong>{node}</strong>;
        return <Fragment key={i}>{node}</Fragment>;
      })}
    </>
  );
}

export function RichText({ text, className, paragraphClassName = "", listClassName = "" }: {
  text: string;
  className?: string;
  paragraphClassName?: string;
  listClassName?: string;
}) {
  return (
    <div className={className}>
      {parseRichText(text).map((block, b) =>
        block.kind === "paragraph" ? (
          <p key={b} className={paragraphClassName}>
            {block.lines.map((line, l) => (
              <Fragment key={l}>
                {l > 0 && <br />}
                <Runs runs={line} />
              </Fragment>
            ))}
          </p>
        ) : (
          <ul key={b} className={listClassName}>
            {block.items.map((item, i) => (
              <li key={i}>
                <Runs runs={item} />
              </li>
            ))}
          </ul>
        ),
      )}
    </div>
  );
}
