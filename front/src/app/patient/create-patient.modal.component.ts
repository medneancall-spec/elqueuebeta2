import { Component, ComponentRef, ViewChild, OnDestroy } from '@angular/core';
import { IModalDialog, IModalDialogOptions } from 'ngx-modal-dialog';
import { Subscription } from 'rxjs/Subscription';
import { forkJoin } from 'rxjs/observable/forkJoin';
import { of } from 'rxjs/observable/of';
import { catchError } from 'rxjs/operators';

import { ProcedureService, PatientService, AlertService, PatientsQueueService } from '../_services/index';
import { Patient } from '../_models/index';
import { APPOINTED_SLOTS, APPOINTED_SLOTS_OLD, APPOINTED_SLOT_LIMIT, countBySlot, slotLabel } from '../_helpers/index';

@Component({
    templateUrl: './create-patient.modal.component.html'
})
export class CreatePatientModalComponent implements IModalDialog, OnDestroy {

    loading = false;

    data: any = new Patient();
    subPatients: Subscription;
    subProcedures: Subscription;
    procedures: any[];
    patients: any[];
    addProcedure = true;
    creating = false;
    search = '';
    patientId: string = null;
    newQueue = false;                       // which queue logic is on (old = original booking list)
    appointedSlots = APPOINTED_SLOTS_OLD;
    slotCounts: { [slot: number]: number } = {};
    slotLimit = APPOINTED_SLOT_LIMIT;
    slotLabel = slotLabel;

    @ViewChild('f') myForm;
    constructor(
        private patientService: PatientService,
        private procedureService: ProcedureService,
        private alertService: AlertService,
        private queueService: PatientsQueueService
    ) { }

    dialogInit(_reference: ComponentRef<IModalDialog>, options: Partial<IModalDialogOptions<any>>) {

        this.subProcedures = forkJoin(this.procedureService.getAll(),
            this.queueService.getDispatch().pipe(catchError(() => of({ newQueue: false })))).subscribe(([data, plan]) => {
            // new queue logic: inactive procedures can not be assigned; the original logic shows all, as before
            this.procedures = plan && plan.newQueue ? data.filter(p => p.active !== false) : data;
            this.data.procedureId = this.procedures[0].id;
            this.data.date = new Date().toISOString().split('T').shift();
            const hours = new Date().getHours();
            this.data.appointed = hours * 100;
            this.data.activate = true;
            this.loadSlotCounts();
        });

        options.actionButtons = [{
            text: 'Зберегти',
            onAction: () => {
                return this.submit(this.myForm, options);
            }
        }, { text: 'Скасувати', buttonClass: 'btn btn-secondary' }];

    }

    ngOnDestroy() {
        if (this.subPatients) this.subPatients.unsubscribe();
        if (this.subProcedures) this.subProcedures.unsubscribe();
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

    clearProcedure() {
        if (!this.addProcedure) {
            this.data.procedureId = null;
            this.data.date = null;
            this.data.appointed = null;
            this.data.activate = false;
        }
    }

    submit(f, options) {
        f.submitted = true;
        if (this.creating) {
            if (!f.form.valid) return false;
            this.patientService.create(this.data).subscribe(
                data => {
                    this.alertService.success('Пацієнта ' + this.data.person.fullName + ' створено.');
                    options.closeDialogSubject.next(data.id);
                },
                error => {
                    this.alertService.error(error);
                });
        } else if (this.patientId != null) {
            const patient = this.patients.find(x => ('' + x.id === '' + this.patientId));
            const patientName = patient ? patient.person.fullName : '';
            this.patientService.assignProcedure(
                this.patientId, this.data.procedureId, this.data.date, this.data.appointed, this.data.activate
            ).subscribe(() => {
                this.alertService.success('Пацієнта ' + patientName + ' назначено на процедуру '
                    + this.procedures.find(x => ('' + +x.id === '' + this.data.procedureId)).name);
                options.closeDialogSubject.next(this.patientId);
            });
        }
    }

    load() {
        if (this.search.length > 0) {
            this.loading = true;
            this.subPatients = this.patientService.getAll(this.search).subscribe(data => {
                this.patients = this.patientService.sortBy({ sortColumn: 'fullName', sortDirection: 'asc' }, data);
                this.loading = false;
            });
        } else {
            this.patients = [];
            this.patientId = null;
        }
    }
}
