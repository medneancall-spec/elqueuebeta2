export class Procedure {
    id: number;
    procedureType: string;
    name: string;
    cabinet: number;
    number: number;
    percent: number;
    zoned: boolean;
    active = true;
    freeChoice: boolean;
    minutesPerZone = 0;
    duration = 0;
    prepTime = 0;
    fixedDuration = false;
    equipmentGroup = '';
    capacityLinkProcedureId = 0;
    capacityLinkThreshold = 0;
    smallUnits = 0;
    smallUnitMaxZones = 0;
    FOREIGN: number;
    VIP: number;
    BUSINESS: number;
    ALL_INCLUSIVE: number;
    SOCIAL: number;
    header: string;
    card: Card;

    constructor() {
        this.card = new Card();
    }
}

export class Card {
    days = 1;
    anytime = false;
    closeAfter: number[]  = new Array();
    activateAfter: number[]  = new Array();
    mustBeDoneBefore: number[]  = new Array();
    notSameDay: number[]  = new Array();
    alwaysLast = false;
    oneOfGroup = '';
}
