import assert from "node:assert/strict";
import { readdirSync, readFileSync } from "node:fs";
import { describe, test } from "node:test";

const read = (path: string) => readFileSync(new URL(path, import.meta.url), "utf8");

/** A loaded image or a link in a reply could carry private text to another server. */
describe("a reply", () => {
  test("is drawn with plain elements only", () => {
    const view = read("./Chat.tsx").split("function MessageView(")[1];
    assert.ok(view, "MessageView was renamed: check its replacement here");
    const elements = new Set([...view.matchAll(/<([A-Za-z][\w.]*)/g)].map((match) => match[1]));
    assert.deepEqual([...elements].sort(), ["Sources", "div", "p", "span"]);
    assert.match(view, /<p className="[^"]*">\{message\.text\}<\/p>/);
  });

  test("can be continued after an interruption with an icon that has a text", () => {
    const view = read("./Chat.tsx").split("function Interrupted(")[1].split("function MessageView(")[0];
    assert.match(view, /<svg\s+aria-hidden="true"/);
    assert.match(view, /<\/svg>\s+Continue\s+<\/button>/);
  });

  test("shows a source as text, with Gmail as the only link", () => {
    const view = read("./Sources.tsx");
    const elements = new Set([...view.split("function SourceItem(")[1].matchAll(/<([a-z][\w.]*)[\s>]/g)].map((match) => match[1]));
    assert.deepEqual([...elements].sort(), ["a", "button", "div", "p"]);
    assert.deepEqual(view.match(/href=\S+/g), ["href={view.gmailUrl}"]);
  });

  test("shows an email as text, and its only link is the sign-in", () => {
    const view = read("./EmailCard.tsx");
    assert.deepEqual(view.match(/href=\S+/g), ["href={signInUrl}"]);
    assert.doesNotMatch(view, /<(img|iframe|object)/);
  });

  test("comes from the saved conversation after a reload", () => {
    assert.match(read("../app/chat/page.tsx"), /<Chat [^>]*latest=\{latest\}/);
    assert.match(read("./Chat.tsx"), /useReducer\(reduce, latest, openConversation\)/);
  });

  test("never becomes HTML", () => {
    for (const folder of ["./", "../app/", "../app/chat/"]) {
      for (const file of readdirSync(new URL(folder, import.meta.url)).filter((name) => name.endsWith(".tsx"))) {
        assert.doesNotMatch(read(folder + file), /dangerouslySetInnerHTML|innerHTML|<iframe/, file);
      }
    }
  });
});
