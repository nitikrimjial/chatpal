import assert from "node:assert/strict";
import { beforeEach, test } from "node:test";
import { People } from "../../main/resources/static/js/chat/people.js";

const ME = 1;
const MUM = 2;
const RAVI = 3;
const MEERA = 4;

let people;

beforeEach(() => {
    people = new People(ME);
    people.load([
        { id: MUM, username: "sunita_k", displayName: "Sunita Kumar", photoVersion: 2, nickname: "Mum" },
        { id: RAVI, username: "ravi", displayName: "Ravi S", photoVersion: 0, nickname: null },
    ], [{ id: MEERA, username: "meera", displayName: "Meera", photoVersion: 0, nickname: null }]);
});

test("my name for someone replaces theirs, and everyone else keeps their own", () => {
    assert.equal(people.nameOf(MUM, "Sunita Kumar"), "Mum");
    assert.equal(people.nameOf(RAVI, "Ravi S"), "Ravi S");
    assert.equal(people.nameOf(99, "Stranger"), "Stranger");
});

test("contacts are listed by the name I see", () => {
    assert.deepEqual(ids(people.matching("")), [MUM, RAVI]);
    people.putContact({ id: RAVI, username: "ravi", displayName: "Ravi S", photoVersion: 0, nickname: "Bro" });
    assert.deepEqual(ids(people.matching("")), [RAVI, MUM]);
});

test("contacts are found by my name for them, their own name or their username", () => {
    for (const text of ["mu", "KUMAR", " sunita_ "]) {
        assert.deepEqual(ids(people.matching(text)), [MUM], text);
    }
    assert.deepEqual(people.matching("zzz"), []);
});

test("blocked people are not offered, even if they are contacts", () => {
    people.load([{ id: MEERA, username: "meera", displayName: "Meera", photoVersion: 0, nickname: "M" }],
        [{ id: MEERA, username: "meera", displayName: "Meera", photoVersion: 0, nickname: null }]);

    assert.equal(people.isBlocked(MEERA), true);
    assert.deepEqual(people.matching("m"), []);
    assert.equal(people.nameOf(MEERA, "Meera"), "M");
});

test("removing a contact brings their own name back", () => {
    people.removeContact(MUM);

    assert.equal(people.nameOf(MUM, "Sunita Kumar"), "Sunita Kumar");
    assert.deepEqual(ids(people.matching("")), [RAVI]);
});

test("a new name or photo reaches the contact list, but not my name for them", () => {
    people.applyProfile({ userId: MUM, displayName: "Sunita Rao", photoVersion: 3 });

    const [mum] = people.matching("rao");
    assert.equal(mum.photoVersion, 3);
    assert.equal(people.nameOf(MUM, mum.displayName), "Mum");
});

function ids(found) {
    return found.map(({ id }) => id);
}
