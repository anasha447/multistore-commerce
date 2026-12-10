// Product descriptions are plain text with a few marks, written in the admin's editor:
//   **bold**   *italic*   ~~struck through~~   a line starting "- " is a bullet   a blank line starts a new paragraph
// They are parsed here into blocks and runs, and drawn as React elements (components/ui/RichText.tsx), never as HTML,
// so a description can only ever be text. A description with no marks reads exactly as before.

export interface Run {
  text: string;
  bold?: boolean;
  italic?: boolean;
  strike?: boolean;
}

export type Block = { kind: "paragraph"; lines: Run[][] } | { kind: "list"; items: Run[][] };

type Style = Pick<Run, "bold" | "italic" | "strike">;

// The longest marker first, so "**" is never read as two "*".
// A single "*" marks italic only when it does not touch a letter or digit outside, so "2*3" stays as written.
const MARK = /(\*\*(?=\S)[\s\S]*?\S\*\*|~~(?=\S)[\s\S]*?\S~~|(?<![\w*])\*(?=[^\s*])[^*]*?[^\s*]\*(?![\w*])|\*\*\S\*\*|~~\S~~|(?<![\w*])\*[^\s*]\*(?![\w*]))/;

function runs(text: string, style: Style = {}): Run[] {
  const out: Run[] = [];
  for (const part of text.split(MARK)) {
    if (!part) continue;
    if (part.startsWith("**") && part.endsWith("**") && part.length > 4) out.push(...runs(part.slice(2, -2), { ...style, bold: true }));
    else if (part.startsWith("~~") && part.endsWith("~~") && part.length > 4) out.push(...runs(part.slice(2, -2), { ...style, strike: true }));
    else if (part.startsWith("*") && part.endsWith("*") && part.length > 2) out.push(...runs(part.slice(1, -1), { ...style, italic: true }));
    else out.push({ text: part, ...style });
  }
  return out;
}

const BULLET = /^\s*[-•]\s+/;

export function parseRichText(source: string): Block[] {
  const blocks: Block[] = [];
  for (const chunk of source.replace(/\r\n?/g, "\n").split(/\n\s*\n/)) {
    const lines = chunk.split("\n").filter((l) => l.trim() !== "");
    let paragraph: string[] = [];
    let list: string[] = [];
    const flush = () => {
      if (paragraph.length) blocks.push({ kind: "paragraph", lines: paragraph.map((l) => runs(l.trim())) });
      if (list.length) blocks.push({ kind: "list", items: list.map((l) => runs(l.trim())) });
      paragraph = [];
      list = [];
    };
    for (const line of lines) {
      if (BULLET.test(line)) {
        if (paragraph.length) flush();
        list.push(line.replace(BULLET, ""));
      } else {
        if (list.length) flush();
        paragraph.push(line);
      }
    }
    flush();
  }
  return blocks;
}

/** The description without its marks, on one line: for a page's meta description and anywhere only text fits. */
export function plainText(source: string): string {
  return parseRichText(source)
    .flatMap((block) => (block.kind === "paragraph" ? block.lines : block.items))
    .map((line) => line.map((r) => r.text).join(""))
    .join(" ")
    .replace(/\s+/g, " ")
    .trim();
}
