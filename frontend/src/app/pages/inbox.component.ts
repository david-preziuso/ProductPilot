import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { FeedbackItem, TicketCard } from '../core/models';
import { actionError, errorText, label, when } from '../core/format';

@Component({
  selector: 'app-inbox',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Inbox</h1>
          <p>Feedback and support for this workspace. Counts come from stored records.</p>
        </div>
        <button class="btn" type="button" [class.primary]="!showForm" (click)="showForm = !showForm">Add feedback</button>
      </header>
      <div class="actions" style="margin-bottom:14px">
        <button class="btn" type="button" [attr.aria-pressed]="tab === 'feedback'" (click)="tab = 'feedback'">Feedback</button>
        <button class="btn" type="button" [attr.aria-pressed]="tab === 'tickets'" (click)="tab = 'tickets'">Support tickets</button>
      </div>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (loadFailed) { <button class="btn" type="button" (click)="load()">Try again</button> }
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      @if (showForm) {
        <form class="card form-grid" [formGroup]="create" (ngSubmit)="add()" style="margin-bottom:14px">
          <label class="field"><span>Customer name</span><input formControlName="customerName"></label>
          <label class="field"><span>Email</span><input formControlName="customerEmail" type="email"></label>
          <label class="field"><span>Organization</span><input formControlName="organization"></label>
          <label class="field"><span>Product area</span>
            <select formControlName="productArea" aria-label="Product area">
              <option value="">Product Area</option>
              @for (area of areas; track area) { <option [value]="area">{{ area }}</option> }
              <option value="__new">New area</option>
            </select>
          </label>
          @if (create.value.productArea === '__new') {
            <label class="field"><span>New area</span><input formControlName="newProductArea"></label>
          }
          <label class="field wide"><span>Title</span><input formControlName="title"></label>
          <label class="field wide"><span>What they said</span><textarea formControlName="body"></textarea></label>
          <div class="wide actions">
            <button class="btn primary" type="submit" [disabled]="busy">Save and analyze</button>
          </div>
        </form>
      }
      @if (tab === 'feedback') {
        <form class="filters" [formGroup]="filters" (ngSubmit)="load()">
          <label class="field"><span>Search</span><input formControlName="q" placeholder="Search title or customer" aria-label="Search"></label>
          <label class="field"><span>Status</span><select formControlName="status" aria-label="Status"><option value="">Any status</option>@for (s of statuses; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
          <label class="field"><span>Category</span><select formControlName="category" aria-label="Category"><option value="">Any category</option>@for (s of categories; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
          <label class="field"><span>Priority</span><select formControlName="priority" aria-label="Priority"><option value="">Any priority</option>@for (s of priorities; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
          <label class="field"><span>Source</span><select formControlName="source" aria-label="Source"><option value="">Any source</option><option value="WIDGET">Widget</option><option value="EMAIL">Email</option><option value="MANUAL">Manual</option></select></label>
          <button class="btn" type="submit">Filter</button>
        </form>
        <div class="card table-wrap">
          @if (loading) { <p class="muted">Loading feedback…</p> }
          @if (!loading && !items.length) { <p class="empty">No feedback matches these filters.</p> }
          @if (items.length) {
            <table>
              <thead><tr><th>Feedback</th><th>Customer</th><th>Category</th><th>Status</th><th>Priority</th><th>Received</th></tr></thead>
              <tbody>
                @for (item of items; track item.id) {
                  <tr>
                    <td><a [routerLink]="['/inbox', item.id]"><strong>{{ item.title }}</strong></a><div class="muted">{{ item.productArea || 'Unspecified area' }} · {{ label(item.source) }}</div></td>
                    <td>{{ item.customerName }}<div class="muted">{{ item.customerEmail }}</div></td>
                    <td><span class="pill" [class]="pill(item.category)">{{ label(item.category) }}</span></td>
                    <td>{{ label(item.status) }}</td>
                    <td><span class="pill" [class]="pill(item.priority)">{{ label(item.priority) }}</span></td>
                    <td>{{ when(item.createdAt) }}</td>
                  </tr>
                }
              </tbody>
            </table>
            <div class="row" style="margin-top:12px">
              <span class="muted">{{ total }} records</span>
              <div class="actions">
                <button class="btn" type="button" (click)="page = page - 1; load()" [disabled]="page === 0">Previous</button>
                <button class="btn" type="button" (click)="page = page + 1; load()" [disabled]="(page + 1) * 25 >= total">Next</button>
              </div>
            </div>
          }
        </div>
      } @else {
        <div class="card table-wrap">
          @if (ticketsLoaded && !tickets.length) { <p class="empty">No support tickets yet. Resolve a customer question here without changing the product status of the underlying feedback.</p> }
          <table>
            <thead><tr><th>Subject</th><th>Customer</th><th>Status</th><th>Priority</th><th>Opened</th></tr></thead>
            <tbody>
              @for (ticket of tickets; track ticket.id) {
                <tr>
                  <td><a [routerLink]="['/tickets', ticket.id]">{{ ticket.subject }}</a></td>
                  <td>{{ ticket.customerName }}</td>
                  <td>{{ label(ticket.status) }}</td>
                  <td>{{ label(ticket.priority) }}</td>
                  <td>{{ when(ticket.createdAt) }}</td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `
})
export class InboxComponent implements OnInit {
  tab: 'feedback' | 'tickets' = 'feedback';
  items: FeedbackItem[] = [];
  tickets: TicketCard[] = [];
  total = 0;
  page = 0;
  loading = true;
  loadFailed = false;
  ticketsLoaded = false;
  busy = false;
  showForm = false;
  error = '';
  message = '';
  label = label;
  when = when;
  statuses = ['NEW', 'TRIAGED', 'IN_PROGRESS', 'WAITING_ON_CUSTOMER', 'RESOLVED', 'CLOSED'];
  categories = ['BUG', 'FEATURE_REQUEST', 'USABILITY', 'SUPPORT_QUESTION', 'IMPROVEMENT', 'OTHER'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
  areas: string[] = [];
  filters;
  create;

  constructor(private api: ApiService, private fb: FormBuilder) {
    this.filters = this.fb.nonNullable.group({ q: '', status: '', category: '', priority: '', source: '' });
    this.create = this.fb.nonNullable.group({
      customerName: '', customerEmail: '', organization: '', productArea: '', newProductArea: '', title: '', body: '', source: 'MANUAL', submitterType: 'GENERAL'
    });
  }

  ngOnInit(): void {
    this.load();
    this.api.areas().subscribe({ next: (areas) => this.areas = areas });
    this.api.supportTickets().subscribe({
      next: (tickets) => { this.tickets = tickets; this.ticketsLoaded = true; },
      error: (err) => { this.error = errorText(err); this.ticketsLoaded = true; }
    });
  }

  load(): void {
    this.loading = true;
    this.loadFailed = false;
    const value = this.filters.getRawValue();
    this.api.feedback({ ...value, page: String(this.page), size: '25', sort: 'createdAt,desc' }).subscribe({
      next: (page) => { this.items = page.items; this.total = page.total; this.loading = false; },
      error: (err) => { this.error = errorText(err); this.loadFailed = true; this.loading = false; }
    });
  }

  add(): void {
    this.busy = true;
    const value = this.create.getRawValue();
    const productArea = value.productArea === '__new' ? value.newProductArea : value.productArea;
    this.api.createFeedback({
      customerName: value.customerName, customerEmail: value.customerEmail, organization: value.organization,
      productArea, title: value.title, body: value.body, source: value.source, submitterType: value.submitterType
    }).subscribe({
      next: () => { this.busy = false; this.showForm = false; this.page = 0; this.error = ''; this.message = 'Feedback saved.'; this.load(); },
      error: (err) => { this.error = actionError(err, 'The feedback could not be saved. Try again.'); this.message = ''; this.busy = false; }
    });
  }

  pill(value: string): string {
    const key = (value || '').toLowerCase();
    if (key.includes('bug') || key === 'urgent' || key === 'high') return 'bug';
    if (key.includes('feature') || key === 'resolved') return 'feature';
    if (key.includes('support') || key === 'medium') return 'support';
    return '';
  }
}
