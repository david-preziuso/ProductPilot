import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { Insights, ThemeCard } from '../core/models';
import { actionError, errorText, label } from '../core/format';

@Component({
  selector: 'app-insights',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Insights</h1>
          <p>Themes and counts are calculated from persisted feedback. Similar text is grouped only after a person confirms it.</p>
        </div>
      </header>
      <form class="filters" [formGroup]="filters" (ngSubmit)="load()">
        <label class="field"><span>Product area</span><select formControlName="productArea" aria-label="Product area"><option value="">Any</option>@for (area of areas; track area) { <option [value]="area">{{ area }}</option> }</select></label>
        <label class="field"><span>From</span><input formControlName="from" type="date" aria-label="From"></label>
        <label class="field"><span>To</span><input formControlName="to" type="date" aria-label="To"></label>
        <label class="field"><span>Type</span><select formControlName="category" aria-label="Type"><option value="">Any</option>@for (s of categories; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
        <label class="field"><span>Priority</span><select formControlName="priority" aria-label="Priority"><option value="">Any</option>@for (s of priorities; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
        <button class="btn" type="submit">Apply</button>
      </form>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (!data) { <button class="btn" type="button" (click)="load()">Try again</button> }
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      <div class="groups">
        @if (data) {
          <div class="cluster">
            <div class="metrics">
              <article class="metric"><span>Feedback</span><strong>{{ data.totalFeedback }}</strong></article>
              <article class="metric"><span>Distinct customers</span><strong>{{ data.distinctCustomers }}</strong></article>
              <article class="metric"><span>High priority open</span><strong>{{ data.highPriorityOpen }}</strong></article>
              <article class="metric"><span>Open tickets</span><strong>{{ data.openTickets }}</strong></article>
            </div>
            <div class="pair">
              <article class="card cluster">
                <h2>Most common complaints</h2>
                @if (data.topComplaints.length) {
                  <div class="tight">
                    @for (item of data.topComplaints; track item.label) { <div class="bar-row"><span>{{ item.label }}</span><i><b [style.width.%]="share(item.count, data.topComplaints)"></b></i><span>{{ item.count }}</span></div> }
                  </div>
                } @else { <p class="muted">No complaint themes in this filter.</p> }
              </article>
              <article class="card cluster">
                <h2>Most requested features</h2>
                @if (data.topFeatures.length) {
                  <div class="tight">
                    @for (item of data.topFeatures; track item.label) { <div class="bar-row"><span>{{ item.label }}</span><i><b [style.width.%]="share(item.count, data.topFeatures)"></b></i><span>{{ item.distinctCustomers }}</span></div> }
                  </div>
                } @else { <p class="muted">No feature themes in this filter.</p> }
              </article>
            </div>
          </div>
        }
        <article class="card cluster">
          <div class="section-head">
            <h2>Feedback themes</h2>
            <button class="btn" type="button" (click)="refresh()" [disabled]="busy">Refresh similarity suggestions</button>
          </div>
          @if (!themesLoaded) { <p class="muted">Loading themes…</p> }
          @for (theme of themes; track theme.id) {
            <div class="theme-row">
              <div>
                <strong>{{ theme.title }}</strong>
                <p class="muted">{{ theme.summary }}</p>
                <p class="muted">{{ theme.feedbackCount }} submissions · {{ theme.distinctCustomers }} distinct customers</p>
                @if (theme.feedbackIds?.length) {
                  <ul class="submissions">
                    @for (id of theme.feedbackIds ?? []; track id) {
                      <li><a [routerLink]="['/inbox', id]">{{ titleFor(id) }}</a></li>
                    }
                  </ul>
                }
              </div>
              <div class="actions">
                <span class="pill" [class.suggested]="theme.status === 'SUGGESTED'" [class.feature]="theme.status === 'CONFIRMED'">{{ label(theme.status) }}</span>
                @if (theme.status !== 'CONFIRMED') { <button class="btn" type="button" [class.primary]="theme.id === nextThemeId" (click)="confirm(theme)" [disabled]="busy">Confirm group</button> }
              </div>
            </div>
          }
          @if (themesLoaded && !themes.length) { <p class="muted">No themes yet. Refresh suggestions after feedback arrives.</p> }
        </article>
      </div>
    </section>
  `
})
export class InsightsComponent implements OnInit {
  data: Insights | null = null;
  themes: ThemeCard[] = [];
  error = '';
  message = '';
  busy = false;
  titles: Record<string, string> = {};
  themesLoaded = false;
  label = label;
  areas: string[] = [];
  categories = ['BUG', 'FEATURE_REQUEST', 'USABILITY', 'SUPPORT_QUESTION', 'IMPROVEMENT', 'OTHER'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
  filters;

  constructor(private api: ApiService, private fb: FormBuilder) {
    this.filters = this.fb.nonNullable.group({ productArea: '', from: '', to: '', category: '', priority: '' });
  }

  ngOnInit(): void {
    this.load();
    this.loadThemes();
    this.api.feedback({ page: '0', size: '100', sort: 'createdAt,desc' }).subscribe({
      next: (page) => {
        const titles: Record<string, string> = {};
        for (const item of page.items) titles[item.id] = item.title;
        this.titles = titles;
      }
    });
    this.api.areas().subscribe({
      next: (areas) => this.areas = areas,
      error: (err) => this.error = errorText(err)
    });
  }

  load(): void {
    this.api.insights(this.filters.getRawValue()).subscribe({
      next: (data) => { this.data = data; this.error = ''; },
      error: (err) => this.error = errorText(err)
    });
  }

  loadThemes(): void {
    this.api.themes().subscribe({
      next: (themes) => { this.themes = themes; this.themesLoaded = true; },
      error: (err) => { this.error = errorText(err); this.themesLoaded = true; }
    });
  }

  refresh(): void {
    this.busy = true;
    this.api.refreshThemes().subscribe({
      next: (themes) => { this.themes = themes; this.busy = false; this.load(); },
      error: (err) => { this.error = errorText(err); this.busy = false; }
    });
  }

  confirm(theme: ThemeCard): void {
    if (this.busy) return;
    this.busy = true;
    this.api.confirmTheme(theme.id).subscribe({
      next: () => { this.busy = false; this.error = ''; this.message = 'Group confirmed.'; this.loadThemes(); },
      error: (err) => { this.busy = false; this.error = actionError(err, 'The group could not be confirmed. Try again.'); this.message = ''; }
    });
  }

  get nextThemeId(): string | null {
    return this.themes.find((theme) => theme.status !== 'CONFIRMED')?.id ?? null;
  }

  titleFor(id: string): string {
    return this.titles[id] || `Submission ${id.slice(0, 8)}`;
  }

  share(count: number, items: { count: number }[]): number {
    const max = Math.max(...items.map((item) => item.count), 1);
    return (count / max) * 100;
  }
}
