// A choice that shows at once and is saved in the background.

/**
 * show(value) draws a value, save(value) sends it to the server and onProblem(text) says why that failed. After a
 * failure, the last saved value shows again.
 */
export function createChoice({ value: saved, show, save, onProblem }) {
    let wanted = saved;
    let saving = null;

    /** Saves one value at a time, so the last one chosen is also the last one saved. */
    async function saveWanted() {
        while (wanted !== saved) {
            const next = wanted;
            try {
                await save(next);
                saved = next;
            } catch (problem) {
                // If something else was chosen meanwhile, that is tried next.
                if (wanted === next) {
                    wanted = saved;
                    show(saved);
                    onProblem(problem.message);
                }
            }
        }
        saving = null;
    }

    return {
        /** Done once nothing is left to save. */
        choose(value) {
            wanted = value;
            show(value);
            if (!saving && wanted !== saved) {
                saving = saveWanted();
            }
            return saving;
        },

        /** The server told us its value. What is being saved here is newer. */
        changedElsewhere(value) {
            saved = value;
            if (!saving) {
                wanted = value;
            }
            show(wanted);
        },
    };
}
