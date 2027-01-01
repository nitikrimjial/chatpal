// Which square of a picture is shown while someone moves and zooms it.

export const MAX_ZOOM = 4;

export class Crop {
    #width;
    #height;
    #zoom = 1;
    #centerX;
    #centerY;

    constructor(width, height) {
        this.#width = width;
        this.#height = height;
        this.#centerX = width / 2;
        this.#centerY = height / 2;
    }

    square() {
        const side = this.#side();
        return { left: this.#centerX - side / 2, top: this.#centerY - side / 2, side };
    }

    zoomTo(zoom) {
        this.#zoom = zoom;
        this.moveBy(0, 0);
    }

    /** Moves the picture by a share of the visible square, never past its edges. */
    moveBy(right, down) {
        const side = this.#side();
        this.#centerX = within(this.#centerX - right * side, side / 2, this.#width - side / 2);
        this.#centerY = within(this.#centerY - down * side, side / 2, this.#height - side / 2);
    }

    #side() {
        return Math.min(this.#width, this.#height) / this.#zoom;
    }
}

function within(value, least, most) {
    return Math.min(Math.max(value, least), most);
}
