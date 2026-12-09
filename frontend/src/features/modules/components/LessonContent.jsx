import { Fragment } from "react";
import { parseInlineTokens, parseLessonBlocks } from "../lib/lessonContent";

function InlineText({ text }) {
  const tokens = parseInlineTokens(text);
  return tokens.map((token, idx) => {
    if (token.type === "strong") return <strong key={idx}>{token.value}</strong>;
    if (token.type === "em") return <em key={idx}>{token.value}</em>;
    if (token.type === "code") return <code key={idx} className="lesson-inline-code">{token.value}</code>;
    return <Fragment key={idx}>{token.value}</Fragment>;
  });
}

export default function LessonContent({ text }) {
  const blocks = parseLessonBlocks(text);
  if (!blocks.length) return null;

  return (
    <div className="lesson-body">
      {blocks.map((block, index) => {
        if (block.type === "heading") {
          const Tag = block.level === 1 ? "h4" : "h5";
          return (
            <Tag key={index} className={`lesson-content-heading is-level-${block.level}`}>
              <InlineText text={block.text} />
            </Tag>
          );
        }
        if (block.type === "ul") {
          return (
            <ul key={index} className="lesson-content-list">
              {block.items.map((item, itemIdx) => (
                <li key={itemIdx}><InlineText text={item} /></li>
              ))}
            </ul>
          );
        }
        if (block.type === "ol") {
          return (
            <ol key={index} className="lesson-content-list">
              {block.items.map((item, itemIdx) => (
                <li key={itemIdx}><InlineText text={item} /></li>
              ))}
            </ol>
          );
        }
        return (
          <p key={index}>
            <InlineText text={block.text} />
          </p>
        );
      })}
    </div>
  );
}
