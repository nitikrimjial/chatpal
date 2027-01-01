// Reads the style files, so that no later change to a colour can make text hard to read.

import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";

const css = name => readFileSync(new URL(`../../main/resources/static/css/${name}.css`, import.meta.url), "utf8").replace(/\/\*[\s\S]*?\*\//g, "");
const themeJava = readFileSync(new URL("../../main/java/com/chatpal/common/Theme.java", import.meta.url), "utf8");
const NAMES = themeJava.match(/enum Theme \{\s*([A-Z, ]+);/)[1].split(", ");

const themes = css("themes");
const shared = colours("[data-brightness]");

for (const name of NAMES) {
    const own = colours(`[data-theme="${name}"]`);
    for (const [index, brightness] of ["light", "dark"].entries()) {
        test(`${name} is easy to read in ${brightness}`, () => {
            const pick = colour => ({ ...shared, ...own })[colour][index];
            // The hover colour is mixed from the surface and the tint, so it needs no check of its own.
            for (const [text, background] of [
                ["ink", "surface"], ["ink-soft", "surface"], ["danger", "surface"],
                ["ink", "tint"], ["ink-soft", "tint"], ["danger", "tint"], ["on-accent", "accent"], ["on-accent", "accent-deep"],
                ["surface", "danger"], ["surface", "danger-deep"], ["surface", "ink"],
            ]) {
                const contrast = contrastOf(pick(text), pick(background));
                assert.ok(contrast >= 4.5, `${text} on ${background}: ${contrast.toFixed(2)}`);
            }
            // The edges of fields and the green dot only have to be seen.
            for (const mark of ["line", "leaf"]) {
                assert.ok(contrastOf(pick(mark), pick("surface")) >= 3, mark);
            }
        });
    }
}

test("every theme sets the same colours, so a chat's theme replaces all of the app's", () => {
    const [first, ...others] = NAMES.map(name => Object.keys(colours(`[data-theme="${name}"]`)).sort());
    others.forEach(other => assert.deepEqual(other, first));
});

test("the panels offer every theme", () => {
    const tag = readFileSync(new URL("../../main/webapp/WEB-INF/tags/theme-choices.tag", import.meta.url), "utf8");
    assert.deepEqual(tag.match(/forTokens items="([^"]+)"/)[1].toUpperCase().split(","), NAMES);
});

test("the chat page has no fixed colours that a theme can't reach", () => {
    // The circles with initials keep their colours in every theme.
    const rest = css("chat").replace(/^\.tone-\d.*$/gm, "");
    assert.deepEqual(rest.match(/#[0-9a-f]{3,8}\b(?=[^{}]*[;}])|rgb\([^)]*\)/gi)?.filter(colour => !/^#(menu|problem)/.test(colour)) ?? [], []);
});

test("accounts that never chose see the colours from before there were themes", () => {
    const before = colours(":root", css("chatpal"));
    for (const [name, [light]] of Object.entries({ ...shared, ...colours('[data-theme="SKY"]') })) {
        if (before[name]) {
            assert.equal(light, before[name][0], name);
        }
    }
});

/** The colours in a rule, each as [light, dark]. */
function colours(selector, from = themes) {
    const body = from.split("}").map(rule => rule.split("{")).find(parts => parts.at(-2)?.trim() === selector).at(-1);
    return Object.fromEntries([...body.matchAll(/--([\w-]+):\s*(?:light-dark\((#[0-9a-f]{6}),\s*(#[0-9a-f]{6})\)|(#[0-9a-f]{6}))\s*;/gi)]
        .map(([, name, light, dark, both]) => [name, both ? [both, both] : [light, dark]]));
}

function contrastOf(one, other) {
    const [darker, lighter] = [brightnessOf(one), brightnessOf(other)].sort((a, b) => a - b);
    return (lighter + 0.05) / (darker + 0.05);
}

function brightnessOf(colour) {
    const [red, green, blue] = [1, 3, 5].map(at => parseInt(colour.slice(at, at + 2), 16) / 255)
        .map(part => part <= 0.04045 ? part / 12.92 : ((part + 0.055) / 1.055) ** 2.4);
    return 0.2126 * red + 0.7152 * green + 0.0722 * blue;
}
