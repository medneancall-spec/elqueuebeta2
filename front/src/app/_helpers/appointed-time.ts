// Appointment time ("appointed") helpers.
//
// Historically "appointed" stored a whole hour (8..16).
// To allow half-hour slots it now stores minutes from midnight
// (e.g. 12:30 -> 750). Old records with values < 24 are still
// interpreted as hours, so no data migration is needed.

export const APPOINTED_FIRST_SLOT = 8 * 60;   // 08:00
export const APPOINTED_LAST_SLOT = 15 * 60;        // 15:00 - last booking
export const APPOINTED_DEFAULT_FIRST = 9 * 60;    // 09:00 - usual start of the day
export const APPOINTED_SLOT_LIMIT = 13;            // ~25-27 patients per hour; more means long queues
export const APPOINTED_STEP = 30;             // minutes

export interface AppointedSlot {
    value: number;
    label: string;
}

/** Normalizes a stored "appointed" value to minutes from midnight. */
export function appointedToMinutes(value: number): number {
    if (value === null || value === undefined) return null;
    return value < 24 ? value * 60 : value;
}

/** Formats a stored "appointed" value as HH:MM. */
export function formatAppointed(value: number): string {
    const minutes = appointedToMinutes(value);
    if (minutes === null) return '';
    const h = Math.floor(minutes / 60);
    const m = minutes % 60;
    return (h < 10 ? '0' : '') + h + ':' + (m < 10 ? '0' : '') + m;
}

/** All selectable slots: 08:00, 08:30, ... 15:00 (08:00-08:30 only in special cases). */
export const APPOINTED_SLOTS: AppointedSlot[] = (() => {
    const slots: AppointedSlot[] = [];
    for (let v = APPOINTED_FIRST_SLOT; v <= APPOINTED_LAST_SLOT; v += APPOINTED_STEP) {
        slots.push({ value: v, label: formatAppointed(v) });
    }
    return slots;
})();

/** Current time rounded down to a slot and clamped to working hours. */
export function currentAppointedSlot(): number {
    const now = new Date();
    const minutes = now.getHours() * 60 + now.getMinutes();
    const rounded = minutes - minutes % APPOINTED_STEP;
    return Math.min(Math.max(rounded, APPOINTED_DEFAULT_FIRST), APPOINTED_LAST_SLOT);
}

/** Number of patients booked per slot (minutes from midnight) from the queue list for a date. */
export function countBySlot(patients: any[]): { [slot: number]: number } {
    const counts = {};
    (patients || []).forEach(p => {
        const m = appointedToMinutes(p.appointed);
        if (m === null) return;
        counts[m] = (counts[m] || 0) + 1;
    });
    return counts;
}

/** Slot label with the number of booked patients, e.g. "12:30 (14 зап.)". */
export function slotLabel(slot: AppointedSlot, counts: { [slot: number]: number }): string {
    const n = counts && counts[slot.value] ? counts[slot.value] : 0;
    return n > 0 ? slot.label + ' (' + n + ' зап.)' : slot.label;
}

/** "2026-11-20T14:20:00" -> "14:20" (server LocalDateTime). */
export function hhmm(value: string): string {
    if (!value) return '';
    const t = ('' + value).split('T')[1] || '';
    return t.substring(0, 5);
}
