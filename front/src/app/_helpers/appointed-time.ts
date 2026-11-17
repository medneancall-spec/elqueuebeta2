// Appointment time ("appointed") helpers.
//
// Historically "appointed" stored a whole hour (8..16).
// To allow half-hour slots it now stores minutes from midnight
// (e.g. 12:30 -> 750). Old records with values < 24 are still
// interpreted as hours, so no data migration is needed.

export const APPOINTED_FIRST_SLOT = 8 * 60;   // 08:00
export const APPOINTED_LAST_SLOT = 16 * 60 + 30;   // 16:30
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

/** All selectable slots: 08:00, 08:30, ... 16:30. */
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
    return Math.min(Math.max(rounded, APPOINTED_FIRST_SLOT), APPOINTED_LAST_SLOT);
}
