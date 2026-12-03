import { Component, OnInit, OnDestroy } from '@angular/core';
import { Subscription } from 'rxjs/Subscription';

import { StatisticService, AlertService } from '../_services/index';

// Comparison of the original program (old queue logic) and this version (new logic); the branches are
// switched on the server day by day. One number per day and the average of the days per logic.
// Main number: from the first procedure to the end of the last one (the original records no arrival time).
@Component({
    templateUrl: './queue-modes-statistics.component.html'
})
export class QueueModesStatisticsComponent implements OnInit, OnDestroy {

    sub: Subscription;
    loading = false;
    data: any;
    start: string;
    finish: string;
    modeNames = { OLD: 'Стара', NEW: 'Нова', MIXED: 'Змішаний день' };

    constructor(private service: StatisticService, private alertService: AlertService) {
        const today = new Date(Date.now() - (new Date()).getTimezoneOffset() * 60000);
        this.finish = today.toISOString().slice(0, -14);
        const monthAgo = new Date(today.getTime() - 30 * 24 * 60 * 60 * 1000);
        this.start = monthAgo.toISOString().slice(0, -14);
    }

    ngOnInit() {
        this.load();
    }

    ngOnDestroy() {
        if (this.sub) this.sub.unsubscribe();
    }

    isValid() {
        return (this.start && this.finish && this.finish >= this.start);
    }

    modeName(mode: string) {
        return this.modeNames[mode] || mode;
    }

    weekday(date: string) {
        return ['нд', 'пн', 'вт', 'ср', 'чт', 'пт', 'сб'][new Date(date + 'T12:00:00').getDay()];
    }

    difference() {
        if (!this.data) return null;
        const o = this.data.summary.OLD, n = this.data.summary.NEW;
        if (!o.days || !n.days || !o.avgStayFromFirstProcedure) return null;
        return Math.round((n.avgStayFromFirstProcedure - o.avgStayFromFirstProcedure) * 10) / 10;
    }

    differencePercent() {
        const d = this.difference();
        if (d === null) return null;
        return Math.round(d / this.data.summary.OLD.avgStayFromFirstProcedure * 100);
    }

    load() {
        if (!this.isValid()) return;
        this.loading = true;
        this.sub = this.service.getQueueModes(this.start, this.finish).subscribe(data => {
            this.data = data;
            this.loading = false;
        }, error => {
            this.alertService.error(error);
            this.loading = false;
        });
    }
}
