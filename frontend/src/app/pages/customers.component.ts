import { Component, OnInit } from '@angular/core';
import { FormControl, ReactiveFormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { debounceTime } from 'rxjs';
import { ApiService } from '../core/api.service';
import { CustomerCard } from '../core/models';
import { errorText } from '../core/format';

@Component({
  selector: 'app-customers',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <header class="page-head">
        <div>
          <h1>Customers</h1>
          <p>A person is counted once even when they send several notes.</p>
        </div>
      </header>
      <input [formControl]="query" placeholder="Search name, email, or organization" aria-label="Search customers" style="margin-bottom:12px">
      @if (error) { <p class="notice">{{ error }}</p> }
      <div class="card table-wrap">
        @if (!customers.length) { <p class="empty">No customers match.</p> }
        <table>
          <thead><tr><th>Customer</th><th>Organization</th><th>Feedback</th><th>Open tickets</th></tr></thead>
          <tbody>
            @for (customer of customers; track customer.id) {
              <tr>
                <td><a [routerLink]="['/customers', customer.id]"><strong>{{ customer.name }}</strong></a><div class="muted">{{ customer.email }}</div></td>
                <td>{{ customer.organization || '—' }}</td>
                <td>{{ customer.feedbackCount }}</td>
                <td>{{ customer.openTickets }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    </section>
  `
})
export class CustomersComponent implements OnInit {
  customers: CustomerCard[] = [];
  error = '';
  query = new FormControl('', { nonNullable: true });

  constructor(private api: ApiService) {}

  ngOnInit(): void {
    this.load('');
    this.query.valueChanges.pipe(debounceTime(200)).subscribe((value) => this.load(value));
  }

  load(q: string): void {
    this.api.customers(q).subscribe({
      next: (customers) => this.customers = customers,
      error: (err) => this.error = errorText(err)
    });
  }
}
