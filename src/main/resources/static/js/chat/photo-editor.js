// Moving and zooming a picture inside a circle, to make a profile photo of it.

import { Crop, MAX_ZOOM } from "./crop.js";
import { attempt } from "./dialogs.js";

const SIDE = 256;
const STEP = 0.05;
const MOVES = { ArrowLeft: [-STEP, 0], ArrowRight: [STEP, 0], ArrowUp: [0, -STEP], ArrowDown: [0, STEP] };

const byId = id => document.getElementById(id);

/** Calls onSave(blob) with a small square JPEG. The panel stays open, showing the problem, if that fails. */
export function createPhotoEditor({ onSave }) {
    const panel = byId("photo-editor");
    const view = byId("photo-view");
    const zoom = byId("photo-zoom");
    let picture = null;
    let crop = null;
    let drag = null;

    zoom.max = MAX_ZOOM;

    function draw(canvas) {
        const { left, top, side } = crop.square();
        const drawing = canvas.getContext("2d");
        drawing.imageSmoothingQuality = "high";
        // JPEG has no transparency, which would otherwise turn black.
        drawing.fillStyle = "#fff";
        drawing.fillRect(0, 0, canvas.width, canvas.height);
        drawing.drawImage(picture, left, top, side, side, 0, 0, canvas.width, canvas.height);
    }

    function move(right, down) {
        crop.moveBy(right, down);
        draw(view);
    }

    zoom.addEventListener("input", () => {
        crop.zoomTo(Number(zoom.value));
        draw(view);
    });
    view.addEventListener("pointerdown", event => {
        view.setPointerCapture(event.pointerId);
        drag = { x: event.clientX, y: event.clientY };
    });
    view.addEventListener("pointermove", event => {
        if (drag) {
            move((event.clientX - drag.x) / view.clientWidth, (event.clientY - drag.y) / view.clientHeight);
            drag = { x: event.clientX, y: event.clientY };
        }
    });
    for (const end of ["pointerup", "pointercancel"]) {
        view.addEventListener(end, () => {
            drag = null;
        });
    }
    view.addEventListener("keydown", event => {
        if (MOVES[event.key]) {
            event.preventDefault();
            move(...MOVES[event.key]);
        }
    });
    byId("photo-save").addEventListener("click", () => attempt("photo-problem", async () => {
        const canvas = document.createElement("canvas");
        canvas.width = canvas.height = SIDE;
        draw(canvas);
        await onSave(await new Promise(resolve => canvas.toBlob(resolve, "image/jpeg", 0.9)));
        panel.close();
    }));
    panel.addEventListener("close", () => {
        picture?.close();
        picture = null;
    });

    return {
        async open(file) {
            try {
                picture = await createImageBitmap(file);
            } catch {
                throw new Error("This picture can't be used. Try a JPEG or PNG.");
            }
            crop = new Crop(picture.width, picture.height);
            zoom.value = 1;
            byId("photo-problem").hidden = true;
            draw(view);
            panel.showModal();
            view.focus();
        },
    };
}
