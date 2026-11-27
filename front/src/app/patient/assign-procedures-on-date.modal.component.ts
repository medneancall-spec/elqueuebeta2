import { Component, ComponentRef, ViewChild } from '@angular/core';
import { IModalDialog, IModalDialogOptions } from 'ngx-modal-dialog';

import { PatientService, AlertService, PatientsQueueService } from '../_services/index';
import { APPOINTED_SLOTS, APPOINTED_SLOTS_OLD, APPOINTED_SLOT_LIMIT, countBySlot, slotLabel } from '../_helpers/index';

@Component({
    templateUrl: './assign-procedures-on-date.modal.component.html',
})
export class PatientAssignProceduresOnDateModalComponent implements IModalDialog {

    data: any;
    newQueue = false;                       // which queue logic is on (old = original booking list)
    appointedSlots = APPOINTED_SLOTS_OLD;
    slotCounts: { [slot: number]: number } = {};
    slotLimit = APPOINTED_SLOT_LIMIT;
    slotLabel = slotLabel;

    @ViewChild('f') myForm;
    constructor(
        private alertService: AlertService,
        private patientService: PatientService,
        private queueService: PatientsQueueService
    ) { }

    dialogInit(_reference: ComponentRef<IModalDialog>, options: Partial<IModalDialogOptions<any>>) {
        options.actionButtons = [{
            text: 'Призначити',
            onAction: () => {
                return this.submit(this.myForm, options);
            }
        }, { text: 'Скасувати', buttonClass: 'btn btn-secondary' }];
        this.data = options.data;
        this.data.date = (new Date(Date.now() - (new Date()).getTimezoneOffset() * 60000 + 24 * 60 * 60 * 1000)
            ).toISOString().slice(0, -14);
        this.data.appointed = 800;
        this.loadSlotCounts();
    }

    // how many patients are already booked per slot for the chosen date (non-blocking warning)
    loadSlotCounts() {
        this.queueService.getDispatch().subscribe(plan => {
            this.newQueue = !!(plan && plan.newQueue);
            this.appointedSlots = this.newQueue ? APPOINTED_SLOTS : APPOINTED_SLOTS_OLD;
            if (this.newQueue) this.loadCounts();
        }, () => { this.newQueue = false; this.appointedSlots = APPOINTED_SLOTS_OLD; });
    }

    loadCounts() {
        if (!this.data || !this.data.date) { this.slotCounts = {}; return; }
        this.queueService.getAll(this.data.date).subscribe(
            list => { this.slotCounts = countBySlot(list); },
            () => { this.slotCounts = {}; });
    }

    submit(f, options) {
        f.submitted = true;
        if (!f.form.valid) return false;

        this.patientService.assignProceduresOnDate(
            this.data.patientId, this.data.date, this.data.appointed
        ).subscribe(() => {
            this.alertService.success('Пацієнта ' + this.data.patientName
                + ' назначено на процедури на наступну дату.');
            options.closeDialogSubject.next();
        });
    }

    ngOnDestroy() {
    }
}
