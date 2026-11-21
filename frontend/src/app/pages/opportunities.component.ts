import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FeedbackItem, OpportunityCard } from '../core/models';
import { errorText, label } from '../core/format';

@Component({
  selector: 'app-opportunities',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Opportunities</h1>
          <p>Customer problems worth a closer look. Scores are calculated in the backend from the weights in Settings.</p>
        </div>
        <button class="btn" type="button" [class.primary]="!open" (click)="open = !open">New opportunity</button>
      </header>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (!items.length) { <button class="btn" type="button" (click)="reload()">Try again</button> }
        </div>
      }
      @if (open) {
        <form class="card form-grid" [formGroup]="form" (ngSubmit)="create()" style="margin-bottom:14px">
          <label class="field"><span>Title</span><input formControlName="title"></label>
          <label class="field"><span>Urgency (1–5, optional)</span><input formControlName="urgency" type="number" min="1" max="5"></label>
          <label class="field wide"><span>Problem statement</span><textarea formControlName="problemStatement"></textarea></label>
          <label class="field wide"><span>Link feedback</span>
            <select formControlName="feedbackId"><option value="">None yet</option>@for (item of feedback; track item.id) { <option [value]="item.id">{{ item.title }}</option> }</select>
          </label>
          <div class="wide"><button class="btn primary" type="submit" [disabled]="form.invalid || busy">Create</button></div>
        </form>
      }
      <div class="card table-wrap">
        @if (!error && !items.length) { <p class="empty">No opportunities yet. Create one from a feedback record or the form above.</p> }
        <table>
          <thead><tr><th>Opportunity</th><th>Score</th><th>Customers</th><th>Feedback</th><th>Status</th></tr></thead>
          <tbody>
            @for (item of items; track item.id) {
              <tr>
                <td><a [routerLink]="['/opportunities', item.id]"><strong>{{ item.title }}</strong></a><div class="muted">{{ item.problemStatement }}</div></td>
                <td>{{ item.priorityScore ?? '—' }}</td>
                <td>{{ item.distinctCustomers }}</td>
                <td>{{ item.feedbackCount }}</td>
                <td>{{ label(item.status) }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `
})
export class OpportunitiesComponent implements OnInit {
  items: OpportunityCard[] = [];
  feedback: FeedbackItem[] = [];
  open = false;
  busy = false;
  error = '';
  label = label;
  form;

  constructor(private api: ApiService, private fb: FormBuilder, private router: Router) {
    this.form = this.fb.nonNullable.group({
      title: ['', Validators.required],
      problemStatement: ['', Validators.required],
      urgency: [''],
      feedbackId: ['']
    });
  }

  ngOnInit(): void {
    this.reload();
    this.api.feedback({ size: '50' }).subscribe({ next: (page) => this.feedback = page.items });
  }

  reload(): void {
    this.api.opportunities().subscribe({
      next: (items) => { this.items = items; this.error = ''; },
      error: (err) => this.error = errorText(err)
    });
  }

  create(): void {
    const value = this.form.getRawValue();
    this.busy = true;
    this.api.createOpportunity({
      title: value.title,
      problemStatement: value.problemStatement,
      description: '',
      urgency: value.urgency ? Number(value.urgency) : null,
      status: 'UNDER_CONSIDERATION',
      feedbackIds: value.feedbackId ? [value.feedbackId] : []
    }).subscribe({
      next: (item) => void this.router.navigate(['/opportunities', item.id]),
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }
}
