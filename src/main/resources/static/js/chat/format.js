// Dates, times and names as people read them. The page is in English, so dates are too.

const LANGUAGE = navigator.language?.startsWith("en") ? navigator.language : "en-GB";

const time = new Intl.DateTimeFormat(LANGUAGE, { hour: "numeric", minute: "2-digit" });
const day = new Intl.DateTimeFormat(LANGUAGE, { weekday: "long", day: "numeric", month: "long" });
const dayAndYear = new Intl.DateTimeFormat(LANGUAGE, { day: "numeric", month: "long", year: "numeric" });
const shortDay = new Intl.DateTimeFormat(LANGUAGE, { day: "numeric", month: "short" });
const shortDayAndYear = new Intl.DateTimeFormat(LANGUAGE, { day: "numeric", month: "short", year: "numeric" });
const letters = new Intl.Segmenter(undefined, { granularity: "grapheme" });

export function clockTime(at) {
    return time.format(new Date(at));
}

export function dayLabel(at, now = new Date()) {
    return nearbyDay(at, now) ?? (sameYear(at, now) ? day : dayAndYear).format(new Date(at));
}

export function listTime(at, now = new Date()) {
    const near = nearbyDay(at, now);
    if (near === "Today") {
        return clockTime(at);
    }
    return near ?? (sameYear(at, now) ? shortDay : shortDayAndYear).format(new Date(at));
}

export function lastSeen(at, now = new Date()) {
    if (!at) {
        return "Offline";
    }
    const near = nearbyDay(at, now);
    return near ? `Last seen ${near.toLowerCase()} at ${clockTime(at)}` : `Last seen on ${listTime(at, now)}`;
}

export function initial(name) {
    const [first] = letters.segment(name.trim());
    return first ? first.segment.toLocaleUpperCase() : "?";
}

export function plural(count, one, many) {
    return `${count} ${count === 1 ? one : many}`;
}

function nearbyDay(at, now) {
    const date = new Date(at);
    if (date.toDateString() === now.toDateString()) {
        return "Today";
    }
    const yesterday = new Date(now);
    yesterday.setDate(now.getDate() - 1);
    return date.toDateString() === yesterday.toDateString() ? "Yesterday" : null;
}

function sameYear(at, now) {
    return new Date(at).getFullYear() === now.getFullYear();
}
