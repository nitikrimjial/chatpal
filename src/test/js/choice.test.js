import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import { createChoice } from "../../main/resources/static/js/chat/choice.js";

let shown;
let saves;
let problems;
let choice;

beforeEach(() => {
    shown = [];
    saves = [];
    problems = [];
    choice = createChoice({
        value: "SKY",
        show: value => shown.push(value),
        save: value => new Promise((resolve, reject) => saves.push({ value, resolve, reject })),
        onProblem: text => problems.push(text),
    });
});

test("a choice shows before it is saved", () => {
    choice.choose("ROSE");

    assert.deepEqual(shown, ["ROSE"]);
    assert.deepEqual(saves.map(({ value }) => value), ["ROSE"]);
});

test("a choice that can't be saved goes back", async () => {
    const done = choice.choose("ROSE");
    saves[0].reject(new Error("No connection"));
    await done;

    assert.deepEqual(shown, ["ROSE", "SKY"]);
    assert.deepEqual(problems, ["No connection"]);
});

test("quick changes are saved one after another, skipping those in between", async () => {
    const done = choice.choose("ROSE");
    choice.choose("MINT");
    choice.choose("STONE");
    assert.equal(saves.length, 1);

    saves[0].resolve();
    await settled();
    assert.deepEqual(saves.map(({ value }) => value), ["ROSE", "STONE"]);
    saves[1].reject(new Error("No connection"));
    await done;

    assert.equal(shown.at(-1), "ROSE");
});

test("a choice made on another page shows, unless this page is still saving its own", async () => {
    choice.changedElsewhere("MINT");
    assert.deepEqual(shown, ["MINT"]);

    const done = choice.choose("ROSE");
    choice.changedElsewhere("STONE");
    assert.equal(shown.at(-1), "ROSE");
    saves[0].resolve();
    await done;
    assert.equal(shown.at(-1), "ROSE");
});

test("choosing what is already saved saves nothing", async () => {
    await choice.choose("SKY");

    assert.equal(saves.length, 0);
});

function settled() {
    return new Promise(resolve => setTimeout(resolve));
}
