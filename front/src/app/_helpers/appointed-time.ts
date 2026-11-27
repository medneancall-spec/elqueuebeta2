// Appointment time ("appointed") helpers.
//
// The live system stores the time as HHMM (e.g. 830 = 08:30, 1500 = 15:00).
// Very old records store a whole hour (0..23): they are read as HH00.

export const APPOINTED_FIRST_SLOT = 800;     // 08:00 (only in special cases)
export const APPOINTED_LAST_SLOT = 1500;     // 15:00 - last booking
export const APPOINTED_DEFAULT_FIRST = 900;  // 09:00 - usual start of the day
export const APPOINTED_SLOT_LIMIT = 13;      // ~25-27 patients per hour; more means long queues

export interface AppointedSlot {
    value: number;
    label: string;
}

/** Normalizes a stored "appointed" value to HHMM. */
export function appointedToHHMM(value: number): number {
    if (value === null || value === undefined) return null;
    return value < 24 ? value * 100 : value;
}

/** Formats a stored "appointed" value as HH:MM. */
export function formatAppointed(value: number): string {
    const v = appointedToHHMM(value);
    if (v === null) return '';
    const h = Math.floor(v / 100), m = v % 100;
    return (h < 10 ? '0' : '') + h + ':' + (m < 10 ? '0' : '') + m;
}

/** All selectable slots: 08:00, 08:30, ... 15:00. */
export const APPOINTED_SLOTS: AppointedSlot[] = (() => {
    const slots: AppointedSlot[] = [];
    for (let h = 8; h <= 15; h++) {
        for (const m of [0, 30]) {
            const v = h * 100 + m;
            if (v >= APPOINTED_FIRST_SLOT && v <= APPOINTED_LAST_SLOT) slots.push({ value: v, label: formatAppointed(v) });
        }
    }
    return slots;
})();

/** Original queue logic: the slots of the original program, 08:00 ... 16:00, without booking counts. */
export const APPOINTED_SLOTS_OLD: AppointedSlot[] = (() => {
    const slots: AppointedSlot[] = [];
    for (let h = 8; h <= 16; h++) {
        for (const m of [0, 30]) {
            const v = h * 100 + m;
            if (v <= 1600) slots.push({ value: v, label: formatAppointed(v) });
        }
    }
    return slots;
})();

/** Current time rounded down to a half hour (HHMM), clamped to 09:00..15:00. */
export function currentAppointedSlot(): number {
    const now = new Date();
    const v = now.getHours() * 100 + (now.getMinutes() < 30 ? 0 : 30);
    return Math.min(Math.max(v, APPOINTED_DEFAULT_FIRST), APPOINTED_LAST_SLOT);
}

/** Number of patients booked per slot (HHMM) from the queue list for a date. */
export function countBySlot(patients: any[]): { [slot: number]: number } {
    const counts = {};
    (patients || []).forEach(p => {
        const v = appointedToHHMM(p.appointed);
        if (!v) return;
        counts[v] = (counts[v] || 0) + 1;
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
