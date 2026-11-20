import { Component, OnInit, OnDestroy } from '@angular/core';
import { Router } from '@angular/router';
import { Subscription } from 'rxjs/Subscription';

import { NgxMasonryOptions } from '../_helpers/index';
import { Status, Activity } from '../_storage/index';
import { AlertService, WorkplaceMainService } from '../_services/index';

@Component({
    templateUrl: './main.component.html',
    styleUrls: ['./main.component.css']
})
export class WorkplaceMainComponent implements OnInit, OnDestroy {

    loading = false;

    sub: Subscription;
    reloadFunc: any;
    items: any[] = [];
    planned: any = {};   // dispatcher: procedureId -> planned patients
    Activity = Activity;
    Status = Status;
    updateMasonryLayout = false;

    public myOptions: NgxMasonryOptions = {
        transitionDuration: '0.2s',
        columnWidth: 300,
        fitWidth: true,
        horizontalOrder: true,
        gutter: 20
    };

    constructor(
        private alertService: AlertService,
        private service: WorkplaceMainService
    ) { }

    ngOnInit() {
        this.load();
        this.reloadFunc = setInterval(() => {
            this.load();
        }, 60000);
    }

    ngOnDestroy() {
        if (this.sub) this.sub.unsubscribe();
        if (this.reloadFunc) clearInterval(this.reloadFunc);
    }

    getTimeDiffClass(v: number) {
        return 'text-' + (v > 60 ? 'danger' : v > 30 ? 'success' : 'primary');
    }

    hhmm(v: string) {
        return v ? ('' + v).split('T')[1].substring(0, 5) : '';
    }

    plannedFor(procedureId: number) {
        return (this.planned[procedureId] || []).slice(0, 3);
    }

    toggleGroup(item: any) {
        item.expanded = !item.expanded;
        this.updateMasonryLayout = true;
    }

    load() {
        this.loading = true;
        this.sub = this.service.getTails().subscribe(
            data => {
                this.items = data;
                this.loading = false;
                this.service.getDispatch().subscribe(plan => {
                    this.planned = (plan && plan.procedures) || {};
                    this.updateMasonryLayout = true;
                }, () => { this.planned = {}; });
            },
            error => {
                this.alertService.error(error);
                this.loading = false;
            });
    }
}
