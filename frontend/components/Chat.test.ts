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
    assert.deepEqual([...elements].sort(), ["div", "p", "span"]);
    assert.match(view, /<p className="[^"]*">\{message\.text\}<\/p>/);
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
