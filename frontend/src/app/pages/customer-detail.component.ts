import { Component, OnInit } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { CustomerDetail } from '../core/models';
import { errorText, label, when } from '../core/format';

@Component({
  selector: 'app-customer-detail',
  imports: [RouterLink],
  template: `
    <section class="page">
      <a routerLink="/customers">All customers</a>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          <button class="btn" type="button" (click)="load()">Try again</button>
        </div>
      }
      @if (customer) {
        <header class="page-head">
          <div>
            <h1>{{ customer.name }}</h1>
            <p>{{ customer.email }} · {{ customer.organization || 'No organization' }}</p>
          </div>
        </header>
        <div class="grid-3">
          <article class="card"><h2>Feedback</h2>
            @for (item of customer.feedback; track item.id) {
              <p><a [routerLink]="['/inbox', item.id]">{{ item.title }}</a><span class="muted"> {{ label(item.category) }} · {{ when(item.createdAt) }}</span></p>
            }
          </article>
          <article class="card"><h2>Tickets</h2>
            @for (ticket of customer.tickets; track ticket.id) {
              <p><a [routerLink]="['/tickets', ticket.id]">{{ ticket.subject }}</a> · {{ label(ticket.status) }}</p>
            }
            @if (!customer.tickets.length) { <p class="muted">No open or past tickets.</p> }
          </article>
          <article class="card"><h2>Opportunities</h2>
            @for (item of customer.opportunities; track item.id) {
              <p><a [routerLink]="['/opportunities', item.id]">{{ item.title }}</a> · {{ label(item.status) }}</p>
            }
            @if (!customer.opportunities.length) { <p class="muted">Not linked to an opportunity yet.</p> }
          </article>
        </div>
      }
    </section>
  `
})
export class CustomerDetailComponent implements OnInit {
  customer: CustomerDetail | null = null;
  error = '';
  label = label;
  when = when;
  private id = '';

  constructor(private api: ApiService, private route: ActivatedRoute) {}

  ngOnInit(): void {
    this.id = this.route.snapshot.paramMap.get('id') || '';
    this.load();
  }

  load(): void {
    this.api.customer(this.id).subscribe({
      next: (customer) => { this.customer = customer; this.error = ''; },
      error: (err) => this.error = errorText(err)
    });
  }
}
