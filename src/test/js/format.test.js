import assert from "node:assert/strict";
import { test } from "node:test";
import { dayLabel, initial, lastSeen, listTime } from "../../main/resources/static/js/chat/format.js";

const NOW = new Date("2026-01-15T18:00:00");
const local = text => new Date(text).toISOString();

test("days close to today are named", () => {
    assert.equal(dayLabel(local("2026-01-15T00:01:00"), NOW), "Today");
    assert.equal(dayLabel(local("2026-01-14T23:59:00"), NOW), "Yesterday");
    assert.match(dayLabel(local("2026-01-10T12:00:00"), NOW), /10/);
    assert.doesNotMatch(dayLabel(local("2026-01-10T12:00:00"), NOW), /2026/);
    assert.match(dayLabel(local("2025-12-31T12:00:00"), NOW), /2025/);
});

test("the list shows a time today and a day before that", () => {
    assert.match(listTime(local("2026-01-15T09:05:00"), NOW), /9:05/);
    assert.equal(listTime(local("2026-01-14T09:05:00"), NOW), "Yesterday");
    assert.doesNotMatch(listTime(local("2026-01-02T09:05:00"), NOW), /:/);
});

test("last seen reads like a sentence", () => {
    assert.match(lastSeen(local("2026-01-15T09:05:00"), NOW), /^Last seen today at 9:05/);
    assert.match(lastSeen(local("2026-01-14T09:05:00"), NOW), /^Last seen yesterday at 9:05/);
    assert.match(lastSeen(local("2026-01-02T09:05:00"), NOW), /^Last seen (on )?(2 Jan|Jan 2)\b/);
    assert.equal(lastSeen(null, NOW), "Offline");
});

test("an initial is one whole letter in any script", () => {
    assert.equal(initial("asha k"), "A");
    assert.equal(initial("कीर्ति"), "की");
    assert.equal(initial("👩‍👧 Mum"), "👩‍👧");
});
