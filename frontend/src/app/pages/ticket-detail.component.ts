import { Component, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ApiService } from '../core/api.service';
import { Member, TicketDetail } from '../core/models';
import { actionError, errorText, label, when } from '../core/format';

@Component({
  selector: 'app-ticket-detail',
  imports: [ReactiveFormsModule, RouterLink],
  template: `
    <section class="page">
      <a routerLink="/inbox">Back to inbox</a>
      @if (error) {
        <div class="notice" role="alert">
          <span>{{ error }}</span>
          @if (!ticket) { <button class="btn" type="button" (click)="load()">Try again</button> }
        </div>
      }
      @if (message) { <p class="ok" role="status">{{ message }}</p> }
      @if (ticket) {
        <header class="page-head">
          <div>
            <h1>{{ ticket.subject }}</h1>
            <p>{{ ticket.customerName }} · {{ ticket.customerEmail }}</p>
          </div>
          <a class="btn" [routerLink]="['/inbox', ticket.feedbackId]">Linked feedback</a>
        </header>
        <div class="grid-2">
          <article class="card stack">
            <h2>Conversation</h2>
            @for (message of ticket.messages; track message.id) {
              <div>
                <strong>{{ message.senderName || message.senderEmail }}</strong>
                <span class="pill">{{ label(message.direction) }}</span>
                <p style="white-space:pre-wrap">{{ message.body }}</p>
                <p class="muted">{{ when(message.receivedAt) }}</p>
              </div>
            }
            <h3>Internal notes</h3>
            @for (note of ticket.notes; track note.id) { <p>{{ note.body }} <span class="muted">{{ note.author }} · {{ when(note.createdAt) }}</span></p> }
            <form [formGroup]="note" (ngSubmit)="addNote()">
              <label class="field"><span>Add an internal note</span><textarea formControlName="body"></textarea></label>
              <button class="btn" type="submit" [disabled]="busy">Save note</button>
            </form>
          </article>
          <form class="card stack" [formGroup]="form" (ngSubmit)="save()">
            <h2>Ticket status</h2>
            <p class="muted">Changing this does not change the product status of the linked feedback.</p>
            <label class="field"><span>Status</span><select formControlName="status">@for (s of statuses; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
            <label class="field"><span>Priority</span><select formControlName="priority">@for (s of priorities; track s) { <option [value]="s">{{ label(s) }}</option> }</select></label>
            <label class="field"><span>Assignee</span>
              <select formControlName="assignedTo"><option value="">Unassigned</option>@for (member of members; track member.userId) { <option [value]="member.userId">{{ member.fullName }}</option> }</select>
            </label>
            <label class="field"><span>Resolution notes</span><textarea formControlName="resolutionNotes"></textarea></label>
            <button class="btn primary" type="submit" [disabled]="busy">Update ticket</button>
          </form>
          <form class="card stack" [formGroup]="reply" (ngSubmit)="sendReply()">
            <h2>Reply to customer</h2>
            <p class="muted">The reply is saved on this ticket and the status becomes Waiting on Customer. Outbound email is not connected, so the customer is not notified.</p>
            <label class="field"><span>Message</span><textarea formControlName="body"></textarea></label>
            <button class="btn" type="submit" [disabled]="busy">Save reply</button>
          </form>
        </div>
      }
    </section>
  `
})
export class TicketDetailComponent implements OnInit {
  ticket: TicketDetail | null = null;
  members: Member[] = [];
  error = '';
  message = '';
  busy = false;
  private recordId = '';
  label = label;
  when = when;
  statuses = ['OPEN', 'PENDING', 'WAITING_ON_CUSTOMER', 'RESOLVED', 'CLOSED'];
  priorities = ['LOW', 'MEDIUM', 'HIGH', 'URGENT'];
  form;
  note;
  reply;

  constructor(private api: ApiService, private route: ActivatedRoute, private fb: FormBuilder) {
    this.form = this.fb.nonNullable.group({ status: 'OPEN', priority: 'MEDIUM', assignedTo: '', resolutionNotes: '' });
    this.note = this.fb.nonNullable.group({ body: '' });
    this.reply = this.fb.nonNullable.group({ body: '' });
  }

  ngOnInit(): void {
    this.api.members().subscribe({ next: (members) => this.members = members });
    this.recordId = this.route.snapshot.paramMap.get('id') || '';
    this.load();
  }

  load(): void {
    this.api.ticket(this.recordId).subscribe({
      next: (ticket) => {
        this.ticket = ticket;
        this.error = '';
        this.form.patchValue({
          status: ticket.status, priority: ticket.priority,
          assignedTo: ticket.assignedTo || '', resolutionNotes: ticket.resolutionNotes || ''
        });
      },
      error: (err) => this.error = errorText(err)
    });
  }

  save(): void {
    if (!this.ticket || this.busy) return;
    this.busy = true;
    const value = this.form.getRawValue();
    this.api.updateTicketStatus(this.ticket.id, { ...value, assignedTo: value.assignedTo || null }).subscribe({
      next: (ticket) => { this.ticket = ticket; this.busy = false; this.error = ''; this.message = 'Ticket updated.'; },
      error: (err) => { this.busy = false; this.error = actionError(err, 'The ticket could not be updated. Try again.'); this.message = ''; }
    });
  }

  addNote(): void {
    if (!this.ticket || !this.note.value.body || this.busy) return;
    this.busy = true;
    this.api.ticketNote(this.ticket.id, this.note.getRawValue().body).subscribe({
      next: (ticket) => { this.ticket = ticket; this.note.reset({ body: '' }); this.busy = false; this.error = ''; this.message = 'Note saved.'; },
      error: (err) => { this.busy = false; this.error = actionError(err, 'The note could not be saved. Try again.'); this.message = ''; }
    });
  }

  sendReply(): void {
    if (!this.ticket || !this.reply.value.body || this.busy) return;
    this.busy = true;
    this.api.replyToCustomer(this.ticket.id, this.reply.getRawValue().body).subscribe({
      next: (ticket) => {
        this.ticket = ticket;
        this.reply.reset({ body: '' });
        this.form.patchValue({ status: ticket.status });
        this.busy = false;
        this.error = '';
        this.message = 'Reply saved.';
      },
      error: (err) => { this.busy = false; this.error = actionError(err, 'The reply could not be saved. Try again.'); this.message = ''; }
    });
  }
}
