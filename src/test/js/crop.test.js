import assert from "node:assert/strict";
import { test } from "node:test";
import { Crop } from "../../main/resources/static/js/chat/crop.js";

test("starts with the largest square in the middle", () => {
    assert.deepEqual(new Crop(400, 300).square(), { left: 50, top: 0, side: 300 });
    assert.deepEqual(new Crop(300, 500).square(), { left: 0, top: 100, side: 300 });
});

test("zooming keeps the middle in place", () => {
    const crop = new Crop(400, 300);
    crop.zoomTo(2);
    assert.deepEqual(crop.square(), { left: 125, top: 75, side: 150 });
});

test("moving is a share of what is shown, and dragging right shows more of the left", () => {
    const crop = new Crop(400, 300);
    crop.zoomTo(2);
    crop.moveBy(0.1, -0.1);
    assert.deepEqual(crop.square(), { left: 110, top: 90, side: 150 });
});

test("never shows anything outside the picture", () => {
    const crop = new Crop(400, 300);
    crop.zoomTo(3);
    crop.moveBy(50, -50);
    assert.deepEqual(crop.square(), { left: 0, top: 200, side: 100 });
    crop.zoomTo(1);
    assert.deepEqual(crop.square(), { left: 0, top: 0, side: 300 });
});
